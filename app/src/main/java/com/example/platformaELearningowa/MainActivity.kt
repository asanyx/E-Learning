package com.example.platformaELearningowa

import android.content.Intent
import com.example.elearning.domain.notifications.parseCourseDeepLink
import com.example.elearning.notifications.NotificationHelper
import androidx.activity.viewModels
import com.example.elearning.ui.viewmodel.DeepLinkViewModel
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.elearning.ui.navigation.AppNavHost
import com.example.elearning.ui.theme.ElearningTheme

class MainActivity : ComponentActivity() {
    private val deepLinks: DeepLinkViewModel by viewModels()

    private fun receive(intent: Intent) {
        parseCourseDeepLink(intent.getStringExtra(NotificationHelper.COURSE_ID))?.let(deepLinks::receive)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receive(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) receive(intent)
        (application as com.example.elearning.ElearningApp).container.foregroundCatalogSync.start()
        enableEdgeToEdge()
        setContent {
            ElearningTheme { AppNavHost(deepLinks) }
        }
    }
}
