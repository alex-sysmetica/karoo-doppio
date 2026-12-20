package com.alex.karoo.doppio.app

import org.junit.Assert.assertEquals
import org.junit.Test

/** What Doppio DEV says about its build: a word on Home, the whole of it in Settings. */
class DevMarkTest {
    @Test
    fun aTicketsBranchIsTheTicketOnHome() {
        val mark = DevMark("feature/KE-206-zone-bar", "1a2b3c4-dirty")
        assertEquals("DEV KE-206", mark.short)
        assertEquals("DEV KE-206-zone-bar 1a2b3c4-dirty", mark.long)
    }

    @Test
    fun aBranchWithoutATicketIsItsOwnNameCutToTheRoom() {
        assertEquals("DEV main", DevMark("main", "1a2b3c4").short)
        assertEquals("DEV ride-sim", DevMark("poc/ride-simulator", "1a2b3c4").short)
    }

    @Test
    fun aBuildOnNoBranchIsItsCommit() {
        val mark = DevMark("", "1a2b3c4-dirty")
        assertEquals("DEV 1a2b3c4", mark.short)
        assertEquals("DEV 1a2b3c4-dirty", mark.long)
    }
}
