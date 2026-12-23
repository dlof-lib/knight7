package com.knight7.app

import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.knight7.core.Images
import com.knight7.core.K7
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private suspend fun pageBitmap(context: Context, chapterId: String, index: Int): Bitmap? = try {
    pageBytes(context, chapterId, index)?.let { withContext(Dispatchers.Default) { Images.decode(it) } }
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    null
}

/** قائمة الصفحة الحالية: ملصق، مشاركة، حفظ كصورة. */
@Composable
fun PageActions(chapterId: String, page: Int, chapterNumber: Long = 0, total: Int = 0) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var sticker by remember { mutableStateOf<Bitmap?>(null) }
    var saving by rememberSaveable { mutableIntStateOf(0) }

    fun toast(message: String) = Toast.makeText(ctx, message, Toast.LENGTH_SHORT).show()

    fun withPage(index: Int, block: suspend (Bitmap) -> Unit) {
        scope.launch {
            val bitmap = pageBitmap(ctx, chapterId, index)
            if (bitmap == null) toast("الصفحة غير متاحة الآن") else block(bitmap)
        }
    }

    // حفظ عبر نافذة النظام، فلا حاجة لإذن التخزين
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { uri ->
        if (uri != null) withPage(saving) { bitmap ->
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    ctx.contentResolver.openOutputStream(uri)!!.use {
                        check(bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it))
                    }
                }.isSuccess
            }
            toast(if (ok) "حُفظت الصفحة" else "تعذر حفظ الصفحة")
        }
    }

    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Default.EmojiEmotions, "ملصق ومشاركة", tint = K7.Gold) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("اصنع ملصقاً") },
                leadingIcon = { Icon(Icons.Default.EmojiEmotions, null) },
                onClick = { open = false; withPage(page) { sticker = it } },
            )
            DropdownMenuItem(
                text = { Text("مشاركة الصفحة") },
                leadingIcon = { Icon(Icons.Default.Share, null) },
                onClick = {
                    open = false
                    withPage(page) { bitmap ->
                        val file = withContext(Dispatchers.IO) {
                            runCatching {
                                ShareKit.newFile(ctx, "knight7-page").also { f ->
                                    f.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                                }
                            }.getOrNull()
                        }
                        if (file != null) {
                            shareFile(ctx, file, "image/jpeg", "مشاركة الصفحة", ShareKit.pageCaption(chapterNumber, page + 1, total))
                        } else toast("تعذرت المشاركة")
                    }
                },
            )
            DropdownMenuItem(
                text = { Text("مشاركة كبطاقة بشعار السلسلة") },
                leadingIcon = { Icon(Icons.Default.PhotoLibrary, null) },
                onClick = {
                    open = false
                    withPage(page) { bitmap ->
                        val file = withContext(Dispatchers.Default) {
                            runCatching {
                                val card = ShareKit.buildCard(bitmap, chapterNumber, page + 1, total)
                                ShareKit.newFile(ctx, "knight7-card").also { f ->
                                    f.outputStream().use { card.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                                    card.recycle()
                                }
                            }.getOrNull()
                        }
                        if (file != null) {
                            shareFile(ctx, file, "image/jpeg", "مشاركة البطاقة", ShareKit.pageCaption(chapterNumber, page + 1, total))
                        } else toast("تعذرت المشاركة")
                    }
                },
            )
            DropdownMenuItem(
                text = { Text("حفظ كصورة") },
                leadingIcon = { Icon(Icons.Default.SaveAlt, null) },
                onClick = { open = false; saving = page; saver.launch("الفارس-صفحة-${page + 1}.jpg") },
            )
        }
    }
    sticker?.let { StickerEditor(it) { sticker = null } }
}
