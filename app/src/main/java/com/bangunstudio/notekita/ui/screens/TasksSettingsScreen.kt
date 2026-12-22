package com.bangunstudio.notekita.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.bangunstudio.notekita.BuildConfig
import com.bangunstudio.notekita.model.AiProvider
import com.bangunstudio.notekita.model.AiSettings
import com.bangunstudio.notekita.model.SummaryTone
import com.bangunstudio.notekita.ui.NoteUiState
import com.bangunstudio.notekita.ui.components.AdaptiveContentContainer
import com.bangunstudio.notekita.ui.components.NoteKitaBrandMark

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TasksSettingsScreen(
    uiState: NoteUiState,
    snackbarHostState: SnackbarHostState,
    bottomBar: @Composable () -> Unit,
    onToggleTask: (noteId: String, itemId: String) -> Unit,
    onOpenNote: (String) -> Unit,
    onSaveSettings: (AiSettings) -> Unit,
    onTestConnection: (AiSettings) -> Unit
) {
    var showOnlyPending by remember { mutableStateOf(true) }

    var provider by remember(uiState.settings) { mutableStateOf(uiState.settings.provider) }
    var apiKey by remember(uiState.settings) { mutableStateOf(uiState.settings.apiKey) }
    var modelName by remember(uiState.settings) { mutableStateOf(uiState.settings.modelName) }
    var baseUrl by remember(uiState.settings) { mutableStateOf(uiState.settings.baseUrl) }
    var tone by remember(uiState.settings) { mutableStateOf(uiState.settings.defaultTone) }
    var language by remember(uiState.settings) { mutableStateOf(uiState.settings.outputLanguage) }

    val allTasks = uiState.allCrossNoteTasks
    val visibleTasks = if (showOnlyPending) allTasks.filter { !it.item.isDone } else allTasks
    val doneCount = allTasks.count { it.item.isDone }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Tugas & Mesin AI",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Pantau tindak lanjut rapat & atur mesin perangkum",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = bottomBar,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        AdaptiveContentContainer(
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Tugas Lintas Catatan ($doneCount/${allTasks.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        FilterChip(
                            selected = showOnlyPending,
                            onClick = { showOnlyPending = !showOnlyPending },
                            label = { Text(if (showOnlyPending) "Belum Selesai" else "Semua") }
                        )
                    }
                }

                if (visibleTasks.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text(
                                text = if (allTasks.isEmpty()) {
                                    "Belum ada tugas dari catatan rapat atau ide Anda."
                                } else {
                                    "Semua tugas sudah selesai! Kerja bagus."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(visibleTasks, key = { "${it.noteId}_${it.item.id}" }) { entry ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = entry.item.isDone,
                                    onCheckedChange = { onToggleTask(entry.noteId, entry.item.id) }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.item.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        textDecoration = if (entry.item.isDone) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            entry.noteTitle,
                                            entry.item.owner?.let { "PIC: $it" },
                                            entry.item.dueHint
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onOpenNote(entry.noteId) }) {
                                    Icon(
                                        Icons.AutoMirrored.Outlined.OpenInNew,
                                        contentDescription = "Buka Catatan",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Pengaturan Mesin AI NoteKita",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Pilih Mesin Perangkum",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )

                            AiProvider.entries.forEach { option ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            provider = option
                                            if (option == AiProvider.GEMINI && modelName.isBlank()) {
                                                modelName = "gemini-2.5-flash"
                                            } else if (option == AiProvider.OPENAI_COMPAT && modelName.startsWith("gemini")) {
                                                modelName = "gpt-4o-mini"
                                            }
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = provider == option,
                                        onClick = { provider = option }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(option.label, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            option.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (provider != AiProvider.OFFLINE_SMART) {
                                OutlinedTextField(
                                    value = apiKey,
                                    onValueChange = { apiKey = it },
                                    label = { Text("API Key (disimpan lokal di HP)") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = modelName,
                                    onValueChange = { modelName = it },
                                    label = {
                                        Text(
                                            if (provider == AiProvider.GEMINI) "Model (mis. gemini-2.5-flash)"
                                            else "Model (mis. gpt-4o-mini / llama-3.3-70b)"
                                        )
                                    },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (provider == AiProvider.OPENAI_COMPAT) {
                                    OutlinedTextField(
                                        value = baseUrl,
                                        onValueChange = { baseUrl = it },
                                        label = { Text("Endpoint Chat Completions URL") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            Text(
                                text = "Gaya Ringkasan",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SummaryTone.entries.forEach { t ->
                                    FilterChip(
                                        selected = tone == t,
                                        onClick = { tone = t },
                                        label = { Text(t.label) }
                                    )
                                }
                            }

                            Text(
                                text = "Bahasa Output",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Indonesia", "Inggris").forEach { lang ->
                                    FilterChip(
                                        selected = language == lang,
                                        onClick = { language = lang },
                                        label = { Text(lang) }
                                    )
                                }
                            }

                            val candidate = AiSettings(
                                provider = provider,
                                apiKey = apiKey,
                                modelName = modelName,
                                baseUrl = baseUrl,
                                defaultTone = tone,
                                outputLanguage = language
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    enabled = !uiState.isTestingConnection,
                                    onClick = { onTestConnection(candidate) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (uiState.isTestingConnection) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text("Tes Koneksi")
                                    }
                                }
                                Button(
                                    onClick = { onSaveSettings(candidate) },
                                    modifier = Modifier.weight(1.2f)
                                ) {
                                    Text("Simpan", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            NoteKitaBrandMark(containerSize = 34.dp)
                            Column {
                                Text(
                                    text = "NoteKita v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Bagian dari ekosistem BangunStudio (ScanKita & NoteKita).",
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
}
