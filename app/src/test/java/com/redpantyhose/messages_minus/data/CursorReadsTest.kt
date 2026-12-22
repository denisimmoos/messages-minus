package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CursorReadsTest {

    @Test
    fun onePlaceholderPerValue() {
        assertEquals("", placeholders(0))
        assertEquals("?", placeholders(1))
        assertEquals("?,?,?", placeholders(3))
    }

    @Test
    fun idsBecomeQueryArguments() {
        assertArrayEquals(arrayOf("7", "42"), listOf(7L, 42L).asArgs())
    }

    @Test
    fun aChunkLeavesRoomForOtherArguments() {
        assertTrue("SQLite before Android 11 takes at most 999 arguments", ID_CHUNK < 999)
    }
}
