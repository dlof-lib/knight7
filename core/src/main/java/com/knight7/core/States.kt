package com.knight7.core

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val SLOW_AFTER_MS = 6_000L
private const val GIVE_UP_AFTER_MS = 20_000L
private const val OFFLINE_AFTER_MS = 2_500L

/**
 * شاشة المشكلة: شعار باهت وشارة السبب، اعتذار، خطوات مقترحة، وإعادة محاولة
 * يدوية وتلقائية (بمهلات متصاعدة، وفور عودة الشبكة).
 *
 * [retryKey] يميّز المكان حتى يكون لكل شاشة عدّاد محاولات مستقل.
 * [compact] للمساحات الصغيرة مثل صفحة داخل القارئ.
 */
@Composable
fun K7Problem(
    problem: Problem,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    retryKey: String = "screen",
    retryLabel: String = "إعادة المحاولة",
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    compact: Boolean = false,
) {
    val retry by rememberUpdatedState(onRetry)
    val online = K7Net.online
    val key = retryKey + ":" + problem.name
    val auto = onRetry != null && problem.autoRetry
    var round by remember { mutableIntStateOf(0) }
    var left by remember { mutableStateOf<Int?>(null) }
    var total by remember { mutableIntStateOf(1) }

    LaunchedEffect(key, online, round) {
        left = null
        if (!auto || !online) return@LaunchedEffect // دون شبكة ننتظر عودتها
        var wait = RetryPolicy.nextDelay(key, System.currentTimeMillis()) ?: return@LaunchedEffect
        // عادت الشبكة: المحاولة الأولى شبه فورية
        if (problem == Problem.OFFLINE && RetryPolicy.attempts(key, System.currentTimeMillis()) == 0) wait = 1
        total = wait
        for (s in wait downTo 1) {
            left = s
            delay(1000)
        }
        left = null
        RetryPolicy.used(key, System.currentTimeMillis())
        retry?.invoke()
        round++ // إن بقيت الشاشة نفسها نبدأ عدّاً جديداً
    }

    val art = if (compact) 96.dp else 160.dp
    Column(
        modifier.fillMaxSize().background(K7.Ink).verticalScroll(rememberScrollState())
            .padding(if (compact) 20.dp else 28.dp),
        Arrangement.spacedBy(if (compact) 10.dp else 14.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(art)) {
            Image(
                painterResource(R.drawable.splash_emblem), null,
                Modifier.size(art),
                alpha = 0.45f,
                colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
            )
            Icon(
                problem.icon, null,
                Modifier.align(Alignment.BottomCenter).size(art / 3).background(K7.Gold, CircleShape).padding(art / 14),
                tint = K7.Ink,
            )
        }
        Text(problem.title, style = MaterialTheme.typography.titleLarge, color = K7.Paper, textAlign = TextAlign.Center)
        Text(problem.body, color = K7.Muted, textAlign = TextAlign.Center)
        if (!compact) {
            Column(
                Modifier.widthIn(max = 420.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(K7.Panel).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                problem.tips.forEach { tip ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("•", color = K7.Gold)
                        Text(tip, style = MaterialTheme.typography.bodyMedium, color = K7.Paper)
                    }
                }
            }
        }
        val seconds = left
        if (seconds != null) {
            Text("إعادة المحاولة تلقائياً خلال $seconds ث", color = K7.Gold, style = MaterialTheme.typography.labelLarge)
            LinearProgressIndicator(
                progress = { seconds.toFloat() / total },
                modifier = Modifier.widthIn(max = 220.dp).fillMaxWidth(),
                color = K7.Gold, trackColor = K7.PanelHigh,
            )
        }
        if (onRetry != null) {
            Button(
                onClick = { RetryPolicy.reset(key); onRetry(); round++ },
                modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
            ) {
                Icon(Icons.Default.Refresh, null, Modifier.padding(end = 8.dp).size(18.dp))
                Text(retryLabel)
            }
        }
        if (secondaryLabel != null && onSecondary != null) {
            OutlinedButton(onClick = onSecondary, modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth()) {
                Text(secondaryLabel)
            }
        }
        if (onBack != null) TextButton(onClick = onBack) { Text("رجوع") }
        Text("رمز المشكلة: ${problem.code}", style = MaterialTheme.typography.labelSmall, color = K7.Muted)
    }
}

