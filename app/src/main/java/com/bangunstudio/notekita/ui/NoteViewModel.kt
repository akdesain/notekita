package com.bangunstudio.notekita.ui

import android.app.Application
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.bangunstudio.notekita.data.CloudAiSummarizer
import com.bangunstudio.notekita.data.NoteExporter
import com.bangunstudio.notekita.data.NoteRepository
import com.bangunstudio.notekita.model.ActionItem
import com.bangunstudio.notekita.model.AiSettings
import com.bangunstudio.notekita.model.CrossNoteTask
import com.bangunstudio.notekita.model.MainTab
import com.bangunstudio.notekita.model.NoteCategory
import com.bangunstudio.notekita.model.NoteItem
import com.bangunstudio.notekita.model.SummaryMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class NoteUiState(
    val activeTab: MainTab = MainTab.NOTES,
    val notes: List<NoteItem> = emptyList(),
    val selectedNoteId: String? = null,
    val searchQuery: String = "",
    val selectedCategory: NoteCategory? = null,
    val onlyPinned: Boolean = false,
    val isSummarizing: Boolean = false,
    val isRecording: Boolean = false,
    val recordingElapsedMs: Long = 0L,
    val activeAudioNoteId: String? = null,
    val isPlayingAudio: Boolean = false,
    val audioProgressMs: Long = 0L,
    val audioDurationMs: Long = 0L,
    val quickDraftTitle: String = "",
    val quickDraftText: String = "",
    val quickDraftCategory: NoteCategory = NoteCategory.RAPAT,
    val quickDraftMode: SummaryMode = SummaryMode.MEETING,
    val settings: AiSettings = AiSettings(),
    val isTestingConnection: Boolean = false
) {
    val selectedNote: NoteItem?
        get() = notes.firstOrNull { it.id == selectedNoteId }

    val filteredNotes: List<NoteItem>
        get() = notes
            .filter { note ->
                val matchesPin = !onlyPinned || note.isPinned
                val matchesCat = selectedCategory == null || note.category == selectedCategory
                val q = searchQuery.trim().lowercase()
                val matchesQuery = q.isBlank() ||
                    note.title.lowercase().contains(q) ||
                    note.summary.executiveSummary.lowercase().contains(q) ||
                    note.rawContent.lowercase().contains(q) ||
                    note.summary.keywords.any { it.lowercase().contains(q) }
                matchesPin && matchesCat && matchesQuery
            }
            .sortedWith(compareByDescending<NoteItem> { it.isPinned }.thenByDescending { it.updatedAt })

    val allCrossNoteTasks: List<CrossNoteTask>
        get() = notes.flatMap { note ->
            note.summary.actionItems.map { item ->
                CrossNoteTask(
                    noteId = note.id,
                    noteTitle = note.title,
                    category = note.category,
                    item = item
                )
            }
        }
}

sealed interface NoteUiEvent {
    data class ShowMessage(val text: String) : NoteUiEvent
    data class ShareText(val title: String, val body: String) : NoteUiEvent
    data class SharePdf(val file: File) : NoteUiEvent
}

class NoteViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = NoteRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(
        NoteUiState(
            notes = repo.loadNotes(),
            settings = repo.loadSettings()
        )
    )
    val uiState: StateFlow<NoteUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<NoteUiEvent>()
    val events = _events.asSharedFlow()

    private var mediaRecorder: MediaRecorder? = null
    private var currentRecordingFile: File? = null
    private var recordingTimerJob: Job? = null

    private var mediaPlayer: MediaPlayer? = null
    private var playbackProgressJob: Job? = null

    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(activeTab = tab, selectedNoteId = null) }
    }

    fun openNote(noteId: String) {
        _uiState.update { it.copy(selectedNoteId = noteId) }
    }

    fun closeNoteDetail() {
        stopAudioPlayback()
        _uiState.update { it.copy(selectedNoteId = null) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectCategoryFilter(category: NoteCategory?) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun togglePinnedFilter() {
        _uiState.update { it.copy(onlyPinned = !it.onlyPinned) }
    }

    fun updateQuickDraftTitle(value: String) {
        _uiState.update { it.copy(quickDraftTitle = value) }
    }

    fun updateQuickDraftText(value: String) {
        _uiState.update { it.copy(quickDraftText = value) }
    }

    fun appendDictationToQuickDraft(spokenText: String) {
        if (spokenText.isBlank()) return
        _uiState.update { state ->
            val updated = if (state.quickDraftText.isBlank()) {
                spokenText.trim()
            } else {
                "${state.quickDraftText.trim()}\n${spokenText.trim()}"
            }
            state.copy(quickDraftText = updated)
        }
    }

    fun updateQuickDraftCategory(category: NoteCategory) {
        _uiState.update { it.copy(quickDraftCategory = category) }
    }

    fun updateQuickDraftMode(mode: SummaryMode) {
        _uiState.update { it.copy(quickDraftMode = mode) }
    }

    fun createNoteFromQuickDraft() {
        val state = _uiState.value
        val raw = state.quickDraftText.trim()
        if (raw.isBlank()) {
            emitMessage("Isi catatan atau hasil dikte masih kosong.")
            return
        }
        createAndSummarizeNote(
            title = state.quickDraftTitle.trim().ifBlank { null },
            rawText = raw,
            category = state.quickDraftCategory,
            mode = state.quickDraftMode,
            clearQuickDraft = true
        )
    }

    fun createAndSummarizeNote(
        title: String? = null,
        rawText: String,
        category: NoteCategory,
        mode: SummaryMode,
        audioFileName: String? = null,
        audioDurationMs: Long = 0L,
        clearQuickDraft: Boolean = false
    ) {
        if (rawText.isBlank() && audioFileName == null) {
            emitMessage("Tambahkan teks atau rekaman terlebih dahulu.")
            return
        }

        val effectiveRaw = rawText.ifBlank {
            "Rekaman suara rapat (${formatDuration(audioDurationMs)}). Tambahkan transkrip atau poin catatan untuk hasil rangkuman lebih lengkap."
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSummarizing = true) }
            val currentSettings = _uiState.value.settings
            val (summary, warning) = CloudAiSummarizer.summarizeWithCloudOrFallback(
                rawText = effectiveRaw,
                explicitTitle = title,
                category = category,
                mode = mode,
                settings = currentSettings
            )

            val newNote = NoteItem(
                title = summary.title,
                category = category,
                rawContent = effectiveRaw,
                summary = summary,
                audioFileName = audioFileName,
                audioDurationMs = audioDurationMs,
                summaryMode = mode
            )

            val updatedNotes = listOf(newNote) + _uiState.value.notes
            withContext(Dispatchers.IO) {
                repo.saveNotes(updatedNotes)
            }

            _uiState.update {
                it.copy(
                    notes = updatedNotes,
                    isSummarizing = false,
                    selectedNoteId = newNote.id,
                    activeTab = MainTab.NOTES,
                    quickDraftTitle = if (clearQuickDraft) "" else it.quickDraftTitle,
                    quickDraftText = if (clearQuickDraft) "" else it.quickDraftText
                )
            }
            emitMessage(warning ?: "Rangkuman selesai dalam sekejap!")
        }
    }

    fun resummarizeNote(noteId: String, mode: SummaryMode) {
        val target = _uiState.value.notes.firstOrNull { it.id == noteId } ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSummarizing = true) }
            val (newSummary, warning) = CloudAiSummarizer.summarizeWithCloudOrFallback(
                rawText = target.rawContent,
                explicitTitle = target.title,
                category = target.category,
                mode = mode,
                settings = _uiState.value.settings
            )
            // Pertahankan status centang tugas lama bila teks sama
            val oldDoneMap = target.summary.actionItems.associate { it.text.lowercase() to it.isDone }
            val mergedActions = newSummary.actionItems.map { item ->
                item.copy(isDone = oldDoneMap[item.text.lowercase()] ?: false)
            }
            val finalSummary = newSummary.copy(actionItems = mergedActions)

            updateNoteItem(noteId) {
                it.copy(
                    summary = finalSummary,
                    summaryMode = mode,
                    updatedAt = System.currentTimeMillis()
                )
            }
            _uiState.update { it.copy(isSummarizing = false) }
            emitMessage(warning ?: "Mode rangkuman diperbarui ke ${mode.label}.")
        }
    }

    fun updateNoteRawAndResummarize(noteId: String, newTitle: String, newRaw: String, category: NoteCategory) {
        val target = _uiState.value.notes.firstOrNull { it.id == noteId } ?: return
        if (newRaw.isBlank()) {
            emitMessage("Isi catatan tidak boleh kosong.")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSummarizing = true) }
            val (newSummary, warning) = CloudAiSummarizer.summarizeWithCloudOrFallback(
                rawText = newRaw,
                explicitTitle = newTitle.ifBlank { null },
                category = category,
                mode = target.summaryMode,
                settings = _uiState.value.settings
            )
            updateNoteItem(noteId) {
                it.copy(
                    title = newTitle.ifBlank { newSummary.title },
                    category = category,
                    rawContent = newRaw,
                    summary = newSummary,
                    updatedAt = System.currentTimeMillis()
                )
            }
            _uiState.update { it.copy(isSummarizing = false) }
            emitMessage(warning ?: "Catatan & rangkuman berhasil diperbarui.")
        }
    }

    fun togglePin(noteId: String) {
        updateNoteItem(noteId) { it.copy(isPinned = !it.isPinned) }
    }

    fun deleteNote(noteId: String) {
        val target = _uiState.value.notes.firstOrNull { it.id == noteId } ?: return
        if (_uiState.value.activeAudioNoteId == noteId) {
            stopAudioPlayback()
        }
        val remaining = _uiState.value.notes.filterNot { it.id == noteId }
        viewModelScope.launch(Dispatchers.IO) {
            repo.deleteAudioFile(target.audioFileName)
            repo.saveNotes(remaining)
        }
        _uiState.update {
            it.copy(
                notes = remaining,
                selectedNoteId = if (it.selectedNoteId == noteId) null else it.selectedNoteId
            )
        }
        emitMessage("Catatan dihapus.")
    }

    fun toggleActionItem(noteId: String, itemId: String) {
        updateNoteItem(noteId) { note ->
            val updatedItems = note.summary.actionItems.map { item ->
                if (item.id == itemId) item.copy(isDone = !item.isDone) else item
            }
            note.copy(
                summary = note.summary.copy(actionItems = updatedItems),
                updatedAt = System.currentTimeMillis()
            )
        }
    }

    fun addManualActionItem(noteId: String, text: String, owner: String?, dueHint: String?) {
        val clean = text.trim()
        if (clean.isBlank()) return
        val newItem = ActionItem(
            text = clean,
            owner = owner?.trim()?.takeIf { it.isNotBlank() },
            dueHint = dueHint?.trim()?.takeIf { it.isNotBlank() }
        )
        updateNoteItem(noteId) { note ->
            note.copy(
                summary = note.summary.copy(
                    actionItems = note.summary.actionItems + newItem
                ),
                updatedAt = System.currentTimeMillis()
            )
        }
    }

    fun deleteActionItem(noteId: String, itemId: String) {
        updateNoteItem(noteId) { note ->
            note.copy(
                summary = note.summary.copy(
                    actionItems = note.summary.actionItems.filterNot { it.id == itemId }
                ),
                updatedAt = System.currentTimeMillis()
            )
        }
    }

    // --- Audio Recording ---
    fun startAudioRecording() {
        if (_uiState.value.isRecording) return
        stopAudioPlayback()
        val appContext = getApplication<Application>().applicationContext
        val outputFile = repo.createRecordingFile()

        try {
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            currentRecordingFile = outputFile
            _uiState.update { it.copy(isRecording = true, recordingElapsedMs = 0L) }

            recordingTimerJob?.cancel()
            recordingTimerJob = viewModelScope.launch {
                val startTime = System.currentTimeMillis()
                while (_uiState.value.isRecording) {
                    _uiState.update {
                        it.copy(recordingElapsedMs = System.currentTimeMillis() - startTime)
                    }
                    delay(250L)
                }
            }
        } catch (e: Exception) {
            outputFile.delete()
            mediaRecorder = null
            currentRecordingFile = null
            _uiState.update { it.copy(isRecording = false, recordingElapsedMs = 0L) }
            emitMessage("Gagal memulai mikrofon: ${e.message ?: "izin ditolak"}")
        }
    }

    fun stopRecordingAndSave(title: String?, transcriptText: String, category: NoteCategory) {
        val elapsed = _uiState.value.recordingElapsedMs
        val file = currentRecordingFile
        recordingTimerJob?.cancel()
        recordingTimerJob = null

        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
        } catch (_: Exception) {
            // Abaikan jika durasi terlalu pendek (<1 detik)
        } finally {
            mediaRecorder = null
            currentRecordingFile = null
            _uiState.update { it.copy(isRecording = false, recordingElapsedMs = 0L) }
        }

        val validFile = file?.takeIf { it.exists() && it.length() > 0L }
        createAndSummarizeNote(
            title = title?.takeIf { it.isNotBlank() } ?: "Rekaman ${category.label}",
            rawText = transcriptText,
            category = category,
            mode = if (category == NoteCategory.IDE) SummaryMode.IDEA else SummaryMode.MEETING,
            audioFileName = validFile?.name,
            audioDurationMs = elapsed
        )
    }

    fun cancelAudioRecording() {
        recordingTimerJob?.cancel()
        recordingTimerJob = null
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
        } catch (_: Exception) {
        } finally {
            mediaRecorder = null
            currentRecordingFile?.delete()
            currentRecordingFile = null
            _uiState.update { it.copy(isRecording = false, recordingElapsedMs = 0L) }
        }
    }

    // --- Audio Playback ---
    fun toggleAudioPlayback(note: NoteItem) {
        val file = repo.getAudioFile(note.audioFileName)
        if (file == null) {
            emitMessage("File rekaman tidak ditemukan.")
            return
        }

        val state = _uiState.value
        if (state.activeAudioNoteId == note.id && mediaPlayer != null) {
            if (state.isPlayingAudio) {
                mediaPlayer?.pause()
                playbackProgressJob?.cancel()
                _uiState.update { it.copy(isPlayingAudio = false) }
            } else {
                mediaPlayer?.start()
                _uiState.update { it.copy(isPlayingAudio = true) }
                startPlaybackProgressWatcher()
            }
            return
        }

        stopAudioPlayback()
        try {
            val player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    playbackProgressJob?.cancel()
                    _uiState.update {
                        it.copy(isPlayingAudio = false, audioProgressMs = 0L)
                    }
                }
                start()
            }
            mediaPlayer = player
            _uiState.update {
                it.copy(
                    activeAudioNoteId = note.id,
                    isPlayingAudio = true,
                    audioProgressMs = 0L,
                    audioDurationMs = player.duration.toLong().coerceAtLeast(note.audioDurationMs)
                )
            }
            startPlaybackProgressWatcher()
        } catch (e: Exception) {
            emitMessage("Gagal memutar audio: ${e.message}")
        }
    }

    fun stopAudioPlayback() {
        playbackProgressJob?.cancel()
        playbackProgressJob = null
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        _uiState.update {
            it.copy(
                activeAudioNoteId = null,
                isPlayingAudio = false,
                audioProgressMs = 0L,
                audioDurationMs = 0L
            )
        }
    }

    private fun startPlaybackProgressWatcher() {
        playbackProgressJob?.cancel()
        playbackProgressJob = viewModelScope.launch {
            while (_uiState.value.isPlayingAudio && mediaPlayer != null) {
                val pos = runCatching { mediaPlayer?.currentPosition?.toLong() ?: 0L }.getOrDefault(0L)
                _uiState.update { it.copy(audioProgressMs = pos) }
                delay(200L)
            }
        }
    }

    // --- Import & Export ---
    fun importTextFile(uri: Uri) {
        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                NoteExporter.readTextFromUri(getApplication(), uri)
            }
            if (content.isNullOrBlank()) {
                emitMessage("File kosong atau tidak dapat dibaca.")
                return@launch
            }
            _uiState.update {
                it.copy(
                    activeTab = MainTab.QUICK_SUMMARIZER,
                    selectedNoteId = null,
                    quickDraftText = content.take(25_000)
                )
            }
            emitMessage("Teks file berhasil dimuat. Tekan 'Rangkum Sekarang'.")
        }
    }

    fun shareNoteText(note: NoteItem) {
        viewModelScope.launch {
            _events.emit(NoteUiEvent.ShareText(note.title, NoteExporter.formatForShare(note)))
        }
    }

    fun exportNotePdf(note: NoteItem) {
        viewModelScope.launch {
            try {
                val pdf = withContext(Dispatchers.IO) {
                    NoteExporter.exportNoteToPdf(getApplication(), note)
                }
                _events.emit(NoteUiEvent.SharePdf(pdf))
            } catch (e: Exception) {
                emitMessage("Gagal membuat PDF: ${e.message}")
            }
        }
    }

    // --- Settings ---
    fun saveSettings(newSettings: AiSettings) {
        repo.saveSettings(newSettings)
        _uiState.update { it.copy(settings = newSettings) }
        emitMessage("Pengaturan AI disimpan.")
    }

    fun testAiConnection(candidateSettings: AiSettings) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingConnection = true) }
            val result = CloudAiSummarizer.testConnection(candidateSettings)
            _uiState.update { it.copy(isTestingConnection = false) }
            result.onSuccess { msg -> emitMessage(msg) }
                .onFailure { err -> emitMessage("Tes gagal: ${err.message}") }
        }
    }

    private fun updateNoteItem(noteId: String, transform: (NoteItem) -> NoteItem) {
        val updated = _uiState.value.notes.map { note ->
            if (note.id == noteId) transform(note) else note
        }
        _uiState.update { it.copy(notes = updated) }
        viewModelScope.launch(Dispatchers.IO) {
            repo.saveNotes(updated)
        }
    }

    private fun emitMessage(text: String) {
        viewModelScope.launch {
            _events.emit(NoteUiEvent.ShowMessage(text))
        }
    }

    override fun onCleared() {
        super.onCleared()
        cancelAudioRecording()
        stopAudioPlayback()
    }

    companion object {
        fun formatDuration(ms: Long): String {
            val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return String.format("%02d:%02d", minutes, seconds)
        }
    }
}
