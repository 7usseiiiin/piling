package com.example.data.export

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.model.CenterSlopeActual
import com.example.domain.model.CustomCommentType
import com.example.domain.model.DistStatus
import com.example.domain.model.DistanceLimit
import com.example.domain.model.NoteType
import com.example.domain.model.PileNotes
import com.example.domain.model.PilingConstants
import com.example.domain.model.PilingMath
import com.example.domain.model.PointCoord
import com.example.domain.model.ReportAppearanceConfig
import com.example.domain.model.ReportMode
import com.example.domain.model.SiteDirections
import com.example.domain.model.SlopeRowData
import java.io.ByteArrayOutputStream
import java.util.Locale

class PdfReportGenerator(private val context: Context) {
  companion object {
    const val PAGE_W = 794
    const val PAGE_H = 1123
    const val REPORT_BRAND_TITLE = "Mechanical pilling self 4"

    private val C_INK = Color.parseColor("#10222B")
    private val C_MUTE = Color.parseColor("#5F727C")
    private val C_LINE = Color.parseColor("#D5DDDB")
    private val C_SUBTLE = Color.parseColor("#E6ECEA")
    private val C_ROW_ALT = Color.parseColor("#F6F8F7")
    private val C_HEADER_BG = Color.parseColor("#EEF2F1")
    private val C_AMBER = Color.parseColor("#0F766E")

    // Distinct P6 Centerline Palette (Sapphire Blueprint Blue)
    private val C_P6 = Color.parseColor("#0284C7")
    private val C_P6_DARK = Color.parseColor("#0369A1")
    private val C_P6_BG = Color.parseColor("#EFF6FF")
    private val C_P6_BORDER = Color.parseColor("#93C5FD")

    // Professional Slope Column Palette
    private val C_SLOPE_TRACK = Color.parseColor("#F1F5F9")
    private val C_SLOPE_HDR = Color.parseColor("#1E293B")
    private val C_SLOPE_BORDER = Color.parseColor("#CBD5E1")
    private val C_SLOPE_N = Color.parseColor("#0F766E")
    private val C_SLOPE_S = Color.parseColor("#334155")

    private val C_OK = Color.parseColor("#15803D")
    private val C_OK_BG = Color.parseColor("#F0FDF4")
    private val C_OK_TEXT = Color.parseColor("#14532D")
    private val C_BAD = Color.parseColor("#D64545")
    private val C_BAD_BG = Color.parseColor("#FDECEC")
    private val C_OPP_BG = Color.parseColor("#FFF7ED")
    private val C_OPP_FG = Color.parseColor("#EA580C")
    private val C_OPP_TEXT = Color.parseColor("#9A3412")

    internal data class CirclesLayoutGeometry(
      val lineColWidth: Float,
      val fixedSlopeLeft: Float,
      val fixedSlopeRight: Float,
      val circleSize: Float,
      val gapWidth: Float,
      val p1CenterX: Float,
      val p6CenterX: Float,
      val actualSlotLeft: Float,
      val actualSlotRight: Float,
      val p7CenterX: Float,
    ) {
      fun circleCenterX(col: Int, hasActual: Boolean): Float {
        val pilesStart = fixedSlopeRight + (if (fixedSlopeRight > fixedSlopeLeft) 5f else 0f)
        val actualColW = if (hasActual) (actualSlotRight - actualSlotLeft + 5f) else 0f
        val base = pilesStart + (col - 1) * (circleSize + gapWidth) + circleSize / 2f
        return if (hasActual && col > PilingConstants.MID) base + actualColW else base
      }
    }

    internal fun formatFixedSlopeText(
      sv: Double,
      sd: Char?,
      siteDirections: SiteDirections = SiteDirections(),
    ): String {
      val arrow = siteDirections.northSouthArrow(if (sd == 'S') "S" else "N")
      return "$arrow${String.format(Locale.US, "%.2f", sv)}°"
    }

    internal fun formatActualSlopeText(act: CenterSlopeActual): String {
      val sym = if (act.rel == "opp") "⇄" else "="
      val valPart = if (act.v.isNotBlank()) "${act.v}°" else ""
      return "$sym$valPart"
    }

    internal fun computeCirclesLayout(
      hasFixed: Boolean,
      hasActual: Boolean,
      colsCount: Int = PilingConstants.MAX_COLS,
    ): CirclesLayoutGeometry {
      val left = 30f
      val right = PAGE_W - 30f
      val clW = 36f
      val fixedSlotW = if (hasFixed) 50f else 0f
      val fixedPad = if (hasFixed) 5f else 0f
      val actualColW = if (hasActual) 54f else 0f
      val cpSize = 30f
      val pilesStart = left + clW + fixedSlotW + fixedPad
      val areaW = right - pilesStart - actualColW
      val gapW = (areaW - colsCount * cpSize) / (colsCount - 1)
      fun cx(col: Int): Float {
        val base = pilesStart + (col - 1) * (cpSize + gapW) + cpSize / 2f
        return if (hasActual && col > PilingConstants.MID) base + actualColW else base
      }
      val p6Cx = cx(PilingConstants.MID)
      val actualLeft = p6Cx + cpSize / 2f + 2.5f
      val actualRight = actualLeft + (actualColW - 5f).coerceAtLeast(0f)
      return CirclesLayoutGeometry(
        lineColWidth = clW,
        fixedSlopeLeft = left + clW,
        fixedSlopeRight = left + clW + fixedSlotW,
        circleSize = cpSize,
        gapWidth = gapW,
        p1CenterX = cx(1),
        p6CenterX = p6Cx,
        actualSlotLeft = actualLeft,
        actualSlotRight = actualRight,
        p7CenterX = cx(PilingConstants.MID + 1),
      )
    }

    internal fun parseColorSafe(hex: String?, fallback: Int): Int {
      val norm = PilingMath.normalizeHexColor(hex, "")
      if (norm.isEmpty()) return fallback
      return runCatching { Color.parseColor(norm) }.getOrDefault(fallback)
    }

    internal fun blendColor(from: Int, to: Int, ratio: Float): Int {
      val t = ratio.coerceIn(0f, 1f)
      val r = (Color.red(from) * (1f - t) + Color.red(to) * t).toInt().coerceIn(0, 255)
      val g = (Color.green(from) * (1f - t) + Color.green(to) * t).toInt().coerceIn(0, 255)
      val b = (Color.blue(from) * (1f - t) + Color.blue(to) * t).toInt().coerceIn(0, 255)
      return Color.rgb(r, g, b)
    }

    internal fun contrastTextFor(bgColor: Int): Int {
      val luma = 0.299 * Color.red(bgColor) + 0.587 * Color.green(bgColor) + 0.114 * Color.blue(bgColor)
      return if (luma > 168.0) Color.parseColor("#10222B") else Color.WHITE
    }

    internal fun formatGapShiftBadge(
      col: Int,
      dist: com.example.domain.model.DistMoveNote,
      siteDirections: SiteDirections = SiteDirections(),
    ): String {
      val vStr = dist.v.trim()
      val goesLeft = siteDirections.isLeftDirection(dist.dir)
      return if (vStr.isNotEmpty()) {
        val unitAr = if (dist.unit == "m") "م" else "سم"
        if (goesLeft) "← P$col $vStr$unitAr" else "P$col $vStr$unitAr →"
      } else {
        if (goesLeft) "← P$col" else "P$col →"
      }
    }

    internal fun resolveLineGapDistMoves(
      line: Int,
      rowCells: Map<PointCoord, PileNotes>,
      gaps: Map<String, String>,
      limits: Map<Int, DistanceLimit>,
      siteDirections: SiteDirections = SiteDirections(),
    ): Map<Int, List<Pair<Int, com.example.domain.model.DistMoveNote>>> {
      val rowCols = PilingConstants.colsForLine(line)
      if (rowCols < 2) return emptyMap()
      val byGap = linkedMapOf<Int, MutableList<Pair<Int, com.example.domain.model.DistMoveNote>>>()
      for (col in 1..rowCols) {
        val d = rowCells[PointCoord(line, col)]?.dist ?: continue
        val targetGap =
          when {
            col == 1 -> 1
            col == rowCols -> rowCols - 1
            else -> {
              val leftGap = col - 1
              val rightGap = col
              val leftVal = gaps["$line|$leftGap"]
              val rightVal = gaps["$line|$rightGap"]
              val stLeft = PilingMath.distStatus(leftVal, leftGap, limits, colsCount = rowCols)
              val stRight = PilingMath.distStatus(rightVal, rightGap, limits, colsCount = rowCols)
              val leftBad = stLeft == DistStatus.LOW || stLeft == DistStatus.HIGH
              val rightBad = stRight == DistStatus.LOW || stRight == DistStatus.HIGH
              when {
                leftBad && !rightBad -> leftGap
                rightBad && !leftBad -> rightGap
                !leftVal.isNullOrBlank() && rightVal.isNullOrBlank() -> leftGap
                !rightVal.isNullOrBlank() && leftVal.isNullOrBlank() -> rightGap
                !siteDirections.isLeftDirection(d.dir) -> rightGap
                else -> leftGap
              }
            }
          }
        byGap.getOrPut(targetGap) { mutableListOf() }.add(col to d)
      }
      return byGap
    }
  }

  private data class ResolvedReportStyle(
    val reportTitle: String,
    val fixedSlopeLabel: String,
    val actualSlopeLabel: String,
    val p6: Int,
    val p6Dark: Int,
    val p6Bg: Int,
    val p6Border: Int,
    val p6OnFill: Int,
    val p6OnDark: Int,
    val titleColor: Int,
    val textColor: Int,
    val muteColor: Int,
    val headerBg: Int,
    val onHeaderBg: Int,
    val accent: Int,
    val slopeHdr: Int,
    val onSlopeHdr: Int,
    val slopeStripS: Int,
    val slopeTrack: Int,
    val slopeBorder: Int,
  ) {
    companion object {
      fun from(cfg: ReportAppearanceConfig): ResolvedReportStyle {
        val p6 = parseColorSafe(cfg.p6ColorHex, C_P6)
        val p6Dark = blendColor(p6, Color.BLACK, 0.22f)
        val p6Bg = blendColor(p6, Color.WHITE, 0.91f)
        val p6Border = blendColor(p6, Color.WHITE, 0.52f)
        val titleColor = parseColorSafe(cfg.titleColorHex, C_INK)
        val textColor = parseColorSafe(cfg.textColorHex, C_INK)
        val muteColor = blendColor(textColor, Color.WHITE, 0.36f)
        val headerBg = parseColorSafe(cfg.reportHeaderBgHex, C_INK)
        val accent = parseColorSafe(cfg.reportAccentHex, C_AMBER)
        val slopeHdr = parseColorSafe(cfg.slopeHeaderHex, C_SLOPE_HDR)
        val slopeStripS = blendColor(slopeHdr, Color.BLACK, 0.12f)
        val slopeTrack = blendColor(slopeHdr, Color.WHITE, 0.93f)
        val slopeBorder = blendColor(slopeHdr, Color.WHITE, 0.72f)
        return ResolvedReportStyle(
          reportTitle = cfg.reportTitle.trim().ifEmpty { REPORT_BRAND_TITLE },
          fixedSlopeLabel = cfg.fixedSlopeLabel.trim().ifEmpty { "ثابت" },
          actualSlopeLabel = cfg.actualSlopeLabel.trim().ifEmpty { "فعلي" },
          p6 = p6,
          p6Dark = p6Dark,
          p6Bg = p6Bg,
          p6Border = p6Border,
          p6OnFill = contrastTextFor(p6),
          p6OnDark = contrastTextFor(p6Dark),
          titleColor = titleColor,
          textColor = textColor,
          muteColor = muteColor,
          headerBg = headerBg,
          onHeaderBg = contrastTextFor(headerBg),
          accent = accent,
          slopeHdr = slopeHdr,
          onSlopeHdr = contrastTextFor(slopeHdr),
          slopeStripS = slopeStripS,
          slopeTrack = slopeTrack,
          slopeBorder = slopeBorder,
        )
      }
    }
  }

