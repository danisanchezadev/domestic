package com.majyd.casa.sync

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeterministicConflictResolverTest {
    private val resolver = DeterministicConflictResolver()

    @Test
    fun versionWinsOverMoreRecentTimestamp() {
        assertTrue(resolver.incomingWins(2, 20, "a", 3, 10, "b"))
        assertFalse(resolver.incomingWins(3, 10, "a", 2, 20, "b"))
    }

    @Test
    fun timestampWinsWhenVersionsTie() {
        assertTrue(resolver.incomingWins(3, 10, "a", 3, 20, "b"))
        assertFalse(resolver.incomingWins(3, 20, "a", 3, 10, "b"))
    }

    @Test
    fun deviceIdBreaksCompleteTiesAndIsStable() {
        assertTrue(resolver.incomingWins(3, 20, "a", 3, 20, "b"))
        assertFalse(resolver.incomingWins(3, 20, "b", 3, 20, "a"))
        assertFalse(resolver.incomingWins(3, 20, "a", 3, 20, "a"))
    }
}
