package me.salman.audiostream.core.audio.model

class AudioPacket(
    var sequenceNumber: Long = 0L,
    var timestamp: Long = 0L,
    var sessionId: Int = 0,
    val payload: ByteArray = ByteArray(1500),
    var payloadSize: Int = 0,
    var receiveTimeMs: Long = 0L
) {
    fun update(
        seq: Long,
        ts: Long,
        sid: Int,
        srcData: ByteArray,
        offset: Int,
        size: Int,
        recTime: Long
    ) {
        this.sequenceNumber = seq
        this.timestamp = ts
        this.sessionId = sid
        this.payloadSize = size.coerceAtMost(payload.size)
        System.arraycopy(srcData, offset, payload, 0, this.payloadSize)
        this.receiveTimeMs = recTime
    }
}
