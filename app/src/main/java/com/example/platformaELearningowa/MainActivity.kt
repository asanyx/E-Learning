package com.example.platformaELearningowa

import android.content.Intent
import com.example.elearning.domain.notifications.parseCourseDeepLink
import com.example.elearning.notifications.NotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.elearning.ui.navigation.AppNavHost
import com.example.elearning.ui.theme.ElearningTheme

class MainActivity : ComponentActivity() {
    private val pending = MutableStateFlow<String?>(null)
    val pendingCourseId = pending.asStateFlow()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pending.value = parseCourseDeepLink(intent.getStringExtra(NotificationHelper.COURSE_ID))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(NotificationHelper.COURSE_ID, pending.value)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val source = if (savedInstanceState == null) intent.extras else savedInstanceState
        pending.value = parseCourseDeepLink(source?.getString(NotificationHelper.COURSE_ID))
        enableEdgeToEdge()
        setContent {
            ElearningTheme { AppNavHost(pendingCourseId) { pending.compareAndSet(it, null) } }
        }
    }
}
