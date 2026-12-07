package com.bangunstudio.notekita.data

import android.content.Context
import com.bangunstudio.notekita.model.ActionItem
import com.bangunstudio.notekita.model.AiProvider
import com.bangunstudio.notekita.model.AiSettings
import com.bangunstudio.notekita.model.NoteCategory
import com.bangunstudio.notekita.model.NoteItem
import com.bangunstudio.notekita.model.NoteSummaryResult
import com.bangunstudio.notekita.model.SummaryMode
import com.bangunstudio.notekita.model.SummaryTone
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class NoteRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences("notekita_prefs", Context.MODE_PRIVATE)
    private val notesFile = File(context.filesDir, "notekita_notes.json")
    private val recordingsDir = File(context.filesDir, "recordings").apply { mkdirs() }

    fun loadNotes(): List<NoteItem> {
        if (!notesFile.exists()) {
            if (!prefs.getBoolean(KEY_SEED_DONE, false)) {
                val seeded = createStarterNotes()
                saveNotes(seeded)
                prefs.edit().putBoolean(KEY_SEED_DONE, true).apply()
                return seeded
            }
            return emptyList()
        }
        return try {
            val raw = notesFile.readText(Charsets.UTF_8)
            if (raw.isBlank()) emptyList() else parseNotesJson(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveNotes(notes: List<NoteItem>) {
        val array = JSONArray()
        notes.forEach { array.put(it.toJson()) }
        notesFile.writeText(array.toString(), Charsets.UTF_8)
    }

    fun loadSettings(): AiSettings {
        val providerName = prefs.getString(KEY_PROVIDER, AiProvider.OFFLINE_SMART.name)
        val toneName = prefs.getString(KEY_TONE, SummaryTone.RINGKAS.name)
        return AiSettings(
            provider = runCatching { AiProvider.valueOf(providerName ?: "") }.getOrDefault(AiProvider.OFFLINE_SMART),
            apiKey = prefs.getString(KEY_API_KEY, "") ?: "",
            modelName = prefs.getString(KEY_MODEL, "gemini-2.5-flash") ?: "gemini-2.5-flash",
            baseUrl = prefs.getString(KEY_BASE_URL, "https://api.openai.com/v1/chat/completions")
                ?: "https://api.openai.com/v1/chat/completions",
            defaultTone = runCatching { SummaryTone.valueOf(toneName ?: "") }.getOrDefault(SummaryTone.RINGKAS),
            outputLanguage = prefs.getString(KEY_LANGUAGE, "Indonesia") ?: "Indonesia"
        )
    }

    fun saveSettings(settings: AiSettings) {
        prefs.edit()
            .putString(KEY_PROVIDER, settings.provider.name)
            .putString(KEY_API_KEY, settings.apiKey)
            .putString(KEY_MODEL, settings.modelName)
            .putString(KEY_BASE_URL, settings.baseUrl)
            .putString(KEY_TONE, settings.defaultTone.name)
            .putString(KEY_LANGUAGE, settings.outputLanguage)
            .apply()
    }

    fun createRecordingFile(): File {
        val name = "rekaman_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.m4a"
        return File(recordingsDir, name)
    }

    fun getAudioFile(fileName: String?): File? {
        if (fileName.isNullOrBlank()) return null
        val file = File(recordingsDir, fileName)
        return if (file.exists()) file else null
    }

    fun deleteAudioFile(fileName: String?) {
        if (fileName.isNullOrBlank()) return
        val file = File(recordingsDir, fileName)
        if (file.exists()) file.delete()
    }

    private fun createStarterNotes(): List<NoteItem> {
        val now = System.currentTimeMillis()
        val meetingRaw = """
            Rapat Mingguan Persiapan Rilis NoteKita v1.0
            Peserta: Tim Produk, Desain, dan Engineering.
            Kita sepakat untuk fokus pada kecepatan rangkum suara dan teks kurang dari 3 detik agar pengguna langsung merasakan manfaat tanpa login wajib.
            Untuk tampilan utama, tim desain sudah final memilih kombinasi warna Slate gelap dan Indigo-Teal agar serasi dengan ScanKita.
            @Dina tolong siapkan banner Play Store dan ikon aplikasi paling lambat Jumat.
            @Rizky akan menguji perekam suara serta ekspor PDF notulen besok pagi.
            Tim QA perlu mengecek performa rangkuman offline di HP RAM 3 GB minggu ini.
        """.trimIndent()

        val ideaRaw = """
            Ide Fitur & Monetisasi Ekosistem Kita (ScanKita + NoteKita)
            - Tambahkan tombol ekspor notulen langsung ke PDF dan format pesan WhatsApp rapi.
            - Sediakan mode Smart Offline sebagai default supaya tetap jalan saat sinyal rapat di ruang bawah tanah jelek.
            - Pengguna pro bisa menghubungkan API Key Gemini sendiri tanpa biaya langganan mahal.
            - Perlu siapkan template khusus catatan kuliah dan ide konten kreator.
        """.trimIndent()

        val meetingSummary = SmartNoteSummarizer.summarize(
            rawText = meetingRaw,
            explicitTitle = "Rapat Rilis NoteKita v1.0",
            category = NoteCategory.RAPAT,
            mode = SummaryMode.MEETING
        )
        val ideaSummary = SmartNoteSummarizer.summarize(
            rawText = ideaRaw,
            explicitTitle = "Ide Ekosistem ScanKita & NoteKita",
            category = NoteCategory.IDE,
            mode = SummaryMode.IDEA
        )

        return listOf(
            NoteItem(
                title = meetingSummary.title,
                category = NoteCategory.RAPAT,
                rawContent = meetingRaw,
                summary = meetingSummary,
                isPinned = true,
                summaryMode = SummaryMode.MEETING,
                createdAt = now - 3_600_000L,
                updatedAt = now - 3_600_000L
            ),
            NoteItem(
                title = ideaSummary.title,
                category = NoteCategory.IDE,
                rawContent = ideaRaw,
                summary = ideaSummary,
                isPinned = false,
                summaryMode = SummaryMode.IDEA,
                createdAt = now - 7_200_000L,
                updatedAt = now - 7_200_000L
            )
        )
    }

    private fun NoteItem.toJson(): JSONObject {
        return JSONObject().apply {
            put("id", id)
            put("title", title)
            put("category", category.name)
            put("rawContent", rawContent)
            put("audioFileName", audioFileName ?: JSONObject.NULL)
            put("audioDurationMs", audioDurationMs)
            put("isPinned", isPinned)
            put("summaryMode", summaryMode.name)
            put("createdAt", createdAt)
            put("updatedAt", updatedAt)
            put("summary", summary.toJson())
        }
    }

    private fun NoteSummaryResult.toJson(): JSONObject {
        return JSONObject().apply {
            put("title", title)
            put("executiveSummary", executiveSummary)
            put("keyPoints", JSONArray(keyPoints))
            put("decisions", JSONArray(decisions))
            put("keywords", JSONArray(keywords))
            put("followUpDraft", followUpDraft)
            put("engineUsed", engineUsed)
            put("generatedAt", generatedAt)
            put("actionItems", JSONArray().apply {
                actionItems.forEach { item ->
                    put(JSONObject().apply {
                        put("id", item.id)
                        put("text", item.text)
                        put("owner", item.owner ?: JSONObject.NULL)
                        put("dueHint", item.dueHint ?: JSONObject.NULL)
                        put("isDone", item.isDone)
                    })
                }
            })
        }
    }

    private fun parseNotesJson(raw: String): List<NoteItem> {
        val array = JSONArray(raw)
        val result = mutableListOf<NoteItem>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val sumObj = obj.optJSONObject("summary") ?: continue
            val actionsArr = sumObj.optJSONArray("actionItems")
            val actions = mutableListOf<ActionItem>()
            if (actionsArr != null) {
                for (j in 0 until actionsArr.length()) {
                    val a = actionsArr.optJSONObject(j) ?: continue
                    actions.add(
                        ActionItem(
                            id = a.optString("id").ifBlank { UUID.randomUUID().toString() },
                            text = a.optString("text"),
                            owner = a.optString("owner").takeIf { it.isNotBlank() && it != "null" },
                            dueHint = a.optString("dueHint").takeIf { it.isNotBlank() && it != "null" },
                            isDone = a.optBoolean("isDone", false)
                        )
                    )
                }
            }
            val summary = NoteSummaryResult(
                title = sumObj.optString("title", "Catatan"),
                executiveSummary = sumObj.optString("executiveSummary", ""),
                keyPoints = sumObj.optJSONArray("keyPoints").toStringList(),
                decisions = sumObj.optJSONArray("decisions").toStringList(),
                actionItems = actions,
                keywords = sumObj.optJSONArray("keywords").toStringList(),
                followUpDraft = sumObj.optString("followUpDraft", ""),
                engineUsed = sumObj.optString("engineUsed", "Smart Offline"),
                generatedAt = sumObj.optLong("generatedAt", System.currentTimeMillis())
            )
            result.add(
                NoteItem(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    title = obj.optString("title", summary.title),
                    category = runCatching {
                        NoteCategory.valueOf(obj.optString("category"))
                    }.getOrDefault(NoteCategory.RAPAT),
                    rawContent = obj.optString("rawContent", ""),
                    summary = summary,
                    audioFileName = obj.optString("audioFileName").takeIf { it.isNotBlank() && it != "null" },
                    audioDurationMs = obj.optLong("audioDurationMs", 0L),
                    isPinned = obj.optBoolean("isPinned", false),
                    summaryMode = runCatching {
                        SummaryMode.valueOf(obj.optString("summaryMode"))
                    }.getOrDefault(SummaryMode.MEETING),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            )
        }
        return result
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        val list = mutableListOf<String>()
        for (i in 0 until length()) {
            val v = optString(i).trim()
            if (v.isNotBlank()) list.add(v)
        }
        return list
    }

    companion object {
        private const val KEY_SEED_DONE = "seed_done"
        private const val KEY_PROVIDER = "ai_provider"
        private const val KEY_API_KEY = "ai_api_key"
        private const val KEY_MODEL = "ai_model"
        private const val KEY_BASE_URL = "ai_base_url"
        private const val KEY_TONE = "ai_tone"
        private const val KEY_LANGUAGE = "ai_language"
    }
}
