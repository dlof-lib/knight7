package com.knight7.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

fun pagePath(chapterId: String, index: Int) = "chapters/$chapterId/pages/${"%04d".format(index)}"

/**
 * كل البيانات داخل Firestore (الخطة المجانية Spark): الصور تُخزَّن كـ Blob (بايتات JPEG)
 * بدل Firebase Storage الذي يتطلب خطة مدفوعة.
 *
 * chapters/{id}                 : number, title, summary, pageCount, cover(Blob مصغر), published, createdAt
 * chapters/{id}/pages/{0000}    : index, data(Blob JPEG)
 * works/{id}                    : type, title, description, link, thumb(Blob), createdAt
 * works/{id}/files/main         : data(Blob JPEG)
 * meta/latest                   : number, title  (للإشعارات: قراءة واحدة خفيفة)
 */
object Repo {
    private lateinit var app: Context
    private val db get() = FirebaseFirestore.getInstance()
    private val auth get() = FirebaseAuth.getInstance()
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    val upload = MutableStateFlow(UploadState())

    fun init(context: Context) {
        app = context.applicationContext
    }

    // ---------------- Auth ----------------
    val user: FirebaseUser? get() = auth.currentUser

    fun isAdmin(u: FirebaseUser?): Boolean =
        u != null && (Config.ADMIN_UID.isBlank() || u.uid == Config.ADMIN_UID)

    fun authFlow(): Flow<FirebaseUser?> = callbackFlow {
        val l = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
        auth.addAuthStateListener(l)
        awaitClose { auth.removeAuthStateListener(l) }
    }

    suspend fun signIn(email: String, password: String) {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    fun signOut() = auth.signOut()

    // ---------------- Reading ----------------
    private fun DocumentSnapshot.toChapter() = Chapter(
        id = id,
        number = getLong("number") ?: 0L,
        title = getString("title") ?: "",
        summary = getString("summary") ?: "",
        pageCount = (getLong("pageCount") ?: 0L).toInt(),
        cover = getBlob("cover")?.toBytes(),
        published = getBoolean("published") ?: false,
    )

    private fun DocumentSnapshot.toWork() = Work(
        id = id,
        type = getString("type") ?: "other",
        title = getString("title") ?: "",
        description = getString("description") ?: "",
        link = getString("link") ?: "",
        thumb = getBlob("thumb")?.toBytes(),
    )

    fun chapters(): Flow<ListState<Chapter>> = callbackFlow {
        val reg = db.collection("chapters")
            .orderBy("number", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(ListState(loaded = true, error = err.localizedMessage ?: "خطأ في الاتصال"))
                } else if (snap != null) {
                    trySend(ListState(snap.documents.map { it.toChapter() }, loaded = true))
                }
            }
        awaitClose { reg.remove() }
    }

