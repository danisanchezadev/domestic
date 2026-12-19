package com.majyd.casa.ui.trips

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TripsObservationStateTest {
    @Test
    fun observationStartsInLoadingBeforeFirstRepositoryEmission() = runTest {
        val state = flow<List<String>> { awaitCancellation() }.observeWithLoading().first()

        assertEquals(TripsObservation.Loading, state)
    }

    @Test
    fun aGenuineEmptyFirstEmissionIsLoadedRatherThanLoadingOrFailed() = runTest {
        val states = flowOf(emptyList<String>()).observeWithLoading().toList()

        assertEquals(2, states.size)
        assertEquals(TripsObservation.Loading, states[0])
        assertTrue(states[1] is TripsObservation.Loaded<*>)
        assertEquals(emptyList<String>(), (states[1] as TripsObservation.Loaded).value)
    }

    @Test
    fun aFlowThatCompletesWithoutDataDoesNotRemainLoadingForever() = runTest {
        val states = flow<String> {}.observeWithLoading().toList()

        assertEquals(listOf(TripsObservation.Loading, TripsObservation.Failed), states)
    }
}
