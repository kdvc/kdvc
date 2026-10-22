package com.kdvc.mobile.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.kdvc.mobile.ui.login.LoginScreen
import com.kdvc.mobile.ui.navigation.KdvcNavHost
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme

@Composable
fun KdvcApp(
    sessionViewModel: SessionViewModel = hiltViewModel(),
) {
    val state by sessionViewModel.state.collectAsStateWithLifecycle()

    when (val current = state) {
        is SessionState.Loading -> LoadingScreen()
        is SessionState.LoggedOut -> LoginScreen(
            onLoggedIn = sessionViewModel::onLoggedIn,
        )
        is SessionState.LoggedIn -> KdvcNavHost(
            user = current.user,
            onProfileUpdated = sessionViewModel::onProfileUpdated,
            onLogout = sessionViewModel::logout,
        )
    }
}

@Composable
private fun LoadingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}
