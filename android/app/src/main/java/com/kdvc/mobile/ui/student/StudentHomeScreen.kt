package com.kdvc.mobile.ui.student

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kdvc.mobile.attendance.ActiveClass
import com.kdvc.mobile.attendance.ScanStatus
import com.kdvc.mobile.domain.model.Course
import com.kdvc.mobile.domain.model.User
import com.kdvc.mobile.ui.components.BluetoothPurpose
import com.kdvc.mobile.ui.components.Chip
import com.kdvc.mobile.ui.components.ChipIcon
import com.kdvc.mobile.ui.components.CodeInputDialog
import com.kdvc.mobile.ui.components.CourseCard
import com.kdvc.mobile.ui.components.EmptyState
import com.kdvc.mobile.ui.components.HomeHeader
import com.kdvc.mobile.ui.components.MessageEffect
import com.kdvc.mobile.ui.components.ProfileSheet
import com.kdvc.mobile.ui.components.rememberBluetoothGate
import com.kdvc.mobile.ui.theme.AppColors
import com.kdvc.mobile.ui.theme.KdvcIcons
import com.kdvc.mobile.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentHomeScreen(
    onOpenCourse: (String) -> Unit,
    onProfileUpdated: (User) -> Unit,
    onLogout: () -> Unit,
    sessionUser: User,
    viewModel: StudentHomeViewModel = hiltViewModel(),
) {
    val courses by viewModel.courses.collectAsStateWithLifecycle()
    val activeClasses by viewModel.activeClasses.collectAsStateWithLifecycle()
    val registeredIds by viewModel.registeredIds.collectAsStateWithLifecycle()
    val blockedIds by viewModel.blockedIds.collectAsStateWithLifecycle()
    val registering by viewModel.registering.collectAsStateWithLifecycle()
    val scanStatus by viewModel.scanStatus.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val joining by viewModel.joining.collectAsStateWithLifecycle()
    val joinSucceeded by viewModel.joinSucceeded.collectAsStateWithLifecycle()
    val codeBusy by viewModel.codeBusy.collectAsStateWithLifecycle()
    val codeSucceeded by viewModel.codeSucceeded.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()

    var showProfile by rememberSaveable { mutableStateOf(false) }
    var enrollmentPromptDismissed by rememberSaveable { mutableStateOf(false) }
    var showJoinDialog by rememberSaveable { mutableStateOf(false) }
    var showCodeDialog by rememberSaveable { mutableStateOf(false) }
    var askedBluetooth by rememberSaveable { mutableStateOf(false) }

    val snackbar = remember { SnackbarHostState() }
    val requireBluetooth = rememberBluetoothGate(BluetoothPurpose.SCAN)

    // Ask for Bluetooth once per visit; scanning itself follows screen visibility.
    LaunchedEffect(Unit) {
        if (!askedBluetooth) {
            askedBluetooth = true
            requireBluetooth { viewModel.onVisible() }
        }
    }
    LifecycleStartEffect(Unit) {
        viewModel.onVisible()
        onStopOrDispose { viewModel.onHidden() }
    }

    LaunchedEffect(joinSucceeded) {
        if (joinSucceeded) {
            showJoinDialog = false
            viewModel.consumeJoinSucceeded()
        }
    }
    LaunchedEffect(codeSucceeded) {
        if (codeSucceeded) {
            showCodeDialog = false
            viewModel.consumeCodeSucceeded()
        }
    }
    MessageEffect(error, snackbar, viewModel::consumeError)
    MessageEffect(notice, snackbar, viewModel::consumeNotice)

    val profileUser = currentUser ?: sessionUser
    val coursesById = remember(courses) { courses.associateBy { it.id } }
    val live = remember(activeClasses) { activeClasses.values.sortedBy { it.topic } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            HomeHeader(title = "Minhas aulas", user = profileUser, onProfileClick = { showProfile = true })
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showJoinDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Entrar em turma") },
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
                if (live.isEmpty()) {
                    item(key = "searching") {
                        SearchingCard(
                            status = scanStatus,
                            onEnableBluetooth = { requireBluetooth { viewModel.onVisible() } },
                            onEnterCode = { showCodeDialog = true },
                        )
                    }
                } else {
                    items(live, key = { "live_${it.classId}" }) { active ->
                        LiveClassCard(
                            active = active,
                            courseName = coursesById[active.courseId]?.name,
                            registered = active.courseId in registeredIds,
                            blocked = active.courseId in blockedIds,
                            busy = active.courseId in registering,
                            onRegister = { viewModel.registerPresence(active.courseId) },
                        )
                    }
                }

                if (courses.isNotEmpty()) {
                    item(key = "courses_header") {
                        Text(
                            text = "Disciplinas",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = Spacing.s),
                        )
                    }
                }
                items(courses, key = { it.id }) { course ->
                    CourseRow(
                        course = course,
                        live = course.id in activeClasses,
                        registered = course.id in registeredIds,
                        onClick = { onOpenCourse(course.id) },
                    )
                }
                if (courses.isEmpty() && !refreshing) {
                    item(key = "empty") {
                        EmptyState(
                            icon = KdvcIcons.School,
                            text = "Você ainda não está em nenhuma disciplina.\n" +
                                "Toque em \"Entrar em turma\" e digite o código do professor.",
                            modifier = Modifier.height(320.dp),
                        )
                    }
                }
            }
        }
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

    if (profileUser.enrollmentId.isNullOrBlank() && !enrollmentPromptDismissed && !showProfile) {
        EnrollmentPrompt(
            onSave = {
                viewModel.saveEnrollmentId(it, onProfileUpdated)
                enrollmentPromptDismissed = true
            },
            onDismiss = { enrollmentPromptDismissed = true },
        )
    }

    if (showJoinDialog) {
        CodeInputDialog(
            title = "Entrar em turma",
            description = "Digite o código de 7 caracteres informado pelo professor.",
            length = 7,
            numeric = false,
            busy = joining,
            confirmLabel = "Entrar",
            onConfirm = viewModel::joinByCode,
            onDismiss = { showJoinDialog = false },
        )
    }

    if (showCodeDialog) {
        CodeInputDialog(
            title = "Código da chamada",
            description = "Digite os 6 números que aparecem na tela do professor.",
            length = 6,
            numeric = true,
            busy = codeBusy,
            confirmLabel = "Registrar",
            onConfirm = viewModel::registerByCode,
            onDismiss = { showCodeDialog = false },
        )
    }
}

