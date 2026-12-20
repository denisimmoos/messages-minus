package com.redpantyhose.messages_minus.ui.previews

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.redpantyhose.messages_minus.ui.VoiceBubble
import com.redpantyhose.messages_minus.ui.theme.MessagesTheme

@PreviewLightDark
@Composable
private fun IncomingVoiceBubblePreview() {
    MessagesTheme(mode = "system") {
        VoiceBubble(uri = "content://preview/voice-incoming", isMe = false)
    }
}

@PreviewLightDark
@Composable
private fun OutgoingVoiceBubbleWithCaptionPreview() {
    MessagesTheme(mode = "system") {
        VoiceBubble(
            uri = "content://preview/voice-outgoing",
            isMe = true,
            body = androidx.compose.ui.text.AnnotatedString("Listen to this"),
        )
    }
}
