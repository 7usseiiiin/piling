p = 'app/src/main/java/com/example/ui/components/PointEditorTabsAndSelector.kt'
s = open(p, encoding='utf-8').read()

old = """  modifier: Modifier = Modifier,
  siteDirections: SiteDirections = SiteDirections(),
  implicitHandoverCols: Set<Int> = emptySet(),
) {"""
new = """  modifier: Modifier = Modifier,
  siteDirections: SiteDirections = SiteDirections(),
  centerCol: Int = PilingConstants.MID,
  implicitHandoverCols: Set<Int> = emptySet(),
) {"""
assert old in s
s = s.replace(old, new)

old = """        Text(
          text = "بايلات $linePrefix$line" + (if (isExterior) " (Exterior)" else "") + " · التبديل يحفظ تلقائيًا",
          style = MaterialTheme.typography.labelMedium,
          color = ext.mutedText,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text = "← P1 ${siteDirections.pile1LabelAr()} · P$colsCount ${siteDirections.pileEndLabelAr()} →",
          style = MaterialTheme.typography.labelSmall,
          color = ext.mutedText,
        )"""
new = """        Text(
          text = "بايلات $linePrefix$line" + (if (isExterior) " (Exterior)" else ""),
          style = MaterialTheme.typography.labelMedium,
          color = ext.mutedText,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text =
            if (centerCol > 0) "السنتر P$centerCol"
            else "بدون سنتر",
          style = MaterialTheme.typography.labelSmall,
          color = ext.mutedText,
        )"""
assert old in s
s = s.replace(old, new)

old = """                  val isCenter = PilingConstants.isCenterPile(line, col)"""
new = """                  val isCenter = centerCol > 0 && col == centerCol"""
assert old in s
s = s.replace(old, new)

open(p, 'w', encoding='utf-8').write(s)
print('tabs patched')
