package com.serveeasy.ops.features.auth.data

import com.google.gson.annotations.SerializedName
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface AuthApi {
    @POST("auth/login")
    suspend fun login(
        @Body request: LoginRequest,
    ): LoginResponse

    @GET("auth/me")
    suspend fun currentUser(): UserDto
}

data class LoginRequest(
    val email: String,
    val password: String,
)

data class LoginResponse(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("expires_in") val expiresIn: Int,
    val user: UserDto,
)

data class UserDto(
    val id: String,
    val email: String,
    val role: String,
)
