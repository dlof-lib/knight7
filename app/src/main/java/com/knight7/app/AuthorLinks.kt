package com.knight7.app

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import com.knight7.core.accountAvatars
import com.knight7.core.rememberThumb
import com.knight7.core.K7
import compose.icons.SimpleIcons
import compose.icons.simpleicons.Instagram
import compose.icons.simpleicons.Telegram
import compose.icons.simpleicons.Youtube

/** زخرفة البانر الخاصة بكل منصة. */
private enum class Pattern { FlightPath, Rings, Slashes, Bars }

private class AuthorLink(
    val name: String, val handle: String, val url: String,
    /** null = منصة X، وتُعرض بحرف 𝕏. */
    val icon: ImageVector?,
    val caption: String, val action: String,
    val colors: List<Color>, val accent: Color, val pattern: Pattern,
    val featured: Boolean = false,
    /** يُفتح خارج التطبيق (تطبيق تيليغرام) بدل المتصفح المدمج. */
    val external: Boolean = false,
    /** ألوان الإطار حول الصورة الشخصية على الخلفية الداكنة. */
    val ring: List<Color> = colors,
) {
    val key: String get() = name.lowercase()
}

private val AUTHOR_LINKS = listOf(
    AuthorLink(
        "Telegram", "@COMICKNIGHT7", "https://t.me/COMICKNIGHT7", SimpleIcons.Telegram,
        "القناة الرسمية: الفصول والإعلانات", "انضم للقناة",
        listOf(Color(0xFF2AABEE), Color(0xFF14557F)), Color(0xFF1B6CA8), Pattern.FlightPath,
        featured = true, external = true,
    ),
    AuthorLink(
        "Instagram", "@ab.oxo.pro", "https://www.instagram.com/ab.oxo.pro", SimpleIcons.Instagram,
        "الرسومات والكواليس", "تابع الرسومات",
        listOf(Color(0xFF515BD4), Color(0xFFB62D8E), Color(0xFFD9592B)), Color(0xFFB62D8E), Pattern.Rings,
    ),
    AuthorLink(
        "X", "@aboo_2007", "https://x.com/aboo_2007", null,
        "الأخبار أولاً بأول", "تابع الأخبار",
        listOf(Color(0xFF2B2F33), Color.Black), Color.Black, Pattern.Slashes,
        ring = listOf(Color.White, Color(0xFF8B949E)),
    ),
    AuthorLink(
        "YouTube", "@2AN0", "https://www.youtube.com/@2AN0", SimpleIcons.Youtube,
        "المقاطع والإعلانات", "شاهد القناة",
        listOf(Color(0xFFE0001F), Color(0xFF4A0009)), Color(0xFFC4001A), Pattern.Bars,
    ),
)

@Composable
fun AuthorLinks() {
    val ctx = LocalContext.current
    var visited by remember { mutableStateOf(Prefs.visitedLinks(ctx)) }
    var showAll by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<AuthorLink?>(null) }
    var web by remember { mutableStateOf<AuthorLink?>(null) }
    val uri = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val toast = { m: String -> Toast.makeText(ctx, m, Toast.LENGTH_SHORT).show() }
    val markOpened = { link: AuthorLink ->
        Prefs.visitLink(ctx, link.url)
        visited = visited + link.url
    }
    val external = { link: AuthorLink ->
        markOpened(link)
        try { uri.openUri(link.url) } catch (e: Exception) { toast("تعذر فتح الرابط") }
    }
    // الفتح المباشر: تيليغرام خارج التطبيق، والبقية في المتصفح المدمج
    val open = { link: AuthorLink ->
        if (link.external) external(link) else { markOpened(link); web = link }
    }
    val copy = { label: String, value: String ->
        clipboard.setText(AnnotatedString(value))
        toast("نُسخ $label")
    }
    val share = { text: String ->
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        runCatching { ctx.startActivity(Intent.createChooser(send, "مشاركة")) }
        Unit
    }

    val uploaded by remember { accountAvatars() }.collectAsState(emptyMap())
    val photos = AUTHOR_LINKS.associate { it.key to accountPhoto(it, uploaded[it.key]) }

    web?.let { SocialWebDialog(it.name, it.url) { web = null } }
    selected?.let { link ->
        PlatformSheet(link, photos[link.key], { selected = null }) {
            if (!link.external) SheetAction(Icons.Default.Smartphone, "فتح داخل التطبيق") { selected = null; open(link) }
            SheetAction(Icons.Default.OpenInNew, if (link.external) "فتح في ${link.name}" else "فتح خارج التطبيق") {
                selected = null; external(link)
            }
            SheetAction(Icons.Default.Link, "نسخ الرابط") { selected = null; copy("الرابط", link.url) }
            SheetAction(Icons.Default.AlternateEmail, "نسخ اسم الحساب") { selected = null; copy("اسم الحساب", link.handle) }
            SheetAction(Icons.Default.Share, "مشاركة الحساب") { selected = null; share("${link.name}: ${link.url}") }
        }
    }
    if (showAll) AllAccountsSheet(photos, { showAll = false }) { showAll = false; selected = it }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AuthorHeader(
            photos,
            AUTHOR_LINKS.count { it.url in visited },
            onMenu = { showAll = true },
            onPick = { selected = it },
            onShare = { share(AUTHOR_LINKS.joinToString("\n") { "${it.name}: ${it.url}" }) },
        )
        AUTHOR_LINKS.forEach { link ->
            PlatformBanner(
                link, photos[link.key], link.url in visited,
                onMenu = { selected = link },
                onOpen = { open(link) },
                onCopy = { copy("رابط ${link.name}", link.url) },
            )
        }
    }
}

