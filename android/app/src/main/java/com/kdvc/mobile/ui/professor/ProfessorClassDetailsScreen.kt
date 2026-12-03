package com.kdvc.mobile.ui.professor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kdvc.mobile.domain.model.ClassSession
import com.kdvc.mobile.domain.model.Course
import com.kdvc.mobile.domain.model.User
import com.kdvc.mobile.ui.components.Avatar
import com.kdvc.mobile.ui.components.BluetoothPurpose
import com.kdvc.mobile.ui.components.EmptyState
import com.kdvc.mobile.ui.components.MessageEffect
import com.kdvc.mobile.ui.components.rememberBluetoothGate
import com.kdvc.mobile.ui.theme.AppColors
import com.kdvc.mobile.ui.theme.KdvcIcons
import com.kdvc.mobile.ui.theme.Spacing
import com.kdvc.mobile.util.formatClassDate
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfessorClassDetailsScreen(
    courseId: String,
    onBack: () -> Unit,
    onOpenLiveSession: () -> Unit,
    viewModel: ProfessorClassDetailsViewModel = hiltViewModel(),
) {
    val course by viewModel.course.collectAsStateWithLifecycle()
    val classes by viewModel.classes.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val starting by viewModel.starting.collectAsStateWithLifecycle()
    val openLive by viewModel.openLive.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showStart by rememberSaveable { mutableStateOf(false) }
    var showBatchAdd by rememberSaveable { mutableStateOf(false) }
    var showEdit by rememberSaveable { mutableStateOf(false) }
    var confirmDeleteCourse by rememberSaveable { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var openClassId by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDeleteClass by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmRemoveStudent by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmReleaseDevice by rememberSaveable { mutableStateOf<String?>(null) }

    val snackbar = remember { SnackbarHostState() }
    val requireBluetooth = rememberBluetoothGate(BluetoothPurpose.ADVERTISE)

    LaunchedEffect(courseId) { viewModel.load(courseId) }
    LaunchedEffect(openLive) {
        if (openLive) {
            viewModel.consumeOpenLive()
            onOpenLiveSession()
        }
    }
    MessageEffect(error, snackbar, viewModel::consumeError)
    MessageEffect(notice, snackbar, viewModel::consumeNotice)

    val liveHere = session?.courseId == courseId
    val students = course?.students.orEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(course?.name ?: "Disciplina", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Mais opções")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Exportar frequência (CSV)") },
                            onClick = {
                                menuOpen = false
                                viewModel.exportSummaryCsv(classes)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Editar disciplina") },
                            onClick = {
                                menuOpen = false
                                showEdit = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Excluir disciplina", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuOpen = false
                                confirmDeleteCourse = true
                            },
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        val current = course
        if (current == null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                if (loading) CircularProgressIndicator()
            }
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            CourseHeader(
                course = current,
                classCount = classes.size,
                liveHere = liveHere,
                starting = starting,
                onStart = { if (liveHere) onOpenLiveSession() else showStart = true },
            )
            PrimaryTabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Aulas (${classes.size})") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Alunos (${students.size})") })
            }
            when (tab) {
                0 -> ClassesTab(
                    classes = classes,
                    studentCount = students.size,
                    onOpen = { openClassId = it.id },
                    onReopen = { klass -> requireBluetooth { viewModel.reopenClass(klass.id) } },
                    onExport = viewModel::exportClassCsv,
                    onDelete = { confirmDeleteClass = it.id },
                )
                else -> StudentsTab(
                    course = current,
                    onShareCode = viewModel::shareJoinCode,
                    onRotateCode = viewModel::rotateJoinCode,
                    onAddByEmail = { showBatchAdd = true },
                    onRemove = { confirmRemoveStudent = it.id },
                    onReleaseDevice = { confirmReleaseDevice = it.id },
                )
            }
        }
    }

    if (showStart) {
        StartSessionSheet(
            onStart = { topic ->
                showStart = false
                requireBluetooth { viewModel.startNewClass(topic) }
            },
            onDismiss = { showStart = false },
        )
    }

    openClassId?.let { id ->
        val klass = classes.find { it.id == id }
        if (klass == null) {
            openClassId = null
        } else {
            ClassAttendanceSheet(
                klass = klass,
                students = students,
                onMarkPresent = { studentId -> viewModel.markPresent(klass.id, studentId) },
                onRemove = { studentId, block -> viewModel.removeAttendance(klass.id, studentId, block) },
                onDismiss = { openClassId = null },
            )
        }
    }

    if (showBatchAdd) {
        AddStudentsByEmailDialog(
            onConfirm = { emails ->
                viewModel.addStudentsByEmail(emails)
                showBatchAdd = false
            },
            onDismiss = { showBatchAdd = false },
        )
    }

    if (showEdit) {
        course?.let { current ->
            CourseFormDialog(
                title = "Editar disciplina",
                initial = current,
                saving = false,
                onConfirm = { name, description, picture, _ ->
                    viewModel.updateCourse(name, description, picture)
                    showEdit = false
                },
                onDismiss = { showEdit = false },
            )
        }
    }

    if (confirmDeleteCourse) {
        ConfirmDialog(
            title = "Excluir disciplina?",
            text = "Todas as aulas e presenças serão apagadas. Não dá para desfazer.",
            confirmLabel = "Excluir",
            onConfirm = {
                confirmDeleteCourse = false
                viewModel.deleteCourse(onDeleted = onBack)
            },
            onDismiss = { confirmDeleteCourse = false },
        )
    }

    confirmDeleteClass?.let { id ->
        ConfirmDialog(
            title = "Excluir aula?",
            text = "As presenças desta aula serão apagadas.",
            confirmLabel = "Excluir",
            onConfirm = {
                confirmDeleteClass = null
                viewModel.deleteClass(id)
            },
            onDismiss = { confirmDeleteClass = null },
        )
    }

    confirmReleaseDevice?.let { id ->
        val name = students.find { it.id == id }?.let { it.displayName ?: it.name } ?: "o aluno"
        ConfirmDialog(
            title = "Liberar troca de celular?",
            text = "Cada conta de aluno só entra em um celular. $name poderá entrar em outro; o celular atual sai da conta.",
            confirmLabel = "Liberar",
            onConfirm = {
                confirmReleaseDevice = null
                viewModel.releaseStudentDevice(id)
            },
            onDismiss = { confirmReleaseDevice = null },
        )
    }

    confirmRemoveStudent?.let { id ->
        val name = students.find { it.id == id }?.let { it.displayName ?: it.name } ?: "o aluno"
        ConfirmDialog(
            title = "Remover aluno?",
            text = "$name sairá da disciplina.",
            confirmLabel = "Remover",
            onConfirm = {
                confirmRemoveStudent = null
                viewModel.removeStudent(id)
            },
            onDismiss = { confirmRemoveStudent = null },
        )
    }
}

