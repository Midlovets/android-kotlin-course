package ua.kpi.pw06.task23.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import ua.kpi.pw06.task23.model.MediaItem
import ua.kpi.pw06.task23.model.MediaType
import ua.kpi.pw06.task23.model.sampleSize

data class CacheStats(val hits: Int = 0, val misses: Int = 0, val entries: Int = 0)

/** In-memory LRU cache limited to 1/8 of the app heap; decoding runs on Dispatchers.IO. */
class ThumbnailCache {

    private val lru = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private val _stats = MutableStateFlow(CacheStats())
    val stats: StateFlow<CacheStats> = _stats.asStateFlow()

    suspend fun get(item: MediaItem, px: Int): Bitmap? {
        val key = "${item.file.absolutePath}|${item.addedAt}|${item.sizeBytes}|$px"
        lru.get(key)?.let { cached ->
            _stats.update { it.copy(hits = it.hits + 1) }
            return cached
        }
        val bmp = withContext(Dispatchers.IO) { load(item, px) }
        if (bmp != null) lru.put(key, bmp)
        _stats.update { it.copy(misses = it.misses + 1, entries = lru.snapshot().size) }
        return bmp
    }

    private fun load(item: MediaItem, px: Int): Bitmap? = try {
        when {
            item.type == MediaType.PHOTO -> decodePhoto(item, px)
            item.ext == "pdf" -> PdfPreview.renderPage(item.file, 0, px)?.first
            else -> null
        }
    } catch (e: Exception) {
        null
    }

    private fun decodePhoto(item: MediaItem, px: Int): Bitmap? {
        val path = item.file.absolutePath
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, px)
        }
        return BitmapFactory.decodeFile(path, opts)
    }
}