@Composable
private fun LiveClassCard(
    active: ActiveClass,
    courseName: String?,
    registered: Boolean,
    blocked: Boolean,
    busy: Boolean,
    onRegister: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (registered) AppColors.SuccessContainer else MaterialTheme.colorScheme.primaryContainer,
        contentColor = if (registered) AppColors.OnSuccessContainer else MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(Spacing.xl)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(KdvcIcons.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(Spacing.xs))
                Text("Aula acontecendo agora", style = MaterialTheme.typography.labelMedium)
            }
            Text(
                text = courseName ?: active.topic,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(top = Spacing.s),
            )
            if (courseName != null) {
                Text(text = active.topic, style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(modifier = Modifier.height(Spacing.l))
            if (registered) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = AppColors.Success)
                    Spacer(modifier = Modifier.width(Spacing.s))
                    Text("Presença registrada", style = MaterialTheme.typography.titleMedium)
                }
            } else if (blocked) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.width(Spacing.s))
                    Text(
                        "O professor removeu sua presença nesta aula",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            } else {
                Button(
                    onClick = onRegister,
                    enabled = !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Marcar presença", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchingCard(
    status: ScanStatus,
    onEnableBluetooth: () -> Unit,
    onEnterCode: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(Spacing.l)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (status == ScanStatus.Scanning) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        KdvcIcons.Bluetooth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(modifier = Modifier.width(Spacing.m))
                Text(
                    text = when (status) {
                        ScanStatus.Scanning -> "Procurando aula por perto…"
                        ScanStatus.Off -> "Ligue o Bluetooth para encontrar a aula"
                        is ScanStatus.Failed -> "Não foi possível procurar pelo Bluetooth"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (status != ScanStatus.Scanning) {
                    TextButton(onClick = onEnableBluetooth) { Text("Ativar") }
                }
                TextButton(onClick = onEnterCode) { Text("Digitar código") }
            }
        }
    }
}

@Composable
private fun CourseRow(
    course: Course,
    live: Boolean,
    registered: Boolean,
    onClick: () -> Unit,
) {
    CourseCard(
        course = course,
        onClick = onClick,
        badge = when {
            registered -> {
                {
                    Chip(
                        text = "Presente",
                        containerColor = AppColors.SuccessContainer,
                        contentColor = AppColors.OnSuccessContainer,
                        icon = { ChipIcon(Icons.Default.CheckCircle) },
                    )
                }
            }
            live -> {
                {
                    Chip(
                        text = "Ao vivo",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        icon = { ChipIcon(KdvcIcons.Bluetooth) },
                    )
                }
            }
            else -> null
        },
    )
}

@Composable
private fun EnrollmentPrompt(
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var input by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Qual sua matrícula?") },
        text = {
            Column {
                Text(
                    text = "Ela aparece para o professor junto com sua presença.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.filter(Char::isDigit) },
                    label = { Text("Matrícula") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.m),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(input) }, enabled = input.isNotBlank()) { Text("Salvar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Agora não") }
        },
    )
}
