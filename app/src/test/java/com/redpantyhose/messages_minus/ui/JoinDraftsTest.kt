package com.redpantyhose.messages_minus.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class JoinDraftsTest {
    @Test
    fun sharedTextIsAddedToTheDraft() {
        assertEquals("draft\nshared", joinDrafts("draft", "shared"))
        assertEquals("shared", joinDrafts("", "shared"))
        assertEquals("same", joinDrafts("same", "same"))
    }
}
