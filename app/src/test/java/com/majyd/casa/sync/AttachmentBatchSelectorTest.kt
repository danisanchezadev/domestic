package com.majyd.casa.sync

import org.junit.Assert.assertEquals
import org.junit.Test

class AttachmentBatchSelectorTest {
    @Test
    fun batchPlanUsesOnlyTheWindowsNeededToCoverActiveAttachments() {
        assertEquals(1, AttachmentBatchPlan.rounds(0, 32, 4))
        assertEquals(1, AttachmentBatchPlan.rounds(1, 32, 4))
        assertEquals(1, AttachmentBatchPlan.rounds(32, 32, 4))
        assertEquals(2, AttachmentBatchPlan.rounds(33, 32, 4))
        assertEquals(3, AttachmentBatchPlan.rounds(96, 32, 4))
        assertEquals(4, AttachmentBatchPlan.rounds(97, 32, 4))
        assertEquals(false, AttachmentBatchPlan.isCapped(96, 32, 4))
        assertEquals(false, AttachmentBatchPlan.isCapped(97, 32, 4))
        assertEquals(true, AttachmentBatchPlan.isCapped(129, 32, 4))
    }

    @Test
    fun rotatesBoundedWindowsSoEarlyUnavailableFilesCannotStarveLaterFiles() {
        val selector = AttachmentBatchSelector()
        val starts = List(4) { selector.nextStart("home", itemCount = 70, batchSize = 32) }
        val visited = starts.flatMap { start -> (0 until 32).map { (start + it) % 70 } }.toSet()

        assertEquals(listOf(0, 32, 64, 26), starts)
        assertEquals(70, visited.size)
    }

    @Test
    fun selectionOffsetsAreIndependentPerHouseholdAndResetWhenEmpty() {
        val selector = AttachmentBatchSelector()
        assertEquals(0, selector.nextStart("home-a", 50, 32))
        assertEquals(0, selector.nextStart("home-b", 50, 32))
        assertEquals(32, selector.nextStart("home-a", 50, 32))
        selector.reset("home-a")
        assertEquals(0, selector.nextStart("home-a", 50, 32))
    }
}
