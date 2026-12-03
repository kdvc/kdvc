package com.kdvc.mobile.ui.student

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kdvc.mobile.domain.model.Attendance
import com.kdvc.mobile.domain.model.ClassSession
import com.kdvc.mobile.ui.components.Avatar
import com.kdvc.mobile.ui.components.EmptyState
import com.kdvc.mobile.ui.theme.AppColors
import com.kdvc.mobile.ui.theme.KdvcIcons
import com.kdvc.mobile.ui.theme.Spacing
import com.kdvc.mobile.util.formatClassDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentClassDetailsScreen(
    courseId: String,
    onBack: () -> Unit,
    viewModel: StudentClassDetailsViewModel = hiltViewModel(),
) {
    val course by viewModel.course.collectAsStateWithLifecycle()
    val loading by viewModel.loading.collectAsStateWithLifecycle()
    val myId by viewModel.myId.collectAsStateWithLifecycle()
    var openClassId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(courseId) {
        viewModel.load(courseId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(course?.name ?: "Disciplina") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        val current = course
        when {
            current == null && loading -> Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                CircularProgressIndicator()
            }
            current == null -> Unit
            else -> {
                val classes = remember(current.classes) { current.classes.sortedByDescending { it.date } }
                val presentCount = remember(classes) { classes.count { it.present } }
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = Spacing.l,
                        end = Spacing.l,
                        top = padding.calculateTopPadding(),
                        bottom = padding.calculateBottomPadding() + Spacing.l,
                    ),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    item(key = "summary") {
                        AttendanceSummary(present = presentCount, total = classes.size)
                    }
                    if (classes.isEmpty()) {
                        item(key = "empty") {
                            EmptyState(
                                icon = KdvcIcons.Schedule,
                                text = "Nenhuma aula registrada ainda.",
                                modifier = Modifier.padding(top = Spacing.xl),
                            )
                        }
                    }
                    items(classes, key = { it.id }) { klass -> ClassRow(klass, onClick = { openClassId = klass.id }) }
                }
                current.classes.find { it.id == openClassId }?.let { klass ->
                    ClassAttendeesSheet(klass = klass, myId = myId, onDismiss = { openClassId = null })
                }
            }
        }
    }
}

@Composable
private fun AttendanceSummary(present: Int, total: Int) {
    val ratio = if (total == 0) 0f else present.toFloat() / total
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = Spacing.s),
    ) {
        Column(modifier = Modifier.padding(Spacing.xl)) {
            Text("Sua frequência", style = MaterialTheme.typography.labelMedium)
            Text(
                text = "${(ratio * 100).toInt()}%",
                style = MaterialTheme.typography.displaySmall,
            )
            Text(
                text = "$present de $total aulas",
                style = MaterialTheme.typography.bodyMedium,
            )
            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.m),
            )
        }
    }
}

@Composable
private fun ClassRow(klass: ClassSession, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.s),
    ) {
        Icon(
            imageVector = if (klass.present) Icons.Default.CheckCircle else Icons.Default.Close,
            contentDescription = if (klass.present) "Presente" else "Ausente",
            tint = if (klass.present) AppColors.Success else MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.width(Spacing.l))
        Column(modifier = Modifier.weight(1f)) {
            Text(klass.topic, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "${formatClassDate(klass.date)} · ${presentLabel(klass.attendances.size)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun presentLabel(count: Int) = if (count == 1) "1 presente" else "$count presentes"

/** Who the server registered as present, so classmates can confirm each other's attendance. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClassAttendeesSheet(
    klass: ClassSession,
    myId: String?,
    onDismiss: () -> Unit,
) {
    val attendees = remember(klass.attendances) {
        klass.attendances.sortedBy { (it.studentName ?: "").lowercase() }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = Spacing.xl)) {
            Text(klass.topic, style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "${formatClassDate(klass.date)} · ${presentLabel(attendees.size)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (attendees.isEmpty()) {
            EmptyState(
                icon = KdvcIcons.Schedule,
                text = "Ninguém registrou presença nesta aula.",
                modifier = Modifier
                    .padding(vertical = Spacing.xl)
                    .navigationBarsPadding(),
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(Spacing.l),
                modifier = Modifier.navigationBarsPadding(),
            ) {
                items(attendees, key = { it.studentId }) { attendance ->
                    AttendeeRow(attendance, isMe = attendance.studentId == myId)
                }
            }
        }
    }
}

@Composable
private fun AttendeeRow(attendance: Attendance, isMe: Boolean) {
    val name = attendance.studentName ?: "Aluno"
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.s, horizontal = Spacing.s),
    ) {
        Avatar(name = name, picture = null, size = 36.dp)
        Spacer(modifier = Modifier.width(Spacing.m))
        Text(
            text = if (isMe) "$name (você)" else name,
            style = MaterialTheme.typography.bodyLarge,
            color = if (isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            Icons.Default.CheckCircle,
            contentDescription = "Presente",
            tint = AppColors.Success,
        )
    }
}
