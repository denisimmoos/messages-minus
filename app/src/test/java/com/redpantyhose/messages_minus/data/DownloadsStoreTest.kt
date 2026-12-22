package com.redpantyhose.messages_minus.data

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadsStoreTest {

    private val steps = mutableListOf<String>()

    private fun publish(commit: () -> Unit = {}, write: () -> Boolean) = DownloadsStore.publish(
        write = write,
        commit = { steps += "commit"; commit() },
        discard = { steps += "discard" }
    )

    @Test
    fun writtenBytesAreCommitted() {
        assertTrue(publish { true })
        assertEquals(listOf("commit"), steps)
    }

    @Test
    fun aMissingStreamIsAFailureAndLeavesNoRow() {
        assertFalse(publish { false })
        assertEquals(listOf("discard"), steps)
    }

    @Test
    fun aFailedWriteLeavesNoPendingRow() {
        assertFalse(publish { throw IOException("disk full") })
        assertEquals(listOf("discard"), steps)
    }

    @Test
    fun aFailedCommitLeavesNoPendingRow() {
        assertFalse(publish(commit = { throw IllegalStateException() }) { true })
        assertEquals(listOf("commit", "discard"), steps)
    }

    @Test
    fun aFailedDiscardIsStillOnlyAFailedSave() {
        assertFalse(DownloadsStore.publish({ false }, {}, { throw SecurityException() }))
    }
}
