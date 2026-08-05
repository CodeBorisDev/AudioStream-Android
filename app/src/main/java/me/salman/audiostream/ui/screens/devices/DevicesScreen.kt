package me.salman.audiostream.ui.screens.devices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import me.salman.audiostream.events.DevicesUiEvent
import me.salman.audiostream.ui.components.AddDeviceDialog
import me.salman.audiostream.ui.components.DeviceCard
import me.salman.audiostream.ui.components.EmptyState
import me.salman.audiostream.ui.components.ErrorDialog
import me.salman.audiostream.ui.components.LoadingIndicator
import me.salman.audiostream.ui.theme.AudioStreamTheme
import me.salman.audiostream.ui.theme.BlueAccent
import me.salman.audiostream.ui.theme.DarkBackground
import me.salman.audiostream.ui.theme.Dimens
import me.salman.audiostream.ui.theme.TextPrimary
import me.salman.audiostream.ui.theme.TextSecondary
import me.salman.audiostream.viewmodel.DevicesViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesScreen(
    modifier: Modifier = Modifier,
    onNavigateToHome: () -> Unit = {},
    viewModel: DevicesViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }

    ErrorDialog(
        errorState = uiState.errorState,
        onDismiss = { viewModel.onEvent(DevicesUiEvent.DismissError) }
    )

    if (showAddDialog) {
        AddDeviceDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, ip, port, type ->
                showAddDialog = false
                viewModel.onEvent(DevicesUiEvent.AddDevice(name, ip, port, type))
                onNavigateToHome()
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Audio Devices",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Configured & Discovered Servers",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.onEvent(DevicesUiEvent.RefreshDevices) }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Devices",
                            tint = TextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = DarkBackground
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                icon = { Icon(imageVector = Icons.Default.Add, contentDescription = "Add Device") },
                text = { Text("Add Server", fontWeight = FontWeight.Bold) },
                containerColor = BlueAccent,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        },
        containerColor = DarkBackground,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = Dimens.SpacingNormal)
        ) {
            if (uiState.isRefreshing) {
                LoadingIndicator()
            }

            if (uiState.deviceList.isEmpty()) {
                EmptyState(
                    title = "No Devices Configured",
                    description = "Click '+ Add Server' below to manually add your desktop PC by IP and Port."
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(uiState.deviceList, key = { it.id }) { device ->
                        DeviceCard(
                            device = device,
                            onSelect = { selectedDev ->
                                viewModel.onEvent(DevicesUiEvent.DeviceSelected(selectedDev))
                                onNavigateToHome()
                            },
                            onDelete = { viewModel.onEvent(DevicesUiEvent.DeleteDevice(it.id)) }
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(80.dp))
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun DevicesScreenPreview() {
    AudioStreamTheme {
        DevicesScreen()
    }
}
