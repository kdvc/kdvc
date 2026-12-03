package com.kdvc.mobile.ui.professor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.kdvc.mobile.domain.model.Course
import com.kdvc.mobile.domain.model.Schedule
import com.kdvc.mobile.ui.theme.AppColors
import com.kdvc.mobile.util.DAY_NAMES_PT
import com.kdvc.mobile.util.parseEmailsFromText
import com.kdvc.mobile.util.uriToBase64DataUri

@Composable
fun CourseFormDialog(
    title: String,
    initial: Course?,
    saving: Boolean,
    onConfirm: (name: String, description: String?, picture: String?, schedules: List<Schedule>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var picture by remember { mutableStateOf(initial?.picture) }
    val schedules = remember {
        mutableStateListOf<Schedule>().apply {
            initial?.schedules?.let { addAll(it) }
        }
    }

    val photoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            uriToBase64DataUri(context, uri)?.let { picture = it }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nome *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Descrição") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (picture != null) {
                            com.kdvc.mobile.ui.components.DataUriImage(
                                dataUri = picture,
                                size = 40.dp,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        OutlinedButton(onClick = {
                            photoLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        }) {
                            Text("Foto")
                        }
                        if (picture != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(onClick = { picture = null }) {
                                Text("Remover")
                            }
                        }
                    }
                }
                item {
                    Text("Horários", style = MaterialTheme.typography.titleMedium)
                }
                items(schedules.size) { index ->
                    ScheduleEditorRow(
                        schedule = schedules[index],
                        onChange = { schedules[index] = it },
                        onRemove = { schedules.removeAt(index) },
                    )
                }
                item {
                    OutlinedButton(
                        onClick = { schedules.add(Schedule(1, "08:00", "10:00")) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Adicionar horário")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(name.trim(), description.trim().ifBlank { null }, picture, schedules.toList())
                },
                enabled = !saving && name.isNotBlank(),
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleEditorRow(
    schedule: Schedule,
    onChange: (Schedule) -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        var dayExpanded by remember { mutableStateOf(false) }
        ExposedDropdownMenuBox(
            expanded = dayExpanded,
            onExpandedChange = { dayExpanded = it },
            modifier = Modifier.width(90.dp),
        ) {
            OutlinedTextField(
                value = DAY_NAMES_PT[schedule.dayOfWeek % 7],
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dayExpanded) },
                modifier = Modifier.menuAnchor(),
            )
            ExposedDropdownMenu(
                expanded = dayExpanded,
                onDismissRequest = { dayExpanded = false },
            ) {
                DAY_NAMES_PT.forEachIndexed { index, label ->
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            onChange(schedule.copy(dayOfWeek = index))
                            dayExpanded = false
                        },
                    )
                }
            }
        }
        OutlinedTextField(
            value = schedule.startTime,
            onValueChange = { onChange(schedule.copy(startTime = it)) },
            label = { Text("Início") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = schedule.endTime,
            onValueChange = { onChange(schedule.copy(endTime = it)) },
            label = { Text("Fim") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRemove) {
            Icon(Icons.Default.Delete, contentDescription = "Remover", tint = AppColors.Error)
        }
    }
}

@Composable
fun AddStudentsByEmailDialog(
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    val emails = remember(text) { parseEmailsFromText(text) }

    val pickFile = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    text = input.readBytes().toString(Charsets.UTF_8)
                }
            } catch (_: Exception) {
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adicionar alunos por e-mail") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Cole a lista de e-mails ou selecione um arquivo") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                )
                OutlinedButton(
                    onClick = { pickFile.launch(arrayOf("text/*", "text/csv", "application/octet-stream")) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Selecionar arquivo")
                }
                Text(
                    text = "${emails.size} e-mail(s) detectado(s)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppColors.OnSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(emails) },
                enabled = emails.isNotEmpty(),
            ) {
                Text("Adicionar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}
