package com.serveeasy.ops.features.auth.data

import com.serveeasy.ops.features.auth.domain.AuthRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {
    @Binds abstract fun repository(implementation: RemoteAuthRepository): AuthRepository

    companion object {
        @Provides fun api(retrofit: Retrofit): AuthApi = retrofit.create(AuthApi::class.java)
    }
}
