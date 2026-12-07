package com.bangunstudio.notekita.data

import com.bangunstudio.notekita.model.ActionItem
import com.bangunstudio.notekita.model.NoteCategory
import com.bangunstudio.notekita.model.NoteSummaryResult
import com.bangunstudio.notekita.model.SummaryMode
import com.bangunstudio.notekita.model.SummaryTone
import java.util.Locale
import kotlin.math.min

/**
 * Mesin perangkum lokal (Smart Offline Engine) untuk Bahasa Indonesia & Inggris.
 * Menganalisis struktur transkrip/catatan, mengekstrak ringkasan eksekutif, poin penting,
 * keputusan rapat, daftar tugas (action items), kata kunci, dan draft tindak lanjut.
 */
object SmartNoteSummarizer {

    private val stopWords = setOf(
        // Indonesia
        "yang", "dan", "di", "ke", "dari", "pada", "untuk", "dengan", "atau", "ini", "itu",
        "adalah", "akan", "sudah", "telah", "sedang", "bisa", "dapat", "juga", "saja", "lebih",
        "karena", "sebab", "jika", "kalau", "maka", "jadi", "agar", "supaya", "oleh", "dalam",
        "tidak", "bukan", "ya", "iya", "nah", "jadi", "oke", "baik", "kami", "kita", "saya",
        "aku", "kamu", "anda", "mereka", "dia", "nya", "tersebut", "seperti", "tentang",
        "antara", "saat", "ketika", "masih", "lagi", "sangat", "cukup", "hanya", "semua",
        "setiap", "beberapa", "hal", "ada", "pun", "lah", "kah", "nih", "tuh", "sih", "dong",
        "banget", "memang", "lalu", "kemudian", "setelah", "sebelum", "hingga", "sampai",
        // Inggris
        "the", "and", "is", "are", "was", "were", "to", "of", "in", "on", "for", "with",
        "that", "this", "it", "as", "at", "by", "from", "or", "an", "be", "we", "you",
        "they", "he", "she", "but", "not", "have", "has", "had", "will", "would", "can",
        "could", "should", "so", "if", "then", "also", "about", "just", "very"
    )

    private val decisionSignals = listOf(
        "sepakat", "disepakati", "diputuskan", "keputusan", "disetujui", "setuju",
        "final", "fix", "ditetapkan", "memilih", "kita pakai", "akan menggunakan",
        "resmi", "deal", "agreed", "decided", "decision", "approved", "concluded"
    )

    private val actionSignals = listOf(
        "harus", "perlu", "tolong", "mintol", "mohon", "akan ", "siapkan", "kirim",
        "buatkan", "bikin", "kerjakan", "hubungi", "cek ", "periksa", "revisi",
        "update", "follow up", "follow-up", "tindak lanjut", "deadline", "tenggat",
        "target", "pic", "tugas", "action", "todo", "to-do", "jangan lupa",
        "pastikan", "jadwalkan", "rapikan", "upload", "rilis", "deploy", "kumpulkan"
    )

    private val duePatterns = listOf(
        Regex("""\b(hari ini|besok|lusa|minggu ini|minggu depan|bulan depan|akhir bulan)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(senin|selasa|rabu|kamis|jumat|sabtu|minggu)(?:\s+depan)?\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(tanggal\s+\d{1,2}(?:\s+[a-zA-Z]+)?|\d{1,2}/\d{1,2}(?:/\d{2,4})?)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(today|tomorrow|next week|friday|monday|eod|eow)\b""", RegexOption.IGNORE_CASE)
    )

    private val explicitOwnerPattern = Regex(
        """(?:@([A-Za-z][A-Za-z0-9_]{1,20})|\bPIC\s*[:\-]\s*([A-Za-z][A-Za-z\s]{1,20}?)(?=[,.;\n]|$))""",
        RegexOption.IGNORE_CASE
    )

    private val leadingActorPattern = Regex(
        """^(?:Mas|Mbak|Pak|Bu|Kak|Bang)?\s*([A-Z][a-z]{2,15})\s+(?:akan|harus|perlu|tolong|bertugas|menyiapkan|membuat|mengirim|menghubungi)\b"""
    )

