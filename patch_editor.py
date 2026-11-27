p = 'app/src/main/java/com/example/ui/components/PointEditorSheet.kt'
s = open(p, encoding='utf-8').read()

old = """  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  siteDirections: SiteDirections = SiteDirections(),
  customCommentTypes: List<CustomCommentType> = emptyList(),
  noteTypeTitles: Map<String, String> = emptyMap(),
  initialNotes: PileNotes,"""
new = """  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  siteDirections: SiteDirections = SiteDirections(),
  centerCol: Int = PilingConstants.MID,
  slopeArrowFlip: Boolean = false,
  hiddenReportNoteKeys: Set<String> = emptySet(),
  hiddenReportCustomIds: Set<String> = emptySet(),
  customCommentTypes: List<CustomCommentType> = emptyList(),
  noteTypeTitles: Map<String, String> = emptyMap(),
  initialNotes: PileNotes,"""
assert old in s
s = s.replace(old, new)

old = """  onOpenLimitsFromDistances: ((Int, PointCoord?, PointEditorTab) -> Unit)? = null,
) {"""
new = """  onOpenLimitsFromDistances: ((Int, PointCoord?, PointEditorTab) -> Unit)? = null,
  onNavigateLine: (Int) -> Unit = {},
) {"""
assert old in s
s = s.replace(old, new)

# isCenter uses configurable center
old = """    val isCenter = PilingConstants.isCenterPile(pt.line, pt.col)"""
new = """    val isCenter = centerCol > 0 && pt.col == centerCol"""
assert old in s
s = s.replace(old, new)

old = """  val hasCenterBracketDistances =
    effectiveCoord != null &&
      PilingMath.hasCenterBracketDistances(effectiveCoord.line, virtualLineCells)"""
new = """  val hasCenterBracketDistances =
    effectiveCoord != null &&
      PilingMath.hasCenterBracketDistances(effectiveCoord.line, virtualLineCells, centerCol = centerCol)"""
assert old in s
s = s.replace(old, new)

old = """          cells = virtualLineCells,
          lineHasBracketDistances = true,
        )"""
new = """          cells = virtualLineCells,
          lineHasBracketDistances = true,
          centerCol = centerCol,
        )"""
assert old in s
s = s.replace(old, new)

old = """        customCommentTypes = customCommentTypes,
        noteTypeTitles = noteTypeTitles,
        siteDirections = siteDirections,
      )
    } else {
      emptyList()
    }"""
new = """        customCommentTypes = customCommentTypes,
        noteTypeTitles = noteTypeTitles,
        siteDirections = siteDirections,
        centerCol = centerCol,
        hiddenNoteKeys = hiddenReportNoteKeys,
        hiddenCustomIds = hiddenReportCustomIds,
      )
    } else {
      emptyList()
    }"""
assert old in s
s = s.replace(old, new)

# title row: center check + nav arrows
old = """      val isExtLine = effectiveCoord != null && PilingConstants.isExteriorLine(effectiveCoord.line)
      val isCenterPt = effectiveCoord != null && PilingConstants.isCenterPile(effectiveCoord.line, effectiveCoord.col)
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text =
              if (effectiveCoord == null) "تطبيق على $bulkCount نقطة"
              else "${linePrefix}${effectiveCoord.line}" + (if (isExtLine) " (Exterior)" else "") + " - P${effectiveCoord.col}" + if (isCenterPt) " (سنتر)" else "",
            style = MaterialTheme.typography.titleLarge,
          )
          Text(
            text =
              if (effectiveCoord == null) "$block - Row $row | تُضاف الملاحظات دون حذف الموجود"
              else "$block - Row $row" + (if (isExtLine) " · 12 بايل" else "") + " · حفظ تلقائي مفعّل",
            style = MaterialTheme.typography.bodySmall,
            color = ext.mutedText,
          )
        }
      }"""
