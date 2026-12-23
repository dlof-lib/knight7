package com.knight7.app

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.knight7.core.K7
import org.json.JSONArray
import org.json.JSONObject

/**
 * نسخة احتياطية لتقدمك (آخر صفحة، العلامات المرجعية، الإنجازات، الإعدادات) في ملف JSON واحد،
 * تنقله إلى هاتف آخر أو تحفظه قبل مسح التطبيق. لا يحتوي صفحات الفصول ولا كتبك المستوردة.
 */
object Backup {
    private const val APP = "knight7"
    private const val VERSION = 1

    private fun sp(c: Context) = c.getSharedPreferences("k7", Context.MODE_PRIVATE)

    fun write(c: Context, out: Uri): Boolean = runCatching {
        val prefs = JSONObject()
        for ((k, v) in sp(c).all) {
            val e = JSONObject()
            when (v) {
                is Boolean -> e.put("t", "b").put("v", v)
                is Int -> e.put("t", "i").put("v", v)
                is Long -> e.put("t", "l").put("v", v)
                is Float -> e.put("t", "f").put("v", v.toDouble())
                is String -> e.put("t", "s").put("v", v)
                is Set<*> -> e.put("t", "ss").put("v", JSONArray(v.map { it.toString() }))
                else -> continue
            }
            prefs.put(k, e)
        }
        val json = JSONObject().put("app", APP).put("version", VERSION)
            .put("saved", System.currentTimeMillis()).put("prefs", prefs)
        c.contentResolver.openOutputStream(out)!!.use { it.write(json.toString().toByteArray(Charsets.UTF_8)) }
        true
    }.getOrDefault(false)

    /** يعيد عدد العناصر المستعادة، أو -1 إن لم يكن الملف نسخة صالحة. لا يُمسّ شيء قبل اكتمال القراءة. */
    fun restore(c: Context, input: Uri): Int = runCatching {
        val text = c.contentResolver.openInputStream(input)!!.use { it.readBytes().toString(Charsets.UTF_8) }
        val root = JSONObject(text)
        if (root.optString("app") != APP) return -1
        val prefs = root.getJSONObject("prefs")
        val edit = sp(c).edit()
        var n = 0
        for (k in prefs.keys()) {
            val e = prefs.getJSONObject(k)
            when (e.getString("t")) {
                "b" -> edit.putBoolean(k, e.getBoolean("v"))
                "i" -> edit.putInt(k, e.getInt("v"))
                "l" -> edit.putLong(k, e.getLong("v"))
                "f" -> edit.putFloat(k, e.getDouble("v").toFloat())
                "s" -> edit.putString(k, e.getString("v"))
                "ss" -> {
                    val a = e.getJSONArray("v")
                    edit.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet())
                }
                else -> continue
            }
            n++
        }
        edit.apply()
        n
    }.getOrDefault(-1)
}

/** أزرار النسخ الاحتياطي في الإعدادات. */
@Composable
fun BackupSection() {
    val ctx = LocalContext.current
    fun toast(m: String) = Toast.makeText(ctx, m, Toast.LENGTH_LONG).show()

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) toast(if (Backup.write(ctx, uri)) "حُفظت النسخة الاحتياطية" else "تعذر حفظ النسخة")
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val n = Backup.restore(ctx, uri)
            toast(if (n >= 0) "استُعيد $n عنصراً. أغلق التطبيق وافتحه ليكتمل التحديث" else "الملف ليس نسخة احتياطية صالحة")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("النسخ الاحتياطي لتقدمك", color = K7.Muted)
        OutlinedButton(onClick = { save.launch("knight7-backup.json") }) { Text("حفظ نسخة احتياطية") }
        OutlinedButton(onClick = { load.launch(arrayOf("application/json", "*/*")) }) { Text("استعادة من ملف") }
    }
}
