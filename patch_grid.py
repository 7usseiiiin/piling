import io

p = 'app/src/main/java/com/example/ui/components/PilingGridBoard.kt'
s = open(p, encoding='utf-8').read()

s = s.replace(
    'import com.example.ui.theme.HandoverGreen',
    'import com.example.ui.theme.HandoverGreen\nimport com.example.ui.theme.LineCommentTintDark\nimport com.example.ui.theme.LineCommentTintLight',
)

old = """  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  siteDirections: SiteDirections = SiteDirections(),
  p6ColorHex: String = "#0284C7","""
new = """  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  siteDirections: SiteDirections = SiteDirections(),
  centerCol: Int = PilingConstants.MID,
  slopeArrowFlip: Boolean = false,
  p6ColorHex: String = "#0284C7","""
assert old in s
s = s.replace(old, new)

old = """              Text(
                text = "اضغط على أي نقطة أو على ${linePrefix}1..${linePrefix}${PilingConstants.LINES} للمسافات (${siteDirections.compactSummaryAr(linePrefix)})",
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText,
              )"""
new = """              Text(
                text = "اضغط أي نقطة للتعديل، أو رقم الخط للمسافات",
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText,
              )"""
assert old in s
s = s.replace(old, new)

old = """      val isGroupAlt = ((line - 1) / 5) % 2 == 1
      val lastEditedAccent = Color(0xFF0284C7)
      val lastEditedPillBg = Color(0xFF0F172A)
      val lastEditedDotCyan = Color(0xFF38BDF8)
      val rowBg =
        when {
          isLastEdited -> lastEditedAccent.copy(alpha = if (ext.isDark) 0.16f else 0.08f)
          isExterior -> p6Color.copy(alpha = if (ext.isDark) 0.08f else 0.045f)
          isGroupAlt -> if (ext.isDark) Color.White.copy(alpha = 0.03f) else Color(0xFFF3F6F8)
          else -> MaterialTheme.colorScheme.surface
        }

      var filledCount = 0
      for (col in 1..lineCols) {
        val notes = rowCells[PointCoord(line, col)]
        if (notes != null && notes.hasAnyComment()) filledCount++
      }
      val hasBracketDistances = PilingMath.hasCenterBracketDistances(line, rowCells)"""
new = """      val isGroupAlt = ((line - 1) / 5) % 2 == 1
      val lastEditedAccent = Color(0xFF0284C7)
      val lastEditedPillBg = Color(0xFF0F172A)
      val lastEditedDotCyan = Color(0xFF38BDF8)

      var filledCount = 0
      for (col in 1..lineCols) {
        val notes = rowCells[PointCoord(line, col)]
        if (notes != null && notes.hasAnyComment()) filledCount++
      }
      val lineHasComments = filledCount > 0
      val rowBg =
        when {
          isLastEdited -> lastEditedAccent.copy(alpha = if (ext.isDark) 0.16f else 0.08f)
          lineHasComments -> if (ext.isDark) LineCommentTintDark else LineCommentTintLight
          isExterior -> p6Color.copy(alpha = if (ext.isDark) 0.08f else 0.045f)
          isGroupAlt -> if (ext.isDark) Color.White.copy(alpha = 0.03f) else Color(0xFFF3F6F8)
          else -> MaterialTheme.colorScheme.surface
        }
      val hasBracketDistances =
        PilingMath.hasCenterBracketDistances(line, rowCells, centerCol = centerCol)"""
assert old in s
s = s.replace(old, new)

old = """            GridSectionStrip(
              text = "Exterior · ${linePrefix}1–${linePrefix}3 · 12 بايل · السنتر P7",
              endHint = "← P1 ${siteDirections.pile1LabelAr()} · P12 ${siteDirections.pileEndLabelAr()} →",
              accent = p6Color,
              tag = "exterior_section_banner",
            )"""
new = """            GridSectionStrip(
              text =
                "Exterior · ${linePrefix}1–${linePrefix}3 · 12 بايل" +
                  if (centerCol > 0) " · السنتر P$centerCol" else "",
              endHint = "",
              accent = p6Color,
              tag = "exterior_section_banner",
            )"""
assert old in s
s = s.replace(old, new)

