package ua.kpi.pw06.task24.pdf

import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import ua.kpi.pw06.task24.model.ReportRequest
import ua.kpi.pw06.task24.model.ReportSection
import ua.kpi.pw06.task24.model.ReportStats
import ua.kpi.pw06.task24.model.SystemType
import ua.kpi.pw06.task24.model.labelStep
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

/** Builds a multi-page A4 report with android.graphics.pdf.PdfDocument. */
class ReportPdfBuilder {

    /** Two passes: the first one only counts pages, so the footer can show "page N of M". */
    fun build(req: ReportRequest, out: File): Int {
        val total = render(req, null, 0)
        return render(req, out, total)
    }

    private fun render(req: ReportRequest, out: File?, total: Int): Int {
        val doc = PdfDocument()
        try {
            val w = PageWriter(doc, total, "Звіт з енергоаудиту · ${req.objectName}")
            val stats = ReportStats(req.rows)
            val s = req.sections
            if (ReportSection.TITLE in s) titlePage(w, req, stats)
            if (ReportSection.SUMMARY in s) summary(w, stats)
            if (ReportSection.CHARTS in s) charts(w, stats)
            if (ReportSection.TABLE in s) table(w, req)
            if (ReportSection.CONCLUSIONS in s) conclusions(w, req, stats)
            if (w.pageNo == 0) w.newPage()
            w.finish()
            if (out != null) FileOutputStream(out).use { doc.writeTo(it) }
            return w.pageNo
        } finally {
            doc.close()
        }
    }

