import io, sys

P = "app/src/main/java/com/example/data/export/PdfReportGenerator.kt"
src = io.open(P, encoding="utf-8").read()

def rep(old, new, count=1, label=""):
    global src
    n = src.count(old)
    assert n == count, "count %d != %d (%d found) for %s" % (count, n, n, label or old[:60])
    src = src.replace(old, new) if count != 1 else src.replace(old, new, 1)

def rep_all(old, new, expect, label=""):
    global src
    n = src.count(old)
    assert n == expect, "%s: found %d, expected %d" % (label or old[:60], n, expect)
    src = src.replace(old, new)

# ---- 1. ReportScope + public params ----
rep(
"""  fun generatePdfBytes(
    mode: ReportMode,""",
"""  private data class ReportScope(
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
    mode: ReportMode,""")

rep_all(
"""    siteDirections: SiteDirections = SiteDirections(),
  ): ByteArray? {""",
"""    siteDirections: SiteDirections = SiteDirections(),
    centerByRow: Map<Int, Int> = emptyMap(),
    hiddenReportNoteKeys: Set<String> = emptySet(),
    hiddenReportCustomIds: Set<String> = emptySet(),
  ): ByteArray? {""", 2)

rep_all(
"""    val prefix = PilingMath.normalizeLinePrefix(linePrefix)
    val style = ResolvedReportStyle.from(appearance)""",
"""    val prefix = PilingMath.normalizeLinePrefix(linePrefix)
    val style = ResolvedReportStyle.from(appearance)
    val scope = ReportScope(row, centerByRow, hiddenReportNoteKeys, hiddenReportCustomIds)""", 2)

# ---- 2. call sites ----
rep_all(
"""          drawList(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, prefix, style, customCommentTypes, noteTypeTitles, siteDirections)""",
"""          drawList(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, prefix, style, customCommentTypes, noteTypeTitles, siteDirections, scope)""", 2)

rep_all(
"""          drawMatrix(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, prefix, style, customCommentTypes, noteTypeTitles, siteDirections)""",
"""          drawMatrix(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, prefix, style, customCommentTypes, noteTypeTitles, siteDirections, scope)""", 2)

rep_all(
"""          drawDistances(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, limits, exteriorLimits, prefix, style, siteDirections)""",
"""          drawDistances(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, limits, exteriorLimits, prefix, style, siteDirections, scope)""", 2)

rep_all(
"""          drawCircles(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, limits, exteriorLimits, prefix, style, customCommentTypes, noteTypeTitles, siteDirections)""",
"""          drawCircles(target, block, row, rowCells, rowActualSlopes, fixedSlopeRow, limits, exteriorLimits, prefix, style, customCommentTypes, noteTypeTitles, siteDirections, scope)""", 2)

# ---- 3. draw fn signatures ----
rep(
"""    customCommentTypes: List<CustomCommentType>,
    noteTypeTitles: Map<String, String>,
    siteDirections: SiteDirections,
  ): Boolean {
    val commentCells =""",
"""    customCommentTypes: List<CustomCommentType>,
    noteTypeTitles: Map<String, String>,
    siteDirections: SiteDirections,
    scope: ReportScope,
  ): Boolean {
    val commentCells =""", 1, "drawList sig")

rep(
"""    customCommentTypes: List<CustomCommentType>,
    noteTypeTitles: Map<String, String>,
    siteDirections: SiteDirections,
  ): Boolean {
    var minLine = 999""",
"""    customCommentTypes: List<CustomCommentType>,
    noteTypeTitles: Map<String, String>,
    siteDirections: SiteDirections,
    scope: ReportScope,
  ): Boolean {
    var minLine = 999""", 1, "drawMatrix sig")

rep(
"""    linePrefix: String,
    style: ResolvedReportStyle,
    siteDirections: SiteDirections,
  ): Boolean {
    val gaps = mutableMapOf<String, String>()""",
"""    linePrefix: String,
    style: ResolvedReportStyle,
    siteDirections: SiteDirections,
    scope: ReportScope,
  ): Boolean {
    val gaps = mutableMapOf<String, String>()""", 1, "drawDistances sig")