    fun works(): Flow<ListState<Work>> = callbackFlow {
        val reg = db.collection("works")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    trySend(ListState(loaded = true, error = err.localizedMessage ?: "خطأ في الاتصال"))
                } else if (snap != null) {
                    trySend(ListState(snap.documents.map { it.toWork() }, loaded = true))
                }
            }
        awaitClose { reg.remove() }
    }

    suspend fun chapter(id: String): Chapter {
        val d = db.collection("chapters").document(id).get().await()
        if (!d.exists()) error("الفصل غير موجود")
        return d.toChapter()
    }

    /** يقرأ حقل data من مستند، مع تخزين دائم على القرص حتى لا تُحسب القراءة مرتين. */
    suspend fun blob(path: String): ByteArray? = withContext(Dispatchers.IO) {
        val f = File(app.filesDir, "blobs/" + path.replace('/', '_') + ".bin")
        if (f.exists()) return@withContext f.readBytes()
        val d = db.document(path).get().await()
        val bytes = d.getBlob("data")?.toBytes() ?: return@withContext null
        f.parentFile?.mkdirs()
        f.writeBytes(bytes)
        bytes
    }

    /** آخر فصل منشور (قراءة واحدة) — يستخدمها العامل الدوري للإشعارات. */
    suspend fun latestMeta(): LatestMeta? = try {
        val d = db.collection("meta").document("latest").get(Source.SERVER).await()
        if (d.exists()) LatestMeta(d.getLong("number") ?: 0L, d.getString("title") ?: "") else null
    } catch (e: Exception) {
        null
    }

    fun displayName(ctx: Context, uri: Uri): String {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) return it.getString(0) ?: ""
        }
        return uri.lastPathSegment ?: ""
    }

    // ---------------- Writing (للمدير) ----------------
    fun startChapterUpload(
        ctx: Context, number: Long, title: String, summary: String, uris: List<Uri>,
    ) {
        if (upload.value.busy) return
        val seq = upload.value.successSeq
        appScope.launch {
            upload.value = UploadState(true, "جاري التجهيز…", seq)
            try {
                uploadChapter(ctx.applicationContext, number, title, summary, uris) { i, n ->
                    upload.value = UploadState(true, "رفع الصفحة $i من $n…", seq)
                }
                upload.value = UploadState(false, "تم نشر الفصل $number ✓", seq + 1)
            } catch (e: Exception) {
                upload.value = UploadState(false, "فشل الرفع: ${e.localizedMessage}", seq)
            }
        }
    }

    private suspend fun uploadChapter(
        ctx: Context, number: Long, title: String, summary: String, uris: List<Uri>,
        onProgress: (Int, Int) -> Unit,
    ) {
        val ref = db.collection("chapters").document()
        val cover = withContext(Dispatchers.Default) { ImageUtils.thumb(ctx, uris[0]) }
        // 1) مستند الفصل غير منشور حتى لا يرى القراء فصلاً ناقصاً
        ref.set(
            mapOf(
                "number" to number,
                "title" to title,
                "summary" to summary,
                "pageCount" to uris.size,
                "cover" to Blob.fromBytes(cover),
                "published" to false,
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        // 2) الصفحات واحدة واحدة
        uris.forEachIndexed { i, u ->
            onProgress(i + 1, uris.size)
            val bytes = withContext(Dispatchers.Default) { ImageUtils.compress(ctx, u) }
            ref.collection("pages").document("%04d".format(i))
                .set(mapOf("index" to i, "data" to Blob.fromBytes(bytes))).await()
        }
        // 3) النشر + تحديث مؤشر آخر فصل (للإشعارات)
        ref.update("published", true).await()
        db.collection("meta").document("latest")
            .set(
                mapOf(
                    "number" to number,
                    "title" to title,
                    "chapterId" to ref.id,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
    }

    fun startWorkUpload(
        ctx: Context, type: String, title: String, description: String, link: String, uri: Uri,
    ) {
        if (upload.value.busy) return
        val seq = upload.value.successSeq
        appScope.launch {
            upload.value = UploadState(true, "جاري رفع العمل…", seq)
            try {
                val c = ctx.applicationContext
                val ref = db.collection("works").document()
                val thumb = withContext(Dispatchers.Default) { ImageUtils.thumb(c, uri) }
                val main = withContext(Dispatchers.Default) { ImageUtils.compress(c, uri) }
                ref.collection("files").document("main")
                    .set(mapOf("data" to Blob.fromBytes(main))).await()
                ref.set(
                    mapOf(
                        "type" to type,
                        "title" to title,
                        "description" to description,
                        "link" to link,
                        "thumb" to Blob.fromBytes(thumb),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
                upload.value = UploadState(false, "تم رفع العمل ✓", seq + 1)
            } catch (e: Exception) {
                upload.value = UploadState(false, "فشل الرفع: ${e.localizedMessage}", seq)
            }
        }
    }

    fun deleteChapter(c: Chapter) {
        val seq = upload.value.successSeq
        appScope.launch {
            upload.value = UploadState(true, "جاري حذف الفصل ${c.number}…", seq)
            try {
                val ref = db.collection("chapters").document(c.id)
                ref.update("published", false).await()
                for (i in 0 until c.pageCount) {
                    ref.collection("pages").document("%04d".format(i)).delete().await()
                }
                ref.delete().await()
                File(app.filesDir, "blobs").listFiles()
                    ?.filter { it.name.startsWith("chapters_${c.id}_") }
                    ?.forEach { it.delete() }
                upload.value = UploadState(false, "تم حذف الفصل ${c.number}", seq)
            } catch (e: Exception) {
                upload.value = UploadState(false, "فشل الحذف: ${e.localizedMessage}", seq)
            }
        }
    }

    fun deleteWork(w: Work) {
        val seq = upload.value.successSeq
        appScope.launch {
            upload.value = UploadState(true, "جاري حذف العمل…", seq)
            try {
                val ref = db.collection("works").document(w.id)
                ref.collection("files").document("main").delete().await()
                ref.delete().await()
                upload.value = UploadState(false, "تم حذف العمل", seq)
            } catch (e: Exception) {
                upload.value = UploadState(false, "فشل الحذف: ${e.localizedMessage}", seq)
            }
        }
    }
}
