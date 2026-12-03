package com.serveeasy.ops.features.location.data

import com.google.gson.annotations.SerializedName
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.POST
import java.time.Instant
import javax.inject.Inject

data class LocationUpdate(
    @SerializedName("booking_id") val bookingId: String,
    @SerializedName("lat") val latitude: Double,
    @SerializedName("lng") val longitude: Double,
    @SerializedName("recorded_at") val recordedAt: String,
)

interface LocationApi {
    @POST("staff/location")
    suspend fun post(
        @Body update: LocationUpdate,
    )
}

class LocationRepository
    @Inject
    constructor(
        retrofit: Retrofit,
    ) {
        private val api = retrofit.create(LocationApi::class.java)

        suspend fun send(
            bookingId: String,
            latitude: Double,
            longitude: Double,
        ) {
            api.post(LocationUpdate(bookingId, latitude, longitude, Instant.now().toString()))
        }
    }
