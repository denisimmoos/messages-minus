package com.redpantyhose.messages_minus.ui.previews

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.redpantyhose.messages_minus.data.MessageGestureAction
import com.redpantyhose.messages_minus.ui.GestureBlock
import com.redpantyhose.messages_minus.ui.MessageGestureDialog
import com.redpantyhose.messages_minus.ui.MockBubble
import com.redpantyhose.messages_minus.ui.MessageGesturePreview
import com.redpantyhose.messages_minus.ui.MessageGestureSlot
import com.redpantyhose.messages_minus.ui.MessageGesturesScreen
import com.redpantyhose.messages_minus.ui.MessageSwipeBox

/** Settings › Chats › Message gestures (#33) and the swipeable bubble at rest. */
@PreviewLightDark
@Preview(name = "Message gestures page", showBackground = true, widthDp = 380, heightDp = 640)
@Composable
private fun MessageGesturesScreenPreview() {
    Stage {
        MessageGesturesScreen(
            swipeLeft = MessageGestureAction.ARCHIVE,
            swipeRight = MessageGestureAction.TRASH,
            doubleTap = MessageGestureAction.SHARE,
            onSwipeLeftChange = {},
            onSwipeRightChange = {},
            onDoubleTapChange = {},
            onBack = {}
        )
    }
}

@PreviewLightDark
@Preview(name = "Message gesture previews", showBackground = true, widthDp = 380)
@Composable
private fun MessageGesturePreviewGrid() {
    Stage {
        Column {
            for (slot in MessageGestureSlot.entries) {
                for (action in MessageGestureAction.entries) {
                    MessageGesturePreview(slot, action)
                }
            }
        }
    }
}

@PreviewLightDark
@Preview(name = "Message gesture picker", showBackground = true, widthDp = 380, heightDp = 640)
@Composable
private fun MessageGestureDialogPreview() {
    Stage {
        MessageGestureDialog(
            title = "Swipe left",
            current = MessageGestureAction.ARCHIVE,
            onPick = {},
            onDismiss = {}
        )
    }
}

@PreviewLightDark
@Preview(name = "Swipeable message", showBackground = true, widthDp = 380)
@Composable
private fun MessageSwipeBoxPreview() {
    Stage {
        MessageSwipeBox(
            swipeLeft = MessageGestureAction.ARCHIVE,
            swipeRight = MessageGestureAction.TRASH,
            enabled = true,
            onSwipe = {}
        ) {
            Text("Table booked for 4 people")
        }
    }
}

@PreviewLightDark
@Preview(name = "Message gesture parts", showBackground = true, widthDp = 380)
@Composable
private fun MessageGesturePartsPreview() {
    Stage {
        Row(Modifier.height(84.dp)) {
            MockBubble()
            GestureBlock(
                MessageGestureAction.TRASH, onPhysicalRight = true, isRtl = false
            )
        }
    }
}
