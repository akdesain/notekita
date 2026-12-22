package com.bangunstudio.notekita

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bangunstudio.notekita.model.MainTab
import com.bangunstudio.notekita.model.NoteCategory
import com.bangunstudio.notekita.model.SummaryMode
import com.bangunstudio.notekita.ui.NoteUiEvent
import com.bangunstudio.notekita.ui.NoteViewModel
import com.bangunstudio.notekita.ui.components.NoteKitaBrandMark
import com.bangunstudio.notekita.ui.screens.HomeScreen
import com.bangunstudio.notekita.ui.screens.NoteDetailScreen
import com.bangunstudio.notekita.ui.screens.QuickSummarizerScreen
import com.bangunstudio.notekita.ui.screens.TasksSettingsScreen
import com.bangunstudio.notekita.ui.theme.NoteKitaTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NoteKitaTheme {
                NoteKitaApp()
            }
        }
    }
}

@Composable
fun NoteKitaApp(viewModel: NoteViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startAudioRecording()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Izin mikrofon diperlukan untuk merekam suara rapat.")
            }
        }
    }

    val speechDictationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) {
                if (uiState.activeTab == MainTab.QUICK_SUMMARIZER) {
                    viewModel.appendDictationToQuickDraft(spoken)
                } else {
                    viewModel.createAndSummarizeNote(
                        rawText = spoken,
                        category = NoteCategory.IDE,
                        mode = SummaryMode.IDEA
                    )
                }
            }
        }
    }

    val textFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importTextFile(uri)
        }
    }

    fun launchDictation() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Bicara sekarang untuk mencatat & merangkum...")
        }
        try {
            speechDictationLauncher.launch(intent)
        } catch (_: Exception) {
            scope.launch {
                snackbarHostState.showSnackbar("Layanan dikte suara tidak tersedia di perangkat ini.")
            }
        }
    }

    fun startRecordingWithPermission() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            viewModel.startAudioRecording()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is NoteUiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.text)
                is NoteUiEvent.ShareText -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, event.title)
                        putExtra(Intent.EXTRA_TEXT, event.body)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Bagikan Rangkuman NoteKita"))
                }
                is NoteUiEvent.SharePdf -> {
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        event.file
                    )
                    val pdfIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(pdfIntent, "Ekspor PDF Notulen"))
                }
            }
        }
    }

    fun tabIcon(tab: MainTab) = when (tab) {
        MainTab.NOTES -> Icons.Outlined.Description
        MainTab.QUICK_SUMMARIZER -> Icons.Outlined.AutoAwesome
        MainTab.TASKS_SETTINGS -> Icons.Outlined.Checklist
    }

    val selectedNote = uiState.selectedNote
    if (selectedNote != null) {
        NoteDetailScreen(
            note = selectedNote,
            uiState = uiState,
            snackbarHostState = snackbarHostState,
            onBack = viewModel::closeNoteDetail,
            onTogglePin = { viewModel.togglePin(selectedNote.id) },
            onShareText = { viewModel.shareNoteText(selectedNote) },
            onExportPdf = { viewModel.exportNotePdf(selectedNote) },
            onDeleteNote = { viewModel.deleteNote(selectedNote.id) },
            onToggleAudio = { viewModel.toggleAudioPlayback(selectedNote) },
            onResummarizeMode = { mode -> viewModel.resummarizeNote(selectedNote.id, mode) },
            onToggleActionItem = { itemId -> viewModel.toggleActionItem(selectedNote.id, itemId) },
            onAddActionItem = { text, owner, due ->
                viewModel.addManualActionItem(selectedNote.id, text, owner, due)
            },
            onDeleteActionItem = { itemId -> viewModel.deleteActionItem(selectedNote.id, itemId) },
            onSaveEditedRaw = { title, raw, cat ->
                viewModel.updateNoteRawAndResummarize(selectedNote.id, title, raw, cat)
            }
        )
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            val bottomBar: @Composable () -> Unit = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        MainTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = uiState.activeTab == tab,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { Icon(tabIcon(tab), contentDescription = null) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        header = {
                            Spacer(Modifier.height(12.dp))
                            NoteKitaBrandMark(containerSize = 36.dp)
                            Spacer(Modifier.height(8.dp))
                        }
                    ) {
                        MainTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = uiState.activeTab == tab,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { Icon(tabIcon(tab), contentDescription = null) },
                                label = { Text(tab.label) },
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (uiState.activeTab) {
                        MainTab.NOTES -> HomeScreen(
                            uiState = uiState,
                            snackbarHostState = snackbarHostState,
                            bottomBar = bottomBar,
                            onSearchChange = viewModel::updateSearchQuery,
                            onSelectCategory = viewModel::selectCategoryFilter,
                            onTogglePinnedFilter = viewModel::togglePinnedFilter,
                            onStartRecording = ::startRecordingWithPermission,
                            onStopRecordingAndSave = viewModel::stopRecordingAndSave,
                            onCancelRecording = viewModel::cancelAudioRecording,
                            onLaunchVoiceDictation = ::launchDictation,
                            onOpenQuickSummarizer = { viewModel.selectTab(MainTab.QUICK_SUMMARIZER) },
                            onImportTextFile = {
                                textFilePickerLauncher.launch(arrayOf("text/plain", "text/markdown", "text/*"))
                            },
                            onOpenNote = viewModel::openNote,
                            onTogglePinNote = viewModel::togglePin
                        )

                        MainTab.QUICK_SUMMARIZER -> QuickSummarizerScreen(
                            uiState = uiState,
                            snackbarHostState = snackbarHostState,
                            bottomBar = bottomBar,
                            onTitleChange = viewModel::updateQuickDraftTitle,
                            onTextChange = viewModel::updateQuickDraftText,
                            onCategoryChange = viewModel::updateQuickDraftCategory,
                            onModeChange = viewModel::updateQuickDraftMode,
                            onLaunchVoiceDictation = ::launchDictation,
                            onSummarizeClick = viewModel::createNoteFromQuickDraft
                        )

                        MainTab.TASKS_SETTINGS -> TasksSettingsScreen(
                            uiState = uiState,
                            snackbarHostState = snackbarHostState,
                            bottomBar = bottomBar,
                            onToggleTask = viewModel::toggleActionItem,
                            onOpenNote = viewModel::openNote,
                            onSaveSettings = viewModel::saveSettings,
                            onTestConnection = viewModel::testAiConnection
                        )
                    }
                }
            }
        }
    }
}
