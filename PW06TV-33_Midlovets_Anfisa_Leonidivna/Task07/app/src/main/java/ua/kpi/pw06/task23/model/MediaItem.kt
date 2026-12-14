package ua.kpi.pw06.task23.model

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

enum class MediaType(val title: String) { PHOTO("Фото"), DOCUMENT("Документ") }

object EnergyObjects {
    val all = listOf("Корпус А", "Корпус Б", "Адмінбудівля")
}

private val PHOTO_EXT = setOf("jpg", "jpeg", "png", "webp")

/** A stored file; [addedAt] is the file's last-modified time, which a rename does not change. */
data class MediaItem(
    val file: File,
    val type: MediaType,
    val addedAt: Long,
    val sizeBytes: Long
) {
    val name: String get() = file.name
    val baseName: String get() = file.nameWithoutExtension
    val ext: String get() = file.extension.lowercase()
}

fun File.toMediaItem(): MediaItem = MediaItem(
    file = this,
    type = if (extension.lowercase() in PHOTO_EXT) MediaType.PHOTO else MediaType.DOCUMENT,
    addedAt = lastModified(),
    sizeBytes = length()
)

fun formatSize(bytes: Long): String = when {
    bytes >= 1_048_576L -> "%.1f МБ".format(bytes / 1_048_576.0)
    bytes >= 1024L -> "%.0f КБ".format(bytes / 1024.0)
    else -> "$bytes Б"
}

fun formatDate(ms: Long): String = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(ms))

/** Largest power-of-two subsampling that keeps the shorter side at or above [target] pixels. */
fun sampleSize(width: Int, height: Int, target: Int): Int {
    var s = 1
    while (min(width, height) / (s * 2) >= target) s *= 2
    return s
}
