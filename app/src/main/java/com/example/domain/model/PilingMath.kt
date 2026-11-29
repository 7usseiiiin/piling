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
import com.example.ui.theme.stringsFor

object PilingMath {
  private val NUMERIC_REGEX = Regex("^[-+]?\\d+(\\.\\d+)?$")

  private fun texts(language: String) = stringsFor(language)

  private fun unitLabel(isMeters: Boolean, language: String): String =
    if (isMeters) texts(language)["m"] else texts(language)["cm"]

  private fun towardText(move: Int, pile: Int, pilesCount: Int, language: String): String {
    val target =
      if (move > 0) {
        if (pile < pilesCount) pile + 1 else pile - 1
      } else {
        if (pile > 1) pile - 1 else 2
      }
    val away = (move > 0 && pile == pilesCount) || (move < 0 && pile == 1)
    return texts(language).format(if (away) "away from P%1\$d" else "toward P%1\$d", target)
  }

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
    return sb.toString().toDoubleOrNull()?.takeIf { it.isFinite() }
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

  fun rangeText(
    gapIndex: Int,
    limits: Map<Int, DistanceLimit>,
    language: String = "ar",
  ): String {
    val lim = limits[gapIndex] ?: return ""
    if (lim.min.isBlank() && lim.max.isBlank()) return ""
    val unknown = if (language == "en") "?" else "؟"
    val lo = lim.min.ifBlank { unknown }
    val hi = lim.max.ifBlank { unknown }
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
    language: String = "ar",
  ): String =
    movePlanText(
      vals = vals.toList(),
      limits = limits,
      colsCount = vals.size + 1,
      midCol =
        if (vals.size >= PilingConstants.EXTERIOR_COLS - 1) PilingConstants.EXTERIOR_MID
        else PilingConstants.MID,
      siteDirections = siteDirections,
      language = language,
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
    language: String = "ar",
  ): String {
    val strings = texts(language)
    val moves = solvePartialLineMoves(vals, limits, colsCount = colsCount, midCol = midCol)
      ?: return strings["⚠ Distances are too far from the limits; review the measurements."]
    val n = colsCount
    val mv = mutableListOf<String>()
    val ch = mutableListOf<String>()
    for (i in 1..n) {
      val di = moves[i]
      if (di != 0) {
        val toward = towardText(di, i, n, language)
        val code = moveDirectionCode(di, siteDirections)
        val arrow = siteDirections.northSouthArrow(code)
        val dir = "${siteDirections.dirLabel(code, language)} $arrow"
        val cmStr = formatMoveCm(abs(di) / 10.0)
        val centerTag =
          if (i == midCol) strings[" (Center — worst case)"] else ""
        mv.add(
          strings.format(
            "• Move %1\$s cm P%2\$d (%3\$s · %4\$s)%5\$s",
            cmStr,
            i,
            toward,
            dir,
            centerTag,
          )
        )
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
    if (mv.isEmpty()) return strings["✓ Entered distances are within limits."]
    return strings["Movement instructions (automatically added to the report):"] + "\n" +
      mv.joinToString("\n") +
      "\n" + strings["Distances after movement:"] + "\n" +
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
    language: String = "ar",
  ): String {
    val strings = texts(language)
    val filledCount = vals.count { it != null }
    if (filledCount == 0) {
      return strings["Enter at least one distance to show movement instructions and add them automatically to reports."]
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
        !hasLim -> strings["Set fixed limits from ⚙ Limits to show movement instructions and add them automatically."]
        anyBad -> movePlanText(
          vals,
          limits,
          colsCount = colsCount,
          midCol = midIdx,
          siteDirections = siteDirections,
          language = language,
        )
        else -> strings.format("✓ Entered distances (%1\$d of %2\$d) are within limits.", filledCount, colsCount - 1)
      }
    )

    val dv = fixedSlopeRow?.values?.getOrNull(line - 1)
    val av = parseNum(actualSlope?.v)
    val rel = actualSlope?.rel.orEmpty()
    if (midIdx == 0) {
      // Center disabled for this row — no slope task.
    } else if (actualSlope == null || av == null || rel.isEmpty()) {
      sections.add(strings.format("Actual center slope is not entered for this line (from point P%1\$d).", midIdx))
    } else if (dv == null) {
      sections.add(strings["There is no fixed slope for this line to compare."])
    } else {
      val diff = abs((90.0 - dv) - if (rel == "opp") -(90.0 - av) else (90.0 - av))
      if (diff < 0.005) {
        sections.add(strings["✓ Center slope matches: no adjustment needed."])
      } else {
        val vLeft = vals.getOrNull(midIdx - 2)
        val vRight = vals.getOrNull(midIdx - 1)
        val relText = strings[if (rel == "opp") "Reversed" else "Matching"]
        val diffStr = String.format(Locale.US, "%.2f", diff)
        if (vLeft != null && vRight != null) {
          val x = ((vLeft + vRight) / 2.0) * tan(diff * Math.PI / 180.0)
          val cm = formatMoveCm(x * 100.0)
          val aOverflow = max(overflow(midIdx - 1, vLeft + x), overflow(midIdx, vRight - x))
          val bOverflow = max(overflow(midIdx - 1, vLeft - x), overflow(midIdx, vRight + x))
          val oA = strings.format(
            "Increase P%1\$d–P%2\$d by %3\$s cm and decrease P%2\$d–P%4\$d by the same amount",
            midIdx - 1,
            midIdx,
            cm,
            midIdx + 1,
          )
          val oB = strings.format(
            "Decrease P%1\$d–P%2\$d by %3\$s cm and increase P%2\$d–P%4\$d by the same amount",
            midIdx - 1,
            midIdx,
            cm,
            midIdx + 1,
          )
          val header = strings.format(
            "Center slope %1\$s with difference %2\$s° ≈ %3\$s cm. To adjust it without moving P%4\$d:\n",
            relText,
            diffStr,
            cm,
            midIdx,
          )
          if (!hasLim) {
            sections.add("$header$oA\n${strings["or the reverse"]}: $oB")
          } else {
            val best = min(aOverflow, bOverflow)
            val opt = if (aOverflow <= bOverflow) oA else oB
            if (best <= 0.0005) {
              val extra = if (aOverflow == bOverflow) "\n${strings["or the reverse"]}: $oB" else ""
              sections.add("$header$opt$extra\n${strings["✓ Within limits."]}")
            } else {
              val pMidCm = formatMoveCm(best * 100.0)
              sections.add(
                strings.format(
                  "⚠ Adjusting distances is not enough (center slope %1\$s with difference %2\$s°): move P%3\$d only by %4\$s cm, with %5\$s",
                  relText,
                  diffStr,
                  midIdx,
                  pMidCm,
                  opt,
                )
              )
            }
          }
        } else {
          sections.add(
            strings.format(
              "Center slope %1\$s with difference %2\$s° — enter distances P%3\$d→P%4\$d and P%4\$d→P%5\$d to calculate the adjustment in cm.",
              relText,
              diffStr,
              midIdx - 1,
              midIdx,
              midIdx + 1,
            )
          )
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
              val dirWithArrow = if (arrow.isNotEmpty()) "${siteDirections.dirLabelEn(d)} $arrow" else siteDirections.dirLabelEn(d)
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
    language: String = "ar",
  ): String {
    val detail = formatArabicDetail(type, notes, siteDirections, language)
    return when (type) {
      NoteType.DIST -> "$col" + if (detail.isNotEmpty()) " — $detail" else ""
      else -> "$col" + if (detail.isNotEmpty()) " ($detail)" else ""
    }
  }

  fun formatArabicDetail(
    type: NoteType,
    notes: PileNotes,
    siteDirections: SiteDirections = SiteDirections(),
    language: String = "ar",
  ): String = formatNoteDetail(type, notes, siteDirections, language)

  private fun formatNoteDetail(
    type: NoteType,
    notes: PileNotes,
    siteDirections: SiteDirections,
    language: String,
  ): String {
    val strings = texts(language)
    val english = language == "en"
    val separator = if (english) ", " else " · "
    return when (type) {
      NoteType.DIST -> {
        val o = notes.dist ?: return ""
        val d = o.v.trim()
        if (d.isEmpty()) return ""
        val unit = unitLabel(o.unit == "m", language)
        val dir = siteDirections.dirLabel(o.dir, language)
        val arrow = siteDirections.northSouthArrow(o.dir)
        strings.format("Move %1\$s %2\$s %3\$s %4\$s", d, unit, dir, arrow)
      }
      NoteType.DTH -> {
        val x = notes.dth ?: return ""
        val parts = mutableListOf<String>()
        when (x.mode) {
          "shift" -> {
            val ds =
              listOf("N", "S", "E", "W")
                .filter { x.dirs.containsKey(it) }
                .map { key ->
                  val n = x.dirs[key].orEmpty().trim()
                  val arrow = siteDirections.arrowFor(key)
                  val dir = siteDirections.dirLabel(key, language)
                  val withArrow = if (arrow.isNotEmpty()) "$dir $arrow" else dir
                  withArrow + if (n.isNotEmpty()) " $n ${unitLabel(false, language)}" else ""
                }
            val shift = strings["Shift"]
            parts.add(
              if (english) shift + if (ds.isNotEmpty()) " ${ds.joinToString(" + ")}" else ""
              else shift + if (ds.isNotEmpty()) ": ${ds.joinToString("، ")}" else ""
            )
          }
          "down" -> parts.add(strings["Drill down"])
        }
        if (x.sg == "y") parts.add(strings["Signed"]) else if (x.sg == "n") parts.add(strings["Unsigned"])
        if (x.note.isNotBlank()) parts.add(x.note.trim())
        parts.joinToString(separator)
      }
      NoteType.AUGER -> {
        val x = notes.auger ?: return ""
        val parts = mutableListOf<String>()
        if (x.sg == "y") parts.add(strings["Signed"]) else if (x.sg == "n") parts.add(strings["Unsigned"])
        if (x.note.isNotBlank()) parts.add(x.note.trim())
        parts.joinToString(separator)
      }
      NoteType.SIGN -> notes.sign.orEmpty().trim()
      NoteType.LEVEL -> numUnit(type, notes.level.orEmpty(), unitLabel(false, language))
      NoteType.ALIGNMENT -> {
        val parsed = parseAlignmentNote(notes.alignment)
        if (parsed.dir == "W" || parsed.dir == "E") {
          val dir = siteDirections.dirLabel(parsed.dir, language)
          val arrow = siteDirections.eastWestArrow(parsed.dir)
          val amount =
            if (parsed.v.isNotEmpty()) " ${parsed.v} ${unitLabel(false, language)}" else ""
          strings.format("Move toward %1\$s%2\$s %3\$s", dir, amount, arrow)
        } else {
          numUnit(type, parsed.legacyText, unitLabel(false, language))
        }
      }
      NoteType.READY -> notes.ready.orEmpty().trim()
      NoteType.HANDOVER -> notes.handover.orEmpty().trim()
    }
  }

  /** Imperative task title; the historical name remains for source compatibility. */
  fun instructionTitleAr(
    type: NoteType,
    notes: PileNotes,
    language: String = "ar",
  ): String {
    val strings = texts(language)
    return when (type) {
      NoteType.DTH ->
        when (notes.dth?.mode) {
          "down" -> strings["Drill down with DTH"]
          "shift" -> strings["Shift pile (DTH drilling)"]
          else -> strings["Drill with DTH"]
        }
      NoteType.AUGER -> strings["Auger drilling"]
      NoteType.SIGN -> strings["Sign pile"]
      NoteType.ALIGNMENT -> strings["Shift alignment"]
      NoteType.LEVEL -> strings["Adjust level"]
      NoteType.READY -> strings["Prepare pile for concrete"]
      NoteType.DIST -> strings["Shift pile (distance)"]
      NoteType.HANDOVER -> strings["Ready for handover"]
    }
  }

  fun matrixTokenLabel(
    type: NoteType,
    notes: PileNotes,
    siteDirections: SiteDirections = SiteDirections(),
    language: String = "ar",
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
        val unit = unitLabel(od.unit == "m", language)
        val arrow = siteDirections.northSouthArrow(od.dir)
        if (v.isNotEmpty()) {
          if (arrow == "→") "D $v$unit →" else "← D $v$unit"
        } else {
          "D $arrow"
        }
      }
      NoteType.READY, NoteType.HANDOVER -> "✓"
      else -> type.matrixSymbol(language)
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
    visibleExteriorLines: Set<Int> = PilingConstants.ALL_EXTERIOR_LINES,
    tJointLines: Set<Int> = emptySet(),
    language: String = "ar",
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
      visibleExteriorLines = visibleExteriorLines,
      tJointLines = tJointLines,
      language = language,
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
    visibleExteriorLines: Set<Int> = PilingConstants.ALL_EXTERIOR_LINES,
    tJointLines: Set<Int> = emptySet(),
    language: String = "ar",
  ): String {
    val prefix = normalizeLinePrefix(linePrefix)
    val strings = texts(language)
    fun lineVisible(line: Int): Boolean =
      !PilingConstants.isExteriorLine(line) || line in visibleExteriorLines
    fun centerFor(r: Int, line: Int): Int = PilingConstants.centerColFor(line, r, centerByRow)
    val safeTitle = reportTitle.trim().ifEmpty { "Mechanical pilling self 4" }
    val rows = if (scopeRow != null) listOf(scopeRow) else listOf(1, 2, 3)
    data class RowItem(val row: Int, val line: Int, val col: Int, val notes: PileNotes)

    val items = mutableListOf<RowItem>()
    val commentedLinesByRow = mutableMapOf<Int, MutableSet<Int>>()
    rows.forEach { r ->
      cellsByRow[r].orEmpty().forEach { (coord, notes) ->
        if (lineVisible(coord.line) && notes.hasAnyComment()) {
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
    val visibleTJointLines =
      tJointLines.filter { it in 1..PilingConstants.LINES && lineVisible(it) }.sorted()
    if (visibleTJointLines.isNotEmpty()) {
      any = true
      out.add("")
      out.add("*${strings["T-Jointing lines"]}* (${visibleTJointLines.size})")
      out.add("• ${visibleTJointLines.joinToString(" · ") { "$prefix$it" }}")
    }

    for (type in NoteType.entries) {
      if (type == NoteType.HANDOVER || type.key in hiddenNoteKeys) continue
      val list = items.filter { it.notes.hasType(type) }
      if (list.isEmpty()) continue
      any = true
      out.add("")
      val sectionHeading = type.displayName(noteTypeTitles, language)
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
              formatReportPileEnglish(type, col, notes, siteDirections, language)
            }
          val extTag = PilingConstants.lineLabelSuffix(line, language)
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
          val extTag = PilingConstants.lineLabelSuffix(line, language)
          out.add("• *${prefix}$line*$extTag P$formatted")
        }
      }
    }

    val implicitHandoverByRow = mutableMapOf<Int, MutableMap<Int, MutableList<Int>>>()
    rows.forEach { r ->
      cellsByRow[r].orEmpty().keys.map { it.line }.distinct().filter(::lineVisible).forEach { line ->
        val colsCount = PilingConstants.colsForLine(line)
        val piles =
          (1..colsCount).filter { col ->
            isImplicitHandoverPile(line, col, cellsByRow[r].orEmpty(), centerCol = centerFor(r, line))
          }
        if (piles.isNotEmpty()) {
          implicitHandoverByRow.getOrPut(r) { mutableMapOf() }[line] = piles.toMutableList()
        }
      }
    }
    val implicitHandoverCount = implicitHandoverByRow.values.sumOf { it.values.sumOf { cols -> cols.size } }
    if (implicitHandoverCount > 0) {
      any = true
      out.add("")
      out.add("*${strings.format("Ready for Handover (Auto) (%1\$d)", implicitHandoverCount)}*")
      rows.forEach { r ->
        val lines = implicitHandoverByRow[r].orEmpty()
        if (lines.isNotEmpty() && rows.size > 1) out.add("▫️ *R$r*")
        lines.toSortedMap().forEach { (line, piles) ->
          val extTag = PilingConstants.lineLabelSuffix(line, language)
          out.add("• *${prefix}$line*$extTag P${piles.joinToString(", P")}")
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
          .filter(::lineVisible)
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
      out.add("*${strings.format("Slope Degrees (%1\$d)", slopeEntries.size)}*")
      for (entry in slopeEntries) {
        val fixedPart =
          entry.fixedVal?.let { fv ->
            val arrow = siteDirections.northSouthArrow(if (entry.fixedDir == 'S') "S" else "N")
            val fixedValue = "$arrow${String.format(Locale.US, "%.2f", fv)}°"
            " (${strings.format("Fixed %1\$s", fixedValue)})"
          }.orEmpty()
        val centerCol = centerFor(entry.row, entry.line)
        val actualPart =
          entry.actual?.let { act ->
            val sym = if (act.rel == "opp") "⇄" else "="
            val vStr = if (act.v.isNotBlank()) "$sym${act.v}°" else ""
            val relStr =
              when (act.rel) {
                "same" -> " (${strings["Matching"]})"
                "opp" -> " (${strings["Reversed"]})"
                else -> ""
              }
            val tip = if (centerCol > 0) " — [P$centerCol]" else ""
            "$tip ${"${strings["Actual"]} $vStr$relStr".trim()}"
          }.orEmpty()
        val rowPrefix = if (rows.size > 1) "*R${entry.row}* " else ""
        val extTag = PilingConstants.lineLabelSuffix(entry.line, language)
        out.add("• $rowPrefix*${prefix}${entry.line}*$extTag$fixedPart$actualPart")
      }
    }

    return if (!any) strings["No comments are recorded in this scope."] else out.joinToString("\n")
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

  /**
   * A stored handover flag only counts while the pile carries no other comment;
   * any recorded comment on the pile blocks it from being ready for handover.
   */
  fun isExplicitHandoverPile(notes: PileNotes?): Boolean =
    notes?.handover != null && !notes.hasNonHandoverComment()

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
    language: String = "ar",
  ): List<LineInstructionGroup> {
    val colsCount = PilingConstants.colsForLine(line)
    val midCol = centerCol ?: PilingConstants.centerColForLine(line)
    val prefix = normalizeLinePrefix(linePrefix)
    val strings = texts(language)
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
            title = strings["Distance limit warning"],
            detail = strings["Entered distances are too far from the allowed limits (±30 cm) — review the measurements."],
            accentHex = "#C92A2A",
          )
        )
      } else {
        var order = 1
        for (c in 1..colsCount) {
          val di = moves[c]
          if (di != 0) {
            val toward = towardText(di, c, colsCount, language)
            val code = moveDirectionCode(di, siteDirections)
            val arrow = siteDirections.northSouthArrow(code)
            val directionLabel = siteDirections.dirLabel(code, language)
            val cmStr = formatMoveCm(abs(di) / 10.0)
            val centerNote =
              if (c == midCol) strings[" (Center — worst case)"] else ""
            distTasks.add(
              LineInstructionItem(
                priorityOrder = order++,
                badge = "P$c",
                title = strings.format("Move %1\$s cm P%2\$d (%3\$s %4\$s)", cmStr, c, directionLabel, arrow),
                detail = strings.format("Movement direction: %1\$s%2\$s", toward, centerNote),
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
            val unit = unitLabel(true, language)
            changedGaps.add(
              strings.format(
                "P%1\$d → P%2\$d: %3\$s %4\$s ⇐ %5\$s %4\$s",
                i,
                i + 1,
                formatMetersFromMm(m),
                unit,
                formatMetersFromMm(nm),
              )
            )
          }
        }
        if (changedGaps.isNotEmpty()) {
          distTasks.add(
            LineInstructionItem(
              priorityOrder = order,
              badge = strings["Result"],
              title = strings["Distances after movement"],
              detail = changedGaps.joinToString("\n"),
              accentHex = "#0B7A3B",
            )
          )
        } else if (distTasks.isEmpty()) {
          distTasks.add(
            LineInstructionItem(
              priorityOrder = 1,
              badge = "✓",
              title = strings["Distances are within limits"],
              detail = strings.format(
                "All entered distances (%1\$d of %2\$d) are within limits and need no movement.",
                filledGapsCount,
                colsCount - 1,
              ),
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
          title = strings["Distances recorded without limits"],
          detail = strings["Set fixed limits from ⚙ Limits to calculate movement instructions in cm."],
          accentHex = "#0F766E",
        )
      )
    }
    // Include manual DIST pile comments that are not auto-generated duplicates
    for (c in 1..colsCount) {
      val d = cells[PointCoord(line, c)]?.dist ?: continue
      if (!d.auto || filledGapsCount == 0) {
        val directionLabel = siteDirections.dirLabel(d.dir, language)
        val arrow = siteDirections.northSouthArrow(d.dir)
        val unit = unitLabel(d.unit == "m", language)
        val amt = d.v.trim().ifEmpty { "—" }
        distTasks.add(
          LineInstructionItem(
            priorityOrder = distTasks.size + 1,
            badge = "P$c",
            title = strings.format("Move %1\$s %2\$s %3\$s %4\$s", amt, unit, directionLabel, arrow),
            detail =
              if (d.auto) strings["Automatically calculated movement from the recorded distances"]
              else strings["Movement recorded manually on the pile"],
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
          title = strings["Distance and pile movement tasks"],
          subtitle = strings.format("%1\$d items", distTasks.size),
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
            title = strings.format(
              "Center slope matches (Fixed %1\$s)",
              "$fixedArrow${String.format(Locale.US, "%.2f", fixedVal)}°",
            ),
            detail = strings.format(
              "The actual reading =%1\$s° matches and needs no adjustment.",
              actualSlope.v,
            ),
            accentHex = "#0B7A3B",
          )
        } else {
          val adviceDetail =
            buildLineAdvice(line, vals, limits, actualSlope, fixedSlopeRow, siteDirections, centerCol = midCol, language = language)
              .substringAfter("\n\n", "")
              .ifBlank { strings.format("Slope difference %1\$s°", String.format(Locale.US, "%.2f", diff)) }
          LineInstructionItem(
            priorityOrder = 1,
            badge = "P$midCol★",
            title = strings.format(
              "Adjust center slope (Fixed %1\$s / Actual %2\$s°)",
              "$fixedArrow${String.format(Locale.US, "%.2f", fixedVal)}°",
              actualSlope.v,
            ),
            detail = adviceDetail,
            accentHex = "#0E8F8A",
          )
        }
      groups.add(
        LineInstructionGroup(
          priority = nextPriority++,
          id = "center_slope",
          title = strings["Center slope tasks"],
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
        val detail =
          formatArabicDetail(type, n, siteDirections, language).ifBlank {
            if (type == NoteType.SIGN) strings["Awaiting supervisor signature"]
            else strings["Active without additional details"]
          }
        typeItems.add(
          LineInstructionItem(
            priorityOrder = typeItems.size + 1,
            badge = if (midCol > 0 && col == midCol) "P$col★" else "P$col",
            title = instructionTitleAr(type, n, language),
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
            title = strings.format("Instructions %1\$s", type.displayName(noteTypeTitles, language)),
            subtitle = strings.format("%1\$d piles", typeItems.size),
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
        val det =
          n.customNotes[cid].orEmpty().trim()
            .ifBlank { strings["Recorded without an additional note"] }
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
            subtitle = strings.format("%1\$d piles", cItems.size),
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
    language: String = "ar",
  ): String {
    val strings = texts(language)
    if (groups.isEmpty()) return strings["No instructions or tasks are recorded for this line."]
    val prefix = normalizeLinePrefix(linePrefix)
    val extTag = PilingConstants.lineLabelSuffix(line, language)
    val out = mutableListOf("*${strings.format("Instructions for %1\$s", "$prefix$line")}*$extTag · $block - R$row")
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
    visibleExteriorLines: Set<Int> = PilingConstants.ALL_EXTERIOR_LINES,
  ): BlockDashboardMetrics {
    val visibleLines =
      (1..PilingConstants.LINES).filter { line ->
        !PilingConstants.isExteriorLine(line) || line in visibleExteriorLines
      }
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
      var rowExteriorHandover = 0
      var rowExteriorIncomplete = 0
      val rowCountsByType = mutableMapOf<NoteType, Int>()
      val rowCustomCounts = mutableMapOf<String, Int>()
      val rowExteriorCountsByType = mutableMapOf<NoteType, Int>()
      val rowExteriorCustomCounts = mutableMapOf<String, Int>()

      val bracketLines =
        visibleLines.filterTo(HashSet()) { line ->
          hasCenterBracketDistances(
            line,
            cells,
            PilingConstants.centerColFor(line, r, centerByRow),
          )
        }

      // Accumulate note counts across all present cells in this row
      for ((coord, notes) in cells) {
        if (coord.line !in visibleLines) continue
        val onExteriorLine = PilingConstants.isExteriorLine(coord.line)
        if (notes.lineDist?.v?.isNotBlank() == true) {
          rowRecordedDistances++
        }
        if (notes.hasAnyComment()) {
          rowCommentedPiles++
          if (isExplicitHandoverPile(notes)) {
            handoverPilesCount++
            rowHandoverPiles++
            if (onExteriorLine) rowExteriorHandover++
          } else {
            incompletePilesCount++
            rowIncompletePiles++
            if (onExteriorLine) rowExteriorIncomplete++
          }
          for (t in NoteType.entries) {
            if (notes.hasType(t)) {
              byType[t] = (byType[t] ?: 0) + 1
              rowCountsByType[t] = (rowCountsByType[t] ?: 0) + 1
              if (onExteriorLine) {
                rowExteriorCountsByType[t] = (rowExteriorCountsByType[t] ?: 0) + 1
              }
            }
          }
          if (notes.customNotes.isNotEmpty()) {
            for (cid in notes.customNotes.keys) {
              byCustom[cid] = (byCustom[cid] ?: 0) + 1
              rowCustomCounts[cid] = (rowCustomCounts[cid] ?: 0) + 1
              if (onExteriorLine) {
                rowExteriorCustomCounts[cid] = (rowExteriorCustomCounts[cid] ?: 0) + 1
              }
            }
          }
        }
      }

      // Check visible lines & include implicit handover piles where before+after Center distances exist
      for (line in visibleLines) {
        val lineCols = PilingConstants.colsForLine(line)
        val hasBracket = line in bracketLines
        val onExteriorLine = PilingConstants.isExteriorLine(line)
        var lineStarted = false
        var allHandover = true
        var allDistances = true
        for (col in 1..lineCols) {
          val notes = cells[PointCoord(line, col)]
          if (notes != null && !notes.isCompletelyEmpty()) {
            lineStarted = true
          }
          val isExplicitHandover = isExplicitHandoverPile(notes)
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
            rowCountsByType[NoteType.HANDOVER] = (rowCountsByType[NoteType.HANDOVER] ?: 0) + 1
            if (onExteriorLine) {
              rowExteriorHandover++
              rowExteriorCountsByType[NoteType.HANDOVER] =
                (rowExteriorCountsByType[NoteType.HANDOVER] ?: 0) + 1
            }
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
          if (onExteriorLine) {
            rowExteriorReady++
          }
        }
      }
      readyLinesByRow[r] = rowReadyLines
      if (rowReadyLines == visibleLines.size) {
        readyMainRowsCount++
      }
      rowSummaries.add(
        RowMetricsSummary(
          row = r,
          totalLines = visibleLines.size,
          readyLinesCount = rowReadyLines,
          startedLinesCount = rowStartedLines,
          exteriorReadyCount = rowExteriorReady,
          commentedPilesCount = rowCommentedPiles,
          handoverPilesCount = rowHandoverPiles,
          incompletePilesCount = rowIncompletePiles,
          recordedDistancesCount = rowRecordedDistances,
          exteriorHandoverPilesCount = rowExteriorHandover,
          exteriorIncompletePilesCount = rowExteriorIncomplete,
          countsByType = rowCountsByType,
          customCounts = rowCustomCounts,
          exteriorCountsByType = rowExteriorCountsByType,
          exteriorCustomCounts = rowExteriorCustomCounts,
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
  val exteriorHandoverPilesCount: Int = 0,
  val exteriorIncompletePilesCount: Int = 0,
  val countsByType: Map<NoteType, Int> = emptyMap(),
  val customCounts: Map<String, Int> = emptyMap(),
  val exteriorCountsByType: Map<NoteType, Int> = emptyMap(),
  val exteriorCustomCounts: Map<String, Int> = emptyMap(),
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