/** بانر المؤلف: شعار العمل وشرائط مائلة بألوانه. */
@Composable
private fun AuthorHeader(photos: Map<String, ImageBitmap?>, opened: Int, onMenu: () -> Unit, onPick: (AuthorLink) -> Unit, onShare: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(K7.PanelHigh, K7.Panel)))
            .drawBehind {
                for (i in 0..2) {
                    val x = size.width * 0.52f + i * 22.dp.toPx()
                    drawLine(
                        K7.Crimson.copy(alpha = 0.30f - i * 0.08f),
                        Offset(x, size.height), Offset(x + size.height * 0.7f, 0f), 12.dp.toPx(),
                    )
                }
            }
            .border(1.dp, Brush.horizontalGradient(listOf(K7.Gold, K7.Crimson)), shape)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(
                painterResource(R.drawable.logo_full), "كل الحسابات",
                Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onMenu),
            )
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("تابع المؤلف", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = K7.Gold)
                Text(
                    "فتحت $opened من ${AUTHOR_LINKS.size} حسابات",
                    style = MaterialTheme.typography.bodySmall, color = K7.Muted,
                )
            }
            IconButton(onClick = onShare) { Icon(Icons.Default.Share, "مشاركة الحسابات", tint = K7.Gold) }
        }
        Spacer(Modifier.height(12.dp))
        // صور الحسابات: ضغطة تفتح قائمة الحساب
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            AUTHOR_LINKS.forEach { link ->
                Column(
                    Modifier.clip(RoundedCornerShape(16.dp))
                        .clickable(onClickLabel = "خيارات ${link.name}") { onPick(link) }
                        .padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AccountAvatar(link, photos[link.key], 62.dp)
                    Text(link.name, style = MaterialTheme.typography.labelSmall, color = K7.Muted)
                }
            }
        }
        // الخطة المجانية للخدمة تشترط ذكر المصدر
        val uri = LocalUriHandler.current
        Text(
            "بعض صور الحسابات عبر unavatar.io",
            Modifier.align(Alignment.End).clickable { runCatching { uri.openUri("https://unavatar.io") } },
            style = MaterialTheme.typography.labelSmall, color = K7.Muted,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlatformBanner(
    link: AuthorLink, photo: ImageBitmap?, visited: Boolean,
    onMenu: () -> Unit, onOpen: () -> Unit, onCopy: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, label = "press")
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier.fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(Brush.linearGradient(link.colors))
            .drawBehind { drawPattern(link.pattern, rtl) }
            .border(1.dp, Color.White.copy(alpha = 0.2f), shape)
            .combinedClickable(
                interactionSource = source,
                indication = LocalIndication.current,
                onClickLabel = "خيارات ${link.name}",
                onLongClickLabel = "نسخ الرابط",
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCopy()
                },
                onClick = onMenu,
            ),
    ) {
        // أيقونة المنصة كبيرة وباهتة في طرف البانر
        Box(Modifier.align(Alignment.CenterEnd).offset(x = if (rtl) (-24).dp else 24.dp)) {
            PlatformMark(link, if (link.featured) 150 else 118, Color.White.copy(alpha = 0.13f))
        }
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AccountAvatar(
                    link, photo, 62.dp,
                    Modifier.clip(CircleShape).clickable(onClickLabel = "خيارات ${link.name}", onClick = onMenu),
                    ring = listOf(Color.White, Color.White),
                )
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(link.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                    // المعرّف لاتيني: نثبّت اتجاهه حتى لا تنتقل @ إلى آخره
                    Text("\u2066${link.handle}\u2069", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                }
                if (visited) Icon(Icons.Default.CheckCircle, "زرته", Modifier.size(22.dp), tint = Color.White)
            }
            Spacer(Modifier.height(if (link.featured) 20.dp else 10.dp))
            Text(link.caption, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.92f))
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                // الزر يفتح مباشرة، وبقية البانر تفتح القائمة
                Text(
                    link.action,
                    Modifier.clip(CircleShape).background(Color.White).clickable(onClick = onOpen).padding(horizontal = 18.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = link.accent,
                )
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onMenu) {
                    Icon(Icons.Default.MoreVert, "خيارات ${link.name}", tint = Color.White)
                }
            }
        }
    }
}

