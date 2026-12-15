package com.ozcar.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozcar.designsystem.theme.Oz
import com.ozcar.designsystem.theme.OzColors
import com.ozcar.designsystem.theme.PlexArabic

/**
 * رمز OzCar: شاشة لوحة قيادة بإطار مبرشم، فيها شبكة 2×2 من التطبيقات (إحداها باللون المميّز)،
 * وذراع تثبيت بمفصل ظاهر في الأسفل (اللمسة الميكانيكية). [progress] < 1 يرسم الإطار تدريجيًا
 * (تتبع الليزر في شاشة البداية).
 */
fun DrawScope.drawAppSymbol(c: OzColors, progress: Float = 1f, tileFill: Color = c.accent) {
    val s = size.minDimension
    val ox = (size.width - s) / 2
    val oy = (size.height - s) / 2
    val stroke = s * 0.06f
    val frame = Path().apply {
        addRoundRect(androidx.compose.ui.geometry.RoundRect(ox + s * 0.1f, oy + s * 0.14f, ox + s * 0.9f, oy + s * 0.7f, CornerRadius(s * 0.08f)))
    }
    if (progress >= 1f) {
        drawPath(frame, c.surface)
        drawTiles(c, ox, oy, s, tileFill)
        drawPath(frame, c.ink, style = Stroke(stroke, join = StrokeJoin.Round))
        // ذراع التثبيت بمفصل
        drawLine(c.ink, Offset(ox + s * 0.5f, oy + s * 0.7f), Offset(ox + s * 0.5f, oy + s * 0.8f), stroke, StrokeCap.Round)
        drawCircle(c.ink, s * 0.055f, Offset(ox + s * 0.5f, oy + s * 0.82f))
        drawCircle(c.surface, s * 0.022f, Offset(ox + s * 0.5f, oy + s * 0.82f))
        drawLine(c.ink, Offset(ox + s * 0.36f, oy + s * 0.9f), Offset(ox + s * 0.64f, oy + s * 0.9f), stroke, StrokeCap.Round)
        drawCircle(c.ink, s * 0.025f, Offset(ox + s * 0.17f, oy + s * 0.21f))
        drawCircle(c.ink, s * 0.025f, Offset(ox + s * 0.83f, oy + s * 0.21f))
    } else {
        val measure = PathMeasure().apply { setPath(frame, false) }
        val partial = Path()
        measure.getSegment(0f, measure.length * progress.coerceIn(0f, 1f), partial, true)
        drawPath(partial, c.ink, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

private fun DrawScope.drawTiles(c: OzColors, ox: Float, oy: Float, s: Float, accent: Color) {
    val tile = s * 0.2f
    val gap = s * 0.06f
    val startX = ox + s * 0.5f - tile - gap / 2
    val startY = oy + s * 0.42f - tile - gap / 2
    for (row in 0..1) {
        for (col in 0..1) {
            val tl = Offset(startX + col * (tile + gap), startY + row * (tile + gap))
            val fill = if (row == 0 && col == 0) accent else c.surface
            drawRoundRect(fill, tl, Size(tile, tile), CornerRadius(s * 0.03f))
            drawRoundRect(c.ink, tl, Size(tile, tile), CornerRadius(s * 0.03f), style = Stroke(s * 0.035f))
        }
    }
}

/** رمز التطبيق كمكوّن. */
@Composable
fun AppSymbol(modifier: Modifier = Modifier, progress: Float = 1f) {
    val c = Oz.colors
    Canvas(modifier) { drawAppSymbol(c, progress) }
}

/**
 * توقيع "by MMLab": كلمة by ثم الشعار النصي الصغير، بالإنجليزية في كل اللغات.
 * الشعار النصي مرسوم بحروف Plex عريضة مع برغي يحل محل النقطة ومفصل صغير بين MM و Lab.
 * (مستودع الهوية mmlab-brand لم يُبنَ بعد؛ هذا تطبيق مؤقت للقواعد نفسها.)
 */
@Composable
fun ByMmLab(modifier: Modifier = Modifier) {
    val c = Oz.colors
    Row(
        modifier.clearAndSetSemantics { contentDescription = "by MMLab" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("by ", color = c.inkMuted, fontFamily = PlexArabic, fontSize = 14.sp)
        Text("MM", color = c.ink, fontFamily = PlexArabic, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Canvas(Modifier.padding(horizontal = 1.dp).size(8.dp)) {
            drawCircle(c.ink, size.minDimension / 2)
            drawCircle(c.background, size.minDimension / 5)
        }
        Text("Lab", color = c.ink, fontFamily = PlexArabic, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}
