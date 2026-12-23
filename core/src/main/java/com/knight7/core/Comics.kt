package com.knight7.core

import java.util.zip.ZipFile

/** منطق ملفات القصص المصورة المستقل عن أندرويد. */
object Comics {
    private val IMAGE_TYPES = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

    enum class Kind { PDF, ZIP, OTHER }

    /** نحدد النوع من محتوى الملف لا من اسمه، فكثير من ملفات cbr هي في الحقيقة zip والعكس. */
    fun sniff(head: ByteArray): Kind = when {
        head.size >= 4 && String(head, 0, 4, Charsets.ISO_8859_1) == "%PDF" -> Kind.PDF
        head.size >= 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte() -> Kind.ZIP
        else -> Kind.OTHER
    }

    fun isPage(path: String): Boolean {
        val parts = path.replace('\\', '/').split('/')
        val name = parts.last()
        return "__MACOSX" !in parts && !name.startsWith(".") &&
            name.substringAfterLast('.', "").lowercase() in IMAGE_TYPES
    }

    private val CHUNKS = Regex("\\d+|\\D+")

    /** ترتيب طبيعي: صفحة 2 قبل صفحة 10. */
    val naturalOrder = Comparator<String> { a, b ->
        val x = CHUNKS.findAll(a.lowercase()).map { it.value }.toList()
        val y = CHUNKS.findAll(b.lowercase()).map { it.value }.toList()
        for (i in 0 until minOf(x.size, y.size)) {
            val p = x[i]
            val q = y[i]
            val r = if (p[0].isDigit() && q[0].isDigit()) {
                val m = p.trimStart('0')
                val n = q.trimStart('0')
                if (m.length != n.length) m.length - n.length else m.compareTo(n)
            } else p.compareTo(q)
            if (r != 0) return@Comparator r
        }
        x.size - y.size
    }

    private val TAG = Regex("<(?:[\\w-]+:)?(rootfile|item|itemref|img|image)\\b([^>]*)>", RegexOption.IGNORE_CASE)
    private val ATTR = Regex("([\\w:-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')")

    private fun tags(xml: String, name: String): List<Map<String, String>> =
        TAG.findAll(xml).filter { it.groupValues[1].equals(name, true) }.map { tag ->
            ATTR.findAll(tag.groupValues[2]).associate {
                it.groupValues[1].lowercase() to it.groupValues[2].ifEmpty { it.groupValues[3] }.replace("&amp;", "&")
            }
        }.toList()

    /** يحل مساراً نسبياً داخل الـ zip، مع فك ترميز %xx. */
    fun resolve(base: String, href: String): String {
        val clean = href.substringBefore('#').substringBefore('?')
        val bytes = java.io.ByteArrayOutputStream()
        var i = 0
        while (i < clean.length) {
            val hex = if (clean[i] == '%' && i + 2 < clean.length) clean.substring(i + 1, i + 3).toIntOrNull(16) else null
            if (hex != null) {
                bytes.write(hex)
                i += 3
            } else {
                val end = i + java.lang.Character.charCount(clean.codePointAt(i))
                bytes.write(clean.substring(i, end).toByteArray())
                i = end
            }
        }
        val out = ArrayList<String>()
        val folder = base.substringBeforeLast('/', "")
        for (part in (folder + "/" + bytes.toString("UTF-8")).split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> out.removeLastOrNull()
                else -> out.add(part)
            }
        }
        return out.joinToString("/")
    }

    /**
     * صور EPUB بترتيب القراءة (container ← opf ← spine ← صفحات).
     * يعيد قائمة فارغة إن لم يكن الملف EPUB. الكتب النصية بلا صور غير مدعومة.
     */
    fun epubPages(zip: ZipFile): List<String> {
        fun text(path: String): String? =
            zip.getEntry(path)?.let { e -> zip.getInputStream(e).use { it.readBytes().toString(Charsets.UTF_8) } }

        val container = text("META-INF/container.xml") ?: return emptyList()
        val opfPath = tags(container, "rootfile").firstOrNull()?.get("full-path") ?: return emptyList()
        val opf = text(opfPath) ?: return emptyList()
        val items = tags(opf, "item").mapNotNull { a ->
            val id = a["id"] ?: return@mapNotNull null
            val href = a["href"] ?: return@mapNotNull null
            id to resolve(opfPath, href)
        }.toMap()
        val pages = LinkedHashSet<String>()
        for (ref in tags(opf, "itemref")) {
            val doc = items[ref["idref"]] ?: continue
            if (isPage(doc)) {
                pages.add(doc)
                continue
            }
            val html = text(doc) ?: continue
            TAG.findAll(html).forEach { m ->
                val name = m.groupValues[1].lowercase()
                if (name != "img" && name != "image") return@forEach
                val attrs = ATTR.findAll(m.groupValues[2]).associate {
                    it.groupValues[1].lowercase() to it.groupValues[2].ifEmpty { it.groupValues[3] }
                }
                val src = attrs["src"] ?: attrs["xlink:href"] ?: attrs["href"] ?: return@forEach
                val path = resolve(doc, src)
                if (zip.getEntry(path) != null && isPage(path)) pages.add(path)
            }
        }
        return pages.toList()
    }
}
