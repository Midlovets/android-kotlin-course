package ua.kpi.pw06.task24.pdf

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument

const val PAGE_W = 595
const val PAGE_H = 842
const val MARGIN = 48f
const val CONTENT_W = PAGE_W - 2 * MARGIN
private const val TOP = 76f
private const val BOTTOM = 790f

fun textPaint(size: Float, bold: Boolean = false, color: Int = Color.BLACK, align: Paint.Align = Paint.Align.LEFT) =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        this.color = color
        textAlign = align
    }

/** Owns the current page and the vertical cursor; starts a new page when content does not fit. */
class PageWriter(private val doc: PdfDocument, private val total: Int, private val header: String) {

    var pageNo = 0
        private set
    var y = TOP
    private var page: PdfDocument.Page? = null
    lateinit var canvas: Canvas
        private set

    private val headerPaint = textPaint(9f, color = Color.GRAY)
    private val linePaint = Paint().apply { color = Color.LTGRAY; strokeWidth = 0.8f }

    fun newPage(withHeader: Boolean = true) {
        finish()
        pageNo++
        page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNo).create())
        canvas = page!!.canvas
        if (withHeader) {
            canvas.drawText(header, MARGIN, 44f, headerPaint)
            canvas.drawLine(MARGIN, 52f, PAGE_W - MARGIN, 52f, linePaint)
        }
        y = TOP
    }

    fun ensure(height: Float) {
        if (pageNo == 0 || y + height > BOTTOM) newPage()
    }

    fun finish() {
        val p = page ?: return
        val footer = textPaint(9f, color = Color.GRAY, align = Paint.Align.CENTER)
        canvas.drawText("Сторінка $pageNo з $total", PAGE_W / 2f, 820f, footer)
        doc.finishPage(p)
        page = null
    }

    fun heading(text: String) {
        ensure(48f)
        canvas.drawText(text, MARGIN, y + 16f, textPaint(16f, bold = true, color = 0xFF1E3A8A.toInt()))
        canvas.drawLine(MARGIN, y + 24f, PAGE_W - MARGIN, y + 24f, linePaint)
        y += 40f
    }

    fun subheading(text: String) {
        ensure(24f)
        canvas.drawText(text, MARGIN, y + 11f, textPaint(11f, bold = true))
        y += 20f
    }

    /** Draws wrapped text, breaking the page between lines when necessary. */
    fun paragraph(text: String, paint: Paint = textPaint(11f), indent: Float = 0f, gap: Float = 6f) {
        val lineH = paint.textSize * 1.35f
        val maxW = CONTENT_W - indent
        for (rawLine in text.split('\n')) {
            var line = ""
            val lines = ArrayList<String>()
            for (word in rawLine.split(' ').filter { it.isNotEmpty() }) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (paint.measureText(candidate) <= maxW) line = candidate else {
                    if (line.isNotEmpty()) lines.add(line)
                    line = word
                }
            }
            lines.add(line)
            for (l in lines) {
                ensure(lineH)
                canvas.drawText(l, MARGIN + indent, y + paint.textSize, paint)
                y += lineH
            }
        }
        y += gap
    }
}
