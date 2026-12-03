package com.kdvc.mobile.ui.professor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kdvc.mobile.attendance.SessionCode
import com.kdvc.mobile.ble.AdvertiseState
import com.kdvc.mobile.ble.BleProtocol
import com.kdvc.mobile.domain.model.User
import com.kdvc.mobile.ui.components.MessageEffect
import com.kdvc.mobile.ui.theme.AppColors
import com.kdvc.mobile.ui.theme.KdvcIcons
import com.kdvc.mobile.ui.theme.Spacing
import kotlinx.coroutines.delay

/** Everything the teacher needs during a class, on one screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveSessionScreen(
    onClose: () -> Unit,
    viewModel: LiveSessionViewModel = hiltViewModel(),
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val liveClass by viewModel.liveClass.collectAsStateWithLifecycle()
    val code by viewModel.code.collectAsStateWithLifecycle()
    val advertiseState by viewModel.advertiseState.collectAsStateWithLifecycle()
    val students by viewModel.students.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()

    var editingTopic by rememberSaveable { mutableStateOf(false) }
    var confirmStop by rememberSaveable { mutableStateOf(false) }
    var removing by remember { mutableStateOf<User?>(null) }
    val snackbar = remember { SnackbarHostState() }
    MessageEffect(error, snackbar, viewModel::consumeError)

    // Session ended (here, from the notification, or never started).
    LaunchedEffect(session) {
        if (session == null) onClose()
    }
    val current = session ?: return

    val presentIds = remember(liveClass) { liveClass?.attendances?.map { it.studentId }.orEmpty().toSet() }
    // Absent first: those are the ones the teacher may need to mark by hand.
    val ordered = remember(students, presentIds) { students.sortedWith(compareBy({ it.id in presentIds }, { it.displayName ?: it.name })) }
    val topic = liveClass?.topic ?: current.classSession.topic

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Chamada", style = MaterialTheme.typography.labelMedium)
                        Text(topic, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar (a chamada continua)")
                    }
                },
                actions = {
                    IconButton(onClick = { editingTopic = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar assunto")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Button(
                    onClick = { confirmStop = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing.l)
                        .height(52.dp),
                ) {
                    Text("Encerrar chamada", style = MaterialTheme.typography.titleMedium)
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = Spacing.l,
                end = Spacing.l,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + Spacing.l,
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "status") {
                StatusPanel(
                    present = presentIds.size,
                    total = students.size,
                    code = code,
                    advertiseState = advertiseState,
                )
            }
            item(key = "list_header") {
                Text(
                    text = "Toque para marcar ou desmarcar",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.l, bottom = Spacing.xs),
                )
            }
            items(ordered, key = { it.id }) { student ->
                val present = student.id in presentIds
                StudentToggleRow(
                    student = student,
                    present = present,
                    blocked = liveClass?.blockedStudentIds.orEmpty().contains(student.id),
                    onToggle = { if (present) removing = student else viewModel.markPresent(student.id) },
                )
            }
        }
    }

    if (editingTopic) {
        var draft by rememberSaveable { mutableStateOf(topic) }
        AlertDialog(
            onDismissRequest = { editingTopic = false },
            title = { Text("Assunto da aula") },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateTopic(draft.trim())
                        editingTopic = false
                    },
                    enabled = draft.isNotBlank(),
                ) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { editingTopic = false }) { Text("Cancelar") } },
        )
    }

    removing?.let { student ->
        RemoveAttendanceDialog(
            student = student,
            onRemove = { block ->
                removing = null
                viewModel.removeAttendance(student.id, block)
            },
            onDismiss = { removing = null },
        )
    }

    if (confirmStop) {
        ConfirmDialog(
            title = "Encerrar chamada?",
            text = "Os alunos não poderão mais registrar presença nesta aula.",
            confirmLabel = "Encerrar",
            onConfirm = {
                confirmStop = false
                viewModel.stop()
            },
            onDismiss = { confirmStop = false },
        )
    }
}

@Composable
private fun StatusPanel(
    present: Int,
    total: Int,
    code: SessionCode?,
    advertiseState: AdvertiseState,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(Spacing.xl),
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$present", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.SemiBold)
                Text(
                    text = " / $total presentes",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            Spacer(modifier = Modifier.height(Spacing.l))
            Text("Código da chamada", style = MaterialTheme.typography.labelMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = code?.code?.chunked(3)?.joinToString(" ") ?: "··· ···",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                )
                Spacer(modifier = Modifier.width(Spacing.m))
                CodeCountdown(code)
            }
            Spacer(modifier = Modifier.height(Spacing.m))
            BroadcastStatus(advertiseState)
        }
    }
}

/** Ring that empties as the code approaches its next change. */
@Composable
private fun CodeCountdown(code: SessionCode?) {
    var fraction by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(code) {
        val total = BleProtocol.SLOT_SECONDS * 1000f
        while (code != null) {
            fraction = ((code.slotEndsAt - System.currentTimeMillis()) / total).coerceIn(0f, 1f)
            delay(500)
        }
    }
    Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { fraction },
            strokeWidth = 3.dp,
            modifier = Modifier.size(28.dp),
        )
    }
}

@Composable
private fun BroadcastStatus(state: AdvertiseState) {
    val (ok, text) = when (state) {
        AdvertiseState.Advertising -> true to "Transmitindo pelo Bluetooth"
        AdvertiseState.Starting -> true to "Ligando a transmissão…"
        AdvertiseState.Unsupported -> false to "Este celular não transmite Bluetooth. Mostre o código aos alunos."
        is AdvertiseState.Failed -> false to "Bluetooth indisponível. Os alunos podem usar o código."
        AdvertiseState.Idle -> false to "Bluetooth desligado. Os alunos podem usar o código."
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (ok) KdvcIcons.Bluetooth else Icons.Default.Warning,
            contentDescription = null,
            tint = if (ok) AppColors.Success else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(Spacing.s))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
