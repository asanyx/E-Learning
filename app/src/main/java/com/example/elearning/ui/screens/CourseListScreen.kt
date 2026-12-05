package com.example.elearning.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.example.elearning.data.repository.CatalogSyncResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.elearning.domain.model.Course
import com.example.elearning.ui.theme.ElearningTheme
import com.example.elearning.ui.viewmodel.CourseListUiState
import com.example.platformaELearningowa.R

@Composable
fun CourseListScreen(
    uiState: CourseListUiState,
    onQueryChange: (String) -> Unit,
    onCategoryChange: (String?) -> Unit,
    onCourseClick: (String) -> Unit,
    onProgress: () -> Unit,
    onProfile: () -> Unit,
    onRefresh: () -> Unit = {},
    results: Flow<CatalogSyncResult> = emptyFlow(),
    snackbar: SnackbarHostState = remember { SnackbarHostState() }
) {
    val updatedMessage = stringResource(R.string.catalog_updated)
    val offlineMessage = stringResource(R.string.catalog_offline)
    val currentMessage = stringResource(R.string.catalog_current)
    val errorMessage = stringResource(R.string.catalog_error)
    LaunchedEffect(results, snackbar, updatedMessage, offlineMessage, currentMessage, errorMessage) {
        results.collect { result ->
            val message = when (result) {
                is CatalogSyncResult.Updated -> updatedMessage.format(result.newMaterials.size)
                CatalogSyncResult.UpToDate -> currentMessage
                CatalogSyncResult.Offline -> offlineMessage
                is CatalogSyncResult.Error, is CatalogSyncResult.Skipped -> errorMessage
            }
            snackbar.showSnackbar(message)
        }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.courses_title), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                IconButton(enabled = !uiState.refreshing, onClick = onRefresh) {
                    if (uiState.refreshing) CircularProgressIndicator(Modifier.size(22.dp))
                    else Icon(painterResource(R.drawable.ic_refresh), stringResource(R.string.catalog_refresh))
                }
                IconButton(onClick = onProgress) {
                    Icon(painterResource(R.drawable.ic_progress), stringResource(R.string.progress_title))
                }
                IconButton(onClick = onProfile) {
                    Icon(painterResource(R.drawable.ic_profile), stringResource(R.string.profile_title))
                }
            }
            OutlinedTextField(
                value = uiState.query, onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(stringResource(R.string.courses_search)) },
                trailingIcon = {
                    if (uiState.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(painterResource(R.drawable.ic_clear_search), stringResource(R.string.courses_clear))
                        }
                    }
                }
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(selected = uiState.selectedCategory == null, onClick = { onCategoryChange(null) },
                        label = { Text(stringResource(R.string.courses_all)) })
                }
                items(uiState.categories) { category ->
                    FilterChip(selected = uiState.selectedCategory == category, onClick = { onCategoryChange(category) },
                        label = { Text(category) })
                }
            }
            when {
                uiState.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
                uiState.courses.isEmpty() -> Text(stringResource(R.string.courses_empty))
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.courses, key = { it.id }) { course ->
                        Card(onClick = { onCourseClick(course.id) }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(course.title, style = MaterialTheme.typography.titleMedium)
                                Text(course.category, style = MaterialTheme.typography.labelMedium)
                                Text(course.description, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Preview(showBackground = true)
@Composable
private fun CourseListPreview() {
    val course = Course("kotlin", "Podstawy Kotlina", "Zmienne, typy i funkcje.", "Programowanie")
    ElearningTheme {
        CourseListScreen(CourseListUiState(listOf(course), listOf(course.category), isLoading = false), {}, {}, {}, {}, {})
    }
}

@Preview(showBackground = true)
@Composable
private fun EmptyCourseListPreview() {
    ElearningTheme { CourseListScreen(CourseListUiState(isLoading = false), {}, {}, {}, {}, {}) }
}
