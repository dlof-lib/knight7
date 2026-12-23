package com.knight7.app

import com.knight7.core.K7TopBar
import com.knight7.core.K7SearchBar
import com.knight7.core.K7TopAction
import androidx.compose.material.icons.filled.Search
import com.knight7.core.K7Notice
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import com.knight7.core.Problem
import com.knight7.core.K7Problem
import com.knight7.core.K7Pending
import androidx.compose.runtime.mutableIntStateOf
import com.knight7.core.GridSkeleton
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.knight7.core.CHARACTER_ROLES
import com.knight7.core.Character
import com.knight7.core.EmptyState
import com.knight7.core.Images
import com.knight7.core.K7
import com.knight7.core.ListState
import com.knight7.core.Repo
import com.knight7.core.Thumb
import com.knight7.core.characterPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** مقفلة = أول ظهور لها بعد ما وصل إليه القارئ. */
private fun locked(c: Character, reached: Long, guard: Boolean): Boolean {
    val first = c.firstChapter ?: return false
    return guard && first > reached
}

@Composable
fun CharactersTab(onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    var retry by remember { mutableIntStateOf(0) }
    val st by remember(retry) { Repo.characters() }.collectAsState(ListState())
    val chapters by remember { Repo.chapters() }.collectAsState(ListState())
    var role by rememberSaveable { mutableStateOf("all") }
    var query by rememberSaveable { mutableStateOf("") }
    var selected by remember { mutableStateOf<Character?>(null) }
    val reached = Prefs.reached(ctx)
    val guard = Prefs.spoilerGuard(ctx)
    val list = st.list.filter {
        (role == "all" || it.role == role) &&
            (query.isBlank() || (!locked(it, reached, guard) &&
                (it.name.contains(query.trim(), true) || it.nickname.contains(query.trim(), true))))
    }

    var searching by rememberSaveable { mutableStateOf(false) }
    var codex by remember { mutableStateOf(false) }
    if (codex) CodexDialog(null) { codex = false }
    Prefs.awardsVersion
    val found = Awards.found(ctx, st.list)

    Column(Modifier.fillMaxSize()) {
        if (searching) {
            K7SearchBar(query, { query = it }, "الاسم أو اللقب", { searching = false; query = "" }, banner = true)
        } else {
            K7TopBar(
                "الشخصيات", logo = true, banner = true,
                subtitle = if (st.list.isEmpty()) null else "العدد: ${st.list.size} · الأسرار المكتشفة: ${found.size}",
            ) {
                K7TopAction(Icons.Default.Bolt, "موسوعة الجوي", { codex = true })
                K7TopAction(Icons.Default.Search, "بحث", { searching = true })
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(listOf("all" to "الكل") + CHARACTER_ROLES) { (k, l) ->
                FilterChip(selected = role == k, onClick = { role = k }, label = { Text(l) })
            }
        }
        when {
            !st.loaded || (st.list.isEmpty() && st.fromCache && st.error == null) ->
                K7Pending({ retry++ }, retryKey = "characters") { GridSkeleton() }
            st.error != null ->
                K7Problem(st.problem ?: Problem.UNKNOWN, onRetry = { retry++ }, retryKey = "characters")
            list.isEmpty() -> EmptyState(Icons.Default.Groups, "لا توجد شخصيات هنا بعد")
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(list, key = { it.id }) { c ->
                    val hidden = locked(c, reached, guard)
                    CharacterCard(c, hidden, secret = c.id !in found) { if (!hidden) selected = c }
                }
            }
        }
    }

    selected?.let { c ->
        val published = chapters.list.filter { it.published }
        CharacterDialog(
            c, all = st.list,
            chapterNumbers = c.chapters.filter { n -> !guard || n <= reached },
            onChapter = { n ->
                published.firstOrNull { it.number == n }?.let { selected = null; onOpen(it.id) }
            },
            onClose = { selected = null },
        )
    }
}