  private val tajawalBase: Typeface by lazy {
    ResourcesCompat.getFont(context, R.font.tajawal) ?: Typeface.DEFAULT
  }
  private val tajawalBold: Typeface by lazy {
    ResourcesCompat.getFont(context, R.font.tajawal_bold)
      ?: Typeface.create(tajawalBase, Typeface.BOLD)
  }

  private fun paint(
    color: Int = C_INK,
    size: Float = 12f,
    bold: Boolean = false,
    align: Paint.Align = Paint.Align.LEFT,
  ): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
      this.color = color
      this.textSize = size
      this.typeface = if (bold) tajawalBold else tajawalBase
      this.textAlign = align
    }

  private fun fillPaint(color: Int): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      this.color = color
      style = Paint.Style.FILL
    }

  private fun strokePaint(color: Int, width: Float): Paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      this.color = color
      style = Paint.Style.STROKE
      strokeWidth = width
    }

  private interface PageTarget {
    fun startNewPage(pageNum: Int): Canvas
    fun endCurrentPage()
  }

  private class PdfPageTarget(private val doc: PdfDocument) : PageTarget {
    private var currentPage: PdfDocument.Page? = null

    override fun startNewPage(pageNum: Int): Canvas {
      val p = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
      currentPage = p
      return p.canvas
    }

    override fun endCurrentPage() {
      currentPage?.let { doc.finishPage(it) }
      currentPage = null
    }
  }

  private class BitmapPageTarget(private val scale: Float) : PageTarget {
    val pages = mutableListOf<Bitmap>()

    override fun startNewPage(pageNum: Int): Canvas {
      val w = (PAGE_W * scale).toInt().coerceAtLeast(1)
      val h = (PAGE_H * scale).toInt().coerceAtLeast(1)
      val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(bmp)
      canvas.drawColor(Color.WHITE)
      canvas.scale(scale, scale)
      pages.add(bmp)
      return canvas
    }

    override fun endCurrentPage() = Unit
  }

  private data class ReportScope(
    val row: Int,
    val centerByRow: Map<Int, Int> = emptyMap(),
    val hiddenNoteKeys: Set<String> = emptySet(),
    val hiddenCustomIds: Set<String> = emptySet(),
  ) {
    fun centerFor(line: Int): Int = PilingConstants.centerColFor(line, row, centerByRow)
    fun noteVisible(type: NoteType): Boolean =
      type != NoteType.HANDOVER && type.key !in hiddenNoteKeys
    fun customVisible(id: String): Boolean = id !in hiddenCustomIds
  }

  fun generatePdfBytes(
    mode: ReportMode,
    block: String,
    row: Int,
    rowCells: Map<PointCoord, PileNotes>,
    rowActualSlopes: Map<Int, CenterSlopeActual>,
    fixedSlopeRow: SlopeRowData?,
    limits: Map<Int, DistanceLimit>,
    exteriorLimits: Map<Int, DistanceLimit> = emptyMap(),
    linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
    appearance: ReportAppearanceConfig = ReportAppearanceConfig(),
    customCommentTypes: List<CustomCommentType> = emptyList(),
    noteTypeTitles: Map<String, String> = emptyMap(),
    siteDirections: SiteDirections = SiteDirections(),
    centerByRow: Map<Int, Int> = emptyMap(),
    hiddenReportNoteKeys: Set<String> = emptySet(),
    hiddenReportCustomIds: Set<String> = emptySet(),
  ): ByteArray? {
    val prefix = PilingMath.normalizeLinePrefix(linePrefix)
    val style = ResolvedReportStyle.from(appearance)
    val scope = ReportScope(row, centerByRow, hiddenReportNoteKeys, hiddenReportCustomIds)
    val doc = PdfDocument()
    val target = PdfPageTarget(doc)
    val ok =
      when (mode) {
        ReportMode.LIST ->
          drawList(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, prefix, style, customCommentTypes, noteTypeTitles, siteDirections, scope)
        ReportMode.MATRIX ->
          drawMatrix(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, prefix, style, customCommentTypes, noteTypeTitles, siteDirections, scope)
        ReportMode.DISTANCES ->
          drawDistances(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, limits, exteriorLimits, prefix, style, siteDirections, scope)
        ReportMode.CIRCLES ->
          drawCircles(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, limits, exteriorLimits, prefix, style, customCommentTypes, noteTypeTitles, siteDirections, scope)
      }
    if (!ok) {
      doc.close()
      return null
    }
    val out = ByteArrayOutputStream()
    doc.writeTo(out)
    doc.close()
    return out.toByteArray()
  }

  fun generateHighResPngBytes(
    mode: ReportMode,
    block: String,
    row: Int,
    rowCells: Map<PointCoord, PileNotes>,
    rowActualSlopes: Map<Int, CenterSlopeActual>,
    fixedSlopeRow: SlopeRowData?,
    limits: Map<Int, DistanceLimit>,
    exteriorLimits: Map<Int, DistanceLimit> = emptyMap(),
    linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
    appearance: ReportAppearanceConfig = ReportAppearanceConfig(),
    customCommentTypes: List<CustomCommentType> = emptyList(),
    noteTypeTitles: Map<String, String> = emptyMap(),
    siteDirections: SiteDirections = SiteDirections(),
    centerByRow: Map<Int, Int> = emptyMap(),
    hiddenReportNoteKeys: Set<String> = emptySet(),
    hiddenReportCustomIds: Set<String> = emptySet(),
  ): ByteArray? {
    val prefix = PilingMath.normalizeLinePrefix(linePrefix)
    val style = ResolvedReportStyle.from(appearance)
    val scope = ReportScope(row, centerByRow, hiddenReportNoteKeys, hiddenReportCustomIds)
    val initialScale =
      when (mode) {
        ReportMode.MATRIX, ReportMode.CIRCLES -> 2.5f
        ReportMode.LIST, ReportMode.DISTANCES -> 3.0f
      }
    val target = BitmapPageTarget(initialScale)
    val ok =
      when (mode) {
        ReportMode.LIST ->
          drawList(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, prefix, style, customCommentTypes, noteTypeTitles, siteDirections, scope)
        ReportMode.MATRIX ->
          drawMatrix(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, prefix, style, customCommentTypes, noteTypeTitles, siteDirections, scope)
        ReportMode.DISTANCES ->
          drawDistances(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, limits, exteriorLimits, prefix, style, siteDirections, scope)
        ReportMode.CIRCLES ->
          drawCircles(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, limits, exteriorLimits, prefix, style, customCommentTypes, noteTypeTitles, siteDirections, scope)
      }
    if (!ok || target.pages.isEmpty()) {
      target.pages.forEach { it.recycle() }
      return null
    }

    val pages = target.pages
    val combined: Bitmap =
      if (pages.size == 1) {
        pages[0]
      } else {
        val pageW = pages[0].width
        val pageH = pages[0].height
        val gap = (12f * initialScale).toInt().coerceAtLeast(16)
        val totalH = pages.size * pageH + (pages.size - 1) * gap
        val stitched = Bitmap.createBitmap(pageW, totalH, Bitmap.Config.ARGB_8888)
        val sc = Canvas(stitched)
        sc.drawColor(Color.parseColor("#E6ECEA"))
        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        var yOff = 0f
        pages.forEachIndexed { idx, p ->
          sc.drawBitmap(p, 0f, yOff, bmpPaint)
          yOff += p.height
          if (idx < pages.lastIndex) {
            sc.drawLine(0f, yOff + gap / 2f, pageW.toFloat(), yOff + gap / 2f, strokePaint(C_LINE, 3f))
            yOff += gap
          }
          p.recycle()
        }
        stitched
      }

    return try {
      val out = ByteArrayOutputStream()
      combined.compress(Bitmap.CompressFormat.PNG, 100, out)
      out.toByteArray()
    } finally {
      combined.recycle()
    }
  }

  private fun formatFixedSlopeText(sv: Double, sd: Char?): String = Companion.formatFixedSlopeText(sv, sd)

  private fun formatActualSlopeText(act: CenterSlopeActual): String = Companion.formatActualSlopeText(act)

  private fun drawSplitSlopeCard(
    c: Canvas,
    slotRect: RectF,
    stripColor: Int,
    badgeSymbol: String,
    valueText: String,
    bodyBg: Int,
    borderColor: Int,
    textColor: Int,
    fontSize: Float,
  ) {
    val radius = minOf(5f, slotRect.height() * 0.25f)
    c.drawRoundRect(slotRect, radius, radius, fillPaint(bodyBg))

    val stripW = (slotRect.width() * 0.27f).coerceIn(10.5f, 15f)
    val stripRect = RectF(slotRect.left, slotRect.top, slotRect.left + stripW, slotRect.bottom)
    val stripPath =
      android.graphics.Path().apply {
        addRoundRect(
          stripRect,
          floatArrayOf(radius, radius, 0f, 0f, 0f, 0f, radius, radius),
          android.graphics.Path.Direction.CW,
        )
      }
    c.drawPath(stripPath, fillPaint(stripColor))

    val symPaint =
      paint(Color.WHITE, minOf(fontSize + 0.6f, slotRect.height() * 0.56f), bold = true, align = Paint.Align.CENTER)
    c.drawText(
      badgeSymbol,
      stripRect.centerX(),
      stripRect.centerY() + symPaint.textSize * 0.35f,
      symPaint,
    )

    val valueAreaLeft = stripRect.right + 1.5f
    val valueAreaW = (slotRect.right - valueAreaLeft - 1.5f).coerceAtLeast(10f)
    val valueCenterX = (valueAreaLeft + slotRect.right - 1f) / 2f
    var actualFs = minOf(fontSize, slotRect.height() * 0.56f)
    val valPaint = paint(textColor, actualFs, bold = true, align = Paint.Align.CENTER)
    val measuredW = valPaint.measureText(valueText)
    if (measuredW > valueAreaW && measuredW > 0f) {
      actualFs = (actualFs * (valueAreaW / measuredW)).coerceAtLeast(6.2f)
      valPaint.textSize = actualFs
    }
    c.drawText(
      valueText,
      valueCenterX,
      slotRect.centerY() + actualFs * 0.35f,
      valPaint,
    )

    c.drawRoundRect(slotRect, radius, radius, strokePaint(borderColor, 0.95f))
  }

  private fun drawFixedSlopePill(
    c: Canvas,
    slotRect: RectF,
    sv: Double?,
    sd: Char?,
    style: ResolvedReportStyle,
    fontSize: Float = 8.4f,
    siteDirections: SiteDirections = SiteDirections(),
  ) {
    if (sv == null) return
    val isS = sd == 'S'
    val arrow = siteDirections.northSouthArrow(if (isS) "S" else "N")
    val degText = "${String.format(Locale.US, "%.2f", sv)}°"
    drawSplitSlopeCard(
      c = c,
      slotRect = slotRect,
      stripColor = if (isS) style.slopeStripS else C_SLOPE_N,
      badgeSymbol = arrow,
      valueText = degText,
      bodyBg = Color.WHITE,
      borderColor = style.slopeBorder,
      textColor = style.textColor,
      fontSize = fontSize,
    )
  }

  private fun drawActualSlopePill(
    c: Canvas,
    slotRect: RectF,
    act: CenterSlopeActual?,
    fontSize: Float = 8.4f,
  ) {
    if (act == null || (act.v.isBlank() && act.rel.isBlank())) return
    val isOpp = act.rel == "opp"
    val sym = if (isOpp) "⇄" else "="
    val degText =
      if (act.v.isNotBlank()) "${act.v}°"
      else if (isOpp) "معكوس" else "مطابق"
    drawSplitSlopeCard(
      c = c,
      slotRect = slotRect,
      stripColor = if (isOpp) C_OPP_FG else C_OK,
      badgeSymbol = sym,
      valueText = degText,
      bodyBg = if (isOpp) C_OPP_BG else C_OK_BG,
      borderColor = if (isOpp) C_OPP_FG else C_OK,
      textColor = if (isOpp) C_OPP_TEXT else C_OK_TEXT,
      fontSize = fontSize,
    )
  }

  private fun drawFooter(
    canvas: Canvas,
    title: String,
    date: String,
    pageIdx: Int,
    totalPages: Int,
    style: ResolvedReportStyle,
  ) {
    val yLine = PAGE_H - 42f
    canvas.drawLine(30f, yLine, PAGE_W - 30f, yLine, strokePaint(C_LINE, 1f))
    val pL = paint(style.muteColor, 11f, bold = true, align = Paint.Align.LEFT)
    val pR = paint(style.muteColor, 11f, bold = true, align = Paint.Align.RIGHT)
    canvas.drawText("${style.reportTitle} · $title | $date", 30f, PAGE_H - 22f, pL)
    canvas.drawText("صفحة $pageIdx من $totalPages", PAGE_W - 30f, PAGE_H - 22f, pR)
  }

  private fun drawMatrixStyleHeader(
    canvas: Canvas,
    titleAr: String,
    blockTitle: String,
    rangeDate: String,
    style: ResolvedReportStyle,
  ) {
    val pTitle = paint(style.titleColor, 20f, bold = true, align = Paint.Align.RIGHT)
    canvas.drawText(titleAr, PAGE_W - 30f, 56f, pTitle)

    // Badge on left
    val badgePaint = paint(style.onHeaderBg, 14f, bold = true, align = Paint.Align.CENTER)
    val bw = maxOf(88f, badgePaint.measureText(blockTitle) + 24f)
    val badgeRect = RectF(30f, 32f, 30f + bw, 55f)
    canvas.drawRoundRect(badgeRect, 6f, 6f, fillPaint(style.headerBg))
    canvas.drawText(blockTitle, badgeRect.centerX(), 48.5f, badgePaint)

    val pMeta = paint(style.muteColor, 10f, bold = true, align = Paint.Align.LEFT)
    canvas.drawText(rangeDate, 30f, 69f, pMeta)

    canvas.drawLine(30f, 76f, PAGE_W - 30f, 76f, strokePaint(style.accent, 3f))
  }

  // ==================== 1. TEXT LIST ====================
  private fun resolveOrderedCustomTypes(
    customCommentTypes: List<CustomCommentType>,
    rowCells: Map<PointCoord, PileNotes>,
  ): List<CustomCommentType> {
    val ordered = linkedMapOf<String, CustomCommentType>()
    customCommentTypes.forEach { ordered[it.id] = it }
    rowCells.values.forEach { notes ->
      notes.customNotes.keys.forEach { cid ->
        if (!ordered.containsKey(cid)) {
          ordered[cid] = CustomCommentType(id = cid, name = cid)
        }
      }
    }
    return ordered.values.toList()
  }

  private fun drawList(
    target: PageTarget,
    block: String,
    row: Int,
    rowCells: Map<PointCoord, PileNotes>,
    rowActualSlopes: Map<Int, CenterSlopeActual>,
    fixedSlopeRow: SlopeRowData?,
    linePrefix: String,
    style: ResolvedReportStyle,
    customCommentTypes: List<CustomCommentType>,
    noteTypeTitles: Map<String, String>,
    siteDirections: SiteDirections,
    scope: ReportScope,
  ): Boolean {
    val commentCells =
      rowCells.entries
        .filter { it.value.hasAnyComment() }
        .sortedWith(compareBy({ it.key.line }, { it.key.col }))
    val secs =
      NoteType.entries.filter { scope.noteVisible(it) }.mapNotNull { t ->
        val list = commentCells.filter { it.value.hasType(t) }
        if (list.isEmpty()) null else t to list
      }
    val orderedCustom = resolveOrderedCustomTypes(customCommentTypes, rowCells)
    val customSecs =
      orderedCustom.filter { scope.customVisible(it.id) }.mapNotNull { ct ->
        val list = commentCells.filter { it.value.hasCustomType(ct.id) }
        if (list.isEmpty()) null else ct to list
      }
    val actuals =
      rowActualSlopes.entries
        .filter { it.value.v.isNotBlank() || it.value.rel.isNotBlank() }
        .sortedBy { it.key }
    if (secs.isEmpty() && customSecs.isEmpty() && actuals.isEmpty()) return false

    val slopeLines =
      (actuals.map { it.key } + commentCells.map { it.key.line })
        .distinct()
        .sorted()
        .filter { line ->
          val hasFixed = fixedSlopeRow?.values?.getOrNull(line - 1) != null
          val act = rowActualSlopes[line]
          val hasAct = act != null && (act.v.isNotBlank() || act.rel.isNotBlank())
          hasFixed || hasAct
        }

    val date = PilingMath.todayFormatted()
    val title = "$block - R$row"
    val left = 48f
    val right = PAGE_W - 48f
    val maxContentY = PAGE_H - 64f

    var pageNumber = 1
    var canvas = target.startNewPage(pageNumber)

    fun newPage() {
      val footerPaintL = paint(style.muteColor, 11f, bold = true, align = Paint.Align.LEFT)
      val footerPaintR = paint(style.muteColor, 11f, bold = true, align = Paint.Align.RIGHT)
      val yLine = PAGE_H - 42f
      canvas.drawLine(30f, yLine, PAGE_W - 30f, yLine, strokePaint(C_LINE, 1f))
      canvas.drawText("${style.reportTitle} · $title | $date", 30f, PAGE_H - 22f, footerPaintL)
      canvas.drawText("صفحة $pageNumber", PAGE_W - 30f, PAGE_H - 22f, footerPaintR)
      target.endCurrentPage()

      pageNumber++
      canvas = target.startNewPage(pageNumber)
    }

    // Header on Page 1 (unified title with no subtitle underneath)
    var y = 66f
    canvas.drawText(style.reportTitle, right, y, paint(style.titleColor, 22f, bold = true, align = Paint.Align.RIGHT))
    canvas.drawText(title, left, y - 8f, paint(style.titleColor, 16f, bold = true, align = Paint.Align.LEFT))
    canvas.drawText("$date · 🕐 ${PilingMath.nowTimeFormatted()}", left, y + 11f, paint(style.muteColor, 11.2f, bold = true, align = Paint.Align.LEFT))
    y += 22f
    canvas.drawLine(left, y, right, y, strokePaint(style.accent, 3f))
    y += 14f

    // Summary boxes (4 per row)
    val summaryItems =
      secs.map { (type, list) -> Triple(type.displayName(noteTypeTitles), list.size, type.color.toArgb()) } +
        customSecs.map { (ct, list) ->
          Triple(ct.name, list.size, parseColorSafe(ct.colorHex, Color.parseColor("#0891B2")))
        }
    val boxGap = 8f
    val boxW = (right - left - boxGap * 3) / 4f
    val boxH = 52f
    summaryItems.forEachIndexed { idx, (label, cnt, colInt) ->
      val colIdx = idx % 4
      if (idx > 0 && colIdx == 0) y += boxH + boxGap
      val bxRight = right - colIdx * (boxW + boxGap)
      val bxLeft = bxRight - boxW
      val rect = RectF(bxLeft, y, bxRight, y + boxH)
      canvas.drawRoundRect(rect, 8f, 8f, fillPaint(Color.WHITE))
      canvas.drawRoundRect(rect, 8f, 8f, strokePaint(C_LINE, 1f))
      canvas.drawRect(bxRight - 5f, y + 2f, bxRight, y + boxH - 2f, fillPaint(colInt))
      canvas.drawText("$cnt", bxRight - 14f, y + 24f, paint(style.textColor, 18f, bold = true, align = Paint.Align.RIGHT))
      canvas.drawText(label, bxRight - 14f, y + 42f, paint(style.muteColor, 11f, bold = true, align = Paint.Align.RIGHT))
    }
    if (summaryItems.isNotEmpty()) y += boxH + 18f

    fun ensureSpace(needed: Float) {
      if (y + needed > maxContentY) {
        newPage()
        y = 54f
      }
    }

    fun drawSectionHeader(name: String, countText: String, accentColor: Int) {
      ensureSpace(64f)
      val rect = RectF(left, y, right, y + 32f)
      canvas.drawRoundRect(rect, 8f, 8f, fillPaint(Color.parseColor("#F1F4F3")))
      canvas.drawRect(right - 6f, y + 2f, right, y + 30f, fillPaint(accentColor))
      canvas.drawText(name, right - 14f, y + 21f, paint(style.titleColor, 14.5f, bold = true, align = Paint.Align.RIGHT))
      canvas.drawText(countText, left + 12f, y + 21f, paint(style.muteColor, 12f, bold = true, align = Paint.Align.LEFT))
      y += 38f
    }

    secs.forEach { (type, list) ->
      drawSectionHeader(type.displayName(noteTypeTitles), "${list.size} نقطة", type.color.toArgb())
      val byLine = linkedMapOf<Int, MutableList<Pair<Int, PileNotes>>>()
      list.forEach { (coord, notes) ->
        byLine.getOrPut(coord.line) { mutableListOf() }.add(coord.col to notes)
      }
      byLine.forEach { (line, piles) ->
        val isExtLine = PilingConstants.isExteriorLine(line)
        val itemsText =
          piles.joinToString("   ·   ") { (col, notes) ->
            val det = PilingMath.formatArabicDetail(type, notes, siteDirections)
            if (det.isNotEmpty()) "P$col ($det)" else "P$col"
          }
        val labelReserved = if (isExtLine) 92f else 66f
        val textW = ((right - left) - labelReserved).toInt().coerceAtLeast(100)
        val tp =
          TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.textColor
            textSize = 12f
            typeface = tajawalBold
          }
        val staticLayout =
          StaticLayout.Builder.obtain(itemsText, 0, itemsText.length, tp, textW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(2f, 1.15f)
            .build()
        val rowH = maxOf(28f, staticLayout.height + 12f)
        ensureSpace(rowH)
        val lineCodeDisplay =
          PilingMath.formatLineCode(line, linePrefix) + if (isExtLine) " (Ext)" else ""
        canvas.drawText(
          lineCodeDisplay,
          right - 8f,
          y + 18f,
          paint(if (isExtLine) style.p6Dark else style.textColor, 12f, bold = true, align = Paint.Align.RIGHT),
        )
        canvas.save()
        canvas.translate(left + 4f, y + 5f)
        staticLayout.draw(canvas)
        canvas.restore()
        y += rowH
        canvas.drawLine(left, y, right, y, strokePaint(C_SUBTLE, 1f))
      }
      y += 10f
    }

    customSecs.forEach { (ct, list) ->
      val colInt = parseColorSafe(ct.colorHex, Color.parseColor("#0891B2"))
      drawSectionHeader(ct.name, "${list.size} نقطة", colInt)
      val byLine = linkedMapOf<Int, MutableList<Pair<Int, String>>>()
      list.forEach { (coord, notes) ->
        byLine.getOrPut(coord.line) { mutableListOf() }.add(coord.col to notes.customNotes[ct.id].orEmpty())
      }
      byLine.forEach { (line, piles) ->
        val isExtLine = PilingConstants.isExteriorLine(line)
        val itemsText =
          piles.joinToString("   ·   ") { (col, det) ->
            val trimmed = det.trim()
            if (trimmed.isNotEmpty()) "P$col ($trimmed)" else "P$col"
          }
        val labelReserved = if (isExtLine) 92f else 66f
        val textW = ((right - left) - labelReserved).toInt().coerceAtLeast(100)
        val tp =
          TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.textColor
            textSize = 12f
            typeface = tajawalBold
          }
        val staticLayout =
          StaticLayout.Builder.obtain(itemsText, 0, itemsText.length, tp, textW)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setLineSpacing(2f, 1.15f)
            .build()
        val rowH = maxOf(28f, staticLayout.height + 12f)
        ensureSpace(rowH)
        val lineCodeDisplay =
          PilingMath.formatLineCode(line, linePrefix) + if (isExtLine) " (Ext)" else ""
        canvas.drawText(
          lineCodeDisplay,
          right - 8f,
          y + 18f,
          paint(if (isExtLine) style.p6Dark else style.textColor, 12f, bold = true, align = Paint.Align.RIGHT),
        )
        canvas.save()
        canvas.translate(left + 4f, y + 5f)
        staticLayout.draw(canvas)
        canvas.restore()
        y += rowH
        canvas.drawLine(left, y, right, y, strokePaint(C_SUBTLE, 1f))
      }
      y += 10f
    }

    if (slopeLines.isNotEmpty()) {
      drawSectionHeader("درجات الميل — ${style.fixedSlopeLabel} بجوار رقم الخط و${style.actualSlopeLabel} بجوار السنتر (P7 Ext / P6)", "${slopeLines.size} خط", style.p6)
      val midX = (left + right) / 2f
      // Column legend bar for slope section
      ensureSpace(58f)
      val hdrRect = RectF(left, y, right, y + 22f)
      canvas.drawRoundRect(hdrRect, 5f, 5f, fillPaint(style.slopeHdr))
      canvas.drawText("الخط", right - 18f, y + 14.5f, paint(style.onSlopeHdr, 10f, bold = true, align = Paint.Align.RIGHT))
      canvas.drawText(style.fixedSlopeLabel, right - 122f, y + 14.5f, paint(style.onSlopeHdr, 10f, bold = true, align = Paint.Align.CENTER))
      canvas.drawText("السنتر · ${style.actualSlopeLabel}", midX - 8f, y + 14.5f, paint(style.onSlopeHdr, 10f, bold = true, align = Paint.Align.CENTER))
      y += 26f

      slopeLines.forEachIndexed { idx, line ->
        ensureSpace(32f)
        val isExtLine = PilingConstants.isExteriorLine(line)
        val centerCol = scope.centerFor(line)
        val sv = fixedSlopeRow?.values?.getOrNull(line - 1)
        val sd = fixedSlopeRow?.directions?.getOrNull(line - 1)
        val act = rowActualSlopes[line]

        if (idx % 2 == 1) {
          canvas.drawRect(left, y, right, y + 28f, fillPaint(C_ROW_ALT))
        }

        val lineCodeDisplay =
          PilingMath.formatLineCode(line, linePrefix) + if (isExtLine) " (Ext)" else ""
        canvas.drawText(
          lineCodeDisplay,
          right - 10f,
          y + 18.5f,
          paint(if (isExtLine) style.p6Dark else style.textColor, 12f, bold = true, align = Paint.Align.RIGHT),
        )

        // Fixed slope split-card right next to line code
        if (sv != null) {
          val fr = RectF(right - 168f, y + 3.5f, right - 76f, y + 24.5f)
          drawFixedSlopePill(canvas, fr, sv, sd, style, fontSize = 9.5f, siteDirections = siteDirections)
        }

        // Center pile custom color axis badge (P7 for Exterior 1..3, P6 for 4..54) + Actual slope split-card
        if (act != null && (act.v.isNotBlank() || act.rel.isNotBlank())) {
          val centerBox = RectF(midX - 86f, y + 2.5f, midX + 70f, y + 25.5f)
          canvas.drawRoundRect(centerBox, 6f, 6f, fillPaint(style.p6Bg))
          canvas.drawRoundRect(centerBox, 6f, 6f, strokePaint(style.p6Border, 0.9f))

          val arLeft =
            if (centerCol > 0) {
              val centerRect = RectF(midX - 80f, y + 5f, midX - 48f, y + 23f)
              canvas.drawRoundRect(centerRect, 5f, 5f, fillPaint(style.p6))
              canvas.drawText("P$centerCol", centerRect.centerX(), y + 17.8f, paint(style.p6OnFill, 10f, bold = true, align = Paint.Align.CENTER))
              centerRect.right + 6f
            } else centerBox.left + 5f

          val ar = RectF(arLeft, y + 4.5f, centerBox.right - 5f, y + 23.5f)
          drawActualSlopePill(canvas, ar, act, fontSize = 9.5f)
        }

        y += 28f
        canvas.drawLine(left, y, right, y, strokePaint(C_SUBTLE, 1f))
      }
    }

    val footerPaintL = paint(style.muteColor, 11f, bold = true, align = Paint.Align.LEFT)
    val footerPaintR = paint(style.muteColor, 11f, bold = true, align = Paint.Align.RIGHT)
    val yLine = PAGE_H - 42f
    canvas.drawLine(30f, yLine, PAGE_W - 30f, yLine, strokePaint(C_LINE, 1f))
    canvas.drawText("${style.reportTitle} · $title | $date", 30f, PAGE_H - 22f, footerPaintL)
    canvas.drawText("صفحة $pageNumber من $pageNumber", PAGE_W - 30f, PAGE_H - 22f, footerPaintR)
    target.endCurrentPage()
    return true
  }

  // ==================== 2. MATRIX SHEET ====================
  private fun drawMatrix(
    target: PageTarget,
    block: String,
    row: Int,
    rowCells: Map<PointCoord, PileNotes>,
    rowActualSlopes: Map<Int, CenterSlopeActual>,
    fixedSlopeRow: SlopeRowData?,
    linePrefix: String,
    style: ResolvedReportStyle,
    customCommentTypes: List<CustomCommentType>,
    noteTypeTitles: Map<String, String>,
    siteDirections: SiteDirections,
    scope: ReportScope,
  ): Boolean {
    var minLine = 999
    var maxLine = 0
    val counts = mutableMapOf<NoteType, Int>()
    val customCounts = mutableMapOf<String, Int>()
    val orderedCustom = resolveOrderedCustomTypes(customCommentTypes, rowCells)
    val customColorMap =
      orderedCustom.associate { it.id to parseColorSafe(it.colorHex, Color.parseColor("#0891B2")) }
    val customObjMap = orderedCustom.associateBy { it.id }

    rowCells.forEach { (coord, notes) ->
      if (notes.hasAnyComment()) {
        minLine = minOf(minLine, coord.line)
        maxLine = maxOf(maxLine, coord.line)
        notes.activeNoteTypes().filter { scope.noteVisible(it) }.forEach { t -> counts[t] = (counts[t] ?: 0) + 1 }
        notes.customNotes.keys.filter { scope.customVisible(it) }.forEach { cid -> customCounts[cid] = (customCounts[cid] ?: 0) + 1 }
      }
    }
    val hasSlope = fixedSlopeRow != null
    val hasAct = rowActualSlopes.values.any { it.v.isNotBlank() || it.rel.isNotBlank() }
    val hasCenterSlope = hasSlope || hasAct
    if (maxLine == 0 && !hasCenterSlope) return false
    if (hasCenterSlope) {
      minLine = 1
      maxLine = PilingConstants.LINES
    }

    val lpp = 27
    val totalPages = ((maxLine - minLine) / lpp) + 1
    val date = PilingMath.todayFormatted()
    val title = "$block - R$row"

    for (pageIdx in 0 until totalPages) {
      val c = target.startNewPage(pageIdx + 1)
      val s0 = minLine + pageIdx * lpp
      val e0 = minOf(maxLine, s0 + lpp - 1)
      val rangeLabel =
        "${PilingMath.formatLineCode(s0, linePrefix)} – ${PilingMath.formatLineCode(e0, linePrefix)} · 🕐 ${PilingMath.nowTimeFormatted()} · $date"
      drawMatrixStyleHeader(c, style.reportTitle, title, rangeLabel, style)

      // Legend pills
      var lx = PAGE_W - 30f
      var ly = 86f
      val legendItems =
        NoteType.entries
          .filter { scope.noteVisible(it) && (counts[it] ?: 0) > 0 }
          .map { Triple(it.displayName(noteTypeTitles), counts[it] ?: 0, it.color.toArgb()) } +
          orderedCustom
            .filter { scope.customVisible(it.id) && (customCounts[it.id] ?: 0) > 0 }
            .map { ct ->
              Triple(ct.name, customCounts[ct.id] ?: 0, customColorMap[ct.id] ?: Color.parseColor("#0891B2"))
            }
      legendItems.forEach { (name, cnt, colInt) ->
        val label = "$name $cnt"
        val w = paint(style.textColor, 10f, bold = true).measureText(label) + 26f
        if (lx - w < 30f) {
          lx = PAGE_W - 30f
          ly += 20f
        }
        val r = RectF(lx - w, ly, lx, ly + 17f)
        c.drawRoundRect(r, 9f, 9f, fillPaint(Color.WHITE))
        c.drawRoundRect(r, 9f, 9f, strokePaint(C_LINE, 1f))
        c.drawCircle(lx - 10f, ly + 8.5f, 4.5f, fillPaint(colInt))
        c.drawText(label, lx - 18f, ly + 12.2f, paint(style.textColor, 9.8f, bold = true, align = Paint.Align.RIGHT))
        lx -= (w + 6f)
      }

      val pageHasExt = (s0..e0).any { PilingConstants.isExteriorLine(it) }
      val pageCols = if (pageHasExt) PilingConstants.MAX_COLS else PilingConstants.COLS
      val tableTop = ly + 24f
      val tableLeft = 30f
      val tableRight = PAGE_W - 30f
      val lineColW = 38f
      val fixedSlopeColW = if (hasSlope) 54f else 0f
      val actualSlopeColW = if (hasAct) 56f else 0f
      val pileColW = (tableRight - tableLeft - lineColW - fixedSlopeColW - actualSlopeColW) / pageCols
      val headerH = 26f
      val rowH = 31f
      val rowCount = e0 - s0 + 1
      val tableBottom = tableTop + headerH + rowCount * rowH

      val fixedSlopeColLeft = tableLeft + lineColW
      fun pileColLeft(col: Int): Float {
        val base = fixedSlopeColLeft + fixedSlopeColW + (col - 1) * pileColW
        return if (hasAct && col > PilingConstants.MID) base + actualSlopeColW else base
      }
      val actualSlopeColLeft = pileColLeft(PilingConstants.MID) + pileColW

      // Continuous track backgrounds for Fixed Slope & Actual Slope columns; per-row highlight handles center P7 vs P6
      if (hasSlope) {
        c.drawRect(fixedSlopeColLeft, tableTop + headerH, fixedSlopeColLeft + fixedSlopeColW, tableBottom, fillPaint(style.slopeTrack))
      }
      if (hasAct) {
        c.drawRect(actualSlopeColLeft, tableTop + headerH, actualSlopeColLeft + actualSlopeColW, tableBottom, fillPaint(style.p6Bg))
      }

      // Table Header
      c.drawRect(tableLeft, tableTop, tableLeft + lineColW, tableTop + headerH, fillPaint(style.headerBg))
      c.drawText("خط", tableLeft + lineColW / 2f, tableTop + 17f, paint(style.onHeaderBg, 11f, bold = true, align = Paint.Align.CENTER))
      if (hasSlope) {
        c.drawRect(fixedSlopeColLeft, tableTop, fixedSlopeColLeft + fixedSlopeColW, tableTop + headerH, fillPaint(style.slopeHdr))
        c.drawRect(fixedSlopeColLeft, tableTop, fixedSlopeColLeft + fixedSlopeColW, tableTop + 2.5f, fillPaint(C_SLOPE_N))
        c.drawText(style.fixedSlopeLabel, fixedSlopeColLeft + fixedSlopeColW / 2f, tableTop + 17.5f, paint(style.onSlopeHdr, 10f, bold = true, align = Paint.Align.CENTER))
        c.drawLine(fixedSlopeColLeft, tableTop, fixedSlopeColLeft, tableBottom, strokePaint(style.slopeBorder, 1f))
        c.drawLine(fixedSlopeColLeft + fixedSlopeColW, tableTop, fixedSlopeColLeft + fixedSlopeColW, tableBottom, strokePaint(style.slopeBorder, 1.2f))
      }
      for (col in 1..pageCols) {
        val x0 = pileColLeft(col)
        val isStdMid = col == PilingConstants.MID
        val isExtMidHdr = pageHasExt && col == PilingConstants.EXTERIOR_MID
        val isExtOnlyHdr = col > PilingConstants.COLS
        val colHdrFill =
          when {
            isStdMid -> style.p6
            isExtMidHdr -> style.p6Dark
            else -> style.headerBg
          }
        val colHdrText =
          when {
            isStdMid -> style.p6OnFill
            isExtMidHdr -> style.p6OnDark
            isExtOnlyHdr -> style.accent
            else -> style.onHeaderBg
          }
        c.drawRect(x0, tableTop, x0 + pileColW, tableTop + headerH, fillPaint(colHdrFill))
        c.drawText(
          "P$col",
          x0 + pileColW / 2f,
          tableTop + 17f,
          paint(colHdrText, if (pageCols == 12) 10.2f else 11f, bold = true, align = Paint.Align.CENTER),
        )
        c.drawLine(x0, tableTop, x0, tableBottom, strokePaint(if (isStdMid || isExtMidHdr) style.p6Border else Color.parseColor("#E3E9E7"), if (isStdMid || isExtMidHdr) 1.1f else 0.8f))
      }
      if (hasAct) {
        c.drawRect(actualSlopeColLeft, tableTop, actualSlopeColLeft + actualSlopeColW, tableTop + headerH, fillPaint(style.p6Dark))
        c.drawRect(actualSlopeColLeft, tableTop, actualSlopeColLeft + actualSlopeColW, tableTop + 2.5f, fillPaint(style.p6Border))
        c.drawText(
          style.actualSlopeLabel,
          actualSlopeColLeft + actualSlopeColW / 2f,
          tableTop + 17.5f,
          paint(style.p6OnDark, 10f, bold = true, align = Paint.Align.CENTER),
        )
        c.drawLine(actualSlopeColLeft, tableTop, actualSlopeColLeft, tableBottom, strokePaint(style.p6Border, 1f))
        c.drawLine(actualSlopeColLeft + actualSlopeColW, tableTop, actualSlopeColLeft + actualSlopeColW, tableBottom, strokePaint(style.p6Border, 1.2f))
      }

      // Rows
      for (lineIdx in 0 until rowCount) {
        val l = s0 + lineIdx
        val isExtLine = PilingConstants.isExteriorLine(l)
        val rowCols = PilingConstants.colsForLine(l)
        val rowCenter = scope.centerFor(l)
        val y0 = tableTop + headerH + lineIdx * rowH
        val y1 = y0 + rowH
        val lineCode = PilingMath.formatLineCode(l, linePrefix)
        val lineFont = if (lineCode.length > 3) 9f else 11f
        c.drawRect(tableLeft, y0, tableLeft + lineColW, y1, fillPaint(if (isExtLine) style.p6Bg else C_HEADER_BG))
        c.drawText(
          lineCode,
          tableLeft + lineColW / 2f,
          y0 + if (isExtLine) 15f else 19.5f,
          paint(if (isExtLine) style.p6Dark else style.textColor, lineFont, bold = true, align = Paint.Align.CENTER),
        )
        if (isExtLine) {
          c.drawText(
            "Ext",
            tableLeft + lineColW / 2f,
            y0 + 25.5f,
            paint(style.p6Dark, 7.2f, bold = true, align = Paint.Align.CENTER),
          )
        }

        // Shade row-specific center pile (P7 for Exterior 1..3, P6 for 4..54) and N/A col 12 on standard lines
        if (rowCenter > 0) {
          val rowCenterLeft = pileColLeft(rowCenter)
          c.drawRect(rowCenterLeft, y0, rowCenterLeft + pileColW, y1, fillPaint(style.p6Bg))
        }
        if (pageCols > rowCols) {
          for (col in (rowCols + 1)..pageCols) {
            val x0 = pileColLeft(col)
            c.drawRect(x0, y0, x0 + pileColW, y1, fillPaint(Color.parseColor("#F1F5F9")))
            c.drawText("–", x0 + pileColW / 2f, y0 + 19f, paint(style.muteColor, 10f, bold = true, align = Paint.Align.CENTER))
          }
        }

        if (hasSlope) {
          val sv = fixedSlopeRow.values.getOrNull(l - 1)
          val sd = fixedSlopeRow.directions.getOrNull(l - 1)
          drawFixedSlopePill(
            c = c,
            slotRect = RectF(fixedSlopeColLeft + 3f, y0 + 5f, fixedSlopeColLeft + fixedSlopeColW - 3f, y1 - 5f),
            sv = sv,
            sd = sd,
            style = style,
            fontSize = 8.6f,
            siteDirections = siteDirections,
          )
        }

        for (col in 1..rowCols) {
          val x0 = pileColLeft(col)
          val notes = rowCells[PointCoord(l, col)]
          if (notes != null && notes.hasAnyComment()) {
            val chips =
              notes.activeNoteTypes().filter { scope.noteVisible(it) }.map { t ->
                PilingMath.matrixTokenLabel(t, notes, siteDirections) to t.color.toArgb()
              } +
                notes.customNotes.entries.filter { scope.customVisible(it.key) }.map { (cid, valStr) ->
                  val ct = customObjMap[cid]
                  val sym = ct?.symbol?.ifBlank { ct.name.take(2) } ?: "★"
                  val label = if (valStr.isNotBlank()) "$sym ${valStr.trim()}" else (ct?.name?.take(5) ?: sym)
                  label to (customColorMap[cid] ?: Color.parseColor("#0891B2"))
                }
            if (chips.isNotEmpty()) {
              val show = if (chips.size > 2) chips.take(2) else chips
              val chipH = 12f
              val totalChipsH = show.size * chipH + (show.size - 1) * 2f
              var cy = y0 + (rowH - totalChipsH) / 2f
              show.forEach { (label, tc) ->
                val bg = Color.argb(34, Color.red(tc), Color.green(tc), Color.blue(tc))
                val cr = RectF(x0 + 2.5f, cy, x0 + pileColW - 2.5f, cy + chipH)
                c.drawRoundRect(cr, 3f, 3f, fillPaint(bg))
                c.drawRoundRect(cr, 3f, 3f, strokePaint(tc, 0.9f))
                c.drawText(label, cr.centerX(), cy + 9.2f, paint(tc, if (pageCols == 12) 7.6f else 8.2f, bold = true, align = Paint.Align.CENTER))
                cy += chipH + 2f
              }
            }
          }
        }

        if (hasAct) {
          drawActualSlopePill(
            c = c,
            slotRect = RectF(actualSlopeColLeft + 3f, y0 + 5f, actualSlopeColLeft + actualSlopeColW - 3f, y1 - 5f),
            act = rowActualSlopes[l],
            fontSize = 8.6f,
          )
        }

        val sepColor =
          when {
            l == PilingConstants.EXTERIOR_LINES_MAX -> style.p6
            l % 5 == 0 -> Color.parseColor("#7D8E96")
            else -> Color.parseColor("#E3E9E7")
          }
        val sepW = if (l == PilingConstants.EXTERIOR_LINES_MAX || l % 5 == 0) 1.6f else 0.8f
        c.drawLine(tableLeft, y1, tableRight, y1, strokePaint(sepColor, sepW))
      }

      c.drawRoundRect(RectF(tableLeft, tableTop, tableRight, tableBottom), 6f, 6f, strokePaint(style.headerBg, 1.5f))
      drawFooter(c, title, date, pageIdx + 1, totalPages, style)
      target.endCurrentPage()
    }
    return true
  }

  private fun drawShiftBadge(
    c: Canvas,
    centerX: Float,
    top: Float,
    bottom: Float,
    maxW: Float,
    text: String,
    baseFontSize: Float,
  ) {
    val shiftBg = Color.parseColor("#FCE7F3")
    val shiftBorder = Color.parseColor("#D6336C")
    val shiftInk = Color.parseColor("#9D174D")
    var fs = baseFontSize
    val p = paint(shiftInk, fs, bold = true, align = Paint.Align.CENTER)
    val measured = p.measureText(text)
    if (measured + 4f > maxW && measured > 0f) {
      fs = (fs * ((maxW - 4f).coerceAtLeast(8f) / measured)).coerceAtLeast(5.2f)
      p.textSize = fs
    }
    val w = (p.measureText(text) + 5f).coerceAtMost(maxW.coerceAtLeast(14f))
    val r = RectF(centerX - w / 2f, top, centerX + w / 2f, bottom)
    c.drawRoundRect(r, 3f, 3f, fillPaint(shiftBg))
    c.drawRoundRect(r, 3f, 3f, strokePaint(shiftBorder, 0.8f))
    c.drawText(text, r.centerX(), r.centerY() + fs * 0.34f, p)
  }

  // ==================== 3. DISTANCES ====================
  private fun drawDistances(
    target: PageTarget,
    block: String,
    row: Int,
    rowCells: Map<PointCoord, PileNotes>,
    rowActualSlopes: Map<Int, CenterSlopeActual>,
    fixedSlopeRow: SlopeRowData?,
    limits: Map<Int, DistanceLimit>,
    exteriorLimits: Map<Int, DistanceLimit>,
    linePrefix: String,
    style: ResolvedReportStyle,
    siteDirections: SiteDirections,
    scope: ReportScope,
  ): Boolean {
    val gaps = mutableMapOf<String, String>()
    val far = mutableListOf<Triple<Int, Pair<Int, Int>, String>>()
    val linesSet = sortedSetOf<Int>()
    var distCommentsCount = 0

    rowCells.forEach { (coord, notes) ->
      if (notes.dist != null) {
        linesSet.add(coord.line)
        distCommentsCount++
      }
      val ld = notes.lineDist ?: return@forEach
      val v = ld.v.trim()
      if (v.isEmpty()) return@forEach
      if (kotlin.math.abs(ld.to - coord.col) == 1) {
        val g = "${coord.line}|${minOf(coord.col, ld.to)}"
        linesSet.add(coord.line)
        if (!gaps.containsKey(g) || ld.to > coord.col) gaps[g] = v
      } else {
        far.add(Triple(coord.line, (coord.col to ld.to), v))
      }
    }

    val total = gaps.size + far.size
    if (total == 0 && distCommentsCount == 0) return false

    val hasSlope = fixedSlopeRow != null
    val hasAct = rowActualSlopes.values.any { it.v.isNotBlank() || it.rel.isNotBlank() }

    val c = target.startNewPage(1)
    val date = PilingMath.todayFormatted()
    val title = "$block - R$row"
    drawMatrixStyleHeader(c, style.reportTitle, title, "$date · 🕐 ${PilingMath.nowTimeFormatted()}", style)

    // Summary badge
    val pStat = paint(style.textColor, 11f, bold = true, align = Paint.Align.RIGHT)
    val statText =
      if (distCommentsCount > 0) "عدد المسافات المسجلة: $total · تعليقات التحريك: $distCommentsCount"
      else "عدد المسافات المسجلة: $total"
    c.drawText(statText, PAGE_W - 30f, 98f, pStat)

    val ls = linesSet.toList()
    val hasExtInDistances = ls.any { PilingConstants.isExteriorLine(it) }
    val maxCols = if (hasExtInDistances) PilingConstants.MAX_COLS else PilingConstants.COLS
    val n = maxOf(ls.size, 1)
    val hdrH = 22f
    val topBarY = 108f
    val rowsTopY = topBarY + hdrH + 4f
    val avail = 1123 - rowsTopY.toInt() - 62 - if (far.isNotEmpty()) 48 else 0
    val rh = (avail.toFloat() / n).coerceIn(15f, if (distCommentsCount > 0) 36f else 30f)
    val fs = if (rh >= 26f) 11.5f else if (rh >= 20f) 10.5f else 8.8f

    val left = 30f
    val right = PAGE_W - 30f
    val labelW = 36f
    val fixedSlopeW = if (hasSlope) 50f else 0f
    val fixedPad = if (hasSlope) 5f else 0f
    val actualSlopeW = if (hasAct) 54f else 0f
    val pillW = if (maxCols == 12) 23f else 25f
    val pilesStart = left + labelW + fixedSlopeW + fixedPad
    val spanW = right - pilesStart - actualSlopeW
    val gapW = (spanW - maxCols * pillW) / (maxCols - 1)

    fun pillLeft(col: Int): Float {
      val base = pilesStart + (col - 1) * (pillW + gapW)
      return if (hasAct && col > PilingConstants.MID) base + actualSlopeW else base
    }

    val rowsBottomY = rowsTopY + ls.size * rh
    val fixedTrackLeft = left + labelW
    val actualTrackLeft = pillLeft(PilingConstants.MID) + pillW + 2f
    val actualTrackRight = actualTrackLeft + (actualSlopeW - 4f).coerceAtLeast(0f)

    // Continuous slope track shading
    if (hasSlope) {
      c.drawRect(fixedTrackLeft - 1.5f, rowsTopY, fixedTrackLeft + fixedSlopeW + 1.5f, rowsBottomY, fillPaint(style.slopeTrack))
      c.drawLine(fixedTrackLeft + fixedSlopeW + 1.5f, rowsTopY, fixedTrackLeft + fixedSlopeW + 1.5f, rowsBottomY, strokePaint(style.slopeBorder, 0.9f))
    }

    // Executive dark header bar for Distances
    c.drawRoundRect(RectF(left, topBarY, right, topBarY + hdrH), 6f, 6f, fillPaint(style.headerBg))
    c.drawText("خط", left + labelW / 2f, topBarY + 15f, paint(style.onHeaderBg, 10f, bold = true, align = Paint.Align.CENTER))
    if (hasSlope) {
      c.drawRect(fixedTrackLeft - 1f, topBarY, fixedTrackLeft + fixedSlopeW + 1f, topBarY + hdrH, fillPaint(style.slopeHdr))
      c.drawRect(fixedTrackLeft - 1f, topBarY, fixedTrackLeft + fixedSlopeW + 1f, topBarY + 2.5f, fillPaint(C_SLOPE_N))
      c.drawText(style.fixedSlopeLabel, fixedTrackLeft + fixedSlopeW / 2f, topBarY + 15f, paint(style.onSlopeHdr, 9.5f, bold = true, align = Paint.Align.CENTER))
    }
    for (col in 1..maxCols) {
      val px = pillLeft(col)
      val isStdMid = col == PilingConstants.MID
      val isExtMidHdr = hasExtInDistances && col == PilingConstants.EXTERIOR_MID
      val isExtOnlyHdr = col > PilingConstants.COLS
      if (isStdMid) {
        c.drawRoundRect(RectF(px - 1f, topBarY + 2f, px + pillW + 1f, topBarY + hdrH - 2f), 5f, 5f, fillPaint(style.p6))
      } else if (isExtMidHdr) {
        c.drawRoundRect(RectF(px - 1f, topBarY + 2f, px + pillW + 1f, topBarY + hdrH - 2f), 5f, 5f, fillPaint(style.p6Dark))
      }
      val hdrTxtColor =
        when {
          isStdMid -> style.p6OnFill
          isExtMidHdr -> style.p6OnDark
          isExtOnlyHdr -> style.accent
          else -> style.onHeaderBg
        }
      c.drawText("P$col", px + pillW / 2f, topBarY + 15f, paint(hdrTxtColor, if (maxCols == 12) 8.8f else 9.5f, bold = true, align = Paint.Align.CENTER))
    }
    if (hasAct) {
      c.drawRoundRect(RectF(actualTrackLeft, topBarY + 2f, actualTrackRight, topBarY + hdrH - 2f), 5f, 5f, fillPaint(style.p6Dark))
      c.drawText(style.actualSlopeLabel, (actualTrackLeft + actualTrackRight) / 2f, topBarY + 15f, paint(style.p6OnDark, 9.5f, bold = true, align = Paint.Align.CENTER))
    }

    var y = rowsTopY
    ls.forEach { l ->
      val isExtLine = PilingConstants.isExteriorLine(l)
      val rowCols = PilingConstants.colsForLine(l)
      val rowCenter = scope.centerFor(l)
      val lineLimits = if (isExtLine) exteriorLimits else limits
      val gapMovesMap = resolveLineGapDistMoves(l, rowCells, gaps, lineLimits, siteDirections)
      if (hasAct && rowCenter > 0) {
        val rcLeft = pillLeft(rowCenter)
        val tLeft = if (rowCenter == PilingConstants.EXTERIOR_MID) actualTrackLeft - 2f else rcLeft - 2f
        val tRight = if (rowCenter == PilingConstants.EXTERIOR_MID) rcLeft + pillW + 2f else actualTrackRight + 2f
        c.drawRect(tLeft, y, tRight, y + rh, fillPaint(style.p6Bg))
      }

      val lineCode = PilingMath.formatLineCode(l, linePrefix)
      val lineFont = if (lineCode.length > 3) maxOf(7.2f, fs - 1.8f) else fs
      c.drawText(
        if (isExtLine) "$lineCode·E" else lineCode,
        left + 2f,
        y + rh * 0.68f,
        paint(if (isExtLine) style.p6Dark else style.textColor, lineFont, bold = true, align = Paint.Align.LEFT),
      )

      if (hasSlope) {
        val sv = fixedSlopeRow.values.getOrNull(l - 1)
        val sd = fixedSlopeRow.directions.getOrNull(l - 1)
        drawFixedSlopePill(
          c = c,
          slotRect = RectF(fixedTrackLeft, y + 1.5f, fixedTrackLeft + fixedSlopeW, y + rh - 1.5f),
          sv = sv,
          sd = sd,
          style = style,
          fontSize = if (rh >= 20f) 8.2f else 7.1f,
          siteDirections = siteDirections,
        )
      }

      for (col in 1..rowCols) {
        val px = pillLeft(col)
        val py = y + 2f
        val pr = RectF(px, py, px + pillW, y + rh - 2f)
        val isMid = col == rowCenter
        if (col < rowCols) {
          val gx0 = px + pillW
          val gx1 = pillLeft(col + 1)
          val distAreaStart = if (hasAct && col == PilingConstants.MID) gx0 + actualSlopeW else gx0
          val v = gaps["$l|$col"]
          val st = PilingMath.distStatus(v, col, lineLimits, colsCount = rowCols)
          val gapMoves = gapMovesMap[col].orEmpty()
          val lineColor =
            when (st) {
              DistStatus.OK -> C_OK
              DistStatus.LOW, DistStatus.HIGH -> C_BAD
              DistStatus.NONE -> Color.parseColor("#C9D3D0")
            }
          val lineW = if (st == DistStatus.NONE) 1f else 2f
          val distCenterX = (distAreaStart + gx1) / 2f
          val lineY = if (gapMoves.isNotEmpty()) (y + rh * 0.72f) else (y + rh / 2f)
          c.drawLine(distAreaStart, lineY, gx1, lineY, strokePaint(lineColor, lineW))
          val text = v ?: "–"
          val fg =
            when (st) {
              DistStatus.OK -> C_OK
              DistStatus.LOW, DistStatus.HIGH -> C_BAD
              DistStatus.NONE -> Color.parseColor("#B6C2C0")
            }
          val bg =
            when (st) {
              DistStatus.OK -> C_OK_BG
              DistStatus.LOW, DistStatus.HIGH -> C_BAD_BG
              DistStatus.NONE -> Color.WHITE
            }
          val baseDistFs = if (maxCols == 12) (fs - 1.8f).coerceAtLeast(6.8f) else (fs - 1.2f)
          val distFs = if (gapMoves.isNotEmpty()) minOf(baseDistFs, (rh * 0.28f).coerceAtLeast(6.0f)) else baseDistFs
          val tw = paint(fg, distFs, bold = true).measureText(text) + 4f
          val tr =
            if (gapMoves.isNotEmpty()) {
              RectF(distCenterX - tw / 2f, y + rh * 0.48f, distCenterX + tw / 2f, y + rh - 1.5f)
            } else {
              RectF(distCenterX - tw / 2f, y + 3f, distCenterX + tw / 2f, y + rh - 3f)
            }
          c.drawRoundRect(tr, 4f, 4f, fillPaint(bg))
          c.drawText(
            text,
            tr.centerX(),
            tr.centerY() + distFs * 0.34f,
            paint(fg, distFs, bold = true, align = Paint.Align.CENTER),
          )
          if (gapMoves.isNotEmpty()) {
            val shiftText = gapMoves.joinToString(" · ") { (mc, md) -> formatGapShiftBadge(mc, md, siteDirections) }
            val shiftTop = y + 1.2f
            val shiftBot = (y + rh * 0.44f).coerceAtLeast(shiftTop + 7.2f)
            val maxShiftW = (gx1 - distAreaStart + 6f).coerceAtLeast(24f)
            val shiftFs = (rh * 0.23f).coerceIn(5.6f, 7.6f)
            drawShiftBadge(c, distCenterX, shiftTop, shiftBot, maxShiftW, shiftText, shiftFs)
          }
        }

        c.drawRoundRect(pr, pr.height() / 2f, pr.height() / 2f, fillPaint(if (isMid) style.p6 else style.headerBg))
        c.drawText(
          "P$col",
          pr.centerX(),
          pr.centerY() + fs * 0.34f,
          paint(if (isMid) style.p6OnFill else style.onHeaderBg, (fs - 1.2f).coerceAtLeast(7f), bold = true, align = Paint.Align.CENTER),
        )

        if (hasAct && isMid) {
          drawActualSlopePill(
            c = c,
            slotRect = RectF(actualTrackLeft, y + 1.5f, actualTrackRight, y + rh - 1.5f),
            act = rowActualSlopes[l],
            fontSize = if (rh >= 20f) 8.2f else 7.1f,
          )
        }
      }
      y += rh
      c.drawLine(left, y, right, y, strokePaint(Color.parseColor("#EEF2F1"), 1f))
    }

    if (far.isNotEmpty()) {
      val farText =
        "مسافات غير متجاورة: " +
          far.joinToString(" · ") { (l, ab, v) ->
            "${PilingMath.formatLineCode(l, linePrefix)}: P${ab.first}→P${ab.second} = $v م"
          }
      c.drawText(farText, right, y + 22f, paint(style.muteColor, 11f, bold = true, align = Paint.Align.RIGHT))
    }

    drawFooter(c, title, date, 1, 1, style)
    target.endCurrentPage()
    return true
  }

  private fun drawAlignmentDirectionArrow(
    c: Canvas,
    x: Float,
    cy: Float,
    pointsUp: Boolean,
    colorInt: Int,
  ) {
    val halfStem = 6.2f
    val headSize = 3.8f
    val haloPaint = strokePaint(Color.WHITE, 3.6f).apply { strokeCap = Paint.Cap.ROUND }
    val linePaint = strokePaint(colorInt, 1.9f).apply { strokeCap = Paint.Cap.ROUND }
    val tipY = if (pointsUp) cy - halfStem else cy + halfStem
    val tailY = if (pointsUp) cy + halfStem else cy - halfStem
    c.drawLine(x, tailY, x, tipY, haloPaint)
    c.drawLine(x, tailY, x, tipY, linePaint)
    val headPath =
      android.graphics.Path().apply {
        if (pointsUp) {
          moveTo(x, tipY - 1.5f)
          lineTo(x - headSize, tipY + headSize + 0.5f)
          lineTo(x + headSize, tipY + headSize + 0.5f)
        } else {
          moveTo(x, tipY + 1.5f)
          lineTo(x - headSize, tipY - headSize - 0.5f)
          lineTo(x + headSize, tipY - headSize - 0.5f)
        }
        close()
      }
    c.drawPath(headPath, strokePaint(Color.WHITE, 1.8f))
    c.drawPath(headPath, fillPaint(colorInt))
  }

  // ==================== 4. CIRCLES & DISTANCES ====================
  private fun drawCircles(
    target: PageTarget,
    block: String,
    row: Int,
    rowCells: Map<PointCoord, PileNotes>,
    rowActualSlopes: Map<Int, CenterSlopeActual>,
    fixedSlopeRow: SlopeRowData?,
    limits: Map<Int, DistanceLimit>,
    exteriorLimits: Map<Int, DistanceLimit>,
    linePrefix: String,
    style: ResolvedReportStyle,
    customCommentTypes: List<CustomCommentType>,
    noteTypeTitles: Map<String, String>,
    siteDirections: SiteDirections,
    scope: ReportScope,
  ): Boolean {
    val gaps = mutableMapOf<String, String>()
    val counts = mutableMapOf<NoteType, Int>()
    val customCounts = mutableMapOf<String, Int>()
    val orderedCustom = resolveOrderedCustomTypes(customCommentTypes, rowCells)
    val customColorMap =
      orderedCustom.associate { it.id to parseColorSafe(it.colorHex, Color.parseColor("#0891B2")) }
    var anyCell = false

    rowCells.forEach { (coord, notes) ->
      if (!notes.isCompletelyEmpty()) {
        if (notes.hasAnyComment()) anyCell = true
        notes.activeNoteTypes().filter { scope.noteVisible(it) }.forEach { t -> counts[t] = (counts[t] ?: 0) + 1 }
        notes.customNotes.keys.filter { scope.customVisible(it) }.forEach { cid -> customCounts[cid] = (customCounts[cid] ?: 0) + 1 }
        notes.lineDist?.let { ld ->
          val dv = ld.v.trim()
          if (dv.isNotEmpty() && kotlin.math.abs(ld.to - coord.col) == 1) {
            val g = "${coord.line}|${minOf(coord.col, ld.to)}"
            if (!gaps.containsKey(g) || ld.to > coord.col) gaps[g] = dv
          }
        }
      }
    }

    val hasSlope = fixedSlopeRow != null
    val hasAct = rowActualSlopes.values.any { it.v.isNotBlank() || it.rel.isNotBlank() }
    if (!anyCell && !hasSlope && !hasAct && gaps.isEmpty()) return false

    val lpp = 27
    val totalPages = ((PilingConstants.LINES - 1) / lpp) + 1
    val date = PilingMath.todayFormatted()
    val title = "$block - R$row"

    for (pageIdx in 0 until totalPages) {
      val c = target.startNewPage(pageIdx + 1)
      val s0 = pageIdx * lpp + 1
      val e0 = minOf(PilingConstants.LINES, s0 + lpp - 1)
      val pageHasExt = (s0..e0).any { PilingConstants.isExteriorLine(it) }
      val pageCols = if (pageHasExt) PilingConstants.MAX_COLS else PilingConstants.COLS
      val layout = computeCirclesLayout(hasFixed = hasSlope, hasActual = hasAct, colsCount = pageCols)
      val rangeLabel =
        "${PilingMath.formatLineCode(s0, linePrefix)} – ${PilingMath.formatLineCode(e0, linePrefix)} · 🕐 ${PilingMath.nowTimeFormatted()} · $date"
      drawMatrixStyleHeader(c, style.reportTitle, title, rangeLabel, style)

      // Legend
      var lx = PAGE_W - 30f
      var ly = 84f
      val legendItems =
        NoteType.entries
          .filter { scope.noteVisible(it) && (counts[it] ?: 0) > 0 }
          .map { Triple(it.displayName(noteTypeTitles), counts[it] ?: 0, it.color.toArgb()) } +
          orderedCustom
            .filter { scope.customVisible(it.id) && (customCounts[it.id] ?: 0) > 0 }
            .map { ct ->
              Triple(ct.name, customCounts[ct.id] ?: 0, customColorMap[ct.id] ?: Color.parseColor("#0891B2"))
            }
      legendItems.forEach { (name, cnt, colInt) ->
        val label = "$name $cnt"
        val w = paint(style.textColor, 11.5f, bold = true).measureText(label) + 32f
        if (lx - w < 30f) {
          lx = PAGE_W - 30f
          ly += 22f
        }
        val r = RectF(lx - w, ly, lx, ly + 20f)
        c.drawRoundRect(r, 10f, 10f, fillPaint(Color.WHITE))
        c.drawRoundRect(r, 10f, 10f, strokePaint(C_LINE, 1.2f))
        c.drawCircle(lx - 12f, ly + 10f, 6.5f, fillPaint(colInt))
        c.drawText(label, lx - 22f, ly + 14f, paint(style.textColor, 11f, bold = true, align = Paint.Align.RIGHT))
        lx -= (w + 7f)
      }

      val topY = ly + 24f
      val left = 30f
      val right = PAGE_W - 30f
      val cpSize = layout.circleSize
      val radius = cpSize / 2f
      val actualColW = if (hasAct) (layout.actualSlotRight - layout.actualSlotLeft + 5f) else 0f
      val rowH = 33f
      val rowsCount = e0 - s0 + 1
      val rowsStartY = topY + 26f
      val rowsEndY = rowsStartY + rowsCount * rowH

      // Dedicated architectural column track for Fixed Slope
      if (hasSlope) {
        c.drawRect(
          layout.fixedSlopeLeft - 1.5f,
          rowsStartY,
          layout.fixedSlopeRight + 1.5f,
          rowsEndY,
          fillPaint(style.slopeTrack),
        )
        c.drawLine(
          layout.fixedSlopeRight + 1.5f,
          rowsStartY,
          layout.fixedSlopeRight + 1.5f,
          rowsEndY,
          strokePaint(style.slopeBorder, 1f),
        )
      }

      // Dark Header bar
      val hdRect = RectF(left, topY, right, topY + 26f)
      c.drawRoundRect(hdRect, 6f, 6f, fillPaint(style.headerBg))
      c.drawText("خط", left + 8f, topY + 17f, paint(style.onHeaderBg, 11f, bold = true, align = Paint.Align.LEFT))
      if (hasSlope) {
        val fHdr = RectF(layout.fixedSlopeLeft - 1f, topY + 2.5f, layout.fixedSlopeRight + 1f, topY + 23.5f)
        c.drawRoundRect(fHdr, 5f, 5f, fillPaint(style.slopeHdr))
        c.drawRoundRect(fHdr, 5f, 5f, strokePaint(C_SLOPE_N, 1f))
        c.drawText(
          style.fixedSlopeLabel,
          fHdr.centerX(),
          topY + 16.8f,
          paint(style.onSlopeHdr, 9.8f, bold = true, align = Paint.Align.CENTER),
        )
      }
      for (col in 1..pageCols) {
        val cx = layout.circleCenterX(col, hasAct)
        val isStdMid = col == PilingConstants.MID
        val isExtMidHdr = pageHasExt && col == PilingConstants.EXTERIOR_MID
        val isExtOnlyHdr = col > PilingConstants.COLS
        if (isStdMid) {
          c.drawRoundRect(RectF(cx - 14f, topY + 2.5f, cx + 14f, topY + 23.5f), 6f, 6f, fillPaint(style.p6))
        } else if (isExtMidHdr) {
          c.drawRoundRect(RectF(cx - 14f, topY + 2.5f, cx + 14f, topY + 23.5f), 6f, 6f, fillPaint(style.p6Dark))
        }
        val hdrTxtColor =
          when {
            isStdMid -> style.p6OnFill
            isExtMidHdr -> style.p6OnDark
            isExtOnlyHdr -> style.accent
            else -> style.onHeaderBg
          }
        c.drawText(
          "P$col",
          cx,
          topY + 17f,
          paint(hdrTxtColor, if (pageCols == 12) 10f else 11f, bold = true, align = Paint.Align.CENTER),
        )
      }
      if (hasAct) {
        val aHdr = RectF(layout.actualSlotLeft, topY + 2.5f, layout.actualSlotRight, topY + 23.5f)
        c.drawRoundRect(aHdr, 5f, 5f, fillPaint(style.p6Dark))
        c.drawRoundRect(aHdr, 5f, 5f, strokePaint(style.p6Border, 0.9f))
        c.drawText(
          style.actualSlopeLabel,
          aHdr.centerX(),
          topY + 16.8f,
          paint(style.p6OnDark, 9.8f, bold = true, align = Paint.Align.CENTER),
        )
      }

      var y = rowsStartY
      for (l in s0..e0) {
        val isExtLine = PilingConstants.isExteriorLine(l)
        val rowCols = PilingConstants.colsForLine(l)
        val rowCenter = scope.centerFor(l)

        if (((l - 1) / 5) % 2 == 1) {
          c.drawRect(left, y, right, y + rowH, fillPaint(C_ROW_ALT))
        }

        // Per-row center axis track highlight: [ActualSlot | P7] for Exterior 1..3, [P6 | ActualSlot] for 4..54
        if (rowCenter > 0) {
          val rowCenterCx = layout.circleCenterX(rowCenter, hasAct)
          val trackLeft =
            if (isExtLine && hasAct) layout.actualSlotLeft - 2f
            else rowCenterCx - radius - 2.5f
          val trackRight =
            if (!isExtLine && hasAct) layout.actualSlotRight + 2f
            else rowCenterCx + radius + 2.5f
          c.drawRect(trackLeft, y, trackRight, y + rowH, fillPaint(style.p6Bg))
          c.drawLine(trackLeft, y, trackLeft, y + rowH, strokePaint(style.p6Border, 0.85f))
          c.drawLine(trackRight, y, trackRight, y + rowH, strokePaint(style.p6Border, 0.85f))
        }

        val lineCode = PilingMath.formatLineCode(l, linePrefix)
        val lineFont = if (lineCode.length > 3) 9.5f else 12.2f
        if (isExtLine) {
          c.drawText(lineCode, left + 3f, y + 15.5f, paint(style.p6Dark, lineFont, bold = true, align = Paint.Align.LEFT))
          val extBadge = RectF(left + 3f, y + 18.5f, left + 27f, y + 28.5f)
          c.drawRoundRect(extBadge, 3f, 3f, fillPaint(style.p6Dark))
          c.drawText("EXT", extBadge.centerX(), y + 26f, paint(style.p6OnDark, 7f, bold = true, align = Paint.Align.CENTER))
        } else {
          c.drawText(lineCode, left + 3f, y + 21f, paint(style.textColor, lineFont, bold = true, align = Paint.Align.LEFT))
        }

        // Fixed slope split-card at start right next to C{l}
        if (hasSlope) {
          val sv = fixedSlopeRow.values.getOrNull(l - 1)
          val sd = fixedSlopeRow.directions.getOrNull(l - 1)
          drawFixedSlopePill(
            c = c,
            slotRect = RectF(layout.fixedSlopeLeft, y + 4.5f, layout.fixedSlopeRight, y + rowH - 4.5f),
            sv = sv,
            sd = sd,
            style = style,
            fontSize = 8.8f,
            siteDirections = siteDirections,
          )
        }

        val lineLimits = if (isExtLine) exteriorLimits else limits
        val gapMovesMap = resolveLineGapDistMoves(l, rowCells, gaps, lineLimits, siteDirections)
        val rowCenterCol = scope.centerFor(l)
        val hasBracketDists =
          PilingMath.hasCenterBracketDistances(l, rowCells, centerCol = rowCenterCol)
        val pendingShiftBadges = mutableListOf<Triple<Float, Float, String>>()

        for (col in 1..rowCols) {
          val cx = layout.circleCenterX(col, hasAct)
          val cy = y + rowH / 2f
          val isMid = col == rowCenter

          // Draw distance line first so larger circles & actual slope pill overlap neatly
          if (col < rowCols) {
            val gx0 = cx + radius
            val gx1 = layout.circleCenterX(col + 1, hasAct) - radius
            val distStart = if (hasAct && col == PilingConstants.MID) gx0 + actualColW else gx0
            val v = gaps["$l|$col"]
            val st = PilingMath.distStatus(v, col, lineLimits, colsCount = rowCols)
            val gapMoves = gapMovesMap[col].orEmpty()
            val lColor =
              when (st) {
                DistStatus.OK -> C_OK
                DistStatus.LOW, DistStatus.HIGH -> C_BAD
                DistStatus.NONE -> Color.parseColor("#C9D3D0")
              }
            val lineY = if (gapMoves.isNotEmpty()) cy + 4.5f else cy
            c.drawLine(distStart, lineY, gx1, lineY, strokePaint(lColor, if (st == DistStatus.NONE) 1f else 2f))
            val text = v ?: "–"
            val fg =
              when (st) {
                DistStatus.OK -> C_OK
                DistStatus.LOW, DistStatus.HIGH -> C_BAD
                DistStatus.NONE -> Color.parseColor("#B6C2C0")
              }
            val bg =
              when (st) {
                DistStatus.OK -> C_OK_BG
                DistStatus.LOW, DistStatus.HIGH -> C_BAD_BG
                DistStatus.NONE -> Color.WHITE
              }
            val baseDistFs = if (pageCols == 12) 7.8f else 8.8f
            val distFs = if (gapMoves.isNotEmpty()) minOf(baseDistFs, 7.6f) else baseDistFs
            val tw = paint(fg, distFs, bold = true).measureText(text) + 3.5f
            val distCenterX = (distStart + gx1) / 2f
            val tr = RectF(distCenterX - tw / 2f, lineY - 5.8f, distCenterX + tw / 2f, lineY + 5.8f)
            c.drawRoundRect(tr, 3f, 3f, fillPaint(bg))
            c.drawText(text, tr.centerX(), lineY + 2.8f, paint(fg, distFs, bold = true, align = Paint.Align.CENTER))
            if (gapMoves.isNotEmpty()) {
              val shiftText = gapMoves.joinToString(" · ") { (mc, md) -> formatGapShiftBadge(mc, md, siteDirections) }
              val maxShiftW = (gx1 - distStart + 10f).coerceAtLeast(28f)
              pendingShiftBadges.add(Triple(distCenterX, maxShiftW, shiftText))
            }
          }

          val notes = rowCells[PointCoord(l, col)]
          val active = notes?.activeNoteTypes().orEmpty().filter { scope.noteVisible(it) }
          val activeColors =
            active.map { it.color.toArgb() } +
              notes?.customNotes?.keys.orEmpty().filter { scope.customVisible(it) }.map { cid ->
                customColorMap[cid] ?: Color.parseColor("#0891B2")
              }
          val isHandover = false
          val isImplicitHandover =
            PilingMath.isImplicitHandoverPile(
              l,
              col,
              rowCells,
              lineHasBracketDistances = hasBracketDists,
              centerCol = rowCenterCol,
            )
          when {
            activeColors.size == 1 -> {
              c.drawCircle(cx, cy, radius, fillPaint(activeColors.first()))
              c.drawText("P$col", cx, cy + 4f, paint(Color.WHITE, if (col >= 10) 9.5f else 10.5f, bold = true, align = Paint.Align.CENTER))
            }
            activeColors.size > 1 -> {
              val oval = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
              val sweep = 360f / activeColors.size
              activeColors.forEachIndexed { idx, colInt ->
                c.drawArc(oval, -90f + idx * sweep, sweep, true, fillPaint(colInt))
              }
              c.drawText("P$col", cx, cy + 4f, paint(Color.WHITE, if (col >= 10) 9.5f else 10.5f, bold = true, align = Paint.Align.CENTER))
            }
            isImplicitHandover -> {
              c.drawCircle(cx, cy, radius, fillPaint(C_OK_BG))
              c.drawCircle(cx, cy, radius - 0.8f, strokePaint(C_OK, 1.8f))
              c.drawText("✓", cx, cy + 5.5f, paint(C_OK_TEXT, 15.5f, bold = true, align = Paint.Align.CENTER))
            }
            else -> {
              c.drawCircle(cx, cy, radius, fillPaint(Color.WHITE))
              val dash =
                strokePaint(if (isMid) style.p6 else Color.parseColor("#C9D3D0"), 1.5f).apply {
                  pathEffect = DashPathEffect(floatArrayOf(3.5f, 2.5f), 0f)
                }
              c.drawCircle(cx, cy, radius - 0.8f, dash)
              c.drawText(
                "P$col",
                cx,
                cy + 4f,
                paint(if (isMid) style.p6Dark else Color.parseColor("#A4B0AE"), if (col >= 10) 9.5f else 10.5f, bold = true, align = Paint.Align.CENTER),
              )
            }
          }
          if (active.contains(NoteType.ALIGNMENT)) {
            val alignParsed = PilingMath.parseAlignmentNote(notes?.alignment)
            if (alignParsed != null && alignParsed.dir.isNotEmpty()) {
              val arrowX = if (col == rowCols) cx - radius - 2.6f else cx + radius + 2.6f
              drawAlignmentDirectionArrow(
                c = c,
                x = arrowX,
                cy = cy,
                pointsUp = siteDirections.isTopDirection(alignParsed.dir),
                colorInt = NoteType.ALIGNMENT.color.toArgb(),
              )
            }
          }
          if (isMid) {
            c.drawCircle(cx, cy, radius + 1.4f, strokePaint(style.p6, 2.6f))
            if (hasAct) {
              drawActualSlopePill(
                c = c,
                slotRect = RectF(layout.actualSlotLeft, y + 4.5f, layout.actualSlotRight, y + rowH - 4.5f),
                act = rowActualSlopes[l],
                fontSize = 8.8f,
              )
            }
          }
        }

        // Draw shift amount + arrow pills cleanly above the written distance after circles
        pendingShiftBadges.forEach { (distCenterX, maxShiftW, shiftText) ->
          drawShiftBadge(
            c = c,
            centerX = distCenterX,
            top = y + 1.5f,
            bottom = y + 13.0f,
            maxW = maxShiftW,
            text = shiftText,
            baseFontSize = if (pageCols == 12) 6.6f else 7.2f,
          )
        }

        y += rowH
        val sepColor =
          when {
            l == PilingConstants.EXTERIOR_LINES_MAX -> style.p6
            l % 5 == 0 -> Color.parseColor("#7D8E96")
            else -> Color.parseColor("#EEF2F1")
          }
        val sepW = if (l == PilingConstants.EXTERIOR_LINES_MAX || l % 5 == 0) 1.6f else 0.8f
        c.drawLine(left, y, right, y, strokePaint(sepColor, sepW))
      }

      drawFooter(c, title, date, pageIdx + 1, totalPages, style)
      target.endCurrentPage()
    }
    return true
  }
}