    fun summarize(
        rawText: String,
        explicitTitle: String? = null,
        category: NoteCategory = NoteCategory.RAPAT,
        mode: SummaryMode = SummaryMode.MEETING,
        tone: SummaryTone = SummaryTone.RINGKAS,
        outputLanguage: String = "Indonesia"
    ): NoteSummaryResult {
        val cleaned = normalizeText(rawText)
        if (cleaned.isBlank()) {
            val fallbackTitle = explicitTitle?.takeIf { it.isNotBlank() } ?: "Catatan Kosong"
            return NoteSummaryResult(
                title = fallbackTitle,
                executiveSummary = "Belum ada isi catatan untuk dirangkum.",
                keyPoints = emptyList(),
                decisions = emptyList(),
                actionItems = emptyList(),
                keywords = emptyList(),
                followUpDraft = fallbackTitle,
                engineUsed = "Smart Offline"
            )
        }

        val lines = cleaned.lines().map { it.trim() }.filter { it.isNotBlank() }
        val sentences = extractSentences(cleaned)
        val wordFreq = computeWordFrequencies(cleaned)
        val keywords = extractTopKeywords(wordFreq, limit = 5)

        val scored = sentences.mapIndexed { index, sentence ->
            val score = scoreSentence(sentence, index, sentences.size, wordFreq)
            IndexedSentence(index, sentence, score)
        }

        val summaryCount = when (tone) {
            SummaryTone.RINGKAS -> min(3, sentences.size)
            SummaryTone.PROFESIONAL -> min(4, sentences.size)
            SummaryTone.SANTAI -> min(3, sentences.size)
        }.coerceAtLeast(1)

        val topForSummary = scored
            .sortedByDescending { it.score }
            .take(summaryCount)
            .sortedBy { it.index }
            .map { cleanBulletPrefix(it.text) }

        val executiveSummary = buildExecutiveSummary(
            selected = topForSummary,
            mode = mode,
            tone = tone,
            outputLanguage = outputLanguage
        )

        val decisions = extractDecisions(sentences, lines)
        val actionItems = extractActionItems(sentences, lines)

        val keyPointsLimit = if (mode == SummaryMode.BULLETS) 7 else 5
        val keyPoints = extractKeyPoints(
            scored = scored,
            lines = lines,
            decisions = decisions,
            limit = keyPointsLimit
        )

        val resolvedTitle = resolveTitle(
            explicitTitle = explicitTitle,
            lines = lines,
            sentences = sentences,
            keywords = keywords,
            category = category
        )

        val followUpDraft = buildFollowUpDraft(
            title = resolvedTitle,
            executiveSummary = executiveSummary,
            keyPoints = keyPoints,
            decisions = decisions,
            actionItems = actionItems,
            mode = mode,
            outputLanguage = outputLanguage
        )

        return NoteSummaryResult(
            title = resolvedTitle,
            executiveSummary = executiveSummary,
            keyPoints = keyPoints,
            decisions = decisions,
            actionItems = actionItems,
            keywords = keywords,
            followUpDraft = followUpDraft,
            engineUsed = "Smart Offline"
        )
    }

    private data class IndexedSentence(
        val index: Int,
        val text: String,
        val score: Double
    )

    private fun normalizeText(input: String): String {
        return input
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("[ \t]+"), " ")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun extractSentences(text: String): List<String> {
        val result = mutableListOf<String>()
        val paragraphs = text.split("\n")
        for (paragraph in paragraphs) {
            val trimmed = paragraph.trim()
            if (trimmed.isBlank()) continue
            // Jika baris sudah berbentuk bullet pendek, pertahankan per baris
            if (trimmed.startsWith("-") || trimmed.startsWith("*") || trimmed.startsWith("•") ||
                Regex("""^\d+[.)]\s+""").containsMatchIn(trimmed)
            ) {
                result.add(trimmed)
                continue
            }
            val parts = trimmed.split(Regex("""(?<=[.!?])\s+(?=[A-Z0-9@#•\-\[])"""))
            for (part in parts) {
                val clean = part.trim()
                if (clean.length >= 4) {
                    result.add(clean)
                }
            }
        }
        return if (result.isEmpty()) listOf(text) else result
    }

    private fun tokenize(text: String): List<String> {
        return Regex("""[a-zA-Z0-9]{3,}""")
            .findAll(text.lowercase(Locale.ROOT))
            .map { it.value }
            .filter { it !in stopWords && !it.all { ch -> ch.isDigit() } }
            .toList()
    }

    private fun computeWordFrequencies(text: String): Map<String, Int> {
        val counts = mutableMapOf<String, Int>()
        for (token in tokenize(text)) {
            counts[token] = (counts[token] ?: 0) + 1
        }
        return counts
    }

