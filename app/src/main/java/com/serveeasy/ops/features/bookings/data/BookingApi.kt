package com.serveeasy.ops.features.bookings.data

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.Path
import retrofit2.http.Query

interface BookingApi {
    @GET("admin/bookings")
    suspend fun list(
        @Query("q") query: String?,
        @Query("status") status: String?,
        @Query("from") from: String?,
        @Query("to") to: String?,
        @Query("page") page: Int,
    ): BookingPageDto

    @GET("admin/bookings/{id}")
    suspend fun get(
        @Path("id") id: String,
    ): BookingDto

    @PATCH("admin/bookings/{id}/status")
    suspend fun changeStatus(
        @Path("id") id: String,
        @Body change: ChangeStatusRequest,
    ): BookingDto
}

data class BookingPageDto(
    val items: List<BookingDto>,
    val page: Int,
    val total: Int,
    val totalPages: Int,
)

data class BookingDto(
    val id: String,
    val customerName: String,
    val serviceName: String,
    val address: String,
    val date: String,
    val slot: String,
    val notes: String,
    val status: String,
    val version: Int,
    val statusHistory: List<StatusChangeDto>,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

data class StatusChangeDto(
    val status: String,
    val changedAt: String,
)

data class ChangeStatusRequest(
    val status: String,
    val expectedVersion: Int,
)
