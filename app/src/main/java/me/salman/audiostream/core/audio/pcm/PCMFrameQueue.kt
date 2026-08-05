package me.salman.audiostream.core.audio.pcm

import java.util.concurrent.ArrayBlockingQueue

class PCMFrameQueue(
    private val capacity: Int = 15
) {
    private val queue = ArrayBlockingQueue<PCMFrame>(capacity)

    fun offer(frame: PCMFrame): Boolean {
        if (queue.size >= capacity) {
            queue.poll() // Drop oldest frame if full to prevent latency accumulation
        }
        return queue.offer(frame)
    }

    fun poll(): PCMFrame? {
        return queue.poll()
    }

    fun clear() {
        queue.clear()
    }

    fun size(): Int {
        return queue.size
    }

    fun capacity(): Int {
        return capacity
    }

    fun fillPercentage(): Float {
        return (queue.size.toFloat() / capacity.toFloat()) * 100f
    }
}
