package com.serveeasy.ops.features.auth.domain

data class AuthUser(
    val id: String,
    val email: String,
    val role: Role,
)

enum class Role { ADMIN, STAFF }
