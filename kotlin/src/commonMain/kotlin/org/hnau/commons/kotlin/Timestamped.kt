package org.hnau.commons.kotlin

import kotlinx.serialization.Serializable
import kotlin.time.Instant

@Serializable
data class Timestamped<out T>(
    val timestamp: Instant,
    val value: T,
) {

    inline fun <O> map(
        transform: (T) -> O,
    ): Timestamped<O> = Timestamped(
        timestamp = timestamp,
        value = transform(value),
    )
}
