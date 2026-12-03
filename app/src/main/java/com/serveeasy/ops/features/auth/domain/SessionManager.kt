package com.serveeasy.ops.features.auth.domain

import com.serveeasy.ops.core.security.TokenStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SessionState {
    data object Loading : SessionState

    data object SignedOut : SessionState

    data class SignedIn(
        val user: AuthUser,
    ) : SessionState

    data class RestoreError(
        val message: String,
    ) : SessionState
}

@Singleton
class SessionManager
    @Inject
    constructor(
        private val tokenStore: TokenStore,
    ) {
        private val mutex = Mutex()
        private val _state = MutableStateFlow<SessionState>(SessionState.Loading)
        val state = _state.asStateFlow()

        @Volatile private var token: String? = null

        fun currentToken(): String? = token

        fun restoring() {
            _state.value = SessionState.Loading
        }

        suspend fun restoreToken(): Boolean =
            mutex.withLock {
                try {
                    token = tokenStore.read()
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    tokenStore.clear()
                    token = null
                }
                if (token == null) _state.value = SessionState.SignedOut
                token != null
            }

        suspend fun signIn(
            value: String,
            user: AuthUser,
        ) = mutex.withLock {
            tokenStore.write(value)
            token = value
            _state.value = SessionState.SignedIn(user)
        }

        fun restored(user: AuthUser) {
            _state.value = SessionState.SignedIn(user)
        }

        fun restoreFailed(message: String) {
            _state.value = SessionState.RestoreError(message)
        }

        suspend fun signOut() =
            mutex.withLock {
                token = null
                tokenStore.clear()
                _state.value = SessionState.SignedOut
            }

        suspend fun signOutIfCurrent(failedToken: String) =
            mutex.withLock {
                if (token == failedToken) {
                    token = null
                    tokenStore.clear()
                    _state.value = SessionState.SignedOut
                }
            }
    }
