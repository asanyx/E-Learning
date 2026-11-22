package com.example.elearning.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.elearning.domain.notifications.MAX_TITLE_LENGTH
import com.example.elearning.domain.notifications.MAX_BODY_LENGTH
import com.example.elearning.domain.notifications.truncate
import com.example.platformaELearningowa.MainActivity
import com.example.platformaELearningowa.R

class NotificationHelper(private val context: Context) {
    companion object {
        const val COURSE_ID = "courseId"
    }

    fun showNewMaterial(courseId: String, title: String, body: String): Boolean {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false

        val intent = Intent(context, MainActivity::class.java).apply {
            data = Uri.Builder().scheme("elearning").authority("course").appendPath(courseId).build()
            putExtra(COURSE_ID, courseId)
        }
        val id = courseId.hashCode()
        val pending = PendingIntent.getActivity(context, id, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = NotificationCompat.Builder(context, NotificationChannels.NEW_MATERIALS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(truncate(title, MAX_TITLE_LENGTH))
            .setContentText(truncate(body, MAX_BODY_LENGTH))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        return try {
            manager.notify(courseId, id, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
