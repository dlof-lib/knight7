package com.knight7.app

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.knight7.core.K7
import com.knight7.core.K7TopBar
import com.knight7.core.cropSquare

/** صانع الملصقات: كبّر الصورة وحرّكها داخل المربع، ثم أضف نصاً واحفظ. */
@Composable
fun StickerEditor(source: Bitmap, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var zoom by remember { mutableFloatStateOf(1f) }
    var cx by remember { mutableFloatStateOf(source.width / 2f) }
    var cy by remember { mutableFloatStateOf(source.height / 2f) }
    var view by remember { mutableIntStateOf(1) }
    var text by rememberSaveable { mutableStateOf("") }
    var shape by remember { mutableStateOf(StickerShape.ROUNDED) }
    val crop = cropSquare(source.width, source.height, zoom, cx, cy)
    val preview = remember(source, crop, shape, text) { Stickers.render(source, crop, shape, text) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = K7.Ink) {
            Column {
                K7TopBar(
                    "ملصق جديد", subtitle = "حرّك بإصبعك وكبّر بإصبعين", onBack = onClose,
                    backIcon = Icons.Default.Close, backLabel = "إغلاق",
                )
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        preview.asImageBitmap(), "معاينة الملصق",
                        Modifier.fillMaxWidth().aspectRatio(1f).background(K7.PanelHigh)
                            .onSizeChanged { view = it.width.coerceAtLeast(1) }
                            .pointerInput(source) {
                                detectTransformGestures { _, pan, change, _ ->
                                    val next = (zoom * change).coerceIn(1f, 8f)
                                    val now = cropSquare(source.width, source.height, next, cx, cy)
                                    val scale = now.side / view
                                    // نبدأ من المركز بعد ضبطه حتى لا يتراكم السحب خارج الحدود
                                    val moved = cropSquare(
                                        source.width, source.height, next,
                                        now.centerX - pan.x * scale, now.centerY - pan.y * scale,
                                    )
                                    zoom = next
                                    cx = moved.centerX
                                    cy = moved.centerY
                                }
                            },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StickerShape.entries.forEach {
                            FilterChip(selected = shape == it, onClick = { shape = it }, label = { Text(it.label) })
                        }
                    }
                    OutlinedTextField(
                        text, { text = it.take(40) }, Modifier.fillMaxWidth(),
                        label = { Text("نص على الملصق (اختياري)") }, maxLines = 2,
                    )
                    Button(
                        onClick = {
                            val ok = Stickers.save(ctx, preview)
                            Toast.makeText(
                                ctx, if (ok) "حُفظ في «ملصقاتي» داخل مكتبتي" else "تعذر حفظ الملصق", Toast.LENGTH_SHORT,
                            ).show()
                            if (ok) onClose()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("حفظ الملصق") }
                    Text("للاستعمال الشخصي بين القراء", style = MaterialTheme.typography.labelSmall, color = K7.Muted)
                }
            }
        }
    }
}