@Composable
private fun CharacterCard(c: Character, hidden: Boolean, secret: Boolean = false, onClick: () -> Unit) {
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = K7.Panel)) {
        if (hidden) {
            Column(
                Modifier.fillMaxWidth().aspectRatio(0.75f),
                Arrangement.Center, Alignment.CenterHorizontally
            ) { Icon(Icons.Default.Lock, null, tint = K7.Muted) }
        } else {
            Thumb("p_" + c.id + "_" + (c.thumb?.size ?: 0), c.thumb, Modifier.fillMaxWidth().aspectRatio(0.75f))
        }
        Column(Modifier.padding(10.dp)) {
            Text(
                if (hidden) "؟؟؟" else c.name, style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                if (hidden) "تظهر في الفصل ${c.firstChapter}" else if (secret) "✦ سر لم يُكتشف" else c.nickname,
                style = MaterialTheme.typography.labelSmall, color = K7.Gold,
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** شخصيات فصل معيّن (تُفتح من القارئ). */
@Composable
fun ChapterCast(number: Long, onClose: () -> Unit) {
    var retry by remember { mutableIntStateOf(0) }
    val st by remember(retry) { Repo.characters() }.collectAsState(ListState())
    var selected by remember { mutableStateOf<Character?>(null) }
    val cast = st.list.filter { number in it.chapters }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = K7.Ink) {
            Column {
                K7TopBar(
                    "شخصيات الفصل $number", onBack = onClose,
                    backIcon = Icons.Default.Close, backLabel = "إغلاق",
                )
                if (!st.loaded || (st.list.isEmpty() && st.fromCache && st.error == null)) {
                    K7Pending({ retry++ }, retryKey = "cast") { GridSkeleton() }
                } else if (st.error != null) {
                    K7Problem(st.problem ?: Problem.UNKNOWN, onRetry = { retry++ }, retryKey = "cast")
                } else if (cast.isEmpty()) {
                    EmptyState(Icons.Default.Groups, "لم تُضَف شخصيات لهذا الفصل بعد")
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(150.dp),
                        contentPadding = PaddingValues(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(cast, key = { it.id }) { c -> CharacterCard(c, false) { selected = c } }
                    }
                }
            }
        }
    }
    selected?.let { c ->
        CharacterDialog(c, all = st.list, chapterNumbers = emptyList(), onChapter = {}, onClose = { selected = null })
    }
}

@Composable
private fun CharacterDialog(
    c: Character, all: List<Character>, chapterNumbers: List<Long>,
    onChapter: (Long) -> Unit, onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    LaunchedEffect(c.id) { Awards.discover(ctx, c, all) }
    var retry by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf<Problem?>(null) }
    val img by produceState<ImageBitmap?>(null, c.id, retry) {
        failed = null
        value = try {
            withTimeout(30_000) { Repo.fresh(characterPath(c.id)) }?.let {
                withContext(Dispatchers.Default) { Images.decode(it)?.asImageBitmap() }
            }
        } catch (e: TimeoutCancellationException) {
            failed = Repo.problem(e)
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed = Repo.problem(e)
            null
        }
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = K7.Ink) {
            Column {
            K7TopBar(c.name, onBack = onClose, backIcon = Icons.Default.Close, backLabel = "إغلاق")
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val i = img
                if (i != null) {
                    Image(i, null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                } else {
                    Thumb("p_" + c.id + "_" + (c.thumb?.size ?: 0), c.thumb, Modifier.fillMaxWidth().height(300.dp))
                }
                failed?.let {
                    K7Notice(
                        it.icon, it.title, "تعرض نسخة مصغرة مؤقتاً.",
                        action = "إعادة المحاولة", onAction = { retry++ },
                    )
                }
                Text(c.name, style = MaterialTheme.typography.headlineLarge, color = K7.Crimson)
                if (c.nickname.isNotBlank()) Text(c.nickname, color = K7.Gold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CHARACTER_ROLES.firstOrNull { it.first == c.role }?.let { r ->
                        AssistChip(onClick = {}, label = { Text(r.second) })
                    }
                    if (c.faction.isNotBlank()) AssistChip(onClick = {}, label = { Text(c.faction) })
                }
                Section("نبذة", c.bio)
                Section("القدرات", c.abilities)
                if (chapterNumbers.isNotEmpty()) {
                    Text("ظهرت في", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(chapterNumbers) { n ->
                            AssistChip(onClick = { onChapter(n) }, label = { Text("الفصل $n") })
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun Section(title: String, body: String) {
    if (body.isBlank()) return
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text(body)
}
