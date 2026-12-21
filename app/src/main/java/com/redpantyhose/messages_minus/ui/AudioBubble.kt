package com.redpantyhose.messages_minus.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.ui.theme.incomingBubble
import com.redpantyhose.messages_minus.ui.theme.outgoingBubble
import com.redpantyhose.messages_minus.ui.theme.selectedBubble

/**
 * A received audio attachment, such as someone's voice note. The app records
 * none itself; a tap plays it in the media player, like a video.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AudioBubble(
    isMe: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit = {},
    onDoubleTap: (() -> Unit)? = null
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        color = if (isSelected) cs.selectedBubble else if (isMe) cs.outgoingBubble else cs.incomingBubble,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onLongPress, onDoubleClick = onDoubleTap)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 10.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.chat_media_audio), style = MaterialTheme.typography.bodyLarge)
        }
    }
}
