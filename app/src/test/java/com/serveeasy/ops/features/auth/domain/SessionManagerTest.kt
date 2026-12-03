package com.serveeasy.ops.features.auth.domain

import com.serveeasy.ops.core.security.TokenStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionManagerTest {
    private val user = AuthUser("admin-1", "admin@serveeasy.test", Role.ADMIN)

    @Test fun tokenIsRestoredAfterRestart() =
        runBlocking {
            val store = FakeTokenStore()
            SessionManager(store).signIn("token-1", user)

            val restarted = SessionManager(store)
            assertTrue(restarted.restoreToken())
            restarted.restored(user)
            assertEquals("token-1", restarted.currentToken())
            assertEquals(SessionState.SignedIn(user), restarted.state.value)
        }

    @Test fun staleUnauthorizedResponseDoesNotClearNewLogin() =
        runBlocking {
            val store = FakeTokenStore()
            val session = SessionManager(store)
            session.signIn("old-token", user)
            session.signIn("new-token", user)

            session.signOutIfCurrent("old-token")
            assertEquals("new-token", session.currentToken())
            session.signOutIfCurrent("new-token")
            assertEquals(null, session.currentToken())
            assertEquals(SessionState.SignedOut, session.state.value)
            assertFalse(SessionManager(store).restoreToken())
        }

    private class FakeTokenStore : TokenStore {
        private var value: String? = null

        override suspend fun read(): String? = value

        override suspend fun write(token: String) {
            value = token
        }

        override suspend fun clear() {
            value = null
        }
    }
}
