package com.knight7.core

import android.content.Context
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File

fun pagePath(chapterId: String, index: Int) =
    "chapters/$chapterId/pages/" + index.toString().padStart(4, '0')

/** صفحات «الجناح»: مجلد إضافي من 3 صفحات يتبع الفصل. */
const val WING_PAGES = 3

fun wingPath(chapterId: String, index: Int) =
    "chapters/$chapterId/wing/" + index.toString().padStart(4, '0')

fun workPath(workId: String) = "works/$workId/files/main"

fun characterPath(characterId: String) = "characters/$characterId/files/main"

/**
 * قراءة البيانات من Firestore (نفس هيكل الإصدار السابق).
 * الصور المؤقتة في cacheDir، والمنزّلة للقراءة دون إنترنت في filesDir.
 */
object Repo {
    private lateinit var app: Context
    val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()

    fun init(context: Context) {
        app = context.applicationContext
    }

    private fun DocumentSnapshot.toChapter() = Chapter(
        id = id,
        number = getLong("number") ?: 0L,
        title = getString("title") ?: "",
        summary = getString("summary") ?: "",
        authorNote = getString("authorNote") ?: "",
        pageCount = (getLong("pageCount") ?: 0L).toInt(),
        cover = getBlob("cover")?.toBytes(),
        published = getBoolean("published") ?: false,
        wingCount = (getLong("wingCount") ?: 0L).toInt(),
        wingTitle = getString("wingTitle") ?: "",
        volume = (getLong("volume") ?: 1L).toInt().coerceAtLeast(1),
    )

    private fun DocumentSnapshot.toWork() = Work(
        id = id,
        type = getString("type") ?: "other",
        title = getString("title") ?: "",
        description = getString("description") ?: "",
        link = getString("link") ?: "",
        thumb = getBlob("thumb")?.toBytes(),
    )

    private fun <T> listen(query: Query, map: (QuerySnapshot) -> List<T>): Flow<ListState<T>> = callbackFlow {
        val reg = query.addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
            if (err != null) {
                trySend(ListState<T>(loaded = true, error = err.localizedMessage ?: "خطأ في الاتصال", problem = problemOf(app, err)))
            } else if (snap != null) {
                trySend(ListState(map(snap), loaded = true, fromCache = snap.metadata.isFromCache))
            }
        }
        awaitClose { reg.remove() }
    }

    fun chapters(): Flow<ListState<Chapter>> =
        listen(db.collection("chapters").orderBy("number", Query.Direction.DESCENDING)) { s ->
            s.documents.map { it.toChapter() }
        }

    fun works(): Flow<ListState<Work>> =
        listen(db.collection("works").orderBy("createdAt", Query.Direction.DESCENDING)) { s ->
            s.documents.map { it.toWork() }
        }

    private fun DocumentSnapshot.toCharacter() = Character(
        id = id,
        name = getString("name") ?: "",
        nickname = getString("nickname") ?: "",
        role = getString("role") ?: "other",
        faction = getString("faction") ?: "",
        bio = getString("bio") ?: "",
        abilities = getString("abilities") ?: "",
        chapters = (get("chapters") as? List<*>)?.mapNotNull { (it as? Number)?.toLong() } ?: emptyList(),
        thumb = getBlob("thumb")?.toBytes(),
    )

    /** مرتبة حسب أول ظهور ثم الاسم. */
    fun characters(): Flow<ListState<Character>> =
        listen(db.collection("characters")) { s ->
            s.documents.map { it.toCharacter() }
                .sortedWith(compareBy<Character> { it.firstChapter ?: Long.MAX_VALUE }.thenBy { it.name })
        }

    suspend fun chapter(id: String): Chapter {
        val d = db.collection("chapters").document(id).get().await()
        if (!d.exists()) error("الفصل غير موجود")
        return d.toChapter()
    }

    private fun fileName(path: String) = path.replace('/', '_') + ".bin"
    fun savedDir() = File(app.filesDir, "blobs")
    fun cacheDir() = File(app.cacheDir, "blobs")

    private fun writeAtomic(f: File, bytes: ByteArray) {
        f.parentFile?.mkdirs()
        val tmp = File.createTempFile("blob", ".tmp", f.parentFile)
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(f)) {
            tmp.delete()
            if (!f.exists()) error("تعذر حفظ الملف على الجهاز")
        }
    }

    /** يقرأ حقل data من مستند. permanent = حفظ دائم (تنزيل). */
    suspend fun blob(path: String, permanent: Boolean = false): ByteArray? = withContext(Dispatchers.IO) {
        val saved = File(savedDir(), fileName(path))
        if (saved.exists()) return@withContext saved.readBytes()
        val cached = File(cacheDir(), fileName(path))
        val local = if (cached.exists()) cached.readBytes() else null
        val bytes = local ?: db.document(path).get().await().getBlob("data")?.toBytes()
            ?: return@withContext null
        if (permanent) {
            writeAtomic(saved, bytes)
            cached.delete()
        } else if (local == null) {
            try {
                writeAtomic(cached, bytes)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // فشل التخزين المؤقت لا يمنع عرض الصفحة
            }
        }
        bytes
    }

    /** لملفات قد يغيّرها المؤلف: من الخادم، ومن ذاكرة Firestore عند انقطاع الشبكة. */
    suspend fun fresh(path: String): ByteArray? =
        db.document(path).get().await().getBlob("data")?.toBytes()

    /** يحذف نسخة محلية تالفة حتى تُجلب من جديد. */
    fun dropLocal(path: String) {
        File(savedDir(), fileName(path)).delete()
        File(cacheDir(), fileName(path)).delete()
    }

    /** تشخيص خطأ دون حاجة المستدعي إلى Context. */
    fun problem(error: Throwable): Problem = problemOf(app, error)

    fun deleteLocalChapter(id: String) {
        listOf(savedDir(), cacheDir()).forEach { dir ->
            dir.listFiles()?.filter { it.name.startsWith("chapters_${id}_") }?.forEach { it.delete() }
        }
    }

    private fun DocumentSnapshot.toNext(): NextRelease? {
        if (!exists()) return null
        val at = getTimestamp("releaseAt")?.toDate()?.time ?: return null
        return NextRelease(
            number = getLong("number") ?: 0L,
            title = getString("title") ?: "",
            note = getString("note") ?: "",
            releaseAt = at,
            monthly = getBoolean("monthly") ?: false,
            announce = getBoolean("announce") ?: false,
            teaser = getBlob("teaser")?.toBytes(),
        )
    }

    fun nextRelease(): Flow<NextRelease?> = callbackFlow {
        val reg = db.collection("meta").document("next").addSnapshotListener { snap, _ ->
            if (snap != null) trySend(snap.toNext())
        }
        awaitClose { reg.remove() }
    }

    suspend fun nextReleaseFromServer(): NextRelease? = try {
        db.collection("meta").document("next").get(Source.SERVER).await().toNext()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    suspend fun latestMeta(): LatestMeta? = try {
        val d = db.collection("meta").document("latest").get(Source.SERVER).await()
        if (d.exists()) LatestMeta(d.getLong("number") ?: 0L, d.getString("title") ?: "") else null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}
