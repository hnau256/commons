package org.hnau.commons.kotlin.coroutines

import kotlin.contracts.InvocationKind
import kotlin.contracts.contract
import kotlin.coroutines.cancellation.CancellationException


inline fun <T> runCatchingCancellable(
    block: () -> T,
): Result<T> {
    contract {
        callsInPlace(block, InvocationKind.AT_MOST_ONCE)
    }
    return try {
        val result = block()
        Result.success(result)
    } catch (ex: CancellationException) {
        throw ex
    } catch (th: Throwable) {
        Result.failure(th)
    }
}