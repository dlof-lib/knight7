package com.knight7.app

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.knight7.core.K7
import com.knight7.core.K7TopAction
import com.knight7.core.K7TopBar

/** النطاقات المسموح بتصفحها داخل التطبيق. أي نطاق آخر يُفتح في المتصفح الخارجي. */
private val ALLOWED_HOSTS = listOf(
    "instagram.com", "cdninstagram.com", "facebook.com", "fbcdn.net",
    "x.com", "twitter.com", "twimg.com", "t.co", "t.me",
    "youtube.com", "youtu.be", "ytimg.com", "googlevideo.com",
    "google.com", "gstatic.com", "googleapis.com",
)

private fun hostAllowed(host: String?): Boolean {
    val h = host?.lowercase() ?: return false
    return ALLOWED_HOSTS.any { h == it || h.endsWith(".$it") }
}

private fun openExternal(ctx: Context, url: String) {
    runCatching {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/**
 * متصفح داخلي لحسابات المؤلف على مواقع التواصل.
 * زر الرجوع يعود صفحة صفحة داخل الموقع، ثم يغلق النافذة.
 * ملاحظة: جوجل قد تمنع تسجيل الدخول داخل WebView، فيوجد زر «فتح في المتصفح».
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SocialWebDialog(title: String, url: String, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var progress by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var currentUrl by remember { mutableStateOf(url) }
    var web by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            web?.apply { stopLoading(); destroy() }
            web = null
        }
    }

    fun back() {
        val w = web
        if (w != null && w.canGoBack()) w.goBack() else onClose()
    }

    Dialog(onDismissRequest = { back() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = K7.Ink) {
            Column {
                K7TopBar(
                    title, subtitle = "داخل التطبيق",
                    onBack = onClose, backIcon = Icons.Default.Close, backLabel = "إغلاق",
                ) {
                    K7TopAction(Icons.Default.Refresh, "تحديث", { failed = false; web?.reload() })
                    K7TopAction(Icons.Default.OpenInNew, "فتح في المتصفح", { openExternal(ctx, currentUrl) })
                }
                if (progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.fillMaxWidth(),
                        color = K7.Gold,
                        trackColor = K7.Panel,
                    )
                }
                Box(Modifier.fillMaxSize()) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { c ->
                            WebView(c).apply {
                                setBackgroundColor(0xFF0D0B0C.toInt())
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                val view = this
                                CookieManager.getInstance().apply {
                                    setAcceptCookie(true)
                                    setAcceptThirdPartyCookies(view, true)
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView, request: WebResourceRequest,
                                    ): Boolean {
                                        val u = request.url
                                        val scheme = u.scheme ?: ""
                                        // نمنع intent:// وغيره، ونرسل النطاقات الغريبة للمتصفح
                                        if (scheme != "http" && scheme != "https") return true
                                        if (!hostAllowed(u.host)) {
                                            openExternal(view.context, u.toString())
                                            return true
                                        }
                                        return false
                                    }

                                    override fun onPageStarted(view: WebView, pageUrl: String, icon: Bitmap?) {
                                        failed = false
                                        currentUrl = pageUrl
                                    }

                                    override fun onReceivedError(
                                        view: WebView, request: WebResourceRequest, error: WebResourceError,
                                    ) {
                                        if (request.isForMainFrame) failed = true
                                    }
                                }
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView, newProgress: Int) {
                                        progress = newProgress
                                    }
                                }
                                web = this
                                loadUrl(url)
                            }
                        },
                    )
                    if (failed) {
                        Surface(Modifier.fillMaxSize(), color = K7.Ink) {
                            Column(
                                Modifier.padding(32.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    "تعذّر تحميل الصفحة. تحقق من الاتصال بالإنترنت.",
                                    color = K7.Muted, textAlign = TextAlign.Center,
                                )
                                Button(onClick = { failed = false; web?.reload() }) { Text("إعادة المحاولة") }
                                Button(onClick = { openExternal(ctx, currentUrl) }) { Text("فتح في المتصفح") }
                            }
                        }
                    }
                }
            }
        }
    }
}
