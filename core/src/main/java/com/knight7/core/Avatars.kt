package com.knight7.core

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** حسابات المؤلف التي يمكن رفع صورة لكل منها: المفتاح واسم المنصة. */
val AUTHOR_ACCOUNTS = listOf(
    "telegram" to "Telegram",
    "instagram" to "Instagram",
    "x" to "X",
    "youtube" to "YouTube",
)

fun avatarPath(key: String) = "profiles/$key"

/** صور الحسابات (المجموعة profiles)، وتبقى متاحة دون إنترنت من ذاكرة Firestore. */
fun accountAvatars(): Flow<Map<String, ByteArray>> = callbackFlow {
    val reg = FirebaseFirestore.getInstance().collection("profiles").addSnapshotListener { snap, _ ->
        if (snap != null) {
            trySend(snap.documents.mapNotNull { d -> d.getBlob("data")?.let { d.id to it.toBytes() } }.toMap())
        }
    }
    awaitClose { reg.remove() }
}
