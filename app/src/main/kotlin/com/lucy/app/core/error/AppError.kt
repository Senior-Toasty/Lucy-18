package com.lucy.app.core.error

/**
 * Typed domain and infrastructure error model for presentation and logging boundaries.
 */
sealed interface AppError {
    val userMessage: String

    data class Validation(override val userMessage: String) : AppError
    data class FinancialRule(override val userMessage: String) : AppError
    data class Persistence(override val userMessage: String) : AppError
    data class NativeBridge(override val userMessage: String) : AppError
    data class Unexpected(override val userMessage: String) : AppError
}

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Failure(val error: AppError) : AppResult<Nothing>
}
