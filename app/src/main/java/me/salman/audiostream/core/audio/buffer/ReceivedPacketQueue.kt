package me.salman.audiostream.core.audio.buffer

import me.salman.audiostream.core.audio.model.AudioPacket
import java.util.concurrent.ArrayBlockingQueue

class ReceivedPacketQueue(
    capacity: Int = 200
) {
    private val queue = ArrayBlockingQueue<AudioPacket>(capacity)

    fun offer(packet: AudioPacket): Boolean {
        return queue.offer(packet)
    }

    fun poll(): AudioPacket? {
        return queue.poll()
    }

    fun clear() {
        queue.clear()
    }

    fun size(): Int {
        return queue.size
    }

    fun capacity(): Int {
        return 200
    }

    fun fillPercentage(): Float {
        return (queue.size.toFloat() / 200f) * 100f
    }
}
