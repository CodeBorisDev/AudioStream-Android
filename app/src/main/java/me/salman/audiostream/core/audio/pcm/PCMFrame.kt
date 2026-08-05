package me.salman.audiostream.core.audio.pcm

class PCMFrame(
    var timestamp: Long = 0L,
    var sampleRate: Int = 48000,
    var channels: Int = 2,
    var sampleCount: Int = 0,
    var dataSize: Int = 0,
    var pcmData: ShortArray = ShortArray(960 * 2)
) {
    fun copyFrom(src: ShortArray, size: Int, ts: Long) {
        this.timestamp = ts
        this.sampleCount = size / channels
        this.dataSize = size
        if (pcmData.size < size) {
            pcmData = ShortArray(size)
        }
        System.arraycopy(src, 0, pcmData, 0, size)
    }
}
