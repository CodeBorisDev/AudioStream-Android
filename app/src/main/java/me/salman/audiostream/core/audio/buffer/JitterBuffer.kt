package me.salman.audiostream.core.audio.buffer

import me.salman.audiostream.core.LogManager
import me.salman.audiostream.core.audio.model.AudioPacket
import me.salman.audiostream.core.network.receiver.ReceiveStatistics
import java.util.concurrent.ConcurrentSkipListMap

class JitterBuffer(
    private val packetQueue: ReceivedPacketQueue,
    private val receiveStatistics: ReceiveStatistics,
    private val logManager: LogManager? = null,
    private var bufferDelayMs: Long = 80L
) {
    private val bufferMap = ConcurrentSkipListMap<Long, AudioPacket>()
    private var expectedSeq: Long = -1L
    private var lastSeq: Long = 0L
    private var isBuffering = true
    private var targetReservePackets = 4 // Target crisp 4-packet (~80ms) safety cushion

    fun setBufferDelay(delayMs: Long) {
        this.bufferDelayMs = delayMs.coerceIn(20L, 200L)
        this.targetReservePackets = (bufferDelayMs / 20).toInt().coerceIn(1, 8)
    }

    @Synchronized
    fun push(packet: AudioPacket) {
        val seq = packet.sequenceNumber
        lastSeq = seq

        if (expectedSeq == -1L) {
            expectedSeq = seq
        }

        // Record EVERY packet arrival for true network reception statistics
        receiveStatistics.recordPacketReceived(seq, packet.payloadSize, packet.timestamp)

        // Out of order detection
        if (seq < expectedSeq && (expectedSeq - seq) <= 200) {
            receiveStatistics.recordOutOfOrderPacket()
            return
        }

        if (bufferMap.containsKey(seq)) {
            receiveStatistics.recordDuplicatePacket()
            return
        }

        bufferMap[seq] = packet

        if (isBuffering) {
            if (bufferMap.size >= targetReservePackets) {
                isBuffering = false
                drainOrderedPackets()
            }
        } else {
            drainOrderedPackets()
        }

        updateStats()
    }

    @Synchronized
    private fun drainOrderedPackets() {
        if (bufferMap.isEmpty()) return

        // If sequence gap > 50 packets, resync expected sequence to lowest available key
        val lowestKey = bufferMap.firstKey()
        if (lowestKey > expectedSeq + 50 || expectedSeq > lowestKey + 200) {
            expectedSeq = lowestKey
        }

        // Release in sequence order while preserving safety cushion against Wi-Fi arrival spikes
        while (bufferMap.isNotEmpty()) {
            val key = bufferMap.firstKey()

            // Release if expected packet is ready AND reserve cushion is maintained (or buffer is full)
            if ((key <= expectedSeq && bufferMap.size >= 2) || bufferMap.size > targetReservePackets) {
                val p = bufferMap.remove(key) ?: break
                expectedSeq = p.sequenceNumber + 1
                packetQueue.offer(p)
            } else {
                break
            }
        }
    }

    private fun updateStats() {
        val jbFillPct = ((bufferMap.size.toFloat() / 10f) * 100f).coerceIn(0f, 100f)
        val pcmQueueFillPct = packetQueue.fillPercentage()
        receiveStatistics.updateQueueMetrics(
            jbFillPct,
            pcmQueueFillPct,
            lastSeq,
            expectedSeq,
            bufferMap.size
        )
    }

    @Synchronized
    fun stop() {
        bufferMap.clear()
        expectedSeq = -1L
        lastSeq = 0L
        isBuffering = true
    }
}
