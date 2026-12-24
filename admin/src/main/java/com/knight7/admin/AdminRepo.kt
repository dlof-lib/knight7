package com.knight7.admin

import android.os.SystemClock
import com.knight7.core.K7Net
import com.knight7.core.Problem
import kotlinx.coroutines.delay
import android.content.Context
import android.net.Uri
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.Blob
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Source
import com.knight7.core.Chapter
import com.knight7.core.Character
import com.knight7.core.avatarPath
import com.knight7.core.characterPath
import com.knight7.core.nextMonthly
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.ZoneId
import java.util.Date
import com.knight7.core.Repo
import com.knight7.core.Work
import com.knight7.core.pagePath
import com.knight7.core.wingPath
import com.knight7.core.WING_PAGES
import com.knight7.core.workPath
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

object Config {
    // ضع هنا UID حسابك (Firebase Console > Authentication) — نفس القيمة في firestore.rules.
    // إن تُرك فارغاً فأي حساب مسجّل يرى الواجهة (الحماية الفعلية من قواعد Firestore).
    const val ADMIN_UID = ""
}

data class Job(
    val busy: Boolean = false,
    val message: String = "",
    val failed: Boolean = false,
    val progress: Float? = null,
    val successSeq: Int = 0,
    val problem: Problem? = null,
    val stalled: Boolean = false,
)

/** دون أي تقدم لهذه المدة نعتبر الاتصال بطيئاً. */
private const val STALL_MS = 25_000L

object AdminRepo {
    private val auth get() = FirebaseAuth.getInstance()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    val job = MutableStateFlow(Job())

    // ---------------- الحساب ----------------
    val user: FirebaseUser? get() = auth.currentUser

    fun isAdmin(u: FirebaseUser): Boolean = Config.ADMIN_UID.isBlank() || u.uid == Config.ADMIN_UID

    fun authFlow(): Flow<FirebaseUser?> = callbackFlow {
        val l = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
        auth.addAuthStateListener(l)
        awaitClose { auth.removeAuthStateListener(l) }
    }