new = """      val isExtLine = effectiveCoord != null && PilingConstants.isExteriorLine(effectiveCoord.line)
      val isCenterPt = effectiveCoord != null && centerCol > 0 && effectiveCoord.col == centerCol
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text =
              if (effectiveCoord == null) "تطبيق على $bulkCount نقطة"
              else "${linePrefix}${effectiveCoord.line}" + (if (isExtLine) " (Exterior)" else "") + " - P${effectiveCoord.col}" + if (isCenterPt) " (سنتر)" else "",
            style = MaterialTheme.typography.titleLarge,
          )
          Text(
            text =
              if (effectiveCoord == null) "$block - Row $row"
              else "$block - Row $row",
            style = MaterialTheme.typography.bodySmall,
            color = ext.mutedText,
          )
        }
        if (effectiveCoord != null) {
          Surface(
            onClick = {
              if (flushCurrentPileIfDirty(silent = true)) onNavigateLine(-1)
            },
            enabled = effectiveCoord.line > 1,
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.lineBorder),
            modifier = Modifier.heightIn(min = 44.dp).padding(end = 6.dp).testTag("editor_prev_line_button"),
          ) {
            Text(
              text = "السابق",
              style = MaterialTheme.typography.labelMedium,
              color = if (effectiveCoord.line > 1) MaterialTheme.colorScheme.onSurface else ext.mutedText,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            )
          }
          Surface(
            onClick = {
              if (flushCurrentPileIfDirty(silent = true)) onNavigateLine(1)
            },
            enabled = effectiveCoord.line < PilingConstants.LINES,
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.lineBorder),
            modifier = Modifier.heightIn(min = 44.dp).testTag("editor_next_line_button"),
          ) {
            Text(
              text = "التالي",
              style = MaterialTheme.typography.labelMedium,
              color = if (effectiveCoord.line < PilingConstants.LINES) MaterialTheme.colorScheme.onSurface else ext.mutedText,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            )
          }
        }
      }"""
assert old in s
s = s.replace(old, new)

# center slope panel arrow flip
old = """          val fixedArrow = siteDirections.northSouthArrow(if (fixedDirChar == 'S') "S" else "N")"""
new = """          val baseArrow = siteDirections.northSouthArrow(if (fixedDirChar == 'S') "S" else "N")
          val fixedArrow = if (slopeArrowFlip) (if (baseArrow == "←") "→" else "←") else baseArrow"""
assert old in s
s = s.replace(old, new)

# selectable note types
old = """        // 8 Note Types
        NoteType.entries.forEach { type ->"""
new = """        // Selectable note types (handover is automatic, never typed)
        NoteType.selectable.forEach { type ->"""
assert old in s
s = s.replace(old, new)

# remove handover value input branch (unreachable now, but keep exhaustive when)
old = """                NoteType.READY -> notes.ready.orEmpty()
                NoteType.HANDOVER -> notes.handover.orEmpty()
                NoteType.AUGER, NoteType.DTH, NoteType.DIST, NoteType.ALIGNMENT -> \"\""""
new = """                NoteType.READY -> notes.ready.orEmpty()
                NoteType.HANDOVER -> notes.handover.orEmpty()
                NoteType.AUGER, NoteType.DTH, NoteType.DIST, NoteType.ALIGNMENT -> \"\""""
assert old in s

# alignment direction caption without site direction statement
old = """            Text(
              text = "اتجاه تحريك الألاينمنت (${linePrefix}1 ${siteDirections.line1LabelAr()} ↑ · ${linePrefix}${PilingConstants.LINES} ${siteDirections.lineEndLabelAr()} ↓):",
              style = MaterialTheme.typography.bodySmall,
              color = ext.mutedText,
              modifier = Modifier.padding(bottom = 8.dp),
            )"""
new = """            Text(
              text = "اتجاه تحريك الألاينمنت:",
              style = MaterialTheme.typography.bodySmall,
              color = ext.mutedText,
              modifier = Modifier.padding(bottom = 8.dp),
            )"""
assert old in s
s = s.replace(old, new)

open(p, 'w', encoding='utf-8').write(s)
print('editor patched')
