p = 'app/src/main/java/com/example/ui/components/TopHeaderAndTabs.kt'
s = open(p, encoding='utf-8').read()

old = """  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  siteDirections: SiteDirections = SiteDirections(),
  appearance: ReportAppearanceConfig = ReportAppearanceConfig(),"""
new = """  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  siteDirections: SiteDirections = SiteDirections(),
  centerCol: Int = PilingConstants.MID,
  appearance: ReportAppearanceConfig = ReportAppearanceConfig(),"""
assert old in s
s = s.replace(old, new)

old = """  onSelectLinePrefix: (String) -> Unit = {},
  onOpenSiteDirections: () -> Unit = {},"""
new = """  onSelectLinePrefix: (String) -> Unit = {},
  onOpenSiteDirections: () -> Unit = {},
  onOpenCenterSettings: () -> Unit = {},"""
assert old in s
s = s.replace(old, new)

# remove direction chip, replace with center chip
old = """        ActionFilterChip(
          label = "الاتجاهات (${siteDirections.normalizedLine1Dir}/${siteDirections.normalizedPile1Dir})",
          selected = !siteDirections.isDefault,
          icon = Icons.Default.Explore,
          onClick = onOpenSiteDirections,
          modifier = Modifier.testTag("site_directions_button"),
        )"""
new = """        ActionFilterChip(
          label = if (centerCol > 0) "السنتر P$centerCol" else "بدون سنتر",
          selected = centerCol != PilingConstants.centerColForLine(4),
          icon = Icons.Default.MyLocation,
          onClick = onOpenCenterSettings,
          modifier = Modifier.testTag("center_settings_button"),
        )"""
assert old in s
s = s.replace(old, new)

# trim top subtitle to remove duplicate range info
old = """          Text(
            text = "$activeBlock · ${linePrefix}1–${linePrefix}${PilingConstants.LINES}",
            style = MaterialTheme.typography.labelSmall,
            color = ext.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )"""
new = """          Text(
            text = activeBlock,
            style = MaterialTheme.typography.labelSmall,
            color = ext.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )"""
assert old in s
s = s.replace(old, new)

open(p, 'w', encoding='utf-8').write(s)
print('header patched')
