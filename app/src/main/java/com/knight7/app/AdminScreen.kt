package com.knight7.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AdminTab() {
    val user by remember { Repo.authFlow() }.collectAsState(Repo.user)
    when {
        user == null -> LoginForm()
        !Repo.isAdmin(user) -> NotAdmin(user!!)
        else -> AdminPanel(user!!)
    }
}

@Composable
private fun LoginForm() {
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf("") }
    var pass by rememberSaveable { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("لوحة الإدارة", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("تسجيل الدخول للمؤلف فقط.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            email, { email = it }, label = { Text("البريد الإلكتروني") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            pass, { pass = it }, label = { Text("كلمة المرور") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth()
        )
        if (err.isNotBlank()) Text(err, color = MaterialTheme.colorScheme.error)
        Button(
            enabled = !busy && email.isNotBlank() && pass.isNotBlank(),
            onClick = {
                scope.launch {
                    busy = true; err = ""
                    try {
                        Repo.signIn(email, pass)
                    } catch (e: Exception) {
                        err = e.localizedMessage ?: "فشل تسجيل الدخول"
                    } finally {
                        busy = false
                    }
                }
            }
        ) { Text("دخول") }
    }
}

@Composable
private fun NotAdmin(u: FirebaseUser) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("هذا الحساب ليس حساب المدير.", style = MaterialTheme.typography.titleMedium)
        Text("UID الحالي (انسخه إلى Config.ADMIN_UID وإلى firestore.rules):")
        androidx.compose.foundation.text.selection.SelectionContainer { Text(u.uid) }
        OutlinedButton(onClick = { Repo.signOut() }) { Text("تسجيل الخروج") }
    }
}

@Composable
private fun AdminPanel(u: FirebaseUser) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("لوحة الإدارة", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(u.email ?: "", style = MaterialTheme.typography.labelSmall)
            }
            TextButton(onClick = { Repo.signOut() }) { Text("خروج") }
        }
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("فصل جديد") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("عمل جديد") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("إدارة") })
        }
        when (tab) {
            0 -> NewChapterForm()
            1 -> NewWorkForm()
            else -> ManageTab()
        }
    }
}

