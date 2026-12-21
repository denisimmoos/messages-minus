package com.redpantyhose.messages_minus.ui

import com.redpantyhose.messages_minus.data.MessageGestureAction
import org.junit.Assert.assertEquals
import org.junit.Test

class MessageGestureDragTest {
    @Test
    fun aRightwardFingerShowsTheSwipeRightAction() {
        val left = MessageGestureAction.ARCHIVE
        val right = MessageGestureAction.TRASH
        assertEquals(right, MessageGestureDrag.action(rightward = true, dragging = true, left, right))
        assertEquals(left, MessageGestureDrag.action(rightward = false, dragging = true, left, right))
        assertEquals(MessageGestureAction.OFF, MessageGestureDrag.action(rightward = false, dragging = false, left, right))
    }

    @Test
    fun everyActionHasItsOwnLabel() {
        val labels = MessageGestureAction.entries.map { it.labelRes() }
        assertEquals(labels.size, labels.toSet().size)
    }

    @Test
    fun shareIsOfferedForSeveralMessages() {
        assertEquals(true, SelectionToolbar.showShare(1))
        assertEquals(true, SelectionToolbar.showShare(3))
        assertEquals(false, SelectionToolbar.showShare(0))
    }
}
