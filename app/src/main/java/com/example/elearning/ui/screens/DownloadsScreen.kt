package com.example.elearning.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.elearning.domain.download.formatBytes
import com.example.elearning.ui.viewmodel.DownloadsUiState
import com.example.platformaELearningowa.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

// Pusty identyfikator oznacza potwierdzenie usunięcia wszystkich plików.
@Composable
fun DownloadsScreen(
    state: DownloadsUiState, onBack: () -> Unit, onOpen: (String) -> Unit, onWifiOnly: (Boolean) -> Unit,
    onReload: () -> Unit, confirmation: String?, onConfirmRequest: (String?) -> Unit,
    onDelete: (String?) -> Unit, errors: Flow<Unit> = emptyFlow()
) {
    val host = remember { SnackbarHostState() }
    val message = stringResource(R.string.downloads_delete_error)
    LaunchedEffect(errors, message) { errors.collect { host.showSnackbar(message) } }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text(stringResource(R.string.profile_back)) }
                Text(stringResource(R.string.downloads_title), style = MaterialTheme.typography.titleLarge)
            }
            when {
                state.isLoading -> CircularProgressIndicator()
                state.loadError -> ErrorState(stringResource(R.string.downloads_load_error), onReload)
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Text(stringResource(R.string.downloads_space, formatBytes(state.totalBytes)))
                        Text(stringResource(R.string.downloads_files, state.fileCount))
                        Row(Modifier.fillMaxWidth().toggleable(state.wifiOnly, role = Role.Switch, onValueChange = onWifiOnly),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.downloads_wifi), Modifier.weight(1f))
                            Switch(state.wifiOnly, onCheckedChange = null)
                        }
                        OutlinedButton(onClick = { onConfirmRequest("") }, enabled = state.fileCount > 0) {
                            Text(stringResource(R.string.downloads_delete_all))
                        }
                    }
                    if (state.fileCount == 0) item { Text(stringResource(R.string.downloads_empty)) }
                    state.groups.forEach { group ->
                        item { Text(group.courseTitle, style = MaterialTheme.typography.titleMedium) }
                        items(group.files, key = { it.row.id }) { file ->
                            val row = file.row
                            val video = row.type == "VIDEO"
                            Row(Modifier.fillMaxWidth().clickable { onOpen(row.id) }, verticalAlignment = Alignment.CenterVertically) {
                                Icon(painterResource(if (video) R.drawable.ic_detail_video else R.drawable.ic_detail_pdf),
                                    stringResource(if (video) R.string.detail_video else R.string.detail_pdf))
                                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                                    Text(row.title)
                                    Text(file.bytes?.let { formatBytes(it) } ?: stringResource(R.string.missing_file))
                                }
                                TextButton(onClick = { onConfirmRequest(row.id) }) { Text(stringResource(R.string.remove_download)) }
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(host, Modifier.align(Alignment.BottomCenter))
    }
    if (confirmation != null) {
        AlertDialog(onDismissRequest = { onConfirmRequest(null) },
            title = { Text(stringResource(if (confirmation.isEmpty()) R.string.downloads_confirm_all else R.string.confirm_remove)) },
            confirmButton = { TextButton(onClick = { onDelete(confirmation.ifEmpty { null }) }) { Text(stringResource(R.string.quiz_yes)) } },
            dismissButton = { TextButton(onClick = { onConfirmRequest(null) }) { Text(stringResource(R.string.cancel_download)) } })
    }
}

@Preview(showBackground = true)
@Composable
private fun DownloadsPreview() {
    DownloadsScreen(DownloadsUiState(isLoading = false), {}, {}, {}, {}, null, {}, {})
}