rep(
"""    customCommentTypes: List<CustomCommentType>,
    noteTypeTitles: Map<String, String>,
    siteDirections: SiteDirections,
  ): Boolean {
    val gaps = mutableMapOf<String, String>()""",
"""    customCommentTypes: List<CustomCommentType>,
    noteTypeTitles: Map<String, String>,
    siteDirections: SiteDirections,
    scope: ReportScope,
  ): Boolean {
    val gaps = mutableMapOf<String, String>()""", 1, "drawCircles sig")

# ---- 4. drawList filtering ----
rep(
"""    val secs =
      NoteType.entries.mapNotNull { t ->""",
"""    val secs =
      NoteType.entries.filter { scope.noteVisible(it) }.mapNotNull { t ->""")

rep(
"""    val customSecs =
      orderedCustom.mapNotNull { ct ->""",
"""    val customSecs =
      orderedCustom.filter { scope.customVisible(it.id) }.mapNotNull { ct ->""")

# clock in list + distances headers
rep_all(
"""${siteDirections.compactSummaryAr(linePrefix)}""",
"""🕐 ${PilingMath.nowTimeFormatted()}""", 4, "header meta")

# ---- 5. drawList center ----
rep(
"""        val centerCol = PilingConstants.centerColForLine(line)""",
"""        val centerCol = scope.centerFor(line)""")

rep(
"""          val centerRect = RectF(midX - 80f, y + 5f, midX - 48f, y + 23f)
          canvas.drawRoundRect(centerRect, 5f, 5f, fillPaint(style.p6))
          canvas.drawText("P$centerCol", centerRect.centerX(), y + 17.8f, paint(style.p6OnFill, 10f, bold = true, align = Paint.Align.CENTER))

          val ar = RectF(centerRect.right + 6f, y + 4.5f, centerBox.right - 5f, y + 23.5f)""",
"""          val arLeft =
            if (centerCol > 0) {
              val centerRect = RectF(midX - 80f, y + 5f, midX - 48f, y + 23f)
              canvas.drawRoundRect(centerRect, 5f, 5f, fillPaint(style.p6))
              canvas.drawText("P$centerCol", centerRect.centerX(), y + 17.8f, paint(style.p6OnFill, 10f, bold = true, align = Paint.Align.CENTER))
              centerRect.right + 6f
            } else centerBox.left + 5f

          val ar = RectF(arLeft, y + 4.5f, centerBox.right - 5f, y + 23.5f)""")

# ---- 6. matrix counts / chips / center ----
rep_all(
"""notes.activeNoteTypes().forEach { t -> counts[t] = (counts[t] ?: 0) + 1 }""",
"""notes.activeNoteTypes().filter { scope.noteVisible(it) }.forEach { t -> counts[t] = (counts[t] ?: 0) + 1 }""", 2)

rep_all(
"""notes.customNotes.keys.forEach { cid -> customCounts[cid] = (customCounts[cid] ?: 0) + 1 }""",
"""notes.customNotes.keys.filter { scope.customVisible(it) }.forEach { cid -> customCounts[cid] = (customCounts[cid] ?: 0) + 1 }""", 2)

# chips not yet tagged
rep_all(
"""        NoteType.entries
          .filter { (counts[it] ?: 0) > 0 }""",
"""        NoteType.entries
          .filter { scope.noteVisible(it) && (counts[it] ?: 0) > 0 }""", 2, "legend types")

rep_all(
"""          orderedCustom
            .filter { (customCounts[it.id] ?: 0) > 0 }""",
"""          orderedCustom
            .filter { scope.customVisible(it.id) && (customCounts[it.id] ?: 0) > 0 }""", 2, "legend customs")

rep(
"""        val rowCenter = PilingConstants.centerColForLine(l)
        val y0 = tableTop + headerH + lineIdx * rowH""",
"""        val rowCenter = scope.centerFor(l)
        val y0 = tableTop + headerH + lineIdx * rowH""", 1, "matrix center")

