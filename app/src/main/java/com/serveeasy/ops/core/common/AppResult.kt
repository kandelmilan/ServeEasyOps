package com.serveeasy.ops.core.common

sealed interface AppResult<out T> {
    data class Success<T>(
        val value: T,
    ) : AppResult<T>

    data class Failure(
        val cause: AppError,
    ) : AppResult<Nothing>
}

sealed interface AppError {
    data object Unauthorized : AppError

    data object Offline : AppError

    data object InvalidTransition : AppError

    data object PendingSync : AppError

    data class Http(
        val code: Int,
        val message: String?,
    ) : AppError

    data class Unexpected(
        val cause: Throwable,
    ) : AppError
}
