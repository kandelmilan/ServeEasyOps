package com.serveeasy.ops.features.auth.domain

import com.serveeasy.ops.core.common.AppResult

interface AuthRepository {
    suspend fun login(
        email: String,
        password: String,
    ): AppResult<LoginResult>

    suspend fun currentUser(): AppResult<AuthUser>
}

data class LoginResult(
    val token: String,
    val user: AuthUser,
)
