import io

P = "app/src/main/java/com/example/ui/PilingApp.kt"
src = io.open(P, encoding="utf-8").read()

def rep(old, new, cnt=1, label=""):
    global src
    n = src.count(old)
    assert n == cnt, "%s: found %d expected %d" % (label or old[:50], n, cnt)
    src = src.replace(old, new) if cnt != 1 else src.replace(old, new, 1)

rep("""                onOpenAppearance = { activeSheet = ActiveSheet.AppearanceSettings },
                onOpenMenu = { activeSheet = ActiveSheet.Menu },""",
"""                onOpenAppearance = { activeSheet = ActiveSheet.AppearanceSettings },
                centerByRow = uiState.settings.centerByRow,
                hiddenNoteKeys = uiState.settings.hiddenReportNoteKeys,
                hiddenCustomIds = uiState.settings.hiddenReportCustomIds,
                onOpenReportContent = { activeSheet = ActiveSheet.ReportContent },
                onOpenMenu = { activeSheet = ActiveSheet.Menu },""", 1, "screen call")

rep("""          onOpenAppearance = { activeSheet = ActiveSheet.AppearanceSettings },
          onRefreshPreview = viewModel::refreshReportPreview,""",
"""          onOpenAppearance = { activeSheet = ActiveSheet.AppearanceSettings },
          centerByRow = uiState.settings.centerByRow,
          hiddenNoteKeys = uiState.settings.hiddenReportNoteKeys,
          hiddenCustomIds = uiState.settings.hiddenReportCustomIds,
          onOpenReportContent = { activeSheet = ActiveSheet.ReportContent },
          onRefreshPreview = viewModel::refreshReportPreview,""", 1, "sheet call")

io.open(P, "w", encoding="utf-8", newline="\n").write(src)
print("app reports wiring patched")
