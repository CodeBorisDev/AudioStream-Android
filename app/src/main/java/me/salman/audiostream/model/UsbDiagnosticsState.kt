package me.salman.audiostream.model

enum class UsbTunnelTestState {
    NOT_TESTED,
    TESTING,
    REACHABLE,
    FAILED
}

data class UsbDiagnosticsState(
    val isUsbCableConnected: Boolean = false,
    val isUsbAdbTransportActive: Boolean = false,
    val isDeveloperOptionsEnabled: Boolean = false,
    val isUsbDebuggingEnabled: Boolean = false,
    val tunnelTestState: UsbTunnelTestState = UsbTunnelTestState.NOT_TESTED,
    val tunnelStatusMessage: String = "Tap 'Test USB Connection' to verify PC server",
    val testedServerName: String? = null,
    val testedRttMs: Int? = null
) {
    val isPhoneReadyForUsb: Boolean
        get() = isUsbCableConnected && isDeveloperOptionsEnabled && isUsbDebuggingEnabled
}
