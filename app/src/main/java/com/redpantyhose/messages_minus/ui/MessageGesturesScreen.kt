package com.redpantyhose.messages_minus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.redpantyhose.messages_minus.R
import com.redpantyhose.messages_minus.data.MessageGestureAction
import com.redpantyhose.messages_minus.ui.theme.LocalReduceMotion
import com.redpantyhose.messages_minus.ui.theme.Motion
import com.redpantyhose.messages_minus.ui.theme.motionTween

/**
 * Settings › Chats › Message gestures (#33): swipe left, swipe right and
 * double-tap on a message bubble, built like the chat swipe page.
 */
@Composable
internal fun MessageGesturesScreen(
    swipeLeft: MessageGestureAction,
    swipeRight: MessageGestureAction,
    doubleTap: MessageGestureAction,
    onSwipeLeftChange: (MessageGestureAction) -> Unit,
    onSwipeRightChange: (MessageGestureAction) -> Unit,
    onDoubleTapChange: (MessageGestureAction) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var picking by remember { mutableStateOf<MessageGestureSlot?>(null) }

    SettingsScaffold(
        title = stringResource(R.string.message_gestures_title),
        onBack = onBack
    ) {
        SettingsGroup {
            SettingsRow(
                position = RowPosition.FIRST,
                title = stringResource(R.string.swipe_left_title),
                subtitle = stringResource(swipeLeft.labelRes()),
                onClick = { picking = MessageGestureSlot.SWIPE_LEFT },
                trailing = { ChangeAffordance() },
                preview = { MessageGesturePreview(MessageGestureSlot.SWIPE_LEFT, swipeLeft) }
            )
            SettingsRow(
                position = RowPosition.MIDDLE,
                title = stringResource(R.string.swipe_right_title),
                subtitle = stringResource(swipeRight.labelRes()),
                onClick = { picking = MessageGestureSlot.SWIPE_RIGHT },
                trailing = { ChangeAffordance() },
                preview = { MessageGesturePreview(MessageGestureSlot.SWIPE_RIGHT, swipeRight) }
            )
            SettingsRow(
                position = RowPosition.LAST,
                title = stringResource(R.string.message_gesture_double_tap),
                subtitle = stringResource(doubleTap.labelRes()),
                onClick = { picking = MessageGestureSlot.DOUBLE_TAP },
                trailing = { ChangeAffordance() },
                preview = { MessageGesturePreview(MessageGestureSlot.DOUBLE_TAP, doubleTap) }
            )
        }
        SettingsFooter(stringResource(R.string.message_gestures_footer))
    }

    picking?.let { slot ->
        val (current, title, onChange) = when (slot) {
            MessageGestureSlot.SWIPE_LEFT -> Triple(swipeLeft, R.string.swipe_left_title, onSwipeLeftChange)
            MessageGestureSlot.SWIPE_RIGHT -> Triple(swipeRight, R.string.swipe_right_title, onSwipeRightChange)
            MessageGestureSlot.DOUBLE_TAP -> Triple(doubleTap, R.string.message_gesture_double_tap, onDoubleTapChange)
        }
        MessageGestureDialog(
            title = stringResource(title),
            current = current,
            onPick = { onChange(it); picking = null },
            onDismiss = { picking = null }
        )
    }
}

internal enum class MessageGestureSlot { SWIPE_LEFT, SWIPE_RIGHT, DOUBLE_TAP }

@Composable
internal fun MessageGestureDialog(
    title: String,
    current: MessageGestureAction,
    onPick: (MessageGestureAction) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                MessageGestureAction.entries.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(selected = current == option, onClick = { onPick(option) })
                            .heightIn(min = A11y.MIN_TOUCH_DP.dp)
                    ) {
                        RadioButton(selected = current == option, onClick = null)
                        if (option != MessageGestureAction.OFF) {
                            Icon(
                                painter = option.painter(),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 12.dp).size(20.dp)
                            )
                        }
                        Text(
                            text = stringResource(option.labelRes()),
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
        }
    )
}

/**
 * A mock bubble showing what the gesture will do: for a swipe, the colour
 * block the real swipe uncovers on the physical side it uncovers; for the
 * double-tap, the action's icon beside the bubble.
 */
