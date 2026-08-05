package me.salman.audiostream.core.network.receiver

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ReceiveStatisticsData(
    val packetsReceived: Long = 0,
    val packetsLost: Long = 0,
    val duplicatePackets: Long = 0,
    val outOfOrderPackets: Long = 0,
    val invalidPackets: Long = 0,
    val packetsPerSec: Int = 0,
    val udpReceiveFps: Float = 0f,
    val bitrateKbps: Float = 0f,
    val jitterMs: Float = 0f,
    val minInterArrivalMs: Float = 0f,
    val avgInterArrivalMs: Float = 0f,
    val maxInterArrivalMs: Float = 0f,
    val jitterBufferFillPct: Float = 0f,
    val pcmQueueFillPct: Float = 0f,
    val averageQueueFillPct: Float = 0f,
    val maximumQueueFillPct: Float = 0f,
    val minimumQueueFillPct: Float = 0f,
    val lastPacketSequence: Long = 0,
    val expectedPacketSequence: Long = 0,
    val jitterBufferQueueSize: Int = 0
)

class ReceiveStatistics {
    private val _stats = MutableStateFlow(ReceiveStatisticsData())
    val stats: StateFlow<ReceiveStatisticsData> = _stats.asStateFlow()

    private var lastCalcTime = System.currentTimeMillis()
    private var bytesSinceCalc = 0L
    private var packetsSinceCalc = 0

    private var lastArrivalTimestamp = 0L
    private var smoothedJitter = 0.0

    private var minDelta = 999f
    private var maxDelta = 0f
    private var sumDelta = 0f
    private var countDelta = 0L

    private var totalQueueFillSum = 0.0
    private var queueFillSamplesCount = 0L
    private var maxQueueFill = 0f
    private var minQueueFill = 100f

    @Synchronized
    fun recordPacketReceived(seq: Long, payloadSize: Int, packetTimestampMs: Long) {
        val now = System.currentTimeMillis()
        bytesSinceCalc += payloadSize + 23
        packetsSinceCalc++

        // Inter-Arrival Network Jitter and Min/Avg/Max Delta calculation
        if (lastArrivalTimestamp != 0L) {
            val deltaMs = (now - lastArrivalTimestamp).toFloat()
            if (deltaMs in 0.1f..500.0f) {
                if (deltaMs < minDelta) minDelta = deltaMs
                if (deltaMs > maxDelta) maxDelta = deltaMs
                sumDelta += deltaMs
                countDelta++

                val jitterDeviation = Math.abs(deltaMs - 20.0)
                smoothedJitter += (jitterDeviation - smoothedJitter) / 16.0
            }
        }
        lastArrivalTimestamp = now

        // Calculate rate stats every 1 second
        val elapsed = now - lastCalcTime
        if (elapsed >= 1000) {
            val pps = ((packetsSinceCalc * 1000L) / elapsed).toInt()
            val fps = (packetsSinceCalc * 1000f) / elapsed.toFloat()
            val kbps = ((bytesSinceCalc * 8f) / elapsed)
            val avgD = if (countDelta > 0) sumDelta / countDelta else 20f

            _stats.update { current ->
                current.copy(
                    packetsReceived = current.packetsReceived + packetsSinceCalc,
                    packetsPerSec = pps,
                    udpReceiveFps = fps,
                    bitrateKbps = kbps,
                    jitterMs = smoothedJitter.toFloat(),
                    minInterArrivalMs = if (minDelta == 999f) 0f else minDelta,
                    avgInterArrivalMs = avgD,
                    maxInterArrivalMs = maxDelta
                )
            }

            lastCalcTime = now
            bytesSinceCalc = 0
            packetsSinceCalc = 0
        } else {
            _stats.update { current ->
                current.copy(
                    packetsReceived = current.packetsReceived + 1,
                    jitterMs = smoothedJitter.toFloat()
                )
            }
        }
    }

    @Synchronized
    fun updateQueueMetrics(
        jitterBufferFillPct: Float,
        pcmQueueFillPct: Float,
        lastSeq: Long,
        expectedSeq: Long,
        jbQueueSize: Int = 0
    ) {
        val currentFill = (jitterBufferFillPct + pcmQueueFillPct) / 2f
        totalQueueFillSum += currentFill
        queueFillSamplesCount++
        val avgFill = (totalQueueFillSum / queueFillSamplesCount).toFloat()

        if (currentFill > maxQueueFill) maxQueueFill = currentFill
        if (currentFill < minQueueFill) minQueueFill = currentFill

        _stats.update { current ->
            current.copy(
                jitterBufferFillPct = jitterBufferFillPct,
                pcmQueueFillPct = pcmQueueFillPct,
                averageQueueFillPct = avgFill,
                maximumQueueFillPct = maxQueueFill,
                minimumQueueFillPct = if (minQueueFill == 100f && currentFill == 0f) 0f else minQueueFill,
                lastPacketSequence = lastSeq,
                expectedPacketSequence = expectedSeq,
                jitterBufferQueueSize = jbQueueSize
            )
        }
    }

    fun recordPacketLost(count: Long = 1) {
        _stats.update { it.copy(packetsLost = it.packetsLost + count) }
    }

    fun recordDuplicatePacket() {
        _stats.update { it.copy(duplicatePackets = it.duplicatePackets + 1) }
    }

    fun recordOutOfOrderPacket() {
        _stats.update { it.copy(outOfOrderPackets = it.outOfOrderPackets + 1) }
    }

    fun recordInvalidPacket() {
        _stats.update { it.copy(invalidPackets = it.invalidPackets + 1) }
    }

    fun reset() {
        lastCalcTime = System.currentTimeMillis()
        bytesSinceCalc = 0
        packetsSinceCalc = 0
        lastArrivalTimestamp = 0L
        smoothedJitter = 0.0
        minDelta = 999f
        maxDelta = 0f
        sumDelta = 0f
        countDelta = 0L
        totalQueueFillSum = 0.0
        queueFillSamplesCount = 0L
        maxQueueFill = 0f
        minQueueFill = 100f
        _stats.value = ReceiveStatisticsData()
    }
}
