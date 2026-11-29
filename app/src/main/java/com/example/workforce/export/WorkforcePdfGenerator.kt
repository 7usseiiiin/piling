package com.example.workforce.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.workforce.data.AD_HOC_JOB_KEY
import com.example.workforce.data.AttendanceStatus
import com.example.workforce.domain.WorkDate
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.ceil
import kotlin.math.max

/**
 * A4 report writer using StaticLayout so Arabic names, supervisors and task labels are shaped
 * and bidi-ordered correctly instead of being drawn as disconnected glyphs.
 */
class WorkforcePdfGenerator(private val context: Context) {
  private val regular: Typeface by lazy {
    ResourcesCompat.getFont(context, R.font.tajawal) ?: Typeface.DEFAULT
  }
  private val bold: Typeface by lazy {
    ResourcesCompat.getFont(context, R.font.tajawal_bold)
      ?: Typeface.create(regular, Typeface.BOLD)
  }
  private val extraBold: Typeface by lazy {
    ResourcesCompat.getFont(context, R.font.tajawal_extrabold)
      ?: Typeface.create(regular, Typeface.BOLD)
  }

  fun generateGroupPdf(report: ReportGroup, language: String): ByteArray {
    val writer = DocWriter()
    writer.beginPage()
    drawGroupPage(writer, report, language, continuation = false)
    return writer.finish()
  }

  fun generateDayPdf(
    reports: List<ReportGroup>,
    date: String,
    language: String,
  ): ByteArray {
    val writer = DocWriter()
    writer.beginPage()
    drawSummaryPage(writer, reports, date, language, continuation = false)
    reports
      .filter { it.attendance == AttendanceStatus.PRESENT }
      .forEach { report ->
        writer.beginPage()
        drawGroupPage(writer, report, language, continuation = false)
      }
    return writer.finish()
  }

  fun generateGroupPng(report: ReportGroup, language: String): ByteArray =
    rasterizePdf(generateGroupPdf(report, language))

  fun generateDayZip(
    reports: List<ReportGroup>,
    date: String,
    language: String,
  ): ByteArray {
    val arabic = language != "en"
    val output = ByteArrayOutputStream()
    ZipOutputStream(output).use { zip ->
      val summary = buildString {
        appendLine(if (arabic) "توزيع المهام اليومي" else "Daily task distribution")
        appendLine("${if (arabic) "التاريخ" else "Date"}: ${WorkDate.display(date, language)}")
        appendLine()
        reports.forEach { report ->
          val status =
            when (report.attendance) {
              AttendanceStatus.PRESENT ->
                if (arabic) "حاضر (${report.presentCount})" else "Present (${report.presentCount})"
              AttendanceStatus.NOT_ATTENDING ->
                if (arabic) "عدم إحضار" else "Not attending"
              null -> if (arabic) "لم يُسجَّل" else "Not recorded"
            }
          appendLine(
            "• ${report.groupName} — ${report.supervisorName ?: "—"} — $status — " +
              "${report.subs.size} ${if (arabic) "مهمة" else "tasks"} / " +
              "${report.plannedTotal} ${if (arabic) "مخطط" else "planned"}"
          )
        }
      }
      zip.putNextEntry(ZipEntry("summary.txt"))
      zip.write(summary.toByteArray(Charsets.UTF_8))
      zip.closeEntry()

      reports
        .filter { it.attendance == AttendanceStatus.PRESENT }
        .forEachIndexed { index, report ->
          val png = generateGroupPng(report, language)
          val safeName = sanitizeFileName(report.groupName)
          zip.putNextEntry(ZipEntry("${index + 1}_$safeName.png"))
          zip.write(png)
          zip.closeEntry()
        }
    }
    return output.toByteArray()
  }

