package com.lucy.app

import android.app.Application
import com.lucy.app.core.notifications.LucyNotificationHelper
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class LucyApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        LucyNotificationHelper.ensureChannels(this)
    }
}
