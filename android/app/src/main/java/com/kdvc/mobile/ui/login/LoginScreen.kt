package com.kdvc.mobile.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import com.kdvc.mobile.ui.theme.KdvcIcons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.kdvc.mobile.domain.model.User
import com.kdvc.mobile.ui.theme.AppColors

@Composable
fun LoginScreen(
    onLoggedIn: (User) -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(state.loggedInUser) {
        state.loggedInUser?.let {
            onLoggedIn(it)
            viewModel.consumeLogin()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = AppColors.Background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(60.dp))
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .background(AppColors.PrimaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = KdvcIcons.School,
                    contentDescription = null,
                    tint = AppColors.Primary,
                    modifier = Modifier.size(64.dp),
                )
            }
            Spacer(modifier = Modifier.height(32.dp))
            Text(
                text = "Keep Daily",
                style = MaterialTheme.typography.displaySmall,
                color = AppColors.OnBackground,
            )
            Text(
                text = "Virtual Check-in",
                style = MaterialTheme.typography.displaySmall,
                color = AppColors.Primary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "KDVC",
                style = MaterialTheme.typography.labelMedium,
                color = AppColors.Outline,
                letterSpacing = 4.sp,
            )
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Gestão simplificada de presença para\naulas presenciais.",
                style = MaterialTheme.typography.bodyLarge,
                color = AppColors.OnSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.weight(1f))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                color = AppColors.Surface,
                shadowElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Acesse sua conta institucional",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppColors.OnSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = { viewModel.signIn(context) },
                        enabled = !state.loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                    ) {
                        if (state.loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = AppColors.Primary,
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = null,
                                tint = AppColors.Primary,
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Entrar com Google", color = AppColors.Primary)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Versão 1.0.0",
                style = MaterialTheme.typography.labelMedium,
                color = AppColors.Outline,
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    state.error?.let { message ->
        AlertDialog(
            onDismissRequest = viewModel::consumeLoginError,
            confirmButton = {
                TextButton(onClick = viewModel::consumeLoginError) {
                    Text("OK")
                }
            },
            title = { Text("Erro no login") },
            text = { Text(message) },
        )
    }
}