/** القائمة المنبثقة: بانر المنصة ثم خياراتها. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlatformSheet(link: AuthorLink, photo: ImageBitmap?, onClose: () -> Unit, actions: @Composable ColumnScope.() -> Unit) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    ModalBottomSheet(onDismissRequest = onClose, containerColor = K7.Panel) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(link.colors))
                    .drawBehind { drawPattern(link.pattern, rtl) }
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                AccountAvatar(link, photo, 104.dp, ring = listOf(Color.White, Color.White))
                Spacer(Modifier.height(10.dp))
                Text(link.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
                Text("\u2066${link.handle}\u2069", color = Color.White)
                Text(link.caption, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
            }
            Spacer(Modifier.height(8.dp))
            actions()
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** تُفتح من شعار رأس القسم: كل الحسابات في مكان واحد. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllAccountsSheet(photos: Map<String, ImageBitmap?>, onClose: () -> Unit, onPick: (AuthorLink) -> Unit) {
    ModalBottomSheet(onDismissRequest = onClose, containerColor = K7.Panel) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text("حسابات المؤلف", style = MaterialTheme.typography.titleLarge, color = K7.Gold)
            Spacer(Modifier.height(8.dp))
            AUTHOR_LINKS.forEach { link ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onPick(link) }.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AccountAvatar(link, photos[link.key], 52.dp)
                    Column(Modifier.padding(horizontal = 12.dp)) {
                        Text(link.name, fontWeight = FontWeight.Bold)
                        Text("\u2066${link.handle}\u2069", style = MaterialTheme.typography.bodySmall, color = K7.Muted)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SheetAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = K7.Gold)
        Text(label, Modifier.padding(horizontal = 14.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

/** صورة الحساب من رابطه. صورة مرفوعة يدوياً من الإدارة (إن وُجدت) تحل محلها. */
@Composable
private fun accountPhoto(link: AuthorLink, uploaded: ByteArray?): ImageBitmap? {
    val fromLink = rememberLinkPhoto(link.url)
    val bytes = uploaded ?: fromLink ?: return null
    return rememberThumb("avatar-${link.key}-${bytes.contentHashCode()}", bytes)
}

/** دائرة الحساب: الصورة بإطار وشارة صغيرة للمنصة، أو أيقونة المنصة إن لم توجد صورة. */
@Composable
private fun AccountAvatar(
    link: AuthorLink, photo: ImageBitmap?, size: Dp,
    modifier: Modifier = Modifier, ring: List<Color> = link.ring,
) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        if (photo == null) {
            Box(
                Modifier.fillMaxSize().clip(CircleShape).background(Brush.linearGradient(link.colors))
                    .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center,
            ) { PlatformMark(link, (size.value * 0.46f).toInt(), Color.White) }
        } else {
            Image(
                photo, null,
                Modifier.fillMaxSize().border(2.5.dp, Brush.linearGradient(ring), CircleShape)
                    .padding(4.dp).clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
            // الشارة: حلقة بيضاء تفصلها عن الصورة
            Box(
                Modifier.align(Alignment.BottomEnd).size(size * 0.38f)
                    .clip(CircleShape).background(Color.White).padding(1.5.dp)
                    .clip(CircleShape).background(Brush.linearGradient(link.colors)),
                contentAlignment = Alignment.Center,
            ) { PlatformMark(link, (size.value * 0.21f).toInt(), Color.White) }
        }
    }
}

@Composable
private fun PlatformMark(link: AuthorLink, sizeDp: Int, tint: Color) {
    if (link.icon != null) Icon(link.icon, null, Modifier.size(sizeDp.dp), tint = tint)
    else {
        // بحجم ثابت بالـ dp حتى لا يخرج الحرف من الشارة عند تكبير خط الجهاز
        val text = with(LocalDensity.current) { sizeDp.dp.toSp() }
        Text("𝕏", fontSize = text, lineHeight = text, fontWeight = FontWeight.Bold, color = tint)
    }
}

private fun DrawScope.drawPattern(pattern: Pattern, rtl: Boolean) {
    val w = size.width
    val h = size.height
    val ink = Color.White.copy(alpha = 0.12f)
    fun x(f: Float) = if (rtl) w * (1 - f) else w * f
    when (pattern) {
        Pattern.FlightPath -> for (i in 0..2) drawLine(
            Color.White.copy(alpha = 0.22f),
            Offset(x(0.30f + i * 0.08f), h * (0.95f - i * 0.12f)), Offset(x(0.72f + i * 0.08f), h * (0.45f - i * 0.12f)),
            2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 14f)),
        )
        Pattern.Rings -> for (i in 1..4) drawCircle(ink, i * 34.dp.toPx(), Offset(x(0.86f), h * 0.5f), style = Stroke(2.dp.toPx()))
        Pattern.Slashes -> for (i in 0..5) drawLine(
            ink, Offset(x(0.45f + i * 0.09f), h), Offset(x(0.60f + i * 0.09f), 0f), 3.dp.toPx(),
        )
        Pattern.Bars -> for (i in 0..8) {
            val bar = h * (0.2f + (i % 4) * 0.13f)
            drawLine(ink, Offset(x(0.50f + i * 0.055f), h), Offset(x(0.50f + i * 0.055f), h - bar), 8.dp.toPx())
        }
    }
}
