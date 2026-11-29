package com.example.domain.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AugerBrown
import com.example.ui.theme.DistMagenta
import com.example.ui.theme.DthOrange
import com.example.ui.theme.HandoverGreen
import com.example.ui.theme.AlignmentBlue
import com.example.ui.theme.LevelTeal
import com.example.ui.theme.ReadyBlue
import com.example.ui.theme.SignViolet
import com.example.ui.theme.localizedAppearanceText
import com.example.ui.theme.stringsFor

object PilingConstants {
  const val LINES = 54
  const val COLS = 11
  const val MID = 6
  const val EXTERIOR_LINES_MAX = 3
  const val EXTERIOR_COLS = 12
  const val EXTERIOR_MID = 7
  const val MAX_COLS = 12
  const val ROWS = 3
  const val BLOCKS = 143
  const val DEFAULT_LINE_PREFIX = "C"
  const val EXTERIOR_PILES_PER_ROW = EXTERIOR_LINES_MAX * EXTERIOR_COLS
  const val TOTAL_PILES_PER_ROW =
    EXTERIOR_PILES_PER_ROW + (LINES - EXTERIOR_LINES_MAX) * COLS
  const val TOTAL_PILES_PER_BLOCK = ROWS * TOTAL_PILES_PER_ROW
  val ALL_EXTERIOR_LINES: Set<Int> = (1..EXTERIOR_LINES_MAX).toSet()

  fun isExteriorLine(line: Int): Boolean = line in 1..EXTERIOR_LINES_MAX

  fun colsForLine(line: Int): Int = if (isExteriorLine(line)) EXTERIOR_COLS else COLS

  fun centerColForLine(line: Int): Int = if (isExteriorLine(line)) EXTERIOR_MID else MID

  fun isCenterPile(line: Int, col: Int): Boolean = col == centerColForLine(line)

  /** Row override: absent -> default center, 0 -> no center, N -> explicit pile column. */
  fun centerColFor(line: Int, row: Int, overrides: Map<Int, Int>): Int =
    overrides[row] ?: centerColForLine(line)

  fun isCenterPile(line: Int, col: Int, row: Int, overrides: Map<Int, Int>): Boolean =
    centerColFor(line, row, overrides) == col

  /** Legacy English suffix retained for existing callers. */
  fun lineLabelSuffix(line: Int): String = if (isExteriorLine(line)) " (Exterior)" else ""

  fun lineLabelSuffix(line: Int, language: String?): String =
    if (!isExteriorLine(line)) "" else when (language) {
      "en" -> " (Exterior)"
      "ar" -> " (خارجي)"
      else -> " (Exterior)"
    }
}

enum class NoteType(
  val key: String,
  val arabicName: String,
  val englishName: String,
  val symbol: String,
  val matrixSymbol: String,
  val color: Color,
  val colorHex: String,
  val placeholder: String,
) {
  AUGER("auger", "حفر أوجر", "Auger Drilling", "أ", "أوجر", AugerBrown, "#9A6B3F", "ملاحظة (اختياري)"),
  DTH("dth", "حفر DTH", "DTH Drilling", "D", "DTH", DthOrange, "#E0560B", "ملاحظة (اختياري)"),
  SIGN("sign", "يحتاج توقيع", "Needs Signature", "⌖", "توقيع", SignViolet, "#7C4DFF", "ملاحظة (اختياري)"),
  LEVEL("level", "ليفل", "Level", "L", "L", LevelTeal, "#0E8F8A", "القيمة (سم)"),
  ALIGNMENT(
    "alignment",
    "ألاينمنت",
    "Alignment",
    "Al",
    "Al",
    AlignmentBlue,
    "#2F6FE4",
    "مقدار التحريك (سم - اختياري)",
  ),
  DIST("dist", "مسافة", "Distance", "D", "D", DistMagenta, "#D6336C", "المسافة (م)"),
  READY("ready", "جاهز للخرسانة", "Ready for Concrete", "✓", "خرسانة", ReadyBlue, "#475569", "ملاحظة (اختياري)"),
  HANDOVER("handover", "جاهز للتسليم", "Ready for Handover", "✓", "تسليم", HandoverGreen, "#0B7A3B", "ملاحظة (اختياري)");

  fun displayName(customTitles: Map<String, String> = emptyMap(), language: String = "ar"): String =
    customTitles[key]?.trim()?.takeIf { it.isNotEmpty() && it != arabicName && it != englishName }
      ?: if (language == "en") englishName else arabicName

  fun placeholder(language: String = "ar"): String =
    when (this) {
      LEVEL -> stringsFor(language)["Value (cm)"]
      ALIGNMENT -> stringsFor(language)["Move amount (cm - optional)"]
      DIST -> stringsFor(language)["Distance (m)"]
      else -> stringsFor(language)["Note (optional)"]
    }

  fun matrixSymbol(language: String = "ar"): String =
    if (language != "en") matrixSymbol else when (this) {
      AUGER -> "Auger"
      DTH -> "DTH"
      SIGN -> "Signature"
      LEVEL -> "L"
      ALIGNMENT -> "Al"
      DIST -> "D"
      READY -> "Concrete"
      HANDOVER -> "Handover"
    }

  companion object {
    /** Types offered in pickers — handover is derived automatically, never entered manually. */
    val selectable: List<NoteType> = entries.filter { it != HANDOVER }

    fun fromKey(key: String): NoteType? =
      if (key == "layman") ALIGNMENT else entries.firstOrNull { it.key == key }
  }
}

