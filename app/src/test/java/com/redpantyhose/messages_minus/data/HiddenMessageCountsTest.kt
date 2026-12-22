package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Test

class HiddenMessageCountsTest {

    @Test
    fun sumAddsArchivedAndTrashedApart() {
        val counts = listOf(HiddenMessageCounts(1, 2), HiddenMessageCounts(3, 0))
        assertEquals(HiddenMessageCounts(4, 2), HiddenMessageCounts.sum(counts))
        assertEquals(HiddenMessageCounts(0, 0), HiddenMessageCounts.sum(emptyList()))
    }
}