/**
 * يعرض [loading] ثم يتدرج: بعد 6 ثوانٍ بطاقة «الاتصال بطيء» فوقه، وبعد 20 ثانية
 * (أو 2.5 ثانية دون شبكة) شاشة المشكلة. التحميل يستمر في الخلف.
 */
@Composable
fun K7Pending(
    onRetry: () -> Unit,
    retryKey: String = "pending",
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    loading: @Composable () -> Unit,
) {
    var problem by remember { mutableStateOf<Problem?>(null) }
    var slow by remember { mutableStateOf(false) }
    var round by remember { mutableIntStateOf(0) }
    val online = K7Net.online
    fun restart() {
        problem = null
        slow = false
        round++
        onRetry()
    }

    LaunchedEffect(round) {
        delay(SLOW_AFTER_MS)
        slow = true
        delay(GIVE_UP_AFTER_MS - SLOW_AFTER_MS)
        if (problem == null) problem = if (K7Net.online) Problem.SLOW else Problem.OFFLINE
    }
    LaunchedEffect(round, online) {
        if (!online) {
            delay(OFFLINE_AFTER_MS)
            problem = Problem.OFFLINE
        }
    }

    val p = problem
    if (p != null) {
        K7Problem(
            p, onRetry = { restart() }, retryKey = retryKey,
            secondaryLabel = secondaryLabel, onSecondary = onSecondary,
        )
    } else {
        Box(Modifier.fillMaxSize()) {
            loading()
            if (slow) {
                K7Notice(
                    Icons.Default.HourglassTop, "الاتصال بطيء", "نعتذر عن الانتظار، ما زلنا نحاول.",
                    Modifier.align(Alignment.BottomCenter).padding(14.dp),
                    action = "أعد المحاولة", onAction = { restart() },
                    secondary = secondaryLabel, onSecondary = onSecondary,
                )
            }
        }
    }
}

/** بطاقة تنبيه صغيرة داخل الشاشة، دون حجب المحتوى. */
@Composable
fun K7Notice(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    accent: Color = K7.Gold,
    action: String? = null,
    onAction: () -> Unit = {},
    secondary: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(K7.PanelHigh)
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp)).padding(14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = accent)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = K7.Paper)
                Text(message, style = MaterialTheme.typography.bodySmall, color = K7.Muted)
            }
        }
        if (action != null || (secondary != null && onSecondary != null)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (secondary != null && onSecondary != null) TextButton(onClick = onSecondary) { Text(secondary) }
                if (action != null) TextButton(onClick = onAction) { Text(action) }
            }
        }
    }
}

/** شريط أعلى الشاشة: أحمر عند انقطاع الشبكة، وأخضر لثوانٍ عند عودتها. */
@Composable
fun K7NetBanner(offlineText: String = "لا يوجد اتصال بالإنترنت") {
    val online = K7Net.online
    var wasOffline by remember { mutableStateOf(false) }
    var restored by remember { mutableStateOf(false) }
    LaunchedEffect(online) {
        if (!online) {
            wasOffline = true
            restored = false
        } else if (wasOffline) {
            wasOffline = false
            restored = true
            delay(3000)
            restored = false
        }
    }
    AnimatedVisibility(visible = !online || restored) {
        Row(
            Modifier.fillMaxWidth().background(if (online) Color(0xFF1F6B3A) else Color(0xFF8C1F22))
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                if (online) Icons.Default.CheckCircle else Icons.Default.WifiOff, null,
                Modifier.size(18.dp), tint = Color.White,
            )
            Text(
                if (online) "عاد الاتصال" else offlineText,
                style = MaterialTheme.typography.labelLarge, color = Color.White,
            )
        }
    }
}
