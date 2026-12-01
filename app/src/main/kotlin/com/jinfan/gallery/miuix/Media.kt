package com.jinfan.gallery.miuix

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val dateMillis: Long,
    val video: Boolean,
    val durationMs: Long,
)

data class DayGroup(val label: String, val items: List<MediaItem>)

object MediaRepo {

    private val labelFmt = SimpleDateFormat("yyyy 年 M 月 d 日", Locale.getDefault())
    private val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    suspend fun load(context: Context): List<DayGroup> = withContext(Dispatchers.IO) {
        val all = ArrayList<MediaItem>()
        runCatching { queryImages(context) }.getOrNull()?.let { all.addAll(it) }
        runCatching { queryVideos(context) }.getOrNull()?.let { all.addAll(it) }
        all.sortByDescending { it.dateMillis }

        val groups = ArrayList<DayGroup>()
        var curKey: String? = null
        var bucket = ArrayList<MediaItem>()
        for (item in all) {
            val key = keyFmt.format(Date(item.dateMillis))
            if (curKey == null) curKey = key
            if (key != curKey) {
                groups.add(DayGroup(labelFmt.format(Date(bucket.first().dateMillis)), bucket))
                bucket = ArrayList()
                curKey = key
            }
            bucket.add(item)
        }
        if (bucket.isNotEmpty()) {
            groups.add(DayGroup(labelFmt.format(Date(bucket.first().dateMillis)), bucket))
        }
        groups
    }

    private fun queryImages(context: Context): List<MediaItem> {
        val cr = context.contentResolver
        val out = ArrayList<MediaItem>()
        val cursor = cr.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DATE_TAKEN, MediaStore.Images.Media.DATE_MODIFIED),
            null, null,
            MediaStore.Images.Media.DATE_TAKEN + " DESC"
        ) ?: return out
        cursor.use {
            val idCol = it.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val takenCol = it.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
            val modCol = it.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            while (it.moveToNext()) {
                val id = it.getLong(idCol)
                var date = it.getLong(takenCol)
                if (date <= 0) date = it.getLong(modCol) * 1000L
                if (date <= 0) date = System.currentTimeMillis()
                out.add(
                    MediaItem(
                        id = id,
                        uri = Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id.toString()),
                        dateMillis = date,
                        video = false,
                        durationMs = 0
                    )
                )
            }
        }
        return out
    }

    private fun queryVideos(context: Context): List<MediaItem> {
        val cr = context.contentResolver
        val out = ArrayList<MediaItem>()
        val cursor = cr.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.DATE_MODIFIED, MediaStore.Video.Media.DURATION),
            null, null,
            MediaStore.Video.Media.DATE_MODIFIED + " DESC"
        ) ?: return out
        cursor.use {
            val idCol = it.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val modCol = it.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
            val durCol = it.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            while (it.moveToNext()) {
                val id = it.getLong(idCol)
                var date = it.getLong(modCol) * 1000L
                if (date <= 0) date = System.currentTimeMillis()
                out.add(
                    MediaItem(
                        id = id,
                        uri = Uri.withAppendedPath(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id.toString()),
                        dateMillis = date,
                        video = true,
                        durationMs = it.getLong(durCol)
                    )
                )
            }
        }
        return out
    }

    fun formatDuration(ms: Long): String {
        val total = (ms / 1000).coerceAtLeast(0)
        return if (total >= 3600) String.format(Locale.getDefault(), "%d:%02d:%02d", total / 3600, total % 3600 / 60, total % 60)
        else String.format(Locale.getDefault(), "%d:%02d", total / 60, total % 60)
    }
}

/** 极简缩略图缓存：单 LruCache + 系统缩略图接口，不引第三方图片库 */
object Thumbs {
    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun cached(key: String): Bitmap? = cache.get(key)

    suspend fun load(context: Context, item: MediaItem): Bitmap? = withContext(Dispatchers.IO) {
        val key = item.uri.toString()
        cache.get(key)?.let { return@withContext it }
        val bmp = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.loadThumbnail(item.uri, Size(512, 512), null)
            } else {
                val stream = context.contentResolver.openInputStream(item.uri)
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                stream?.use { BitmapFactory.decodeStream(it, null, opts) }
            }
        }.getOrNull()
        if (bmp != null) cache.put(key, bmp)
        bmp
    }
}
