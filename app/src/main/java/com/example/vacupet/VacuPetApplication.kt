package com.example.vacupet

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class VacuPetApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                COMMUNITY_CHANNEL_ID,
                "Avisos de Comunidad Vacupet",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Avisos sobre nuevas publicaciones de mascotas perdidas"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    companion object {
        const val COMMUNITY_CHANNEL_ID = "avisos_comunidad"
    }
}