@Composable
internal fun MessageGesturePreview(slot: MessageGestureSlot, action: MessageGestureAction) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val radius = SettingsLayout.PREVIEW_RADIUS
    val blockOnPhysicalRight = when (slot) {
        MessageGestureSlot.SWIPE_LEFT -> SwipeDirection.LEFT.revealedSide() == RevealSide.RIGHT
        MessageGestureSlot.SWIPE_RIGHT -> SwipeDirection.RIGHT.revealedSide() == RevealSide.RIGHT
        MessageGestureSlot.DOUBLE_TAP -> null
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (blockOnPhysicalRight == null) Arrangement.Center else Arrangement.Start,
        modifier = Modifier
            .fillMaxWidth()
            .height(SettingsLayout.PREVIEW_HEIGHT)
            .background(
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                RoundedCornerShape(radius)
            )
    ) {
        val blockFirst = blockOnPhysicalRight != null && blockOnPhysicalRight == isRtl
        if (blockFirst) GestureBlock(action, onPhysicalRight = blockOnPhysicalRight == true, isRtl = isRtl)
        Box(
            Modifier
                .then(if (blockOnPhysicalRight == null) Modifier else Modifier.weight(1f))
                .padding(horizontal = SettingsLayout.PREVIEW_GAP)
        ) {
            MockBubble()
        }
        if (blockOnPhysicalRight == null && action != MessageGestureAction.OFF) {
            Icon(
                painter = action.painter(),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(SettingsLayout.SWIPE_ICON_SIZE)
            )
        }
        if (blockOnPhysicalRight != null && !blockFirst) {
            GestureBlock(action, onPhysicalRight = blockOnPhysicalRight, isRtl = isRtl)
        }
    }
}

@Composable
internal fun MockBubble() {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Box(
            Modifier.width(110.dp).height(8.dp)
                .background(MaterialTheme.colorScheme.onSurfaceVariant, RoundedCornerShape(2.dp))
        )
        Box(
            Modifier.width(72.dp).height(8.dp)
                .background(MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(2.dp))
        )
    }
}

@Composable
internal fun GestureBlock(action: MessageGestureAction, onPhysicalRight: Boolean, isRtl: Boolean) {
    val radius = SettingsLayout.PREVIEW_RADIUS
    val roundStart = onPhysicalRight == isRtl
    val shape = if (roundStart) {
        RoundedCornerShape(topStart = radius, bottomStart = radius)
    } else {
        RoundedCornerShape(topEnd = radius, bottomEnd = radius)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(SettingsLayout.PREVIEW_BLOCK_WIDTH)
            .fillMaxHeight()
            .background(action.background(), shape)
    ) {
        if (action != MessageGestureAction.OFF) {
            Icon(
                painter = action.painter(),
                contentDescription = null,
                tint = action.tint(),
                modifier = Modifier.size(SettingsLayout.SWIPE_ICON_SIZE)
            )
        }
    }
}

/**
 * A message bubble that can be swiped. A direction set to None, or any swipe
 * while messages are selected, does not move at all. The bubble always slides
 * back: Trash and Archive remove the message through [onSwipe] instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MessageSwipeBox(
    swipeLeft: MessageGestureAction,
    swipeRight: MessageGestureAction,
    enabled: Boolean,
    onSwipe: (MessageGestureAction) -> Unit,
    content: @Composable () -> Unit
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = LocalHapticFeedback.current
    val latestOnSwipe by rememberUpdatedState(onSwipe)
    val state = rememberSwipeToDismissBoxState(
        positionalThreshold = { total -> total * SettingsLayout.SWIPE_COMMIT_FRACTION }
    )
    val startToEnd = if (SwipeToDismissBoxValue.StartToEnd.travelsRight(isRtl)) swipeRight else swipeLeft
    val endToStart = if (SwipeToDismissBoxValue.EndToStart.travelsRight(isRtl)) swipeRight else swipeLeft

    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = enabled && startToEnd != MessageGestureAction.OFF,
        enableDismissFromEndToStart = enabled && endToStart != MessageGestureAction.OFF,
        backgroundContent = {
            // The live drag is classified by the raw offset sign, which is
            // physical: StartToEnd is a rightward finger in every layout.
            val direction = state.dismissDirection
            val action = MessageGestureDrag.action(
                rightward = direction == SwipeToDismissBoxValue.StartToEnd,
                dragging = direction != SwipeToDismissBoxValue.Settled,
                left = swipeLeft,
                right = swipeRight
            )
            val bg by animateColorAsState(
                action.background(),
                motionTween(LocalReduceMotion.current, Motion.DURATION_SHORT4),
                label = "messageSwipe"
            )
            val iconOnPhysicalLeft = direction == SwipeToDismissBoxValue.StartToEnd
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = when {
                    iconOnPhysicalLeft != isRtl -> Arrangement.Start
                    else -> Arrangement.End
                },
                modifier = Modifier
                    .fillMaxSize()
                    .background(bg)
                    .padding(horizontal = SettingsLayout.SWIPE_ICON_INSET)
            ) {
                if (action != MessageGestureAction.OFF) {
                    val label = stringResource(action.labelRes())
                    if (!iconOnPhysicalLeft != isRtl) {
                        Text(label, color = action.tint(), style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(8.dp))
                    }
                    Icon(action.painter(), contentDescription = null, tint = action.tint())
                    if (iconOnPhysicalLeft != isRtl) {
                        Spacer(Modifier.width(8.dp))
                        Text(label, color = action.tint(), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    ) {
        content()
    }

    LaunchedEffect(state.targetValue) {
        if (state.targetValue != SwipeToDismissBoxValue.Settled) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
    LaunchedEffect(state.currentValue) {
        val value = state.currentValue
        if (value != SwipeToDismissBoxValue.Settled) {
            val action = if (value.travelsRight(isRtl)) swipeRight else swipeLeft
            state.snapTo(SwipeToDismissBoxValue.Settled)
            latestOnSwipe(action)
        }
    }
}

/** Which configured action a live drag shows. */
internal object MessageGestureDrag {
    fun action(
        rightward: Boolean,
        dragging: Boolean,
        left: MessageGestureAction,
        right: MessageGestureAction
    ): MessageGestureAction = when {
        !dragging -> MessageGestureAction.OFF
        rightward -> right
        else -> left
    }
}

