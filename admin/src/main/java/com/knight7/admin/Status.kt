package com.knight7.admin

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.knight7.core.K7
import com.knight7.core.K7Net
import com.knight7.core.K7Notice

/** رسالة عربية واضحة لأخطاء تسجيل الدخول: (العنوان، التفصيل). */
fun loginError(e: Exception): Pair<String, String> = when (e) {
    is FirebaseAuthInvalidCredentialsException, is FirebaseAuthInvalidUserException ->
        "بيانات الدخول غير صحيحة" to "تأكد من البريد وكلمة المرور ثم حاول مجدداً."
    is FirebaseNetworkException ->
        "تعذر الاتصال" to "تحقق من الإنترنت ثم أعد المحاولة."
    is FirebaseTooManyRequestsException ->
        "محاولات كثيرة" to "نعتذر، أُوقف الدخول مؤقتاً. انتظر بضع دقائق."
    else ->
        "فشل تسجيل الدخول" to (e.localizedMessage ?: "نعتذر، حدث خطأ غير متوقع.")
}

/** حالة العملية الجارية: تقدم، بطء، نجاح، أو فشل مع إعادة المحاولة. */
@Composable
fun JobStatus(job: Job) {
    val problem = job.problem
    Column(Modifier.fillMaxWidth()) {
        if (job.busy) {
            val p = job.progress
            if (p == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            else LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
        }
        if (job.message.isBlank()) return@Column
        val pad = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        when {
            job.busy && (job.stalled || !K7Net.online) -> K7Notice(
                Icons.Default.HourglassTop,
                if (K7Net.online) "الاتصال بطيء" else "انقطع الاتصال",
                "${job.message} نعتذر عن الانتظار، يستمر الرفع تلقائياً. أبقِ التطبيق مفتوحاً.",
                pad, action = "إيقاف", onAction = { AdminRepo.stop() },
            )
            job.busy -> K7Notice(Icons.Default.CloudUpload, job.message, "أبقِ التطبيق مفتوحاً.", pad)
            job.failed -> K7Notice(
                problem?.icon ?: Icons.Default.HourglassTop,
                problem?.title ?: "توقفت العملية",
                job.message, pad, accent = MaterialTheme.colorScheme.error,
                action = "إعادة المحاولة", onAction = { AdminRepo.retry() },
                secondary = "إخفاء", onSecondary = { AdminRepo.dismiss() },
            )
            else -> K7Notice(
                Icons.Default.CheckCircle, job.message, "تمت العملية بنجاح.", pad,
                accent = K7.Gold, action = "إخفاء", onAction = { AdminRepo.dismiss() },
            )
        }
    }
}
