package com.knight7.admin

import com.knight7.core.K7Notice
import androidx.compose.runtime.mutableIntStateOf
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.knight7.core.CHARACTER_ROLES
import com.knight7.core.Character
import com.knight7.core.K7
import com.knight7.core.ListState
import com.knight7.core.Repo
import com.knight7.core.Thumb
import com.knight7.core.parseChapterList

@Composable
fun CharactersAdmin() {
    var retry by remember { mutableIntStateOf(0) }
    val st by remember(retry) { Repo.characters() }.collectAsState(ListState())
    val job by AdminRepo.job.collectAsState()
    var editing by remember { mutableStateOf<Character?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Character?>(null) }
    val close = { adding = false; editing = null }

    if (adding || editing != null) {
        BackHandler(onBack = close)
        CharacterEditor(editing, close)
        return
    }

    LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Button(onClick = { adding = true }, enabled = !job.busy, modifier = Modifier.fillMaxWidth()) {
                Text("إضافة شخصية")
            }
        }
        st.problem?.let { p ->
            item {
                K7Notice(
                    p.icon, p.title, p.body, accent = MaterialTheme.colorScheme.error,
                    action = "إعادة المحاولة", onAction = { retry++ },
                )
            }
        }
        items(st.list, key = { it.id }) { c ->
            Card(
                onClick = { editing = c }, enabled = !job.busy,
                colors = CardDefaults.cardColors(containerColor = K7.Panel)
            ) {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Thumb(
                        "p_" + c.id + "_" + (c.thumb?.size ?: 0), c.thumb,
                        Modifier.size(52.dp, 68.dp).clip(MaterialTheme.shapes.small)
                    )
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(c.name)
                        Text(
                            c.firstChapter?.let { "أول ظهور: الفصل $it" } ?: "بلا فصول",
                            style = MaterialTheme.typography.labelSmall, color = K7.Muted
                        )
                    }
                    IconButton(onClick = { deleting = c }, enabled = !job.busy) {
                        Icon(Icons.Default.Delete, "حذف")
                    }
                }
            }
        }
    }

    deleting?.let { c ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("حذف \"${c.name}\"؟") },
            confirmButton = {
                TextButton(onClick = { AdminRepo.deleteCharacter(c); deleting = null }) { Text("حذف") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun CharacterEditor(old: Character?, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val job by AdminRepo.job.collectAsState()
    var name by remember { mutableStateOf(old?.name ?: "") }
    var nickname by remember { mutableStateOf(old?.nickname ?: "") }
    var role by remember { mutableStateOf(old?.role ?: "hero") }
    var faction by remember { mutableStateOf(old?.faction ?: "") }
    var bio by remember { mutableStateOf(old?.bio ?: "") }
    var abilities by remember { mutableStateOf(old?.abilities ?: "") }
    var chapters by remember { mutableStateOf(old?.chapters?.joinToString(", ") ?: "") }
    var uri by remember { mutableStateOf<Uri?>(null) }
    val startSeq = remember { job.successSeq }

    LaunchedEffect(job.successSeq) { if (job.successSeq > startSeq) onClose() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { if (it != null) uri = it }
    val preview = rememberPreview(uri, 500)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Field("الاسم", name) { name = it }
        Field("اللقب", nickname) { nickname = it }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(CHARACTER_ROLES) { (k, l) ->
                FilterChip(selected = role == k, onClick = { role = k }, label = { Text(l) })
            }
        }
        Field("المملكة / الفريق", faction) { faction = it }
        Field("نبذة", bio, lines = 3) { bio = it }
        Field("القدرات", abilities, lines = 2) { abilities = it }
        Field("فصول الظهور (مثال: 1, 3-5)", chapters) { chapters = it }
        OutlinedButton(onClick = { picker.launch("image/*") }) {
            Text(if (old == null && uri == null) "اختيار الصورة" else "تغيير الصورة")
        }
        preview?.let { Image(it, null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth) }
        Button(
            enabled = !job.busy && name.isNotBlank() && (old != null || uri != null),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                AdminRepo.saveCharacter(
                    ctx, old?.id,
                    mapOf(
                        "name" to name.trim(),
                        "nickname" to nickname.trim(),
                        "role" to role,
                        "faction" to faction.trim(),
                        "bio" to bio.trim(),
                        "abilities" to abilities.trim(),
                        "chapters" to parseChapterList(chapters),
                    ),
                    uri,
                )
            }
        ) { Text("حفظ") }
        TextButton(onClick = onClose) { Text("إلغاء") }
    }
}

@Composable
private fun Field(label: String, value: String, lines: Int = 1, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, label = { Text(label) }, singleLine = lines == 1, minLines = lines,
        modifier = Modifier.fillMaxWidth()
    )
}