  private fun drawGroupPage(
    writer: DocWriter,
    report: ReportGroup,
    language: String,
    continuation: Boolean,
  ) {
    var canvas = writer.canvas()
    if (!continuation) {
      drawHero(
        canvas,
        if (language == "en") "Daily task distribution" else "توزيع المهام اليومي",
        WorkDate.display(report.date, language),
      )
      drawGroupCard(canvas, report, language, top = 120f)
      drawSummaryStrip(canvas, report, language, top = 194f)
    } else {
      drawContinuationHeader(canvas, report, language, writer.pageNumber())
    }
    var y = if (continuation) 88f else 244f
    y = drawTableHeader(canvas, language, y, groupTable = true)

    if (report.subs.isEmpty()) {
      drawEmptyTableMessage(canvas, language, y)
      y += 54f
    } else {
      report.subs.forEach { sub ->
        val row = measuredGroupRow(sub, language)
        if (y + row.height > PAGE_H - 64f) {
          drawFooter(canvas, report, language, writer.pageNumber())
          writer.endPage()
          writer.beginPage()
          canvas = writer.canvas()
          drawContinuationHeader(canvas, report, language, writer.pageNumber())
          y = drawTableHeader(canvas, language, 88f, groupTable = true)
        }
        drawGroupRow(canvas, sub, language, y, row)
        y += row.height
      }
      if (y + 36f > PAGE_H - 64f) {
        drawFooter(canvas, report, language, writer.pageNumber())
        writer.endPage()
        writer.beginPage()
        canvas = writer.canvas()
        drawContinuationHeader(canvas, report, language, writer.pageNumber())
        y = drawTableHeader(canvas, language, 88f, groupTable = true)
      }
      drawTotalsRow(canvas, report, language, y)
      y += 36f
    }
    drawFooter(canvas, report, language, writer.pageNumber())
    writer.endPage()
  }

  private fun drawSummaryPage(
    writer: DocWriter,
    reports: List<ReportGroup>,
    date: String,
    language: String,
    continuation: Boolean,
  ) {
    var canvas = writer.canvas()
    if (!continuation) {
      drawHero(
        canvas,
        if (language == "en") "Daily distribution summary" else "ملخص التوزيع اليومي",
        WorkDate.display(date, language),
      )
      val present = reports.count { it.attendance == AttendanceStatus.PRESENT }
      val distributed = reports.count { it.attendance == AttendanceStatus.PRESENT && it.subs.isNotEmpty() }
      val strip =
        if (language == "en") {
          "${reports.size} groups · $present present · $distributed distributed"
        } else {
          "${reports.size} مجموعة · $present حاضر · $distributed موزّع"
        }
      drawInfoStrip(canvas, strip, 120f, accent = false)
    } else {
      drawSmallPageTitle(
        canvas,
        if (language == "en") "Daily distribution summary (continued)" else
          "ملخص التوزيع اليومي (تكملة)",
        WorkDate.display(date, language),
      )
    }
    var y = if (continuation) 88f else 172f
    y = drawTableHeader(canvas, language, y, groupTable = false)
    reports.forEach { report ->
      if (y + 34f > PAGE_H - 64f) {
        drawSummaryFooter(canvas, date, language, writer.pageNumber())
        writer.endPage()
        writer.beginPage()
        canvas = writer.canvas()
        drawSmallPageTitle(
          canvas,
          if (language == "en") "Daily distribution summary (continued)" else
            "ملخص التوزيع اليومي (تكملة)",
          WorkDate.display(date, language),
        )
        y = drawTableHeader(canvas, language, 88f, groupTable = false)
      }
      drawSummaryRow(canvas, report, language, y)
      y += 34f
    }
    if (y + 38f > PAGE_H - 64f) {
      drawSummaryFooter(canvas, date, language, writer.pageNumber())
      writer.endPage()
      writer.beginPage()
      canvas = writer.canvas()
      drawSmallPageTitle(
        canvas,
        if (language == "en") "Daily distribution summary (continued)" else
          "ملخص التوزيع اليومي (تكملة)",
        WorkDate.display(date, language),
      )
      y = drawTableHeader(canvas, language, 88f, groupTable = false)
    }
    drawSummaryTotals(canvas, reports, language, y)
    drawSummaryFooter(canvas, date, language, writer.pageNumber())
    writer.endPage()
  }

