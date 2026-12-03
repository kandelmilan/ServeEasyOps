package com.serveeasy.ops

import android.app.Application
import android.os.StrictMode
import com.serveeasy.ops.features.notifications.data.OpsMessagingService
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class ServeEasyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        OpsMessagingService.createChannels(this)
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy
                    .Builder()
                    .detectAll()
                    .penaltyLog()
                    .build(),
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy
                    .Builder()
                    .detectLeakedClosableObjects()
                    .penaltyLog()
                    .build(),
            )
        }
    }
}
