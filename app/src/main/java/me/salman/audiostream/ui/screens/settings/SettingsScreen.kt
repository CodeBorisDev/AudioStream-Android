package me.salman.audiostream.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CompassCalibration
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.PhonelinkSetup
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import me.salman.audiostream.events.SettingsUiEvent
import me.salman.audiostream.ui.components.ErrorDialog
import me.salman.audiostream.ui.components.InfoCard
import me.salman.audiostream.ui.components.PrimaryButton
import me.salman.audiostream.ui.components.SectionTitle
import me.salman.audiostream.ui.components.SettingSliderRow
import me.salman.audiostream.ui.components.SettingSwitchRow
import me.salman.audiostream.ui.components.SettingValueRow
import me.salman.audiostream.ui.theme.AudioStreamTheme
import me.salman.audiostream.ui.theme.BlueAccent
import me.salman.audiostream.ui.theme.DarkBackground
import me.salman.audiostream.ui.theme.DarkOutline
import me.salman.audiostream.ui.theme.Dimens
import me.salman.audiostream.ui.theme.TextPrimary
import me.salman.audiostream.ui.theme.TextSecondary
import me.salman.audiostream.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val settings = uiState.settings
    val saveMessage by viewModel.saveSuccessMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(saveMessage) {
        saveMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissSaveSuccess()
        }
    }

    ErrorDialog(
        errorState = uiState.errorState,
        onDismiss = { viewModel.onEvent(SettingsUiEvent.DismissError) }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Settings",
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
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
            // General & Connection Section
            item {
                SectionTitle(title = "General & Connection", icon = Icons.Default.Settings)
                InfoCard {
                    SettingSwitchRow(
                        title = "Dark Theme",
                        description = "Enforce modern dark gray appearance",
                        checked = settings.darkTheme,
                        onCheckedChange = { viewModel.onEvent(SettingsUiEvent.UpdateTheme(it)) },
                        icon = Icons.Default.DarkMode
                    )
                    HorizontalDivider(color = DarkOutline.copy(alpha = 0.4f))
                    SettingSwitchRow(
                        title = "Auto Connect",
                        description = "Automatically connect to active server on app launch",
                        checked = settings.autoConnect,
                        onCheckedChange = { viewModel.onEvent(SettingsUiEvent.UpdateAutoConnect(it)) },
                        icon = Icons.Default.PhonelinkSetup
                    )
                    HorizontalDivider(color = DarkOutline.copy(alpha = 0.4f))
                    SettingSwitchRow(
                        title = "Remember Last Device",
                        description = "Save last connected device IP for instant reconnects",
                        checked = settings.rememberLastDevice,
                        onCheckedChange = { viewModel.onEvent(SettingsUiEvent.UpdateRememberLastDevice(it)) }
                    )
                    HorizontalDivider(color = DarkOutline.copy(alpha = 0.4f))
                    SettingSwitchRow(
                        title = "Keep Screen Awake",
                        description = "Prevent display sleep while streaming audio",
                        checked = settings.keepScreenAwake,
                        onCheckedChange = { viewModel.onEvent(SettingsUiEvent.UpdateKeepScreenAwake(it)) }
                    )
                    HorizontalDivider(color = DarkOutline.copy(alpha = 0.4f))
                    SettingSwitchRow(
                        title = "Show Debug Information",
                        description = "Display latency jitter buffer and codec diagnostics on Home tab",
                        checked = settings.debugMode,
                        onCheckedChange = { viewModel.onEvent(SettingsUiEvent.UpdateDebugMode(it)) },
                        icon = Icons.Default.BugReport
                    )
                }
            }

            // Audio & Stream Parameters Section
            item {
                SectionTitle(title = "Audio & Stream", icon = Icons.AutoMirrored.Filled.VolumeUp)
                InfoCard {
                    SettingSliderRow(
                        title = "Volume Level",
                        valueText = "${settings.volume.toInt()}%",
                        value = settings.volume,
                        valueRange = 0f..100f,
                        onValueChange = { viewModel.onEvent(SettingsUiEvent.UpdateVolume(it)) }
                    )
                    HorizontalDivider(color = DarkOutline.copy(alpha = 0.4f))
                    SettingSliderRow(
                        title = "Audio Buffer Size",
                        valueText = "${settings.bufferSizeMs.toInt()} ms",
                        value = settings.bufferSizeMs,
                        valueRange = 5f..100f,
                        onValueChange = { viewModel.onEvent(SettingsUiEvent.UpdateBufferSize(it)) }
                    )
                }
            }

            // Network Parameters Section (Editable Server IP and Port)
            item {
                SectionTitle(title = "Network Parameters", icon = Icons.Default.CompassCalibration)
                InfoCard {
                    OutlinedTextField(
                        value = settings.serverIp,
                        onValueChange = { viewModel.onEvent(SettingsUiEvent.UpdateServerIp(it)) },
                        label = { Text("Desktop Server IP Address") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BlueAccent,
                            unfocusedBorderColor = DarkOutline,
                            focusedLabelColor = BlueAccent,
                            unfocusedLabelColor = TextSecondary,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(Dimens.SpacingMedium))

                    OutlinedTextField(
                        value = settings.serverPort.toString(),
                        onValueChange = { portStr ->
                            val port = portStr.toIntOrNull() ?: 5000
                            viewModel.onEvent(SettingsUiEvent.UpdateServerPort(port))
                        },
                        label = { Text("Desktop Server UDP Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BlueAccent,
                            unfocusedBorderColor = DarkOutline,
                            focusedLabelColor = BlueAccent,
                            unfocusedLabelColor = TextSecondary,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(Dimens.SpacingMedium))

                    HorizontalDivider(color = DarkOutline.copy(alpha = 0.4f))
                    SettingValueRow(
                        title = "Connection Timeout",
                        value = "${settings.timeoutSec} seconds",
                        description = "Duration before timing out lost connections"
                    )
                }
            }

            // Save Settings Button
            item {
                PrimaryButton(
                    text = "Save Settings",
                    onClick = { viewModel.onEvent(SettingsUiEvent.SaveSettings) },
                    icon = Icons.Default.Save,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Spacer(modifier = Modifier.height(Dimens.SpacingLarge))
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun SettingsScreenPreview() {
    AudioStreamTheme {
        SettingsScreen()
    }
}
