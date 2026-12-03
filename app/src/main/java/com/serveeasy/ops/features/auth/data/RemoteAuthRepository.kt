package com.serveeasy.ops.features.auth.data

import com.serveeasy.ops.core.common.AppError
import com.serveeasy.ops.core.common.AppResult
import com.serveeasy.ops.features.auth.domain.AuthRepository
import com.serveeasy.ops.features.auth.domain.AuthUser
import com.serveeasy.ops.features.auth.domain.LoginResult
import com.serveeasy.ops.features.auth.domain.Role
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException
import javax.inject.Inject

class RemoteAuthRepository
    @Inject
    constructor(
        private val api: AuthApi,
    ) : AuthRepository {
        override suspend fun login(
            email: String,
            password: String,
        ): AppResult<LoginResult> =
            request {
                val response = api.login(LoginRequest(email, password))
                LoginResult(response.accessToken, response.user.toDomain())
            }

        override suspend fun currentUser(): AppResult<AuthUser> =
            request {
                api.currentUser().toDomain()
            }

        private fun UserDto.toDomain(): AuthUser = AuthUser(id, email, Role.valueOf(role))

        private suspend fun <T> request(block: suspend () -> T): AppResult<T> =
            try {
                AppResult.Success(block())
            } catch (error: HttpException) {
                val failure =
                    if (error.code() == 401) {
                        AppError.Unauthorized
                    } else {
                        AppError.Http(error.code(), error.message())
                    }
                AppResult.Failure(failure)
            } catch (error: IOException) {
                AppResult.Failure(AppError.Offline)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                AppResult.Failure(AppError.Unexpected(error))
            }
    }
