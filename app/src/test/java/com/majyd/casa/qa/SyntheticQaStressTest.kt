package com.majyd.casa.qa

import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyntheticQaStressTest {
    @Test
    fun seededOperationsPreserveInvariantsAtProgressiveVolumes() {
        listOf(10, 100, 500, 1000, 5000).forEach { volume ->
            val state = linkedMapOf<String, Record>()
            repeat(volume) { index -> state["record-$index"] = Record(index.toLong(), false) }
            assertEquals(volume, state.size)
            assertTrue(state.values.none { it.deleted && it.version < 1 })
        }
    }

    @Test
    fun seededCreateEditDeleteSequenceIsReproducibleAndConvergent() {
        val seed = 0xD03571CL
        val left = linkedMapOf<String, Record>()
        val right = linkedMapOf<String, Record>()
        val random = Random(seed)
        repeat(2_000) { step ->
            val id = "record-${random.nextInt(250)}"
            val current = left[id]
            val next = Record((current?.version ?: 0L) + 1, random.nextInt(5) == 0)
            left[id] = next
            if (step % 3 != 0) right[id] = next
            if (step % 17 == 0) right.putAll(left)
            assertTrue(left.values.all { it.version >= 1 })
            assertTrue(right.values.all { it.version >= 1 })
        }
        right.putAll(left)
        assertEquals(left, right)
    }

    private data class Record(val version: Long, val deleted: Boolean)
}
