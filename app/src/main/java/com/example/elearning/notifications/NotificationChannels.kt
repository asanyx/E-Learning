package com.example.elearning.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.example.platformaELearningowa.R

object NotificationChannels {
    const val NEW_MATERIALS = "new_materials"

    fun create(context: Context) {
        val channel = NotificationChannel(NEW_MATERIALS, context.getString(R.string.new_materials),
            NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = context.getString(R.string.new_materials_description)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}