@Immutable
data class CustomCommentType(
  val id: String,
  val name: String,
  val symbol: String = "★",
  val colorHex: String = "#0891B2",
  val placeholder: String = "ملاحظة (اختياري)",
) {
  fun placeholder(language: String = "ar"): String =
    localizedAppearanceText(placeholder, "ملاحظة (اختياري)", "Note (optional)", stringsFor(language))
}

@Immutable
data class AugerNote(
  val sg: String = "", // "", "y", "n"
  val note: String = "",
)

@Immutable
data class DthNote(
  val mode: String = "", // "" (unspecified) | "down" | "shift"
  val sg: String = "", // "", "y", "n"
  val dirs: Map<String, String> = emptyMap(), // keys: N, S, E, W
  val note: String = "",
)

@Immutable
data class DistMoveNote(
  val v: String = "",
  val unit: String = "cm", // "cm" | "m"
  val dir: String = "N", // "N" | "S"
  val auto: Boolean = false,
)

@Immutable
data class AlignmentMoveNote(
  val dir: String = "", // "" | "W" | "E"
  val v: String = "", // optional shift cm
  val legacyText: String = "", // backward compatibility for old free-text / numeric values
)

@Immutable
data class SiteDirections(
  val line1Dir: String = "W", // "W" | "E" (where line 1 / C1 sits; line 54 is opposite)
  val pile1Dir: String = "N", // "N" | "S" (where pile 1 / P1 sits; P11/P12 is opposite)
) {
  val normalizedLine1Dir: String
    get() = if (line1Dir == "E") "E" else "W"

  val lineEndDir: String
    get() = if (normalizedLine1Dir == "E") "W" else "E"

  val normalizedPile1Dir: String
    get() = if (pile1Dir == "S") "S" else "N"

  val pileEndDir: String
    get() = if (normalizedPile1Dir == "S") "N" else "S"

  fun line1LabelAr(): String = dirLabelAr(normalizedLine1Dir)

  fun lineEndLabelAr(): String = dirLabelAr(lineEndDir)

  fun pile1LabelAr(): String = dirLabelAr(normalizedPile1Dir)

  fun pileEndLabelAr(): String = dirLabelAr(pileEndDir)

  fun dirLabel(code: String, language: String = "ar"): String =
    if (language == "en") dirLabelEn(code) else dirLabelAr(code)

  fun dirLabelAr(code: String): String =
    when (code) {
      "N" -> "شمال"
      "S" -> "جنوب"
      "E" -> "شرق"
      "W" -> "غرب"
      else -> code
    }

  fun dirLabelEn(code: String): String =
    when (code) {
      "N" -> "North"
      "S" -> "South"
      "E" -> "East"
      "W" -> "West"
      else -> code
    }

  /** C1 is at top of grid/charts and C54 at bottom -> ↑ toward C1, ↓ toward C54. */
  fun eastWestArrow(dirCode: String): String =
    if (dirCode == normalizedLine1Dir) "↑" else "↓"

  /** P1 is at left of LTR grid/charts and P11/P12 at right -> ← toward P1, → toward last pile. */
  fun northSouthArrow(dirCode: String): String =
    if (dirCode == normalizedPile1Dir) "←" else "→"

  fun arrowFor(dirCode: String): String =
    when (dirCode) {
      "N", "S" -> northSouthArrow(dirCode)
      "E", "W" -> eastWestArrow(dirCode)
      else -> ""
    }

  fun isTopDirection(dirCode: String): Boolean = dirCode == normalizedLine1Dir

  fun isLeftDirection(dirCode: String): Boolean = dirCode == normalizedPile1Dir

  /** Given solver move in mm (<0 toward P1, >0 toward last pile), returns "N" or "S". */
  fun moveDirectionForMm(moveMm: Int): String =
    if (moveMm > 0) pileEndDir else normalizedPile1Dir

  val isDefault: Boolean
    get() = normalizedLine1Dir == "W" && normalizedPile1Dir == "N"

  fun compactSummaryAr(linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX): String =
    compactSummary(linePrefix, "ar")

  fun fullSummaryAr(linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX): String =
    fullSummary(linePrefix, "ar")

  fun compactSummary(
    linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
    language: String = "ar",
  ): String = "${linePrefix}1 ${dirLabel(normalizedLine1Dir, language)} · P1 ${dirLabel(normalizedPile1Dir, language)}"

  fun fullSummary(
    linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
    language: String = "ar",
  ): String =
    "${linePrefix}1 ${dirLabel(normalizedLine1Dir, language)} / ${linePrefix}${PilingConstants.LINES} ${dirLabel(lineEndDir, language)} · P1 ${dirLabel(normalizedPile1Dir, language)} / P11–12 ${dirLabel(pileEndDir, language)}"
}

