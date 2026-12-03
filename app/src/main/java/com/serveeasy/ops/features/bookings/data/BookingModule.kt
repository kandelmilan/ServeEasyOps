package com.serveeasy.ops.features.bookings.data

import com.serveeasy.ops.features.bookings.domain.BookingRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit

@Module
@InstallIn(SingletonComponent::class)
abstract class BookingModule {
    @Binds abstract fun repository(implementation: CachedBookingRepository): BookingRepository

    companion object {
        @Provides fun api(retrofit: Retrofit): BookingApi = retrofit.create(BookingApi::class.java)
    }
}
