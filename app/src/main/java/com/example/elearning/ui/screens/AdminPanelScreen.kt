package com.example.elearning.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.elearning.ui.viewmodel.AdminCatalogState
import com.example.elearning.domain.model.Course
import com.example.platformaELearningowa.R

@Composable
internal fun AdminButton(label: Int, enabled: Boolean = true, action: () -> Unit) {
    OutlinedButton(onClick = action, enabled = enabled) { Text(stringResource(label)) }
}

@Composable
internal fun LoadFailure(reload: () -> Unit) {
    Text(stringResource(R.string.admin_load_error))
    AdminButton(R.string.quiz_retry, action = reload)
}

@Composable
fun AdminPanelScreen(state: AdminCatalogState, open: (String) -> Unit, add: () -> Unit, reload: () -> Unit, back: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AdminButton(R.string.profile_back, action = back)
        Text(stringResource(R.string.admin_panel), style = MaterialTheme.typography.headlineSmall)
        AdminButton(R.string.admin_add_course, action = add)
        when {
            state.loading -> CircularProgressIndicator()
            state.loadError -> LoadFailure(reload)
            state.courses.isEmpty() -> Text(stringResource(R.string.admin_empty))
            else -> LazyColumn {
                items(state.courses, key = { it.id }) { course ->
                    TextButton(onClick = { open(course.id) }, modifier = Modifier.fillMaxWidth()) { Text(course.title) }
                }
            }
        }
    }
}

@Preview @Composable private fun EmptyAdminPanel() {
    AdminPanelScreen(AdminCatalogState(false), {}, {}, {}, {})
}
@Preview @Composable private fun CourseAdminPanel() {
    AdminPanelScreen(AdminCatalogState(false, courses = listOf(Course("abc", "Algebra", "", "Matematyka"))), {}, {}, {}, {})
}
@Preview @Composable private fun LoadingAdminPanel() { AdminPanelScreen(AdminCatalogState(), {}, {}, {}, {}) }
@Preview @Composable private fun ErrorAdminPanel() { AdminPanelScreen(AdminCatalogState(false, true), {}, {}, {}, {}) }
