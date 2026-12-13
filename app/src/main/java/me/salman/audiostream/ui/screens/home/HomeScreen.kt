package me.salman.audiostream.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.PowerOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import me.salman.audiostream.events.HomeUiEvent
import me.salman.audiostream.model.ConnectionMode
import me.salman.audiostream.model.ConnectionState
import me.salman.audiostream.model.UsbDiagnosticsState
import me.salman.audiostream.model.UsbTunnelTestState
import me.salman.audiostream.ui.components.DebugCard
import me.salman.audiostream.ui.components.EditConnectionDialog
import me.salman.audiostream.ui.components.ErrorDialog
import me.salman.audiostream.ui.components.InfoCard
import me.salman.audiostream.ui.components.LogItem
import me.salman.audiostream.ui.components.MetricRow
import me.salman.audiostream.ui.components.PrimaryButton
import me.salman.audiostream.ui.components.SecondaryButton
import me.salman.audiostream.ui.components.SectionTitle
import me.salman.audiostream.ui.components.StatusCard
import me.salman.audiostream.ui.theme.AudioStreamTheme
import me.salman.audiostream.ui.theme.BlueAccent
import me.salman.audiostream.ui.theme.DarkBackground
import me.salman.audiostream.ui.theme.DarkOutline
import me.salman.audiostream.ui.theme.DarkSurface
import me.salman.audiostream.ui.theme.Dimens
import me.salman.audiostream.ui.theme.StatusConnected
import me.salman.audiostream.ui.theme.StatusConnecting
import me.salman.audiostream.ui.theme.StatusDisconnected
import me.salman.audiostream.ui.theme.TextMuted
import me.salman.audiostream.ui.theme.TextPrimary
import me.salman.audiostream.ui.theme.TextSecondary
import me.salman.audiostream.viewmodel.HomeViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showEditDialog by remember { mutableStateOf(false) }

    ErrorDialog(
        errorState = uiState.errorState,
        onDismiss = { viewModel.onEvent(HomeUiEvent.DismissError) }
    )

    if (showEditDialog) {
        EditConnectionDialog(
            initialIp = uiState.serverInfo.ipAddress,
            initialPort = uiState.serverInfo.port,
            onDismiss = { showEditDialog = false },
            onConfirm = { ip, port ->
                showEditDialog = false
                viewModel.onEvent(HomeUiEvent.ConnectWithDetails(ip, port))
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "AudioStream",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DarkBackground
                )
            )
        },
        containerColor = DarkBackground,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = Dimens.SpacingNormal),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpacingNormal)
        ) {
            // Connection Mode Selector (Wi-Fi UDP vs USB Direct ADB TCP)
            item {
                val canSwitchMode = uiState.connectionState == ConnectionState.DISCONNECTED ||
                    uiState.connectionState == ConnectionState.FAILED ||
                    uiState.connectionState == ConnectionState.CONNECTION_LOST
                ConnectionModeSelector(
                    selectedMode = uiState.connectionMode,
                    enabled = canSwitchMode,
                    onModeSelected = { mode ->
                        viewModel.onEvent(HomeUiEvent.ConnectionModeChanged(mode))
                    }
                )
            }

            // Status Card
            item {
                StatusCard(
                    connectionState = uiState.connectionState,
                    currentDevice = uiState.currentDevice,
                    serverInfo = uiState.serverInfo
                )
            }

            // USB Direct Live Status & Test Connection Card
            if (uiState.connectionMode == ConnectionMode.USB_DIRECT) {
                item {
                    UsbDiagnosticsCard(
                        diagnostics = uiState.usbDiagnostics,
                        isStreaming = uiState.connectionState == ConnectionState.STREAMING ||
                            uiState.connectionState == ConnectionState.CONNECTED,
                        onTestConnection = { viewModel.onEvent(HomeUiEvent.TestUsbConnection) },
                        onRefreshStatus = { viewModel.onEvent(HomeUiEvent.RefreshUsbStatus) }
                    )
                }
            }

            // Action Buttons
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingMedium),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    PrimaryButton(
                        text = if (uiState.connectionMode == ConnectionMode.USB_DIRECT) "Connect USB" else "Connect",
                        onClick = { viewModel.onEvent(HomeUiEvent.ConnectClicked) },
                        icon = if (uiState.connectionMode == ConnectionMode.USB_DIRECT) Icons.Default.Usb else Icons.Default.Power,
                        enabled = uiState.connectionState == ConnectionState.DISCONNECTED || uiState.connectionState == ConnectionState.FAILED || uiState.connectionState == ConnectionState.CONNECTION_LOST,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryButton(
                        text = "Disconnect",
                        onClick = { viewModel.onEvent(HomeUiEvent.DisconnectClicked) },
                        icon = Icons.Default.PowerOff,
                        enabled = uiState.connectionState != ConnectionState.DISCONNECTED,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Connection Information Card with Edit Button (Wi-Fi mode)
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SectionTitle(title = "Connection Details", icon = Icons.Default.Info)
                    if (uiState.connectionMode == ConnectionMode.WI_FI_UDP) {
                        IconButton(onClick = { showEditDialog = true }) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Connection Details",
                                tint = BlueAccent
                            )
                        }
                    }
                }
                InfoCard {
                    MetricRow(label = "Target IP Address", value = uiState.serverInfo.ipAddress, isHighlighted = true)
                    MetricRow(label = "Target Port", value = uiState.serverInfo.port.toString(), isHighlighted = true)
                    MetricRow(label = "Protocol", value = uiState.serverInfo.protocol)
                    MetricRow(label = "Encryption", value = uiState.serverInfo.encryption)
                    MetricRow(label = "Codec", value = uiState.serverInfo.codec)
                    MetricRow(label = "Sample Rate", value = uiState.serverInfo.sampleRate)
                }
            }

            // Conditional Debug Statistics Card (driven by Settings debugMode)
            if (uiState.debugMode) {
                item {
                    DebugCard(
                        receiveStats = uiState.receiveStats,
                        decoderStats = uiState.decoderStats,
                        playbackStats = uiState.playbackStats
                    )
                }
            }

            // Recent Activity Card (driven by LogRepository -> LogManager -> StateFlow)
            item {
                SectionTitle(title = "Recent Activity", icon = Icons.AutoMirrored.Filled.ListAlt)
                InfoCard {
                    Column(
                        modifier = Modifier.height(180.dp)
                    ) {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(uiState.recentLogs.reversed()) { log ->
                                LogItem(log = log)
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(Dimens.SpacingLarge))
            }
        }
    }
}

