package me.salman.audiostream.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.PowerOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import me.salman.audiostream.events.HomeUiEvent
import me.salman.audiostream.model.ConnectionState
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
import me.salman.audiostream.ui.theme.Dimens
import me.salman.audiostream.ui.theme.TextPrimary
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
            // Status Card
            item {
                StatusCard(
                    connectionState = uiState.connectionState,
                    currentDevice = uiState.currentDevice,
                    serverInfo = uiState.serverInfo
                )
            }

            // Action Buttons
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingMedium),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    PrimaryButton(
                        text = "Connect",
                        onClick = { viewModel.onEvent(HomeUiEvent.ConnectClicked) },
                        icon = Icons.Default.Power,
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

            // Connection Information Card with Edit Button
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SectionTitle(title = "Connection Details", icon = Icons.Default.Info)
                    IconButton(onClick = { showEditDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Connection Details",
                            tint = BlueAccent
                        )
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

@Preview(showBackground = true)
@Composable
fun HomeScreenPreview() {
    AudioStreamTheme {
        HomeScreen()
    }
}
