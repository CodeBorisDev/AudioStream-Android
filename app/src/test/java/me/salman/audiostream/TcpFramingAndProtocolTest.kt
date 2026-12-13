package me.salman.audiostream

import me.salman.audiostream.core.LogManager
import me.salman.audiostream.core.audio.buffer.JitterBuffer
import me.salman.audiostream.core.audio.buffer.ReceivedPacketQueue
import me.salman.audiostream.core.network.connection.ConnectionManager
import me.salman.audiostream.core.network.connection.UsbDiagnosticsManager
import me.salman.audiostream.core.network.protocol.PacketParser
import me.salman.audiostream.core.network.protocol.PacketSerializer
import me.salman.audiostream.core.network.protocol.PacketType
import me.salman.audiostream.core.network.protocol.ProtocolVersion
import me.salman.audiostream.core.network.protocol.WireHeader
import me.salman.audiostream.core.network.receiver.ReceiveStatistics
import me.salman.audiostream.core.network.receiver.TcpReceiver
import me.salman.audiostream.model.ConnectionState
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class TcpFramingAndProtocolTest {

    @Test
    fun serializeHello_matches23ByteBigEndianWireSpec() {
        val deviceName = "Pixel 9 Pro"
        val packet = PacketSerializer.serializeHello(deviceName, sessionId = 4242)
        val nameBytes = deviceName.toByteArray(Charsets.UTF_8)

        assertEquals(ProtocolVersion.HEADER_WIRE_SIZE + nameBytes.size, packet.size)
        val header = PacketParser.parseHeader(packet, packet.size)
        assertNotNull(header)
        assertEquals(ProtocolVersion.STREAM_MAGIC, header!!.magic)
        assertEquals(ProtocolVersion.STREAM_VERSION, header.version)
        assertEquals(PacketType.HELLO, header.type)
        assertEquals(4242, header.sessionId)
        assertEquals(nameBytes.size, header.payloadSize)

        val payload = packet.copyOfRange(ProtocolVersion.HEADER_WIRE_SIZE, packet.size)
        assertArrayEquals(nameBytes, payload)
    }

    @Test
    fun tcpReceiver_readsFramedServerInfoAudioAndDisconnect() {
        val packetQueue = ReceivedPacketQueue()
        val stats = ReceiveStatistics()
        val jitterBuffer = JitterBuffer(packetQueue, stats).apply { setBufferDelay(20L) }
        val tcpReceiver = TcpReceiver(jitterBuffer, stats)

        val serverSocket = ServerSocket(0)
        val serverPort = serverSocket.localPort

        var receivedServerName: String? = null
        var disconnectReason: String? = "UNSET"
        val doneLatch = CountDownLatch(1)

        val serverThread = Thread {
            serverSocket.accept().use { clientConn ->
                val out = clientConn.getOutputStream()

                // 1. SERVER_INFO (type = 2)
                val serverNameBytes = "Salman-Desktop".toByteArray(Charsets.UTF_8)
                val infoPacket = PacketSerializer.serializePacket(
                    WireHeader(type = PacketType.SERVER_INFO, sessionId = 1001, sequence = 1),
                    serverNameBytes
                )
                out.write(infoPacket)

                // 2. Two AUDIO frames (type = 5) so JitterBuffer (targetReservePackets=1) drains seq 1
                val opusPayload1 = byteArrayOf(0xF8.toByte(), 0xFF.toByte(), 0xFE.toByte(), 0x01, 0x02)
                val opusPayload2 = byteArrayOf(0xF8.toByte(), 0xFF.toByte(), 0xFE.toByte(), 0x03, 0x04)
                out.write(
                    PacketSerializer.serializePacket(
                        WireHeader(type = PacketType.AUDIO, sessionId = 1001, sequence = 1),
                        opusPayload1
                    )
                )
                out.write(
                    PacketSerializer.serializePacket(
                        WireHeader(type = PacketType.AUDIO, sessionId = 1001, sequence = 2),
                        opusPayload2
                    )
                )

                // 3. DISCONNECT (type = 6)
                out.write(PacketSerializer.serializeDisconnect(1001))
                out.flush()
            }
        }
        serverThread.start()

        val clientSocket = Socket("127.0.0.1", serverPort).apply { tcpNoDelay = true }
        tcpReceiver.startReceiving(
            socket = clientSocket,
            onServerInfo = { name -> receivedServerName = name },
            onDisconnected = { reason ->
                disconnectReason = reason
                doneLatch.countDown()
            }
        )

        assertTrue("Timed out waiting for TcpReceiver to process frames", doneLatch.await(5, TimeUnit.SECONDS))
        clientSocket.close()
        serverSocket.close()
        serverThread.join(1000)

        assertEquals("Salman-Desktop", receivedServerName)
        assertNull(disconnectReason)
        assertEquals(2L, stats.stats.value.packetsReceived)

        val firstAudio = packetQueue.poll()
        assertNotNull(firstAudio)
        assertEquals(1L, firstAudio!!.sequenceNumber)
        assertArrayEquals(
            byteArrayOf(0xF8.toByte(), 0xFF.toByte(), 0xFE.toByte(), 0x01, 0x02),
            firstAudio.payload
        )
    }

    @Test
    fun connectUsbDirect_failsImmediatelyWhenNoUsbCableDetected() {
        val usbDiag = UsbDiagnosticsManager(context = null)
        val manager = ConnectionManager(usbDiagnosticsManager = usbDiag)

        manager.connectUsbDirect(5000)
        Thread.sleep(200)

        assertEquals(ConnectionState.FAILED, manager.connectionState.value)
        assertEquals("USB Not Connected", manager.serverInfo.value.status)
    }

    @Test
    fun logManager_capsHistoryAt150Entries() {
        val logManager = LogManager(initialLogs = emptyList())
        repeat(200) { idx ->
            logManager.log("Entry #$idx")
        }
        val logs = logManager.logs.value
        assertEquals(150, logs.size)
        assertEquals("Entry #50", logs.first().message)
        assertEquals("Entry #199", logs.last().message)
    }
}
