package com.knight7.core

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

object K7 {
    val Ink = Color(0xFF0D0B0C)
    val Panel = Color(0xFF181416)
    val PanelHigh = Color(0xFF241E21)
    val Crimson = Color(0xFFE5383B)
    val Gold = Color(0xFFFFC857)
    val Paper = Color(0xFFF5EFE6)
    val Muted = Color(0xFFB5ABA6)
}

private val scheme = darkColorScheme(
    primary = K7.Crimson,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF5A1518),
    onPrimaryContainer = Color(0xFFFFDAD8),
    secondary = K7.Gold,
    onSecondary = K7.Ink,
    secondaryContainer = Color(0xFF4A3A14),
    onSecondaryContainer = Color(0xFFFFE6A8),
    background = K7.Ink,
    onBackground = K7.Paper,
    surface = K7.Ink,
    onSurface = K7.Paper,
    surfaceVariant = K7.PanelHigh,
    onSurfaceVariant = K7.Muted,
    surfaceContainerLow = K7.Panel,
    surfaceContainer = K7.Panel,
    surfaceContainerHigh = K7.PanelHigh,
    surfaceContainerHighest = K7.PanelHigh,
    outline = Color(0xFF5C5055),
    error = Color(0xFFFF8A80),
)

private val type = Typography().run {
    copy(
        headlineLarge = headlineLarge.copy(fontWeight = FontWeight.Black),
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Black),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.Bold),
    )
}

@Composable
fun Knight7Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = scheme,
        typography = type,
        shapes = Shapes(medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(20.dp)),
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Surface(Modifier.fillMaxSize(), color = K7.Ink, content = content)
        }
    }
}

@Composable
fun Thumb(key: String, bytes: ByteArray?, modifier: Modifier = Modifier) {
    val img = rememberThumb(key, bytes)
    Box(modifier.background(K7.PanelHigh), Alignment.Center) {
        if (img != null) {
            Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(Icons.Default.Image, null, tint = K7.Muted)
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, text: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, Modifier.size(56.dp), tint = K7.Muted)
        Text(text, color = K7.Muted, textAlign = TextAlign.Center)
    }
}
