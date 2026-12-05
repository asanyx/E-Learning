package com.example.elearning.ui.screens

import androidx.core.content.edit
import android.content.ClipData
import android.content.ClipboardManager
import android.os.PersistableBundle
import com.example.elearning.data.remote.awaitValue
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.elearning.ElearningApp
import com.example.elearning.domain.notifications.shouldRequestNotificationPermission
import com.example.elearning.notifications.NotificationHelper
import com.example.platformaELearningowa.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
internal fun NotificationPermissionPrompt() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("notifications", Context.MODE_PRIVATE) }
    var visible by rememberSaveable {
        mutableStateOf(shouldRequestNotificationPermission(Build.VERSION.SDK_INT,
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED, prefs.getBoolean("alreadyAsked", false)))
    }
    if (!visible) return
    LaunchedEffect(Unit) { prefs.edit { putBoolean("alreadyAsked", true) } }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    AlertDialog(
        onDismissRequest = { visible = false },
        text = { Text(stringResource(R.string.notification_reason)) },
        confirmButton = {
            TextButton(onClick = {
                visible = false
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }) { Text(stringResource(R.string.notification_enable)) }
        },
        dismissButton = {
            TextButton(onClick = { visible = false }) { Text(stringResource(R.string.notification_later)) }
        }
    )
}

@Composable
internal fun NotificationProfileControls() {
    val context = LocalContext.current
    val manager = remember(context) { NotificationManagerCompat.from(context) }
    var enabled by remember { mutableStateOf(manager.areNotificationsEnabled()) }
    LifecycleResumeEffect(manager) {
        enabled = manager.areNotificationsEnabled()
        onPauseOrDispose {}
    }
    Text(stringResource(if (enabled) R.string.notifications_on else R.string.notifications_off))
    OutlinedButton(onClick = {
        try {
            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.settings_unavailable, Toast.LENGTH_SHORT).show()
        }
    }) { Text(stringResource(R.string.notifications_settings)) }

    if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
        val scope = rememberCoroutineScope()
        val clipLabel = stringResource(R.string.fcm_clip_label)
        val testTitle = stringResource(R.string.notification_test_title)
        val testBody = stringResource(R.string.notification_test_body)
        OutlinedButton(onClick = {
            scope.launch {
                val status = try {
                    val token = FirebaseMessaging.getInstance().token.awaitValue()
                    val clip = ClipData.newPlainText(clipLabel, token)
                    clip.description.extras = PersistableBundle().apply {
                        putBoolean("android.content.extra.IS_SENSITIVE", true)
                    }
                    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
                    R.string.fcm_copied
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    R.string.fcm_copy_failed
                }
                Toast.makeText(context, status, Toast.LENGTH_SHORT).show()
            }
        }) { Text(stringResource(R.string.fcm_copy)) }
        OutlinedButton(onClick = {
            scope.launch {
                val repository = (context.applicationContext as ElearningApp).container.courseRepository
                val course = repository.observeCourses("").first().firstOrNull() ?: return@launch
                NotificationHelper(context).showNewMaterial(course.id,
                    testTitle,
                    testBody.format(course.title))
            }
        }) { Text(stringResource(R.string.notification_test)) }
    }
}
