package com.knight7.core

import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.layout.width
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private const val MIN_MS = 1400L
private const val MAX_MS = 3000L

/**
 * شاشة البداية: تكمل شاشة النظام بلا قفزة، ثم تندفع خطوط المانجا نحو الشعار.
 * تنتظر [preload] (بحد أقصى 3 ثوانٍ)، واللمس يتخطاها.
 */
@Composable
fun K7Splash(subtitle: String, preload: suspend () -> Unit = {}, onDone: () -> Unit) {
    val done by rememberUpdatedState(onDone)
    val burst = remember { Animatable(0f) }
    val punch = remember { Animatable(1f) }
    val title = remember { Animatable(0f) }
    val ring = remember { Animatable(0f) }
    val spin by rememberInfiniteTransition(label = "rays").animateFloat(
        0f, 360f, infiniteRepeatable(tween(90_000, easing = LinearEasing)), label = "spin",
    )
    var waiting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        coroutineScope {
            val data = launch {
                withTimeoutOrNull(MAX_MS) {
                    try {
                        preload()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // الشاشة التالية تعرض الخطأ، فلا نوقف البداية عنده
                    }
                }
            }
            launch { burst.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
            launch {
                punch.animateTo(0.86f, tween(180))
                punch.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = Spring.StiffnessMediumLow))
            }
            launch {
                delay(180)
                ring.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
            }
            launch {
                delay(300)
                title.animateTo(1f, tween(450))
            }
            delay(MIN_MS)
            waiting = data.isActive
            data.join()
        }
        done()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(colorResource(R.color.k7_splash))
            .clickable(remember { MutableInteractionSource() }, indication = null) { done() },
        Alignment.Center,
    ) {
        FocusLines({ burst.value }, { spin })
        // موجة صدمة ذهبية لحظة ارتطام الشعار
        Canvas(Modifier.fillMaxSize()) {
            val p = ring.value
            if (p > 0f && p < 1f) {
                drawCircle(K7.Gold, (70 + 230 * p).dp.toPx(), alpha = 1f - p, style = Stroke((14 * (1f - p)).dp.toPx()))
            }
        }
        Image(
            painterResource(R.drawable.splash_emblem), "الفارس 7: حرب الملوك",
            Modifier.size(288.dp).graphicsLayer {
                scaleX = punch.value
                scaleY = punch.value
            },
        )
        // عنوان الشعار الأصلي، ينكشف من اليمين مع اتجاه القراءة
        Image(
            painterResource(R.drawable.splash_title), null,
            Modifier.offset(y = 108.dp).width(208.dp).drawWithContent {
                clipRect(left = size.width * (1f - title.value)) { this@drawWithContent.drawContent() }
            },
            contentScale = ContentScale.FillWidth,
        )
        if (subtitle.isNotBlank()) {
            Text(
                subtitle, Modifier.offset(y = 160.dp).graphicsLayer { alpha = title.value },
                style = MaterialTheme.typography.titleMedium, color = Color.White,
            )
        }
        if (waiting) {
            LinearProgressIndicator(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 56.dp).width(160.dp),
                color = K7.Gold, trackColor = Color.White.copy(alpha = 0.2f),
            )
        }
    }
}

/** توهج أزرق وخطوط تركيز مثل خلفية أيقونة التطبيق. */
@Composable
private fun FocusLines(progress: () -> Float, spin: () -> Float) {
    // (الزاوية، العرض، البعد عن المركز) بقيم ثابتة حتى لا تهتز الخطوط
    val rays = remember {
        val r = Random(7)
        List(64) { i -> Triple((i + r.nextFloat() * 0.7f) * (6.2832f / 64), 0.006f + r.nextFloat() * 0.016f, r.nextFloat()) }
    }
    val path = remember { Path() }
    Canvas(Modifier.fillMaxSize()) {
        val p = progress()
        val far = hypot(size.width, size.height) / 2f * 1.1f
        drawRect(
            Brush.radialGradient(listOf(Color(0xFF2E62FF), Color.Transparent), center, far * 0.75f),
            alpha = p,
        )
        rotate(spin()) {
            rays.forEach { (angle, width, jitter) ->
            val near = 170.dp.toPx() + jitter * 90.dp.toPx() + (1f - p) * far
            fun at(a: Float, d: Float) = center.x + cos(a) * d to center.y + sin(a) * d
            val (x0, y0) = at(angle, near)
            val (x1, y1) = at(angle - width, far)
            val (x2, y2) = at(angle + width, far)
            path.reset()
            path.moveTo(x0, y0)
            path.lineTo(x1, y1)
            path.lineTo(x2, y2)
            path.close()
            drawPath(path, Color.White, alpha = 0.18f * p)
            }
        }
    }
}
