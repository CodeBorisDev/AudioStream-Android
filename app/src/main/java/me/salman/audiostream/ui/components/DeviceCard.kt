package me.salman.audiostream.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Laptop
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.Router
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import me.salman.audiostream.core.LatencyFormatter
import me.salman.audiostream.model.Device
import me.salman.audiostream.model.DeviceType
import me.salman.audiostream.ui.theme.AudioStreamTheme
import me.salman.audiostream.ui.theme.BlueAccent
import me.salman.audiostream.ui.theme.DarkOutline
import me.salman.audiostream.ui.theme.DarkSurface
import me.salman.audiostream.ui.theme.DarkSurfaceVariant
import me.salman.audiostream.ui.theme.Dimens
import me.salman.audiostream.ui.theme.StatusConnected
import me.salman.audiostream.ui.theme.StatusDisconnected
import me.salman.audiostream.ui.theme.TextMuted
import me.salman.audiostream.ui.theme.TextPrimary
import me.salman.audiostream.ui.theme.TextSecondary

@Composable
fun DeviceCard(
    device: Device,
    onSelect: (Device) -> Unit,
    modifier: Modifier = Modifier,
    onDelete: ((Device) -> Unit)? = null
) {
    val icon = when (device.type) {
        DeviceType.DESKTOP -> Icons.Default.DesktopWindows
        DeviceType.LAPTOP -> Icons.Default.Laptop
        DeviceType.SERVER -> Icons.Default.Router
        DeviceType.UNKNOWN -> Icons.Default.QuestionMark
    }

    val isOnline = device.status.equals("Online", ignoreCase = true) || device.status.equals("Connected", ignoreCase = true)
    val statusColor = if (isOnline) StatusConnected else StatusDisconnected

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (device.isSelected) DarkSurfaceVariant else DarkSurface
        ),
        border = BorderStroke(
            width = if (device.isSelected) 2.dp else 1.dp,
            color = if (device.isSelected) BlueAccent else DarkOutline.copy(alpha = 0.5f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = Dimens.SpacingSmall)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.SpacingNormal)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(if (device.isSelected) BlueAccent.copy(alpha = 0.2f) else DarkSurfaceVariant)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (device.isSelected) BlueAccent else TextPrimary,
                        modifier = Modifier.size(Dimens.IconSizeNormal)
                    )
                }

                Spacer(modifier = Modifier.width(Dimens.SpacingMedium))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "${device.ipAddress}:${device.port}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Spacer(modifier = Modifier.width(Dimens.SpacingSmall))
                        Text(
                            text = device.status,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor
                        )
                    }
                    Spacer(modifier = Modifier.height(Dimens.SpacingXSmall))
                    Text(
                        text = LatencyFormatter.formatLatency(device.pingMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }

            Spacer(modifier = Modifier.height(Dimens.SpacingMedium))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (onDelete != null) {
                    IconButton(onClick = { onDelete(device) }) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Delete Device",
                            tint = TextMuted
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                OutlinedButton(
                    onClick = { onSelect(device) },
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (device.isSelected) BlueAccent else Color.Transparent,
                        contentColor = if (device.isSelected) Color.White else BlueAccent
                    ),
                    border = BorderStroke(1.dp, BlueAccent),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text(
                        text = if (device.isSelected) "Selected" else "Select & Connect",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun DeviceCardPreview() {
    AudioStreamTheme {
        DeviceCard(
            device = Device(
                id = "1",
                name = "Gaming Laptop",
                ipAddress = "192.168.1.120",
                port = 5000,
                status = "Online",
                pingMs = 4,
                type = DeviceType.LAPTOP,
                isSelected = true
            ),
            onSelect = {}
        )
    }
}
