package com.bangunstudio.notekita.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Monoline outline brand mark mirroring the adaptive launcher icon:
 * rounded note outline with an open top-right corner framing an AI spark.
 */
@Composable
fun NoteKitaBrandMark(
    modifier: Modifier = Modifier,
    containerSize: Dp = 38.dp
) {
    val containerBg = Color(0xFF0F172A)
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val primaryStroke = Color(0xFFF8FAFC)
    val titleAccent = Color(0xFF818CF8)
    val secondaryLine = Color(0xFFCBD5E1)
    val sparkAccent = Color(0xFF2DD4BF)

    Box(
        modifier = modifier
            .size(containerSize)
            .clip(RoundedCornerShape(11.dp))
            .background(containerBg)
            .border(1.dp, borderColor.copy(alpha = 0.35f), RoundedCornerShape(11.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(containerSize * 0.72f)) {
            val w = size.width
            val h = size.height
            val strokePx = w * 0.085f

            val notePath = Path().apply {
                moveTo(w * 0.56f, h * 0.14f)
                lineTo(w * 0.24f, h * 0.14f)
                quadraticTo(w * 0.14f, h * 0.14f, w * 0.14f, h * 0.25f)
                lineTo(w * 0.14f, h * 0.77f)
                quadraticTo(w * 0.14f, h * 0.88f, w * 0.24f, h * 0.88f)
                lineTo(w * 0.68f, h * 0.88f)
                quadraticTo(w * 0.78f, h * 0.88f, w * 0.78f, h * 0.77f)
                lineTo(w * 0.78f, h * 0.40f)
            }
            drawPath(
                path = notePath,
                color = primaryStroke,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            drawLine(
                color = titleAccent,
                start = Offset(w * 0.29f, h * 0.36f),
                end = Offset(w * 0.49f, h * 0.36f),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
            drawLine(
                color = secondaryLine,
                start = Offset(w * 0.29f, h * 0.52f),
                end = Offset(w * 0.63f, h * 0.52f),
                strokeWidth = strokePx * 0.9f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = secondaryLine.copy(alpha = 0.75f),
                start = Offset(w * 0.29f, h * 0.68f),
                end = Offset(w * 0.53f, h * 0.68f),
                strokeWidth = strokePx * 0.9f,
                cap = StrokeCap.Round
            )

            val sparkPath = Path().apply {
                moveTo(w * 0.76f, h * 0.06f)
                quadraticTo(w * 0.76f, h * 0.20f, w * 0.90f, h * 0.20f)
                quadraticTo(w * 0.76f, h * 0.20f, w * 0.76f, h * 0.34f)
                quadraticTo(w * 0.76f, h * 0.20f, w * 0.62f, h * 0.20f)
                quadraticTo(w * 0.76f, h * 0.20f, w * 0.76f, h * 0.06f)
                close()
            }
            drawPath(
                path = sparkPath,
                color = sparkAccent.copy(alpha = 0.14f)
            )
            drawPath(
                path = sparkPath,
                color = sparkAccent,
                style = Stroke(width = strokePx * 0.75f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

/**
 * Keeps content measure readable on tablets, foldables, and landscape windows.
 */
@Composable
fun AdaptiveContentContainer(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 760.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxWidth),
            content = content
        )
    }
}