@Immutable
data class LineDistMeasurement(
  val to: Int,
  val v: String,
)

@Immutable
data class PileNotes(
  val auger: AugerNote? = null,
  val dth: DthNote? = null,
  val sign: String? = null,
  val level: String? = null,
  val alignment: String? = null,
  val dist: DistMoveNote? = null,
  val ready: String? = null,
  val handover: String? = null,
  val customNotes: Map<String, String> = emptyMap(),
  val lineDist: LineDistMeasurement? = null,
) {
  fun hasType(type: NoteType): Boolean =
    when (type) {
      NoteType.AUGER -> auger != null
      NoteType.DTH -> dth != null
      NoteType.SIGN -> sign != null
      NoteType.LEVEL -> level != null
      NoteType.ALIGNMENT -> alignment != null
      NoteType.DIST -> dist != null
      NoteType.READY -> ready != null
      NoteType.HANDOVER -> handover != null
    }

  fun hasCustomType(id: String): Boolean = customNotes.containsKey(id)

  fun activeNoteTypes(): List<NoteType> = NoteType.entries.filter { hasType(it) }

  fun hasAnyComment(): Boolean =
    auger != null ||
      dth != null ||
      sign != null ||
      level != null ||
      alignment != null ||
      dist != null ||
      ready != null ||
      handover != null ||
      customNotes.isNotEmpty()

  fun hasNonHandoverComment(): Boolean =
    auger != null ||
      dth != null ||
      sign != null ||
      level != null ||
      alignment != null ||
      dist != null ||
      ready != null ||
      customNotes.isNotEmpty()

  fun isCompletelyEmpty(): Boolean = !hasAnyComment() && lineDist == null

  fun withDefaultType(type: NoteType): PileNotes =
    when (type) {
      NoteType.AUGER -> copy(auger = auger ?: AugerNote(), dth = null, sign = null)
      NoteType.DTH -> copy(dth = dth ?: DthNote(), auger = null, sign = null)
      NoteType.SIGN -> if (auger != null || dth != null) this else copy(sign = sign ?: "")
      NoteType.LEVEL -> copy(level = level ?: "")
      NoteType.ALIGNMENT -> copy(alignment = alignment ?: "")
      NoteType.DIST -> copy(dist = dist ?: DistMoveNote())
      NoteType.READY -> copy(ready = ready ?: "")
      NoteType.HANDOVER -> copy(handover = handover ?: "")
    }

  fun withoutType(type: NoteType): PileNotes =
    when (type) {
      NoteType.AUGER -> copy(auger = null)
      NoteType.DTH -> copy(dth = null)
      NoteType.SIGN -> copy(sign = null)
      NoteType.LEVEL -> copy(level = null)
      NoteType.ALIGNMENT -> copy(alignment = null)
      NoteType.DIST -> copy(dist = null)
      NoteType.READY -> copy(ready = null)
      NoteType.HANDOVER -> copy(handover = null)
    }

  fun withCustomType(id: String, value: String = ""): PileNotes =
    copy(customNotes = customNotes + (id to value))

  fun withoutCustomType(id: String): PileNotes =
    if (customNotes.containsKey(id)) copy(customNotes = customNotes - id) else this

  fun clearAllComments(): PileNotes = PileNotes(lineDist = lineDist)
}

@Immutable
data class CenterSlopeActual(
  val v: String = "",
  val rel: String = "", // "", "same", "opp"
)

@Immutable
data class DistanceLimit(
  val min: String = "",
  val max: String = "",
)

@Immutable
data class SlopeRowData(
  val values: List<Double?>,
  val directions: String, // length 54: 'N', 'S', or ' '
)

enum class DistStatus {
  NONE,
  OK,
  LOW,
  HIGH,
}

enum class ReportMode(val key: String, private val legacyLabel: String) {
  LIST("list", "قائمة نصية"),
  MATRIX("matrix", "كشف الخطوط"),
  DISTANCES("dist", "المسافات"),
  CIRCLES("circles", "كشف الدوائر"),
  SUMMARY("summary", "ملخص تنفيذي"),
  ISSUES("issues", "عدم المطابقة");

  /** Legacy Arabic property retained until UI callers pass their active language. */
  val label: String get() = legacyLabel

