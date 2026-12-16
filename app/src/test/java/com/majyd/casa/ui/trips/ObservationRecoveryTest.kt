package com.majyd.casa.ui.trips

import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ObservationRecoveryTest {
    @Test
    fun retriesRecoverableObservationAndKeepsEmittedValue() = runTest {
        var attempts = 0
        val errors = mutableListOf<Throwable>()
        val values = flow {
            emit("valid")
            if (++attempts < 3) error("transient")
        }

        val result = ObservationRecovery.run {
            values.recover { errors += it }
        }.toList()

        assertEquals(listOf("valid", "valid", "valid"), result)
        assertEquals(2, errors.size)
        assertEquals(3, attempts)
    }

    @Test
    fun stopsAfterBoundedFailuresWithoutHanging() = runTest {
        var attempts = 0
        val errors = mutableListOf<Throwable>()
        val values = flow<String> {
            attempts++
            error("persistent")
        }

        val result = ObservationRecovery.run {
            values.recover { errors += it }
        }.toList()

        assertTrue(result.isEmpty())
        assertEquals(3, attempts)
        assertEquals(4, errors.size)
    }
}
