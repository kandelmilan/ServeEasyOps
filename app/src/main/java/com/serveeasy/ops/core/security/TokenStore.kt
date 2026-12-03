package com.serveeasy.ops.core.security

interface TokenStore {
    suspend fun read(): String?

    suspend fun write(token: String)

    suspend fun clear()
}