  private fun drawHero(canvas: Canvas, title: String, subtitle: String) {
    val left = MARGIN
    val top = 22f
    val width = PAGE_W - MARGIN * 2
    val height = 86f
    canvas.drawRoundRect(
      RectF(left, top, left + width, top + height),
      16f,
      16f,
      fill(C_INDIGO),
    )
    // Brand mark
    val bx = left + 18f
    val by = top + 23f
    canvas.drawRoundRect(RectF(bx, by, bx + 40f, by + 40f), 12f, 12f, fill(Color.WHITE))
    val r = 4.2f
    canvas.drawCircle(bx + 13f, by + 13f, r, fill(C_INDIGO))
    canvas.drawCircle(bx + 27f, by + 13f, r, fill(C_INDIGO))
    canvas.drawCircle(bx + 13f, by + 27f, r, fill(C_INDIGO))
    canvas.drawCircle(bx + 27f, by + 27f, r, fill(C_INDIGO))

    val textWidth = width - 84f
    drawLayout(
      canvas,
      makeLayout(title, textWidth, textPaint(20f, Color.WHITE, heavy = true), rtl = true),
      left + 72f,
      top + 22f,
    )
    drawLayout(
      canvas,
      makeLayout(
        subtitle,
        textWidth,
        textPaint(9.5f, Color.argb(215, 255, 255, 255), heavy = false),
        rtl = true,
      ),
      left + 72f,
      top + 52f,
    )
  }

  private fun drawGroupCard(canvas: Canvas, report: ReportGroup, language: String, top: Float) {
    val left = MARGIN
    val width = PAGE_W - MARGIN * 2
    val rect = RectF(left, top, left + width, top + 64f)
    canvas.drawRoundRect(rect, 12f, 12f, fill(Color.WHITE))
    canvas.drawRoundRect(rect, 12f, 12f, stroke(C_LINE, 1f))

    drawLayout(
      canvas,
      makeLayout(
        report.groupName,
        width - 180f,
        textPaint(15f, C_INK, heavy = true),
        rtl = true,
      ),
      left + 16f,
      top + 12f,
    )
    val supervisorLabel =
      if (language == "en") "Supervisor: ${report.supervisorName ?: "—"}"
      else "المشرف: ${report.supervisorName ?: "—"}"
    drawLayout(
      canvas,
      makeLayout(supervisorLabel, width - 180f, textPaint(9.5f, C_MUTE), rtl = true),
      left + 16f,
      top + 37f,
    )

    val status =
      when (report.attendance) {
        AttendanceStatus.PRESENT ->
          if (language == "en") "Present ${report.presentCount}" else "حاضر ${report.presentCount}"
        AttendanceStatus.NOT_ATTENDING ->
          if (language == "en") "Not attending" else "عدم إحضار"
        null -> if (language == "en") "Not recorded" else "لم يُسجَّل"
      }
    val (bg, fg) =
      when (report.attendance) {
        AttendanceStatus.PRESENT -> C_GREEN_BG to C_GREEN
        AttendanceStatus.NOT_ATTENDING -> C_RED_BG to C_RED
        null -> C_AMBER_BG to C_AMBER
      }
    drawPill(
      canvas,
      status,
      left + 14f,
      top + 20f,
      24f,
      textPaint(8.8f, fg, heavy = true),
      bg,
      rtl = language != "en",
    )
  }

  private fun drawSummaryStrip(canvas: Canvas, report: ReportGroup, language: String, top: Float) {
    val mismatch = report.plannedTotal != report.presentCount
    val text =
      if (language == "en") {
        "Planned ${report.plannedTotal} · Names ${report.membersTotal} · Present ${report.presentCount}" +
          if (mismatch) "  ⚠ mismatch" else ""
      } else {
        "المخطط ${report.plannedTotal} · الأسماء ${report.membersTotal} · الحضور ${report.presentCount}" +
          if (mismatch) "  ⚠ فرق" else ""
      }
    drawInfoStrip(canvas, text, top, accent = mismatch)
  }

  private fun drawInfoStrip(canvas: Canvas, text: String, top: Float, accent: Boolean) {
    val left = MARGIN
    val width = PAGE_W - MARGIN * 2
    val rect = RectF(left, top, left + width, top + 32f)
    canvas.drawRoundRect(rect, 9f, 9f, fill(if (accent) C_AMBER_BG else C_LAVENDER))
    drawLayout(
      canvas,
      makeLayout(
        text,
        width - 20f,
        textPaint(9.2f, if (accent) C_AMBER else C_INDIGO_DARK, heavy = true),
        rtl = true,
      ),
      left + 10f,
      top + 8f,
    )
  }

