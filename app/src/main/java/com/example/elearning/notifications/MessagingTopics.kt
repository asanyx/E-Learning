package com.example.elearning.notifications

import android.util.Log
import com.example.elearning.data.remote.awaitValue
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.dropWhile

internal fun interface TopicSubscription {
    suspend fun setSubscribed(subscribed: Boolean)
}

internal object MessagingTopics : TopicSubscription {
    const val TOPIC_NEW_MATERIALS = "new_materials"

    override suspend fun setSubscribed(subscribed: Boolean) {
        try {
            val messaging = FirebaseMessaging.getInstance()
            val task = if (subscribed) messaging.subscribeToTopic(TOPIC_NEW_MATERIALS)
                else messaging.unsubscribeFromTopic(TOPIC_NEW_MATERIALS)
            task.awaitValue()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Log.w("MessagingTopics", "Nie udało się zmienić subskrypcji tematu")
        }
    }
}

internal suspend fun syncMaterialTopic(userIds: Flow<String?>, topic: TopicSubscription) {
    userIds.dropWhile { it == null }.distinctUntilChanged().collectLatest { uid ->
        topic.setSubscribed(uid != null)
    }
}