    suspend fun signIn(email: String, password: String) {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    fun signOut() = auth.signOut()

    // ---------------- العمليات ----------------
    private var again: (() -> Unit)? = null
    private var running: kotlinx.coroutines.Job? = null
    private var lastBeat = 0L

    private fun run(start: String, done: String, block: suspend () -> Unit) {
        if (job.value.busy) return
        val seq = job.value.successSeq
        again = { run(start, done, block) }
        // الكتابة دون شبكة تنتظر بلا نهاية، فنتوقف من البداية
        if (!K7Net.online) {
            job.value = Job(
                message = "لم تبدأ العملية. اتصل بالإنترنت ثم أعد المحاولة.",
                failed = true, problem = Problem.OFFLINE, successSeq = seq,
            )
            return
        }
        job.value = Job(busy = true, message = start, successSeq = seq)
        lastBeat = SystemClock.elapsedRealtime()
        running = scope.launch {
            val watch = launch {
                while (true) {
                    delay(5_000)
                    if (SystemClock.elapsedRealtime() - lastBeat > STALL_MS) {
                        job.value = job.value.copy(stalled = true)
                    }
                }
            }
            try {
                block()
                again = null
                job.value = Job(message = done, successSeq = seq + 1)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val problem = Repo.problem(e)
                // رسائلنا العربية (error) أوضح من الرسالة العامة، ونصوص القارئ لا تناسب المؤلف
                val detail = when {
                    e is IllegalStateException -> e.message ?: problem.body
                    problem == Problem.OFFLINE || problem == Problem.SLOW || problem == Problem.SERVER ->
                        "تحقق من الشبكة ثم اضغط إعادة المحاولة."
                    problem == Problem.DENIED -> "تأكد من أنك دخلت بحساب المدير ومن قواعد Firestore."
                    problem == Problem.UNKNOWN -> e.localizedMessage ?: problem.body
                    else -> problem.body
                }
                job.value = Job(message = detail, failed = true, problem = problem, successSeq = seq)
            } finally {
                watch.cancel()
            }
        }
    }

    fun retry() {
        again?.invoke()
    }

    fun stop() {
        if (!job.value.busy) return
        running?.cancel()
        job.value = Job(
            message = "أوقفت العملية. قد تكتمل بعض الخطوات عند عودة الاتصال.",
            failed = true, successSeq = job.value.successSeq,
        )
    }

    fun dismiss() {
        if (job.value.busy) return
        again = null
        job.value = Job(successSeq = job.value.successSeq)
    }

    private fun progress(message: String, p: Float) {
        lastBeat = SystemClock.elapsedRealtime()
        job.value = job.value.copy(message = message, progress = p, stalled = false)
    }

    /** يجعل meta/latest يشير دائماً إلى أحدث فصل منشور (للإشعارات). */
    private suspend fun refreshLatest() {
        val latest = Repo.db.collection("chapters").get(Source.SERVER).await().documents
            .filter { it.getBoolean("published") == true }
            .maxByOrNull { it.getLong("number") ?: 0L }
        val ref = Repo.db.collection("meta").document("latest")
        if (latest == null) {
            ref.delete().await()
        } else {
            ref.set(
                mapOf(
                    "number" to (latest.getLong("number") ?: 0L),
                    "title" to (latest.getString("title") ?: ""),
                    "chapterId" to latest.id,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
    }

    /** بعد نشر الفصل المعلن: الموعد الشهري التالي، أو حذف العداد. */
    private suspend fun advanceSchedule(published: Long) {
        try {
            val ref = Repo.db.collection("meta").document("next")
            val d = ref.get(Source.SERVER).await()
            if (!d.exists() || (d.getLong("number") ?: 0L) > published) return
            val at = d.getTimestamp("releaseAt")?.toDate()?.time
            if (d.getBoolean("monthly") != true || at == null) {
                ref.delete().await()
                return
            }
            val day = (d.getLong("day") ?: 1L).toInt()
            ref.set(
                mapOf(
                    "number" to published + 1,
                    "title" to "",
                    "note" to "",
                    "releaseAt" to Timestamp(Date(nextMonthly(at, day))),
                    "day" to day,
                    "monthly" to true,
                    "announce" to false,
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // الفصل نُشر؛ يمكن ضبط الموعد يدوياً من تبويب الإعلان
        }
    }

    fun saveSchedule(
        ctx: Context, number: Long, title: String, note: String, releaseAt: Long,
        monthly: Boolean, teaser: Uri?, keepTeaser: ByteArray?,
    ) {
        val c = ctx.applicationContext
        run("جاري نشر الإعلان…", "تم نشر الإعلان والعداد ✓") {
            val data = mutableMapOf<String, Any>(
                "number" to number,
                "title" to title,
                "note" to note,
                "releaseAt" to Timestamp(Date(releaseAt)),
                "day" to Instant.ofEpochMilli(releaseAt).atZone(ZoneId.systemDefault()).dayOfMonth,
                "monthly" to monthly,
                "announce" to true,
            )
            val image = if (teaser != null) {
                withContext(Dispatchers.Default) { Encoder.banner(c, teaser) }
            } else keepTeaser
            if (image != null) data["teaser"] = Blob.fromBytes(image)
            Repo.db.collection("meta").document("next").set(data).await()
        }
    }

    fun cancelSchedule() = run("جاري الإلغاء…", "أُلغي الإعلان") {
        Repo.db.collection("meta").document("next").delete().await()
    }

    fun uploadChapter(
        ctx: Context, number: Long, title: String, summary: String, uris: List<Uri>, publish: Boolean,
        authorNote: String = "", volume: Int = 1,
    ) {
        val c = ctx.applicationContext
        val ref = Repo.db.collection("chapters").document()
        run("جاري التجهيز…", if (publish) "تم نشر الفصل $number ✓" else "حُفظ الفصل $number كمسودة ✓") {
            val cover = withContext(Dispatchers.Default) { Encoder.thumb(c, uris[0]) }
            // مستند غير منشور أولاً حتى لا يرى القراء فصلاً ناقصاً
            ref.set(
                mapOf(
                    "number" to number,
                    "title" to title,
                    "summary" to summary,
                    "authorNote" to authorNote,
                    "volume" to volume,
                    "pageCount" to uris.size,
                    "cover" to Blob.fromBytes(cover),
                    "published" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            uris.forEachIndexed { i, u ->
                progress("رفع الصفحة ${i + 1} من ${uris.size}…", i.toFloat() / uris.size)
                val bytes = withContext(Dispatchers.Default) { Encoder.page(c, u) }
                Repo.db.document(pagePath(ref.id, i))
                    .set(mapOf("index" to i, "data" to Blob.fromBytes(bytes))).await()
            }
            if (publish) {
                ref.update("published", true).await()
                refreshLatest()
                advanceSchedule(number)
            }
        }
    }

    fun editChapter(ch: Chapter, number: Long, title: String, summary: String, authorNote: String, volume: Int = ch.volume) =
        run("جاري الحفظ…", "تم حفظ التعديلات ✓") {
            Repo.db.collection("chapters").document(ch.id)
                .update(
                    mapOf("number" to number, "title" to title, "summary" to summary, "authorNote" to authorNote, "volume" to volume)
                ).await()
            refreshLatest()
        }

    /** رفع جناح الفصل: 3 صفحات بالضبط. يُحدَّث العدد بعد اكتمال الرفع حتى لا يرى القراء جناحاً ناقصاً. */
    fun uploadWing(ctx: Context, ch: Chapter, uris: List<Uri>, title: String = "") {
        require(uris.size == WING_PAGES) { "الجناح $WING_PAGES صفحات بالضبط" }
        val c = ctx.applicationContext
        run("جاري رفع الجناح…", "تم رفع جناح الفصل ${ch.number} ✓") {
            val ref = Repo.db.collection("chapters").document(ch.id)
            ref.update("wingCount", 0).await()
            uris.forEachIndexed { i, u ->
                progress("رفع صفحة الجناح ${i + 1} من ${uris.size}…", i.toFloat() / uris.size)
                val bytes = withContext(Dispatchers.Default) { Encoder.page(c, u) }
                Repo.db.document(wingPath(ch.id, i))
                    .set(mapOf("index" to i, "data" to Blob.fromBytes(bytes))).await()
            }
            ref.update(mapOf("wingCount" to uris.size, "wingTitle" to title)).await()
        }
    }

    fun removeWing(ch: Chapter) = run("جاري حذف الجناح…", "حُذف جناح الفصل ${ch.number}") {
        Repo.db.collection("chapters").document(ch.id).update(mapOf("wingCount" to 0, "wingTitle" to "")).await()
        for (i in 0 until WING_PAGES) Repo.db.document(wingPath(ch.id, i)).delete().await()
    }

    fun setPublished(ch: Chapter, published: Boolean) =
        run("جاري التحديث…", if (published) "تم النشر ✓" else "أُخفي الفصل عن القراء") {
            if (published) {
                // لا ننشر فصلاً انقطع رفعه
                val pages = Repo.db.collection("chapters").document(ch.id).collection("pages")
                for (i in 0 until ch.pageCount) {
                    progress("فحص الصفحات…", i.toFloat() / ch.pageCount)
                    if (!pages.document(i.toString().padStart(4, '0')).get(Source.SERVER).await().exists()) {
                        error("الصفحة ${i + 1} ناقصة؛ احذف الفصل وارفعه من جديد")
                    }
                }
            }
            Repo.db.collection("chapters").document(ch.id).update("published", published).await()
            refreshLatest()
            if (published) advanceSchedule(ch.number)
        }

    fun deleteChapter(ch: Chapter) = run("جاري حذف الفصل ${ch.number}…", "تم حذف الفصل ${ch.number}") {
        val ref = Repo.db.collection("chapters").document(ch.id)
        // عند إعادة المحاولة قد يكون المستند حُذف
        if (ref.get(Source.SERVER).await().exists()) ref.update("published", false).await()
        for (i in 0 until ch.pageCount) {
            progress("حذف الصفحات…", i.toFloat() / ch.pageCount)
            Repo.db.document(pagePath(ch.id, i)).delete().await()
        }
        for (i in 0 until WING_PAGES) Repo.db.document(wingPath(ch.id, i)).delete().await()
        ref.delete().await()
        refreshLatest()
    }

    fun uploadWork(ctx: Context, type: String, title: String, description: String, link: String, uri: Uri) {
        val c = ctx.applicationContext
        val ref = Repo.db.collection("works").document()
        run("جاري رفع العمل…", "تم رفع العمل ✓") {
            val thumb = withContext(Dispatchers.Default) { Encoder.thumb(c, uri) }
            val main = withContext(Dispatchers.Default) { Encoder.page(c, uri) }
            Repo.db.document(workPath(ref.id)).set(mapOf("data" to Blob.fromBytes(main))).await()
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
        }
    }

    fun deleteWork(w: Work) = run("جاري حذف العمل…", "تم حذف العمل") {
        Repo.db.document(workPath(w.id)).delete().await()
        Repo.db.collection("works").document(w.id).delete().await()
    }

    fun saveAvatar(ctx: Context, key: String, uri: Uri) {
        val c = ctx.applicationContext
        run("جاري رفع الصورة…", "تم تحديث صورة الحساب ✓") {
            val bytes = withContext(Dispatchers.Default) { Encoder.avatar(c, uri) }
            Repo.db.document(avatarPath(key)).set(mapOf("data" to Blob.fromBytes(bytes))).await()
        }
    }

    fun deleteAvatar(key: String) = run("جاري حذف الصورة…", "حُذفت صورة الحساب") {
        Repo.db.document(avatarPath(key)).delete().await()
    }

    fun saveCharacter(ctx: Context, id: String?, fields: Map<String, Any>, image: Uri?) {
        val c = ctx.applicationContext
        val col = Repo.db.collection("characters")
        val ref = if (id == null) col.document() else col.document(id)
        run("جاري حفظ الشخصية…", "تم حفظ الشخصية ✓") {
            val data = fields.toMutableMap()
            if (image != null) {
                data["thumb"] = Blob.fromBytes(withContext(Dispatchers.Default) { Encoder.thumb(c, image) })
                val main = withContext(Dispatchers.Default) { Encoder.page(c, image) }
                Repo.db.document(characterPath(ref.id)).set(mapOf("data" to Blob.fromBytes(main))).await()
            }
            if (id == null) {
                data["createdAt"] = FieldValue.serverTimestamp()
                ref.set(data).await()
            } else {
                ref.update(data).await()
            }
        }
    }

    fun deleteCharacter(ch: Character) = run("جاري حذف الشخصية…", "تم حذف الشخصية") {
        Repo.db.document(characterPath(ch.id)).delete().await()
        Repo.db.collection("characters").document(ch.id).delete().await()
    }
}