  private fun drawContinuationHeader(
    canvas: Canvas,
    report: ReportGroup,
    language: String,
    pageNumber: Int,
  ) {
    val left = MARGIN
    val width = PAGE_W - MARGIN * 2
    canvas.drawRoundRect(RectF(left, 22f, left + width, 70f), 12f, 12f, fill(C_LAVENDER))
    drawLayout(
      canvas,
      makeLayout(
        "${report.groupName} · ${if (language == "en") "continued" else "تكملة"}",
        width - 150f,
        textPaint(14f, C_INK, heavy = true),
        rtl = true,
      ),
      left + 14f,
      34f,
    )
    drawLayout(
      canvas,
      makeLayout(
        if (language == "en") "Daily task distribution" else "توزيع المهام اليومي",
        width - 150f,
        textPaint(8.6f, C_MUTE),
        rtl = true,
      ),
      left + 14f,
      54f,
    )
    drawPill(
      canvas,
      if (language == "en") "Page $pageNumber" else "صفحة $pageNumber",
      left + width - 86f,
      38f,
      20f,
      textPaint(7.6f, C_INDIGO_DARK, heavy = true),
      Color.WHITE,
      rtl = language != "en",
    )
  }

  private fun drawSmallPageTitle(canvas: Canvas, title: String, subtitle: String) {
    val left = MARGIN
    val width = PAGE_W - MARGIN * 2
    canvas.drawRoundRect(RectF(left, 22f, left + width, 70f), 12f, 12f, fill(C_LAVENDER))
    drawLayout(
      canvas,
      makeLayout(title, width - 24f, textPaint(14f, C_INK, heavy = true), rtl = true),
      left + 12f,
      33f,
    )
    drawLayout(
      canvas,
      makeLayout(subtitle, width - 24f, textPaint(8.6f, C_MUTE), rtl = true),
      left + 12f,
      53f,
    )
  }

  private data class GroupRowMetrics(
    val height: Float,
    val taskLayout: StaticLayout,
    val namesLayout: StaticLayout,
    val namesWidth: Float,
    val taskWidth: Float,
  )

  private fun measuredGroupRow(sub: ReportSub, language: String): GroupRowMetrics {
    val widths = groupColumns()
    val taskWidth = widths[1].width - 12f
    val namesWidth = widths[3].width - 12f
    val taskLayout = makeLayout(sub.taskName, taskWidth, textPaint(9.2f, C_INK), rtl = true)
    val names = memberNames(sub, language)
    val namesLayout =
      makeLayout(
        names.ifBlank { "—" },
        namesWidth,
        textPaint(8.8f, C_INK),
        rtl = true,
      )
    val height = max(36f, max(taskLayout.height, namesLayout.height) + 14f)
    return GroupRowMetrics(height, taskLayout, namesLayout, namesWidth, taskWidth)
  }

  private fun drawTableHeader(
    canvas: Canvas,
    language: String,
    top: Float,
    groupTable: Boolean,
  ): Float {
    val left = MARGIN
    val width = PAGE_W - MARGIN * 2
    val height = 28f
    canvas.drawRoundRect(
      RectF(left, top, left + width, top + height),
      7f,
      7f,
      fill(C_INDIGO),
    )
    val columns =
      if (groupTable) groupColumns()
      else summaryColumns()
    val paint = textPaint(8.8f, Color.WHITE, heavy = true)
    columns.forEach { column ->
      val label =
        if (language == "en") column.en else column.ar
      drawLayout(
        canvas,
        makeLayout(label, column.width - 8f, paint, rtl = true),
        column.left + 4f,
        top + 8f,
      )
    }
    return top + height
  }

