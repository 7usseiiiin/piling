import io

P = "app/src/main/java/com/example/ui/components/ReportsSheet.kt"
src = io.open(P, encoding="utf-8").read()

def rep(old, new, cnt=1, label=""):
    global src
    n = src.count(old)
    assert n == cnt, "%s: found %d expected %d" % (label or old[:50], n, cnt)
    src = src.replace(old, new) if cnt != 1 else src.replace(old, new, 1)

# --- ReportsScreen signature ---
rep("""  onSelectLinePrefix: (String) -> Unit = {},
  onOpenAppearance: () -> Unit = {},
  onOpenMenu: () -> Unit,""",
"""  onSelectLinePrefix: (String) -> Unit = {},
  onOpenAppearance: () -> Unit = {},
  centerByRow: Map<Int, Int> = emptyMap(),
  hiddenNoteKeys: Set<String> = emptySet(),
  hiddenCustomIds: Set<String> = emptySet(),
  onOpenReportContent: () -> Unit = {},
  onOpenMenu: () -> Unit,""", 1, "screen sig")

# pass into ReportsContent call (inside ReportsSheet bottom-sheet wrapper)
rep("""        limitsKey = limitsKey,
        onWipeRow = onWipeRow,
        onDismiss = onDismiss,""",
"""        limitsKey = limitsKey,
        onWipeRow = onWipeRow,
        centerByRow = centerByRow,
        hiddenNoteKeys = hiddenNoteKeys,
        hiddenCustomIds = hiddenCustomIds,
        onOpenReportContent = onOpenReportContent,
        onDismiss = onDismiss,""", 1, "sheet call")

# --- ReportsContent signature ---
rep("""  limitsKey: Any? = null,
  onWipeRow: () -> Unit,
  onDismiss: () -> Unit,
) {
  val ext = LocalPilingColors.current
  var reportMode by remember { mutableStateOf(ReportMode.LIST) }""",
"""  limitsKey: Any? = null,
  onWipeRow: () -> Unit,
  centerByRow: Map<Int, Int> = emptyMap(),
  hiddenNoteKeys: Set<String> = emptySet(),
  hiddenCustomIds: Set<String> = emptySet(),
  onOpenReportContent: () -> Unit = {},
  onDismiss: () -> Unit,
) {
  val ext = LocalPilingColors.current
  var reportMode by remember { mutableStateOf(ReportMode.LIST) }""", 1, "content sig")

# remember keys + args
rep("""      blockFixedSlopesByRow,
    ) {""",
"""      blockFixedSlopesByRow,
      centerByRow,
      hiddenNoteKeys,
      hiddenCustomIds,
    ) {""", 1, "remember keys")

rep("""          noteTypeTitles = noteTypeTitles,
          siteDirections = siteDirections,
        )
      } else {""",
"""          noteTypeTitles = noteTypeTitles,
          siteDirections = siteDirections,
          centerByRow = centerByRow,
          hiddenNoteKeys = hiddenNoteKeys,
          hiddenCustomIds = hiddenCustomIds,
        )
      } else {""", 1, "scoped args")

rep("""          customCommentTypes = customCommentTypes,
          noteTypeTitles = noteTypeTitles,
          siteDirections = siteDirections,
        )
      }
    }""",
"""          customCommentTypes = customCommentTypes,
          noteTypeTitles = noteTypeTitles,
          siteDirections = siteDirections,
          centerCol = centerByRow[row],
          hiddenNoteKeys = hiddenNoteKeys,
          hiddenCustomIds = hiddenCustomIds,
        )
      }
    }""", 1, "text args")

# add report-content button after appearance button block
rep("""      modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).heightIn(min = 48.dp).testTag("customize_report_appearance_button"),""",
"""      modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).heightIn(min = 48.dp).testTag("customize_report_appearance_button"),""", 1, "appearance button anchor")

io.open(P, "w", encoding="utf-8", newline="\n").write(src)
print("reports patched")
