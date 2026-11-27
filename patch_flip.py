import io

def patch(path, edits):
    src = io.open(path, encoding="utf-8").read()
    for old, new, cnt, label in edits:
        n = src.count(old)
        assert n == cnt, "%s: found %d expected %d (%s)" % (path, n, cnt, label)
        src = src.replace(old, new) if cnt != 1 else src.replace(old, new, 1)
    io.open(path, "w", encoding="utf-8", newline="\n").write(src)
    print("patched", path)

M = "app/src/main/java/com/example/ui/components/MenuAndStorageSheets.kt"
patch(M, [
("""  onOpenReportContent: () -> Unit = {},
  onOpenLineDistances: () -> Unit,""",
"""  onOpenReportContent: () -> Unit = {},
  slopeArrowFlip: Boolean = false,
  onToggleSlopeArrowFlip: () -> Unit = {},
  onOpenLineDistances: () -> Unit,""", 1, "menu sig flip"),

("""      MenuItemRow(
        icon = Icons.Default.WbSunny,
        title = "الوضع الميداني",
        subtitle =""",
"""      MenuItemRow(
        icon = Icons.Default.SwapHoriz,
        title = if (slopeArrowFlip) "اتجاه سهم الميل: معكوس" else "اتجاه سهم الميل: افتراضي",
        subtitle = "اضغط لتبديل اتجاه الأسهم في عمود الميل",
        onClick = onToggleSlopeArrowFlip,
        modifier = Modifier.testTag("menu_slope_flip"),
      )
      MenuItemRow(
        icon = Icons.Default.WbSunny,
        title = "الوضع الميداني",
        subtitle =""", 1, "menu flip entry"),

("""import androidx.compose.material.icons.filled.Straighten""",
"""import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.SwapHoriz""", 1, "swap icon"),
])

A = "app/src/main/java/com/example/ui/PilingApp.kt"
patch(A, [
("""          onOpenReportContent = { activeSheet = ActiveSheet.ReportContent },
          onOpenLineDistances = { activeSheet = ActiveSheet.LineDistances(1) },""",
"""          onOpenReportContent = { activeSheet = ActiveSheet.ReportContent },
          slopeArrowFlip = uiState.settings.slopeArrowFlip,
          onToggleSlopeArrowFlip = viewModel::toggleSlopeArrowFlip,
          onOpenLineDistances = { activeSheet = ActiveSheet.LineDistances(1) },""", 1, "app flip"),
])
