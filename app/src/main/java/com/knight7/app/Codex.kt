package com.knight7.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.knight7.core.K7
import com.knight7.core.K7TopBar

/**
 * موسوعة عالم «الفارس 7».
 * [chapter] = أول فصل يظهر فيه المصطلح. لا يظهر المصطلح للقارئ قبل وصوله إلى ذلك الفصل (منع الحرق).
 *
 * ملاحظة: هذه النصوص مسودة مبنية على أحداث الفصل 1. راجعها وعدّلها لتوافق معلوماتك،
 * وأضف مصطلحات الفصول الجديدة بإضافة سطر جديد فقط.
 */
data class CodexEntry(
    val id: String,
    val kind: String,
    val title: String,
    val text: String,
    val chapter: Long,
)

data class JoyLevel(val level: Int, val title: String, val text: String, val chapter: Long)

val CODEX_KINDS = listOf(
    "power" to "الجوي",
    "tech" to "التقنيات",
    "place" to "الأماكن",
    "term" to "أحداث ومفاهيم",
)

val CODEX: List<CodexEntry> = listOf(
    CodexEntry(
        "joy", "power", "الجوي (JOY)",
        "نظام القوة في عالم الفارس 7. طاقة يستعملها المقاتل في القتال، وتُقاس بمستويات من 1 إلى 5، " +
            "ولكل مقاتل هالة تظهر عند استعمالها.",
        1,
    ),
    CodexEntry(
        "aura", "power", "الهالة (الأورا)",
        "الأثر المرئي لجوي المقاتل. قد تتسرّب عند الإصابة أو فقدان التركيز، كما حدث لحمزة حين لُكم وارتدّ بعيداً.",
        1,
    ),
    CodexEntry(
        "sense", "power", "استشعار جوي العدو",
        "قدرة على الإحساس بجوي الخصم وتقدير مستواه قبل المواجهة.",
        1,
    ),
    CodexEntry(
        "spim", "tech", "سبيم",
        "تقنية من تقنيات الجوي، يتعلمها المقاتل ويطوّر لها نسخاً أخرى.",
        1,
    ),
    CodexEntry(
        "speed_spim", "tech", "سبيد سبيم",
        "نسخة السرعة من السبيم. استعملها عمر بمضاعفة ×5 في مواجهة نهاية الفصل الأول.",
        1,
    ),
    CodexEntry(
        "focus", "tech", "وضع التركيز",
        "حالة يدخلها عمر في القتال ليرى الضربات ويتفاداها بدقة.",
        1,
    ),
    CodexEntry(
        "foja78", "place", "سجن فوجا 78",
        "السجن الذي يقبع فيه غارا «الشبح» في مطلع الفصل الأول.",
        1,
    ),
    CodexEntry(
        "yoma", "place", "ولاية يوما",
        "ولاية في عالم القصة. من أماكنها مقاطعة روفا والعاصمة GEN، وفيها سجن فوجا 78 ومقرّ المنظمة.",
        1,
    ),
    CodexEntry(
        "north", "place", "المدينة الشمالية",
        "مسرح المواجهة بين عمر وحمزة وغارا في نهاية الفصل الأول.",
        1,
    ),
    CodexEntry(
        "three_days", "term", "مهلة الأيام الثلاثة",
        "منح سيد الدمار غارا جوياً لثلاثة أيام، وطلب منه قتل سليمان كانون في المقابل.",
        1,
    ),
    CodexEntry(
        "eye", "term", "مخلوق العين",
        "الكائن الذي تحوّل إليه الجاسوس جو بعد تفجيره، وهو ينقل الأشخاص بالانتقال الآني.",
        1,
    ),
    CodexEntry(
        "org", "term", "المنظمة",
        "المنظمة التي يقودها سليمان كانون، وينتمي إليها حمزة وعمر ومرشدهما إياد ديجيت.",
        1,
    ),
)

val JOY_LEVELS: List<JoyLevel> = listOf(
    JoyLevel(1, "المستوى الأول", "أدنى مستويات الجوي، لكنه قد يكون قاتلاً إن أُحسن استعماله.", 1),
    JoyLevel(2, "المستوى الثاني", "قفزة واضحة في القوة والسرعة عن المستوى الأول.", 1),
    JoyLevel(3, "المستوى الثالث", "فارق كبير عن المستوى الثاني، ويغيّر موازين المعارك.", 1),
    // مستويات لم تُكشف بعد: ضع رقم الفصل الذي تُكشف فيه بدل 99 عند نشره
    JoyLevel(4, "المستوى الرابع", "لم يُكشف بعد.", 99),
    JoyLevel(5, "المستوى الخامس", "لم يُكشف بعد.", 99),
)

