package ua.kpi.pw06.task23.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import ua.kpi.pw06.task23.model.EnergyObjects
import ua.kpi.pw06.task23.model.MediaItem
import ua.kpi.pw06.task23.model.sampleSize
import ua.kpi.pw06.task23.model.toMediaItem
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream

class RenameResult(val item: MediaItem?, val error: String?)

/** Files of each energy object live in their own folder of the internal storage. All methods block. */
class MediaRepository(private val context: Context) {

    private val root = File(context.filesDir, "objects")

    fun dirOf(obj: String): File =
        File(root, "obj${EnergyObjects.all.indexOf(obj)}").also { it.mkdirs() }

    fun list(obj: String): List<MediaItem> =
        dirOf(obj).listFiles()?.filter { it.isFile }?.map { it.toMediaItem() }.orEmpty()

    private fun uniqueFile(dir: File, name: String): File {
        val base = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "")
        var f = File(dir, name)
        var n = 1
        while (f.exists()) {
            f = File(dir, "$base ($n)" + if (ext.isNotEmpty()) ".$ext" else "")
            n++
        }
        return f
    }

    private fun sanitize(name: String): String =
        name.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().take(60).ifEmpty { "file" }

    private fun displayName(uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }

    /** Photo is downscaled (shorter side about 1200-2400 px), rotated by EXIF and saved as JPEG 85. */
    fun importImage(obj: String, uri: Uri): MediaItem {
        val cr = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        (cr.openInputStream(uri) ?: throw IOException("не вдалося відкрити файл")).use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0) throw IOException("файл не є зображенням")

        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, IMPORT_MIN_SIDE)
        }
        var bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: throw IOException("не вдалося декодувати зображення")
        val rotation = cr.openInputStream(uri)?.use { exifRotation(it) } ?: 0
        if (rotation != 0) {
            val rotated = Bitmap.createBitmap(
                bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rotation.toFloat()) }, true
            )
            bmp.recycle()
            bmp = rotated
        }
        val base = sanitize((displayName(uri) ?: "photo_${System.currentTimeMillis()}").substringBeforeLast('.'))
        val target = uniqueFile(dirOf(obj), "$base.jpg")
        FileOutputStream(target).use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        bmp.recycle()
        target.setLastModified(System.currentTimeMillis())
        return target.toMediaItem()
    }

    fun importDocument(obj: String, uri: Uri): MediaItem {
        val name = sanitize(displayName(uri) ?: "document_${System.currentTimeMillis()}")
        val target = uniqueFile(dirOf(obj), name)
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(target).use { input.copyTo(it) }
        } ?: throw IOException("не вдалося відкрити файл")
        target.setLastModified(System.currentTimeMillis())
        return target.toMediaItem()
    }

    private fun exifRotation(stream: InputStream): Int =
        when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }

    fun rename(item: MediaItem, newBase: String): RenameResult {
        fun fail(msg: String) = RenameResult(null, msg)
        val base = newBase.trim()
        if (base.isEmpty()) return fail("Назва не може бути порожньою")
        if (base.length > 60) return fail("Назва задовга (максимум 60 символів)")
        if (Regex("""[\\/:*?"<>|]""").containsMatchIn(base)) return fail("Недопустимі символи: \\ / : * ? \" < > |")
        val target = File(item.file.parentFile, if (item.ext.isEmpty()) base else "$base.${item.ext}")
        if (target.name == item.file.name) return RenameResult(item, null)
        if (target.exists()) return fail("Файл з такою назвою вже існує")
        if (!item.file.renameTo(target)) return fail("Не вдалося перейменувати файл")
        return RenameResult(target.toMediaItem(), null)
    }

    fun delete(item: MediaItem): Boolean = item.file.delete()

    /** Four generated photos and one two-page PDF act as sample content; dates are spread over several days. */
    fun seedDemo(obj: String): Int {
        val dir = dirOf(obj)
        val day = 24L * 3600_000L
        val now = System.currentTimeMillis()
        val photos = listOf(
            "Щитова" to 0xFF2563EB.toInt(), "Фасад" to 0xFFF59E0B.toInt(),
            "Котельня" to 0xFFDC2626.toInt(), "Дах" to 0xFF0D9488.toInt()
        )
        var created = 0
        photos.forEachIndexed { i, (title, color) ->
            val f = File(dir, "$title.jpg")
            if (f.exists()) return@forEachIndexed
            val bmp = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.shader = LinearGradient(0f, 0f, 1200f, 800f, color, Color.DKGRAY, Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, 1200f, 800f, paint)
            paint.shader = null
            paint.color = Color.WHITE
            paint.textSize = 110f
            c.drawText(title, 60f, 440f, paint)
            paint.textSize = 48f
            c.drawText(obj, 60f, 520f, paint)
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            bmp.recycle()
            f.setLastModified(now - (i * 2L + 1L) * day)
            created++
        }
        val pdf = File(dir, "Акт енергоаудиту.pdf")
        if (!pdf.exists()) {
            val doc = PdfDocument()
            for (p in 1..2) {
                val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, p).create())
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 26f }
                page.canvas.drawText("Акт енергоаудиту", 60f, 100f, paint)
                paint.textSize = 16f
                page.canvas.drawText("Об’єкт: $obj", 60f, 140f, paint)
                page.canvas.drawText("Сторінка $p з 2", 60f, 170f, paint)
                doc.finishPage(page)
            }
            FileOutputStream(pdf).use { doc.writeTo(it) }
            doc.close()
            pdf.setLastModified(now - 3 * day)
            created++
        }
        return created
    }

    companion object {
        private const val IMPORT_MIN_SIDE = 1200
    }
}
