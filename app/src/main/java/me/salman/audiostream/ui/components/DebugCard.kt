package me.salman.audiostream.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import me.salman.audiostream.core.audio.decoder.DecoderStatisticsData
import me.salman.audiostream.core.audio.playback.PlaybackStatisticsData
import me.salman.audiostream.core.network.receiver.ReceiveStatisticsData
import me.salman.audiostream.ui.theme.AudioStreamTheme
import me.salman.audiostream.ui.theme.BlueAccent
import me.salman.audiostream.ui.theme.DarkOutline
import me.salman.audiostream.ui.theme.DarkSurface
import me.salman.audiostream.ui.theme.Dimens
import me.salman.audiostream.ui.theme.TextPrimary

@Composable
fun DebugCard(
    modifier: Modifier = Modifier,
    receiveStats: ReceiveStatisticsData = ReceiveStatisticsData(),
    decoderStats: DecoderStatisticsData = DecoderStatisticsData(),
    playbackStats: PlaybackStatisticsData = PlaybackStatisticsData()
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        border = BorderStroke(1.dp, BlueAccent.copy(alpha = 0.5f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.SpacingNormal)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.BugReport,
                    contentDescription = null,
                    tint = BlueAccent,
                    modifier = Modifier.padding(end = Dimens.SpacingSmall)
                )
                Text(
                    text = "End-to-End Pipeline & Spike Diagnostics",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            }

            Spacer(modifier = Modifier.height(Dimens.SpacingSmall))
            HorizontalDivider(color = DarkOutline.copy(alpha = 0.4f))
            Spacer(modifier = Modifier.height(Dimens.SpacingSmall))

            // User-Requested Inter-Arrival Min/Avg/Max & Spike Metrics
            MetricRow(
                label = "Inter-Arrival Delta",
                value = "Min: ${String.format("%.1f", receiveStats.minInterArrivalMs)} | Avg: ${String.format("%.1f", receiveStats.avgInterArrivalMs)} | Max: ${String.format("%.1f", receiveStats.maxInterArrivalMs)} ms",
                isHighlighted = receiveStats.maxInterArrivalMs > 35f
            )
            MetricRow(label = "UDP Receive Thread FPS", value = "${String.format("%.1f", receiveStats.udpReceiveFps)} fps", isHighlighted = true)
            MetricRow(label = "Decoder FPS", value = "${String.format("%.1f", decoderStats.decoderFps)} fps", isHighlighted = true)
            MetricRow(label = "Max Decode Latency", value = "${String.format("%.2f", decoderStats.maxDecodeLatencyMs)} ms", isHighlighted = decoderStats.maxDecodeLatencyMs > 5f)
            MetricRow(label = "AudioTrack Writes/sec", value = "${String.format("%.1f", playbackStats.audioTrackWritesPerSec)} writes/sec", isHighlighted = true)
            MetricRow(label = "AudioTrack Write Duration", value = "${String.format("%.2f", playbackStats.audioTrackWriteDurationMs)} ms")
            MetricRow(label = "Worst Write Duration", value = "${String.format("%.2f", playbackStats.maxWriteDurationMs)} ms", isHighlighted = playbackStats.maxWriteDurationMs > 10f)
            MetricRow(label = "Out-of-Order Packets", value = "${receiveStats.outOfOrderPackets}", isHighlighted = receiveStats.outOfOrderPackets > 0)

            Spacer(modifier = Modifier.height(Dimens.SpacingSmall))
            HorizontalDivider(color = DarkOutline.copy(alpha = 0.4f))
            Spacer(modifier = Modifier.height(Dimens.SpacingSmall))

            // Queue Size Metrics
            MetricRow(label = "Receive Queue Size", value = "${receiveStats.jitterBufferQueueSize} pkts")
            MetricRow(label = "Decode Queue Size", value = "${decoderStats.decodeQueueSize} pkts")
            MetricRow(label = "PCM Queue Size", value = "${playbackStats.pcmQueueSize} frames", isHighlighted = true)

            Spacer(modifier = Modifier.height(Dimens.SpacingSmall))
            HorizontalDivider(color = DarkOutline.copy(alpha = 0.4f))
            Spacer(modifier = Modifier.height(Dimens.SpacingSmall))

            // Receiver & Network Metrics
            MetricRow(label = "Packets Received", value = "${receiveStats.packetsReceived}")
            MetricRow(label = "Receiving Rate", value = "${receiveStats.packetsPerSec} pkts/sec")
            MetricRow(label = "Network Bitrate", value = "${String.format("%.1f", receiveStats.bitrateKbps)} kbps")
            MetricRow(label = "Network Jitter", value = "${String.format("%.2f", receiveStats.jitterMs)} ms")
            MetricRow(label = "Packets Lost", value = "${receiveStats.packetsLost}")

            Spacer(modifier = Modifier.height(Dimens.SpacingSmall))
            HorizontalDivider(color = DarkOutline.copy(alpha = 0.4f))
            Spacer(modifier = Modifier.height(Dimens.SpacingSmall))

            // Buffer & Sequence Metrics
            MetricRow(label = "Jitter Buffer Fill", value = "${String.format("%.1f", receiveStats.jitterBufferFillPct)}%", isHighlighted = true)
            MetricRow(label = "PCM Queue Fill", value = "${String.format("%.1f", receiveStats.pcmQueueFillPct)}%", isHighlighted = true)
            MetricRow(label = "Average Queue Fill", value = "${String.format("%.1f", receiveStats.averageQueueFillPct)}%")
            MetricRow(label = "Last Packet Sequence", value = "#${receiveStats.lastPacketSequence}")
            MetricRow(label = "Expected Packet Sequence", value = "#${receiveStats.expectedPacketSequence}")
        }
    }
}

@Preview(showBackground = true)
@Composable
fun DebugCardPreview() {
    AudioStreamTheme {
        DebugCard()
    }
}
