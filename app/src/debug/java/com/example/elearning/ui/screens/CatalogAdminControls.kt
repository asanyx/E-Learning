package com.example.elearning.ui.screens

import com.example.elearning.ElearningApp
import android.content.pm.ApplicationInfo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.example.elearning.data.remote.DebugCatalogAdmin
import com.example.platformaELearningowa.R
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun CatalogAdminControls(host: SnackbarHostState) {
    val context = LocalContext.current
    if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    fun run(success: Int = R.string.admin_done, operation: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            val status = try {
                operation()
                success
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: FirebaseFirestoreException) {
                if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) R.string.admin_denied
                else R.string.admin_error
            } catch (_: Exception) {
                R.string.admin_error
            } finally {
                busy = false
            }
            host.showSnackbar(context.getString(status))
        }
    }
    OutlinedButton(enabled = !busy, onClick = { run { DebugCatalogAdmin().uploadSeed() } }) { Text(stringResource(R.string.admin_seed)) }
    OutlinedButton(enabled = !busy, onClick = { run { DebugCatalogAdmin().addExample() } }) { Text(stringResource(R.string.admin_example)) }
    OutlinedButton(enabled = !busy, onClick = {
        run(R.string.catalog_sync_enqueued) {
            (context.applicationContext as ElearningApp).container.catalogSyncScheduler.runNow()
        }
    }) { Text(stringResource(R.string.catalog_sync_now)) }
}
