import io

P = "app/src/main/java/com/example/ui/components/DashboardScreen.kt"
src = io.open(P, encoding="utf-8").read()

def rep(old, new, cnt=1, label=""):
    global src
    n = src.count(old)
    assert n == cnt, "%s: found %d expected %d" % (label or old[:50], n, cnt)
    src = src.replace(old, new) if cnt != 1 else src.replace(old, new, 1)

rep("""import com.example.ui.theme.LocalPilingColors""",
"""import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors""", 1, "import strings")

rep("""  val ext = LocalPilingColors.current
  var showBlockPicker by remember { mutableStateOf(false) }""",
"""  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  var showBlockPicker by remember { mutableStateOf(false) }""", 1, "strings local")

rep("""            text = appearance.dashboardTitle.ifBlank { "لوحة التحكم" },""",
"""            text = appearance.dashboardTitle.ifBlank { strings.dashboardTitle },""", 1, "title")

rep("""            text = "الملاحظات",""",
"""            text = strings.notesTitle,""", 1, "notes title")

rep("""  val totalPiles = PilingConstants.TOTAL_PILES_PER_BLOCK
  val progress =""",
"""  val strings = LocalAppStrings.current
  val totalPiles = PilingConstants.TOTAL_PILES_PER_BLOCK
  val progress =""", 1, "hero strings")

rep("""          Text(
            text = "البايلات الجاهزة للتسليم",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
          )
          Text(
            text = "${metrics.handoverPilesCount} من $totalPiles بايل · $pct%",""",
"""          Text(
            text = strings.heroReadyTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
          )
          Text(
            text = "${metrics.handoverPilesCount} ${strings.ofTotal} $totalPiles ${strings.pileUnit} · $pct%",""", 1, "hero labels")

rep("""  val ext = LocalPilingColors.current
  val rowSummaries =""",
"""  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  val rowSummaries =""", 1, "rows strings")

rep("""        text = "تقدم الصفوف · $activeBlock",""",
"""        text = "${strings.rowsProgress} · $activeBlock",""", 1, "rows title")

rep("""  val ext = LocalPilingColors.current
  val totalPiles = PilingConstants.TOTAL_PILES_PER_ROW""",
"""  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  val totalPiles = PilingConstants.TOTAL_PILES_PER_ROW""", 1, "row card strings")

rep("""            text = "$pct% جاهز",""",
"""            text = "$pct% ${strings.readySuffix}",""", 1, "row pct")

io.open(P, "w", encoding="utf-8", newline="\n").write(src)
print("dashboard strings patched")
