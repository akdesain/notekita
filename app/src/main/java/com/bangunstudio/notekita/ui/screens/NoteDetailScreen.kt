package com.bangunstudio.notekita.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bangunstudio.notekita.model.NoteCategory
import com.bangunstudio.notekita.model.NoteItem
import com.bangunstudio.notekita.model.SummaryMode
import com.bangunstudio.notekita.ui.NoteUiState
import com.bangunstudio.notekita.ui.NoteViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteDetailScreen(
    note: NoteItem,
    uiState: NoteUiState,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onTogglePin: () -> Unit,
    onShareText: () -> Unit,
    onExportPdf: () -> Unit,
    onDeleteNote: () -> Unit,
    onToggleAudio: () -> Unit,
    onResummarizeMode: (SummaryMode) -> Unit,
    onToggleActionItem: (String) -> Unit,
    onAddActionItem: (text: String, owner: String?, dueHint: String?) -> Unit,
    onDeleteActionItem: (String) -> Unit,
    onSaveEditedRaw: (title: String, raw: String, category: NoteCategory) -> Unit
) {
    var detailTab by remember { mutableIntStateOf(0) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showAddTaskDialog by remember { mutableStateOf(false) }
    var showEditRawDialog by remember { mutableStateOf(false) }

    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val dateStr = remember(note.updatedAt) {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(note.updatedAt))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali")
                    }
                },
                title = {
                    Text(
                        text = note.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    IconButton(onClick = onTogglePin) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "Sematkan",
                            tint = if (note.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onExportPdf) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Ekspor PDF")
                    }
                    IconButton(onClick = onShareText) {
                        Icon(Icons.Rounded.Share, contentDescription = "Bagikan")
                    }
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (uiState.isSummarizing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            TabRow(selectedTabIndex = detailTab) {
                Tab(
                    selected = detailTab == 0,
                    onClick = { detailTab = 0 },
                    text = { Text("Ringkasan") }
                )
                Tab(
                    selected = detailTab == 1,
                    onClick = { detailTab = 1 },
                    text = { Text("Tugas (${note.summary.actionItems.size})") }
                )
                Tab(
                    selected = detailTab == 2,
                    onClick = { detailTab = 2 },
                    text = { Text("Teks Asli") }
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Metadata + Audio Player
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = note.category.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = note.summary.engineUsed,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = dateStr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }

                            if (note.audioFileName != null) {
                                val isThisActive = uiState.activeAudioNoteId == note.id
                                val duration = if (isThisActive && uiState.audioDurationMs > 0L) {
                                    uiState.audioDurationMs
                                } else {
                                    note.audioDurationMs
                                }
                                val progress = if (isThisActive) uiState.audioProgressMs else 0L
                                val ratio = if (duration > 0L) (progress.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f

                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        FilledTonalIconButton(onClick = onToggleAudio) {
                                            Icon(
                                                imageVector = if (isThisActive && uiState.isPlayingAudio) {
                                                    Icons.Rounded.Pause
                                                } else {
                                                    Icons.Rounded.PlayArrow
                                                },
                                                contentDescription = "Putar Rekaman"
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Rekaman Audio Rapat",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            LinearProgressIndicator(
                                                progress = { ratio },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = "${NoteViewModel.formatDuration(progress)} / ${NoteViewModel.formatDuration(duration)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                when (detailTab) {
                    0 -> {
                        // Mode switcher
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(SummaryMode.entries) { mode ->
                                    FilterChip(
                                        selected = note.summaryMode == mode,
                                        onClick = { onResummarizeMode(mode) },
                                        label = { Text(mode.label) }
                                    )
                                }
                            }
                        }

                        // Executive Summary
                        item {
                            SummarySectionCard(
                                title = "Ringkasan Eksekutif",
                                onCopy = {
                                    clipboard.setText(AnnotatedString(note.summary.executiveSummary))
                                    scope.launch { snackbarHostState.showSnackbar("Ringkasan disalin.") }
                                }
                            ) {
                                Text(
                                    text = note.summary.executiveSummary,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }

                        if (note.summary.decisions.isNotEmpty()) {
                            item {
                                SummarySectionCard(title = "Keputusan Rapat") {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        note.summary.decisions.forEach { d ->
                                            Text("• $d", style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            }
                        }

                        if (note.summary.keyPoints.isNotEmpty()) {
                            item {
                                SummarySectionCard(title = "Poin-Poin Penting") {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        note.summary.keyPoints.forEach { p ->
                                            Text("• $p", style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            }
                        }

                        if (note.summary.followUpDraft.isNotBlank()) {
                            item {
                                SummarySectionCard(
                                    title = "Draft Tindak Lanjut (Siap Kirim WA/Email)",
                                    onCopy = {
                                        clipboard.setText(AnnotatedString(note.summary.followUpDraft))
                                        scope.launch { snackbarHostState.showSnackbar("Draft tindak lanjut disalin.") }
                                    }
                                ) {
                                    Text(
                                        text = note.summary.followUpDraft,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (note.summary.keywords.isNotEmpty()) {
                            item {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    note.summary.keywords.forEach { kw ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(999.dp)
                                        ) {
                                            Text(
                                                text = "#$kw",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Daftar Tugas & Tindak Lanjut",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedButton(onClick = { showAddTaskDialog = true }) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Tambah Tugas")
                                }
                            }
                        }

                        if (note.summary.actionItems.isEmpty()) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                ) {
                                    Text(
                                        text = "Belum ada tugas terdeteksi. Anda bisa menambahkan tugas secara manual.",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                        } else {
                            items(note.summary.actionItems, key = { it.id }) { task ->
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = task.isDone,
                                            onCheckedChange = { onToggleActionItem(task.id) }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = task.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                                                color = if (task.isDone) {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            if (task.owner != null || task.dueHint != null) {
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = listOfNotNull(
                                                        task.owner?.let { "PIC: $it" },
                                                        task.dueHint?.let { "Target: $it" }
                                                    ).joinToString(" • "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onDeleteActionItem(task.id) }) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Hapus tugas",
                                                modifier = Modifier.size(18.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Transkrip / Catatan Mentah",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedButton(onClick = { showEditRawDialog = true }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Edit & Rangkum Ulang")
                                }
                            }
                        }
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Text(
                                    text = note.rawContent,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus Catatan?") },
            text = { Text("Catatan \"${note.title}\" dan rekaman terkait akan dihapus permanen.") },
            confirmButton = {
                Button(onClick = {
                    showDeleteConfirm = false
                    onDeleteNote()
                }) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showAddTaskDialog) {
        var taskText by remember { mutableStateOf("") }
        var ownerText by remember { mutableStateOf("") }
        var dueText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddTaskDialog = false },
            title = { Text("Tambah Tugas Baru") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = taskText,
                        onValueChange = { taskText = it },
                        label = { Text("Deskripsi tugas") },
                        minLines = 2
                    )
                    OutlinedTextField(
                        value = ownerText,
                        onValueChange = { ownerText = it },
                        label = { Text("PIC / Penanggung jawab (opsional)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = dueText,
                        onValueChange = { dueText = it },
                        label = { Text("Target waktu (opsional)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = taskText.isNotBlank(),
                    onClick = {
                        onAddActionItem(taskText, ownerText, dueText)
                        showAddTaskDialog = false
                    }
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddTaskDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showEditRawDialog) {
        var editedTitle by remember(note.id) { mutableStateOf(note.title) }
        var editedRaw by remember(note.id) { mutableStateOf(note.rawContent) }
        var editedCategory by remember(note.id) { mutableStateOf(note.category) }

        AlertDialog(
            onDismissRequest = { showEditRawDialog = false },
            title = { Text("Edit & Rangkum Ulang") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editedTitle,
                        onValueChange = { editedTitle = it },
                        label = { Text("Judul") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = editedRaw,
                        onValueChange = { editedRaw = it },
                        label = { Text("Isi catatan / transkrip") },
                        minLines = 5,
                        maxLines = 9
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(NoteCategory.entries) { cat ->
                            FilterChip(
                                selected = editedCategory == cat,
                                onClick = { editedCategory = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = editedRaw.isNotBlank(),
                    onClick = {
                        onSaveEditedRaw(editedTitle, editedRaw, editedCategory)
                        showEditRawDialog = false
                    }
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Rangkum Ulang")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditRawDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun SummarySectionCard(
    title: String,
    onCopy: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (onCopy != null) {
                    IconButton(onClick = onCopy, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "Salin",
                            modifier = Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            content()
        }
    }
}
