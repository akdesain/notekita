package com.bangunstudio.notekita.data

import com.bangunstudio.notekita.model.ActionItem
import com.bangunstudio.notekita.model.AiProvider
import com.bangunstudio.notekita.model.AiSettings
import com.bangunstudio.notekita.model.NoteCategory
import com.bangunstudio.notekita.model.NoteSummaryResult
import com.bangunstudio.notekita.model.SummaryMode
import com.bangunstudio.notekita.model.SummaryTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Klien AI opsional untuk Google Gemini API & OpenAI-compatible API (Groq, OpenAI, OpenRouter).
 * Menggunakan HttpURLConnection standar agar ringan tanpa dependency jaringan tambahan.
 */
object CloudAiSummarizer {

    suspend fun summarizeWithCloudOrFallback(
        rawText: String,
        explicitTitle: String?,
        category: NoteCategory,
        mode: SummaryMode,
        settings: AiSettings
    ): Pair<NoteSummaryResult, String?> = withContext(Dispatchers.IO) {
        if (settings.provider == AiProvider.OFFLINE_SMART || settings.apiKey.isBlank()) {
            val local = SmartNoteSummarizer.summarize(
                rawText = rawText,
                explicitTitle = explicitTitle,
                category = category,
                mode = mode,
                tone = settings.defaultTone,
                outputLanguage = settings.outputLanguage
            )
            return@withContext local to null
        }

        val prompt = buildStructuredPrompt(
            rawText = rawText,
            explicitTitle = explicitTitle,
            category = category,
            mode = mode,
            tone = settings.defaultTone,
            outputLanguage = settings.outputLanguage
        )

        return@withContext try {
            val rawResponse = when (settings.provider) {
                AiProvider.GEMINI -> callGemini(settings, prompt)
                AiProvider.OPENAI_COMPAT -> callOpenAiCompatible(settings, prompt)
                AiProvider.OFFLINE_SMART -> ""
            }
            val parsed = parseAiJson(rawResponse, settings.provider.label)
            parsed to null
        } catch (e: Exception) {
            val fallback = SmartNoteSummarizer.summarize(
                rawText = rawText,
                explicitTitle = explicitTitle,
                category = category,
                mode = mode,
                tone = settings.defaultTone,
                outputLanguage = settings.outputLanguage
            )
            fallback to "AI Cloud gagal (${e.message ?: "koneksi bermasalah"}), dialihkan ke Smart Offline."
        }
    }

    suspend fun testConnection(settings: AiSettings): Result<String> = withContext(Dispatchers.IO) {
        if (settings.provider == AiProvider.OFFLINE_SMART) {
            return@withContext Result.success("Smart Offline siap digunakan tanpa internet.")
        }
        if (settings.apiKey.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("API Key belum diisi."))
        }
        return@withContext try {
            val pingPrompt = "Balas dengan JSON: {\"status\":\"ok\",\"message\":\"NoteKita terhubung\"}"
            val response = when (settings.provider) {
                AiProvider.GEMINI -> callGemini(settings, pingPrompt)
                AiProvider.OPENAI_COMPAT -> callOpenAiCompatible(settings, pingPrompt)
                AiProvider.OFFLINE_SMART -> ""
            }
            if (response.isNotBlank()) {
                Result.success("Koneksi ${settings.provider.label} berhasil!")
            } else {
                Result.failure(IllegalStateException("Respons kosong dari server AI."))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildStructuredPrompt(
        rawText: String,
        explicitTitle: String?,
        category: NoteCategory,
        mode: SummaryMode,
        tone: SummaryTone,
        outputLanguage: String
    ): String {
        return """
            Anda adalah asisten pencatat & perangkum cerdas bernama NoteKita.
            Tugas: Rangkum catatan/transkrip berikut dalam bahasa $outputLanguage dengan gaya ${tone.label}.
            Kategori: ${category.label}
            Mode Rangkuman: ${mode.label} (${mode.description})
            ${if (!explicitTitle.isNullOrBlank()) "Judul yang diminta: $explicitTitle" else ""}

            Kembalikan HANYA JSON valid (tanpa markdown fence) dengan struktur persis berikut:
            {
              "title": "Judul singkat maksimal 8 kata",
              "executiveSummary": "Ringkasan padat 2-4 kalimat",
              "keyPoints": ["Poin penting 1", "Poin penting 2"],
              "decisions": ["Keputusan rapat jika ada"],
              "actionItems": [
                {"text": "Deskripsi tugas spesifik", "owner": "Nama PIC atau null", "dueHint": "Tenggat atau null"}
              ],
              "keywords": ["Topik1", "Topik2", "Topik3"],
              "followUpDraft": "Pesan tindak lanjut rapi siap kirim ke WhatsApp"
            }

            TEKS CATATAN:
            $rawText
        """.trimIndent()
    }

    private fun callGemini(settings: AiSettings, prompt: String): String {
        val model = settings.modelName.ifBlank { "gemini-2.5-flash" }.trim()
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=${settings.apiKey.trim()}"
        val body = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", prompt) })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.3)
                put("responseMimeType", "application/json")
            })
        }

