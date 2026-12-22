package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DatabaseFilesTest {

    @Test
    fun aFullyFoldedLogLeavesNothingBehind() {
        assertTrue(DatabaseFiles.isFolded(busy = 0, logPages = 12, foldedPages = 12))
        assertTrue("no write-ahead log at all", DatabaseFiles.isFolded(busy = 0, logPages = -1, foldedPages = -1))
    }

    @Test
    fun aBusyOrPartialFoldIsNotACompleteCopy() {
        assertFalse(DatabaseFiles.isFolded(busy = 1, logPages = 12, foldedPages = 12))
        assertFalse(DatabaseFiles.isFolded(busy = 0, logPages = 12, foldedPages = 7))
    }
}
