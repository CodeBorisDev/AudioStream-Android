package me.salman.audiostream.core.audio.playback

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import me.salman.audiostream.core.LogManager
import me.salman.audiostream.model.LogLevel

class AudioDeviceManager(
    private val context: Context? = null,
    private val playbackStatistics: PlaybackStatistics? = null,
    private val logManager: LogManager? = null
) {
    private var audioManager: AudioManager? = context?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    fun getActiveAudioDeviceName(): String {
        val am = audioManager ?: return "Phone Speaker"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            for (dev in devices) {
                when (dev.type) {
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> return "Bluetooth Headset (${dev.productName})"
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> return "Wired Headphones"
                    AudioDeviceInfo.TYPE_USB_DEVICE,
                    AudioDeviceInfo.TYPE_USB_HEADSET -> return "USB Audio Device"
                }
            }
        } else {
            if (am.isBluetoothA2dpOn) return "Bluetooth Headset"
            if (am.isWiredHeadsetOn) return "Wired Headphones"
        }

        return "Phone Speaker"
    }

    fun updateActiveDevice() {
        val deviceName = getActiveAudioDeviceName()
        playbackStatistics?.setAudioDevice(deviceName)
        logManager?.log("[Audio Route] Active audio output device: $deviceName", LogLevel.INFO)
    }
}