  private fun drawGroupRow(
    canvas: Canvas,
    sub: ReportSub,
    language: String,
    top: Float,
    row: GroupRowMetrics,
  ) {
    val left = MARGIN
    val width = PAGE_W - MARGIN * 2
    val columns = groupColumns()
    val rect = RectF(left, top, left + width, top + row.height)
    canvas.drawRect(rect, fill(if (sub.number % 2 == 0) C_ROW_ALT else Color.WHITE))
    canvas.drawLine(left, top + row.height, left + width, top + row.height, stroke(C_LINE, 0.8f))
    columns.drop(1).forEach { column ->
      canvas.drawLine(column.left, top, column.left, top + row.height, stroke(C_LINE, 0.7f))
    }

    val numberPaint = textPaint(9.2f, C_INDIGO_DARK, heavy = true)
    val numberLayout =
      makeLayout(
        sub.number.toString(),
        columns.first().width - 8f,
        numberPaint,
        rtl = false,
        align = Layout.Alignment.ALIGN_CENTER,
      )
    drawLayout(canvas, numberLayout, columns.first().left + 4f, top + (row.height - numberLayout.height) / 2f)

    drawLayout(canvas, row.taskLayout, columns[1].left + 4f, top + 7f)

    val plannedLayout =
      makeLayout(
        sub.plannedCount.toString(),
        columns[2].width - 8f,
        textPaint(10f, C_INDIGO_DARK, heavy = true),
        rtl = false,
        align = Layout.Alignment.ALIGN_CENTER,
      )
    drawLayout(
      canvas,
      plannedLayout,
      columns[2].left + 4f,
      top + (row.height - plannedLayout.height) / 2f,
    )

    drawLayout(canvas, row.namesLayout, columns[3].left + 4f, top + 7f)
  }

  private fun drawTotalsRow(canvas: Canvas, report: ReportGroup, language: String, top: Float) {
    val left = MARGIN
    val width = PAGE_W - MARGIN * 2
    val height = 34f
    val rect = RectF(left, top, left + width, top + height)
    canvas.drawRoundRect(rect, 6f, 6f, fill(C_LAVENDER))
    val columns = groupColumns()
    val label =
      if (language == "en") {
        "Total · ${report.subs.size} tasks · ${report.membersTotal} names"
      } else {
        "المجموع · ${report.subs.size} مهمة · ${report.membersTotal} اسم"
      }
    drawLayout(
      canvas,
      makeLayout(label, columns[1].width + columns[3].width - 10f, textPaint(9.4f, C_INDIGO_DARK, heavy = true), rtl = true),
      columns[3].left + 4f,
      top + 9f,
    )
    val totalLayout =
      makeLayout(
        report.plannedTotal.toString(),
        columns[2].width - 8f,
        textPaint(11f, C_INDIGO_DARK, heavy = true),
        rtl = false,
        align = Layout.Alignment.ALIGN_CENTER,
      )
    drawLayout(canvas, totalLayout, columns[2].left + 4f, top + 9f)
  }

  private fun drawSummaryRow(canvas: Canvas, report: ReportGroup, language: String, top: Float) {
    val left = MARGIN
    val width = PAGE_W - MARGIN * 2
    val height = 34f
    val columns = summaryColumns()
    canvas.drawRect(RectF(left, top, left + width, top + height), fill(C_ROW_ALT))
    canvas.drawLine(left, top + height, left + width, top + height, stroke(C_LINE, 0.8f))
    columns.drop(1).forEach { column ->
      canvas.drawLine(column.left, top, column.left, top + height, stroke(C_LINE, 0.7f))
    }
    drawLayout(
      canvas,
      makeLayout(report.groupName, columns[0].width - 10f, textPaint(9.4f, C_INK, heavy = true), rtl = true),
      columns[0].left + 5f,
      top + 9f,
    )
    drawLayout(
      canvas,
      makeLayout(report.supervisorName ?: "—", columns[1].width - 10f, textPaint(9f, C_MUTE), rtl = true),
      columns[1].left + 5f,
      top + 9f,
    )
    val status =
      when (report.attendance) {
        AttendanceStatus.PRESENT ->
          if (language == "en") "Present ${report.presentCount}" else "حاضر ${report.presentCount}"
        AttendanceStatus.NOT_ATTENDING ->
          if (language == "en") "Not attending" else "عدم إحضار"
        null -> if (language == "en") "Not recorded" else "لم يُسجَّل"
      }
    val statusColor =
      when (report.attendance) {
        AttendanceStatus.PRESENT -> C_GREEN
        AttendanceStatus.NOT_ATTENDING -> C_RED
        null -> C_AMBER
      }
    drawLayout(
      canvas,
      makeLayout(status, columns[2].width - 10f, textPaint(8.8f, statusColor, heavy = true), rtl = true),
      columns[2].left + 5f,
      top + 9f,
    )
    val presentLayout =
      makeLayout(
        report.presentCount.toString(),
        columns[3].width - 8f,
        textPaint(9.4f, C_INK, heavy = true),
        rtl = false,
        align = Layout.Alignment.ALIGN_CENTER,
      )
    drawLayout(canvas, presentLayout, columns[3].left + 4f, top + 9f)
    val plannedLayout =
      makeLayout(
        "${report.plannedTotal} / ${report.subs.size}",
        columns[4].width - 8f,
        textPaint(9.2f, C_INDIGO_DARK, heavy = true),
        rtl = true,
      )
    drawLayout(canvas, plannedLayout, columns[4].left + 4f, top + 9f)
  }