@Composable
private fun CourseHeader(
    course: Course,
    classCount: Int,
    liveHere: Boolean,
    starting: Boolean,
    onStart: () -> Unit,
) {
    Column(modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(name = course.name, picture = course.picture, size = 48.dp)
            Spacer(modifier = Modifier.width(Spacing.m))
            Column(modifier = Modifier.weight(1f)) {
                course.description?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "${course.students.size} alunos · $classCount aulas",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Button(
            onClick = onStart,
            enabled = !starting,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Spacing.l)
                .height(56.dp),
        ) {
            if (starting) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            } else {
                Icon(if (liveHere) KdvcIcons.Bluetooth else Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(Spacing.s))
                Text(
                    text = if (liveHere) "Voltar para a chamada" else "Iniciar chamada",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun ClassesTab(
    classes: List<ClassSession>,
    studentCount: Int,
    onOpen: (ClassSession) -> Unit,
    onReopen: (ClassSession) -> Unit,
    onExport: (ClassSession) -> Unit,
    onDelete: (ClassSession) -> Unit,
) {
    if (classes.isEmpty()) {
        EmptyState(icon = KdvcIcons.Schedule, text = "Nenhuma aula ainda.\nToque em \"Iniciar chamada\" para começar.")
        return
    }
    val sorted = remember(classes) { classes.sortedByDescending { it.date } }
    LazyColumn(
        contentPadding = PaddingValues(vertical = Spacing.s),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(sorted, key = { it.id }) { klass ->
            ClassRow(
                klass = klass,
                studentCount = studentCount,
                onClick = { onOpen(klass) },
                onReopen = { onReopen(klass) },
                onExport = { onExport(klass) },
                onDelete = { onDelete(klass) },
            )
        }
    }
}

@Composable
private fun ClassRow(
    klass: ClassSession,
    studentCount: Int,
    onClick: () -> Unit,
    onReopen: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = Spacing.l, top = Spacing.m, bottom = Spacing.m, end = Spacing.xs),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(klass.topic, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = formatClassDate(klass.date),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = "${klass.attendances.size}/$studentCount",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Opções da aula")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Reabrir chamada") },
                    leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        onReopen()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Exportar CSV") },
                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        onExport()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Excluir", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                )
            }
        }
    }
    HorizontalDivider(modifier = Modifier.padding(horizontal = Spacing.l), color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun StudentsTab(
    course: Course,
    onShareCode: () -> Unit,
    onRotateCode: () -> Unit,
    onAddByEmail: () -> Unit,
    onRemove: (User) -> Unit,
    onReleaseDevice: (User) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        modifier = Modifier.fillMaxSize(),
    ) {
        course.joinCode?.let { code ->
            item(key = "join_code") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(Spacing.l)) {
                        Text(
                            text = "Código para os alunos entrarem",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = code,
                            style = MaterialTheme.typography.headlineMedium,
                            letterSpacing = 6.sp,
                            modifier = Modifier.padding(vertical = Spacing.xs),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                            FilledTonalButton(onClick = onShareCode) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Compartilhar")
                            }
                            TextButton(onClick = onRotateCode) { Text("Gerar outro") }
                        }
                    }
                }
            }
        }
        item(key = "add_email") {
            OutlinedButton(
                onClick = onAddByEmail,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = Spacing.s),
            ) {
                Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(Spacing.s))
                Text("Adicionar por e-mail")
            }
        }
        if (course.students.isEmpty()) {
            item(key = "no_students") {
                Text(
                    text = "Nenhum aluno ainda. Compartilhe o código acima.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.s),
                )
            }
        }
        items(course.students, key = { "student_${it.id}" }) { student ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val name = student.displayName ?: student.name
                Avatar(name = name, picture = student.profilePicture, size = 36.dp)
                Spacer(modifier = Modifier.width(Spacing.m))
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = student.enrollmentId ?: student.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { onReleaseDevice(student) }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Liberar troca de celular", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onRemove(student) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Remover", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Asks only for the topic, pre-filled with today's date, then starts. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartSessionSheet(
    onStart: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val default = remember { "Aula de " + LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM")) }
    var topic by rememberSaveable { mutableStateOf(default) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.xl)
                .padding(bottom = Spacing.xl)
                .navigationBarsPadding(),
        ) {
            Text("Nova chamada", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = topic,
                onValueChange = { topic = it },
                label = { Text("Assunto da aula") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { onStart(topic.trim()) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(Spacing.s))
                Text("Começar")
            }
        }
    }
}