        val responseText = postJson(endpoint, body.toString(), emptyMap())
        val root = JSONObject(responseText)
        val candidates = root.getJSONArray("candidates")
        val content = candidates.getJSONObject(0).getJSONObject("content")
        val parts = content.getJSONArray("parts")
        return parts.getJSONObject(0).getString("text")
    }

    private fun callOpenAiCompatible(settings: AiSettings, prompt: String): String {
        val endpoint = settings.baseUrl.ifBlank { "https://api.openai.com/v1/chat/completions" }.trim()
        val model = settings.modelName.ifBlank { "gpt-4o-mini" }.trim()
        val body = JSONObject().apply {
            put("model", model)
            put("temperature", 0.3)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", "You are NoteKita AI note summarizer. Output valid JSON only.")
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", prompt)
                })
            })
        }

        val headers = mapOf("Authorization" to "Bearer ${settings.apiKey.trim()}")
        val responseText = postJson(endpoint, body.toString(), headers)
        val root = JSONObject(responseText)
        val choices = root.getJSONArray("choices")
        return choices.getJSONObject(0).getJSONObject("message").getString("content")
    }

    private fun postJson(
        urlString: String,
        jsonBody: String,
        headers: Map<String, String>
    ): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20000
            readTimeout = 35000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }

        return try {
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(jsonBody)
                writer.flush()
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code: ${text.take(180)}")
            }
            text
        } finally {
            connection.disconnect()
        }
    }

    internal fun parseAiJson(raw: String, engineName: String): NoteSummaryResult {
        val cleaned = raw
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        val jsonString = if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
        val obj = JSONObject(jsonString)

        val keyPoints = obj.optJSONArray("keyPoints").toStringList()
        val decisions = obj.optJSONArray("decisions").toStringList()
        val keywords = obj.optJSONArray("keywords").toStringList()

        val actions = mutableListOf<ActionItem>()
        val actionArray = obj.optJSONArray("actionItems")
        if (actionArray != null) {
            for (i in 0 until actionArray.length()) {
                val item = actionArray.optJSONObject(i) ?: continue
                val text = item.optString("text").trim()
                if (text.isBlank()) continue
                val owner = item.optString("owner").takeIf { it.isNotBlank() && it != "null" }
                val due = item.optString("dueHint").takeIf { it.isNotBlank() && it != "null" }
                actions.add(ActionItem(text = text, owner = owner, dueHint = due))
            }
        }

        val title = obj.optString("title").ifBlank { "Ringkasan Catatan" }
        val executive = obj.optString("executiveSummary").ifBlank { "Ringkasan berhasil dibuat." }
        val followUp = obj.optString("followUpDraft").ifBlank { "$title\n\n$executive" }

        return NoteSummaryResult(
            title = title,
            executiveSummary = executive,
            keyPoints = keyPoints,
            decisions = decisions,
            actionItems = actions,
            keywords = keywords,
            followUpDraft = followUp,
            engineUsed = engineName
        )
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until length()) {
            val s = optString(i).trim()
            if (s.isNotBlank()) out.add(s)
        }
        return out
    }
}
