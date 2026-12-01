package com.skarif.kairos.util

import kotlin.coroutines.cancellation.CancellationException

/**
 * [runCatching] for suspend code. Plain `runCatching` also catches [CancellationException],
 * so a cancelled job (the user left the screen, a newer load replaced it) carries on as if
 * the call had just failed. This lets cancellation through and catches everything else.
 */
inline fun <T> runCatchingCancellable(block: () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }
