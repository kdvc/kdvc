package com.kdvc.mobile.ui.professor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kdvc.mobile.domain.model.User
import com.kdvc.mobile.ui.components.Chip
import com.kdvc.mobile.ui.components.ChipIcon
import com.kdvc.mobile.ui.components.CourseCard
import com.kdvc.mobile.ui.components.EmptyState
import com.kdvc.mobile.ui.components.HomeHeader
import com.kdvc.mobile.ui.components.MessageEffect
import com.kdvc.mobile.ui.components.ProfileSheet
import com.kdvc.mobile.ui.theme.KdvcIcons
import com.kdvc.mobile.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfessorHomeScreen(
    onOpenCourse: (String) -> Unit,
    onOpenLiveSession: () -> Unit,
    onProfileUpdated: (User) -> Unit,
    onLogout: () -> Unit,
    sessionUser: User,
    viewModel: ProfessorHomeViewModel = hiltViewModel(),
) {
    val courses by viewModel.courses.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()

    var showProfile by rememberSaveable { mutableStateOf(false) }
    var showCreateCourse by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    MessageEffect(error, snackbar, viewModel::consumeError)
    MessageEffect(notice, snackbar, viewModel::consumeNotice)

    val profileUser = currentUser ?: sessionUser

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            HomeHeader(title = "Minhas disciplinas", user = profileUser, onProfileClick = { showProfile = true })
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateCourse = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Nova disciplina") },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
                modifier = Modifier.fillMaxSize(),
            ) {
                session?.let { live ->
                    item(key = "live_banner") {
                        LiveBanner(
                            courseName = courses.find { it.id == live.courseId }?.name,
                            topic = live.classSession.topic,
                            onClick = onOpenLiveSession,
                        )
                    }
                }
                items(courses, key = { it.id }) { course ->
                    CourseCard(
                        course = course,
                        subtitle = "${course.students.size} alunos",
                        onClick = { onOpenCourse(course.id) },
                        badge = if (session?.courseId == course.id) {
                            {
                                Chip(
                                    text = "Chamada ativa",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    icon = { ChipIcon(KdvcIcons.Bluetooth) },
                                )
                            }
                        } else {
                            null
                        },
                    )
                }
                if (courses.isEmpty() && !refreshing) {
                    item(key = "empty") {
                        EmptyState(
                            icon = KdvcIcons.School,
                            text = "Nenhuma disciplina ainda.\nToque em \"Nova disciplina\" para criar a primeira.",
                            modifier = Modifier.height(320.dp),
                        )
                    }
                }
            }
        }
    }

    if (showCreateCourse) {
        CourseFormDialog(
            title = "Nova disciplina",
            initial = null,
            saving = false,
            onConfirm = { name, description, picture, schedules ->
                viewModel.createCourse(name, description, picture, schedules, emptyList())
                showCreateCourse = false
            },
            onDismiss = { showCreateCourse = false },
        )
    }

    if (showProfile) {
        ProfileSheet(
            user = profileUser,
            onSave = { form ->
                viewModel.saveProfile(
                    displayName = form.displayName,
                    enrollmentId = form.enrollmentId,
                    profilePicture = form.profilePicture,
                    onDone = onProfileUpdated,
                )
                showProfile = false
            },
            onLogout = onLogout,
            onDismiss = { showProfile = false },
        )
    }
}

@Composable
private fun LiveBanner(
    courseName: String?,
    topic: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(Spacing.l),
        ) {
            Icon(KdvcIcons.Bluetooth, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(Spacing.m))
            Column(modifier = Modifier.weight(1f)) {
                Text("Chamada em andamento", style = MaterialTheme.typography.titleMedium)
                Text(listOfNotNull(courseName, topic).joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Abrir")
        }
    }
}
