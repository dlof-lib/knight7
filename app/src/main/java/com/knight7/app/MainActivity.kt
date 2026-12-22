package com.knight7.app

import com.knight7.core.K7CrashGate
import kotlinx.coroutines.flow.first
import com.knight7.core.Repo
import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import androidx.activity.SystemBarStyle
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
