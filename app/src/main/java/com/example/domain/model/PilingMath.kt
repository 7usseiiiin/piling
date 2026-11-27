package com.example.domain.model

import androidx.compose.runtime.Immutable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.tan

object PilingMath {
  private val DIR_EN = mapOf("N" to "North", "S" to "South", "E" to "East", "W" to "West")
  private val DIR_AR = mapOf("N" to "شمال", "S" to "جنوب", "E" to "شرق", "W" to "غرب")
  private val NUMERIC_REGEX = Regex("^[-+]?\\d+(\\.\\d+)?$")

  fun normalizeLinePrefix(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return PilingConstants.DEFAULT_LINE_PREFIX
    return trimmed.uppercase(Locale.US).take(4)
  }

  fun formatLineCode(
    line: Int,
    linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  ): String = "${normalizeLinePrefix(linePrefix)}$line"

  fun normalizeHexColor(raw: String?, fallback: String): String {
    val cleaned = raw?.trim()?.removePrefix("#").orEmpty().uppercase(Locale.US)
    return if (cleaned.length == 6 && cleaned.all { it in '0'..'9' || it in 'A'..'F' }) {
      "#$cleaned"
    } else {
      fallback
    }
  }

  fun parseComposeColor(hex: String?, fallback: androidx.compose.ui.graphics.Color): androidx.compose.ui.graphics.Color {
    val norm = normalizeHexColor(hex, "")
    if (norm.isEmpty()) return fallback
    return runCatching {
      androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(norm))
    }.getOrDefault(fallback)
  }

  fun nowTimeFormatted(): String =
    java.text.SimpleDateFormat("HH:mm", Locale.US).format(java.util.Date())

  fun todayFormatted(): String {
    return SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
  }

  fun parseNum(raw: String?): Double? {
    if (raw == null) return null
    val sb = StringBuilder(raw.length)
    for (ch in raw.trim()) {
      when {
        ch in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - 0x0660)).toChar())
        ch == '٫' || ch == ',' -> sb.append('.')
        else -> sb.append(ch)
      }
    }
    return sb.toString().toDoubleOrNull()
  }

  fun distStatus(
    raw: String?,
    gapIndex: Int,
    limits: Map<Int, DistanceLimit>,
    colsCount: Int = PilingConstants.MAX_COLS,
  ): DistStatus {
    val value = parseNum(raw) ?: return DistStatus.NONE
    if (gapIndex !in 1 until colsCount) return DistStatus.NONE
    val lim = limits[gapIndex] ?: return DistStatus.NONE
    val lo = parseNum(lim.min)
    val hi = parseNum(lim.max)
    if (lo == null && hi == null) return DistStatus.NONE
    if (lo != null && value < lo) return DistStatus.LOW
    if (hi != null && value > hi) return DistStatus.HIGH
    return DistStatus.OK
  }

  fun rangeText(gapIndex: Int, limits: Map<Int, DistanceLimit>): String {
    val lim = limits[gapIndex] ?: return ""
    if (lim.min.isBlank() && lim.max.isBlank()) return ""
    val lo = lim.min.ifBlank { "؟" }
    val hi = lim.max.ifBlank { "؟" }
    return "$lo – $hi"
  }

  fun formatMoveCm(absCm: Double): String {
    val tenths = (absCm * 10.0).roundToInt()
    return if (tenths % 10 == 0) {
      (tenths / 10).toString()
    } else {
      String.format(Locale.US, "%.1f", tenths / 10.0)
    }
  }

  fun solveLineMoves(
    vals: DoubleArray,
    limits: Map<Int, DistanceLimit>,
    midCol: Int =
      if (vals.size >= PilingConstants.EXTERIOR_COLS - 1) PilingConstants.EXTERIOR_MID
      else PilingConstants.MID,
  ): IntArray? {
    val gapCount =
      if (vals.size >= PilingConstants.EXTERIOR_COLS - 1) PilingConstants.EXTERIOR_COLS - 1
      else PilingConstants.COLS - 1
    if (vals.size < gapCount) return null
    return solvePartialLineMoves(
      vals = vals.take(gapCount).map { it },
      limits = limits,
      colsCount = gapCount + 1,
      midCol = midCol,
    )
  }

  fun solvePartialLineMoves(
    vals: List<Double?>,
    limits: Map<Int, DistanceLimit>,
    colsCount: Int = (vals.size + 1).coerceIn(PilingConstants.COLS, PilingConstants.MAX_COLS),
    midCol: Int =
      if (colsCount >= PilingConstants.EXTERIOR_COLS) PilingConstants.EXTERIOR_MID
      else PilingConstants.MID,
  ): IntArray? {
    val n = colsCount.coerceAtLeast(2)
    if ((0 until n - 1).all { vals.getOrNull(it) == null }) return null

    val r = 300 // +/- 300 mm
    val size = 2 * r + 1
    val inf = 1e12

    val w = DoubleArray(n + 1)
    for (i in 1..n) {
      w[i] =
        when (i) {
          midCol -> 4.0
          1, n -> 1.5
          else -> 1.0
        }
    }

    val moves = IntArray(n + 1)
    var g = 1
    while (g < n) {
      if (vals.getOrNull(g - 1) == null) {
        g++
        continue
      }
      val startGap = g
      while (g + 1 < n && vals.getOrNull(g) != null) {
        g++
      }
      val endGap = g
      g++

      val startPile = startGap
      val endPile = endGap + 1
      val segLen = endPile - startPile + 1
      val f = Array(segLen) { DoubleArray(size) { inf } }
      val pr = Array(segLen) { IntArray(size) }

      for (d in -r..r) {
        f[0][d + r] = w[startPile] * abs(d)
      }
      for (gap in startGap..endGap) {
        val segIdx = gap - startGap
        val lim = limits[gap] ?: DistanceLimit()
        val a = parseNum(lim.min)
        val b = parseNum(lim.max)
        val mm = (vals[gap - 1]!! * 1000.0).roundToInt()
        val dl = if (a == null) -1_000_000_000 else (a * 1000.0).roundToInt() - mm
        val dh = if (b == null) 1_000_000_000 else (b * 1000.0).roundToInt() - mm
        val nextPile = gap + 1

        for (e in -r..r) {
          val lo = max(-r, e - dh)
          val hi = min(r, e - dl)
          var best = inf
          var bp = 0
          for (d in lo..hi) {
            val cost = f[segIdx][d + r]
            if (cost < best) {
              best = cost
              bp = d
            }
          }
          f[segIdx + 1][e + r] = if (best >= inf) inf else best + w[nextPile] * abs(e)
          pr[segIdx + 1][e + r] = bp
        }
      }

      var bd = 0
      var bc = inf
      for (d in -r..r) {
        if (f[segLen - 1][d + r] < bc) {
          bc = f[segLen - 1][d + r]
          bd = d
        }
      }
      if (bc >= inf) return null

      moves[endPile] = bd
      for (idx in segLen - 1 downTo 1) {
        val pile = startPile + idx
        moves[pile - 1] = pr[idx][moves[pile] + r]
      }
    }

    return moves
  }

  private fun formatMetersFromMm(mm: Int): String {
    return String.format(Locale.US, "%.3f", mm / 1000.0).replace(Regex("(\\.\\d\\d)0$"), "$1")
  }

  fun movePlanText(
    vals: DoubleArray,
    limits: Map<Int, DistanceLimit>,
    siteDirections: SiteDirections = SiteDirections(),
  ): String =
    movePlanText(
      vals = vals.toList(),
      limits = limits,
      colsCount = vals.size + 1,
      midCol =
        if (vals.size >= PilingConstants.EXTERIOR_COLS - 1) PilingConstants.EXTERIOR_MID
        else PilingConstants.MID,
      siteDirections = siteDirections,
    )

  /** Returns "N" or "S" based on SiteDirections for P1 vs P11/P12. */
  fun moveDirectionCode(
    moveMm: Int,
    siteDirections: SiteDirections = SiteDirections(),
  ): String = siteDirections.moveDirectionForMm(moveMm)

  fun movePlanText(
    vals: List<Double?>,
    limits: Map<Int, DistanceLimit>,
    colsCount: Int = (vals.size + 1).coerceIn(PilingConstants.COLS, PilingConstants.MAX_COLS),
    midCol: Int =
      if (colsCount >= PilingConstants.EXTERIOR_COLS) PilingConstants.EXTERIOR_MID
      else PilingConstants.MID,
    siteDirections: SiteDirections = SiteDirections(),
  ): String {
    val moves = solvePartialLineMoves(vals, limits, colsCount = colsCount, midCol = midCol)
      ?: return "⚠ المسافات بعيدة جدًا عن الحدود، راجع القياسات."
    val n = colsCount
    val mv = mutableListOf<String>()
    val ch = mutableListOf<String>()
    for (i in 1..n) {
      val di = moves[i]
      if (di != 0) {
        val toward =
          if (di > 0) {
            if (i < n) "نحو P${i + 1}" else "بعيدًا عن P${i - 1}"
          } else {
            if (i > 1) "نحو P${i - 1}" else "بعيدًا عن P2"
          }
        val code = moveDirectionCode(di, siteDirections)
        val arrow = siteDirections.northSouthArrow(code)
        val labelAr = siteDirections.dirLabelAr(code)
        val dirAr = if (arrow == "←") "$labelAr ←" else "$labelAr →"
        val cmStr = formatMoveCm(abs(di) / 10.0)
        val centerTag = if (i == midCol) " (السنتر — أسوأ الحالات)" else ""
        mv.add("• تحريك $cmStr سم P$i ($toward · $dirAr)$centerTag")
      }
    }
    for (i in 1 until n) {
      val raw = vals.getOrNull(i - 1) ?: continue
      val m = (raw * 1000.0).roundToInt()
      val nm = m + moves[i + 1] - moves[i]
      if (nm != m) {
        ch.add("P$i–P${i + 1}: ${formatMetersFromMm(m)} → ${formatMetersFromMm(nm)}")
      }
    }
    if (mv.isEmpty()) return "✓ المسافات المدخلة ضمن الحدود."
    return "تعليمات التحريك (تُضاف تلقائيًا في التقرير):\n" +
      mv.joinToString("\n") +
      "\nالمسافات بعد التحريك:\n" +
      ch.joinToString("\n")
  }

  fun buildLineAdvice(
    line: Int,
    vals: List<Double?>,
    limits: Map<Int, DistanceLimit>,
    actualSlope: CenterSlopeActual?,
    fixedSlopeRow: SlopeRowData?,
    siteDirections: SiteDirections = SiteDirections(),
    centerCol: Int? = null,
  ): String {
    val filledCount = vals.count { it != null }
    if (filledCount == 0) {
      return "أدخل مسافة واحدة على الأقل لتظهر تعليمات التحريك وتُضاف تلقائيًا للتقارير."
    }

    fun lim(g: Int): Pair<Double?, Double?> {
      val o = limits[g] ?: return null to null
      return parseNum(o.min) to parseNum(o.max)
    }
    fun overflow(g: Int, v: Double): Double {
      val (lo, hi) = lim(g)
      return when {
        lo != null && v < lo -> lo - v
        hi != null && v > hi -> v - hi
        else -> 0.0
      }
    }

    val colsCount = PilingConstants.colsForLine(line)
    val midIdx = centerCol ?: PilingConstants.centerColForLine(line)
    var hasLim = false
    var anyBad = false
    for (g in 1 until colsCount) {
      val (lo, hi) = lim(g)
      if (lo != null || hi != null) hasLim = true
      val v = vals.getOrNull(g - 1)
      if (v != null && overflow(g, v) > 0.0) anyBad = true
    }

    val sections = mutableListOf<String>()
    sections.add(
      when {
        !hasLim -> "حدّد الحدود الثابتة من ⚙ الحدود لتظهر تعليمات التحريك وتُضاف تلقائيًا."
        anyBad -> movePlanText(vals, limits, colsCount = colsCount, midCol = midIdx, siteDirections = siteDirections)
        else -> "✓ المسافات المدخلة ($filledCount من ${colsCount - 1}) ضمن الحدود."
      }
    )

    val dv = fixedSlopeRow?.values?.getOrNull(line - 1)
    val av = parseNum(actualSlope?.v)
    val rel = actualSlope?.rel.orEmpty()
    if (midIdx == 0) {
      // Center disabled for this row — no slope task.
    } else if (actualSlope == null || av == null || rel.isEmpty()) {
      sections.add("ميل السنتر الفعلي غير مُدخل لهذا الخط (من نقطة P$midIdx).")
    } else if (dv == null) {
      sections.add("لا يوجد ميل ثابت لهذا الخط لمقارنته.")
    } else {
      val diff = abs((90.0 - dv) - if (rel == "opp") -(90.0 - av) else (90.0 - av))
      if (diff < 0.005) {
        sections.add("✓ ميل السنتر مطابق: لا تعديل.")
      } else {
        val vLeft = vals.getOrNull(midIdx - 2)
        val vRight = vals.getOrNull(midIdx - 1)
        val relText = if (rel == "opp") "معكوس" else "مطابق"
        val diffStr = String.format(Locale.US, "%.2f", diff)
        if (vLeft != null && vRight != null) {
          val x = ((vLeft + vRight) / 2.0) * tan(diff * Math.PI / 180.0)
          val cm = formatMoveCm(x * 100.0)
          val aOverflow = max(overflow(midIdx - 1, vLeft + x), overflow(midIdx, vRight - x))
          val bOverflow = max(overflow(midIdx - 1, vLeft - x), overflow(midIdx, vRight + x))
          val oA = "زِد P${midIdx - 1}–P$midIdx بـ $cm سم وانقص P$midIdx–P${midIdx + 1} بنفس المقدار"
          val oB = "انقص P${midIdx - 1}–P$midIdx بـ $cm سم وزِد P$midIdx–P${midIdx + 1} بنفس المقدار"
          val header = "ميل السنتر $relText بفرق $diffStr° ≈ $cm سم. لتعديله بدون تحريك P$midIdx:\n"
          if (!hasLim) {
            sections.add("$header$oA\nأو العكس: $oB")
          } else {
            val best = min(aOverflow, bOverflow)
            val opt = if (aOverflow <= bOverflow) oA else oB
            if (best <= 0.0005) {
              val extra = if (aOverflow == bOverflow) "\nأو العكس: $oB" else ""
              sections.add("$header$opt$extra\n✓ ضمن الحدود.")
            } else {
              val pMidCm = formatMoveCm(best * 100.0)
              sections.add(
                "⚠ تعديل المسافات لا يكفي (ميل السنتر $relText بفرق $diffStr°): تحريك $pMidCm سم P$midIdx فقط، مع $opt"
              )
            }
          }
        } else {
          sections.add("ميل السنتر $relText بفرق $diffStr° — أدخل مسافتي P${midIdx - 1}→P$midIdx و P$midIdx→P${midIdx + 1} لحساب التعديل بالسم.")
        }
      }
    }
    return sections.joinToString("\n\n")
  }

  private fun numUnit(type: NoteType, value: String, unit: String): String {
    val trimmed = value.trim()
    return if ((type == NoteType.LEVEL || type == NoteType.ALIGNMENT) && NUMERIC_REGEX.matches(trimmed)) {
      "$trimmed $unit"
    } else {
      trimmed
    }
  }

  fun parseAlignmentNote(raw: String?): AlignmentMoveNote {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return AlignmentMoveNote()
    return when {
      trimmed == "W" || trimmed == "E" -> AlignmentMoveNote(dir = trimmed)
      trimmed.startsWith("W:") -> AlignmentMoveNote(dir = "W", v = trimmed.substring(2).trim())
      trimmed.startsWith("E:") -> AlignmentMoveNote(dir = "E", v = trimmed.substring(2).trim())
      else -> AlignmentMoveNote(legacyText = trimmed)
    }
  }

  fun encodeAlignmentNote(dir: String, v: String = "", legacyText: String = ""): String {
    val cleanDir = dir.trim().uppercase(Locale.US)
    val cleanV = v.trim()
    return if (cleanDir == "W" || cleanDir == "E") {
      if (cleanV.isNotEmpty()) "$cleanDir:$cleanV" else cleanDir
    } else {
      legacyText.trim()
    }
  }

  fun formatDthEnglish(
    dth: DthNote,
    siteDirections: SiteDirections = SiteDirections(),
  ): String {
    val parts = mutableListOf<String>()
    when (dth.mode) {
      "shift" -> {
        val ds =
          listOf("N", "S", "E", "W")
            .filter { dth.dirs.containsKey(it) }
            .map { d ->
              val n = dth.dirs[d].orEmpty().trim()
              val arrow = siteDirections.arrowFor(d)
              val dirWithArrow = if (arrow.isNotEmpty()) "${DIR_EN[d] ?: d} $arrow" else (DIR_EN[d] ?: d)
              dirWithArrow + if (n.isNotEmpty()) " $n cm" else ""
            }
        parts.add("Shift" + if (ds.isNotEmpty()) " ${ds.joinToString(" + ")}" else "")
      }
      "down" -> parts.add("Drill Down")
    }
    if (dth.sg == "y") parts.add("Signed") else if (dth.sg == "n") parts.add("Unsigned")
    if (dth.note.isNotBlank()) parts.add(dth.note.trim())
    return parts.joinToString(", ")
  }

  fun formatReportPileEnglish(
    type: NoteType,
    col: Int,
    notes: PileNotes,
    siteDirections: SiteDirections = SiteDirections(),
  ): String {
    return when (type) {
      NoteType.DIST -> {
        val o = notes.dist ?: return "$col"
        val d = o.v.trim()
        val unitAr = if (o.unit == "m") "م" else "سم"
        val dirAr = siteDirections.dirLabelAr(o.dir)
        val arrow = siteDirections.northSouthArrow(o.dir)
        "$col" + if (d.isNotEmpty()) " — تحريك $d $unitAr $dirAr $arrow" else ""
      }
      NoteType.AUGER -> {
        val a = notes.auger ?: return "$col"
        val ap = mutableListOf<String>()
        if (a.sg == "y") ap.add("Signed") else if (a.sg == "n") ap.add("Unsigned")
        if (a.note.isNotBlank()) ap.add(a.note.trim())
        "$col" + if (ap.isNotEmpty()) " (${ap.joinToString(", ")})" else ""
      }
      NoteType.DTH -> {
        val d = notes.dth ?: return "$col"
        val s = formatDthEnglish(d, siteDirections)
        "$col" + if (s.isNotEmpty()) " ($s)" else ""
      }
      NoteType.SIGN -> {
        val v = notes.sign.orEmpty().trim()
        "$col" + if (v.isNotEmpty()) " ($v)" else ""
      }
      NoteType.LEVEL -> {
        val v = numUnit(type, notes.level.orEmpty(), "cm")
        "$col" + if (v.isNotEmpty()) " ($v)" else ""
      }
      NoteType.ALIGNMENT -> {
        val parsed = parseAlignmentNote(notes.alignment)
        val formatted =
          if (parsed.dir == "W" || parsed.dir == "E") {
            val dirEn = siteDirections.dirLabelEn(parsed.dir)
            val arrow = siteDirections.eastWestArrow(parsed.dir)
            val amt = if (parsed.v.isNotEmpty()) " ${parsed.v} cm" else ""
            "Move $dirEn$amt $arrow"
          } else {
            numUnit(type, parsed.legacyText, "cm")
          }
        "$col" + if (formatted.isNotEmpty()) " ($formatted)" else ""
      }
      NoteType.READY -> {
        val v = notes.ready.orEmpty().trim()
        "$col" + if (v.isNotEmpty()) " ($v)" else ""
      }
      NoteType.HANDOVER -> {
        val v = notes.handover.orEmpty().trim()
        "$col" + if (v.isNotEmpty()) " ($v)" else ""
      }
    }
  }

  fun formatArabicDetail(
    type: NoteType,
    notes: PileNotes,
    siteDirections: SiteDirections = SiteDirections(),
  ): String {
    return when (type) {
      NoteType.DIST -> {
        val o = notes.dist ?: return ""
        val d = o.v.trim()
        if (d.isEmpty()) return ""
        val unitAr = if (o.unit == "m") "م" else "سم"
        val dirAr = siteDirections.dirLabelAr(o.dir)
        val arrow = siteDirections.northSouthArrow(o.dir)
        "تحريك $d $unitAr $dirAr $arrow"
      }
      NoteType.DTH -> {
        val x = notes.dth ?: return ""
        val parts = mutableListOf<String>()
        when (x.mode) {
          "shift" -> {
            val ds =
              listOf("N", "S", "E", "W")
                .filter { x.dirs.containsKey(it) }
                .map { k ->
                  val n = x.dirs[k].orEmpty().trim()
                  val arrow = siteDirections.arrowFor(k)
                  val dirLabel = if (arrow.isNotEmpty()) "${DIR_AR[k] ?: k} $arrow" else (DIR_AR[k] ?: k)
                  dirLabel + if (n.isNotEmpty()) " $n سم" else ""
                }
            parts.add("ترحيل" + if (ds.isNotEmpty()) ": ${ds.joinToString("، ")}" else "")
          }
          "down" -> parts.add("حفر لأسفل")
        }
        if (x.sg == "y") parts.add("تم التوقيع") else if (x.sg == "n") parts.add("بدون توقيع")
        if (x.note.isNotBlank()) parts.add(x.note.trim())
        parts.joinToString(" · ")
      }
      NoteType.AUGER -> {
        val x = notes.auger ?: return ""
        val parts = mutableListOf<String>()
        if (x.sg == "y") parts.add("تم التوقيع") else if (x.sg == "n") parts.add("بدون توقيع")
        if (x.note.isNotBlank()) parts.add(x.note.trim())
        parts.joinToString(" · ")
      }
      NoteType.SIGN -> notes.sign.orEmpty().trim()
      NoteType.LEVEL -> numUnit(type, notes.level.orEmpty(), "سم")
      NoteType.ALIGNMENT -> {
        val parsed = parseAlignmentNote(notes.alignment)
        if (parsed.dir == "W" || parsed.dir == "E") {
          val dirAr = siteDirections.dirLabelAr(parsed.dir)
          val arrow = siteDirections.eastWestArrow(parsed.dir)
          val amt = if (parsed.v.isNotEmpty()) " ${parsed.v} سم" else ""
          "تحريك لل${dirAr}$amt $arrow"
        } else {
          numUnit(type, parsed.legacyText, "سم")
        }
      }
      NoteType.READY -> notes.ready.orEmpty().trim()
      NoteType.HANDOVER -> notes.handover.orEmpty().trim()
    }
  }

  fun matrixTokenLabel(
    type: NoteType,
    notes: PileNotes,
    siteDirections: SiteDirections = SiteDirections(),
  ): String {
    return when (type) {
      NoteType.LEVEL -> {
        val v = notes.level.orEmpty().trim()
        if (v.isNotEmpty()) "L $v" else "L"
      }
      NoteType.ALIGNMENT -> {
        val parsed = parseAlignmentNote(notes.alignment)
        if (parsed.dir == "W" || parsed.dir == "E") {
          val arrow = siteDirections.eastWestArrow(parsed.dir)
          if (parsed.v.isNotEmpty()) "Al $arrow${parsed.dir} ${parsed.v}" else "Al $arrow${parsed.dir}"
        } else {
          val v = parsed.legacyText.trim()
          if (v.isNotEmpty()) "Al $v" else "Al"
        }
      }
      NoteType.DIST -> {
        val od = notes.dist ?: return "D"
        val v = od.v.trim()
        val unit = if (od.unit == "m") "م" else "سم"
        val arrow = siteDirections.northSouthArrow(od.dir)
        if (v.isNotEmpty()) {
          if (arrow == "→") "D $v$unit →" else "← D $v$unit"
        } else {
          "D $arrow"
        }
      }
      NoteType.READY, NoteType.HANDOVER -> "✓"
      else -> type.matrixSymbol
    }
  }

  fun buildTextReport(
    block: String,
    row: Int,
    rowCells: Map<PointCoord, PileNotes>,
    rowActualSlopes: Map<Int, CenterSlopeActual>,
    fixedSlopeRow: SlopeRowData? = null,
    linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
    reportTitle: String = "Mechanical pilling self 4",
    customCommentTypes: List<CustomCommentType> = emptyList(),
    noteTypeTitles: Map<String, String> = emptyMap(),
    siteDirections: SiteDirections = SiteDirections(),
    centerCol: Int? = null,
    hiddenNoteKeys: Set<String> = emptySet(),
    hiddenCustomIds: Set<String> = emptySet(),
  ): String {
    return buildScopedTextReport(
      block = block,
      scopeRow = row,
      cellsByRow = mapOf(row to rowCells),
      actualSlopesByRow = mapOf(row to rowActualSlopes),
      fixedSlopesByRow = if (fixedSlopeRow != null) mapOf(row to fixedSlopeRow) else emptyMap(),
      linePrefix = linePrefix,
      reportTitle = reportTitle,
      customCommentTypes = customCommentTypes,
      noteTypeTitles = noteTypeTitles,
      siteDirections = siteDirections,
      centerByRow = if (centerCol != null) mapOf(row to centerCol) else emptyMap(),
      hiddenNoteKeys = hiddenNoteKeys,
      hiddenCustomIds = hiddenCustomIds,
    )
  }

  fun buildScopedTextReport(
    block: String,
    scopeRow: Int?, // null means all 3 rows of the block
    cellsByRow: Map<Int, Map<PointCoord, PileNotes>>,
    actualSlopesByRow: Map<Int, Map<Int, CenterSlopeActual>>,
    fixedSlopesByRow: Map<Int, SlopeRowData?> = emptyMap(),
    linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
    reportTitle: String = "Mechanical pilling self 4",
    customCommentTypes: List<CustomCommentType> = emptyList(),
    noteTypeTitles: Map<String, String> = emptyMap(),
    siteDirections: SiteDirections = SiteDirections(),
    centerByRow: Map<Int, Int> = emptyMap(),
    hiddenNoteKeys: Set<String> = emptySet(),
    hiddenCustomIds: Set<String> = emptySet(),
  ): String {
    val prefix = normalizeLinePrefix(linePrefix)
    fun centerFor(r: Int, line: Int): Int = PilingConstants.centerColFor(line, r, centerByRow)
    val safeTitle = reportTitle.trim().ifEmpty { "Mechanical pilling self 4" }
    val rows = if (scopeRow != null) listOf(scopeRow) else listOf(1, 2, 3)
    data class RowItem(val row: Int, val line: Int, val col: Int, val notes: PileNotes)

    val items = mutableListOf<RowItem>()
    val commentedLinesByRow = mutableMapOf<Int, MutableSet<Int>>()
    rows.forEach { r ->
      cellsByRow[r].orEmpty().forEach { (coord, notes) ->
        if (notes.hasAnyComment()) {
          items.add(RowItem(r, coord.line, coord.col, notes))
          commentedLinesByRow.getOrPut(r) { mutableSetOf() }.add(coord.line)
        }
      }
    }
    items.sortWith(compareBy({ it.row }, { it.line }, { it.col }))

    val titleSuffix = if (scopeRow != null) " - R$scopeRow" else ""
    val out =
      mutableListOf(
        "*$safeTitle*",
        "📍 *$block$titleSuffix*",
        "📅 ${todayFormatted()} · 🕐 ${nowTimeFormatted()}",
        "━━━━━━━━━━━━",
      )
    var any = false

    for (type in NoteType.entries) {
      if (type == NoteType.HANDOVER || type.key in hiddenNoteKeys) continue
      val list = items.filter { it.notes.hasType(type) }
      if (list.isEmpty()) continue
      any = true
      out.add("")
      val sectionHeading = noteTypeTitles[type.key]?.trim()?.takeIf { it.isNotEmpty() } ?: type.englishName
      out.add("*$sectionHeading* (${list.size})")
      for (r in rows) {
        val rList = list.filter { it.row == r }
        if (rList.isEmpty()) continue
        if (rows.size > 1) out.add("▫️ *R$r*")
        val byLine = linkedMapOf<Int, MutableList<Pair<Int, PileNotes>>>()
        for (item in rList) {
          byLine.getOrPut(item.line) { mutableListOf() }.add(item.col to item.notes)
        }
        for ((line, piles) in byLine) {
          val formatted =
            piles.joinToString(", P") { (col, notes) ->
              formatReportPileEnglish(type, col, notes, siteDirections = siteDirections)
            }
          val extTag = PilingConstants.lineLabelSuffix(line)
          out.add("• *${prefix}$line*$extTag P$formatted")
        }
      }
    }

    // Custom comments sections (configured order first, then any additional keys found in data)
    val orderedCustom = linkedMapOf<String, CustomCommentType>()
    customCommentTypes.forEach { orderedCustom[it.id] = it }
    items.forEach { item ->
      item.notes.customNotes.keys.forEach { cid ->
        if (!orderedCustom.containsKey(cid)) {
          orderedCustom[cid] = CustomCommentType(id = cid, name = cid)
        }
      }
    }
    for ((cid, ct) in orderedCustom) {
      if (cid in hiddenCustomIds) continue
      val list = items.filter { it.notes.hasCustomType(cid) }
      if (list.isEmpty()) continue
      any = true
      out.add("")
      out.add("*${ct.name}* (${list.size})")
      for (r in rows) {
        val rList = list.filter { it.row == r }
        if (rList.isEmpty()) continue
        if (rows.size > 1) out.add("▫️ *R$r*")
        val byLine = linkedMapOf<Int, MutableList<Pair<Int, String>>>()
        for (item in rList) {
          byLine.getOrPut(item.line) { mutableListOf() }.add(item.col to item.notes.customNotes[cid].orEmpty())
        }
        for ((line, piles) in byLine) {
          val formatted =
            piles.joinToString(", P") { (col, noteVal) ->
              val trimmed = noteVal.trim()
              if (trimmed.isNotEmpty()) "$col ($trimmed)" else "$col"
            }
          val extTag = PilingConstants.lineLabelSuffix(line)
          out.add("• *${prefix}$line*$extTag P$formatted")
        }
      }
    }

    data class SlopeEntry(
      val row: Int,
      val line: Int,
      val fixedVal: Double?,
      val fixedDir: Char?,
      val actual: CenterSlopeActual?,
    )

    val slopeEntries = mutableListOf<SlopeEntry>()
    for (r in rows) {
      val actMap = actualSlopesByRow[r].orEmpty()
      val fixedRow = fixedSlopesByRow[r]
      val candidateLines =
        (actMap.keys + commentedLinesByRow[r].orEmpty())
          .distinct()
          .sorted()
      for (line in candidateLines) {
        val act = actMap[line]?.takeIf { it.v.isNotBlank() || it.rel.isNotBlank() }
        val fv = fixedRow?.values?.getOrNull(line - 1)
        val fd = fixedRow?.directions?.getOrNull(line - 1)
        if (act != null || fv != null) {
          slopeEntries.add(SlopeEntry(r, line, fv, fd, act))
        }
      }
    }

    val hasAnyActual = slopeEntries.any { it.actual != null }
    if (hasAnyActual) any = true
    if (any && slopeEntries.isNotEmpty()) {
      out.add("")
      out.add("*Slope Degrees* (${slopeEntries.size})")
      for (entry in slopeEntries) {
        val fixedPart =
          entry.fixedVal?.let { fv ->
            val arrow = siteDirections.northSouthArrow(if (entry.fixedDir == 'S') "S" else "N")
            " (Fixed $arrow${String.format(Locale.US, "%.2f", fv)}°)"
          }.orEmpty()
        val centerCol = centerFor(entry.row, entry.line)
        val actualPart =
          entry.actual?.let { act ->
            val sym = if (act.rel == "opp") "⇄" else "="
            val vStr = if (act.v.isNotBlank()) "$sym${act.v}°" else ""
            val relStr =
              when (act.rel) {
                "same" -> " (Matching)"
                "opp" -> " (Reversed)"
                else -> ""
              }
            val tip = if (centerCol > 0) " — [P$centerCol]" else ""
            "$tip ${"Actual $vStr$relStr".trim()}"
          }.orEmpty()
        val rowPrefix = if (rows.size > 1) "*R${entry.row}* " else ""
        val extTag = PilingConstants.lineLabelSuffix(entry.line)
        out.add("• $rowPrefix*${prefix}${entry.line}*$extTag$fixedPart$actualPart")
      }
    }

    return if (!any) "لا توجد ملاحظات مسجلة في هذا النطاق." else out.joinToString("\n")
  }

  fun hasRecordedGap(line: Int, gap: Int, cells: Map<PointCoord, PileNotes>): Boolean {
    val ldFwd = cells[PointCoord(line, gap)]?.lineDist
    val fwdOk = ldFwd != null && ldFwd.to == gap + 1 && ldFwd.v.isNotBlank()
    val ldRev = cells[PointCoord(line, gap + 1)]?.lineDist
    val revOk = ldRev != null && ldRev.to == gap && ldRev.v.isNotBlank()
    return fwdOk || revOk
  }

  /**
   * True when a line has at least one recorded distance BEFORE the center pile (col < midCol)
   * AND at least one recorded distance AFTER the center pile (col >= midCol).
   */
  fun hasCenterBracketDistances(
    line: Int,
    cells: Map<PointCoord, PileNotes>,
    centerCol: Int? = null,
  ): Boolean {
    val colsCount = PilingConstants.colsForLine(line)
    val midCol = centerCol ?: PilingConstants.centerColForLine(line)
    if (midCol == 0) {
      // No center on this row: every distance on the line must be recorded.
      return (1 until colsCount).all { g -> hasRecordedGap(line, g, cells) }
    }
    val hasBefore = (1 until midCol).any { g -> hasRecordedGap(line, g, cells) }
    val hasAfter = (midCol until colsCount).any { g -> hasRecordedGap(line, g, cells) }
    return hasBefore && hasAfter
  }

  /**
   * Remaining clean piles on any line that has distances recorded before & after Center
   * are implicitly and automatically considered ready for handover.
   */
  fun isImplicitHandoverPile(
    line: Int,
    col: Int,
    cells: Map<PointCoord, PileNotes>,
    lineHasBracketDistances: Boolean = hasCenterBracketDistances(line, cells),
    centerCol: Int? = null,
  ): Boolean {
    if (!lineHasBracketDistances) return false
    val notes = cells[PointCoord(line, col)]
    if (notes?.handover != null) return false
    return notes == null || !notes.hasNonHandoverComment()
  }

  fun buildStructuredLineInstructions(
    line: Int,
    linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
    cells: Map<PointCoord, PileNotes>,
    gapInputs: Map<Int, String> = emptyMap(),
    limits: Map<Int, DistanceLimit>,
    actualSlope: CenterSlopeActual?,
    fixedSlopeRow: SlopeRowData?,
    customCommentTypes: List<CustomCommentType> = emptyList(),
    noteTypeTitles: Map<String, String> = emptyMap(),
    siteDirections: SiteDirections = SiteDirections(),
    centerCol: Int? = null,
    hiddenNoteKeys: Set<String> = emptySet(),
    hiddenCustomIds: Set<String> = emptySet(),
  ): List<LineInstructionGroup> {
    val colsCount = PilingConstants.colsForLine(line)
    val midCol = centerCol ?: PilingConstants.centerColForLine(line)
    val prefix = normalizeLinePrefix(linePrefix)
    val groups = mutableListOf<LineInstructionGroup>()
    var nextPriority = 1

    // Build effective gap map (draft overrides saved cells)
    val effectiveGaps = mutableMapOf<Int, String>()
    for (g in 1 until colsCount) {
      val draftVal = gapInputs[g]?.trim()
      if (draftVal != null) {
        if (draftVal.isNotEmpty()) effectiveGaps[g] = draftVal
      } else {
        val fwd = cells[PointCoord(line, g)]?.lineDist
        if (fwd != null && fwd.to == g + 1 && fwd.v.isNotBlank()) {
          effectiveGaps[g] = fwd.v.trim()
        } else {
          val rev = cells[PointCoord(line, g + 1)]?.lineDist
          if (rev != null && rev.to == g && rev.v.isNotBlank()) {
            effectiveGaps[g] = rev.v.trim()
          }
        }
      }
    }

    val vals = (1 until colsCount).map { g -> parseNum(effectiveGaps[g]) }
    val filledGapsCount = vals.count { it != null }
    val hasLimits =
      (1 until colsCount).any { g ->
        val lim = limits[g]
        lim != null && (parseNum(lim.min) != null || parseNum(lim.max) != null)
      }

    // 1. Priority 1: Distance adjustment & pile shift tasks
    val distTasks = mutableListOf<LineInstructionItem>()
    if (filledGapsCount > 0 && hasLimits) {
      val moves = solvePartialLineMoves(vals, limits, colsCount = colsCount, midCol = midCol)
      if (moves == null) {
        distTasks.add(
          LineInstructionItem(
            priorityOrder = 1,
            badge = "${prefix}$line",
            title = "تنبيه حدود المسافات",
            detail = "المسافات المدخلة بعيدة عن الحدود المسموحة (±30 سم) — راجع القياسات.",
            accentHex = "#C92A2A",
          )
        )
      } else {
        var order = 1
        for (c in 1..colsCount) {
          val di = moves[c]
          if (di != 0) {
            val toward =
              if (di > 0) {
                if (c < colsCount) "نحو P${c + 1}" else "بعيدًا عن P${c - 1}"
              } else {
                if (c > 1) "نحو P${c - 1}" else "بعيدًا عن P2"
              }
            val code = moveDirectionCode(di, siteDirections)
            val arrow = siteDirections.northSouthArrow(code)
            val labelAr = siteDirections.dirLabelAr(code)
            val cmStr = formatMoveCm(abs(di) / 10.0)
            val centerNote = if (c == midCol) " (السنتر — تجنب تحريكه قدر الإمكان)" else ""
            distTasks.add(
              LineInstructionItem(
                priorityOrder = order++,
                badge = "P$c",
                title = "تحريك $cmStr سم ($labelAr $arrow)",
                detail = "اتجاه الحركة: $toward$centerNote",
                accentHex = NoteType.DIST.colorHex,
              )
            )
          }
        }
        // Check resulting gap adjustments
        val changedGaps = mutableListOf<String>()
        for (i in 1 until colsCount) {
          val raw = vals.getOrNull(i - 1) ?: continue
          val m = (raw * 1000.0).roundToInt()
          val nm = m + moves[i + 1] - moves[i]
          if (nm != m) {
            changedGaps.add("P$i → P${i + 1}: ${formatMetersFromMm(m)} م ⇐ ${formatMetersFromMm(nm)} م")
          }
        }
        if (changedGaps.isNotEmpty()) {
          distTasks.add(
            LineInstructionItem(
              priorityOrder = order,
              badge = "النتيجة",
              title = "المسافات المتوقعة بعد التحريك",
              detail = changedGaps.joinToString("\n"),
              accentHex = "#0B7A3B",
            )
          )
        } else if (distTasks.isEmpty()) {
          distTasks.add(
            LineInstructionItem(
              priorityOrder = 1,
              badge = "✓",
              title = "المسافات ضمن الحدود",
              detail = "جميع المسافات المدخلة ($filledGapsCount من ${colsCount - 1}) مطابقة ولا يلزم تحريك.",
              accentHex = "#0B7A3B",
            )
          )
        }
      }
    } else if (filledGapsCount > 0) {
      distTasks.add(
        LineInstructionItem(
          priorityOrder = 1,
          badge = "${filledGapsCount}/${colsCount - 1}",
          title = "تم تسجيل مسافات بدون حدود",
          detail = "حدّد الحدود الثابتة من ⚙ الحدود لحساب تعليمات التحريك بالسم.",
          accentHex = "#0F766E",
        )
      )
    }
    // Include manual DIST pile comments that are not auto-generated duplicates
    for (c in 1..colsCount) {
      val d = cells[PointCoord(line, c)]?.dist ?: continue
      if (!d.auto || filledGapsCount == 0) {
        val dirAr = siteDirections.dirLabelAr(d.dir)
        val arrow = siteDirections.northSouthArrow(d.dir)
        val unitAr = if (d.unit == "m") "م" else "سم"
        val amt = d.v.trim().ifEmpty { "—" }
        distTasks.add(
          LineInstructionItem(
            priorityOrder = distTasks.size + 1,
            badge = "P$c",
            title = if (d.auto) "تحريك تلقائي مسجل" else "تحريك يدوي مسجل",
            detail = "تحريك $amt $unitAr $dirAr $arrow",
            accentHex = NoteType.DIST.colorHex,
          )
        )
      }
    }
    if (distTasks.isNotEmpty()) {
      groups.add(
        LineInstructionGroup(
          priority = nextPriority++,
          id = "distances",
          title = "مهام المسافات وتحريك البايلات",
          subtitle = "${distTasks.size} بند",
          accentHex = NoteType.DIST.colorHex,
          items = distTasks,
        )
      )
    }

    // 2. Priority 2: Center Slope check & adjustment
    val fixedVal = fixedSlopeRow?.values?.getOrNull(line - 1)
    val fixedDir = fixedSlopeRow?.directions?.getOrNull(line - 1)
    val actualNum = parseNum(actualSlope?.v)
    val actualRel = actualSlope?.rel.orEmpty()
    if (midCol > 0 && fixedVal != null && actualSlope != null && actualNum != null && actualRel.isNotEmpty()) {
      val fixedArrow = siteDirections.northSouthArrow(if (fixedDir == 'S') "S" else "N")
      val diff = abs((90.0 - fixedVal) - if (actualRel == "opp") -(90.0 - actualNum) else (90.0 - actualNum))
      val slopeItem =
        if (diff < 0.005) {
          LineInstructionItem(
            priorityOrder = 1,
            badge = "P$midCol★",
            title = "ميل السنتر مطابق ($fixedArrow${String.format(Locale.US, "%.2f", fixedVal)}°)",
            detail = "القراءة الفعلية =${actualSlope.v}° متطابقة ولا تحتاج تعديل.",
            accentHex = "#0B7A3B",
          )
        } else {
          val adviceDetail =
            buildLineAdvice(line, vals, limits, actualSlope, fixedSlopeRow, siteDirections, centerCol = midCol)
            .substringAfter("\n\n", "")
            .ifBlank { "فرق الميل ${String.format(Locale.US, "%.2f", diff)}°" }
          LineInstructionItem(
            priorityOrder = 1,
            badge = "P$midCol★",
            title = "ضبط ميل السنتر (ثابت $fixedArrow${String.format(Locale.US, "%.2f", fixedVal)}° / فعلي ${actualSlope.v}°)",
            detail = adviceDetail,
            accentHex = "#0E8F8A",
          )
        }
      groups.add(
        LineInstructionGroup(
          priority = nextPriority++,
          id = "center_slope",
          title = "مهام ميل السنتر",
          subtitle = "P$midCol",
          accentHex = "#0E8F8A",
          items = listOf(slopeItem),
        )
      )
    }

    // 3. Separated & prioritized Comment Type cards (one card per comment type, one item per pile)
    val orderedCommentTypes =
      listOf(
        NoteType.DTH,
        NoteType.AUGER,
        NoteType.SIGN,
        NoteType.ALIGNMENT,
        NoteType.LEVEL,
        NoteType.READY,
      )
    for (type in orderedCommentTypes) {
      if (type.key in hiddenNoteKeys) continue
      val typeItems = mutableListOf<LineInstructionItem>()
      for (col in 1..colsCount) {
        val n = cells[PointCoord(line, col)] ?: continue
        if (!n.hasType(type)) continue
        val detail = formatArabicDetail(type, n, siteDirections).ifBlank { "مفعل بدون تفاصيل إضافية" }
        typeItems.add(
          LineInstructionItem(
            priorityOrder = typeItems.size + 1,
            badge = if (midCol > 0 && col == midCol) "P$col★" else "P$col",
            title = type.displayName(noteTypeTitles),
            detail = detail,
            accentHex = type.colorHex,
          )
        )
      }
      if (typeItems.isNotEmpty()) {
        groups.add(
          LineInstructionGroup(
            priority = nextPriority++,
            id = "type_${type.key}",
            title = type.displayName(noteTypeTitles),
            subtitle = "${typeItems.size} بايل",
            accentHex = type.colorHex,
            items = typeItems,
          )
        )
      }
    }

    // 4. Custom comment types (each separated in its own card)
    val customIdsInLine =
      (customCommentTypes.map { it.id } +
        (1..colsCount).flatMap { c -> cells[PointCoord(line, c)]?.customNotes?.keys.orEmpty() })
        .distinct()
    val customById = customCommentTypes.associateBy { it.id }
    for (cid in customIdsInLine) {
      if (cid in hiddenCustomIds) continue
      val ct = customById[cid] ?: CustomCommentType(id = cid, name = cid)
      val cItems = mutableListOf<LineInstructionItem>()
      for (col in 1..colsCount) {
        val n = cells[PointCoord(line, col)] ?: continue
        if (!n.hasCustomType(cid)) continue
        val det = n.customNotes[cid].orEmpty().trim().ifBlank { "مسجل بدون ملاحظة إضافية" }
        cItems.add(
          LineInstructionItem(
            priorityOrder = cItems.size + 1,
            badge = if (midCol > 0 && col == midCol) "P$col★" else "P$col",
            title = ct.name,
            detail = det,
            accentHex = ct.colorHex,
          )
        )
      }
      if (cItems.isNotEmpty()) {
        groups.add(
          LineInstructionGroup(
            priority = nextPriority++,
            id = "custom_$cid",
            title = ct.name,
            subtitle = "${cItems.size} بايل",
            accentHex = ct.colorHex,
            items = cItems,
          )
        )
      }
    }

    return groups
  }

  fun formatLineInstructionsAsText(
    block: String,
    row: Int,
    line: Int,
    linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
    groups: List<LineInstructionGroup>,
  ): String {
    if (groups.isEmpty()) return "لا توجد تعليمات أو مهام مسجلة لهذا الخط."
    val prefix = normalizeLinePrefix(linePrefix)
    val extTag = PilingConstants.lineLabelSuffix(line)
    val out = mutableListOf("*تعليمات ${prefix}$line*$extTag · $block - R$row")
    groups.forEach { g ->
      out.add("")
      out.add("${g.priority}. *${g.title}* (${g.subtitle})")
      g.items.forEach { item ->
        out.add("   • ${item.badge}: ${item.title} — ${item.detail.replace("\n", " | ")}")
      }
    }
    return out.joinToString("\n")
  }

  fun computeBlockDashboardMetrics(
    cellsByRow: Map<Int, Map<PointCoord, PileNotes>>,
    centerByRow: Map<Int, Int> = emptyMap(),
  ): BlockDashboardMetrics {
    var readyLinesCount = 0
    var readyMainRowsCount = 0
    val readyLinesByRow = IntArray(PilingConstants.ROWS + 1)
    var startedLinesCount = 0
    var handoverPilesCount = 0
    var readyLinesPilesCount = 0
    var incompletePilesCount = 0
    val byType = mutableMapOf<NoteType, Int>()
    val byCustom = mutableMapOf<String, Int>()
    val rowSummaries = mutableListOf<RowMetricsSummary>()

    for (r in 1..PilingConstants.ROWS) {
      val cells = cellsByRow[r].orEmpty()
      var rowReadyLines = 0
      var rowStartedLines = 0
      var rowExteriorReady = 0
      var rowCommentedPiles = 0
      var rowHandoverPiles = 0
      var rowIncompletePiles = 0
      var rowRecordedDistances = 0

      val bracketLines =
        (1..PilingConstants.LINES).filterTo(HashSet()) { line ->
          hasCenterBracketDistances(
            line,
            cells,
            PilingConstants.centerColFor(line, r, centerByRow),
          )
        }

      // Accumulate note counts across all present cells in this row
      for ((_, notes) in cells) {
        if (notes.lineDist?.v?.isNotBlank() == true) {
          rowRecordedDistances++
        }
        if (notes.hasAnyComment()) {
          rowCommentedPiles++
          if (notes.handover != null) {
            handoverPilesCount++
            rowHandoverPiles++
          } else {
            incompletePilesCount++
            rowIncompletePiles++
          }
          for (t in NoteType.entries) {
            if (notes.hasType(t)) {
              byType[t] = (byType[t] ?: 0) + 1
            }
          }
          if (notes.customNotes.isNotEmpty()) {
            for (cid in notes.customNotes.keys) {
              byCustom[cid] = (byCustom[cid] ?: 0) + 1
            }
          }
        }
      }

      // Check each line 1..54 & include implicit handover piles where before+after Center distances exist
      for (line in 1..PilingConstants.LINES) {
        val lineCols = PilingConstants.colsForLine(line)
        val hasBracket = line in bracketLines
        var lineStarted = false
        var allHandover = true
        var allDistances = true
        for (col in 1..lineCols) {
          val notes = cells[PointCoord(line, col)]
          if (notes != null && !notes.isCompletelyEmpty()) {
            lineStarted = true
          }
          val isExplicitHandover = notes?.handover != null
          val isImplicitHandover =
            !isExplicitHandover &&
              isImplicitHandoverPile(
                line,
                col,
                cells,
                lineHasBracketDistances = hasBracket,
                centerCol = PilingConstants.centerColFor(line, r, centerByRow),
              )
          if (isImplicitHandover) {
            handoverPilesCount++
            rowHandoverPiles++
            byType[NoteType.HANDOVER] = (byType[NoteType.HANDOVER] ?: 0) + 1
          }
          if (!isExplicitHandover && !isImplicitHandover) {
            allHandover = false
          }
          if (col < lineCols) {
            if (!hasRecordedGap(line, col, cells)) {
              allDistances = false
            }
          }
        }
        if (lineStarted) {
          startedLinesCount++
          rowStartedLines++
        }
        if (allHandover && allDistances) {
          rowReadyLines++
          readyLinesCount++
          readyLinesPilesCount += lineCols
          if (PilingConstants.isExteriorLine(line)) {
            rowExteriorReady++
          }
        }
      }
      readyLinesByRow[r] = rowReadyLines
      if (rowReadyLines == PilingConstants.LINES) {
        readyMainRowsCount++
      }
      rowSummaries.add(
        RowMetricsSummary(
          row = r,
          totalLines = PilingConstants.LINES,
          readyLinesCount = rowReadyLines,
          startedLinesCount = rowStartedLines,
          exteriorReadyCount = rowExteriorReady,
          commentedPilesCount = rowCommentedPiles,
          handoverPilesCount = rowHandoverPiles,
          incompletePilesCount = rowIncompletePiles,
          recordedDistancesCount = rowRecordedDistances,
        )
      )
    }

    return BlockDashboardMetrics(
      readyLinesCount = readyLinesCount,
      readyMainRowsCount = readyMainRowsCount,
      readyLinesByRow = readyLinesByRow.toList(),
      startedLinesCount = startedLinesCount,
      handoverPilesCount = handoverPilesCount,
      readyLinesPilesCount = readyLinesPilesCount,
      incompletePilesCount = incompletePilesCount,
      countsByType = byType,
      customCounts = byCustom,
      rowSummaries = rowSummaries,
    )
  }
}