  private fun drawSummaryTotals(
    canvas: Canvas,
    reports: List<ReportGroup>,
    language: String,
    top: Float,
  ) {
    val left = MARGIN
    val width = PAGE_W - MARGIN * 2
    val height = 36f
    canvas.drawRoundRect(RectF(left, top, left + width, top + height), 7f, 7f, fill(C_LAVENDER))
    val columns = summaryColumns()
    val label =
      if (language == "en") {
        "Total · ${reports.size} groups"
      } else {
        "الإجمالي · ${reports.size} مجموعة"
      }
    drawLayout(
      canvas,
      makeLayout(label, columns[0].width + columns[1].width + columns[2].width - 12f, textPaint(9.4f, C_INDIGO_DARK, heavy = true), rtl = true),
      columns[0].left + 6f,
      top + 10f,
    )
    val presentCount = reports.sumOf { it.presentCount }
    val plannedTotal = reports.sumOf { it.plannedTotal }
    val presentLayout =
      makeLayout(
        presentCount.toString(),
        columns[3].width - 8f,
        textPaint(9.6f, C_INDIGO_DARK, heavy = true),
        rtl = false,
        align = Layout.Alignment.ALIGN_CENTER,
      )
    drawLayout(canvas, presentLayout, columns[3].left + 4f, top + 10f)
    drawLayout(
      canvas,
      makeLayout(
        plannedTotal.toString(),
        columns[4].width - 8f,
        textPaint(9.8f, C_INDIGO_DARK, heavy = true),
        rtl = true,
      ),
      columns[4].left + 4f,
      top + 10f,
    )
  }

  private fun drawEmptyTableMessage(canvas: Canvas, language: String, top: Float) {
    val left = MARGIN + 8f
    val width = PAGE_W - MARGIN * 2 - 16f
    canvas.drawRoundRect(RectF(left, top + 6f, left + width, top + 44f), 8f, 8f, fill(C_ROW_ALT))
    drawLayout(
      canvas,
      makeLayout(
        if (language == "en") "No saved sub-distributions for this group."
        else "لا توجد توزيعات فرعية محفوظة لهذه المجموعة.",
        width - 16f,
        textPaint(9.2f, C_MUTE),
        rtl = true,
        align = Layout.Alignment.ALIGN_CENTER,
      ),
      left + 8f,
      top + 17f,
    )
  }

