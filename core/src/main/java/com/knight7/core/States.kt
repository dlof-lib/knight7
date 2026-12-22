package com.knight7.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import kotlinx.coroutines.delay

/** كل مشكلة برسالة مفهومة: ماذا حدث، وماذا يفعل القارئ. */
enum class Problem(val title: String, val body: String, val icon: ImageVector) {
    OFFLINE("لا يوجد اتصال بالإنترنت", "تحقق من الشبكة ثم أعد المحاولة. الفصول المنزّلة تبقى في «مكتبتي».", Icons.Default.CloudOff),
    SLOW("الاتصال بطيء", "نعتذر عن الانتظار. جرّب شبكة أقوى أو أعد المحاولة.", Icons.Default.HourglassTop),
    BUSY("نعتذر، الخدمة مزدحمة", "وصلنا إلى حد الاستخدام مؤقتاً. حاول مرة أخرى لاحقاً.", Icons.Default.Schedule),
    NOT_FOUND("المحتوى غير موجود", "ربما حُذف أو لم يُنشر بعد.", Icons.Default.SearchOff),
    DENIED("هذا المحتوى غير متاح", "لا يمكن عرضه الآن.", Icons.Default.Lock),
    UNKNOWN("نعتذر، حدث خطأ", "أعد المحاولة. إن تكرر الخطأ فأغلق التطبيق وافتحه من جديد.", Icons.Default.ErrorOutline),
}

fun isOnline(context: Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
    return cm.getNetworkCapabilities(cm.activeNetwork)
        ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}

fun problemOf(context: Context, error: Throwable): Problem {
    val code = (error as? FirebaseFirestoreException)?.code
    return when {
        code == Code.PERMISSION_DENIED -> Problem.DENIED
        code == Code.NOT_FOUND -> Problem.NOT_FOUND
        code == Code.RESOURCE_EXHAUSTED -> Problem.BUSY
        !isOnline(context) -> Problem.OFFLINE
        code == Code.UNAVAILABLE || code == Code.DEADLINE_EXCEEDED -> Problem.SLOW
        else -> Problem.UNKNOWN
    }
}

/** شاشة المشكلة: شعار باهت، شارة تدل على السبب، وزر لإعادة المحاولة. */
@Composable
fun K7Problem(
    problem: Problem,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    Column(
        modifier.fillMaxSize().background(K7.Ink).verticalScroll(rememberScrollState()).padding(32.dp),
        Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(168.dp)) {
            Image(
                painterResource(R.drawable.splash_emblem), null,
                Modifier.size(168.dp),
                alpha = 0.45f,
                colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
            )
            Icon(
                problem.icon, null,
                Modifier.align(Alignment.BottomEnd).size(56.dp).background(K7.Gold, CircleShape).padding(12.dp),
                tint = K7.Ink,
            )
        }
        Text(problem.title, style = MaterialTheme.typography.titleLarge, color = K7.Paper, textAlign = TextAlign.Center)
        Text(problem.body, color = K7.Muted, textAlign = TextAlign.Center)
        if (onRetry != null) Button(onClick = onRetry) { Text("إعادة المحاولة") }
        if (onBack != null) TextButton(onClick = onBack) { Text("رجوع") }
    }
}

/** يعرض [loading]، وإن طال الانتظار يعرض سبب التأخر. التحميل يستمر في الخلف. */
@Composable
fun K7Pending(onRetry: () -> Unit, loading: @Composable () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var problem by remember { mutableStateOf<Problem?>(null) }
    var attempt by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    LaunchedEffect(attempt) {
        delay(12_000)
        problem = if (isOnline(context)) Problem.SLOW else Problem.OFFLINE
    }
    val p = problem
    if (p == null) loading() else K7Problem(p, onRetry = { problem = null; attempt++; onRetry() })
}
