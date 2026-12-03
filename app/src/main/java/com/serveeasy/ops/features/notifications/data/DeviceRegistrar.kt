package com.serveeasy.ops.features.notifications.data

import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.POST
import javax.inject.Inject

data class DeviceRequest(
    val token: String,
)

interface DeviceApi {
    @POST("devices")
    suspend fun register(
        @Body request: DeviceRequest,
    )
}

class DeviceRegistrar
    @Inject
    constructor(
        retrofit: Retrofit,
    ) {
        private val api = retrofit.create(DeviceApi::class.java)

        suspend fun register(token: String) {
            api.register(DeviceRequest(token))
        }
    }
