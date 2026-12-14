package ua.kpi.pw06.task23.data

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File
import kotlin.math.roundToInt

object PdfPreview {
    /** Renders one page at the given width; returns the bitmap and the total page count, or null for an empty PDF. */
    fun renderPage(file: File, index: Int, width: Int): Pair<Bitmap, Int>? =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val count = renderer.pageCount
                if (count == 0) {
                    null
                } else {
                    renderer.openPage(index.coerceIn(0, count - 1)).use { page ->
                        val height = (width.toFloat() * page.height / page.width).roundToInt()
                        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp to count
                    }
                }
            }
        }
}
