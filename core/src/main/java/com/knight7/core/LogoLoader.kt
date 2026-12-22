package com.knight7.core

import kotlin.math.sin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Size
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp

/** جزء من الشعار: كل شكل مغلق على حدة (للرسم)، ومجموعها (للتعبئة). */
private class LogoPart(data: String, val line: Color, val brush: Brush) {
    val contours: List<Path> = data.split('Z').filter { it.isNotBlank() }
        .map { PathParser().parsePathString(it + "Z").toPath() }
    val whole = Path().apply {
        fillType = PathFillType.EvenOdd
        contours.forEach { addPath(it) }
    }
    val measures = contours.map { c -> PathMeasure().apply { setPath(c, false) } }
}

private val Navy = Color(0xFF0A0F3C)

// تُحلَّل المسارات مرة واحدة وتتشاركها كل المؤشرات
private val logoParts by lazy {
    listOf(
        LogoPart(SEVEN_PATH, K7.Gold, Brush.verticalGradient(listOf(Color(0xFFFFEB5A), Color(0xFFFFA800)), 121f, 244f)),
        LogoPart(NAME_PATH, Color.White, Brush.verticalGradient(listOf(Color.White, Color(0xFFD9E4FF)), 226f, 305f)),
    )
}

/** أشكال تحميل الشعار. */
enum class LoadStyle(val label: String) { DRAW("رسم"), WAVE("موجة"), ORBIT("مدار") }

private fun DrawScope.solid(part: LogoPart) {
    translate(5f, 6f) { drawPath(part.whole, Navy) }
    drawPath(part.whole, Navy, style = Stroke(10f, join = StrokeJoin.Round))
    drawPath(part.whole, part.brush)
}

private fun DrawScope.ghost(part: LogoPart) = drawPath(part.whole, Color(0x663D6BFF), style = Stroke(2f))

/** شعار التحميل بأحد الأشكال الثلاثة. */
@Composable
fun K7LogoLoader(size: Dp, modifier: Modifier = Modifier, style: LoadStyle = LoadStyle.DRAW) {
    val motion = rememberInfiniteTransition(label = "logo")
    // ينعكس بدل أن يقفز، ويبقى الشعار كاملاً إن كانت حركات الجهاز معطلة
    val t by motion.animateFloat(
        0f, 1f, infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Reverse), label = "t",
    )
    val turn by motion.animateFloat(
        0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "turn",
    )
    val parts = logoParts
    val scratch = remember { Path() }
    Canvas(modifier.size(size).semantics { contentDescription = "جاري التحميل" }) {
        val unit = this.size.minDimension / 220f
        if (style == LoadStyle.ORBIT) {
            // قوسان متقابلان يدوران حول الشعار
            listOf(K7.Gold to 0f, Color(0xFF3D6BFF) to 180f).forEach { (color, start) ->
                drawArc(
                    color, start + turn * 360f, 100f, useCenter = false,
                    topLeft = Offset(5f * unit, 5f * unit),
                    size = Size(210f * unit, 210f * unit),
                    style = Stroke(6f * unit, cap = StrokeCap.Round),
                )
            }
        }
        val zoom = if (style == LoadStyle.ORBIT) 0.68f else 1f
        scale(zoom) {
            scale(unit, pivot = Offset.Zero) {
                translate(-103f, -103f) {
                    when (style) {
                        LoadStyle.ORBIT -> parts.forEach { solid(it) }
                        LoadStyle.WAVE -> {
                            parts.forEach { ghost(it) }
                            val level = 315f - 205f * t
                            scratch.reset()
                            scratch.moveTo(90f, 340f)
                            for (x in 90..340 step 5) {
                                scratch.lineTo(x.toFloat(), level + 7f * sin(x / 22f + turn * 6.2832f))
                            }
                            scratch.lineTo(340f, 340f)
                            scratch.close()
                            clipPath(scratch) { parts.forEach { solid(it) } }
                        }
                        LoadStyle.DRAW -> {
                            val draw = (t / 0.55f).coerceIn(0f, 1f)
                            val fill = ((t - 0.45f) / 0.35f).coerceIn(0f, 1f)
                            parts.forEachIndexed { index, part ->
                                // الرقم يبدأ أولاً ثم الاسم
                                val p = ((draw - index * 0.2f) / 0.8f).coerceIn(0f, 1f)
                                ghost(part)
                                if (fill > 0f) {
                                    clipRect(left = 90f, top = 320f - 210f * fill, right = 340f, bottom = 330f) { solid(part) }
                                }
                                part.measures.forEach { m ->
                                    scratch.reset()
                                    m.getSegment(0f, m.length * p, scratch, true)
                                    if (p > 0f && fill < 1f) {
                                        drawPath(scratch, part.line, style = Stroke(3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