    private fun extractTopKeywords(freq: Map<String, Int>, limit: Int): List<String> {
        return freq.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenByDescending { it.key.length })
            .take(limit)
            .map { entry ->
                entry.key.replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString()
                }
            }
    }

    private fun scoreSentence(
        sentence: String,
        index: Int,
        total: Int,
        freq: Map<String, Int>
    ): Double {
        val tokens = tokenize(sentence)
        if (tokens.isEmpty()) return 0.1

        val tfScore = tokens.sumOf { freq[it] ?: 0 }.toDouble() / (tokens.size + 2.0)
        val positionBonus = when {
            index == 0 -> 1.35
            index == total - 1 -> 1.15
            index < 3 -> 1.1
            else -> 1.0
        }
        val lower = sentence.lowercase(Locale.ROOT)
        val signalBonus = when {
            decisionSignals.any { lower.contains(it) } -> 1.4
            actionSignals.any { lower.contains(it) } -> 1.25
            lower.contains("kesimpulan") || lower.contains("intinya") || lower.contains("ringkas") -> 1.45
            else -> 1.0
        }
        val lengthPenalty = if (sentence.length < 18) 0.65 else 1.0
        return tfScore * positionBonus * signalBonus * lengthPenalty
    }

    private fun buildExecutiveSummary(
        selected: List<String>,
        mode: SummaryMode,
        tone: SummaryTone,
        outputLanguage: String
    ): String {
        val joined = selected.joinToString(" ") { sentence ->
            val trimmed = sentence.trim()
            if (trimmed.endsWith(".") || trimmed.endsWith("!") || trimmed.endsWith("?")) trimmed else "$trimmed."
        }
        if (outputLanguage.equals("Inggris", ignoreCase = true)) {
            return when (mode) {
                SummaryMode.MEETING -> "Meeting recap: $joined"
                SummaryMode.IDEA -> "Core idea summary: $joined"
                SummaryMode.STUDY -> "Study notes recap: $joined"
                else -> joined
            }
        }
        return when (tone) {
            SummaryTone.PROFESIONAL -> when (mode) {
                SummaryMode.MEETING -> "Ringkasan pembahasan rapat: $joined"
                SummaryMode.IDEA -> "Konsep utama yang diusulkan: $joined"
                SummaryMode.STUDY -> "Inti sari materi pembelajaran: $joined"
                else -> joined
            }
            SummaryTone.SANTAI -> when (mode) {
                SummaryMode.MEETING -> "Intinya dari obrolan tadi: $joined"
                SummaryMode.IDEA -> "Gagasan utamanya begini: $joined"
                else -> joined
            }
            SummaryTone.RINGKAS -> joined
        }
    }

    private fun extractDecisions(sentences: List<String>, lines: List<String>): List<String> {
        val candidates = (lines + sentences).distinct()
        val found = mutableListOf<String>()
        for (raw in candidates) {
            val clean = cleanBulletPrefix(raw)
            val lower = clean.lowercase(Locale.ROOT)
            if (decisionSignals.any { lower.contains(it) } && clean.length >= 12) {
                if (found.none { it.equals(clean, ignoreCase = true) }) {
                    found.add(clean)
                }
            }
        }
        return found.take(5)
    }

    private fun extractActionItems(sentences: List<String>, lines: List<String>): List<ActionItem> {
        val candidates = (lines + sentences)
            .map { it.trim() }
            .filter { it.length >= 8 }
            .distinct()

        val items = mutableListOf<ActionItem>()
        for (raw in candidates) {
            val lower = raw.lowercase(Locale.ROOT)
            val isCheckbox = raw.startsWith("- [ ]") || raw.startsWith("[ ]") || raw.startsWith("TODO", ignoreCase = true)
            val hasActionSignal = actionSignals.any { lower.contains(it) }
            if (!isCheckbox && !hasActionSignal) continue

            val cleanTask = cleanBulletPrefix(
                raw.removePrefix("- [ ]").removePrefix("[ ]").trim()
            )
            if (cleanTask.length < 6) continue
            if (items.any { it.text.equals(cleanTask, ignoreCase = true) }) continue

            val owner = extractOwner(cleanTask)
            val dueHint = extractDueHint(cleanTask)
            items.add(
                ActionItem(
                    text = cleanTask,
                    owner = owner,
                    dueHint = dueHint,
                    isDone = false
                )
            )
        }
        return items.take(8)
    }

    private fun extractOwner(text: String): String? {
        val explicit = explicitOwnerPattern.find(text)
        if (explicit != null) {
            return (explicit.groupValues[1].ifBlank { explicit.groupValues[2] }).trim().take(24)
        }
        val actor = leadingActorPattern.find(text)
        if (actor != null) {
            val name = actor.groupValues[1].trim()
            if (name.lowercase(Locale.ROOT) !in stopWords) {
                return name
            }
        }
        return null
    }

    private fun extractDueHint(text: String): String? {
        for (pattern in duePatterns) {
            val match = pattern.find(text)
            if (match != null) {
                return match.value.trim()
            }
        }
        return null
    }

    private fun extractKeyPoints(
        scored: List<IndexedSentence>,
        lines: List<String>,
        decisions: List<String>,
        limit: Int
    ): List<String> {
        val bulletLines = lines
            .filter {
                it.startsWith("-") || it.startsWith("*") || it.startsWith("•") ||
                    Regex("""^\d+[.)]\s+""").containsMatchIn(it)
            }
            .map { cleanBulletPrefix(it) }
            .filter { it.length >= 8 }

        val rankedSentences = scored
            .sortedByDescending { it.score }
            .map { cleanBulletPrefix(it.text) }
            .filter { it.length >= 10 }

        val combined = mutableListOf<String>()
        for (candidate in bulletLines + rankedSentences) {
            if (decisions.any { it.equals(candidate, ignoreCase = true) }) continue
            if (combined.none { isSimilar(it, candidate) }) {
                combined.add(candidate)
            }
            if (combined.size >= limit) break
        }
        return combined
    }

    private fun isSimilar(a: String, b: String): Boolean {
        val na = a.lowercase(Locale.ROOT)
        val nb = b.lowercase(Locale.ROOT)
        return na == nb || na.contains(nb) || nb.contains(na)
    }

    private fun resolveTitle(
        explicitTitle: String?,
        lines: List<String>,
        sentences: List<String>,
        keywords: List<String>,
        category: NoteCategory
    ): String {
        if (!explicitTitle.isNullOrBlank()) return explicitTitle.trim().take(80)

        val firstLine = lines.firstOrNull().orEmpty()
        val prefixed = Regex("""^(?:Judul|Topik|Rapat|Meeting|Subject|Ide)\s*[:\-]\s*(.+)$""", RegexOption.IGNORE_CASE)
            .find(firstLine)
        if (prefixed != null) {
            return prefixed.groupValues[1].trim().take(70)
        }

        if (firstLine.startsWith("#")) {
            return firstLine.trimStart('#', ' ').take(70)
        }

        if (firstLine.length in 6..58 && !firstLine.endsWith(".")) {
            return cleanBulletPrefix(firstLine)
        }

        if (keywords.size >= 2) {
            return "${category.label}: ${keywords.take(3).joinToString(" • ")}"
        }

        val firstSentence = cleanBulletPrefix(sentences.firstOrNull().orEmpty())
        val words = firstSentence.split(" ").filter { it.isNotBlank() }.take(6)
        return if (words.isNotEmpty()) {
            words.joinToString(" ").trimEnd('.', ',', ';', ':')
        } else {
            "Catatan ${category.label}"
        }
    }

    private fun buildFollowUpDraft(
        title: String,
        executiveSummary: String,
        keyPoints: List<String>,
        decisions: List<String>,
        actionItems: List<ActionItem>,
        mode: SummaryMode,
        outputLanguage: String
    ): String {
        val isEnglish = outputLanguage.equals("Inggris", ignoreCase = true)
        val sb = StringBuilder()
        sb.appendLine("*$title*")
        sb.appendLine()
        sb.appendLine(if (isEnglish) "*Summary:*" else "*Ringkasan:*")
        sb.appendLine(executiveSummary)

        if (decisions.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine(if (isEnglish) "*Decisions:*" else "*Keputusan:*")
            decisions.forEach { sb.appendLine("• $it") }
        }

        if (keyPoints.isNotEmpty() && mode != SummaryMode.FOLLOW_UP) {
            sb.appendLine()
            sb.appendLine(if (isEnglish) "*Key Points:*" else "*Poin Penting:*")
            keyPoints.take(4).forEach { sb.appendLine("• $it") }
        }

        if (actionItems.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine(if (isEnglish) "*Action Items:*" else "*Tindak Lanjut / Tugas:*")
            actionItems.forEach { task ->
                val meta = listOfNotNull(
                    task.owner?.let { "PIC: $it" },
                    task.dueHint?.let { "Target: $it" }
                ).joinToString(" | ")
                if (meta.isNotBlank()) {
                    sb.appendLine("☐ ${task.text} ($meta)")
                } else {
                    sb.appendLine("☐ ${task.text}")
                }
            }
        }
        return sb.toString().trim()
    }

    private fun cleanBulletPrefix(text: String): String {
        return text
            .replace(Regex("""^(?:[-*•]+|\d+[.)])\s*"""), "")
            .trim()
    }
}
