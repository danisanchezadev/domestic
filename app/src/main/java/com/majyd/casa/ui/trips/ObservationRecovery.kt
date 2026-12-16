package com.majyd.casa.ui.trips

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.retryWhen

internal object ObservationRecovery {
    const val maxRetries = 2L

    fun <T> Flow<T>.recover(onFailure: suspend (Throwable) -> Unit): Flow<T> = retryWhen { error, attempt ->
        onFailure(error)
        if (error is CancellationException) throw error
        if (attempt < maxRetries) {
            delay(100L * (attempt + 1))
            true
        } else {
            false
        }
    }.catch { error -> onFailure(error) }
}