/** Attendance of a past class, with manual toggles. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClassAttendanceSheet(
    klass: ClassSession,
    students: List<User>,
    onMarkPresent: (String) -> Unit,
    onRemove: (studentId: String, block: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val presentIds = remember(klass.attendances) { klass.attendances.map { it.studentId }.toSet() }
    var removing by remember { mutableStateOf<User?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = Spacing.xl)) {
            Text(klass.topic, style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "${formatClassDate(klass.date)} · ${presentIds.size}/${students.size} presentes",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyColumn(
            contentPadding = PaddingValues(Spacing.l),
            modifier = Modifier.navigationBarsPadding(),
        ) {
            items(students, key = { it.id }) { student ->
                val present = student.id in presentIds
                StudentToggleRow(
                    student = student,
                    present = present,
                    blocked = student.id in klass.blockedStudentIds,
                    onToggle = { if (present) removing = student else onMarkPresent(student.id) },
                )
            }
        }
    }
    removing?.let { student ->
        RemoveAttendanceDialog(
            student = student,
            onRemove = { block ->
                removing = null
                onRemove(student.id, block)
            },
            onDismiss = { removing = null },
        )
    }
}

@Composable
internal fun StudentToggleRow(
    student: User,
    present: Boolean,
    blocked: Boolean,
    onToggle: () -> Unit,
) {
    val name = student.displayName ?: student.name
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = Spacing.s, horizontal = Spacing.s),
    ) {
        Avatar(name = name, picture = student.profilePicture, size = 36.dp)
        Spacer(modifier = Modifier.width(Spacing.m))
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            student.enrollmentId?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (blocked) {
                Text("Bloqueado nesta aula", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
            }
        }
        if (present) {
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                tint = AppColors.Success,
                modifier = Modifier.padding(end = Spacing.s),
            )
        }
        Switch(checked = present, onCheckedChange = { onToggle() })
    }
}

/** Asked when the teacher turns a present student off: remove only, or remove and block. */
@Composable
internal fun RemoveAttendanceDialog(
    student: User,
    onRemove: (block: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Remover presença?") },
        text = {
            Text(
                "${student.displayName ?: student.name} deixará de constar como presente. " +
                    "Se bloquear, o aluno não poderá registrar presença de novo nesta aula " +
                    "(você ainda pode marcá-lo manualmente).",
            )
        },
        confirmButton = {
            Row {
                TextButton(onClick = { onRemove(false) }) { Text("Remover") }
                TextButton(onClick = { onRemove(true) }) {
                    Text("Remover e bloquear", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@Composable
internal fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}