    private fun titlePage(w: PageWriter, req: ReportRequest, stats: ReportStats) {
        w.newPage(withHeader = false)
        val c = w.canvas
        val cx = PAGE_W / 2f
        val center = Paint.Align.CENTER
        c.drawText("ЗВІТ З ЕНЕРГОАУДИТУ", cx, 270f, textPaint(28f, bold = true, color = 0xFF1E3A8A.toInt(), align = center))
        c.drawText(req.objectName, cx, 320f, textPaint(20f, align = center))
        if (stats.from != null) {
            c.drawText("Період: ${stats.from} — ${stats.to}", cx, 360f, textPaint(13f, align = center))
        }
        val author = req.author.ifBlank { "не вказано" }
        c.drawText("Автор: $author", cx, 385f, textPaint(13f, align = center))
        val now = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date())
        c.drawText("Дата формування: $now", cx, 410f, textPaint(13f, align = center))
        c.drawText("Практична робота №6 · Варіант 14: Енергоаудит будівель", cx, 780f, textPaint(10f, color = Color.GRAY, align = center))
    }

    private fun summary(w: PageWriter, stats: ReportStats) {
        w.ensure(200f)
        w.heading("Підсумкові показники")
        val cards = listOf(
            "Сумарне споживання" to "%.1f кВт·год".format(stats.total),
            "Середнє за добу" to "%.1f кВт·год".format(stats.avgPerDay),
            "Піковий день" to (stats.peakDay?.let { "${it.first.substring(5)} · %.0f".format(it.second) } ?: "—"),
            "Пікова потужність" to "%.1f кВт".format(stats.peakKw)
        )
        val gap = 8f
        val cardW = (CONTENT_W - 3 * gap) / 4f
        cards.forEachIndexed { i, (label, value) ->
            val x = MARGIN + i * (cardW + gap)
            val box = RectF(x, w.y, x + cardW, w.y + 54f)
            w.canvas.drawRoundRect(box, 6f, 6f, Paint().apply { color = 0xFFEFF6FF.toInt() })
            w.canvas.drawText(value, x + 6f, w.y + 24f, textPaint(11f, bold = true))
            w.canvas.drawText(label, x + 6f, w.y + 42f, textPaint(8f, color = Color.DKGRAY))
        }
        w.y += 70f
        w.subheading("Розподіл за системами")
        val head = textPaint(10f, bold = true)
        val body = textPaint(10f)
        w.canvas.drawText("Система", MARGIN + 18f, w.y + 10f, head)
        w.canvas.drawText("кВт·год", MARGIN + 300f, w.y + 10f, textPaint(10f, bold = true, align = Paint.Align.RIGHT))
        w.canvas.drawText("Частка", MARGIN + 400f, w.y + 10f, textPaint(10f, bold = true, align = Paint.Align.RIGHT))
        w.y += 18f
        SystemType.entries.forEach { s ->
            val v = stats.bySystem.getValue(s)
            val share = if (stats.total > 0f) v / stats.total * 100f else 0f
            w.canvas.drawRect(MARGIN, w.y + 1f, MARGIN + 10f, w.y + 11f, Paint().apply { color = s.argb })
            w.canvas.drawText(s.title, MARGIN + 18f, w.y + 10f, body)
            w.canvas.drawText("%.1f".format(v), MARGIN + 300f, w.y + 10f, textPaint(10f, align = Paint.Align.RIGHT))
            w.canvas.drawText("%.1f %%".format(share), MARGIN + 400f, w.y + 10f, textPaint(10f, align = Paint.Align.RIGHT))
            w.y += 17f
        }
        w.y += 14f
    }

    private fun charts(w: PageWriter, stats: ReportStats) {
        w.ensure(330f)
        w.heading("Діаграми")
        if (stats.daily.isEmpty()) {
            w.paragraph("Немає даних для побудови діаграм.")
            return
        }
        w.subheading("Добове споживання за системами, кВт·год")
        stackedChart(w, stats)
        legend(w)
        w.y += 10f
        w.subheading("Частка систем у загальному споживанні")
        shareBars(w, stats)
        w.y += 10f
    }

    private fun stackedChart(w: PageWriter, stats: ReportStats) {
        val c = w.canvas
        val h = 180f
        val left = MARGIN + 34f
        val width = CONTENT_W - 34f
        val top = w.y + 6f
        val maxV = max(1f, stats.daily.maxOf { it.second.values.sum() }) * 1.1f
        val grid = Paint().apply { color = Color.LTGRAY; strokeWidth = 0.6f }
        val axis = textPaint(7f, color = Color.DKGRAY, align = Paint.Align.RIGHT)
        for (k in 0..4) {
            val gy = top + h * k / 4f
            c.drawLine(left, gy, left + width, gy, grid)
            c.drawText("%.0f".format(maxV * (4 - k) / 4f), left - 4f, gy + 3f, axis)
        }
        val n = stats.daily.size
        val slot = width / n
        val barW = slot * 0.7f
        val step = labelStep(n)
        stats.daily.forEachIndexed { i, (date, bySys) ->
            val x = left + i * slot + (slot - barW) / 2f
            var bottom = top + h
            SystemType.entries.forEach { s ->
                val bh = (bySys[s] ?: 0f) / maxV * h
                if (bh > 0f) {
                    c.drawRect(x, bottom - bh, x + barW, bottom, Paint().apply { color = s.argb })
                    bottom -= bh
                }
            }
            if (i % step == 0) {
                c.drawText(date.substring(5), x + barW / 2f, top + h + 11f, textPaint(7f, color = Color.DKGRAY, align = Paint.Align.CENTER))
            }
        }
        w.y = top + h + 22f
    }

    private fun legend(w: PageWriter) {
        var x = MARGIN + 34f
        SystemType.entries.forEach { s ->
            w.canvas.drawRect(x, w.y, x + 9f, w.y + 9f, Paint().apply { color = s.argb })
            w.canvas.drawText(s.title, x + 13f, w.y + 8f, textPaint(9f))
            x += 28f + textPaint(9f).measureText(s.title)
        }
        w.y += 16f
    }

    private fun shareBars(w: PageWriter, stats: ReportStats) {
        val c = w.canvas
        val barMax = CONTENT_W - 190f
        SystemType.entries.forEach { s ->
            val v = stats.bySystem.getValue(s)
            val share = if (stats.total > 0f) v / stats.total else 0f
            w.ensure(22f)
            c.drawText(s.title, MARGIN, w.y + 11f, textPaint(10f))
            c.drawRect(MARGIN + 80f, w.y + 2f, MARGIN + 80f + barMax * share, w.y + 14f, Paint().apply { color = s.argb })
            c.drawText("%.0f кВт·год (%.0f %%)".format(v, share * 100f), MARGIN + 86f + barMax * share, w.y + 11f, textPaint(9f))
            w.y += 22f
        }
    }

    private fun table(w: PageWriter, req: ReportRequest) {
        w.ensure(80f)
        w.heading("Таблиця вимірювань")
        val rows = req.rows.sortedWith(compareBy({ it.date }, { it.system.ordinal }))
        if (rows.isEmpty()) {
            w.paragraph("Немає записів.")
            return
        }
        val rowH = 17f
        fun header() {
            val c = w.canvas
            c.drawRect(MARGIN, w.y, MARGIN + CONTENT_W, w.y + rowH, Paint().apply { color = 0xFFE5E7EB.toInt() })
            val p = textPaint(10f, bold = true)
            c.drawText("Дата", MARGIN + 6f, w.y + 12f, p)
            c.drawText("Система", MARGIN + 100f, w.y + 12f, p)
            c.drawText("кВт·год", MARGIN + 300f, w.y + 12f, textPaint(10f, bold = true, align = Paint.Align.RIGHT))
            c.drawText("Пік, кВт", MARGIN + 400f, w.y + 12f, textPaint(10f, bold = true, align = Paint.Align.RIGHT))
            w.y += rowH
        }
        header()
        rows.forEachIndexed { i, r ->
            if (w.y + rowH > 790f) {
                w.newPage()
                header()
            }
            val c = w.canvas
            if (i % 2 == 1) c.drawRect(MARGIN, w.y, MARGIN + CONTENT_W, w.y + rowH, Paint().apply { color = 0xFFF9FAFB.toInt() })
            val p = textPaint(10f)
            c.drawText(r.date, MARGIN + 6f, w.y + 12f, p)
            c.drawText(r.system.title, MARGIN + 100f, w.y + 12f, p)
            c.drawText("%.1f".format(r.kwh), MARGIN + 300f, w.y + 12f, textPaint(10f, align = Paint.Align.RIGHT))
            c.drawText("%.1f".format(r.peakKw), MARGIN + 400f, w.y + 12f, textPaint(10f, align = Paint.Align.RIGHT))
            w.y += rowH
        }
        w.y += 14f
    }

    private fun conclusions(w: PageWriter, req: ReportRequest, stats: ReportStats) {
        w.ensure(140f)
        w.heading("Висновки та рекомендації")
        if (stats.days == 0) {
            w.paragraph("Даних для аналізу недостатньо.")
        } else {
            val top = stats.topSystem
            w.paragraph(
                "За період ${stats.from} — ${stats.to} (${stats.days} діб) об’єкт «${req.objectName}» спожив " +
                    "%.1f кВт·год, у середньому %.1f кВт·год на добу.".format(stats.total, stats.avgPerDay)
            )
            stats.peakDay?.let {
                w.paragraph("Найбільше споживання зафіксовано ${it.first}: %.1f кВт·год; пікова потужність становила %.1f кВт.".format(it.second, stats.peakKw))
            }
            if (top != null) {
                val share = stats.bySystem.getValue(top) / stats.total * 100f
                w.paragraph("Найбільший споживач – система «${top.title}» (%.0f %% загального споживання).".format(share))
                w.paragraph("Рекомендація: ${advice(top)}")
            }
        }
        if (req.notes.isNotBlank()) {
            w.subheading("Примітки аудитора")
            w.paragraph(req.notes.trim())
        }
    }

    private fun advice(s: SystemType): String = when (s) {
        SystemType.LIGHTING -> "замінити світильники на світлодіодні та встановити датчики руху й освітленості."
        SystemType.HVAC -> "оптимізувати уставки та графіки опалення й кондиціювання, встановити терморегулятори."
        SystemType.SOCKETS -> "вимикати офісну техніку у неробочий час, використати розумні розетки з таймером."
        SystemType.VENTILATION -> "застосувати рекуперацію тепла та регулювання продуктивності за рівнем CO₂."
    }
}
