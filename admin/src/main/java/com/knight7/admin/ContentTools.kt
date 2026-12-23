package com.knight7.admin

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.knight7.core.CHARACTER_ROLES
import com.knight7.core.Chapter
import com.knight7.core.Character
import com.knight7.core.Images
import com.knight7.core.K7
import com.knight7.core.K7Notice
import com.knight7.core.K7TopBar
import com.knight7.core.Repo
import com.knight7.core.duplicateNumbers
import com.knight7.core.missingNumbers
import com.knight7.core.pagePath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** بحث وتصفية الفصول، وتنبيه للأرقام الناقصة أو المكررة. */
@Composable
fun ContentTools(
    query: String, onQuery: (String) -> Unit, filter: Int, onFilter: (Int) -> Unit, numbers: List<Long>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            query, onQuery, placeholder = { Text("ابحث برقم الفصل أو عنوانه") },
            leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("الكل", "المنشور", "المسودات", "بلا ملاحظة").forEachIndexed { i, label ->
                FilterChip(selected = filter == i, onClick = { onFilter(i) }, label = { Text(label) })
            }
        }
        val missing = missingNumbers(numbers)
        val repeated = duplicateNumbers(numbers)
        if (missing.isNotEmpty() || repeated.isNotEmpty()) {
            val text = buildList {
                if (missing.isNotEmpty()) add("أرقام ناقصة: ${missing.joinToString("، ")}")
                if (repeated.isNotEmpty()) add("أرقام مكررة: ${repeated.joinToString("، ")}")
            }.joinToString("\n")
            K7Notice(Icons.Default.Warning, "راجع ترقيم الفصول", text)
        }
    }
}

/** جاهزية «أسرار العالم»: عدد الملفات لكل فئة، وتنبيه للشخصيات بلا فصول. */
@Composable
fun SecretsSummary(characters: List<Character>) {
    if (characters.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val counts = CHARACTER_ROLES.mapNotNull { (key, label) ->
            characters.count { it.role == key }.takeIf { it > 0 }?.let { "$label: $it" }
        }.joinToString(" · ")
        Text("أسرار العالم: ${characters.size} ($counts)", color = K7.Gold)
        val unlinked = characters.filter { it.chapters.isEmpty() }
        if (unlinked.isNotEmpty()) {
            K7Notice(
                Icons.Default.Warning, "أسرار متاحة من البداية",
                "لم تُربط بأي فصل: ${unlinked.joinToString("، ") { it.name }}",
            )
        }
    }
}

/** صفحة من الخادم (أو من ذاكرة الجهاز)، وتعيد المحاولة باللمس عند الفشل. */
@Composable
private fun RemotePage(chapterId: String, index: Int, maxPixels: Long, modifier: Modifier, scale: ContentScale) {
    var retry by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    val image by produceState<ImageBitmap?>(null, chapterId, index, retry) {
        failed = false
        value = try {
            withTimeout(30_000) { Repo.blob(pagePath(chapterId, index)) }?.let {
                withContext(Dispatchers.Default) { Images.decode(it, maxPixels)?.asImageBitmap() }
            }
        } catch (e: TimeoutCancellationException) {
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
        failed = value == null
    }
    Box(modifier, Alignment.Center) {
        val bmp = image
        when {
            bmp != null -> Image(bmp, null, Modifier.fillMaxSize(), contentScale = scale)
            failed -> Icon(
                Icons.Default.Refresh, "إعادة المحاولة",
                Modifier.clickable { retry++ }.padding(24.dp), tint = K7.Gold,
            )
            else -> CircularProgressIndicator(color = K7.Gold)
        }
    }
}

/** معاينة صفحات فصل (حتى المسودة) قبل أن يراها القراء. */
@Composable
fun ChapterPreview(chapter: Chapter, onClose: () -> Unit) {
    var open by remember { mutableStateOf<Int?>(null) }
    Dialog(
        onDismissRequest = { if (open != null) open = null else onClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = K7.Ink) {
            Column {
                val page = open
                K7TopBar(
                    "معاينة الفصل ${chapter.number}",
                    subtitle = "${chapter.pageCount} صفحة · " + if (chapter.published) "منشور" else "مسودة",
                    onBack = { if (open != null) open = null else onClose() },
                    backIcon = Icons.Default.Close, backLabel = "إغلاق",
                )
                if (chapter.pageCount == 0) {
                    K7Notice(Icons.Default.ErrorOutline, "لا توجد صفحات", "احذف الفصل وارفعه من جديد.")
                } else if (page == null) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(110.dp),
                        contentPadding = PaddingValues(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(chapter.pageCount) { i ->
                            Box(
                                Modifier.height(160.dp).background(K7.PanelHigh).clickable { open = i },
                                Alignment.BottomCenter,
                            ) {
                                RemotePage(chapter.id, i, 120_000, Modifier.fillMaxSize(), ContentScale.Crop)
                                Text(
                                    "${i + 1}", color = Color.White,
                                    modifier = Modifier.background(Color(0xAA000000)).padding(horizontal = 8.dp),
                                )
                            }
                        }
                    }
                } else {
                    val pager = rememberPagerState(initialPage = page, pageCount = { chapter.pageCount })
                    HorizontalPager(pager, Modifier.weight(1f)) { i ->
                        RemotePage(chapter.id, i, 12_000_000, Modifier.fillMaxSize(), ContentScale.Fit)
                    }
                    Text(
                        "${pager.currentPage + 1} / ${chapter.pageCount}",
                        Modifier.align(Alignment.CenterHorizontally).padding(10.dp),
                    )
                }
            }
        }
    }
}
