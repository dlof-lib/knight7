package com.knight7.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.knight7.core.Images
import com.knight7.core.K7
import com.knight7.core.PACK_MIN
import com.knight7.core.stickerPacks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** «ملصقاتي»: عرض الملصقات ومشاركتها وإضافتها إلى واتساب. */
@Composable
fun StickerShelf() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val version by Stickers.version.collectAsState()
    val all = remember(version) { Stickers.list(ctx) }
    var chosen by remember { mutableStateOf<File?>(null) }
    var editing by remember { mutableStateOf<Bitmap?>(null) }

    fun toast(message: String) = Toast.makeText(ctx, message, Toast.LENGTH_LONG).show()

    // منتقي الصور في النظام لا يحتاج إذن الوصول للصور
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openInputStream(uri)?.use { Images.decode(it.readBytes(), 4_000_000) }
                }.getOrNull()
            }
            if (bitmap != null) editing = bitmap else toast("تعذر فتح الصورة")
        }
    }
    val whatsapp = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val error = result.data?.getStringExtra("validation_error")
        if (result.resultCode != Activity.RESULT_OK && error != null) toast("رفض واتساب الحزمة: $error")
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("ملصقاتي", color = K7.Gold)
        OutlinedButton(
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Default.AddPhotoAlternate, null, Modifier.padding(end = 8.dp).size(18.dp))
            Text("ملصق من صورة")
        }
        if (all.isEmpty()) Text(
            "اصنع ملصقاً من أي صفحة وأنت تقرأ، أو من صورة في جهازك",
            style = MaterialTheme.typography.labelSmall, color = K7.Muted,
        )
        stickerPacks(all).forEachIndexed { index, pack ->
            pack.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { file -> StickerCell(file, Modifier.weight(1f)) { chosen = file } }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (pack.size >= PACK_MIN) {
                Button(
                    onClick = {
                        try {
                            whatsapp.launch(StickerProvider.addIntent(ctx, index))
                        } catch (e: ActivityNotFoundException) {
                            toast("واتساب غير مثبت على الجهاز")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("إضافة «${StickerProvider.packName(index)}» إلى واتساب") }
            } else {
                Text(
                    "أضف ${PACK_MIN - pack.size} لتتمكن من إضافة الحزمة إلى واتساب",
                    style = MaterialTheme.typography.labelMedium, color = K7.Muted,
                )
            }
        }
    }

    chosen?.let { file ->
        AlertDialog(
            onDismissRequest = { chosen = null },
            title = { Text("الملصق") },
            text = { StickerCell(file, Modifier.fillMaxWidth()) {} },
            confirmButton = {
                TextButton(onClick = { shareFile(ctx, file, "image/webp", "مشاركة الملصق"); chosen = null }) {
                    Text("مشاركة")
                }
            },
            dismissButton = { TextButton(onClick = { Stickers.delete(ctx, file); chosen = null }) { Text("حذف") } },
        )
    }
    editing?.let { StickerEditor(it) { editing = null } }
}

@Composable
private fun StickerCell(file: File, modifier: Modifier, onClick: () -> Unit) {
    val image by produceState<ImageBitmap?>(null, file) {
        value = withContext(Dispatchers.IO) {
            runCatching { Images.decode(file.readBytes(), 70_000)?.asImageBitmap() }.getOrNull()
        }
    }
    Box(
        modifier.aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(K7.PanelHigh).clickable(onClick = onClick),
        Alignment.Center,
    ) {
        image?.let { Image(it, "ملصق", Modifier.fillMaxWidth().padding(4.dp)) }
    }
}
