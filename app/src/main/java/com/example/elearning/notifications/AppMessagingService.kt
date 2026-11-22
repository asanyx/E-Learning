package com.example.elearning.notifications

import android.util.Log
import com.example.elearning.domain.notifications.parseNewMaterialMessage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class AppMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val notification = parseNewMaterialMessage(message.data, message.notification?.title, message.notification?.body)
        if (FirebaseAuth.getInstance().currentUser == null || notification == null) {
            Log.w("AppMessagingService", "Pominięto wiadomość o nowych materiałach")
            return
        }
        NotificationHelper(this).showNewMaterial(notification.courseId, notification.title, notification.body)
    }

    override fun onNewToken(token: String) {
        // Wysyłka z konsoli Firebase nie wymaga rejestrowania tokenu na serwerze.
    }
}