rep(
"""        val rowCenterLeft = pileColLeft(rowCenter)
        c.drawRect(rowCenterLeft, y0, rowCenterLeft + pileColW, y1, fillPaint(style.p6Bg))""",
"""        if (rowCenter > 0) {
          val rowCenterLeft = pileColLeft(rowCenter)
          c.drawRect(rowCenterLeft, y0, rowCenterLeft + pileColW, y1, fillPaint(style.p6Bg))
        }""", 1, "matrix center shade")

rep(
"""              notes.activeNoteTypes().map { t ->
                PilingMath.matrixTokenLabel(t, notes, siteDirections) to t.color.toArgb()
              } +
                notes.customNotes.entries.map { (cid, valStr) ->""",
"""              notes.activeNoteTypes().filter { scope.noteVisible(it) }.map { t ->
                PilingMath.matrixTokenLabel(t, notes, siteDirections) to t.color.toArgb()
              } +
                notes.customNotes.entries.filter { scope.customVisible(it.key) }.map { (cid, valStr) ->""", 1, "matrix chips")

# ---- 7. distances center ----
rep(
"""      val rowCenter = PilingConstants.centerColForLine(l)
      val lineLimits = if (isExtLine) exteriorLimits else limits""",
"""      val rowCenter = scope.centerFor(l)
      val lineLimits = if (isExtLine) exteriorLimits else limits""", 1, "distances center")

rep(
"""      if (hasAct) {
        val rcLeft = pillLeft(rowCenter)""",
"""      if (hasAct && rowCenter > 0) {
        val rcLeft = pillLeft(rowCenter)""", 1, "distances shade")

# ---- 8. circles center / bracket / active filter ----
rep(
"""        val rowCenter = PilingConstants.centerColForLine(l)

        if (((l - 1) / 5) % 2 == 1) {""",
"""        val rowCenter = scope.centerFor(l)

        if (((l - 1) / 5) % 2 == 1) {""", 1, "circles center")

rep(
"""        val rowCenterCx = layout.circleCenterX(rowCenter, hasAct)
        val trackLeft =
          if (isExtLine && hasAct) layout.actualSlotLeft - 2f
          else rowCenterCx - radius - 2.5f
        val trackRight =
          if (!isExtLine && hasAct) layout.actualSlotRight + 2f
          else rowCenterCx + radius + 2.5f
        c.drawRect(trackLeft, y, trackRight, y + rowH, fillPaint(style.p6Bg))
        c.drawLine(trackLeft, y, trackLeft, y + rowH, strokePaint(style.p6Border, 0.85f))
        c.drawLine(trackRight, y, trackRight, y + rowH, strokePaint(style.p6Border, 0.85f))""",
"""        if (rowCenter > 0) {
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
        }""", 1, "circles track")

rep(
"""        val hasBracketDists = PilingMath.hasCenterBracketDistances(l, rowCells)""",
"""        val rowCenterCol = scope.centerFor(l)
        val hasBracketDists =
          PilingMath.hasCenterBracketDistances(l, rowCells, centerCol = rowCenterCol)""", 1, "circles bracket")

rep(
"""          val notes = rowCells[PointCoord(l, col)]
          val active = notes?.activeNoteTypes().orEmpty()
          val activeColors =
            active.map { it.color.toArgb() } +
              notes?.customNotes?.keys.orEmpty().map { cid ->
                customColorMap[cid] ?: Color.parseColor("#0891B2")
              }
          val isHandover = active.contains(NoteType.HANDOVER)
          val isImplicitHandover =
            !isHandover &&
              PilingMath.isImplicitHandoverPile(l, col, rowCells, lineHasBracketDistances = hasBracketDists)""",
"""          val notes = rowCells[PointCoord(l, col)]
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
            )""", 1, "circles notes")

# isHandover branch now unreachable; drop explicit green branch
rep(
"""            isHandover -> {
              c.drawCircle(cx, cy, radius, fillPaint(NoteType.HANDOVER.color.toArgb()))
              c.drawText("✓", cx, cy + 6f, paint(Color.WHITE, 18f, bold = true, align = Paint.Align.CENTER))
            }
""", "", 1, "handover branch")

io.open(P, "w", encoding="utf-8", newline="\n").write(src)
print("pdf patched")
