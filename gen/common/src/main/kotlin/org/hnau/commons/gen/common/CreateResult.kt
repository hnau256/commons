package org.hnau.commons.gen.common

sealed interface CreateResult<out T> {
    data class Success<T>(
        val value: T,
    ) : CreateResult<T>

    data object Deferred : CreateResult<Nothing>

    data object Error : CreateResult<Nothing>
}
