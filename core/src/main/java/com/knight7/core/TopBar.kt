package com.knight7.core

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** ارتفاع ثابت لكل الأشرطة حتى لا تقفز الشاشة عند التنقل أو فتح البحث. */
private val BAR_HEIGHT = 64.dp

/** إطار الشريط: الخلفية تمتد خلف شريط النظام، وتحته خط ذهبي قرمزي رفيع. */
@Composable
private fun BarFrame(modifier: Modifier, background: Color, banner: Boolean, content: @Composable RowScope.() -> Unit) {
    Column(modifier.fillMaxWidth().background(background).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(BAR_HEIGHT).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
        Box(
            Modifier.fillMaxWidth().height(1.dp).background(
                Brush.horizontalGradient(
                    listOf(Color.Transparent, K7.Crimson.copy(alpha = 0.8f), K7.Gold.copy(alpha = 0.8f), Color.Transparent)
                )
            )
        )
        if (banner) K7NetBanner()
    }
}

/**
 * الشريط العلوي الموحد: رجوع أو شعار، ثم العنوان وسطر فرعي، ثم الأزرار.
 * [banner] يضيف تنبيه انقطاع الشبكة تحت الشريط.
 */
@Composable
fun K7TopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backIcon: ImageVector = Icons.AutoMirrored.Filled.ArrowBack,
    backLabel: String = "رجوع",
    logo: Boolean = false,
    background: Color = K7.Panel,
    banner: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    BarFrame(modifier, background, banner) {
        when {
            onBack != null -> K7TopAction(backIcon, backLabel, onBack)
            logo -> K7Badge(Modifier.padding(start = 6.dp))
            else -> Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(
                title, style = MaterialTheme.typography.titleLarge, color = K7.Paper,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    subtitle, style = MaterialTheme.typography.labelMedium, color = K7.Gold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), content = actions)
    }
}

/** وضع البحث: يحل محل العنوان، وزر الرجوع يغلقه. */
@Composable
fun K7SearchBar(
    query: String,
    onQuery: (String) -> Unit,
    hint: String,
    onClose: () -> Unit,
    banner: Boolean = false,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    BackHandler(onBack = onClose)
    BarFrame(Modifier, K7.Panel, banner) {
        K7TopAction(Icons.AutoMirrored.Filled.ArrowBack, "إغلاق البحث", onClose)
        TextField(
            query, onQuery,
            modifier = Modifier.weight(1f).focusRequester(focus),
            placeholder = { Text(hint, maxLines = 1) },
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
        )
        if (query.isNotEmpty()) K7TopAction(Icons.Default.Close, "مسح", { onQuery("") })
    }
}

/** زر الشريط: دائرة خفيفة، وتصبح ذهبية عندما يكون الخيار مفعلاً. */
@Composable
fun K7TopAction(icon: ImageVector, label: String, onClick: () -> Unit, active: Boolean = false) {
    IconButton(onClick = onClick) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(if (active) K7.Gold else K7.PanelHigh),
            Alignment.Center,
        ) {
            Icon(icon, label, Modifier.size(22.dp), tint = if (active) K7.Ink else K7.Paper)
        }
    }
}

/** شعار مصغر داخل دائرة. الصورة الأصلية حولها فراغ شفاف، لذلك نكبّرها ونقص الزائد. */
@Composable
private fun K7Badge(modifier: Modifier = Modifier) {
    Box(modifier.size(44.dp).clip(CircleShape).background(K7.PanelHigh), Alignment.Center) {
        Image(painterResource(R.drawable.splash_emblem), null, Modifier.requiredSize(78.dp))
    }
}
