package com.knight7.admin

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.knight7.core.AUTHOR_ACCOUNTS
import com.knight7.core.K7
import com.knight7.core.accountAvatars
import com.knight7.core.rememberThumb

/** صور حسابات المؤلف كما تظهر للقراء في قسم «تابع المؤلف». */
@Composable
fun AuthorAvatarsTab() {
    val ctx = LocalContext.current
    val photos by remember { accountAvatars() }.collectAsState(emptyMap())
    val job by AdminRepo.job.collectAsState()
    var target by rememberSaveable { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null && target.isNotEmpty()) AdminRepo.saveAvatar(ctx, target, uri)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("صور الحسابات", style = MaterialTheme.typography.titleLarge, color = K7.Gold)
        Text(
            "تظهر داخل الدوائر في تطبيق القراء مع شارة المنصة. تُقص مربعاً من المنتصف.",
            style = MaterialTheme.typography.bodySmall, color = K7.Muted,
        )
        AUTHOR_ACCOUNTS.forEach { (key, name) ->
            val bytes = photos[key]
            val image = if (bytes != null) rememberThumb("avatar-$key-${bytes.contentHashCode()}", bytes) else null
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(K7.PanelHigh), contentAlignment = Alignment.Center) {
                    if (image != null) Image(image, name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else Text(name.take(1), style = MaterialTheme.typography.titleLarge, color = K7.Muted)
                }
                Text(name, Modifier.weight(1f).padding(horizontal = 12.dp))
                if (bytes != null) {
                    TextButton(enabled = !job.busy, onClick = { AdminRepo.deleteAvatar(key) }) { Text("حذف") }
                }
                OutlinedButton(enabled = !job.busy, onClick = { target = key; picker.launch("image/*") }) {
                    Text(if (bytes == null) "اختيار" else "تغيير")
                }
            }
        }
    }
}
