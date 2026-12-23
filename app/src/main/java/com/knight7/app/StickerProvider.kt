package com.knight7.app

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.knight7.core.PACK_MIN
import com.knight7.core.stickerPacks
import java.io.File

/**
 * يقدّم ملصقات القارئ لواتساب حسب واجهته الرسمية (github.com/WhatsApp/stickers).
 * أسماء المسارات والأعمدة ثابتة يطلبها واتساب، فلا تغيّرها.
 */
class StickerProvider : ContentProvider() {

    override fun onCreate() = true

    private class Pack(val id: String, val name: String, val stickers: List<File>)

    private fun packs(c: Context): List<Pack> = stickerPacks(Stickers.list(c))
        .mapIndexed { i, files -> Pack(packId(i), packName(i), files) }
        .filter { it.stickers.size >= PACK_MIN }

    override fun query(
        uri: Uri, projection: Array<out String>?, selection: String?,
        selectionArgs: Array<out String>?, sortOrder: String?,
    ): Cursor? {
        val c = context ?: return null
        val path = uri.pathSegments
        return when (path.firstOrNull()) {
            "metadata" -> MatrixCursor(
                arrayOf(
                    "sticker_pack_identifier", "sticker_pack_name", "sticker_pack_publisher", "sticker_pack_icon",
                    "android_play_store_link", "ios_app_download_link", "sticker_pack_publisher_email",
                    "sticker_pack_publisher_website", "sticker_pack_privacy_policy_website",
                    "sticker_pack_license_agreement_website", "image_data_version",
                    "whatsapp_will_not_cache_stickers", "animated_sticker_pack",
                )
            ).also { cursor ->
                packs(c).filter { path.size == 1 || it.id == path[1] }.forEach { p ->
                    // يتغير عند إضافة ملصق أو حذفه فيحدّث واتساب نسخته
                    val version = p.stickers.joinToString { it.name }.hashCode().toString()
                    cursor.addRow(
                        arrayOf<Any>(
                            p.id, p.name, "الفارس 7", "tray.png", "", "", "", "", "", "", version, 0, 0,
                        )
                    )
                }
            }
            "stickers" -> MatrixCursor(
                arrayOf("sticker_file_name", "sticker_emoji", "sticker_accessibility_text")
            ).also { cursor ->
                packs(c).firstOrNull { it.id == path.getOrNull(1) }?.stickers?.forEach {
                    cursor.addRow(arrayOf<Any>(it.name, "⚔️", "ملصق من الفارس 7"))
                }
            }
            else -> null
        }
    }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        val c = context ?: return null
        val path = uri.pathSegments
        if (path.size != 3 || path[0] != "stickers_asset") return null
        val pack = packs(c).firstOrNull { it.id == path[1] } ?: return null
        // لا نفتح إلا ملفات الحزمة نفسها
        val file = if (path[2] == "tray.png") Stickers.tray(c, pack.stickers.first())
        else pack.stickers.firstOrNull { it.name == path[2] } ?: return null
        return AssetFileDescriptor(
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY), 0, file.length()
        )
    }

    override fun getType(uri: Uri): String? {
        val path = uri.pathSegments
        val authority = uri.authority
        return when (path.firstOrNull()) {
            "metadata" -> "vnd.android.cursor.${if (path.size == 1) "dir" else "item"}/vnd.$authority.metadata"
            "stickers" -> "vnd.android.cursor.dir/vnd.$authority.stickers"
            "stickers_asset" -> if (path.lastOrNull() == "tray.png") "image/png" else "image/webp"
            else -> null
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0

    companion object {
        fun packId(index: Int) = "k7_${index + 1}"
        fun packName(index: Int) = "ملصقاتي ${index + 1}"

        fun addIntent(c: Context, index: Int): Intent =
            Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK")
                .putExtra("sticker_pack_id", packId(index))
                .putExtra("sticker_pack_authority", "${c.packageName}.stickers")
                .putExtra("sticker_pack_name", packName(index))
    }
}
