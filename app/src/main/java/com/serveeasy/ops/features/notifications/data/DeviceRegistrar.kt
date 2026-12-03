package com.serveeasy.ops.features.notifications.data

import dagger.Lazy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
        retrofit: Lazy<Retrofit>,
    ) {
        private val api by lazy { retrofit.get().create(DeviceApi::class.java) }

        suspend fun register(token: String) {
            withContext(Dispatchers.IO) { api.register(DeviceRequest(token)) }
        }
    }