fun MessageGestureAction.labelRes(): Int = when (this) {
    MessageGestureAction.OFF -> R.string.swipe_action_off
    MessageGestureAction.COPY -> R.string.icon_copy
    MessageGestureAction.FORWARD -> R.string.chat_forward
    MessageGestureAction.SHARE -> R.string.chat_share
    MessageGestureAction.ARCHIVE -> R.string.access_archive
    MessageGestureAction.TRASH -> R.string.message_gesture_trash
    MessageGestureAction.LOCK_UNLOCK -> R.string.message_gesture_lock_unlock
    MessageGestureAction.DETAILS -> R.string.message_gesture_details
}

@Composable
private fun MessageGestureAction.painter(): Painter = when (this) {
    MessageGestureAction.FORWARD -> painterResource(R.drawable.ic_forward)
    MessageGestureAction.COPY -> rememberVectorPainter(Icons.Rounded.ContentCopy)
    MessageGestureAction.SHARE -> rememberVectorPainter(Icons.Rounded.Share)
    MessageGestureAction.ARCHIVE -> rememberVectorPainter(Icons.Rounded.Archive)
    MessageGestureAction.TRASH, MessageGestureAction.OFF -> rememberVectorPainter(Icons.Rounded.Delete)
    MessageGestureAction.LOCK_UNLOCK -> rememberVectorPainter(Icons.Rounded.Lock)
    MessageGestureAction.DETAILS -> rememberVectorPainter(Icons.Rounded.Info)
}

@Composable
private fun MessageGestureAction.background(): Color = when (this) {
    MessageGestureAction.OFF -> Color.Transparent
    MessageGestureAction.TRASH -> MaterialTheme.colorScheme.error
    MessageGestureAction.ARCHIVE -> MaterialTheme.colorScheme.secondaryContainer
    MessageGestureAction.COPY -> MaterialTheme.colorScheme.primaryContainer
    MessageGestureAction.FORWARD, MessageGestureAction.SHARE -> MaterialTheme.colorScheme.tertiaryContainer
    MessageGestureAction.LOCK_UNLOCK, MessageGestureAction.DETAILS -> MaterialTheme.colorScheme.surfaceVariant
}

@Composable
private fun MessageGestureAction.tint(): Color = when (this) {
    MessageGestureAction.OFF -> Color.Transparent
    MessageGestureAction.TRASH -> MaterialTheme.colorScheme.onError
    MessageGestureAction.ARCHIVE -> MaterialTheme.colorScheme.onSecondaryContainer
    MessageGestureAction.COPY -> MaterialTheme.colorScheme.onPrimaryContainer
    MessageGestureAction.FORWARD, MessageGestureAction.SHARE -> MaterialTheme.colorScheme.onTertiaryContainer
    MessageGestureAction.LOCK_UNLOCK, MessageGestureAction.DETAILS -> MaterialTheme.colorScheme.onSurfaceVariant
}
