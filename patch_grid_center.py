import io

def patch(path, edits):
    src = io.open(path, encoding="utf-8").read()
    for old, new, cnt, label in edits:
        n = src.count(old)
        assert n == cnt, "%s: found %d expected %d (%s)" % (path, n, cnt, label)
        src = src.replace(old, new) if cnt != 1 else src.replace(old, new, 1)
    io.open(path, "w", encoding="utf-8", newline="\n").write(src)
    print("patched", path)

G = "app/src/main/java/com/example/ui/components/PilingGridBoard.kt"
patch(G, [
("""  siteDirections: SiteDirections = SiteDirections(),
  centerCol: Int = PilingConstants.MID,
  slopeArrowFlip: Boolean = false,""",
"""  siteDirections: SiteDirections = SiteDirections(),
  centerForLine: (Int) -> Int = { PilingConstants.centerColForLine(it) },
  slopeArrowFlip: Boolean = false,""", 1, "grid sig"),

("""      GridPileAxisHeader(
        linePrefix = linePrefix,
        siteDirections = siteDirections,
        p6Color = p6Color,
        centerCol = centerCol,
      )""",
"""      GridPileAxisHeader(
        linePrefix = linePrefix,
        siteDirections = siteDirections,
        p6Color = p6Color,
      )""", 1, "axis header call"),

("""      val lineCols = PilingConstants.colsForLine(line)
      val isFive = line % 5 == 0""",
"""      val lineCols = PilingConstants.colsForLine(line)
      val lineCenter = centerForLine(line)
      val isFive = line % 5 == 0""", 1, "lineCenter"),

("""        PilingMath.hasCenterBracketDistances(line, rowCells, centerCol = centerCol)""",
"""        PilingMath.hasCenterBracketDistances(line, rowCells, centerCol = lineCenter)""", 1, "bracket"),

("""                "Exterior · ${linePrefix}1–${linePrefix}3 · 12 بايل" +
                  if (centerCol > 0) " · السنتر P$centerCol" else "",""",
"""                "Exterior · ${linePrefix}1–${linePrefix}3 · 12 بايل" +
                  if (centerForLine(1) > 0) " · السنتر P${centerForLine(1)}" else "",""", 1, "ext strip"),

("""                "باقي الصفوف · ${linePrefix}4–${linePrefix}${PilingConstants.LINES} · 11 بايل" +
                  if (centerCol > 0) " · السنتر P$centerCol" else "",""",
"""                "باقي الصفوف · ${linePrefix}4–${linePrefix}${PilingConstants.LINES} · 11 بايل" +
                  if (centerForLine(PilingConstants.EXTERIOR_LINES_MAX + 1) > 0)
                    " · السنتر P${centerForLine(PilingConstants.EXTERIOR_LINES_MAX + 1)}"
                  else "",""", 1, "std strip"),

("""                      lineHasBracketDistances = hasBracketDistances,
                      centerCol = centerCol,
                    )""",
"""                      lineHasBracketDistances = hasBracketDistances,
                      centerCol = lineCenter,
                    )""", 1, "implicit"),

("""                  val isCenter = centerCol > 0 && col == centerCol""",
"""                  val isCenter = lineCenter > 0 && col == lineCenter""", 1, "isCenter"),

("""private fun GridPileAxisHeader(
  linePrefix: String,
  siteDirections: SiteDirections,
  p6Color: Color,
  centerCol: Int,
) {""",
"""private fun GridPileAxisHeader(
  linePrefix: String,
  siteDirections: SiteDirections,
  p6Color: Color,
) {""", 1, "axis header sig"),
])
