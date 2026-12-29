package com.dmteam.waselagent

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class WaselApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "WASEL Agent v2 Live",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "تشغيل WASEL Orb والمساعد الصوتي في الخلفية"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "wasel_agent_v2_live_channel"
    }
}
