package me.salman.audiostream.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Router
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import me.salman.audiostream.core.LatencyFormatter
import me.salman.audiostream.model.ConnectionState
import me.salman.audiostream.model.ServerInfo
import me.salman.audiostream.ui.theme.AudioStreamTheme
import me.salman.audiostream.ui.theme.DarkOutline
import me.salman.audiostream.ui.theme.DarkSurface
import me.salman.audiostream.ui.theme.DarkSurfaceVariant
import me.salman.audiostream.ui.theme.Dimens
import me.salman.audiostream.ui.theme.StatusConnected
import me.salman.audiostream.ui.theme.StatusConnecting
import me.salman.audiostream.ui.theme.StatusDisconnected
import me.salman.audiostream.ui.theme.TextPrimary

@Composable
fun StatusCard(
    connectionState: ConnectionState,
    currentDevice: String,
    serverInfo: ServerInfo,
    modifier: Modifier = Modifier
) {
    val statusColor by animateColorAsState(
        targetValue = when (connectionState) {
            ConnectionState.CONNECTED, ConnectionState.STREAMING -> StatusConnected
            ConnectionState.CONNECTING, ConnectionState.SEARCHING, ConnectionState.RECONNECTING -> StatusConnecting
            ConnectionState.DISCONNECTED, ConnectionState.CONNECTION_LOST, ConnectionState.FAILED -> StatusDisconnected
        },
        label = "StatusBadgeColor"
    )

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        border = BorderStroke(1.dp, DarkOutline.copy(alpha = 0.6f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.SpacingNormal)
        ) {
            // Header: Server & Connection Status
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(DarkSurfaceVariant)
                ) {
                    Icon(
                        imageVector = Icons.Default.Router,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(Dimens.IconSizeNormal)
                    )
                }
                Spacer(modifier = Modifier.width(Dimens.SpacingMedium))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AudioStream Server",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(Dimens.StatusIndicatorSize)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(modifier = Modifier.width(Dimens.SpacingSmall))
                        Text(
                            text = connectionState.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(Dimens.SpacingNormal))
            HorizontalDivider(color = DarkOutline.copy(alpha = 0.4f))
            Spacer(modifier = Modifier.height(Dimens.SpacingMedium))

            // Metrics rows
            MetricRow(label = "Current Device", value = currentDevice, isHighlighted = true)
            MetricRow(
                label = "Latency",
                value = if (connectionState == ConnectionState.CONNECTED || connectionState == ConnectionState.STREAMING)
                    LatencyFormatter.formatLatency(serverInfo.latencyMs) else "--"
            )
            MetricRow(label = "Audio Codec", value = serverInfo.codec)
            MetricRow(label = "Sample Rate", value = serverInfo.sampleRate)
            MetricRow(label = "Protocol", value = serverInfo.protocol)
        }
    }
}

@Preview(showBackground = true)
@Composable
fun StatusCardPreview() {
    AudioStreamTheme {
        StatusCard(
            connectionState = ConnectionState.CONNECTED,
            currentDevice = "Desktop-PC (192.168.1.105)",
            serverInfo = ServerInfo()
        )
    }
}
