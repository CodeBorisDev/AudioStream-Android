package me.salman.audiostream.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import me.salman.audiostream.model.LogEntry
import me.salman.audiostream.model.LogLevel
import me.salman.audiostream.ui.theme.AudioStreamTheme
import me.salman.audiostream.ui.theme.Dimens
import me.salman.audiostream.ui.theme.MonospaceBody
import me.salman.audiostream.ui.theme.StatusConnected
import me.salman.audiostream.ui.theme.StatusConnecting
import me.salman.audiostream.ui.theme.StatusDisconnected
import me.salman.audiostream.ui.theme.StatusInfo
import me.salman.audiostream.ui.theme.TextMuted
import me.salman.audiostream.ui.theme.TextPrimary

@Composable
fun LogItem(
    log: LogEntry,
    modifier: Modifier = Modifier
) {
    val levelColor = when (log.level) {
        LogLevel.SUCCESS -> StatusConnected
        LogLevel.WARNING -> StatusConnecting
        LogLevel.ERROR -> StatusDisconnected
        LogLevel.INFO -> StatusInfo
        LogLevel.DEBUG -> TextMuted
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(levelColor)
        )
        Spacer(modifier = Modifier.width(Dimens.SpacingMedium))
        Text(
            text = "[${log.timestamp}]",
            style = MonospaceBody,
            color = TextMuted
        )
        Spacer(modifier = Modifier.width(Dimens.SpacingSmall))
        Text(
            text = log.message,
            style = MonospaceBody,
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Preview(showBackground = true)
@Composable
fun LogItemPreview() {
    AudioStreamTheme {
        LogItem(
            log = LogEntry(
                id = "1",
                timestamp = "19:02:15",
                message = "Connected to Desktop-PC (192.168.1.105)",
                level = LogLevel.SUCCESS
            )
        )
    }
}
