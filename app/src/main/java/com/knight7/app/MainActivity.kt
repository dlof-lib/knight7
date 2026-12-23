package com.knight7.app

import com.knight7.core.K7CrashGate
import kotlinx.coroutines.flow.first
import com.knight7.core.Repo
import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import androidx.activity.SystemBarStyle
import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.knight7.core.K7Splash
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.knight7.core.Knight7Theme

class MainActivity : ComponentActivity() {
    private fun volumeKey(code: Int) =
        (code == android.view.KeyEvent.KEYCODE_VOLUME_DOWN || code == android.view.KeyEvent.KEYCODE_VOLUME_UP) &&
            ReaderKeys.handler != null && Prefs.volumeKeys(this)

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (volumeKey(keyCode)) {
            ReaderKeys.handler?.invoke(keyCode == android.view.KeyEvent.KEYCODE_VOLUME_DOWN)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: android.view.KeyEvent): Boolean =
        if (volumeKey(keyCode)) true else super.onKeyUp(keyCode, event)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncoming(intent)
    }

    /** ملفات أُرسلت إلينا من تطبيق آخر («فتح بواسطة» أو «مشاركة»): تُستورد إلى مكتبتي. */
    @Suppress("DEPRECATION")
    private fun handleIncoming(i: Intent?) {
        if (i == null) return
        // ضغطة على إشعار فصل: نفتح الفصل مباشرة
        val wanted = i.getLongExtra(Notifier.EXTRA_CHAPTER, 0L)
        if (wanted > 0) {
            Deeplink.chapter.value = wanted
            i.removeExtra(Notifier.EXTRA_CHAPTER)
        }
        val uris: List<Uri> = when (i.action) {
            Intent.ACTION_VIEW -> listOfNotNull(i.data)
            Intent.ACTION_SEND -> listOfNotNull(
                if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                else i.getParcelableExtra<android.os.Parcelable>(Intent.EXTRA_STREAM) as? Uri
            )
            Intent.ACTION_SEND_MULTIPLE ->
                if (Build.VERSION.SDK_INT >= 33) i.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
                else i.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
            else -> emptyList()
        }
        if (uris.isEmpty()) return
        i.action = null // لا يُستورد الملف ثانية عند تدوير الشاشة
        Imports.start(this, uris)
        Toast.makeText(this, "بدأ استيراد ${uris.size} ملف… ستجده في «مكتبتي»", Toast.LENGTH_LONG).show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIncoming(intent)
        // التطبيق داكن دائماً، فتبقى أيقونات أشرطة النظام فاتحة
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        setContent {
            Knight7Theme {
                var splash by rememberSaveable { mutableStateOf(true) }
                Crossfade(splash, animationSpec = tween(300), label = "splash") { showSplash ->
                    if (showSplash) {
                        K7Splash("", preload = {
                            // يجهّز قائمة الفصول أثناء ظهور الشعار
                            Repo.chapters().first { it.loaded && !(it.fromCache && it.list.isEmpty()) }
                        },
                        ) { splash = false }
                    } else {
                        K7CrashGate { AppNav() }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppNav() {
    val ctx = LocalContext.current
    val nav = rememberNavController()

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    // فتح فصل مطلوب من إشعار
    val target by Deeplink.chapter.collectAsState()
    LaunchedEffect(target) {
        if (target > 0) {
            val list = Repo.chapters().first { it.loaded }.list
            list.firstOrNull { it.number == target }?.let { nav.navigate("read/${it.id}") }
            Deeplink.chapter.value = 0L
        }
    }

    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(onOpen = { id, page -> nav.navigate("read/$id?page=$page") })
        }
        composable(
            "read/{id}?page={page}",
            arguments = listOf(navArgument("page") { type = NavType.IntType; defaultValue = -1 })
        ) { entry ->
            ReaderScreen(
                chapterId = entry.arguments?.getString("id") ?: "",
                startPage = entry.arguments?.getInt("page") ?: -1,
                onBack = { nav.popBackStack() },
                onOpen = { id -> nav.navigate("read/$id") { popUpTo("home") } },
            )
        }
    }
}