@Composable
private fun StatusBlock() {
    val up by Repo.upload.collectAsState()
    if (up.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (up.message.isNotBlank()) {
        Text(
            up.message,
            color = if (up.message.startsWith("فشل")) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.secondary
        )
    }
}

private fun <T> List<T>.swap(a: Int, b: Int): List<T> =
    toMutableList().also { val t = it[a]; it[a] = it[b]; it[b] = t }

// ---------------------------------------------------------------- فصل جديد

@Composable
private fun NewChapterForm() {
    val ctx = LocalContext.current
    val up by Repo.upload.collectAsState()
    val chapters by remember { Repo.chapters() }.collectAsState(ListState())
    var number by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var summary by rememberSaveable { mutableStateOf("") }
    var picked by remember { mutableStateOf(listOf<Uri>()) }

    val maxNum = chapters.list.maxOfOrNull { it.number } ?: 0L
    LaunchedEffect(maxNum) { if (number.isBlank()) number = (maxNum + 1).toString() }
    LaunchedEffect(up.successSeq) {
        if (up.successSeq > 0) {
            title = ""; summary = ""; picked = emptyList(); number = ""
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        picked = (picked + uris).distinct()
    }
    val numberOk = number.toLongOrNull() != null
    val canPublish = !up.busy && numberOk && title.isNotBlank() && picked.isNotEmpty()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            OutlinedTextField(
                number, { number = it.filter { ch -> ch.isDigit() } }, label = { Text("رقم الفصل") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                title, { title = it }, label = { Text("عنوان الفصل") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                summary, { summary = it }, label = { Text("لمحة عن الفصل (اختياري)") }, minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { picker.launch("image/*") }) { Text("إضافة صفحات") }
                OutlinedButton(
                    enabled = picked.size > 1,
                    onClick = { picked = picked.sortedBy { naturalKey(Repo.displayName(ctx, it)) } }
                ) { Text("ترتيب بالاسم") }
                TextButton(enabled = picked.isNotEmpty(), onClick = { picked = emptyList() }) { Text("مسح") }
            }
        }
        item { Text("${picked.size} صفحة — الغلاف يؤخذ من الصفحة الأولى", style = MaterialTheme.typography.labelMedium) }
        itemsIndexed(picked, key = { _, u -> u.toString() }) { i, u ->
            PickedRow(
                index = i, uri = u, last = i == picked.lastIndex,
                onUp = { picked = picked.swap(i, i - 1) },
                onDown = { picked = picked.swap(i, i + 1) },
                onRemove = { picked = picked.filterIndexed { k, _ -> k != i } }
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    enabled = canPublish,
                    onClick = {
                        Repo.startChapterUpload(ctx, number.toLong(), title.trim(), summary.trim(), picked)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("نشر الفصل") }
                StatusBlock()
            }
        }
    }
}

@Composable
private fun PickedRow(
    index: Int, uri: Uri, last: Boolean,
    onUp: () -> Unit, onDown: () -> Unit, onRemove: () -> Unit,
) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, uri) {
        value = withContext(Dispatchers.Default) {
            runCatching { ImageUtils.load(ctx, uri, 120).asImageBitmap() }.getOrNull()
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("${index + 1}", Modifier.size(28.dp), color = MaterialTheme.colorScheme.primary)
        Box(Modifier.size(48.dp, 56.dp).background(Color(0xFF222222))) {
            bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        Text(
            Repo.displayName(ctx, uri), Modifier.weight(1f), maxLines = 1,
            style = MaterialTheme.typography.bodySmall
        )
        IconButton(onClick = onUp, enabled = index > 0) { Icon(Icons.Default.KeyboardArrowUp, null) }
        IconButton(onClick = onDown, enabled = !last) { Icon(Icons.Default.KeyboardArrowDown, null) }
        IconButton(onClick = onRemove) { Icon(Icons.Default.Close, null) }
    }
}

// ---------------------------------------------------------------- عمل جديد

@Composable
private fun NewWorkForm() {
    val ctx = LocalContext.current
    val up by Repo.upload.collectAsState()
    var type by rememberSaveable { mutableStateOf("character") }
    var title by rememberSaveable { mutableStateOf("") }
    var desc by rememberSaveable { mutableStateOf("") }
    var link by rememberSaveable { mutableStateOf("") }
    var uri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(up.successSeq) {
        if (up.successSeq > 0) {
            title = ""; desc = ""; link = ""; uri = null
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { if (it != null) uri = it }
    val preview by produceState<ImageBitmap?>(null, uri) {
        val u = uri
        value = if (u == null) null else withContext(Dispatchers.Default) {
            runCatching { ImageUtils.load(ctx, u, 400).asImageBitmap() }.getOrNull()
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WORK_TYPES.take(4).forEach { (k, l) ->
                FilterChip(selected = type == k, onClick = { type = k }, label = { Text(l) })
            }
        }
        OutlinedTextField(
            title, { title = it }, label = { Text("العنوان") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            desc, { desc = it }, label = { Text("الوصف (اختياري)") }, minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            link, { link = it }, label = { Text("رابط (فيديو يوتيوب مثلاً — اختياري)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(onClick = { picker.launch("image/*") }) { Text(if (uri == null) "اختيار الصورة" else "تغيير الصورة") }
        preview?.let {
            Image(it, null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        }
        Button(
            enabled = !up.busy && title.isNotBlank() && uri != null,
            onClick = { Repo.startWorkUpload(ctx, type, title.trim(), desc.trim(), link.trim(), uri!!) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("رفع العمل") }
        StatusBlock()
        Text(
            "الفيديو نفسه لا يُخزَّن هنا (الخطة المجانية)؛ ارفعه على يوتيوب وضع الرابط، " +
                "وتُعرض صورة الغلاف داخل التطبيق.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ---------------------------------------------------------------- إدارة

@Composable
private fun ManageTab() {
    val chapters by remember { Repo.chapters() }.collectAsState(ListState())
    val works by remember { Repo.works() }.collectAsState(ListState())
    var delChapter by remember { mutableStateOf<Chapter?>(null) }
    var delWork by remember { mutableStateOf<Work?>(null) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        item { StatusBlock() }
        item { Text("الفصول", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
        items(chapters.list, key = { "c" + it.id }) { c ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "الفصل ${c.number}: ${c.title}" + if (!c.published) " (غير منشور)" else "",
                    Modifier.weight(1f)
                )
                IconButton(onClick = { delChapter = c }) { Icon(Icons.Default.Delete, null) }
            }
        }
        item { Text("الأعمال", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
        items(works.list, key = { "w" + it.id }) { w ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(w.title, Modifier.weight(1f))
                IconButton(onClick = { delWork = w }) { Icon(Icons.Default.Delete, null) }
            }
        }
    }

    delChapter?.let { c ->
        AlertDialog(
            onDismissRequest = { delChapter = null },
            title = { Text("حذف الفصل ${c.number}؟") },
            text = { Text("سيُحذف الفصل وكل صفحاته نهائياً.") },
            confirmButton = { TextButton(onClick = { Repo.deleteChapter(c); delChapter = null }) { Text("حذف") } },
            dismissButton = { TextButton(onClick = { delChapter = null }) { Text("إلغاء") } }
        )
    }
    delWork?.let { w ->
        AlertDialog(
            onDismissRequest = { delWork = null },
            title = { Text("حذف \"${w.title}\"؟") },
            confirmButton = { TextButton(onClick = { Repo.deleteWork(w); delWork = null }) { Text("حذف") } },
            dismissButton = { TextButton(onClick = { delWork = null }) { Text("إلغاء") } }
        )
    }
}
