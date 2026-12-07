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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bangunstudio.notekita.model.MainTab
import com.bangunstudio.notekita.model.NoteCategory
import com.bangunstudio.notekita.model.SummaryMode
import com.bangunstudio.notekita.ui.NoteUiEvent
import com.bangunstudio.notekita.ui.NoteViewModel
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

    val bottomBar: @Composable () -> Unit = {
        NavigationBar {
            NavigationBarItem(
                selected = uiState.activeTab == MainTab.NOTES,
                onClick = { viewModel.selectTab(MainTab.NOTES) },
                icon = { Icon(Icons.Rounded.Description, contentDescription = null) },
                label = { Text(MainTab.NOTES.label) }
            )
            NavigationBarItem(
                selected = uiState.activeTab == MainTab.QUICK_SUMMARIZER,
                onClick = { viewModel.selectTab(MainTab.QUICK_SUMMARIZER) },
                icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                label = { Text(MainTab.QUICK_SUMMARIZER.label) }
            )
            NavigationBarItem(
                selected = uiState.activeTab == MainTab.TASKS_SETTINGS,
                onClick = { viewModel.selectTab(MainTab.TASKS_SETTINGS) },
                icon = { Icon(Icons.Rounded.Checklist, contentDescription = null) },
                label = { Text(MainTab.TASKS_SETTINGS.label) }
            )
        }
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
