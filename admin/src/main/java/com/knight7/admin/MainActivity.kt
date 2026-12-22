package com.knight7.admin

import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import androidx.activity.SystemBarStyle
import android.app.Application
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseUser
import com.knight7.core.K7
import com.knight7.core.K7Splash
import com.knight7.core.Knight7Theme
import com.knight7.core.Repo
import kotlinx.coroutines.launch

class AdminApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Repo.init(this)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // التطبيق داكن دائماً، فتبقى أيقونات أشرطة النظام فاتحة
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        setContent {
            Knight7Theme {
                var splash by rememberSaveable { mutableStateOf(true) }
                Crossfade(splash, animationSpec = tween(300), label = "splash") { showSplash ->
                    if (showSplash) {
                        K7Splash("لوحة المؤلف") { splash = false }
                    } else {
                        Box(Modifier.fillMaxSize().safeDrawingPadding()) { Root() }
                    }
                }
            }
        }
    }

    /** الشاشة تبقى مضاءة أثناء الرفع. */
    fun keepAwake(on: Boolean) {
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

@Composable
private fun Root() {
    val user by remember { AdminRepo.authFlow() }.collectAsState(AdminRepo.user)
    val u = user
    when {
        u == null -> LoginForm()
        !AdminRepo.isAdmin(u) -> NotAdmin(u)
        else -> Panel(u)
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
        Text("الفارس 7", style = MaterialTheme.typography.headlineLarge, color = K7.Crimson)
        Text("لوحة المؤلف", style = MaterialTheme.typography.titleMedium, color = K7.Gold)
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
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                scope.launch {
                    busy = true
                    err = ""
                    try {
                        AdminRepo.signIn(email, pass)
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
        Text("UID الحالي:")
        SelectionContainer { Text(u.uid) }
        OutlinedButton(onClick = { AdminRepo.signOut() }) { Text("تسجيل الخروج") }
    }
}

@Composable
private fun Panel(u: FirebaseUser) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val holder = rememberSaveableStateHolder()
    val job by AdminRepo.job.collectAsState()
    val activity = androidx.compose.ui.platform.LocalContext.current as? MainActivity
    DisposableEffect(job.busy) {
        activity?.keepAwake(job.busy)
        onDispose { }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("الفارس 7 · الإدارة", style = MaterialTheme.typography.titleLarge)
                Text(u.email ?: "", style = MaterialTheme.typography.labelSmall, color = K7.Muted)
            }
            TextButton(onClick = { AdminRepo.signOut() }) { Text("خروج") }
        }
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
            listOf("المحتوى", "فصل", "عمل", "الشخصيات", "الإعلان").forEachIndexed { i, label ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) })
            }
        }
        // شريط الحالة ظاهر في كل التبويبات
        if (job.busy) {
            val p = job.progress
            if (p == null) LinearProgressIndicator(Modifier.fillMaxWidth())
            else LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
        }
        if (job.message.isNotBlank()) {
            Text(
                job.message + if (job.busy) " — أبقِ التطبيق مفتوحاً" else "",
                Modifier.padding(16.dp, 6.dp),
                color = if (job.failed) MaterialTheme.colorScheme.error else K7.Gold
            )
        }
        holder.SaveableStateProvider(tab) {
            when (tab) {
                0 -> ContentTab()
                1 -> NewChapterForm()
                2 -> NewWorkForm()
                3 -> CharactersAdmin()
                else -> ScheduleTab()
            }
        }
    }
}
