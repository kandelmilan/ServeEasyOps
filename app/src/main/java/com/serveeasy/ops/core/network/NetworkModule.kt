package com.serveeasy.ops.core.network

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.serveeasy.ops.BuildConfig
import com.serveeasy.ops.features.auth.domain.SessionManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides @Singleton
    fun okHttpClient(
        session: SessionManager,
        @ApplicationContext context: Context,
    ): OkHttpClient =
        OkHttpClient
            .Builder()
            .pingInterval(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val token = session.currentToken()
                val request =
                    chain
                        .request()
                        .newBuilder()
                        .apply {
                            if (token != null) header("Authorization", "Bearer $token")
                        }.build()
                val response =
                    try {
                        chain.proceed(request)
                    } catch (error: IOException) {
                        reportApiFailure(context, request.method, request.url.encodedPath, error)
                        throw error
                    }
                if (response.code >= 500) {
                    reportApiFailure(
                        context,
                        request.method,
                        request.url.encodedPath,
                        IOException("HTTP ${response.code}"),
                    )
                }
                if (response.code == 401 && token != null) {
                    // OkHttp interceptors run off the main thread; clear only the token that failed.
                    runBlocking { session.signOutIfCurrent(token) }
                }
                response
            }.build()

    private fun reportApiFailure(
        context: Context,
        method: String,
        path: String,
        error: Exception,
    ) {
        if (FirebaseApp.getApps(context).isEmpty()) return
        FirebaseCrashlytics.getInstance().recordException(
            IOException("API $method $path failed: ${error.message}", error),
        )
    }

    @Provides @Singleton
    fun retrofit(client: OkHttpClient): Retrofit =
        Retrofit
            .Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
}
