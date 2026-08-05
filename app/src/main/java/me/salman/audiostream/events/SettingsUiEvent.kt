package me.salman.audiostream.events

sealed interface SettingsUiEvent {
    data class UpdateTheme(val darkTheme: Boolean) : SettingsUiEvent
    data class UpdateAutoConnect(val autoConnect: Boolean) : SettingsUiEvent
    data class UpdateRememberLastDevice(val remember: Boolean) : SettingsUiEvent
    data class UpdateKeepScreenAwake(val keepAwake: Boolean) : SettingsUiEvent
    data class UpdateDebugMode(val debugMode: Boolean) : SettingsUiEvent
    data class UpdateBufferSize(val sizeMs: Float) : SettingsUiEvent
    data class UpdateVolume(val volume: Float) : SettingsUiEvent
    data class UpdateServerIp(val ip: String) : SettingsUiEvent
    data class UpdateServerPort(val port: Int) : SettingsUiEvent
    data class UpdateTimeout(val timeoutSec: Int) : SettingsUiEvent
    object SaveSettings : SettingsUiEvent
    object ResetToDefaults : SettingsUiEvent
    object DismissError : SettingsUiEvent
}
