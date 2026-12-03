package com.kdvc.mobile.ui.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.kdvc.mobile.domain.model.User

/** Title plus the user's avatar; profile and logout live behind the avatar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeHeader(
    title: String,
    user: User,
    onProfileClick: () -> Unit,
) {
    TopAppBar(
        title = { Text(text = title, style = MaterialTheme.typography.headlineSmall) },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        actions = {
            IconButton(onClick = onProfileClick) {
                Avatar(
                    name = user.displayName ?: user.name,
                    picture = user.profilePicture,
                    size = 36.dp,
                )
            }
        },
    )
}
