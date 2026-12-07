package com.bangunstudio.notekita

import com.bangunstudio.notekita.data.CloudAiSummarizer
import com.bangunstudio.notekita.data.SmartNoteSummarizer
import com.bangunstudio.notekita.model.NoteCategory
import com.bangunstudio.notekita.model.SummaryMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteSummarizerTest {

    @Test
    fun `smart offline summarizer extracts decisions, action items, and keywords`() {
        val transcript = """
            Judul: Rapat Persiapan Peluncuran NoteKita
            Tim sepakat meluncurkan NoteKita versi pertama pada hari Senin.
            Keputusan final: warna utama memakai Indigo dan Teal agar senada dengan ScanKita.
            @Dina tolong siapkan materi visual untuk Play Store besok pagi.
            @Rizky akan menguji perekam suara serta ekspor PDF minggu depan.
        """.trimIndent()

        val result = SmartNoteSummarizer.summarize(
            rawText = transcript,
            category = NoteCategory.RAPAT,
            mode = SummaryMode.MEETING
        )

        assertEquals("Rapat Persiapan Peluncuran NoteKita", result.title)
        assertTrue(result.executiveSummary.isNotBlank())
        assertTrue(result.decisions.isNotEmpty())
        assertTrue(result.actionItems.size >= 2)
        assertTrue(result.actionItems.any { it.owner == "Dina" })
        assertTrue(result.actionItems.any { it.dueHint?.contains("besok", ignoreCase = true) == true })
        assertTrue(result.keywords.isNotEmpty())
        assertTrue(result.followUpDraft.contains("NoteKita"))
    }

    @Test
    fun `smart offline summarizer handles blank input gracefully`() {
        val result = SmartNoteSummarizer.summarize("   ")
        assertEquals("Catatan Kosong", result.title)
        assertTrue(result.actionItems.isEmpty())
    }

    @Test
    fun `cloud json parser strips markdown fences and parses structured fields`() {
        val raw = """
            ```json
            {
              "title": "Evaluasi Sprint 4",
              "executiveSummary": "Sprint berjalan lancar dan siap rilis.",
              "keyPoints": ["Performa meningkat", "UI lebih rapi"],
              "decisions": ["Rilis dilakukan Jumat"],
              "actionItems": [
                {"text": "Deploy build APK", "owner": "Andi", "dueHint": "Jumat"}
              ],
              "keywords": ["Sprint", "Rilis"],
              "followUpDraft": "Ringkasan Evaluasi Sprint 4"
            }
            ```
        """.trimIndent()

        val parsed = CloudAiSummarizer.parseAiJson(raw, "Google Gemini API")
        assertEquals("Evaluasi Sprint 4", parsed.title)
        assertEquals("Google Gemini API", parsed.engineUsed)
        assertEquals(2, parsed.keyPoints.size)
        assertEquals(1, parsed.decisions.size)
        assertEquals(1, parsed.actionItems.size)
        assertEquals("Andi", parsed.actionItems.first().owner)
        assertFalse(parsed.actionItems.first().isDone)
    }
}
