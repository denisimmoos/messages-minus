package com.redpantyhose.messages_minus.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SimSelectionShownTest {
    private val sims = listOf(sim(1, 0), sim(2, 1))
    private fun sim(id: Int, slot: Int) = SimCard(subscriptionId = id, slotIndex = slot, carrierName = "", displayName = "", mccMnc = null, countryIso = null, embedded = false)

    @Test
    fun systemDefaultShowsAndroidsSim() {
        assertEquals(2, SimSelection.shown(SimSelection.DEFAULT_ID, sims, systemDefaultId = 2))
    }

    @Test
    fun aChosenSimWinsWhileItIsInThePhone() {
        assertEquals(1, SimSelection.shown(1, sims, systemDefaultId = 2))
        assertEquals(2, SimSelection.shown(9, sims, systemDefaultId = 2))
    }

    @Test
    fun withoutAnAnswerTheFirstSimIsShown() {
        assertEquals(1, SimSelection.shown(SimSelection.DEFAULT_ID, sims, systemDefaultId = -1))
        assertEquals(SimSelection.DEFAULT_ID, SimSelection.shown(1, emptyList(), systemDefaultId = -1))
    }
}