  private fun drawFooter(
    canvas: Canvas,
    report: ReportGroup,
    language: String,
    pageNumber: Int,
  ) {
    val y = PAGE_H - 38f
    canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, stroke(C_LINE, 0.8f))
    val rightText =
      if (language == "en") {
        "Daily distribution · ${report.groupName} · ${WorkDate.display(report.date, language)}"
      } else {
        "توزيع المهام · ${report.groupName} · ${WorkDate.display(report.date, language)}"
      }
    drawLayout(
      canvas,
      makeLayout(rightText, PAGE_W - MARGIN * 2 - 70f, textPaint(7.6f, C_MUTE), rtl = true),
      MARGIN,
      y + 8f,
    )
    drawLayout(
      canvas,
      makeLayout(
        if (language == "en") "Page $pageNumber" else "صفحة $pageNumber",
        64f,
        textPaint(7.6f, C_MUTE),
        rtl = false,
      ),
      PAGE_W - MARGIN - 64f,
      y + 8f,
    )
  }

  private fun drawSummaryFooter(canvas: Canvas, date: String, language: String, pageNumber: Int) {
    val y = PAGE_H - 38f
    canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, stroke(C_LINE, 0.8f))
    drawLayout(
      canvas,
      makeLayout(
        if (language == "en") "Daily summary · ${WorkDate.display(date, language)}"
        else "ملخص اليوم · ${WorkDate.display(date, language)}",
        PAGE_W - MARGIN * 2 - 70f,
        textPaint(7.6f, C_MUTE),
        rtl = true,
      ),
      MARGIN,
      y + 8f,
    )
    drawLayout(
      canvas,
      makeLayout(
        if (language == "en") "Page $pageNumber" else "صفحة $pageNumber",
        64f,
        textPaint(7.6f, C_MUTE),
        rtl = false,
      ),
      PAGE_W - MARGIN - 64f,
      y + 8f,
    )
  }

  private data class Column(
    val ar: String,
    val en: String,
    val left: Float,
    val width: Float,
  )

  private fun groupColumns(): List<Column> {
    val left = MARGIN
    val width = PAGE_W - MARGIN * 2
    val noW = 34f
    val taskW = 148f
    val planW = 54f
    val namesW = width - noW - taskW - planW
    val noLeft = left + width - noW
    val taskLeft = noLeft - taskW
    val planLeft = taskLeft - planW
    return listOf(
      Column("#", "#", noLeft, noW),
      Column("المهمة", "Task", taskLeft, taskW),
      Column("المخطط", "Planned", planLeft, planW),
      Column("الأسماء", "Names", left, namesW),
    )
  }

  private fun summaryColumns(): List<Column> {
    val left = MARGIN
    val width = PAGE_W - MARGIN * 2
    val groupW = 150f
    val supervisorW = 120f
    val statusW = 92f
    val presentW = 48f
    val plannedW = width - groupW - supervisorW - statusW - presentW
    val groupLeft = left + width - groupW
    val supervisorLeft = groupLeft - supervisorW
    val statusLeft = supervisorLeft - statusW
    val presentLeft = statusLeft - presentW
    return listOf(
      Column("المجموعة", "Group", groupLeft, groupW),
      Column("المشرف", "Supervisor", supervisorLeft, supervisorW),
      Column("الحضور", "Attendance", statusLeft, statusW),
      Column("العدد", "Present", presentLeft, presentW),
      Column("المخطط / المهام", "Planned / Tasks", left, plannedW),
    )
  }

  private fun memberNames(sub: ReportSub, language: String): String {
    val separator = if (language == "en") ", " else "، "
    return sub.members.joinToString(separator) { member ->
      if (member.jobKey == AD_HOC_JOB_KEY) {
        if (language == "en") "${member.name} (unregistered)"
        else "${member.name} (غير مسجّل)"
      } else {
        "${member.name} (${WorkforceReportBuilder.jobLabel(member.jobKey, language)})"
      }
    }
  }

  private fun makeLayout(
    text: String,
    width: Float,
    paint: TextPaint,
    rtl: Boolean,
    align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
    maxLines: Int = 60,
  ): StaticLayout {
    val safeWidth = max(1, ceil(width).toInt())
    return StaticLayout.Builder.obtain(text, 0, text.length, paint, safeWidth)
      .setAlignment(align)
      .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
      .setIncludePad(false)
      .setLineSpacing(0f, 1.08f)
      .setMaxLines(maxLines)
      .build()
  }

  private fun textPaint(size: Float, color: Int, heavy: Boolean = false): TextPaint =
    TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
      this.textSize = size
      this.color = color
      typeface = if (heavy) bold else regular
    }

  private fun drawLayout(canvas: Canvas, layout: StaticLayout, left: Float, top: Float) {
    canvas.save()
    canvas.translate(left, top)
    layout.draw(canvas)
    canvas.restore()
  }

  private fun drawPill(
    canvas: Canvas,
    text: String,
    left: Float,
    top: Float,
    height: Float,
    paint: TextPaint,
    background: Int,
    rtl: Boolean,
  ) {
    val measure = makeLayout(text, 220f, paint, rtl, Layout.Alignment.ALIGN_CENTER)
    val width = max(44f, measure.getLineWidth(0) + 18f)
    canvas.drawRoundRect(RectF(left, top, left + width, top + height), height / 2f, height / 2f, fill(background))
    val layout = makeLayout(text, width - 8f, paint, rtl, Layout.Alignment.ALIGN_CENTER)
    drawLayout(canvas, layout, left + 4f, top + (height - layout.height) / 2f)
  }

  private fun fill(color: Int): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      this.color = color
    }

  private fun stroke(color: Int, width: Float): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      this.color = color
      strokeWidth = width
    }

  private fun sanitizeFileName(raw: String): String {
    val cleaned =
      raw.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().trim('.').replace(Regex("\\s+"), " ")
    return cleaned.ifBlank { "group" }.take(60)
  }

  private fun rasterizePdf(pdf: ByteArray): ByteArray {
    val temp = File(context.cacheDir, "wf_report_${System.currentTimeMillis()}.pdf")
    temp.writeBytes(pdf)
    try {
      ParcelFileDescriptor.open(temp, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
          if (renderer.pageCount <= 0) return ByteArray(0)
          val pageSizes = mutableListOf<Pair<Int, Int>>()
          for (index in 0 until renderer.pageCount) {
            renderer.openPage(index).use { page ->
              pageSizes += page.width to page.height
            }
          }
          val totalHeightPoints = pageSizes.sumOf { it.second }
          val scale =
            when {
              totalHeightPoints * 2f <= 14000f -> 2f
              totalHeightPoints * 1.2f <= 14000f -> 1.2f
              else -> max(0.6f, 14000f / totalHeightPoints)
            }
          val bitmaps = mutableListOf<Bitmap>()
          for (index in 0 until renderer.pageCount) {
            renderer.openPage(index).use { page ->
              val width = max(1, (page.width * scale).toInt())
              val height = max(1, (page.height * scale).toInt())
              val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
              bitmap.eraseColor(Color.WHITE)
              val matrix = Matrix().apply { setScale(scale, scale) }
              page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
              bitmaps += bitmap
            }
          }
          val gap = 14
          val combinedWidth = bitmaps.maxOf { it.width }
          val combinedHeight = bitmaps.sumOf { it.height } + gap * (bitmaps.size - 1)
          val combined =
            Bitmap.createBitmap(max(1, combinedWidth), max(1, combinedHeight), Bitmap.Config.ARGB_8888)
          val canvas = Canvas(combined)
          canvas.drawColor(Color.WHITE)
          var y = 0f
          bitmaps.forEach { bitmap ->
            canvas.drawBitmap(bitmap, 0f, y, null)
            y += bitmap.height + gap
            bitmap.recycle()
          }
          val output = ByteArrayOutputStream()
          combined.compress(Bitmap.CompressFormat.PNG, 100, output)
          combined.recycle()
          return output.toByteArray()
        }
      }
    } finally {
      runCatching { temp.delete() }
    }
  }

  private inner class DocWriter {
    private val doc = PdfDocument()
    private var page: PdfDocument.Page? = null
    private var pageIndex = 0

    fun beginPage() {
      endPage()
      pageIndex += 1
      val info = PdfDocument.PageInfo.Builder(PAGE_W.toInt(), PAGE_H.toInt(), pageIndex).create()
      page = doc.startPage(info)
      page?.canvas?.drawColor(Color.WHITE)
    }

    fun canvas(): Canvas = requireNotNull(page).canvas

    fun endPage() {
      page?.let {
        doc.finishPage(it)
        page = null
      }
    }

    fun pageNumber(): Int = pageIndex

    fun finish(): ByteArray {
      endPage()
      val output = ByteArrayOutputStream()
      doc.writeTo(output)
      doc.close()
      return output.toByteArray()
    }
  }

  companion object {
    private const val PAGE_W = 595f
    private const val PAGE_H = 842f
    private const val MARGIN = 24f

    private val C_INDIGO = Color.rgb(91, 61, 245)
    private val C_INDIGO_DARK = Color.rgb(67, 38, 207)
    private val C_INK = Color.rgb(23, 20, 46)
    private val C_MUTE = Color.rgb(118, 113, 143)
    private val C_LINE = Color.rgb(231, 227, 244)
    private val C_LAVENDER = Color.rgb(239, 235, 255)
    private val C_ROW_ALT = Color.rgb(250, 249, 255)
    private val C_GREEN = Color.rgb(31, 157, 85)
    private val C_GREEN_BG = Color.rgb(230, 246, 236)
    private val C_AMBER = Color.rgb(181, 113, 9)
    private val C_AMBER_BG = Color.rgb(255, 244, 224)
    private val C_RED = Color.rgb(203, 52, 52)
    private val C_RED_BG = Color.rgb(253, 236, 236)
  }
}