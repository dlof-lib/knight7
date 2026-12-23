package com.knight7.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.SentimentDissatisfied
import androidx.compose.ui.graphics.vector.ImageVector
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import kotlinx.coroutines.TimeoutCancellationException

/**
 * كل مشكلة برسالة مفهومة: ماذا حدث، اعتذار، وماذا يفعل القارئ.
 * [code] رمز قصير يذكره القارئ عند طلب المساعدة.
 */
enum class Problem(
    val code: String,
    val title: String,
    val body: String,
    val tips: List<String>,
    val icon: ImageVector,
    val autoRetry: Boolean = false,
) {
    OFFLINE(
        "K7-01", "لا يوجد اتصال بالإنترنت", "سنعيد المحاولة فور عودة الشبكة.",
        listOf("تأكد من تشغيل الواي فاي أو بيانات الهاتف", "أوقف وضع الطيران", "الفصول المنزّلة تبقى متاحة في «مكتبتي»"),
        Icons.Default.CloudOff, autoRetry = true,
    ),
    SLOW(
        "K7-02", "الاتصال بطيء", "نعتذر عن الانتظار، الشبكة أبطأ من المعتاد.",
        listOf("اقترب من جهاز الواي فاي أو جرّب شبكة أخرى", "أوقف التنزيلات في التطبيقات الأخرى"),
        Icons.Default.HourglassTop, autoRetry = true,
    ),
    SERVER(
        "K7-03", "تعذر الوصول إلى الخدمة", "نعتذر، الخادم لا يستجيب الآن. قد يكون العطل مؤقتاً.",
        listOf("انتظر قليلاً ثم أعد المحاولة", "إن استخدمت VPN فجرّب إيقافه"),
        Icons.Default.Dns, autoRetry = true,
    ),
    BUSY(
        "K7-04", "الخدمة مزدحمة", "نعتذر، وصلنا إلى حد الاستخدام مؤقتاً.",
        listOf("حاول مرة أخرى بعد بضع ساعات", "ما نزّلته سابقاً يعمل كالمعتاد"),
        Icons.Default.Schedule,
    ),
    NOT_FOUND(
        "K7-05", "المحتوى غير موجود", "نعتذر، ربما حُذف أو لم يُنشر بعد.",
        listOf("ارجع إلى القائمة واختر فصلاً آخر"),
        Icons.Default.SearchOff,
    ),
    DENIED(
        "K7-06", "هذا المحتوى غير متاح", "نعتذر، لا يمكن عرضه الآن.",
        listOf("تأكد من أن التطبيق محدّث إلى آخر إصدار"),
        Icons.Default.Lock,
    ),
    STORAGE(
        "K7-07", "لا توجد مساحة كافية", "نعتذر، تعذر الحفظ لأن ذاكرة الجهاز ممتلئة.",
        listOf("احذف تنزيلات قديمة من «مكتبتي»", "امسح الذاكرة المؤقتة من «الإعدادات»"),
        Icons.Default.SdStorage,
    ),
    IMAGE(
        "K7-08", "تعذر عرض الصفحة", "نعتذر، وصلت الصورة تالفة. سنجلبها من جديد.",
        listOf("اضغط إعادة المحاولة لتحميل نسخة سليمة"),
        Icons.Default.BrokenImage,
    ),
    BAD_FILE(
        "K7-11", "تعذر عرض الصفحة", "نعتذر، هذه الصورة داخل الملف المستورد تالفة أو غير مدعومة.",
        listOf("انتقل إلى الصفحة التالية", "إن تكرر فاحذف الملف واستورد نسخة أخرى"),
        Icons.Default.BrokenImage,
    ),
    CRASH(
        "K7-09", "نعتذر، توقف التطبيق", "حدث خلل غير متوقع في المرة السابقة. تقدمك في القراءة محفوظ.",
        listOf("اضغط متابعة للعودة إلى التطبيق", "إن تكرر، انسخ التفاصيل وأرسلها للمؤلف"),
        Icons.Default.SentimentDissatisfied,
    ),
    UNKNOWN(
        "K7-10", "حدث خطأ غير متوقع", "نعتذر عن الإزعاج.",
        listOf("أعد المحاولة", "إن تكرر الخطأ فأغلق التطبيق وافتحه من جديد"),
        Icons.Default.ErrorOutline,
    ),
}

fun isOnline(context: Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
    return cm.getNetworkCapabilities(cm.activeNetwork)
        ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
}

fun problemOf(context: Context, error: Throwable): Problem {
    val full = generateSequence(error) { it.cause }.take(6).any { it.message?.contains("ENOSPC") == true }
    val code = (error as? FirebaseFirestoreException)?.code
    return when {
        full -> Problem.STORAGE
        code == Code.PERMISSION_DENIED || code == Code.UNAUTHENTICATED -> Problem.DENIED
        code == Code.NOT_FOUND -> Problem.NOT_FOUND
        code == Code.RESOURCE_EXHAUSTED -> Problem.BUSY
        !isOnline(context) -> Problem.OFFLINE
        error is TimeoutCancellationException || code == Code.DEADLINE_EXCEEDED -> Problem.SLOW
        code == Code.UNAVAILABLE -> Problem.SERVER
        else -> Problem.UNKNOWN
    }
}
