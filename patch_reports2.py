import io

P = "app/src/main/java/com/example/ui/components/ReportsSheet.kt"
src = io.open(P, encoding="utf-8").read()

def rep(old, new, cnt=1, label=""):
    global src
    n = src.count(old)
    assert n == cnt, "%s: found %d expected %d" % (label or old[:50], n, cnt)
    src = src.replace(old, new) if cnt != 1 else src.replace(old, new, 1)

# screen -> content call
rep("""        showCloseButton = false,
        onOpenAppearance = onOpenAppearance,
        onRefreshPreview = onRefreshPreview,""",
"""        showCloseButton = false,
        onOpenAppearance = onOpenAppearance,
        centerByRow = centerByRow,
        hiddenNoteKeys = hiddenNoteKeys,
        hiddenCustomIds = hiddenCustomIds,
        onOpenReportContent = onOpenReportContent,
        onRefreshPreview = onRefreshPreview,""", 1, "screen call")

# ReportsSheet signature
rep("""  isBusyExport: Boolean,
  isBusyPreview: Boolean = false,
  onOpenAppearance: () -> Unit = {},
  onRefreshPreview: (ReportMode) -> Unit,
  onSaveReportToRoom:""",
"""  isBusyExport: Boolean,
  isBusyPreview: Boolean = false,
  onOpenAppearance: () -> Unit = {},
  centerByRow: Map<Int, Int> = emptyMap(),
  hiddenNoteKeys: Set<String> = emptySet(),
  hiddenCustomIds: Set<String> = emptySet(),
  onOpenReportContent: () -> Unit = {},
  onRefreshPreview: (ReportMode) -> Unit,
  onSaveReportToRoom:""", 1, "sheet sig")

io.open(P, "w", encoding="utf-8", newline="\n").write(src)
print("reports wiring patched")
