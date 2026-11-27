import io

def patch(path, edits):
    src = io.open(path, encoding="utf-8").read()
    for old, new, cnt, label in edits:
        n = src.count(old)
        assert n == cnt, "%s: found %d expected %d (%s)" % (path, n, cnt, label)
        src = src.replace(old, new) if cnt != 1 else src.replace(old, new, 1)
    io.open(path, "w", encoding="utf-8", newline="\n").write(src)
    print("patched", path)

# ---- constants ----
patch("app/src/main/java/com/example/domain/model/PilingModels.kt", [
(
"""  const val BLOCKS = 143
  const val DEFAULT_LINE_PREFIX = "C"
""",
"""  const val BLOCKS = 143
  const val DEFAULT_LINE_PREFIX = "C"
  const val TOTAL_PILES_PER_ROW =
    EXTERIOR_LINES_MAX * EXTERIOR_COLS + (LINES - EXTERIOR_LINES_MAX) * COLS
  const val TOTAL_PILES_PER_BLOCK = ROWS * TOTAL_PILES_PER_ROW
""", 1, "totals"),
])

# ---- dashboard ----
D = "app/src/main/java/com/example/ui/components/DashboardScreen.kt"
patch(D, [
# remove siteDirections param
("""  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  siteDirections: SiteDirections = SiteDirections(),
  appearance: ReportAppearanceConfig = ReportAppearanceConfig(),
  customCommentTypes: List<CustomCommentType> = emptyList(),
  noteTypeTitles: Map<String, String> = emptyMap(),
  blockCommentCounts: Map<String, Int>,""",
"""  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  appearance: ReportAppearanceConfig = ReportAppearanceConfig(),
  customCommentTypes: List<CustomCommentType> = emptyList(),
  noteTypeTitles: Map<String, String> = emptyMap(),
  blockCommentCounts: Map<String, Int>,""", 1, "dashboard signature"),

# drop direction banner + split cards block
("""      // 1.5 Site Directions Executive Strip
      SiteDirectionsQuickBanner(
        siteDirections = siteDirections,
        linePrefix = linePrefix,
        onClick = onOpenSiteDirections,
      )

      // 2. Piles Status Split: Ready for Handover vs Incomplete
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        PileStatusCard(
          title = "البايلات الجاهزة للتسليم",
          count = metrics.handoverPilesCount,
          subtitle =
            if (metrics.readyLinesPilesCount > 0) {
              "${metrics.readyLinesPilesCount} ضمن صفوف مكتملة المسافة"
            } else {
              "بايلات مسجلة جاهز للتسليم"
            },
          accentColor = StatusOkGreen,
          icon = Icons.Default.CheckCircle,
          onClick = { onFilterCommentClick(NoteType.HANDOVER) },
          modifier = Modifier.weight(1f).testTag("dashboard_handover_piles_card"),
        )

        PileStatusCard(
          title = "البايلات غير المكتملة",
          count = metrics.incompletePilesCount,
          subtitle = "بدأت العمل بدون تسليم نهائي",
          accentColor = DthOrange,
          icon = Icons.Default.PendingActions,
          onClick = null,
          modifier = Modifier.weight(1f).testTag("dashboard_incomplete_piles_card"),
        )
      }

      HorizontalDivider(
        color = ext.lineBorder.copy(alpha = 0.7f),
        thickness = 1.dp,
        modifier = Modifier.padding(vertical = 2.dp),
      )

      // 2.5 Separated ROW Cards Section (Row 1 / Row 2 / Row 3)""",
"""      // Separated ROW Cards Section (Row 1 / Row 2 / Row 3)""", 1, "banner+split"),

# note cards exclude handover
("""        val rows = NoteType.entries.chunked(2)""",
"""        val rows = NoteType.selectable.chunked(2)""", 1, "note cards"),

# note cards section title trim
("""          Text(
            text = "بطاقات الملاحظات والكومنتات",
            style = MaterialTheme.typography.titleSmall,""",
"""          Text(
            text = "الملاحظات",
            style = MaterialTheme.typography.titleSmall,""", 1, "cards title"),

# hero progress
("""  val totalPossibleLines = PilingConstants.ROWS * PilingConstants.LINES
  val denominator =
    if (metrics.startedLinesCount > 0) metrics.startedLinesCount else totalPossibleLines
  val progress =
    (metrics.readyLinesCount.toFloat() / denominator.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
  val pct = (progress * 100f).toInt()""",
"""  val totalPiles = PilingConstants.TOTAL_PILES_PER_BLOCK
  val progress =
    (metrics.handoverPilesCount.toFloat() / totalPiles.toFloat()).coerceIn(0f, 1f)
  val pct = (progress * 100f).toInt()""", 1, "hero progress"),

# ring number
("""          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = "${metrics.readyLinesCount}",""",
"""          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = "${metrics.handoverPilesCount}",""", 1, "ring value"),

# hero title + subtitle
("""          Text(
            text = "الصفوف الجاهزة للتسليم: ${metrics.readyLinesCount}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
          )
          Text(
            text = "جاهز عند تسليم كل البايلات (P1–P12 Exterior و P1–P11) وتسجيل المسافات",
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.76f),
            lineHeight = 15.sp,
          )""",
"""          Text(
            text = "البايلات الجاهزة للتسليم",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
          )
          Text(
            text = "${metrics.handoverPilesCount} من $totalPiles بايل · $pct%",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF4ADE80),
          )""", 1, "hero title"),

# remove hero row pills
("""      Spacer(Modifier.height(10.dp))

      // Row 1 / Row 2 / Row 3 ready lines compact pills
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        for (r in 1..PilingConstants.ROWS) {
          val readyInRow = metrics.readyLinesByRow.getOrElse(r) { 0 }
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .padding(vertical = 5.dp, horizontal = 6.dp),
          ) {
            Text(
              text = "Row $r: $readyInRow/${PilingConstants.LINES}",
              style = MaterialTheme.typography.labelSmall,
              fontSize = 10.sp,
              color =
                if (readyInRow > 0) Color(0xFF4ADE80)
                else Color.White.copy(alpha = 0.78f),
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }

      Spacer(Modifier.height(10.dp))

""",
"""      Spacer(Modifier.height(12.dp))

""", 1, "hero pills"),

# rows section header trim
("""      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "تقدم صفوف البلوك (R1 · R2 · R3)",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.ExtraBold,
        )
        Text(
          text = "$activeBlock · قسم مستقل لكل ROW — اضغط لفتح الشبكة",
          style = MaterialTheme.typography.labelSmall,
          color = ext.mutedText,
        )
      }""",
"""      Text(
        text = "تقدم الصفوف · $activeBlock",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.ExtraBold,
      )""", 1, "rows header"),

# row card progress by handover piles
("""  val progress = (summary.readyLinesCount.toFloat() / PilingConstants.LINES.toFloat()).coerceIn(0f, 1f)
  val pct = (progress * 100f).toInt()
  val hasAnyActivity = summary.startedLinesCount > 0 || summary.commentedPilesCount > 0 || summary.recordedDistancesCount > 0""",
"""  val totalPiles = PilingConstants.TOTAL_PILES_PER_ROW
  val progress =
    (summary.handoverPilesCount.toFloat() / totalPiles.toFloat()).coerceIn(0f, 1f)
  val pct = (progress * 100f).toInt()""", 1, "row progress"),

# row card identity subtitle
("""          Text(
            text =
              if (hasAnyActivity) {
                "${linePrefix}1–${linePrefix}${PilingConstants.LINES} · خطوط عاملة: ${summary.startedLinesCount}/${PilingConstants.LINES} · Exterior: ${summary.exteriorReadyCount}/${PilingConstants.EXTERIOR_LINES_MAX}"
              } else {
                "${linePrefix}1–${linePrefix}${PilingConstants.LINES} · جاهز للبدء (${PilingConstants.EXTERIOR_LINES_MAX} Ext + ${PilingConstants.LINES - PilingConstants.EXTERIOR_LINES_MAX} قياسي)"
              },
            style = MaterialTheme.typography.labelSmall,
            color = ext.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )""",
"""          Text(
            text = "${linePrefix}1–${linePrefix}${PilingConstants.LINES}",
            style = MaterialTheme.typography.labelSmall,
            color = ext.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )""", 1, "row subtitle"),

# row card right count
("""        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = "${summary.readyLinesCount}/${PilingConstants.LINES}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = if (summary.readyLinesCount > 0) StatusOkGreen else accent,
          )
          Text(
            text = "$pct% جاهز",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = ext.mutedText,
          )
        }""",
"""        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = "${summary.handoverPilesCount}/$totalPiles",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = if (summary.handoverPilesCount > 0) StatusOkGreen else accent,
          )
          Text(
            text = "$pct% جاهز",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = ext.mutedText,
          )
        }""", 1, "row right count"),

# progress bar color condition
("""                .background(if (summary.readyLinesCount == PilingConstants.LINES) StatusOkGreen else accent),""",
"""                .background(if (summary.handoverPilesCount == totalPiles) StatusOkGreen else accent),""", 1, "bar color"),

# remove SiteDirectionsQuickBanner function entirely
("""@Composable
private fun SiteDirectionsQuickBanner(
  siteDirections: SiteDirections,
  linePrefix: String,
  onClick: () -> Unit,
) {
  val ext = LocalPilingColors.current
  val accent = Color(0xFF0284C7)
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, accent.copy(alpha = 0.42f)),
    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("dashboard_site_directions_button"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(alpha = if (ext.isDark) 0.22f else 0.12f)),
      ) {
        Icon(
          imageVector = Icons.Default.Explore,
          contentDescription = "تحديد اتجاهات الموقع",
          tint = accent,
          modifier = Modifier.size(18.dp),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "اتجاهات الموقع المعتمدة",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.ExtraBold,
        )
        Text(
          text = siteDirections.fullSummaryAr(linePrefix),
          style = MaterialTheme.typography.labelSmall,
          color = ext.mutedText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.clip(CircleShape)
            .background(accent.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
      ) {
        Text(
          text = "تحديد",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.ExtraBold,
          color = accent,
        )
      }
    }
  }
}

""", "", 1, "banner fn"),

# drop unused imports
("""import com.example.domain.model.SiteDirections
""", "", 1, "import SiteDirections"),
])
