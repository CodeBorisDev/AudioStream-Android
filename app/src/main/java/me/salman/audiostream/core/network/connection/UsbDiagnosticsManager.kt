package me.salman.audiostream.core.network.connection

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import me.salman.audiostream.core.LogManager
import me.salman.audiostream.core.network.protocol.PacketParser
import me.salman.audiostream.core.network.protocol.PacketSerializer
import me.salman.audiostream.core.network.protocol.PacketType
import me.salman.audiostream.core.network.protocol.ProtocolVersion
import me.salman.audiostream.model.LogLevel
import me.salman.audiostream.model.UsbDiagnosticsState
import me.salman.audiostream.model.UsbTunnelTestState
import java.io.DataInputStream
import java.net.InetSocketAddress
import java.net.Socket

class UsbDiagnosticsManager(
    private var context: Context? = null,
    private val logManager: LogManager? = null,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.IO)
) {
    private val _state = MutableStateFlow(UsbDiagnosticsState())
    val state: StateFlow<UsbDiagnosticsState> = _state.asStateFlow()

    private var receiverRegistered = false
    private val usbStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            refreshHardwareStatus()
        }
    }

    fun attachContext(appContext: Context) {
        context = appContext.applicationContext
        registerUsbReceiver()
        refreshHardwareStatus()
    }

    private fun registerUsbReceiver() {
        val ctx = context ?: return
        if (receiverRegistered) return
        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction("android.hardware.usb.action.USB_STATE")
            }
            ContextCompat.registerReceiver(ctx, usbStateReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
            receiverRegistered = true
        } catch (_: Exception) {
            // Fallback to on-demand sticky polling if receiver registration fails
        }
    }

    fun refreshHardwareStatus(): UsbDiagnosticsState {
        val ctx = context ?: return _state.value

        val devOptions = try {
            Settings.Global.getInt(ctx.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        } catch (_: Exception) {
            false
        }

        val adbEnabled = try {
            Settings.Global.getInt(ctx.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        } catch (_: Exception) {
            false
        }

        val batteryIntent = try {
            ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (_: Exception) {
            null
        }
        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1) ?: -1
        val batteryUsbPlugged = (plugged == BatteryManager.BATTERY_PLUGGED_USB)

        val usbStateIntent = try {
            ctx.registerReceiver(null, IntentFilter("android.hardware.usb.action.USB_STATE"))
        } catch (_: Exception) {
            null
        }
        val usbDataConnected = usbStateIntent?.getBooleanExtra("connected", false) ?: false
        val usbConfigured = usbStateIntent?.getBooleanExtra("configured", false) ?: false
        val usbAdbExtra = usbStateIntent?.getBooleanExtra("adb", false) ?: false

        val isCableConnected = usbDataConnected || usbConfigured || batteryUsbPlugged

        _state.update { current ->
            val resetTunnel = !isCableConnected && current.tunnelTestState == UsbTunnelTestState.REACHABLE
            current.copy(
                isUsbCableConnected = isCableConnected,
                isUsbAdbTransportActive = usbAdbExtra && isCableConnected,
                isDeveloperOptionsEnabled = devOptions,
                isUsbDebuggingEnabled = adbEnabled,
                tunnelTestState = if (resetTunnel) UsbTunnelTestState.NOT_TESTED else current.tunnelTestState,
                tunnelStatusMessage = when {
                    !isCableConnected -> "Connect phone to PC via USB data cable"
                    !devOptions -> "Enable Developer Options on phone"
                    !adbEnabled -> "Enable USB Debugging in Developer Options"
                    resetTunnel -> "USB cable disconnected — reconnect and re-test"
                    current.tunnelTestState == UsbTunnelTestState.NOT_TESTED -> "USB ready — tap 'Test USB Connection'"
                    else -> current.tunnelStatusMessage
                },
                testedServerName = if (resetTunnel) null else current.testedServerName,
                testedRttMs = if (resetTunnel) null else current.testedRttMs
            )
        }
        return _state.value
    }

    fun testUsbConnection(port: Int = ProtocolVersion.DEFAULT_PORT) {
        scope.launch {
            val hw = refreshHardwareStatus()

            if (!hw.isUsbCableConnected) {
                val msg = "USB cable not detected. Plug phone into PC with a data-capable USB cable."
                _state.update {
                    it.copy(
                        tunnelTestState = UsbTunnelTestState.FAILED,
                        tunnelStatusMessage = msg,
                        testedServerName = null,
                        testedRttMs = null
                    )
                }
                logManager?.log("[USB Test] Failed: $msg", LogLevel.ERROR)
                return@launch
            }

            if (!hw.isDeveloperOptionsEnabled || !hw.isUsbDebuggingEnabled) {
                val msg = "USB Debugging is OFF. Enable Developer Options & USB Debugging on phone."
                _state.update {
                    it.copy(
                        tunnelTestState = UsbTunnelTestState.FAILED,
                        tunnelStatusMessage = msg,
                        testedServerName = null,
                        testedRttMs = null
                    )
                }
                logManager?.log("[USB Test] Failed: $msg", LogLevel.ERROR)
                return@launch
            }

            _state.update {
                it.copy(
                    tunnelTestState = UsbTunnelTestState.TESTING,
                    tunnelStatusMessage = "Testing ADB TCP tunnel (127.0.0.1:$port)..."
                )
            }
            logManager?.log("[USB Test] Testing TCP handshake on 127.0.0.1:$port...", LogLevel.INFO)

            var testSocket: Socket? = null
            try {
                val socket = Socket()
                socket.tcpNoDelay = true
                socket.soTimeout = 2000
                socket.connect(InetSocketAddress("127.0.0.1", port), 2000)
                testSocket = socket

                val deviceLabel = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android Client"
                val helloBytes = PacketSerializer.serializeHello(deviceLabel, 1001)
                val startMs = System.currentTimeMillis()
                val out = socket.getOutputStream()
                out.write(helloBytes)
                out.flush()

                val input = DataInputStream(socket.getInputStream())
                val headerBuf = ByteArray(ProtocolVersion.HEADER_WIRE_SIZE)
                input.readFully(headerBuf)

                val header = PacketParser.parseHeader(headerBuf, ProtocolVersion.HEADER_WIRE_SIZE)
                if (header == null) {
                    throw IllegalStateException("Invalid packet header from 127.0.0.1:$port")
                }

                val payload = if (header.payloadSize > 0) {
                    ByteArray(header.payloadSize).also { input.readFully(it) }
                } else {
                    ByteArray(0)
                }

                val rtt = (System.currentTimeMillis() - startMs).toInt().coerceAtLeast(1)
                val serverName = when (header.type) {
                    PacketType.SERVER_INFO -> String(payload, Charsets.UTF_8).trim().ifBlank { "AudioStream Server" }
                    PacketType.AUDIO -> "AudioStream Server"
                    else -> "AudioStream Server (${header.type.name})"
                }

                // Cleanly close test probe
                try {
                    out.write(PacketSerializer.serializeDisconnect(1001))
                    out.flush()
                } catch (_: Exception) {}

                val msg = "USB connected successfully to $serverName (${rtt}ms RTT)"
                _state.update {
                    it.copy(
                        tunnelTestState = UsbTunnelTestState.REACHABLE,
                        tunnelStatusMessage = msg,
                        testedServerName = serverName,
                        testedRttMs = rtt
                    )
                }
                logManager?.log("[USB Test] Success: $msg", LogLevel.SUCCESS)
            } catch (e: Exception) {
                val msg = "ADB tunnel 127.0.0.1:$port unreachable (${e.localizedMessage ?: "Connection refused"}). Start AudioStream Server on PC and accept USB debugging prompt."
                _state.update {
                    it.copy(
                        tunnelTestState = UsbTunnelTestState.FAILED,
                        tunnelStatusMessage = msg,
                        testedServerName = null,
                        testedRttMs = null
                    )
                }
                logManager?.log("[USB Test] Failed: $msg", LogLevel.ERROR)
            } finally {
                try {
                    testSocket?.close()
                } catch (_: Exception) {}
            }
        }
    }

    fun markTunnelVerified(serverName: String, rttMs: Int) {
        _state.update {
            it.copy(
                tunnelTestState = UsbTunnelTestState.REACHABLE,
                tunnelStatusMessage = "USB connected successfully to $serverName (${rttMs}ms RTT)",
                testedServerName = serverName,
                testedRttMs = rttMs
            )
        }
    }

    fun markTunnelFailed(reason: String) {
        _state.update {
            it.copy(
                tunnelTestState = UsbTunnelTestState.FAILED,
                tunnelStatusMessage = reason,
                testedServerName = null,
                testedRttMs = null
            )
        }
    }
}
