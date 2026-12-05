package com.example.elearning.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.elearning.domain.AuthError
import com.example.elearning.ui.screens.auth.AuthField
import com.example.elearning.ui.screens.auth.messageRes
import com.example.elearning.ui.theme.ElearningTheme
import com.example.elearning.ui.viewmodel.ForgotPasswordUiState
import com.example.platformaELearningowa.R

@Composable
fun ForgotPasswordScreen(state: ForgotPasswordUiState, onEmail: (String) -> Unit, onSend: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().imePadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text(stringResource(R.string.profile_back)) }
            Text(stringResource(R.string.reset_title), style = MaterialTheme.typography.titleLarge)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AuthField(state.email, onEmail, R.string.auth_email, KeyboardType.Email,
                state.validationErrors.firstOrNull(), onDone = { if (state.canSend) onSend() })
            state.error?.let { Text(stringResource(it.messageRes()), color = MaterialTheme.colorScheme.error) }
            if (state.sent) Text(stringResource(R.string.reset_success))
            Button(onClick = onSend, enabled = state.canSend, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.cooldownSeconds > 0) stringResource(R.string.reset_cooldown, state.cooldownSeconds)
                    else stringResource(R.string.reset_send))
            }
            TextButton(onClick = onBack) { Text(stringResource(R.string.reset_login)) }
        }
    }
}

@Composable
private fun ResetPreview(state: ForgotPasswordUiState) {
    ElearningTheme { ForgotPasswordScreen(state, {}, {}, {}) }
}

@Preview @Composable private fun EmptyResetPreview() = ResetPreview(ForgotPasswordUiState())
@Preview @Composable private fun SentResetPreview() = ResetPreview(ForgotPasswordUiState(sent = true, cooldownSeconds = 45))
@Preview @Composable private fun ErrorResetPreview() = ResetPreview(ForgotPasswordUiState(error = AuthError.NETWORK))
