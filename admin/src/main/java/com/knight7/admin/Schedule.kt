package com.knight7.admin

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.knight7.core.K7
import com.knight7.core.ListState
import com.knight7.core.Repo
import com.knight7.core.formatRelease
import com.knight7.core.rememberThumb
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

private fun pickDateTime(ctx: Context, initial: Long, onPick: (Long) -> Unit) {
    val start = Instant.ofEpochMilli(initial).atZone(ZoneId.systemDefault())
    DatePickerDialog(ctx, { _, year, month, day ->
        TimePickerDialog(ctx, { _, hour, minute ->
            val picked = ZonedDateTime.of(year, month + 1, day, hour, minute, 0, 0, ZoneId.systemDefault())
            onPick(picked.toInstant().toEpochMilli())
        }, start.hour, start.minute, true).show()
    }, start.year, start.monthValue - 1, start.dayOfMonth).show()
}

private fun inOneMonth(): Long = ZonedDateTime.now().plusMonths(1).withSecond(0).toInstant().toEpochMilli()

/** موعد الفصل القادم وإعلانه. */
@Composable
fun ScheduleTab() {
    val ctx = LocalContext.current
    val job by AdminRepo.job.collectAsState()
    val current by remember { Repo.nextRelease() }.collectAsState(null)
    val chapters by remember { Repo.chapters() }.collectAsState(ListState())
    val suggested = (chapters.list.filter { it.published }.maxOfOrNull { it.number } ?: 0L) + 1

    var number by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var releaseAt by remember { mutableStateOf(inOneMonth()) }
    var monthly by remember { mutableStateOf(true) }
    var uri by remember { mutableStateOf<Uri?>(null) }

    LaunchedEffect(current?.number, current?.releaseAt, chapters.loaded) {
        val c = current
        if (c != null) {
            number = c.number.toString()
            title = c.title
            note = c.note
            releaseAt = c.releaseAt
            monthly = c.monthly
            uri = null
        } else if (chapters.loaded && number.isBlank()) {
            number = suggested.toString()
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { if (it != null) uri = it }
    val picked = rememberPreview(uri, 500)
    val saved = rememberThumb("next_${current?.number}_${current?.teaser?.size ?: 0}", current?.teaser)
    val num = number.toLongOrNull()
    val future = releaseAt > System.currentTimeMillis()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            current?.let { "المعلن الآن: الفصل ${it.number} — ${formatRelease(it.releaseAt)}" } ?: "لا يوجد إعلان حالياً",
            color = K7.Gold
        )
        OutlinedTextField(
            number, { number = it.filter { ch -> ch.isDigit() } }, label = { Text("رقم الفصل القادم") },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            title, { title = it }, label = { Text("العنوان (اختياري)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            note, { note = it }, label = { Text("نص الإعلان / التشويق") }, minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(onClick = { pickDateTime(ctx, releaseAt) { releaseAt = it } }) { Text("تحديد الموعد") }
        Text(formatRelease(releaseAt))
        TextButton(onClick = { releaseAt = inOneMonth() }) { Text("بعد شهر من الآن") }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("تكرار شهري تلقائي بعد كل نشر", Modifier.weight(1f))
            Switch(checked = monthly, onCheckedChange = { monthly = it })
        }
        OutlinedButton(onClick = { picker.launch("image/*") }) { Text("صورة تشويقية (اختياري)") }
        (picked ?: saved)?.let { Image(it, null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth) }
        if (!future) Text("اختر موعداً في المستقبل", color = K7.Crimson)
        Button(
            enabled = !job.busy && num != null && future,
            onClick = {
                AdminRepo.saveSchedule(
                    ctx, num!!, title.trim(), note.trim(), releaseAt, monthly, uri,
                    current?.takeIf { it.number == num }?.teaser,
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("نشر الإعلان والعداد") }
        if (current != null) {
            TextButton(enabled = !job.busy, onClick = { AdminRepo.cancelSchedule() }) { Text("إلغاء الإعلان") }
        }
    }
}
