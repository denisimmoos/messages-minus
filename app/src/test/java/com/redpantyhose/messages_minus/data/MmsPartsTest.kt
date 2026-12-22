package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** One picture deleted for good must not take the message's other pictures with it. */
class MmsPartsTest {

    private fun row(id: Long, sysId: Long = 7, hidden: Boolean = false) = MmsParts.Row(id, sysId, hidden)

    @Test
    fun aPictureWhoseMessageStaysIsHiddenAndTheMmsKept() {
        val plan = MmsParts.plan(listOf(1), listOf(row(1), row(2), row(3)))
        assertEquals(MmsParts.Plan(delete = emptyList(), hide = listOf(1)), plan)
    }

    @Test
    fun theLastPictureTakesTheMessageAndItsHiddenRowsWithIt() {
        val plan = MmsParts.plan(listOf(3), listOf(row(1, hidden = true), row(2, hidden = true), row(3)))
        assertEquals(emptyList<Long>(), plan.hide)
        assertEquals(setOf(1L, 2L, 3L), plan.delete.toSet())
    }

    @Test
    fun allPicturesAtOnceGoForGood() {
        val plan = MmsParts.plan(listOf(1, 2), listOf(row(1), row(2)))
        assertEquals(MmsParts.Plan(delete = listOf(1, 2), hide = emptyList()), plan)
    }

    @Test
    fun textsAndOtherMessagesAreDeletedAsBefore() {
        val plan = MmsParts.plan(listOf(1, 10, 20), listOf(row(1), row(2), row(20, sysId = 8)))
        assertEquals(listOf(10L, 20L), plan.delete)
        assertEquals(listOf(1L), plan.hide)
    }
}
