package dev.controlcenter.launcher.data

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen

/**
 * DataStore reads that survive I/O errors. If reading fails before anything was emitted,
 * emit empty preferences so the screen can draw; then keep retrying (backing off up to 30 s)
 * so the flow stays live and later writes still show up. A failure after real data was
 * emitted keeps that data on screen. The backoff restarts after every successful read.
 * Other errors, including cancellation, propagate.
 */
fun Flow<Preferences>.resilient(): Flow<Preferences> = flow {
    var emitted = false
    var failures = 0L
    emitAll(
        onEach {
            emitted = true
            failures = 0
        }.retryWhen { cause, _ ->
            if (cause !is IOException) return@retryWhen false
            if (!emitted) {
                emitted = true
                emit(emptyPreferences())
            }
            delay(backoffMillis(failures++))
            true
        },
    )
}

internal fun backoffMillis(attempt: Long): Long =
    (1_000L shl attempt.coerceAtMost(5).toInt()).coerceAtMost(30_000L)
