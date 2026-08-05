package me.salman.audiostream.core

import me.salman.audiostream.core.audio.buffer.JitterBuffer
import me.salman.audiostream.core.audio.buffer.ReceivedPacketQueue
import me.salman.audiostream.core.audio.decoder.DecoderStatistics
import me.salman.audiostream.core.audio.decoder.DecoderWorker
import me.salman.audiostream.core.audio.decoder.OpusDecoder
import me.salman.audiostream.core.audio.pcm.PCMFrameQueue
import me.salman.audiostream.core.audio.playback.AudioDeviceManager
import me.salman.audiostream.core.audio.playback.PlaybackEngine
import me.salman.audiostream.core.audio.playback.PlaybackStatistics
import me.salman.audiostream.core.audio.playback.PlaybackWorker
import me.salman.audiostream.core.network.connection.ConnectionManager
import me.salman.audiostream.core.network.discovery.DiscoveryManager
import me.salman.audiostream.core.network.receiver.ReceiveStatistics
import me.salman.audiostream.core.network.receiver.UdpReceiver
import me.salman.audiostream.repository.ConnectionRepository
import me.salman.audiostream.repository.DefaultConnectionRepository
import me.salman.audiostream.repository.DefaultDeviceRepository
import me.salman.audiostream.repository.DefaultSettingsRepository
import me.salman.audiostream.repository.DeviceRepository
import me.salman.audiostream.repository.FakeLogRepository
import me.salman.audiostream.repository.LogRepository
import me.salman.audiostream.repository.SettingsRepository
import java.io.File

object AppContainer {
    private var baseDir: File? = null

    fun initialize(filesDir: File) {
        baseDir = filesDir
    }

    private val settingsFile: File?
        get() = baseDir?.let { File(it, "settings.json") }

    private val devicesFile: File?
        get() = baseDir?.let { File(it, "devices.json") }

    val logManager: LogManager by lazy { LogManager() }
    val logRepository: LogRepository by lazy { FakeLogRepository(logManager) }
    val settingsRepository: SettingsRepository by lazy { DefaultSettingsRepository(settingsFile) }
    
    val receiveStatistics: ReceiveStatistics by lazy { ReceiveStatistics() }
    val packetQueue: ReceivedPacketQueue by lazy { ReceivedPacketQueue() }
    val jitterBuffer: JitterBuffer by lazy { JitterBuffer(packetQueue, receiveStatistics, logManager) }
    val udpReceiver: UdpReceiver by lazy { UdpReceiver(jitterBuffer, receiveStatistics, logManager) }

    val pcmFrameQueue: PCMFrameQueue by lazy { PCMFrameQueue() }
    val decoderStatistics: DecoderStatistics by lazy { DecoderStatistics() }
    val opusDecoder: OpusDecoder by lazy { OpusDecoder(logManager) }
    val decoderWorker: DecoderWorker by lazy { DecoderWorker(packetQueue, pcmFrameQueue, opusDecoder, decoderStatistics, logManager) }

    val playbackStatistics: PlaybackStatistics by lazy { PlaybackStatistics() }
    val audioDeviceManager: AudioDeviceManager by lazy { AudioDeviceManager(null, playbackStatistics, logManager) }
    val playbackEngine: PlaybackEngine by lazy { PlaybackEngine(logManager, playbackStatistics) }
    val playbackWorker: PlaybackWorker by lazy { PlaybackWorker(pcmFrameQueue, playbackEngine, playbackStatistics, audioDeviceManager, logManager) }

    val connectionManager: ConnectionManager by lazy { ConnectionManager(logManager, udpReceiver, receiveStatistics, decoderWorker, playbackWorker) }
    val connectionRepository: ConnectionRepository by lazy { DefaultConnectionRepository(connectionManager) }
    val discoveryManager: DiscoveryManager by lazy { DiscoveryManager() }
    val deviceRepository: DeviceRepository by lazy { DefaultDeviceRepository(discoveryManager, connectionManager, devicesFile) }
}
