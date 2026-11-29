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
import com.example.ui.theme.stringsFor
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
    private val C_TJOINT = Color.parseColor("#B45309")
    private val C_TJOINT_BG = Color.parseColor("#FEF3C7")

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

    private val C_EMPTY_RING = Color.parseColor("#D3DCDA")
    private val C_EMPTY_INK = Color.parseColor("#94A3A0")
    private val C_GROUP_LINE = Color.parseColor("#E7EDEB")
    private val C_GROUP_STRONG = Color.parseColor("#CBD5E1")

    internal data class CirclesLayoutGeometry(
      val lineColWidth: Float,
      val fixedSlopeLeft: Float,
      val fixedSlopeRight: Float,
      val pilesStart: Float,
      val circleSize: Float,
      val gapWidth: Float,
      val p1CenterX: Float,
      val p6CenterX: Float,
      val actualAfterCol: Int,
      val actualSlotLeft: Float,
      val actualSlotRight: Float,
      val p7CenterX: Float,
    ) {
      fun circleCenterX(col: Int, hasActual: Boolean): Float {
        val actualColW = if (hasActual) (actualSlotRight - actualSlotLeft + 5f) else 0f
        val base = pilesStart + (col - 1) * (circleSize + gapWidth) + circleSize / 2f
        return if (hasActual && actualAfterCol > 0 && col > actualAfterCol) {
          base + actualColW
        } else {
          base
        }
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
      actualAfterCol: Int = PilingConstants.MID,
      colsCount: Int = PilingConstants.MAX_COLS,
    ): CirclesLayoutGeometry {
      val left = 30f
      val right = PAGE_W - 30f
      val clW = 36f
      val fixedSlotW = if (hasFixed) 50f else 0f
      val fixedPad = if (hasFixed) 5f else 0f
      val actualColW = if (hasActual) 54f else 0f
      val cpSize = 30f
      val safeColsCount = colsCount.coerceIn(PilingConstants.COLS, PilingConstants.MAX_COLS)
      val safeActualAfter = actualAfterCol.coerceIn(0, safeColsCount - 1)
      val basePilesStart = left + clW + fixedSlotW + fixedPad
      val pilesStart = basePilesStart + if (hasActual && safeActualAfter == 0) actualColW else 0f
      val trailingActualW = if (hasActual && safeActualAfter > 0) actualColW else 0f
      val areaW = right - pilesStart - trailingActualW
      val gapW =
        ((areaW - safeColsCount * cpSize) / (safeColsCount - 1)).coerceAtLeast(0f)
      fun cx(col: Int): Float {
        val base = pilesStart + (col - 1) * (cpSize + gapW) + cpSize / 2f
        return if (hasActual && safeActualAfter > 0 && col > safeActualAfter) {
          base + actualColW
        } else {
          base
        }
      }
      val p6Cx = cx(PilingConstants.MID)
      val actualLeft =
        when {
          !hasActual -> p6Cx + cpSize / 2f + 2.5f
          safeActualAfter == 0 -> basePilesStart
          else -> cx(safeActualAfter) + cpSize / 2f + 2.5f
        }
      val actualRight = actualLeft + (actualColW - 5f).coerceAtLeast(0f)
      return CirclesLayoutGeometry(
        lineColWidth = clW,
        fixedSlopeLeft = left + clW,
        fixedSlopeRight = left + clW + fixedSlotW,
        pilesStart = pilesStart,
        circleSize = cpSize,
        gapWidth = gapW,
        p1CenterX = cx(1),
        p6CenterX = p6Cx,
        actualAfterCol = safeActualAfter,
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

    internal fun hasConfiguredDistanceLimits(
      limits: Map<Int, DistanceLimit>,
      exteriorLimits: Map<Int, DistanceLimit>,
      visibleExteriorLines: Set<Int>,
    ): Boolean {
      fun Map<Int, DistanceLimit>.hasValues() =
        values.any { it.min.isNotBlank() || it.max.isNotBlank() }
      return limits.hasValues() ||
        (visibleExteriorLines.any(PilingConstants::isExteriorLine) && exteriorLimits.hasValues())
    }

    internal fun formatGapShiftBadge(
      col: Int,
      dist: com.example.domain.model.DistMoveNote,
      siteDirections: SiteDirections = SiteDirections(),
      language: String = "ar",
    ): String {
      val strings = stringsFor(language)
      val vStr = dist.v.trim()
      val goesLeft = siteDirections.isLeftDirection(dist.dir)
      return if (vStr.isNotEmpty()) {
        val unit = strings[if (dist.unit == "m") "m" else "cm"]
        if (goesLeft) "← P$col $vStr$unit" else "P$col $vStr$unit →"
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
    val language: String,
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
      fun from(
        cfg: ReportAppearanceConfig,
        language: String = "ar",
      ): ResolvedReportStyle {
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
          language = language,
          reportTitle = cfg.reportTitle.trim().ifEmpty { REPORT_BRAND_TITLE },
          fixedSlopeLabel = cfg.fixedSlopeLabel(language),
          actualSlopeLabel = cfg.actualSlopeLabel(language),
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
    val visibleExteriorLines: Set<Int> = PilingConstants.ALL_EXTERIOR_LINES,
    val tJointLines: Set<Int> = emptySet(),
  ) {
    fun centerFor(line: Int): Int = PilingConstants.centerColFor(line, row, centerByRow)
    fun noteVisible(type: NoteType): Boolean =
      type != NoteType.HANDOVER && type.key !in hiddenNoteKeys
    fun customVisible(id: String): Boolean = id !in hiddenCustomIds
    fun isLineVisible(line: Int): Boolean =
      !PilingConstants.isExteriorLine(line) || line in visibleExteriorLines
    fun visibleTJointLines(): List<Int> =
      tJointLines.filter { it in 1..PilingConstants.LINES && isLineVisible(it) }.sorted()
  }

  private fun tJointLinesLabel(
    scope: ReportScope,
    linePrefix: String,
    language: String,
  ): String {
    val lines = scope.visibleTJointLines()
    if (lines.isEmpty()) return ""
    val strings = stringsFor(language)
    return "${strings["T-Jointing lines"]}: ${lines.joinToString(" · ") { PilingMath.formatLineCode(it, linePrefix) }}"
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
    visibleExteriorLines: Set<Int> = PilingConstants.ALL_EXTERIOR_LINES,
    tJointLines: Set<Int> = emptySet(),
    language: String = "ar",
  ): ByteArray? {
    val prefix = PilingMath.normalizeLinePrefix(linePrefix)
    val style = ResolvedReportStyle.from(appearance, language)
    val scope =
      ReportScope(
        row = row,
        centerByRow = centerByRow,
        hiddenNoteKeys = hiddenReportNoteKeys,
        hiddenCustomIds = hiddenReportCustomIds,
        visibleExteriorLines = visibleExteriorLines,
        tJointLines = tJointLines,
      )
    val blockInput =
      BlockReportInput.from(
        block = block,
        row = row,
        rowCells = rowCells,
        rowActualSlopes = rowActualSlopes,
        fixedSlopeRow = fixedSlopeRow,
        limits = limits,
        exteriorLimits = exteriorLimits,
        linePrefix = prefix,
        style = style,
        customCommentTypes = customCommentTypes,
        noteTypeTitles = noteTypeTitles,
        siteDirections = siteDirections,
        scope = scope,
        visibleExteriorLines = visibleExteriorLines,
      )
    val doc = PdfDocument()
    val target = PdfPageTarget(doc)
    return try {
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
          ReportMode.SUMMARY -> drawSummary(target, blockInput)
          ReportMode.ISSUES -> drawIssues(target, blockInput)
        }
      if (!ok) {
        null
      } else {
        val out = ByteArrayOutputStream()
        doc.writeTo(out)
        out.toByteArray()
      }
    } catch (e: Exception) {
      android.util.Log.e("PdfReportGenerator", "Unable to generate $mode report in ${style.language}", e)
      null
    } finally {
      runCatching { doc.close() }
    }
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
    visibleExteriorLines: Set<Int> = PilingConstants.ALL_EXTERIOR_LINES,
    tJointLines: Set<Int> = emptySet(),
    language: String = "ar",
  ): ByteArray? {
    val prefix = PilingMath.normalizeLinePrefix(linePrefix)
    val style = ResolvedReportStyle.from(appearance, language)
    val scope =
      ReportScope(
        row = row,
        centerByRow = centerByRow,
        hiddenNoteKeys = hiddenReportNoteKeys,
        hiddenCustomIds = hiddenReportCustomIds,
        visibleExteriorLines = visibleExteriorLines,
        tJointLines = tJointLines,
      )
    val blockInput =
      BlockReportInput.from(
        block = block,
        row = row,
        rowCells = rowCells,
        rowActualSlopes = rowActualSlopes,
        fixedSlopeRow = fixedSlopeRow,
        limits = limits,
        exteriorLimits = exteriorLimits,
        linePrefix = prefix,
        style = style,
        customCommentTypes = customCommentTypes,
        noteTypeTitles = noteTypeTitles,
        siteDirections = siteDirections,
        scope = scope,
        visibleExteriorLines = visibleExteriorLines,
      )
    val initialScale =
      when (mode) {
        ReportMode.MATRIX, ReportMode.CIRCLES -> 2.5f
        ReportMode.LIST, ReportMode.DISTANCES -> 3.0f
        ReportMode.SUMMARY, ReportMode.ISSUES -> 2.8f
      }
    val target = BitmapPageTarget(initialScale)
    val ok =
      try {
        when (mode) {
          ReportMode.LIST ->
            drawList(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, prefix, style, customCommentTypes, noteTypeTitles, siteDirections, scope)
          ReportMode.MATRIX ->
            drawMatrix(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, prefix, style, customCommentTypes, noteTypeTitles, siteDirections, scope)
          ReportMode.DISTANCES ->
            drawDistances(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, limits, exteriorLimits, prefix, style, siteDirections, scope)
          ReportMode.CIRCLES ->
            drawCircles(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, limits, exteriorLimits, prefix, style, customCommentTypes, noteTypeTitles, siteDirections, scope)
          ReportMode.SUMMARY -> drawSummary(target, blockInput)
          ReportMode.ISSUES -> drawIssues(target, blockInput)
        }
      } catch (_: OutOfMemoryError) {
        target.pages.forEach { if (!it.isRecycled) it.recycle() }
        return null
      }
    if (!ok || target.pages.isEmpty()) {
      target.pages.forEach { it.recycle() }
      return null
    }

    val pages = target.pages
    var stitched: Bitmap? = null
    return try {
      val combined: Bitmap =
        if (pages.size == 1) {
          pages[0]
        } else {
          val pageW = pages[0].width
          val pageH = pages[0].height
          val gap = (12f * initialScale).toInt().coerceAtLeast(16)
          val totalH = pages.size * pageH + (pages.size - 1) * gap
          val maxPixels = 16_000_000L
          val rawPixels = pageW.toLong() * totalH
          val outScale =
            if (rawPixels > maxPixels) {
              kotlin.math.sqrt(maxPixels.toDouble() / rawPixels).toFloat()
            } else 1f
          val outW = (pageW * outScale).toInt().coerceAtLeast(1)
          val outH = (totalH * outScale).toInt().coerceAtLeast(1)
          val canvasBmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
          stitched = canvasBmp
          val sc = Canvas(canvasBmp)
          sc.drawColor(Color.parseColor("#E6ECEA"))
          sc.scale(outScale, outScale)
          val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
          var yOff = 0f
          pages.forEachIndexed { idx, p ->
            sc.drawBitmap(p, 0f, yOff, bmpPaint)
            yOff += p.height
            if (idx < pages.lastIndex) {
              sc.drawLine(0f, yOff + gap / 2f, pageW.toFloat(), yOff + gap / 2f, strokePaint(C_LINE, 3f))
              yOff += gap
            }
            if (!p.isRecycled) p.recycle()
          }
          canvasBmp
        }

      val out = ByteArrayOutputStream()
      combined.compress(Bitmap.CompressFormat.PNG, 100, out)
      out.toByteArray()
    } catch (_: OutOfMemoryError) {
      null
    } finally {
      pages.forEach { if (!it.isRecycled) it.recycle() }
      stitched?.let { if (!it.isRecycled) it.recycle() }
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
    language: String = "ar",
  ) {
    if (act == null || (act.v.isBlank() && act.rel.isBlank())) return
    val strings = stringsFor(language)
    val isOpp = act.rel == "opp"
    val sym = if (isOpp) "⇄" else "="
    val degText =
      if (act.v.isNotBlank()) "${act.v}°"
      else if (isOpp) strings["Reversed"] else strings["Matching"]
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
    canvas.drawText(
      stringsFor(style.language).format("Page %1\$d of %2\$d", pageIdx, totalPages),
      PAGE_W - 30f,
      PAGE_H - 22f,
      pR,
    )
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
    val strings = stringsFor(style.language)
    val visibleCells = rowCells.filterKeys { scope.isLineVisible(it.line) }
    val commentCells =
      visibleCells.entries
        .filter { it.value.hasAnyComment() }
        .sortedWith(compareBy({ it.key.line }, { it.key.col }))
    val secs =
      NoteType.entries.filter { scope.noteVisible(it) }.mapNotNull { t ->
        val list = commentCells.filter { it.value.hasType(t) }
        if (list.isEmpty()) null else t to list
      }
    val orderedCustom = resolveOrderedCustomTypes(customCommentTypes, visibleCells)
    val customSecs =
      orderedCustom.filter { scope.customVisible(it.id) }.mapNotNull { ct ->
        val list = commentCells.filter { it.value.hasCustomType(ct.id) }
        if (list.isEmpty()) null else ct to list
      }
    val actuals =
      rowActualSlopes.entries
        .filter { scope.isLineVisible(it.key) && (it.value.v.isNotBlank() || it.value.rel.isNotBlank()) }
        .sortedBy { it.key }
    val tJoints = scope.visibleTJointLines()
    if (secs.isEmpty() && customSecs.isEmpty() && actuals.isEmpty() && tJoints.isEmpty()) return false

    val slopeLines =
      (actuals.map { it.key } + commentCells.map { it.key.line })
        .distinct()
        .sorted()
        .filter { line ->
          if (!scope.isLineVisible(line)) return@filter false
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
      canvas.drawText(
        strings.format("Page %1\$d", pageNumber),
        PAGE_W - 30f,
        PAGE_H - 22f,
        footerPaintR,
      )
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
      secs.map { (type, list) -> Triple(type.displayName(noteTypeTitles, style.language), list.size, type.color.toArgb()) } +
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

    if (tJoints.isNotEmpty()) {
      drawSectionHeader(
        strings["T-Jointing lines"],
        strings.format("%1\$d lines", tJoints.size),
        C_TJOINT,
      )
      ensureSpace(34f)
      val tJointText = tJoints.joinToString(" · ") { PilingMath.formatLineCode(it, linePrefix) }
      val tJointRect = RectF(left, y, right, y + 28f)
      canvas.drawRoundRect(tJointRect, 6f, 6f, fillPaint(C_TJOINT_BG))
      canvas.drawRoundRect(tJointRect, 6f, 6f, strokePaint(C_TJOINT, 0.8f))
      drawFitted(canvas, tJointText, right - 14f, y + 18f, right - left - 28f, 11.5f, C_TJOINT, bold = true, align = Paint.Align.RIGHT)
      y += 30f
    }

    secs.forEach { (type, list) ->
      drawSectionHeader(
        type.displayName(noteTypeTitles, style.language),
        strings.format("%1\$d points", list.size),
        type.color.toArgb(),
      )
      val byLine = linkedMapOf<Int, MutableList<Pair<Int, PileNotes>>>()
      list.forEach { (coord, notes) ->
        byLine.getOrPut(coord.line) { mutableListOf() }.add(coord.col to notes)
      }
      byLine.forEach { (line, piles) ->
        val isExtLine = PilingConstants.isExteriorLine(line)
        val itemsText =
          piles.joinToString("   ·   ") { (col, notes) ->
            val det = PilingMath.formatArabicDetail(type, notes, siteDirections, style.language)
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
            .setTextDirection(
              if (style.language == "en") TextDirectionHeuristics.LTR else TextDirectionHeuristics.RTL
            )
            .setLineSpacing(2f, 1.15f)
            .build()
        val rowH = maxOf(28f, staticLayout.height + 12f)
        ensureSpace(rowH)
        val lineCodeDisplay =
          PilingMath.formatLineCode(line, linePrefix) + if (isExtLine) " (${strings["Ext"]})" else ""
        canvas.drawText(
          lineCodeDisplay,
          right - 8f,
          y + 18f,
          paint(if (line in tJoints) C_TJOINT else if (isExtLine) style.p6Dark else style.textColor, 12f, bold = true, align = Paint.Align.RIGHT),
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
      drawSectionHeader(ct.name, strings.format("%1\$d points", list.size), colInt)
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
            .setTextDirection(
              if (style.language == "en") TextDirectionHeuristics.LTR else TextDirectionHeuristics.RTL
            )
            .setLineSpacing(2f, 1.15f)
            .build()
        val rowH = maxOf(28f, staticLayout.height + 12f)
        ensureSpace(rowH)
        val lineCodeDisplay =
          PilingMath.formatLineCode(line, linePrefix) + if (isExtLine) " (${strings["Ext"]})" else ""
        canvas.drawText(
          lineCodeDisplay,
          right - 8f,
          y + 18f,
          paint(if (line in tJoints) C_TJOINT else if (isExtLine) style.p6Dark else style.textColor, 12f, bold = true, align = Paint.Align.RIGHT),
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
      drawSectionHeader(
        strings.format(
          "Slope degrees — %1\$s beside the line number and %2\$s beside the center (P7 Ext / P6)",
          style.fixedSlopeLabel,
          style.actualSlopeLabel,
        ),
        strings.format("%1\$d lines", slopeLines.size),
        style.p6,
      )
      val midX = (left + right) / 2f
      // Column legend bar for slope section
      ensureSpace(58f)
      val hdrRect = RectF(left, y, right, y + 22f)
      canvas.drawRoundRect(hdrRect, 5f, 5f, fillPaint(style.slopeHdr))
      canvas.drawText(strings["Line"], right - 18f, y + 14.5f, paint(style.onSlopeHdr, 10f, bold = true, align = Paint.Align.RIGHT))
      canvas.drawText(style.fixedSlopeLabel, right - 122f, y + 14.5f, paint(style.onSlopeHdr, 10f, bold = true, align = Paint.Align.CENTER))
      canvas.drawText(
        strings.format("Center · %1\$s", style.actualSlopeLabel),
        midX - 8f,
        y + 14.5f,
        paint(style.onSlopeHdr, 10f, bold = true, align = Paint.Align.CENTER),
      )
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
          PilingMath.formatLineCode(line, linePrefix) + if (isExtLine) " (${strings["Ext"]})" else ""
        canvas.drawText(
          lineCodeDisplay,
          right - 10f,
          y + 18.5f,
          paint(if (line in tJoints) C_TJOINT else if (isExtLine) style.p6Dark else style.textColor, 12f, bold = true, align = Paint.Align.RIGHT),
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
          drawActualSlopePill(canvas, ar, act, fontSize = 9.5f, language = style.language)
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
    canvas.drawText(
      strings.format("Page %1\$d of %2\$d", pageNumber, pageNumber),
      PAGE_W - 30f,
      PAGE_H - 22f,
      footerPaintR,
    )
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
    val strings = stringsFor(style.language)
    var minLine = 999
    var maxLine = 0
    val counts = mutableMapOf<NoteType, Int>()
    val customCounts = mutableMapOf<String, Int>()
    val visibleLines =
      (1..PilingConstants.LINES).filter { scope.isLineVisible(it) }
    val tJoints = scope.visibleTJointLines()
    val visibleCells = rowCells.filterKeys { scope.isLineVisible(it.line) }
    val orderedCustom = resolveOrderedCustomTypes(customCommentTypes, visibleCells)
    val customColorMap =
      orderedCustom.associate { it.id to parseColorSafe(it.colorHex, Color.parseColor("#0891B2")) }
    val customObjMap = orderedCustom.associateBy { it.id }

    visibleCells.forEach { (coord, notes) ->
      if (notes.hasAnyComment()) {
        minLine = minOf(minLine, coord.line)
        maxLine = maxOf(maxLine, coord.line)
        notes.activeNoteTypes().filter { scope.noteVisible(it) }.forEach { t -> counts[t] = (counts[t] ?: 0) + 1 }
        notes.customNotes.keys.filter { scope.customVisible(it) }.forEach { cid -> customCounts[cid] = (customCounts[cid] ?: 0) + 1 }
      }
    }
    val hasSlope =
      visibleLines.any { fixedSlopeRow?.values?.getOrNull(it - 1) != null }
    val hasAct =
      rowActualSlopes.any { (line, actual) ->
        scope.isLineVisible(line) && (actual.v.isNotBlank() || actual.rel.isNotBlank())
      }
    val hasCenterSlope = hasSlope || hasAct
    if (tJoints.isNotEmpty()) {
      minLine = minOf(minLine, tJoints.first())
      maxLine = maxOf(maxLine, tJoints.last())
    }
    if (maxLine == 0 && !hasCenterSlope) return false
    if (hasCenterSlope) {
      minLine = visibleLines.first()
      maxLine = visibleLines.last()
    }

    val matrixLines = visibleLines.filter { it in minLine..maxLine }
    val lpp = 27
    val totalPages = ((matrixLines.size - 1) / lpp) + 1
    val date = PilingMath.todayFormatted()
    val title = "$block - R$row"

    for (pageIdx in 0 until totalPages) {
      val c = target.startNewPage(pageIdx + 1)
      val pageLines = matrixLines.drop(pageIdx * lpp).take(lpp)
      val rangeLabel =
        "${PilingMath.formatLineCode(pageLines.first(), linePrefix)} – ${PilingMath.formatLineCode(pageLines.last(), linePrefix)} · 🕐 ${PilingMath.nowTimeFormatted()} · $date"
      drawMatrixStyleHeader(c, style.reportTitle, title, rangeLabel, style)

      // Legend pills
      var lx = PAGE_W - 30f
      var ly = 86f
      val legendItems =
        NoteType.entries
          .filter { scope.noteVisible(it) && (counts[it] ?: 0) > 0 }
          .map { Triple(it.displayName(noteTypeTitles, style.language), counts[it] ?: 0, it.color.toArgb()) } +
          orderedCustom
            .filter { scope.customVisible(it.id) && (customCounts[it.id] ?: 0) > 0 }
            .map { ct ->
              Triple(ct.name, customCounts[ct.id] ?: 0, customColorMap[ct.id] ?: Color.parseColor("#0891B2"))
            } +
        (if (tJoints.isNotEmpty()) {
           listOf(Triple(strings["T-Jointing"], tJoints.size, C_TJOINT))
         } else {
           emptyList()
         })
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

      val pageHasExt = pageLines.any { PilingConstants.isExteriorLine(it) }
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
      val rowCount = pageLines.size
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
      c.drawText(strings["Line"], tableLeft + lineColW / 2f, tableTop + 17f, paint(style.onHeaderBg, 11f, bold = true, align = Paint.Align.CENTER))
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
      for ((lineIdx, l) in pageLines.withIndex()) {
        val isExtLine = PilingConstants.isExteriorLine(l)
        val rowCols = PilingConstants.colsForLine(l)
        val rowCenter = scope.centerFor(l)
        val y0 = tableTop + headerH + lineIdx * rowH
        val y1 = y0 + rowH
        val lineCode = PilingMath.formatLineCode(l, linePrefix)
        val lineFont = if (lineCode.length > 3) 9f else 11f
        val isTJoint = l in tJoints
        c.drawRect(tableLeft, y0, tableLeft + lineColW, y1, fillPaint(if (isExtLine) style.p6Bg else C_HEADER_BG))
        if (isTJoint) {
          c.drawRect(tableLeft, y0, tableLeft + 3f, y1, fillPaint(C_TJOINT))
        }
        c.drawText(
          lineCode,
          tableLeft + lineColW / 2f,
          y0 + if (isExtLine) 15f else 19.5f,
          paint(if (isTJoint) C_TJOINT else if (isExtLine) style.p6Dark else style.textColor, lineFont, bold = true, align = Paint.Align.CENTER),
        )
        if (isExtLine) {
          c.drawText(
            strings["Ext"],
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
          val sv = fixedSlopeRow?.values?.getOrNull(l - 1)
          val sd = fixedSlopeRow?.directions?.getOrNull(l - 1)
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
                PilingMath.matrixTokenLabel(t, notes, siteDirections, style.language) to t.color.toArgb()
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
            language = style.language,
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
    val strings = stringsFor(style.language)
    val tJoints = scope.visibleTJointLines()
    val gaps = mutableMapOf<String, String>()
    val far = mutableListOf<Triple<Int, Pair<Int, Int>, String>>()
    val linesSet = sortedSetOf<Int>()
    var distCommentsCount = 0

    rowCells.forEach { (coord, notes) ->
      if (!scope.isLineVisible(coord.line)) return@forEach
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

    linesSet.addAll(tJoints)
    val total = gaps.size + far.size
    if (total == 0 && distCommentsCount == 0 && tJoints.isEmpty()) return false

    val ls = linesSet.toList()
    val hasSlope = ls.any { fixedSlopeRow?.values?.getOrNull(it - 1) != null }
    val hasAct =
      rowActualSlopes.any { (line, actual) ->
        scope.isLineVisible(line) && (actual.v.isNotBlank() || actual.rel.isNotBlank())
      }

    val c = target.startNewPage(1)
    val date = PilingMath.todayFormatted()
    val title = "$block - R$row"
    drawMatrixStyleHeader(c, style.reportTitle, title, "$date · 🕐 ${PilingMath.nowTimeFormatted()}", style)

    // Summary badge
    val pStat = paint(style.textColor, 11f, bold = true, align = Paint.Align.RIGHT)
    val statText =
      if (distCommentsCount > 0) {
        strings.format(
          "Recorded distances: %1\$d · Movement comments: %2\$d",
          total,
          distCommentsCount,
        )
      } else {
        strings.format("Recorded distances: %1\$d", total)
      }
    val tJointStat =
      if (tJoints.isNotEmpty()) " · ${strings["T-Jointing"]} ${tJoints.size}" else ""
    c.drawText("$statText$tJointStat", PAGE_W - 30f, 98f, pStat)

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
    c.drawText(strings["Line"], left + labelW / 2f, topBarY + 15f, paint(style.onHeaderBg, 10f, bold = true, align = Paint.Align.CENTER))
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
      val isTJoint = l in tJoints
      if (isTJoint) {
        c.drawRect(left, y, left + 3f, y + rh, fillPaint(C_TJOINT))
      }
      c.drawText(
        if (isExtLine) "$lineCode·${strings["E"]}" else lineCode,
        left + 2f,
        y + rh * 0.68f,
        paint(if (isTJoint) C_TJOINT else if (isExtLine) style.p6Dark else style.textColor, lineFont, bold = true, align = Paint.Align.LEFT),
      )

      if (hasSlope) {
        val sv = fixedSlopeRow?.values?.getOrNull(l - 1)
        val sd = fixedSlopeRow?.directions?.getOrNull(l - 1)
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
            val shiftText = gapMoves.joinToString(" · ") { (mc, md) -> formatGapShiftBadge(mc, md, siteDirections, style.language) }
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
            language = style.language,
          )
        }
      }
      y += rh
      c.drawLine(left, y, right, y, strokePaint(Color.parseColor("#EEF2F1"), 1f))
    }

    if (far.isNotEmpty()) {
      val farDetails =
        far.joinToString(" · ") { (l, ab, v) ->
          strings.format(
            "%1\$s: P%2\$d→P%3\$d = %4\$s %5\$s",
            PilingMath.formatLineCode(l, linePrefix),
            ab.first,
            ab.second,
            v,
            strings["m"],
          )
        }
      val farText = strings.format("Non-adjacent distances: %1\$s", farDetails)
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

// ==================== 4. CIRCLES ====================
  private fun circlesMasthead(
    c: Canvas,
    style: ResolvedReportStyle,
    blockTitle: String,
    docLabel: String,
    title: String,
    meta: String,
    stats: String,
    alertText: String,
    alertFg: Int,
    alertBg: Int,
  ) {
    val left = 30f
    val right = PAGE_W - 30f

    c.drawText(docLabel, right, 42f, paint(style.accent, 9.8f, bold = true, align = Paint.Align.RIGHT))

    val badgePaint = paint(style.onHeaderBg, 12.5f, bold = true, align = Paint.Align.CENTER)
    val badgeW = maxOf(88f, badgePaint.measureText(blockTitle) + 28f)
    val badge = RectF(left, 28f, left + badgeW, 54f)
    c.drawRoundRect(badge, 7f, 7f, fillPaint(style.headerBg))
    c.drawText(blockTitle, badge.centerX(), badge.centerY() + 4.4f, badgePaint)

    val avail = (right - (left + badgeW + 18f)).coerceAtLeast(140f)
    val titlePaint = paint(style.titleColor, 20f, bold = true, align = Paint.Align.RIGHT)
    val titleW = titlePaint.measureText(title)
    if (titleW > avail && titleW > 0f) {
      titlePaint.textSize = (titlePaint.textSize * (avail / titleW)).coerceAtLeast(14.5f)
    }
    c.drawText(title, right, 71f, titlePaint)

    val metaPaint = paint(style.muteColor, 9.1f, bold = true, align = Paint.Align.RIGHT)
    val metaW = metaPaint.measureText(meta)
    if (metaW > avail && metaW > 0f) {
      metaPaint.textSize = (metaPaint.textSize * (avail / metaW)).coerceAtLeast(7.8f)
    }
    c.drawText(meta, right, 90f, metaPaint)

    c.drawText(stats, left, 70f, paint(style.muteColor, 9.1f, bold = true, align = Paint.Align.LEFT))

    val pillPaint = paint(alertFg, 8.6f, bold = true, align = Paint.Align.CENTER)
    val pillRect = RectF(left, 78f, left + pillPaint.measureText(alertText) + 19f, 96f)
    c.drawRoundRect(pillRect, 9f, 9f, fillPaint(alertBg))
    c.drawRoundRect(pillRect, 9f, 9f, strokePaint(alertFg, 0.9f))
    c.drawText(alertText, pillRect.centerX(), pillRect.centerY() + 3.1f, pillPaint)

    c.drawLine(left, 104f, right, 104f, strokePaint(style.accent, 2.4f))
  }

  /** Draws the symbol key as rounded pills flowing right-to-left. Returns the band bottom. */
  private fun circlesLegend(
    c: Canvas,
    style: ResolvedReportStyle,
    items: List<Triple<String, Int, Int>>,
    top: Float,
  ): Float {
    if (items.isEmpty()) return top
    val left = 30f
    val right = PAGE_W - 30f
    val chipH = 18.5f
    val rowGap = 4.5f
    val gapX = 5f
    val capPaint = paint(style.muteColor, 8.6f, bold = true, align = Paint.Align.RIGHT)
    val cap = stringsFor(style.language)["Symbol key"]
    val capW = capPaint.measureText(cap) + 10f
    val itemPaint = paint(style.textColor, 9.1f, bold = true, align = Paint.Align.RIGHT)
    val labels = items.map { (name, cnt, _) -> "$name $cnt" }
    val chipWidths = labels.map { itemPaint.measureText(it) + 24f }
    val avail = right - left - capW

    // Count rows greedily, then split evenly so a 2-row key never leaves one orphan chip.
    var greedyRows = 1
    var used = 0f
    chipWidths.forEach { w ->
      if (used > 0f && used + gapX + w > avail) {
        greedyRows++
        used = w
      } else {
        used += (if (used > 0f) gapX else 0f) + w
      }
    }
    val perRow = (items.size + greedyRows - 1) / greedyRows
    val balancedOk =
      greedyRows == 1 ||
        chipWidths.chunked(perRow).all { row ->
          row.sum() + (row.size - 1).coerceAtLeast(0) * gapX <= avail
        }

    var lx = right
    var ly = top
    c.drawText(cap, right, ly + chipH - 5.4f, capPaint)
    lx -= capW
    labels.forEachIndexed { idx, label ->
      if (
        idx > 0 &&
          ((balancedOk && idx % perRow == 0) || (!balancedOk && lx - chipWidths[idx] < left))
      ) {
        lx = right
        ly += chipH + rowGap
      }
      val w = chipWidths[idx]
      val r = RectF(lx - w, ly, lx, ly + chipH)
      c.drawRoundRect(r, chipH / 2f, chipH / 2f, fillPaint(Color.WHITE))
      c.drawRoundRect(r, chipH / 2f, chipH / 2f, strokePaint(C_LINE, 0.9f))
      c.drawCircle(lx - 9.6f, r.centerY(), 4f, fillPaint(items[idx].third))
      c.drawText(label, lx - 17f, r.centerY() + 3.3f, itemPaint)
      lx -= (w + gapX)
    }
    return ly + chipH
  }

  private fun circlesFooter(
    c: Canvas,
    style: ResolvedReportStyle,
    title: String,
    pageIdx: Int,
    totalPages: Int,
  ) {
    val ruleY = PAGE_H - 44f
    c.drawLine(30f, ruleY, PAGE_W - 30f, ruleY, strokePaint(C_LINE, 1f))
    c.drawRect(PAGE_W - 33f, ruleY + 1.5f, PAGE_W - 30f, ruleY + 9f, fillPaint(style.accent))
    c.drawText(
      "${style.reportTitle} · $title",
      30f,
      PAGE_H - 25f,
      paint(style.muteColor, 9.2f, bold = true, align = Paint.Align.LEFT),
    )
    c.drawText(
      stringsFor(style.language).format("Page %1\$d of %2\$d", pageIdx, totalPages),
      PAGE_W - 30f,
      PAGE_H - 25f,
      paint(style.muteColor, 9.2f, bold = true, align = Paint.Align.RIGHT),
    )
  }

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
    val strings = stringsFor(style.language)
    val visibleLines = (1..PilingConstants.LINES).filter(scope::isLineVisible)
    val tJoints = scope.visibleTJointLines()
    val cells = rowCells.filterKeys { scope.isLineVisible(it.line) }
    val gaps = mutableMapOf<String, String>()
    val counts = mutableMapOf<NoteType, Int>()
    val customCounts = mutableMapOf<String, Int>()
    val orderedCustom = resolveOrderedCustomTypes(customCommentTypes, cells)
    val customColorMap =
      orderedCustom.associate { it.id to parseColorSafe(it.colorHex, Color.parseColor("#0891B2")) }
    var anyCell = false

    cells.forEach { (coord, notes) ->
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

    val configuredCenter = scope.centerByRow[row]
    val actualAfterCol =
      when {
        configuredCenter == null -> PilingConstants.MID
        configuredCenter <= 1 -> 0
        else -> (configuredCenter - 1).coerceAtMost(PilingConstants.MAX_COLS - 1)
      }
    val hasSlope =
      visibleLines.any { line -> fixedSlopeRow?.values?.getOrNull(line - 1) != null }
    val hasAct =
      configuredCenter != 0 &&
        rowActualSlopes.any { (line, actual) ->
          line in visibleLines &&
            (actual.v.isNotBlank() || actual.rel.isNotBlank()) &&
            scope.centerFor(line) in 1..PilingConstants.colsForLine(line)
        }
    if (!anyCell && !hasSlope && !hasAct && gaps.isEmpty() && tJoints.isEmpty()) return false

    var recordedGaps = 0
    var badGaps = 0
    for (line in visibleLines) {
      val lineCols = PilingConstants.colsForLine(line)
      val lineLimits = if (PilingConstants.isExteriorLine(line)) exteriorLimits else limits
      for (gap in 1 until lineCols) {
        val v = gaps["$line|$gap"] ?: continue
        recordedGaps++
        when (PilingMath.distStatus(v, gap, lineLimits, colsCount = lineCols)) {
          DistStatus.LOW, DistStatus.HIGH -> badGaps++
          else -> Unit
        }
      }
    }
    var handoverPiles = 0
    for (line in visibleLines) {
      val lineCols = PilingConstants.colsForLine(line)
      val centerCol = scope.centerFor(line)
      val hasBracket = PilingMath.hasCenterBracketDistances(line, cells, centerCol = centerCol)
      for (col in 1..lineCols) {
        if (
          PilingMath.isImplicitHandoverPile(
            line,
            col,
            cells,
            lineHasBracketDistances = hasBracket,
            centerCol = centerCol,
          )
        ) {
          handoverPiles++
        }
      }
    }

    val markedPiles =
      cells.values.count { notes ->
        notes.activeNoteTypes().any { scope.noteVisible(it) } ||
          notes.customNotes.keys.any { scope.customVisible(it) }
      }
    val actualCount =
      rowActualSlopes.count { (line, actual) ->
        line in visibleLines &&
          (actual.v.isNotBlank() || actual.rel.isNotBlank()) &&
          scope.centerFor(line) in 1..PilingConstants.colsForLine(line)
      }
    val fixedCount =
      visibleLines.count { line -> fixedSlopeRow?.values?.getOrNull(line - 1) != null }
    val statsLine =
      buildString {
        append(strings.format("%1\$d piles", markedPiles))
        if (recordedGaps > 0) append(" · " + strings.format("%1\$d distances", recordedGaps))
        if (actualCount > 0) append(" · " + strings.format("%1\$d actual slopes", actualCount))
        if (fixedCount > 0) append(" · " + strings.format("%1\$d fixed slopes", fixedCount))
        if (tJoints.isNotEmpty()) append(" · ${tJoints.size} ${strings["T-Jointing"]}")
      }
    val alertText: String
    val alertFg: Int
    val alertBg: Int
    when {
      badGaps > 0 -> {
        alertText = strings.format("%1\$d distances outside limits", badGaps)
        alertFg = C_BAD
        alertBg = C_BAD_BG
      }
      recordedGaps > 0 -> {
        alertText = strings["All distances are within limits"]
        alertFg = C_OK_TEXT
        alertBg = C_OK_BG
      }
      else -> {
        alertText = strings["No distances recorded"]
        alertFg = C_MUTE
        alertBg = Color.WHITE
      }
    }

    val legendItems =
      NoteType.entries
        .filter { scope.noteVisible(it) && (counts[it] ?: 0) > 0 }
        .map { Triple(it.displayName(noteTypeTitles, style.language), counts[it] ?: 0, it.color.toArgb()) } +
        orderedCustom
          .filter { scope.customVisible(it.id) && (customCounts[it.id] ?: 0) > 0 }
          .map { ct ->
            Triple(ct.name, customCounts[ct.id] ?: 0, customColorMap[ct.id] ?: Color.parseColor("#0891B2"))
          } +
        (if (handoverPiles > 0) {
           listOf(Triple(NoteType.HANDOVER.matrixSymbol(style.language), handoverPiles, NoteType.HANDOVER.color.toArgb()))
         } else {
           emptyList()
         }) +
        (if (tJoints.isNotEmpty()) {
           listOf(Triple(strings["T-Jointing"], tJoints.size, C_TJOINT))
         } else {
           emptyList()
         })

    val lpp = 27
    val pages = visibleLines.chunked(lpp)
    val totalPages = pages.size
    val gridCols =
      if (visibleLines.any { PilingConstants.isExteriorLine(it) }) {
        PilingConstants.MAX_COLS
      } else {
        PilingConstants.COLS
      }
    val layout =
      computeCirclesLayout(
        hasFixed = hasSlope,
        hasActual = hasAct,
        actualAfterCol = actualAfterCol,
        colsCount = gridCols,
      )
    val date = PilingMath.todayFormatted()
    val time = PilingMath.nowTimeFormatted()
    val title = "$block - R$row"
    val dirSummary = siteDirections.compactSummary(linePrefix, style.language)

    for ((pageIdx, pageLines) in pages.withIndex()) {
      val c = target.startNewPage(pageIdx + 1)
      val s0 = pageLines.first()
      val e0 = pageLines.last()
      val pageHasExt = pageLines.any { PilingConstants.isExteriorLine(it) }
      val rangeLabel = "${PilingMath.formatLineCode(s0, linePrefix)} – ${PilingMath.formatLineCode(e0, linePrefix)}"
      circlesMasthead(
        c = c,
        style = style,
        blockTitle = title,
        docLabel = strings["Circle sheet · Distances in meters"],
        title = style.reportTitle,
        meta = "$rangeLabel · $date · $time · $dirSummary",
        stats = statsLine,
        alertText = alertText,
        alertFg = alertFg,
        alertBg = alertBg,
      )
      val legendBottom = circlesLegend(c, style, legendItems, 114f)

      val left = 30f
      val right = PAGE_W - 30f
      val tableTop = legendBottom + 8f
      val headerH = 30f
      val rowsCount = pageLines.size
      val rowsStartY = tableTop + headerH
      val rowH = (((PAGE_H - 64f) - rowsStartY) / rowsCount).coerceIn(29.5f, 33.5f)
      val rowsEndY = rowsStartY + rowsCount * rowH
      val cpSize = layout.circleSize
      val radius = cpSize / 2f
      val actualColW = if (hasAct) (layout.actualSlotRight - layout.actualSlotLeft + 5f) else 0f

      // Continuous architectural track for the fixed slope column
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

      // Table header bar
      c.drawRoundRect(RectF(left, tableTop, right, tableTop + headerH), 7f, 7f, fillPaint(style.headerBg))
      c.drawText(
        strings["Line"],
        left + 10f,
        tableTop + 19.8f,
        paint(style.onHeaderBg, 10.2f, bold = true, align = Paint.Align.LEFT),
      )
      if (hasSlope) {
        val fHdr = RectF(layout.fixedSlopeLeft - 1f, tableTop + 3f, layout.fixedSlopeRight + 1f, tableTop + headerH - 3f)
        c.drawRoundRect(fHdr, 5f, 5f, fillPaint(style.slopeHdr))
        c.drawRoundRect(fHdr, 5f, 5f, strokePaint(C_SLOPE_N, 0.9f))
        c.drawText(
          style.fixedSlopeLabel,
          fHdr.centerX(),
          fHdr.centerY() + 3.3f,
          paint(style.onSlopeHdr, 9.4f, bold = true, align = Paint.Align.CENTER),
        )
      }
      for (col in 1..gridCols) {
        val cx = layout.circleCenterX(col, hasAct)
        val standardCenter = configuredCenter ?: PilingConstants.MID
        val exteriorCenter = configuredCenter ?: PilingConstants.EXTERIOR_MID
        val isStdMid = configuredCenter != 0 && col == standardCenter && col <= PilingConstants.COLS
        val isExtMidHdr = configuredCenter != 0 && pageHasExt && col == exteriorCenter
        val isExtOnlyHdr = col > PilingConstants.COLS
        if (isStdMid) {
          c.drawRoundRect(RectF(cx - 15f, tableTop + 4f, cx + 15f, tableTop + headerH - 4f), 6f, 6f, fillPaint(style.p6))
        } else if (isExtMidHdr) {
          c.drawRoundRect(RectF(cx - 15f, tableTop + 4f, cx + 15f, tableTop + headerH - 4f), 6f, 6f, fillPaint(style.p6Dark))
        }
        val hdrTxtColor =
          when {
            isStdMid -> style.p6OnFill
            isExtMidHdr -> style.p6OnDark
            isExtOnlyHdr && pageHasExt -> style.accent
            isExtOnlyHdr -> style.muteColor
            else -> style.onHeaderBg
          }
        c.drawText(
          "P$col",
          cx,
          tableTop + 19.6f,
          paint(hdrTxtColor, if (gridCols == PilingConstants.MAX_COLS) 9.6f else 10.2f, bold = true, align = Paint.Align.CENTER),
        )
      }
      if (hasAct) {
        val aHdr = RectF(layout.actualSlotLeft, tableTop + 4f, layout.actualSlotRight, tableTop + headerH - 4f)
        c.drawRoundRect(aHdr, 5f, 5f, fillPaint(style.p6Dark))
        c.drawRoundRect(aHdr, 5f, 5f, strokePaint(style.p6Border, 0.9f))
        c.drawText(
          style.actualSlopeLabel,
          aHdr.centerX(),
          aHdr.centerY() + 3.2f,
          paint(style.p6OnDark, 9.2f, bold = true, align = Paint.Align.CENTER),
        )
      }

      var y = rowsStartY
      for (l in pageLines) {
        val isExtLine = PilingConstants.isExteriorLine(l)
        val rowCols = PilingConstants.colsForLine(l)
        val rowCenter = scope.centerFor(l).takeIf { it in 1..rowCols } ?: 0

        if (((l - 1) / 5) % 2 == 1) {
          c.drawRect(left, y, right, y + rowH, fillPaint(C_ROW_ALT))
        }

        if (rowCenter > 0) {
          val rowCenterCx = layout.circleCenterX(rowCenter, hasAct)
          val trackLeft =
            if (hasAct) minOf(rowCenterCx - radius - 2.5f, layout.actualSlotLeft - 2f)
            else rowCenterCx - radius - 2.5f
          val trackRight =
            if (hasAct) maxOf(rowCenterCx + radius + 2.5f, layout.actualSlotRight + 2f)
            else rowCenterCx + radius + 2.5f
          c.drawRect(trackLeft, y, trackRight, y + rowH, fillPaint(style.p6Bg))
          c.drawLine(trackLeft, y, trackLeft, y + rowH, strokePaint(style.p6Border, 0.85f))
          c.drawLine(trackRight, y, trackRight, y + rowH, strokePaint(style.p6Border, 0.85f))
        }

        val rowMidY = y + rowH / 2f
        val lineCode = PilingMath.formatLineCode(l, linePrefix)
        val lineFont = if (lineCode.length > 3) 9.5f else 12f
        val isTJoint = l in tJoints
        if (isTJoint) {
          c.drawRect(left, y, left + 3f, y + rowH, fillPaint(C_TJOINT))
        }
        if (isExtLine) {
          c.drawText(
            lineCode,
            left + 4f,
            rowMidY - 1.6f,
            paint(if (isTJoint) C_TJOINT else style.p6Dark, lineFont, bold = true, align = Paint.Align.LEFT),
          )
          val extBadge = RectF(left + 4f, rowMidY + 2.4f, left + 28f, rowMidY + 11.4f)
          c.drawRoundRect(extBadge, 3f, 3f, fillPaint(style.p6Dark))
          c.drawText(
            strings["EXT"],
            extBadge.centerX(),
            extBadge.centerY() + 2.6f,
            paint(style.p6OnDark, 6.6f, bold = true, align = Paint.Align.CENTER),
          )
        } else {
          c.drawText(
            lineCode,
            left + 4f,
            rowMidY + 4.2f,
            paint(if (isTJoint) C_TJOINT else style.textColor, lineFont, bold = true, align = Paint.Align.LEFT),
          )
        }

        if (hasSlope) {
          val sv = fixedSlopeRow?.values?.getOrNull(l - 1)
          val sd = fixedSlopeRow?.directions?.getOrNull(l - 1)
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
        val rowCenterCol = rowCenter
        val hasBracketDists = PilingMath.hasCenterBracketDistances(l, rowCells, centerCol = rowCenterCol)
        val pendingShiftBadges = mutableListOf<Triple<Float, Float, String>>()

        for (col in 1..rowCols) {
          val cx = layout.circleCenterX(col, hasAct)
          val cy = y + rowH / 2f
          val isMid = col == rowCenter

          // Dimension line first so circles and the actual-slope pill overlap it cleanly
          if (col < rowCols) {
            val gx0 = cx + radius
            val gx1 = layout.circleCenterX(col + 1, hasAct) - radius
            val distStart = if (hasAct && col == layout.actualAfterCol) gx0 + actualColW else gx0
            val v = gaps["$l|$col"]
            val st = PilingMath.distStatus(v, col, lineLimits, colsCount = rowCols)
            val gapMoves = gapMovesMap[col].orEmpty()
            val lColor =
              when (st) {
                DistStatus.OK -> C_OK
                DistStatus.LOW, DistStatus.HIGH -> C_BAD
                DistStatus.NONE -> C_EMPTY_RING
              }
            val lineY = if (gapMoves.isNotEmpty()) cy + 4.5f else cy
            val dimPaint = strokePaint(lColor, if (st == DistStatus.NONE) 0.9f else 1.4f)
            if (st == DistStatus.NONE) {
              dimPaint.pathEffect = DashPathEffect(floatArrayOf(3f, 3f), 1f)
            }
            c.drawLine(distStart, lineY, gx1, lineY, dimPaint)
            if (st != DistStatus.NONE && gx1 - distStart >= 18f) {
              val tick = 3.2f
              val tickPaint = strokePaint(lColor, 1.1f)
              c.drawLine(distStart, lineY - tick, distStart, lineY + tick, tickPaint)
              c.drawLine(gx1, lineY - tick, gx1, lineY + tick, tickPaint)
            }
            val distCenterX = (distStart + gx1) / 2f
            if (v != null) {
              val isBad = st == DistStatus.LOW || st == DistStatus.HIGH
              val fg =
                when {
                  isBad -> C_BAD
                  st == DistStatus.OK -> C_OK_TEXT
                  else -> style.textColor
                }
              val border =
                when {
                  isBad -> C_BAD
                  st == DistStatus.OK -> C_OK
                  else -> C_LINE
                }
              val baseDistFs = if (gridCols == PilingConstants.MAX_COLS) 7.8f else 8.6f
              val distFs = if (gapMoves.isNotEmpty()) minOf(baseDistFs, 7.6f) else baseDistFs
              val tw = paint(fg, distFs, bold = true).measureText(v) + 5f
              val tr = RectF(distCenterX - tw / 2f, lineY - 6f, distCenterX + tw / 2f, lineY + 6f)
              c.drawRoundRect(tr, 3.5f, 3.5f, fillPaint(if (isBad) C_BAD_BG else Color.WHITE))
              c.drawRoundRect(tr, 3.5f, 3.5f, strokePaint(border, 0.85f))
              c.drawText(v, tr.centerX(), lineY + 2.9f, paint(fg, distFs, bold = true, align = Paint.Align.CENTER))
            }
            if (gapMoves.isNotEmpty()) {
              val shiftText = gapMoves.joinToString(" · ") { (mc, md) -> formatGapShiftBadge(mc, md, siteDirections, style.language) }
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
          val isImplicitHandover =
            PilingMath.isImplicitHandoverPile(
              l,
              col,
              rowCells,
              lineHasBracketDistances = hasBracketDists,
              centerCol = rowCenterCol,
            )
          val pileLabel = "P$col"
          val pileFs = if (col >= 10) 9.3f else 10.1f
          when {
            activeColors.size == 1 -> {
              val colInt = activeColors.first()
              c.drawCircle(cx, cy, radius, fillPaint(colInt))
              c.drawCircle(cx, cy, radius - 0.4f, strokePaint(blendColor(colInt, Color.BLACK, 0.16f), 0.9f))
              c.drawText(
                pileLabel,
                cx,
                cy + 3.9f,
                paint(contrastTextFor(colInt), pileFs, bold = true, align = Paint.Align.CENTER),
              )
            }
            activeColors.size > 1 -> {
              val oval = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
              val sweep = 360f / activeColors.size
              activeColors.forEachIndexed { idx, colInt ->
                c.drawArc(oval, -90f + idx * sweep, sweep, true, fillPaint(colInt))
              }
              val sepPaint = strokePaint(Color.WHITE, 1.1f)
              activeColors.indices.forEach { idx ->
                val ang = Math.toRadians(-90.0 + idx * sweep)
                c.drawLine(
                  cx,
                  cy,
                  cx + (radius * Math.cos(ang)).toFloat(),
                  cy + (radius * Math.sin(ang)).toFloat(),
                  sepPaint,
                )
              }
              c.drawCircle(cx, cy, radius - 0.5f, strokePaint(Color.WHITE, 0.8f))
              val n = activeColors.size
              val avgColor =
                Color.rgb(
                  activeColors.sumOf { Color.red(it) } / n,
                  activeColors.sumOf { Color.green(it) } / n,
                  activeColors.sumOf { Color.blue(it) } / n,
                )
              c.drawText(
                pileLabel,
                cx,
                cy + 3.9f,
                paint(contrastTextFor(avgColor), pileFs, bold = true, align = Paint.Align.CENTER),
              )
            }
            isImplicitHandover -> {
              c.drawCircle(cx, cy, radius, fillPaint(C_OK_BG))
              c.drawCircle(cx, cy, radius - 0.7f, strokePaint(C_OK, 1.5f))
              c.drawText(
                pileLabel,
                cx,
                cy + 3.9f,
                paint(C_OK_TEXT, pileFs, bold = true, align = Paint.Align.CENTER),
              )
              val badgeX = cx + radius * 0.66f
              val badgeY = cy - radius * 0.66f
              c.drawCircle(badgeX, badgeY, 4.6f, fillPaint(Color.WHITE))
              c.drawCircle(badgeX, badgeY, 4.2f, fillPaint(C_OK))
              c.drawText(
                "✓",
                badgeX,
                badgeY + 2.3f,
                paint(Color.WHITE, 5.8f, bold = true, align = Paint.Align.CENTER),
              )
            }
            else -> {
              c.drawCircle(cx, cy, radius, fillPaint(Color.WHITE))
              val dash =
                strokePaint(if (isMid) style.p6 else C_EMPTY_RING, if (isMid) 1.3f else 1f).apply {
                  pathEffect = DashPathEffect(floatArrayOf(3.2f, 2.6f), 0f)
                }
              c.drawCircle(cx, cy, radius - 0.8f, dash)
              c.drawText(
                pileLabel,
                cx,
                cy + 3.9f,
                paint(if (isMid) style.p6Dark else C_EMPTY_INK, pileFs, bold = true, align = Paint.Align.CENTER),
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
            c.drawCircle(cx, cy, radius + 1.2f, strokePaint(style.p6, 2f))
            if (hasAct) {
              drawActualSlopePill(
                c = c,
                slotRect = RectF(layout.actualSlotLeft, y + 4.5f, layout.actualSlotRight, y + rowH - 4.5f),
                act = rowActualSlopes[l],
                fontSize = 8.8f,
                language = style.language,
              )
            }
          }
        }

        pendingShiftBadges.forEach { (distCenterX, maxShiftW, shiftText) ->
          drawShiftBadge(
            c = c,
            centerX = distCenterX,
            top = y + 1.5f,
            bottom = y + 13f,
            maxW = maxShiftW,
            text = shiftText,
            baseFontSize = if (gridCols == PilingConstants.MAX_COLS) 6.6f else 7.2f,
          )
        }

        y += rowH
        val sepColor =
          when {
            l == PilingConstants.EXTERIOR_LINES_MAX -> style.p6
            l % 5 == 0 -> C_GROUP_STRONG
            else -> C_GROUP_LINE
          }
        val sepW =
          when {
            l == PilingConstants.EXTERIOR_LINES_MAX -> 1.8f
            l % 5 == 0 -> 1.1f
            else -> 0.7f
          }
        c.drawLine(left, y, right, y, strokePaint(sepColor, sepW))
      }

      c.drawLine(left, rowsStartY, left, y, strokePaint(C_LINE, 1f))
      c.drawLine(right, rowsStartY, right, y, strokePaint(C_LINE, 1f))
      c.drawLine(left, y, right, y, strokePaint(C_LINE, 1f))

      circlesFooter(c, style, title, pageIdx + 1, totalPages)
      target.endCurrentPage()
    }
    return true
  }

  // ==================== 5. EXECUTIVE SUMMARY & NON-CONFORMANCE ====================
  private val C_WARN = Color.parseColor("#B45309")
  private val C_NEUTRAL = Color.parseColor("#94A3B8")
  private val C_REMAIN = Color.parseColor("#E3E9E7")
  private val C_TRACK = Color.parseColor("#EDF2F0")

  private data class BlockReportInput(
    val block: String,
    val rows: List<Int>,
    val scopeLabel: String,
    val cellsByRow: Map<Int, Map<PointCoord, PileNotes>>,
    val actualsByRow: Map<Int, Map<Int, CenterSlopeActual>>,
    val fixedByRow: Map<Int, SlopeRowData>,
    val limits: Map<Int, DistanceLimit>,
    val exteriorLimits: Map<Int, DistanceLimit>,
    val linePrefix: String,
    val style: ResolvedReportStyle,
    val customCommentTypes: List<CustomCommentType>,
    val noteTypeTitles: Map<String, String>,
    val siteDirections: SiteDirections,
    val scope: ReportScope,
    val visibleExteriorLines: Set<Int> = PilingConstants.ALL_EXTERIOR_LINES,
  ) {
    fun cells(row: Int): Map<PointCoord, PileNotes> = cellsByRow[row].orEmpty()

    fun actuals(row: Int): Map<Int, CenterSlopeActual> = actualsByRow[row].orEmpty()

    fun fixed(row: Int): SlopeRowData? = fixedByRow[row]

    fun isLineVisible(line: Int): Boolean =
      !PilingConstants.isExteriorLine(line) || line in visibleExteriorLines

    fun centerFor(row: Int, line: Int): Int =
      PilingConstants.centerColFor(line, row, scope.centerByRow)

    fun limitsFor(line: Int): Map<Int, DistanceLimit> =
      if (PilingConstants.isExteriorLine(line)) exteriorLimits else limits

    fun lineCode(line: Int): String = PilingMath.formatLineCode(line, linePrefix)

    fun lineNumbers(): List<Int> =
      (1..PilingConstants.LINES).filter { isLineVisible(it) }

    val effectiveRowPiles: Int
      get() =
        (PilingConstants.LINES - PilingConstants.EXTERIOR_LINES_MAX) * PilingConstants.COLS +
          visibleExteriorLines.count { PilingConstants.isExteriorLine(it) } * PilingConstants.EXTERIOR_COLS

    val limitsConfigured: Boolean
      get() = hasConfiguredDistanceLimits(limits, exteriorLimits, visibleExteriorLines)

    companion object {
      fun from(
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
        visibleExteriorLines: Set<Int> = PilingConstants.ALL_EXTERIOR_LINES,
      ): BlockReportInput {
        return BlockReportInput(
          block = block,
          rows = listOf(row),
          scopeLabel = stringsFor(style.language).format("Row %1\$d", row),
          cellsByRow = mapOf(row to rowCells),
          actualsByRow = mapOf(row to rowActualSlopes),
          fixedByRow = if (fixedSlopeRow != null) mapOf(row to fixedSlopeRow) else emptyMap(),
          limits = limits,
          exteriorLimits = exteriorLimits,
          linePrefix = linePrefix,
          style = style,
          customCommentTypes = customCommentTypes,
          noteTypeTitles = noteTypeTitles,
          siteDirections = siteDirections,
          scope = scope,
          visibleExteriorLines = visibleExteriorLines,
        )
      }
    }
  }

  private data class GapTally(
    val total: Int = 0,
    val recorded: Int = 0,
    val ok: Int = 0,
    val low: Int = 0,
    val high: Int = 0,
    val unset: Int = 0,
  ) {
    val violations: Int get() = low + high
    val missing: Int get() = (total - recorded).coerceAtLeast(0)
  }

  private data class SlopeTally(
    val same: Int = 0,
    val opp: Int = 0,
    val missing: Int = 0,
    val fixedRecorded: Int = 0,
    val totalLines: Int = 0,
  )

  private data class NoteDistItem(val label: String, val count: Int, val color: Int)

  private data class IssueColumn(
    val header: String,
    val weight: Float,
    val align: Paint.Align,
    val isStatus: Boolean = false,
  )

  private data class IssueEntry(val cells: List<String>, val severity: Int)

  private data class IssueSection(
    val title: String,
    val subtitle: String,
    val accent: Int,
    val columns: List<IssueColumn>,
    val rows: List<IssueEntry>,
    val emptyText: String,
    val emptyIsWarning: Boolean = false,
  )

  private data class IssueStats(val distances: Int, val slopes: Int, val signatures: Int) {
    val total: Int get() = distances + slopes + signatures
  }

  private data class IssueReportData(val stats: IssueStats, val sections: List<IssueSection>)

  private sealed interface IssuePageItem {
    object Summary : IssuePageItem

    data class Empty(val section: IssueSection) : IssuePageItem

    data class TableSlice(
      val section: IssueSection,
      val from: Int,
      val count: Int,
      val continued: Boolean,
    ) : IssuePageItem
  }

  private fun distIssueColumns(language: String): List<IssueColumn> {
    val strings = stringsFor(language)
    return listOf(
      IssueColumn(strings["Row / line"], 0.20f, if (language == "en") Paint.Align.LEFT else Paint.Align.RIGHT),
      IssueColumn(strings["Distance between"], 0.17f, Paint.Align.CENTER),
      IssueColumn(strings["Value"], 0.14f, Paint.Align.CENTER),
      IssueColumn(strings["Allowed range"], 0.23f, Paint.Align.CENTER),
      IssueColumn(strings["Status"], 0.26f, Paint.Align.CENTER, isStatus = true),
    )
  }

  private fun slopeIssueColumns(language: String): List<IssueColumn> {
    val strings = stringsFor(language)
    return listOf(
      IssueColumn(strings["Row / line"], 0.24f, if (language == "en") Paint.Align.LEFT else Paint.Align.RIGHT),
      IssueColumn(strings["Fixed slope"], 0.26f, Paint.Align.CENTER),
      IssueColumn(strings["Actual slope"], 0.26f, Paint.Align.CENTER),
      IssueColumn(strings["Status"], 0.24f, Paint.Align.CENTER, isStatus = true),
    )
  }

  private fun signIssueColumns(language: String): List<IssueColumn> {
    val strings = stringsFor(language)
    return listOf(
      IssueColumn(strings["Row / line"], 0.24f, if (language == "en") Paint.Align.LEFT else Paint.Align.RIGHT),
      IssueColumn(strings["Pile"], 0.14f, Paint.Align.CENTER),
      IssueColumn(strings["Type"], 0.30f, Paint.Align.CENTER),
      IssueColumn(strings["Note"], 0.32f, Paint.Align.CENTER),
    )
  }

  private fun gapValues(cells: Map<PointCoord, PileNotes>): Map<Pair<Int, Int>, String> {
    val out = linkedMapOf<Pair<Int, Int>, String>()
    cells.forEach { (coord, notes) ->
      val ld = notes.lineDist ?: return@forEach
      val v = ld.v.trim()
      if (v.isEmpty() || kotlin.math.abs(ld.to - coord.col) != 1) return@forEach
      val key = coord.line to minOf(coord.col, ld.to)
      if (!out.containsKey(key) || ld.to > coord.col) out[key] = v
    }
    return out
  }

  private fun tallyGaps(input: BlockReportInput): GapTally {
    var total = 0
    var recorded = 0
    var ok = 0
    var low = 0
    var high = 0
    var unset = 0
    input.rows.forEach { r ->
      val gaps = gapValues(input.cells(r))
      for (line in input.lineNumbers()) {
        val cols = PilingConstants.colsForLine(line)
        val lim = input.limitsFor(line)
        for (gap in 1 until cols) {
          total++
          val v = gaps[line to gap] ?: continue
          recorded++
          when (PilingMath.distStatus(v, gap, lim, colsCount = cols)) {
            DistStatus.OK -> ok++
            DistStatus.LOW -> low++
            DistStatus.HIGH -> high++
            DistStatus.NONE -> unset++
          }
        }
      }
    }
    return GapTally(total, recorded, ok, low, high, unset)
  }

  private fun tallySlopes(input: BlockReportInput): SlopeTally {
    var same = 0
    var opp = 0
    var missing = 0
    var fixedRecorded = 0
    var totalLines = 0
    input.rows.forEach { r ->
      val actuals = input.actuals(r)
      val fixed = input.fixed(r)
      for (line in input.lineNumbers()) {
        totalLines++
        if (fixed?.values?.getOrNull(line - 1) != null) fixedRecorded++
        val act = actuals[line]
        when {
          act == null -> missing++
          act.rel == "opp" -> opp++
          act.rel == "same" || act.v.isNotBlank() -> same++
          else -> missing++
        }
      }
    }
    return SlopeTally(same, opp, missing, fixedRecorded, totalLines)
  }

  private fun collectIssues(input: BlockReportInput): IssueReportData {
    val strings = stringsFor(input.style.language)
    val distRows = mutableListOf<IssueEntry>()
    val slopeRows = mutableListOf<IssueEntry>()
    val signRows = mutableListOf<IssueEntry>()
    input.rows.forEach { r ->
      val cells = input.cells(r)
      val gapMap = gapValues(cells)
      for (line in input.lineNumbers()) {
        val cols = PilingConstants.colsForLine(line)
        val lim = input.limitsFor(line)
        for (gap in 1 until cols) {
          val v = gapMap[line to gap] ?: continue
          val st = PilingMath.distStatus(v, gap, lim, colsCount = cols)
          if (st != DistStatus.LOW && st != DistStatus.HIGH) continue
          val range = PilingMath.rangeText(gap, lim).ifBlank { "—" }
          val statusText = if (st == DistStatus.LOW) strings["Below limit"] else strings["Above limit"]
          distRows.add(
            IssueEntry(
              cells = listOf("R$r · ${input.lineCode(line)}", "P$gap – P${gap + 1}", v, range, statusText),
              severity = if (st == DistStatus.LOW) C_BAD else C_OPP_FG,
            )
          )
        }
      }

      val fixedRow = input.fixed(r)
      val actuals = input.actuals(r)
      for (line in input.lineNumbers()) {
        val act = actuals[line] ?: continue
        if (act.rel != "opp") continue
        val fixedText =
          fixedRow?.let { row ->
            val sv = row.values.getOrNull(line - 1)
            val sd = row.directions.getOrNull(line - 1)
            if (sv != null) formatFixedSlopeText(sv, sd, input.siteDirections) else "—"
          } ?: "—"
        val actualText = if (act.v.isNotBlank()) "⇄ ${act.v}°" else "⇄ ${strings["Reversed"]}"
        slopeRows.add(
          IssueEntry(
            cells = listOf("R$r · ${input.lineCode(line)}", fixedText, actualText, strings["Reversed direction"]),
            severity = C_BAD,
          )
        )
      }

      for (line in input.lineNumbers()) {
        val cols = PilingConstants.colsForLine(line)
        for (col in 1..cols) {
          val notes = cells[PointCoord(line, col)] ?: continue
          val types = mutableListOf<String>()
          if (notes.auger?.sg == "n") types.add(NoteType.AUGER.matrixSymbol(input.style.language))
          if (notes.dth?.sg == "n") types.add(NoteType.DTH.matrixSymbol(input.style.language))
          if (types.isEmpty()) continue
          val noteText =
            notes.sign?.trim()?.takeIf { it.isNotEmpty() } ?: strings["Unsigned"]
          signRows.add(
            IssueEntry(
              cells = listOf("R$r · ${input.lineCode(line)}", "P$col", types.joinToString(" · "), noteText),
              severity = C_WARN,
            )
          )
        }
      }
    }

    val sections =
      listOf(
        IssueSection(
          title = strings["Distances outside limits"],
          subtitle = strings.format("%1\$d cases", distRows.size) +
            if (!input.limitsConfigured) " · ${strings["Limits not configured"]}" else "",
          accent = C_BAD,
          columns = distIssueColumns(input.style.language),
          rows = distRows,
          emptyText =
            if (input.limitsConfigured) strings["All recorded distances are within limits"]
            else strings["Distance limits are not configured for compliance checking"],
          emptyIsWarning = !input.limitsConfigured,
        ),
        IssueSection(
          title = strings["Reversed center slope"],
          subtitle = strings.format("%1\$d cases", slopeRows.size),
          accent = C_BAD,
          columns = slopeIssueColumns(input.style.language),
          rows = slopeRows,
          emptyText = strings["No reversed center slopes"],
        ),
        IssueSection(
          title = strings["Missing signatures"],
          subtitle = strings.format("%1\$d cases", signRows.size),
          accent = C_WARN,
          columns = signIssueColumns(input.style.language),
          rows = signRows,
          emptyText = strings["No missing signatures"],
        ),
      )
    return IssueReportData(IssueStats(distRows.size, slopeRows.size, signRows.size), sections)
  }

  private fun pctText(part: Int, total: Int): String =
    if (total <= 0) "0%" else String.format(Locale.US, "%.1f%%", part * 100.0 / total)

  private fun drawFitted(
    c: Canvas,
    text: String,
    x: Float,
    baseline: Float,
    maxWidth: Float,
    size: Float,
    color: Int,
    bold: Boolean = false,
    align: Paint.Align = Paint.Align.RIGHT,
  ) {
    if (text.isEmpty() || maxWidth <= 0f) return
    val p = paint(color, size, bold, align)
    if (p.measureText(text) > maxWidth) {
      val scaled = (size * (maxWidth / p.measureText(text))).coerceAtLeast(7f)
      p.textSize = scaled
      if (p.measureText(text) > maxWidth) {
        var t = text
        while (t.length > 1 && p.measureText("$t…") > maxWidth) t = t.dropLast(1)
        c.drawText("$t…", x, baseline, p)
        return
      }
    }
    c.drawText(text, x, baseline, p)
  }

  private fun drawCard(c: Canvas, rect: RectF, fill: Int = Color.WHITE) {
    c.drawRoundRect(rect, 10f, 10f, fillPaint(fill))
    c.drawRoundRect(rect, 10f, 10f, strokePaint(C_LINE, 1f))
  }

  private fun drawSectionTitle(
    c: Canvas,
    rightX: Float,
    baseline: Float,
    title: String,
    trailing: String?,
    accent: Int,
    style: ResolvedReportStyle,
  ) {
    c.drawRoundRect(RectF(rightX - 4f, baseline - 11f, rightX, baseline + 3f), 2f, 2f, fillPaint(accent))
    drawFitted(c, title, rightX - 12f, baseline, 430f, 13f, style.textColor, bold = true, align = Paint.Align.RIGHT)
    if (!trailing.isNullOrBlank()) {
      drawFitted(c, trailing, 46f, baseline, 280f, 9.5f, style.muteColor, bold = true, align = Paint.Align.LEFT)
    }
  }

  private fun drawStackedBar(
    c: Canvas,
    left: Float,
    right: Float,
    top: Float,
    height: Float,
    segments: List<Pair<Float, Int>>,
  ) {
    if (right <= left) return
    val radius = height / 2f
    val rect = RectF(left, top, right, top + height)
    c.drawRoundRect(rect, radius, radius, fillPaint(C_TRACK))
    val path =
      android.graphics.Path().apply {
        addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW)
      }
    c.save()
    c.clipPath(path)
    var x = right
    segments.forEach { (fraction, color) ->
      val w = ((right - left) * fraction.coerceIn(0f, 1f)).coerceAtMost(x - left)
      if (w > 0.4f) {
        c.drawRect(x - w, top, x, top + height, fillPaint(color))
        x -= w
      }
    }
    c.restore()
  }

  private fun drawProgressRow(
    c: Canvas,
    left: Float,
    right: Float,
    top: Float,
    label: String,
    valueText: String,
    fraction: Float,
    color: Int,
    style: ResolvedReportStyle,
  ) {
    val labelW = 30f
    drawFitted(c, label, right, top + 8f, labelW, 9.5f, style.textColor, bold = true, align = Paint.Align.RIGHT)
    val vp = paint(style.muteColor, 8.8f, bold = true, align = Paint.Align.LEFT)
    c.drawText(valueText, left, top + 8f, vp)
    val barLeft = left + vp.measureText(valueText) + 7f
    val barRight = right - labelW - 8f
    if (barRight <= barLeft) return
    c.drawRoundRect(RectF(barLeft, top + 1f, barRight, top + 9f), 4f, 4f, fillPaint(C_TRACK))
    val w = (barRight - barLeft) * fraction.coerceIn(0f, 1f)
    if (w > 0.6f) {
      c.drawRoundRect(RectF(barRight - w, top + 1f, barRight, top + 9f), 4f, 4f, fillPaint(color))
    }
  }

  private fun drawLegend(
    c: Canvas,
    right: Float,
    baseline: Float,
    items: List<Triple<String, Int, Int>>,
    style: ResolvedReportStyle,
    size: Float = 9.2f,
  ): Float {
    var lx = right
    items.forEach { (label, count, color) ->
      val text = "$label $count"
      val p = paint(style.textColor, size, bold = true, align = Paint.Align.RIGHT)
      val w = p.measureText(text)
      c.drawCircle(lx - 4.5f, baseline - 3.2f, 3.4f, fillPaint(color))
      c.drawText(text, lx - 12f, baseline, p)
      lx -= (w + 24f)
    }
    return lx
  }

  private fun drawDistributionRow(
    c: Canvas,
    left: Float,
    right: Float,
    top: Float,
    label: String,
    valueText: String,
    fraction: Float,
    color: Int,
    style: ResolvedReportStyle,
  ) {
    val labelW = minOf((right - left) * 0.42f, 104f)
    c.drawCircle(right - 4.5f, top + 6.5f, 3.4f, fillPaint(color))
    drawFitted(c, label, right - 13f, top + 10f, labelW, 9.5f, style.textColor, bold = true, align = Paint.Align.RIGHT)
    val vp = paint(style.muteColor, 8.8f, bold = true, align = Paint.Align.LEFT)
    c.drawText(valueText, left, top + 10f, vp)
    val barLeft = left + vp.measureText(valueText) + 6f
    val barRight = right - labelW - 20f
    if (barRight <= barLeft) return
    c.drawRoundRect(RectF(barLeft, top + 3.5f, barRight, top + 10f), 3.5f, 3.5f, fillPaint(C_TRACK))
    val w = (barRight - barLeft) * fraction.coerceIn(0f, 1f)
    if (w > 0.5f) {
      c.drawRoundRect(RectF(barRight - w, top + 3.5f, barRight, top + 10f), 3.5f, 3.5f, fillPaint(color))
    }
  }

  private fun noteDistribution(
    input: BlockReportInput,
    countsByType: Map<NoteType, Int>,
    customCounts: Map<String, Int>,
  ): List<NoteDistItem> {
    val allCells = linkedMapOf<PointCoord, PileNotes>()
    input.rows.forEach { allCells.putAll(input.cells(it)) }
    val orderedCustom = resolveOrderedCustomTypes(input.customCommentTypes, allCells)
    val items = mutableListOf<NoteDistItem>()
    NoteType.entries
      .filter { it != NoteType.HANDOVER && input.scope.noteVisible(it) }
      .forEach { type ->
        val count = countsByType[type] ?: 0
        if (count > 0) {
          items.add(NoteDistItem(type.displayName(input.noteTypeTitles, input.style.language), count, type.color.toArgb()))
        }
      }
    orderedCustom.filter { input.scope.customVisible(it.id) }.forEach { ct ->
      val count = customCounts[ct.id] ?: 0
      if (count > 0) {
        items.add(
          NoteDistItem(ct.name, count, parseColorSafe(ct.colorHex, Color.parseColor("#0891B2")))
        )
      }
    }
    return items.sortedByDescending { it.count }.take(10)
  }

  private fun drawSummary(target: PageTarget, input: BlockReportInput): Boolean {
    val c = target.startNewPage(1)
    val style = input.style
    val strings = stringsFor(style.language)
    val date = PilingMath.todayFormatted()
    drawMatrixStyleHeader(
      c,
      strings["Executive summary"],
      "${input.block} · ${input.scopeLabel}",
      "🕐 ${PilingMath.nowTimeFormatted()} · $date · ${input.siteDirections.compactSummary(input.linePrefix, style.language)}",
      style,
    )

    val cellsAll = input.rows.associateWith { input.cells(it) }
    val metrics =
      PilingMath.computeBlockDashboardMetrics(
        cellsAll,
        input.scope.centerByRow,
        input.visibleExteriorLines,
      )
    val scopedRows = metrics.rowSummaries.filter { it.row in input.rows }
    val rowPiles = input.effectiveRowPiles
    val totalPiles = (input.rows.size * rowPiles).coerceAtLeast(1)
    val totalLines = scopedRows.sumOf { it.totalLines }.coerceAtLeast(1)
    val handover = metrics.handoverPilesCount.coerceIn(0, totalPiles)
    val incomplete = metrics.incompletePilesCount.coerceIn(0, totalPiles - handover)
    val remaining = (totalPiles - handover - incomplete).coerceAtLeast(0)
    val commented =
      cellsAll.values.sumOf { row ->
        row.entries.count { (coord, notes) ->
          input.isLineVisible(coord.line) && notes.hasAnyComment()
        }
      }
    val scopedTypeCounts = mutableMapOf<NoteType, Int>()
    val scopedCustomCounts = mutableMapOf<String, Int>()
    scopedRows.forEach { row ->
      row.countsByType.forEach { (type, count) ->
        if (count > 0) scopedTypeCounts[type] = (scopedTypeCounts[type] ?: 0) + count
      }
      row.customCounts.forEach { (id, count) ->
        if (count > 0) scopedCustomCounts[id] = (scopedCustomCounts[id] ?: 0) + count
      }
    }
    val gaps = tallyGaps(input)
    val slopes = tallySlopes(input)
    val issues = collectIssues(input)
    val distribution = noteDistribution(input, scopedTypeCounts, scopedCustomCounts)

    val left = 30f
    val right = PAGE_W - 30f
    val width = right - left
    val gap = 10f
    val kpiW = (width - gap * 3f) / 4f
    val kpiTop = 94f
    val kpiH = 76f
    val kpiCards =
      listOf(
        Quad(
          strings["Ready for handover status"],
          handover.toString(),
          strings.format("%1\$s of %2\$d piles", pctText(handover, totalPiles), totalPiles),
          C_OK,
        ),
        Quad(
          strings["Fully ready lines"],
          metrics.readyLinesCount.toString(),
          strings.format("%1\$s of %2\$d lines", pctText(metrics.readyLinesCount, totalLines), totalLines),
          style.p6,
        ),
        Quad(
          strings["Open points"],
          commented.toString(),
          strings.format("out of %1\$d piles", totalPiles),
          style.accent,
        ),
        Quad(
          strings["Non-conformance"],
          issues.stats.total.toString(),
          strings.format(
            "Distances %1\$d · Slope %2\$d · Signature %3\$d",
            issues.stats.distances,
            issues.stats.slopes,
            issues.stats.signatures,
          ),
          if (issues.stats.total > 0) C_BAD else C_OK,
        ),
      )
    kpiCards.forEachIndexed { idx, card ->
      val xR = right - idx * (kpiW + gap)
      drawKpiCard(c, RectF(xR - kpiW, kpiTop, xR, kpiTop + kpiH), card, style)
    }

    // Readiness
    val readinessTop = 186f
    val readinessH = 142f
    drawCard(c, RectF(left, readinessTop, right, readinessTop + readinessH))
    drawSectionTitle(
      c,
      right - 16f,
      readinessTop + 22f,
      strings["Handover readiness"],
      "$handover / $totalPiles · ${pctText(handover, totalPiles)}",
      C_OK,
      style,
    )
    drawStackedBar(
      c,
      left + 16f,
      right - 16f,
      readinessTop + 34f,
      15f,
      listOf(
        handover.toFloat() / totalPiles to C_OK,
        incomplete.toFloat() / totalPiles to C_OPP_FG,
        remaining.toFloat() / totalPiles to C_REMAIN,
      ),
    )
    drawLegend(
      c,
      right - 16f,
      readinessTop + 68f,
      listOf(
        Triple(strings["Ready for handover status"], handover, C_OK),
        Triple(strings["In progress"], incomplete, C_OPP_FG),
        Triple(strings["Not started"], remaining, C_REMAIN),
      ),
      style,
      size = 9.2f,
    )
    val rowY0 = readinessTop + 82f
    input.rows.forEachIndexed { idx, r ->
      val rowSummary = metrics.rowSummaries.firstOrNull { it.row == r }
      val rowHandover = (rowSummary?.handoverPilesCount ?: 0).coerceIn(0, rowPiles)
      drawProgressRow(
        c,
        left + 16f,
        right - 16f,
        rowY0 + idx * 18f,
        "R$r",
        "$rowHandover/$rowPiles · ${pctText(rowHandover, rowPiles)}",
        rowHandover.toFloat() / rowPiles,
        C_OK,
        style,
      )
    }

    // Notes distribution
    val notesTop = 344f
    val notesH = 200f
    drawCard(c, RectF(left, notesTop, right, notesTop + notesH))
    drawSectionTitle(
      c,
      right - 16f,
      notesTop + 22f,
      strings["Notes distribution"],
      strings.format("Total %1\$d notes", commented),
      style.accent,
      style,
    )
    if (distribution.isEmpty()) {
      c.drawText(
        strings["No comments are recorded in this block yet."],
        (left + right) / 2f,
        notesTop + 100f,
        paint(style.muteColor, 10.5f, bold = true, align = Paint.Align.CENTER),
      )
    } else {
      val colGap = 22f
      val colW = (width - 32f - colGap) / 2f
      val maxCount = distribution.maxOf { it.count }.coerceAtLeast(1)
      distribution.take(10).forEachIndexed { idx, item ->
        val col = idx / 5
        val row = idx % 5
        val colRight = right - 16f - col * (colW + colGap)
        drawDistributionRow(
          c,
          colRight - colW,
          colRight,
          notesTop + 40f + row * 29f,
          item.label,
          item.count.toString(),
          item.count.toFloat() / maxCount,
          item.color,
          style,
        )
      }
    }

    // Distances compliance
    val distTop = 560f
    val distH = 126f
    drawCard(c, RectF(left, distTop, right, distTop + distH))
    drawSectionTitle(
      c,
      right - 16f,
      distTop + 22f,
      strings["Distance compliance"],
      strings.format("%1\$d / %2\$d distances recorded", gaps.recorded, gaps.total),
      style.p6,
      style,
    )
    val gapTotal = gaps.total.coerceAtLeast(1).toFloat()
    drawStackedBar(
      c,
      left + 16f,
      right - 16f,
      distTop + 34f,
      15f,
      listOf(
        gaps.ok / gapTotal to C_OK,
        gaps.low / gapTotal to C_BAD,
        gaps.high / gapTotal to C_OPP_FG,
        gaps.unset / gapTotal to C_NEUTRAL,
        gaps.missing / gapTotal to C_REMAIN,
      ),
    )
    drawLegend(
      c,
      right - 16f,
      distTop + 64f,
      listOf(
        Triple(strings["Matching"], gaps.ok, C_OK),
        Triple(strings["Low"], gaps.low, C_BAD),
        Triple(strings["High"], gaps.high, C_OPP_FG),
        Triple(strings["No limit"], gaps.unset, C_NEUTRAL),
        Triple(strings["Not recorded"], gaps.missing, C_REMAIN),
      ),
      style,
      size = 8.8f,
    )
    val distLine1 =
      when {
        !input.limitsConfigured -> strings["Distance limits are not configured — compliance checking is unavailable."]
        gaps.violations > 0 -> strings.format("%1\$d distances are outside the allowed limits.", gaps.violations)
        gaps.recorded > 0 -> strings["All recorded distances are within limits."]
        else -> strings["No distances are recorded yet."]
      }
    val distLine1Color =
      when {
        !input.limitsConfigured -> C_WARN
        gaps.violations > 0 -> C_BAD
        gaps.recorded > 0 -> C_OK
        else -> style.muteColor
      }
    drawFitted(c, distLine1, right - 16f, distTop + 88f, width - 32f, 10f, distLine1Color, bold = true, align = Paint.Align.RIGHT)
    val distLine2 =
      buildString {
        if (gaps.missing > 0) append(strings.format("%1\$d distances are not recorded yet.", gaps.missing))
        if (gaps.unset > 0) {
          if (isNotEmpty()) append("  ")
          append(strings.format("%1\$d recorded distances have no configured limits.", gaps.unset))
        }
      }
    if (distLine2.isNotEmpty()) {
      drawFitted(c, distLine2, right - 16f, distTop + 106f, width - 32f, 9.2f, style.muteColor, align = Paint.Align.RIGHT)
    }

    // Slopes
    val slopeTop = 702f
    val slopeH = 96f
    drawCard(c, RectF(left, slopeTop, right, slopeTop + slopeH))
    drawSectionTitle(
      c,
      right - 16f,
      slopeTop + 22f,
      strings["Center slope"],
      strings.format("Actual slope %1\$d / %2\$d lines", slopes.same + slopes.opp, slopes.totalLines),
      style.p6,
      style,
    )
    val statW = (width - 32f - 30f) / 4f
    val statCells =
      listOf(
        Quad(strings["Matching"], slopes.same.toString(), "", C_OK),
        Quad(strings["Reversed"], slopes.opp.toString(), "", C_BAD),
        Quad(strings["No actual"], slopes.missing.toString(), "", C_NEUTRAL),
        Quad(strings["Fixed recorded"], "${slopes.fixedRecorded}/${slopes.totalLines}", "", style.p6),
      )
    statCells.forEachIndexed { idx, stat ->
      val xR = right - 16f - idx * (statW + 10f)
      val rect = RectF(xR - statW, slopeTop + 32f, xR, slopeTop + 80f)
      c.drawRoundRect(rect, 8f, 8f, fillPaint(Color.parseColor("#F8FAF9")))
      drawFitted(
        c,
        stat.value,
        rect.centerX(),
        rect.top + 26f,
        statW - 10f,
        17f,
        stat.color,
        bold = true,
        align = Paint.Align.CENTER,
      )
      drawFitted(
        c,
        stat.label,
        rect.centerX(),
        rect.top + 42f,
        statW - 10f,
        9.2f,
        style.muteColor,
        bold = true,
        align = Paint.Align.CENTER,
      )
    }

    // Insights
    val insightTop = 814f
    val insightH = 136f
    drawCard(c, RectF(left, insightTop, right, insightTop + insightH))
    drawSectionTitle(c, right - 16f, insightTop + 22f, strings["Quick insights"], null, C_WARN, style)
    val worst =
      input.rows.minByOrNull { r ->
        (metrics.rowSummaries.firstOrNull { it.row == r }?.handoverPilesCount ?: 0).toDouble() / rowPiles
      }
    val insightLines = mutableListOf<Pair<String, Int>>()
    val tJoints = input.scope.visibleTJointLines()
    if (tJoints.isNotEmpty()) {
      insightLines.add(
        tJointLinesLabel(input.scope, input.linePrefix, style.language) to C_TJOINT
      )
    }
    insightLines.add(
      strings.format(
        "Handover readiness %1\$s — %2\$d piles ready out of %3\$d.",
        pctText(handover, totalPiles),
        handover,
        totalPiles,
      ) to C_OK
    )
    if (input.rows.size > 1 && worst != null) {
      val worstCount = metrics.rowSummaries.firstOrNull { it.row == worst }?.handoverPilesCount ?: 0
      insightLines.add(
        strings.format(
          "Lowest readiness: R%1\$d at %2\$s (%3\$d/%4\$d).",
          worst,
          pctText(worstCount, rowPiles),
          worstCount,
          rowPiles,
        ) to style.p6
      )
    }
    distribution.firstOrNull()?.let { top ->
      insightLines.add(
        strings.format("Most frequent comment: %1\$s (%2\$d).", top.label, top.count) to top.color
      )
    }
    val actionable = issues.stats.total
    insightLines.add(
      if (actionable > 0) {
        strings.format(
          "Items requiring action: %1\$d (%2\$d distances · %3\$d slope · %4\$d signatures).",
          actionable,
          issues.stats.distances,
          issues.stats.slopes,
          issues.stats.signatures,
        ) to C_BAD
      } else {
        strings["No non-conformance items are recorded."] to C_OK
      }
    )
    insightLines.take(5).forEachIndexed { idx, line ->
      val baseline = insightTop + 46f + idx * 20f
      c.drawRoundRect(RectF(right - 20f, baseline - 9f, right - 16f, baseline - 5f), 1.5f, 1.5f, fillPaint(line.second))
      drawFitted(c, line.first, right - 26f, baseline, width - 52f, 10.4f, style.textColor, align = Paint.Align.RIGHT)
    }

    // Sign-off
    val signTop = 966f
    val signH = 86f
    drawCard(c, RectF(left, signTop, right, signTop + signH))
    val signLabels = listOf(strings["Prepared by"], strings["Reviewed by"], strings["Approved by"])
    val signW = (width - 32f) / 3f
    signLabels.forEachIndexed { idx, label ->
      val xR = right - 16f - idx * signW
      val xL = xR - signW
      c.drawText(
        label,
        (xL + xR) / 2f,
        signTop + 26f,
        paint(style.textColor, 11f, bold = true, align = Paint.Align.CENTER),
      )
      c.drawLine(xL + 18f, signTop + 52f, xR - 18f, signTop + 52f, strokePaint(Color.parseColor("#B8C4C0"), 1f))
      c.drawText(
        strings["Name / signature / date"],
        (xL + xR) / 2f,
        signTop + 68f,
        paint(style.muteColor, 8.4f, bold = true, align = Paint.Align.CENTER),
      )
    }

    drawFooter(c, "${input.block} · ${input.scopeLabel}", date, 1, 1, style)
    target.endCurrentPage()
    return true
  }

  private fun drawKpiCard(
    c: Canvas,
    rect: RectF,
    card: Quad,
    style: ResolvedReportStyle,
  ) {
    drawCard(c, rect)
    c.drawRoundRect(
      RectF(rect.right - 5f, rect.top + 10f, rect.right - 1f, rect.bottom - 10f),
      2f,
      2f,
      fillPaint(card.color),
    )
    drawFitted(c, card.label, rect.right - 14f, rect.top + 21f, rect.width() - 24f, 10.2f, style.muteColor, bold = true, align = Paint.Align.RIGHT)
    drawFitted(c, card.value, rect.right - 14f, rect.top + 47f, rect.width() - 24f, 22f, style.textColor, bold = true, align = Paint.Align.RIGHT)
    if (card.sub.isNotBlank()) {
      drawFitted(c, card.sub, rect.right - 14f, rect.top + 65f, rect.width() - 24f, 8.6f, style.muteColor, align = Paint.Align.RIGHT)
    }
  }

  private data class Quad(val label: String, val value: String, val sub: String, val color: Int)

  private fun drawIssues(target: PageTarget, input: BlockReportInput): Boolean {
    val style = input.style
    val strings = stringsFor(style.language)
    val issues = collectIssues(input)
    val date = PilingMath.todayFormatted()
    val left = 30f
    val right = PAGE_W - 30f
    val pageTop = 96f
    val pageBottom = PAGE_H - 62f
    val summaryH = 88f
    val titleH = 28f
    val headerH = 22f
    val rowH = 22f
    val sectionGap = 14f
    val emptyH = 46f

    val pages = mutableListOf<MutableList<IssuePageItem>>()
    var current = mutableListOf<IssuePageItem>()
    var y = pageTop
    current.add(IssuePageItem.Summary)
    y += summaryH + 12f
    issues.sections.forEach { section ->
      if (section.rows.isEmpty()) {
        if (y + emptyH + sectionGap > pageBottom) {
          pages.add(current)
          current = mutableListOf()
          y = pageTop
        }
        current.add(IssuePageItem.Empty(section))
        y += emptyH + sectionGap
      } else {
        var from = 0
        while (from < section.rows.size) {
          if (y + titleH + headerH + rowH > pageBottom) {
            pages.add(current)
            current = mutableListOf()
            y = pageTop
          }
          val fit =
            ((pageBottom - y - titleH - headerH - sectionGap) / rowH).toInt().coerceAtLeast(1)
          val count = minOf(fit, section.rows.size - from)
          current.add(IssuePageItem.TableSlice(section, from, count, from > 0))
          y += titleH + headerH + count * rowH + sectionGap
          from += count
          if (from < section.rows.size) {
            pages.add(current)
            current = mutableListOf()
            y = pageTop
          }
        }
      }
    }
    if (current.isNotEmpty()) pages.add(current)

    pages.forEachIndexed { pageIdx, items ->
      val c = target.startNewPage(pageIdx + 1)
      drawMatrixStyleHeader(
        c,
        strings["Non-conformance report"],
        "${input.block} · ${input.scopeLabel}",
        "🕐 ${PilingMath.nowTimeFormatted()} · $date",
        style,
      )
      var cursor = pageTop
      items.forEach { item ->
        when (item) {
          is IssuePageItem.Summary -> {
            drawIssueSummary(c, issues, input, cursor, left, right, style)
            cursor += summaryH + 12f
          }
          is IssuePageItem.Empty -> {
            drawIssueEmpty(c, item.section, cursor, left, right, style)
            cursor += emptyH + sectionGap
          }
          is IssuePageItem.TableSlice -> {
            drawIssueTable(c, item, cursor, left, right, style)
            cursor += titleH + headerH + item.count * rowH + sectionGap
          }
        }
      }
      drawFooter(c, "${input.block} · ${input.scopeLabel}", date, pageIdx + 1, pages.size, style)
      target.endCurrentPage()
    }
    return true
  }

  private fun drawIssueSummary(
    c: Canvas,
    issues: IssueReportData,
    input: BlockReportInput,
    top: Float,
    left: Float,
    right: Float,
    style: ResolvedReportStyle,
  ) {
    val strings = stringsFor(style.language)
    val gap = 8f
    val cardW = (right - left - gap * 3f) / 4f
    val cards =
      listOf(
        Quad(strings["Distances outside limits"], issues.stats.distances.toString(), if (input.limitsConfigured) strings["distance"] else strings["Not checked"], C_BAD),
        Quad(strings["Reversed slope"], issues.stats.slopes.toString(), strings["line"], C_OPP_FG),
        Quad(strings["Missing signatures"], issues.stats.signatures.toString(), strings["pile"], C_WARN),
        Quad(strings["Total items"], issues.stats.total.toString(), strings["Requires action"], if (issues.stats.total > 0) C_BAD else C_OK),
      )
    cards.forEachIndexed { idx, card ->
      val xR = right - idx * (cardW + gap)
      val rect = RectF(xR - cardW, top, xR, top + 72f)
      drawCard(c, rect)
      c.drawRoundRect(
        RectF(rect.right - 5f, rect.top + 10f, rect.right - 1f, rect.bottom - 10f),
        2f,
        2f,
        fillPaint(card.color),
      )
      drawFitted(c, card.label, rect.right - 13f, rect.top + 21f, cardW - 22f, 9.6f, style.muteColor, bold = true, align = Paint.Align.RIGHT)
      drawFitted(c, card.value, rect.right - 13f, rect.top + 46f, cardW - 22f, 21f, card.color, bold = true, align = Paint.Align.RIGHT)
      drawFitted(c, card.sub, rect.right - 13f, rect.top + 63f, cardW - 22f, 8.4f, style.muteColor, align = Paint.Align.RIGHT)
    }
    c.drawText(
      if (issues.stats.total > 0) {
        strings["Automatic report from site data — every item below requires action or approval."]
      } else {
        strings["Automatic report from site data — there are no open items; the block is ready for approval."]
      },
      right,
      top + 84f,
      paint(style.muteColor, 9.4f, bold = true, align = Paint.Align.RIGHT),
    )
  }

  private fun drawIssueEmpty(
    c: Canvas,
    section: IssueSection,
    top: Float,
    left: Float,
    right: Float,
    style: ResolvedReportStyle,
  ) {
    val rect = RectF(left, top, right, top + 40f)
    drawCard(c, rect)
    val color = if (section.emptyIsWarning) C_WARN else C_OK
    c.drawRoundRect(RectF(right - 5f, top + 9f, right - 1f, top + 31f), 2f, 2f, fillPaint(color))
    c.drawCircle(right - 28f, top + 20f, 9f, fillPaint(blendColor(color, Color.WHITE, 0.86f)))
    c.drawText(
      if (section.emptyIsWarning) "!" else "✓",
      right - 28f,
      top + 24.5f,
      paint(color, 12f, bold = true, align = Paint.Align.CENTER),
    )
    drawFitted(c, section.title, right - 44f, top + 18f, right - left - 130f, 11.5f, style.textColor, bold = true, align = Paint.Align.RIGHT)
    drawFitted(c, section.emptyText, right - 44f, top + 32f, right - left - 130f, 9.2f, style.muteColor, align = Paint.Align.RIGHT)
    c.drawText(stringsFor(style.language).format("0 %1\$s", stringsFor(style.language)["cases"]), left + 16f, top + 25f, paint(color, 9.2f, bold = true, align = Paint.Align.LEFT))
  }

  private fun drawIssueTable(
    c: Canvas,
    slice: IssuePageItem.TableSlice,
    top: Float,
    left: Float,
    right: Float,
    style: ResolvedReportStyle,
  ) {
    val section = slice.section
    val rows = section.rows.subList(slice.from, slice.from + slice.count)
    c.drawRoundRect(RectF(right - 4f, top + 5f, right, top + 21f), 2f, 2f, fillPaint(section.accent))
    drawFitted(
      c,
      section.title + if (slice.continued) " (${stringsFor(style.language)["continued"]})" else "",
      right - 12f,
      top + 18f,
      460f,
      13f,
      style.textColor,
      bold = true,
      align = Paint.Align.RIGHT,
    )
    drawFitted(c, section.subtitle, left, top + 18f, 240f, 9.2f, style.muteColor, bold = true, align = Paint.Align.LEFT)

    val tableTop = top + 28f
    val tableBottom = tableTop + 22f + rows.size * 22f
    val tableRect = RectF(left, tableTop, right, tableBottom)
    val path =
      android.graphics.Path().apply {
        addRoundRect(tableRect, 6f, 6f, android.graphics.Path.Direction.CW)
      }
    val layout = issueColumnsLayout(left, right, section.columns)
    c.save()
    c.clipPath(path)
    c.drawRect(left, tableTop, right, tableTop + 22f, fillPaint(style.headerBg))
    layout.forEach { (colLeft, colRight, col) ->
      val x =
        when (col.align) {
          Paint.Align.RIGHT -> colRight - 7f
          Paint.Align.LEFT -> colLeft + 7f
          else -> (colLeft + colRight) / 2f
        }
      drawFitted(c, col.header, x, tableTop + 14.5f, colRight - colLeft - 10f, 9f, style.onHeaderBg, bold = true, align = col.align)
      if (colLeft > left + 1f) {
        c.drawLine(colLeft, tableTop, colLeft, tableBottom, strokePaint(Color.parseColor("#D7E0DD"), 0.8f))
      }
    }
    var rowTop = tableTop + 22f
    rows.forEachIndexed { idx, entry ->
      if (idx % 2 == 1) {
        c.drawRect(left, rowTop, right, rowTop + 22f, fillPaint(C_ROW_ALT))
      }
      layout.forEachIndexed { colIdx, colTuple ->
        val colLeft = colTuple.first
        val colRight = colTuple.second
        val col = colTuple.third
        val text = entry.cells.getOrNull(colIdx).orEmpty()
        if (col.isStatus) {
          drawIssueStatusPill(c, colLeft, colRight, rowTop, 22f, text, entry.severity)
        } else {
          val x =
            when (col.align) {
              Paint.Align.RIGHT -> colRight - 7f
              Paint.Align.LEFT -> colLeft + 7f
              else -> (colLeft + colRight) / 2f
            }
          drawFitted(
            c,
            text,
            x,
            rowTop + 14.5f,
            colRight - colLeft - 10f,
            9.2f,
            if (colIdx == 0) style.textColor else style.textColor,
            bold = colIdx == 0,
            align = col.align,
          )
        }
      }
      c.drawLine(left, rowTop + 22f, right, rowTop + 22f, strokePaint(Color.parseColor("#E7EDEB"), 0.8f))
      rowTop += 22f
    }
    c.restore()
    c.drawRoundRect(tableRect, 6f, 6f, strokePaint(C_LINE, 1f))
  }

  private fun issueColumnsLayout(
    left: Float,
    right: Float,
    columns: List<IssueColumn>,
  ): List<Triple<Float, Float, IssueColumn>> {
    val total = right - left
    var x = right
    return columns.map { col ->
      val w = total * col.weight
      val item = Triple(x - w, x, col)
      x -= w
      item
    }
  }

  private fun drawIssueStatusPill(
    c: Canvas,
    colLeft: Float,
    colRight: Float,
    rowTop: Float,
    rowHeight: Float,
    text: String,
    color: Int,
  ) {
    if (text.isBlank()) return
    val p = paint(color, 8.6f, bold = true, align = Paint.Align.CENTER)
    val maxW = (colRight - colLeft - 8f).coerceAtLeast(12f)
    if (p.measureText(text) > maxW) {
      p.textSize = (8.6f * (maxW / p.measureText(text))).coerceAtLeast(6.5f)
    }
    val w = (p.measureText(text) + 10f).coerceAtMost(maxW)
    val centerX = (colLeft + colRight) / 2f
    val rect = RectF(centerX - w / 2f, rowTop + 4f, centerX + w / 2f, rowTop + rowHeight - 4f)
    c.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, fillPaint(blendColor(color, Color.WHITE, 0.86f)))
    c.drawRoundRect(rect, rect.height() / 2f, rect.height() / 2f, strokePaint(color, 0.8f))
    c.drawText(text, centerX, rect.centerY() + p.textSize * 0.34f, p)
  }
}
