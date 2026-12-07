package com.bangunstudio.notekita.model

import java.util.UUID

enum class MainTab(val label: String) {
    NOTES("Catatan"),
    QUICK_SUMMARIZER("Rangkum"),
    TASKS_SETTINGS("Tugas & AI")
}

enum class NoteCategory(val label: String) {
    RAPAT("Rapat"),
    IDE("Ide"),
    KULIAH("Kuliah"),
    PROYEK("Proyek"),
    UMUM("Umum")
}

enum class SummaryMode(val label: String, val description: String) {
    MEETING("Notulen Rapat", "Ringkasan, keputusan, dan daftar tugas"),
    IDEA("Ide & Brainstorm", "Konsep inti, poin penting, dan langkah awal"),
    BULLETS("Poin Utama", "Ringkas cepat dalam daftar poin padat"),
    STUDY("Catatan Belajar", "Konsep kunci dan kesimpulan materi"),
    FOLLOW_UP("Draft Tindak Lanjut", "Siap salin untuk WhatsApp atau Email")
}

enum class SummaryTone(val label: String) {
    RINGKAS("Ringkas & Padat"),
    PROFESIONAL("Profesional"),
    SANTAI("Santai & Jelas")
}

enum class AiProvider(val label: String, val subtitle: String) {
    OFFLINE_SMART(
        "Smart Offline (Bawaan)",
        "Gratis, cepat, tanpa internet & tanpa API key"
    ),
    GEMINI(
        "Google Gemini API",
        "Rangkuman AI mendalam dengan API key Gemini Anda"
    ),
    OPENAI_COMPAT(
        "OpenAI / Groq / OpenRouter",
        "Endpoint kompatibel OpenAI Chat Completions"
    )
}

data class ActionItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val owner: String? = null,
    val dueHint: String? = null,
    val isDone: Boolean = false
)

data class NoteSummaryResult(
    val title: String,
    val executiveSummary: String,
    val keyPoints: List<String>,
    val decisions: List<String>,
    val actionItems: List<ActionItem>,
    val keywords: List<String>,
    val followUpDraft: String,
    val engineUsed: String,
    val generatedAt: Long = System.currentTimeMillis()
)

data class NoteItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val category: NoteCategory = NoteCategory.RAPAT,
    val rawContent: String,
    val summary: NoteSummaryResult,
    val audioFileName: String? = null,
    val audioDurationMs: Long = 0L,
    val isPinned: Boolean = false,
    val summaryMode: SummaryMode = SummaryMode.MEETING,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class AiSettings(
    val provider: AiProvider = AiProvider.OFFLINE_SMART,
    val apiKey: String = "",
    val modelName: String = "gemini-2.5-flash",
    val baseUrl: String = "https://api.openai.com/v1/chat/completions",
    val defaultTone: SummaryTone = SummaryTone.RINGKAS,
    val outputLanguage: String = "Indonesia"
)

data class CrossNoteTask(
    val noteId: String,
    val noteTitle: String,
    val category: NoteCategory,
    val item: ActionItem
)