old = """            GridSectionStrip(
              text = "باقي الصفوف · ${linePrefix}4–${linePrefix}${PilingConstants.LINES} · 11 بايل · السنتر P6",
              endHint = "← P1 ${siteDirections.pile1LabelAr()} · P11 ${siteDirections.pileEndLabelAr()} →",
              accent = ext.mutedText,
              tag = "standard_section_banner",
            )"""
new = """            GridSectionStrip(
              text =
                "باقي الصفوف · ${linePrefix}4–${linePrefix}${PilingConstants.LINES} · 11 بايل" +
                  if (centerCol > 0) " · السنتر P$centerCol" else "",
              endHint = "",
              accent = ext.mutedText,
              tag = "standard_section_banner",
            )"""
assert old in s
s = s.replace(old, new)

old = """                  SlopeBadge(
                    value = slopeVal,
                    isSouth = slopeDir == 'S',
                    siteDirections = siteDirections,
                  )"""
new = """                  SlopeBadge(
                    value = slopeVal,
                    isSouth = slopeDir == 'S',
                    siteDirections = siteDirections,
                    flipped = slopeArrowFlip,
                  )"""
assert old in s
s = s.replace(old, new)

old = """                      lineHasBracketDistances = hasBracketDistances,
                    )"""
new = """                      lineHasBracketDistances = hasBracketDistances,
                      centerCol = centerCol,
                    )"""
assert old in s
s = s.replace(old, new)

old = "                  val isCenter = PilingConstants.isCenterPile(line, col)"
new = "                  val isCenter = centerCol > 0 && col == centerCol"
assert old in s
s = s.replace(old, new)

old = """      Text(
        text = "↑ ${linePrefix}1 ${siteDirections.line1LabelAr()}  |  ↓ ${linePrefix}${PilingConstants.LINES} ${siteDirections.lineEndLabelAr()}",
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        color = p6Color,
        maxLines = 1,
      )
      Text(
        text = "← P1 ${siteDirections.pile1LabelAr()} · P${PilingConstants.MAX_COLS} ${siteDirections.pileEndLabelAr()} →",
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )"""
new = """      Text(
        text = "${linePrefix}1 – ${linePrefix}${PilingConstants.LINES}",
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        color = p6Color,
        maxLines = 1,
      )
      Text(
        text = "P1 – P${PilingConstants.MAX_COLS}",
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )"""
assert old in s
s = s.replace(old, new)

old = """private fun GridPileAxisHeader(
  linePrefix: String,
  siteDirections: SiteDirections,
  p6Color: Color,
) {"""
new = """private fun GridPileAxisHeader(
  linePrefix: String,
  siteDirections: SiteDirections,
  p6Color: Color,
  centerCol: Int,
) {"""
assert old in s
s = s.replace(old, new)

old = """      GridPileAxisHeader(
        linePrefix = linePrefix,
        siteDirections = siteDirections,
        p6Color = p6Color,
      )"""
new = """      GridPileAxisHeader(
        linePrefix = linePrefix,
        siteDirections = siteDirections,
        p6Color = p6Color,
        centerCol = centerCol,
      )"""
assert old in s
s = s.replace(old, new)

old = """private fun SlopeBadge(
  value: Double,
  isSouth: Boolean,
  siteDirections: SiteDirections = SiteDirections(),
) {
  val arrow = siteDirections.northSouthArrow(if (isSouth) "S" else "N")"""
new = """private fun SlopeBadge(
  value: Double,
  isSouth: Boolean,
  siteDirections: SiteDirections = SiteDirections(),
  flipped: Boolean = false,
) {
  val baseArrow = siteDirections.northSouthArrow(if (isSouth) "S" else "N")
  val arrow = if (flipped) (if (baseArrow == "←") "→" else "←") else baseArrow"""
assert old in s
s = s.replace(old, new)

old = """          NoteType.entries.forEach { t ->
            val isSel = selectedCustomId == null && t == selectedType"""
new = """          NoteType.selectable.forEach { t ->
            val isSel = selectedCustomId == null && t == selectedType"""
assert old in s
s = s.replace(old, new)

open(p, 'w', encoding='utf-8').write(s)
print('grid patched')
