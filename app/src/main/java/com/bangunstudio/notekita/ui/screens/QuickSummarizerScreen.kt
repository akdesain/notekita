package com.bangunstudio.notekita.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bangunstudio.notekita.model.NoteCategory
import com.bangunstudio.notekita.model.SummaryMode
import com.bangunstudio.notekita.ui.NoteUiState
import com.bangunstudio.notekita.ui.components.AdaptiveContentContainer

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickSummarizerScreen(
    uiState: NoteUiState,
    snackbarHostState: SnackbarHostState,
    bottomBar: @Composable () -> Unit,
    onTitleChange: (String) -> Unit,
    onTextChange: (String) -> Unit,
    onCategoryChange: (NoteCategory) -> Unit,
    onModeChange: (SummaryMode) -> Unit,
    onLaunchVoiceDictation: () -> Unit,
    onSummarizeClick: () -> Unit
) {
    val clipboard = LocalClipboardManager.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Studio Rangkum Cepat",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Tempel transkrip rapat, chat, atau dikte ide Anda",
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = uiState.quickDraftTitle,
                        onValueChange = onTitleChange,
                        label = { Text("Judul Catatan (Opsional — AI bisa buat otomatis)") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    OutlinedTextField(
                        value = uiState.quickDraftText,
                        onValueChange = onTextChange,
                        label = { Text("Isi Catatan / Transkrip Rapat / Ide") },
                        placeholder = {
                            Text("Contoh: Rapat evaluasi Q4. Kita sepakat fokus promo akhir tahun. @Sari tolong siapkan materi desain sebelum Jumat...")
                        },
                        minLines = 7,
                        maxLines = 14,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = onLaunchVoiceDictation) {
                            Icon(Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Dikte Suara")
                        }
                        OutlinedButton(onClick = {
                            val pasted = clipboard.getText()?.text.orEmpty()
                            if (pasted.isNotBlank()) {
                                onTextChange(
                                    if (uiState.quickDraftText.isBlank()) pasted
                                    else "${uiState.quickDraftText}\n$pasted"
                                )
                            }
                        }) {
                            Icon(Icons.Outlined.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tempel")
                        }
                        TextButton(onClick = {
                            onTitleChange("Rapat Koordinasi Proyek Aplikasi")
                            onTextChange(
                                """
                                Rapat koordinasi mingguan membahas kesiapan peluncuran aplikasi NoteKita.
                                Tim sepakat merilis versi beta ke penguji internal pada hari Kamis.
                                Keputusan: fitur Smart Offline dijadikan mode default agar bisa dipakai tanpa internet.
                                @Andi akan merapikan halaman ekspor PDF notulen besok siang.
                                @Maya perlu menguji fitur rekam suara rapat di perangkat Android 11 sampai 15 sebelum Jumat.
                                Jangan lupa siapkan panduan singkat pengguna untuk dibagikan ke grup WhatsApp.
                                """.trimIndent()
                            )
                        }) {
                            Icon(Icons.Outlined.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Isi Contoh")
                        }
                        if (uiState.quickDraftText.isNotBlank()) {
                            TextButton(onClick = {
                                onTitleChange("")
                                onTextChange("")
                            }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Bersihkan")
                            }
                        }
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
                                text = "Kategori Catatan",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                NoteCategory.entries.forEach { category ->
                                    FilterChip(
                                        selected = uiState.quickDraftCategory == category,
                                        onClick = { onCategoryChange(category) },
                                        label = { Text(category.label) }
                                    )
                                }
                            }

                            Spacer(Modifier.height(4.dp))

                            Text(
                                text = "Mode Rangkuman",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SummaryMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = uiState.quickDraftMode == mode,
                                        onClick = { onModeChange(mode) },
                                        label = { Text(mode.label) }
                                    )
                                }
                            }
                            Text(
                                text = uiState.quickDraftMode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    Button(
                        onClick = onSummarizeClick,
                        enabled = !uiState.isSummarizing && uiState.quickDraftText.isNotBlank(),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        if (uiState.isSummarizing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Merangkum...")
                        } else {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Rangkum Sekarang", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
