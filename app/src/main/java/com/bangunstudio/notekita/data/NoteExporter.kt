package com.bangunstudio.notekita.data

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.bangunstudio.notekita.model.NoteItem
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NoteExporter {

    private val dateFormatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID"))

    fun formatForShare(note: NoteItem): String {
        val sb = StringBuilder()
        sb.appendLine("📝 ${note.title}")
        sb.appendLine("Kategori: ${note.category.label} | ${dateFormatter.format(Date(note.updatedAt))}")
        sb.appendLine("Mesin: ${note.summary.engineUsed}")
        sb.appendLine()
        sb.appendLine("📌 RINGKASAN")
        sb.appendLine(note.summary.executiveSummary)

        if (note.summary.decisions.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("✅ KEPUTUSAN")
            note.summary.decisions.forEach { sb.appendLine("• $it") }
        }

        if (note.summary.keyPoints.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("💡 POIN PENTING")
            note.summary.keyPoints.forEach { sb.appendLine("• $it") }
        }

        if (note.summary.actionItems.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("📋 DAFTAR TUGAS")
            note.summary.actionItems.forEach { item ->
                val mark = if (item.isDone) "[x]" else "[ ]"
                val meta = listOfNotNull(
                    item.owner?.let { "PIC: $it" },
                    item.dueHint?.let { "Target: $it" }
                ).joinToString(" | ")
                val suffix = if (meta.isNotBlank()) " ($meta)" else ""
                sb.appendLine("$mark ${item.text}$suffix")
            }
        }

        if (note.summary.keywords.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("🏷️ Topik: ${note.summary.keywords.joinToString(", ")}")
        }
        sb.appendLine()
        sb.append("Dirangkum dengan NoteKita")
        return sb.toString()
    }

    fun exportNoteToPdf(context: Context, note: NoteItem): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = note.title
            .replace(Regex("[^a-zA-Z0-9\\s_-]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(40)
            .ifBlank { "notulen" }
        val pdfFile = File(exportDir, "NoteKita_${safeName}.pdf")

        val pageWidth = 595
        val pageHeight = 842
        val margin = 44f
        val contentWidth = (pageWidth - margin * 2).toInt()

        val document = PdfDocument()
        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = 44f

        val headerPaint = Paint().apply { color = Color.rgb(15, 23, 42) }
        val accentPaint = Paint().apply { color = Color.rgb(79, 70, 229) }
        val dividerPaint = Paint().apply {
            color = Color.rgb(226, 232, 240)
            strokeWidth = 1f
        }
        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 10f
        }
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(79, 70, 229)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 11f
        }

        // Top Banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 58f, headerPaint)
        canvas.drawRect(0f, 54f, pageWidth.toFloat(), 58f, accentPaint)
        canvas.drawText("NoteKita  •  Rangkuman Rapat & Ide", margin, 35f, brandPaint)
        y = 82f

        fun ensureSpace(neededHeight: Float) {
            if (y + neededHeight > pageHeight - 48f) {
                document.finishPage(page)
                pageNumber++
                page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                y = 48f
            }
        }

        fun drawWrappedText(text: String, paint: TextPaint, spacingAfter: Float = 8f) {
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(3f, 1.15f)
                .build()
            ensureSpace(layout.height + spacingAfter)
            canvas.save()
            canvas.translate(margin, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + spacingAfter
        }

        drawWrappedText(note.title, titlePaint, 4f)
        drawWrappedText(
            "${note.category.label}  •  ${dateFormatter.format(Date(note.updatedAt))}  •  Mesin: ${note.summary.engineUsed}",
            metaPaint,
            12f
        )
        canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
        y += 16f

        drawWrappedText("RINGKASAN EKSEKUTIF", sectionPaint, 4f)
        drawWrappedText(note.summary.executiveSummary, bodyPaint, 14f)

        if (note.summary.decisions.isNotEmpty()) {
            drawWrappedText("KEPUTUSAN RAPAT", sectionPaint, 4f)
            note.summary.decisions.forEach { d ->
                drawWrappedText("• $d", bodyPaint, 5f)
            }
            y += 8f
        }

        if (note.summary.keyPoints.isNotEmpty()) {
            drawWrappedText("POIN-POIN PENTING", sectionPaint, 4f)
            note.summary.keyPoints.forEach { p ->
                drawWrappedText("• $p", bodyPaint, 5f)
            }
            y += 8f
        }

        if (note.summary.actionItems.isNotEmpty()) {
            drawWrappedText("DAFTAR TUGAS & TINDAK LANJUT", sectionPaint, 4f)
            note.summary.actionItems.forEach { item ->
                val box = if (item.isDone) "[✓]" else "[  ]"
                val meta = listOfNotNull(
                    item.owner?.let { "PIC: $it" },
                    item.dueHint?.let { "Target: $it" }
                ).joinToString(" | ")
                val line = if (meta.isNotBlank()) "$box ${item.text} ($meta)" else "$box ${item.text}"
                drawWrappedText(line, bodyPaint, 5f)
            }
            y += 8f
        }

        if (note.summary.keywords.isNotEmpty()) {
            drawWrappedText("Kata Kunci: ${note.summary.keywords.joinToString(", ")}", metaPaint, 10f)
        }

        document.finishPage(page)
        FileOutputStream(pdfFile).use { out ->
            document.writeTo(out)
        }
        document.close()
        return pdfFile
    }

    fun readTextFromUri(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            }
        } catch (_: Exception) {
            null
        }
    }
}