  fun label(language: String = "ar"): String =
    stringsFor(language)[when (this) {
      LIST -> "Text list"
      MATRIX -> "Line matrix"
      DISTANCES -> "Distances"
      CIRCLES -> "Circle sheet"
      SUMMARY -> "Executive summary"
      ISSUES -> "Non-conformance"
    }]
}

@Immutable
data class PointCoord(val line: Int, val col: Int) {
  fun asKey(): String = "$line|$col"
}

@Immutable
data class ReportAppearanceConfig(
  val reportTitle: String = "Mechanical pilling self 4",
  val dashboardTitle: String = "لوحة التحكم",
  val rowScreenTitle: String = "شبكة الحفر",
  val fixedSlopeLabel: String = "ثابت",
  val actualSlopeLabel: String = "فعلي",
  val p6ColorHex: String = "#0284C7",
  val titleColorHex: String = "#10222B",
  val textColorHex: String = "#10222B",
  val reportHeaderBgHex: String = "#10222B",
  val reportAccentHex: String = "#0F766E",
  val slopeHeaderHex: String = "#1E293B",
) {
  private fun resolved(raw: String, legacyArabic: String, englishDefault: String, language: String): String =
    localizedAppearanceText(raw, legacyArabic, englishDefault, stringsFor(language))

  fun dashboardTitle(language: String = "ar"): String =
    resolved(dashboardTitle, "لوحة التحكم", "Dashboard", language)

  fun rowScreenTitle(language: String = "ar"): String =
    resolved(rowScreenTitle, "شبكة الحفر", "Drilling grid", language)

  fun fixedSlopeLabel(language: String = "ar"): String =
    resolved(fixedSlopeLabel, "ثابت", "Fixed", language)

  fun actualSlopeLabel(language: String = "ar"): String =
    resolved(actualSlopeLabel, "فعلي", "Actual", language)

  fun resolvedDashboardTitle(language: String = "ar"): String = dashboardTitle(language)

  fun resolvedRowScreenTitle(language: String = "ar"): String = rowScreenTitle(language)

  fun resolvedFixedSlopeLabel(language: String = "ar"): String = fixedSlopeLabel(language)

  fun resolvedActualSlopeLabel(language: String = "ar"): String = actualSlopeLabel(language)
}

@Immutable
data class AppSettings(
  val activeBlock: String = "B1",
  val activeRow: Int = 1,
  val fieldMode: Boolean = false,
  val themeMode: String = "system", // "system" | "light" | "dark"
  val distanceLimits: Map<Int, DistanceLimit> = emptyMap(),
  val exteriorDistanceLimits: Map<Int, DistanceLimit> = emptyMap(),
  val autoPhoneStorage: Boolean = false,
  val storageTreeUri: String = "",
  val storagePromptDismissed: Boolean = false,
  val lastAutoSaveAt: Long = 0L,
  val linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  val reportAppearance: ReportAppearanceConfig = ReportAppearanceConfig(),
  val customCommentTypes: List<CustomCommentType> = emptyList(),
  val noteTypeTitles: Map<String, String> = emptyMap(),
  val lastEditedBlock: String = "",
  val lastEditedRow: Int = 0,
  val lastEditedLine: Int = 0,
  val siteDirections: SiteDirections = SiteDirections(),
  val centerByRow: Map<Int, Int> = emptyMap(),
  val language: String = "ar",
  val hiddenReportNoteKeys: Set<String> = emptySet(),
  val hiddenReportCustomIds: Set<String> = emptySet(),
  val autoMoveComments: Boolean = true,
  val autoAdjustOnSave: Boolean = true,
  val slopeArrowFlip: Boolean = false,
  val visibleRows: Set<Int> = setOf(1, 2, 3),
  val visibleExteriorLines: Set<Int> = PilingConstants.ALL_EXTERIOR_LINES,
  val tJointLines: Set<Int> = emptySet(),
) {
  fun isLineVisible(line: Int): Boolean =
    !PilingConstants.isExteriorLine(line) || line in visibleExteriorLines

  fun isTJointLine(line: Int): Boolean = line in tJointLines

  fun limitsForLine(line: Int): Map<Int, DistanceLimit> =
    if (PilingConstants.isExteriorLine(line)) exteriorDistanceLimits else distanceLimits

  fun centerColFor(line: Int, row: Int = activeRow): Int =
    PilingConstants.centerColFor(line, row, centerByRow)

  fun isCenterPile(line: Int, col: Int, row: Int = activeRow): Boolean =
    PilingConstants.isCenterPile(line, col, row, centerByRow)

  fun isReportIncluded(type: NoteType): Boolean = type.key !in hiddenReportNoteKeys

  fun isReportIncludedCustom(id: String): Boolean = id !in hiddenReportCustomIds
}
