package com.serveeasy.ops.features.auth.presentation

import android.util.Patterns
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.serveeasy.ops.core.common.AppError
import com.serveeasy.ops.core.common.AppResult
import com.serveeasy.ops.features.auth.domain.AuthRepository
import com.serveeasy.ops.features.auth.domain.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isSubmitting: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class AuthViewModel
    @Inject
    constructor(
        private val repository: AuthRepository,
        val session: SessionManager,
        private val savedState: SavedStateHandle,
    ) : ViewModel() {
        private val _login = MutableStateFlow(LoginUiState(email = savedState["email"] ?: ""))
        val login = _login.asStateFlow()

        init {
            restoreSession()
        }

        fun setEmail(value: String) {
            savedState["email"] = value
            _login.value = _login.value.copy(email = value, error = null)
        }

        fun setPassword(value: String) {
            _login.value = _login.value.copy(password = value, error = null)
        }

        fun login() {
            val form = _login.value
            if (form.isSubmitting) return
            if (!Patterns.EMAIL_ADDRESS.matcher(form.email.trim()).matches()) {
                _login.value = form.copy(error = "Enter a valid email address")
                return
            }
            if (form.password.isBlank()) {
                _login.value = form.copy(error = "Enter your password")
                return
            }
            viewModelScope.launch {
                _login.value = form.copy(isSubmitting = true, error = null)
                when (val result = repository.login(form.email.trim(), form.password)) {
                    is AppResult.Success -> {
                        try {
                            session.signIn(result.value.token, result.value.user)
                            savedState["email"] = ""
                            _login.value = LoginUiState()
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            _login.value = form.copy(error = "Could not save the session. Please try again.")
                        }
                    }
                    is AppResult.Failure ->
                        _login.value =
                            form.copy(
                                error =
                                    if (result.cause ==
                                        AppError.Unauthorized
                                    ) {
                                        "Invalid email or password"
                                    } else {
                                        result.cause.message()
                                    },
                            )
                }
            }
        }

        fun restoreSession() {
            session.restoring()
            viewModelScope.launch {
                if (!session.restoreToken()) return@launch
                when (val result = repository.currentUser()) {
                    is AppResult.Success -> session.restored(result.value)
                    is AppResult.Failure ->
                        when (result.cause) {
                            AppError.Unauthorized -> session.signOut()
                            else -> session.restoreFailed(result.cause.message())
                        }
                }
            }
        }

        fun signOut() {
            viewModelScope.launch { session.signOut() }
        }

        private fun AppError.message(): String =
            when (this) {
                AppError.Unauthorized -> "Invalid or expired session"
                AppError.Offline -> "Cannot reach the server. Check your connection and try again."
                AppError.InvalidTransition -> "This booking status cannot be changed."
                AppError.PendingSync -> "Wait for the previous booking change to sync."
                is AppError.Http ->
                    when (code) {
                        400 -> "Check the information you entered."
                        403 -> "This account is not allowed to use ServeEasy Ops."
                        else -> "Server error ($code). Please try again."
                    }
                is AppError.Unexpected -> "Something went wrong. Please try again."
            }
    }