@Immutable
data class LineInstructionItem(
  val priorityOrder: Int,
  val badge: String,
  val title: String,
  val detail: String,
  val accentHex: String,
)

@Immutable
data class LineInstructionGroup(
  val priority: Int,
  val id: String,
  val title: String,
  val subtitle: String,
  val accentHex: String,
  val items: List<LineInstructionItem>,
)

@Immutable
data class RowMetricsSummary(
  val row: Int,
  val totalLines: Int = PilingConstants.LINES,
  val readyLinesCount: Int = 0,
  val startedLinesCount: Int = 0,
  val exteriorReadyCount: Int = 0,
  val commentedPilesCount: Int = 0,
  val handoverPilesCount: Int = 0,
  val incompletePilesCount: Int = 0,
  val recordedDistancesCount: Int = 0,
)

@Immutable
data class BlockDashboardMetrics(
  val readyLinesCount: Int = 0,
  val readyMainRowsCount: Int = 0,
  val readyLinesByRow: List<Int> = listOf(0, 0, 0, 0),
  val startedLinesCount: Int = 0,
  val handoverPilesCount: Int = 0,
  val readyLinesPilesCount: Int = 0,
  val incompletePilesCount: Int = 0,
  val countsByType: Map<NoteType, Int> = emptyMap(),
  val customCounts: Map<String, Int> = emptyMap(),
  val rowSummaries: List<RowMetricsSummary> = listOf(RowMetricsSummary(1), RowMetricsSummary(2), RowMetricsSummary(3)),
)
