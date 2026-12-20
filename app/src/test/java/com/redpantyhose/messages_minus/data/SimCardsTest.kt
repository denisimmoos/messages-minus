package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SimCardsTest {

    @Test
    fun debugFakeHasTwoSimsWithDistinctIdsAndSlots() {
        val sims = SimCards.debugFake()
        assertEquals(2, sims.size)
        assertEquals(setOf(0, 1), sims.map { it.slotIndex }.toSet())
        assertEquals(2, sims.map { it.subscriptionId }.toSet().size)
        val second = sims.first { it.slotIndex == 1 }
        assertEquals(7, second.subscriptionId)
        assertEquals("Vodafone", second.carrierName)
    }
}