/** [chapter] = null: موسوعة كاملة. رقم: مصطلحات ذلك الفصل فقط. */
@Composable
fun CodexDialog(chapter: Long?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val reached = Prefs.reached(ctx)
    val guard = Prefs.spoilerGuard(ctx)
    var page by rememberSaveable { mutableIntStateOf(0) }
    var kind by rememberSaveable { mutableStateOf("all") }
    var opened by remember { mutableStateOf(setOf<String>()) }
    var q by remember { mutableStateOf("") }

    fun visible(first: Long) = !guard || first <= reached

    val entries = CODEX.filter {
        (chapter == null || it.chapter == chapter) && (kind == "all" || it.kind == kind) &&
            // البحث لا يلمس إلا المصطلحات المفتوحة، فلا يكشف مقفلاً
            (q.isBlank() || (visible(it.chapter) && (it.title.contains(q.trim(), true) || it.text.contains(q.trim(), true))))
    }
    val unlockedCount = CODEX.count { visible(it.chapter) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = K7.Ink) {
            Column {
                K7TopBar(
                    if (chapter == null) "موسوعة الجوي" else "مصطلحات الفصل $chapter",
                    subtitle = if (chapter == null) "المفتوح: $unlockedCount من ${CODEX.size}" else null,
                    onBack = onClose, backIcon = Icons.Default.Close, backLabel = "إغلاق",
                )
                if (chapter == null) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(selected = page == 0, onClick = { page = 0 }, label = { Text("المصطلحات") })
                        FilterChip(selected = page == 1, onClick = { page = 1 }, label = { Text("مقياس المستويات") })
                    }
                }
                if (page == 0 || chapter != null) {
                    if (chapter == null) {
                        OutlinedTextField(
                            value = q, onValueChange = { q = it }, singleLine = true,
                            label = { Text("بحث في الموسوعة") },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(listOf("all" to "الكل") + CODEX_KINDS) { (k, l) ->
                                FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(l) })
                            }
                        }
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (entries.isEmpty()) item {
                            Text("لا مصطلحات لهذا الفصل بعد.", color = K7.Muted)
                        }
                        items(entries, key = { it.id }) { e ->
                            val ok = visible(e.chapter)
                            val expanded = e.id in opened
                            Card(
                                colors = CardDefaults.cardColors(containerColor = K7.Panel),
                                modifier = Modifier.fillMaxWidth().clickable(enabled = ok) {
                                    opened = if (expanded) opened - e.id else opened + e.id
                                },
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            if (ok) Icons.Default.Bolt else Icons.Default.Lock, null,
                                            tint = if (ok) K7.Gold else K7.Muted, modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            if (ok) e.title else "؟؟؟",
                                            color = K7.Paper, fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(start = 8.dp).weight(1f),
                                        )
                                        val label = CODEX_KINDS.firstOrNull { it.first == e.kind }?.second ?: ""
                                        Text(label, color = K7.Muted, fontSize = 12.sp)
                                    }
                                    when {
                                        !ok -> Text("يُفتح عند الوصول إلى الفصل ${e.chapter}", color = K7.Muted)
                                        expanded -> Text(e.text, color = K7.Paper)
                                        else -> Text("اضغط للقراءة", color = K7.Muted, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            Text(
                                "مستويات الجوي من الأدنى إلى الأعلى. ما لم يُكشف بعد يبقى مقفلاً.",
                                color = K7.Muted,
                            )
                        }
                        items(JOY_LEVELS, key = { it.level }) { l ->
                            LevelRow(l, visible(l.chapter))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelRow(l: JoyLevel, ok: Boolean) {
    val tone = lerp(K7.Muted, K7.Crimson, (l.level - 1) / 4f)
    Card(colors = CardDefaults.cardColors(containerColor = K7.Panel), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(if (ok) tone else Color(0xFF2E2729)),
                contentAlignment = Alignment.Center,
            ) {
                if (ok) Text("${l.level}", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                else Icon(Icons.Default.Lock, null, tint = K7.Muted)
            }
            Column(Modifier.padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (ok) l.title else "مستوى مجهول", color = K7.Paper, fontWeight = FontWeight.Bold)
                Text(if (ok) l.text else "لم يُكشف بعد في القصة.", color = K7.Muted)
            }
        }
    }
}