@Composable
private fun ConnectionModeSelector(
    selectedMode: ConnectionMode,
    enabled: Boolean,
    onModeSelected: (ConnectionMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall),
        modifier = modifier.fillMaxWidth()
    ) {
        ModePill(
            label = "Wi-Fi (UDP)",
            icon = Icons.Default.Wifi,
            selected = selectedMode == ConnectionMode.WI_FI_UDP,
            enabled = enabled,
            onClick = { onModeSelected(ConnectionMode.WI_FI_UDP) },
            modifier = Modifier.weight(1f)
        )
        ModePill(
            label = "USB Direct (ADB)",
            icon = Icons.Default.Usb,
            selected = selectedMode == ConnectionMode.USB_DIRECT,
            enabled = enabled,
            onClick = { onModeSelected(ConnectionMode.USB_DIRECT) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ModePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (selected) BlueAccent.copy(alpha = 0.18f) else DarkSurface
    val borderColor = if (selected) BlueAccent else DarkOutline.copy(alpha = 0.6f)
    val contentColor = when {
        !enabled && !selected -> TextMuted
        selected -> BlueAccent
        else -> TextSecondary
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .height(44.dp)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Dimens.SpacingSmall)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else contentColor
            )
        }
    }
}

@Composable
private fun UsbDiagnosticsCard(
    diagnostics: UsbDiagnosticsState,
    isStreaming: Boolean,
    onTestConnection: () -> Unit,
    onRefreshStatus: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tunnelColor = when (diagnostics.tunnelTestState) {
        UsbTunnelTestState.REACHABLE -> StatusConnected
        UsbTunnelTestState.TESTING -> StatusConnecting
        UsbTunnelTestState.FAILED -> StatusDisconnected
        UsbTunnelTestState.NOT_TESTED -> if (diagnostics.isPhoneReadyForUsb) StatusConnecting else StatusDisconnected
    }

    InfoCard(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Usb,
                    contentDescription = null,
                    tint = BlueAccent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(Dimens.SpacingSmall))
                Text(
                    text = "USB Direct Status & Diagnostics",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }
            IconButton(
                onClick = onRefreshStatus,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh USB Status",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(Dimens.SpacingSmall))
        HorizontalDivider(color = DarkOutline.copy(alpha = 0.4f))
        Spacer(modifier = Modifier.height(Dimens.SpacingSmall))

        UsbStatusRow(
            label = "USB Cable (Phone ↔ PC)",
            value = when {
                diagnostics.isUsbAdbTransportActive -> "Connected (USB + ADB)"
                diagnostics.isUsbCableConnected -> "Connected (USB)"
                else -> "Not Connected"
            },
            isOk = diagnostics.isUsbCableConnected
        )
        UsbStatusRow(
            label = "Developer Options",
            value = if (diagnostics.isDeveloperOptionsEnabled) "Enabled" else "Disabled",
            isOk = diagnostics.isDeveloperOptionsEnabled
        )
        UsbStatusRow(
            label = "USB Debugging",
            value = if (diagnostics.isUsbDebuggingEnabled) "Enabled" else "Disabled",
            isOk = diagnostics.isUsbDebuggingEnabled
        )
        UsbStatusRow(
            label = "ADB Tunnel (127.0.0.1:5000)",
            value = when (diagnostics.tunnelTestState) {
                UsbTunnelTestState.REACHABLE -> {
                    val server = diagnostics.testedServerName ?: "AudioStream Server"
                    val rtt = diagnostics.testedRttMs?.let { " (${it}ms)" } ?: ""
                    "Connected to $server$rtt"
                }
                UsbTunnelTestState.TESTING -> "Testing handshake..."
                UsbTunnelTestState.FAILED -> "Not Reachable"
                UsbTunnelTestState.NOT_TESTED -> "Not Tested"
            },
            isOk = diagnostics.tunnelTestState == UsbTunnelTestState.REACHABLE,
            customColor = tunnelColor
        )

        Spacer(modifier = Modifier.height(Dimens.SpacingSmall))

        Surface(
            shape = MaterialTheme.shapes.small,
            color = tunnelColor.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, tunnelColor.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = diagnostics.tunnelStatusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = if (diagnostics.tunnelTestState == UsbTunnelTestState.REACHABLE) StatusConnected else TextPrimary,
                modifier = Modifier.padding(horizontal = Dimens.SpacingMedium, vertical = Dimens.SpacingSmall)
            )
        }

        Spacer(modifier = Modifier.height(Dimens.SpacingMedium))

        OutlinedButton(
            onClick = onTestConnection,
            enabled = !isStreaming && diagnostics.tunnelTestState != UsbTunnelTestState.TESTING,
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = BlueAccent
            ),
            border = BorderStroke(1.dp, BlueAccent.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
        ) {
            if (diagnostics.tunnelTestState == UsbTunnelTestState.TESTING) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    color = BlueAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Testing USB Connection...",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Verified,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Test USB Connection",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun UsbStatusRow(
    label: String,
    value: String,
    isOk: Boolean,
    customColor: Color? = null
) {
    val statusColor = customColor ?: if (isOk) StatusConnected else StatusDisconnected
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = statusColor
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun HomeScreenPreview() {
    AudioStreamTheme {
        HomeScreen()
    }
}
