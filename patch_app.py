import io

P = "app/src/main/java/com/example/ui/PilingApp.kt"
src = io.open(P, encoding="utf-8").read()

def rep(old, new, cnt=1, label=""):
    global src
    n = src.count(old)
    assert n == cnt, "%s: found %d expected %d" % (label or old[:50], n, cnt)
    src = src.replace(old, new) if cnt != 1 else src.replace(old, new, 1)

# imports
rep("""import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn""",
"""import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn""", 1, "layout imports")

rep("""import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon""",
"""import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon""", 1, "progress import")

rep("""import com.example.ui.components.AppearanceSettingsSheet
import com.example.ui.components.CustomCommentsManagerSheet""",
"""import com.example.ui.components.AppearanceSettingsSheet
import com.example.ui.components.BrandEmblem
import com.example.ui.components.CenterSettingsSheet
import com.example.ui.components.CustomCommentsManagerSheet
import com.example.ui.components.DistanceSettingsSheet
import com.example.ui.components.ReportContentSheet""", 1, "sheet imports")

rep("""import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.PilingNotesTheme""",
"""import com.example.ui.theme.DeepSlateDark
import com.example.ui.theme.LightBg
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.PilingNotesTheme""", 1, "theme imports")

# ActiveSheet additions
rep("""  data object AppearanceSettings : ActiveSheet""",
"""  data object AppearanceSettings : ActiveSheet
  data object CenterSettings : ActiveSheet
  data object DistanceSettings : ActiveSheet
  data object ReportContent : ActiveSheet""", 1, "active sheets")

# splash state
rep("""  var lastToastIsError by remember { mutableStateOf(false) }
  val gridListState = rememberLazyListState()""",
"""  var lastToastIsError by remember { mutableStateOf(false) }
  var showSplash by remember { mutableStateOf(true) }
  val gridListState = rememberLazyListState()

  LaunchedEffect(Unit) {
    delay(1100)
    showSplash = false
  }""", 1, "splash state")

# theme call
rep("""  PilingNotesTheme(
    themeMode = uiState.settings.themeMode,
    fieldMode = uiState.settings.fieldMode,
  ) {
    Scaffold(""",
"""  PilingNotesTheme(
    themeMode = uiState.settings.themeMode,
    fieldMode = uiState.settings.fieldMode,
    language = uiState.settings.language,
  ) {
    if (showSplash) {
      SplashScreen()
      return@PilingNotesTheme
    }
    if (!uiState.isSettingsLoaded) {
      LoadingScreen("جارٍ تحميل البيانات…")
      return@PilingNotesTheme
    }
    Scaffold(""", 1, "theme/splash")

# dashboard call: remove siteDirections
rep("""                linePrefix = uiState.settings.linePrefix,
                siteDirections = uiState.settings.siteDirections,
                appearance = uiState.settings.reportAppearance,
                customCommentTypes = uiState.settings.customCommentTypes,
                noteTypeTitles = uiState.settings.noteTypeTitles,
                blockCommentCounts = uiState.blockCommentCounts,
                metrics = uiState.dashboardMetrics,""",
"""                linePrefix = uiState.settings.linePrefix,
                appearance = uiState.settings.reportAppearance,
                customCommentTypes = uiState.settings.customCommentTypes,
                noteTypeTitles = uiState.settings.noteTypeTitles,
                blockCommentCounts = uiState.blockCommentCounts,
                metrics = uiState.dashboardMetrics,""", 1, "dashboard call")

# header call: center + callback
rep("""                  siteDirections = uiState.settings.siteDirections,
                  appearance = uiState.settings.reportAppearance,
                  rowCounts = uiState.rowCommentCounts,""",
"""                  siteDirections = uiState.settings.siteDirections,
                  centerCol = uiState.settings.centerColFor(uiState.settings.lastEditedLine.takeIf { it in 1..PilingConstants.LINES } ?: 4),
                  appearance = uiState.settings.reportAppearance,
                  rowCounts = uiState.rowCommentCounts,""", 1, "header call center")

rep("""                  onOpenSiteDirections = { activeSheet = ActiveSheet.SiteDirectionsSheet },
                  onOpenFilter = { activeSheet = ActiveSheet.Filter },""",
"""                  onOpenSiteDirections = { activeSheet = ActiveSheet.SiteDirectionsSheet },
                  onOpenCenterSettings = { activeSheet = ActiveSheet.CenterSettings },
                  onOpenFilter = { activeSheet = ActiveSheet.Filter },""", 1, "header center cb")

# grid call: center + flip
rep("""                    linePrefix = uiState.settings.linePrefix,
                    siteDirections = uiState.settings.siteDirections,
                    p6ColorHex = uiState.settings.reportAppearance.p6ColorHex,""",
"""                    linePrefix = uiState.settings.linePrefix,
                    siteDirections = uiState.settings.siteDirections,
                    centerCol = uiState.settings.centerColFor(
                      uiState.settings.lastEditedLine.takeIf { it in 1..PilingConstants.LINES } ?: 4
                    ),
                    slopeArrowFlip = uiState.settings.slopeArrowFlip,
                    p6ColorHex = uiState.settings.reportAppearance.p6ColorHex,""", 1, "grid call")

# editor call: params
rep("""          linePrefix = uiState.settings.linePrefix,
          siteDirections = uiState.settings.siteDirections,
          customCommentTypes = uiState.settings.customCommentTypes,
          noteTypeTitles = uiState.settings.noteTypeTitles,
          initialNotes = if (coord != null) uiState.currentRowCells[coord] ?: PileNotes() else PileNotes(),
          initialCenterActual =
            if (coord != null && PilingConstants.isCenterPile(coord.line, coord.col)) {
              uiState.currentRowActualSlopes[coord.line]
            } else null,""",
"""          linePrefix = uiState.settings.linePrefix,
          siteDirections = uiState.settings.siteDirections,
          centerCol = if (coord != null) uiState.settings.centerColFor(coord.line) else PilingConstants.MID,
          slopeArrowFlip = uiState.settings.slopeArrowFlip,
          hiddenReportNoteKeys = uiState.settings.hiddenReportNoteKeys,
          hiddenReportCustomIds = uiState.settings.hiddenReportCustomIds,
          customCommentTypes = uiState.settings.customCommentTypes,
          noteTypeTitles = uiState.settings.noteTypeTitles,
          initialNotes = if (coord != null) uiState.currentRowCells[coord] ?: PileNotes() else PileNotes(),
          initialCenterActual =
            if (coord != null && uiState.settings.isCenterPile(coord.line, coord.col)) {
              uiState.currentRowActualSlopes[coord.line]
            } else null,""", 1, "editor call params")

# editor onNavigateLine after onOpenLimitsFromDistances block
rep("""          onOpenLimitsFromDistances = { line, pt, tab ->
            activeSheet =
              ActiveSheet.DistanceLimits(
                returnToLine = line,
                initialExterior = PilingConstants.isExteriorLine(line),
                returnToPointCoord = pt,
                returnToPointTab = tab,
              )
          },
        )""",
"""          onOpenLimitsFromDistances = { line, pt, tab ->
            activeSheet =
              ActiveSheet.DistanceLimits(
                returnToLine = line,
                initialExterior = PilingConstants.isExteriorLine(line),
                returnToPointCoord = pt,
                returnToPointTab = tab,
              )
          },
          onNavigateLine = { delta ->
            if (coord != null) {
              val nextLine = (coord.line + delta).coerceIn(1, PilingConstants.LINES)
              val nextCol = coord.col.coerceAtMost(PilingConstants.colsForLine(nextLine))
              activeSheet =
                ActiveSheet.PointEditor(
                  coord = PointCoord(nextLine, nextCol),
                  isBulk = false,
                  initialTab = sheet.initialTab,
                )
            }
          },
        )""", 1, "editor navigate")

# menu call additions
rep("""          onOpenAppearance = { activeSheet = ActiveSheet.AppearanceSettings },
          onOpenLineDistances = { activeSheet = ActiveSheet.LineDistances(1) },
          onOpenLimits = { activeSheet = ActiveSheet.DistanceLimits(initialExterior = false) },
          onOpenExteriorLimits = { activeSheet = ActiveSheet.DistanceLimits(initialExterior = true) },
          onExportBackupToPhone = { viewModel.exportBackupToPhone(null) },""",
"""          onOpenAppearance = { activeSheet = ActiveSheet.AppearanceSettings },
          language = uiState.settings.language,
          onSetLanguage = viewModel::setLanguage,
          onOpenCenterSettings = { activeSheet = ActiveSheet.CenterSettings },
          onOpenDistanceSettings = { activeSheet = ActiveSheet.DistanceSettings },
          onOpenReportContent = { activeSheet = ActiveSheet.ReportContent },
          onOpenLineDistances = { activeSheet = ActiveSheet.LineDistances(1) },
          onOpenLimits = { activeSheet = ActiveSheet.DistanceLimits(initialExterior = false) },
          onOpenExteriorLimits = { activeSheet = ActiveSheet.DistanceLimits(initialExterior = true) },
          onExportBackupToPhone = { viewModel.exportBackupToPhone(null) },""", 1, "menu call")

# new sheet cases before ActiveSheet.None
rep("""      ActiveSheet.None -> Unit
    }""",
"""      is ActiveSheet.CenterSettings -> {
        CenterSettingsSheet(
          centerByRow = uiState.settings.centerByRow,
          onSelectCenter = { row, col -> viewModel.setCenterColForRow(row, col) },
          onDismiss = { activeSheet = ActiveSheet.None },
        )
      }

      is ActiveSheet.DistanceSettings -> {
        DistanceSettingsSheet(
          autoAdjustOnSave = uiState.settings.autoAdjustOnSave,
          autoMoveComments = uiState.settings.autoMoveComments,
          onToggleAutoAdjust = viewModel::setAutoAdjustOnSave,
          onToggleAutoMove = viewModel::setAutoMoveComments,
          onOpenLimits = { activeSheet = ActiveSheet.DistanceLimits(initialExterior = false) },
          onOpenExteriorLimits = { activeSheet = ActiveSheet.DistanceLimits(initialExterior = true) },
          onDismiss = { activeSheet = ActiveSheet.None },
        )
      }

      is ActiveSheet.ReportContent -> {
        ReportContentSheet(
          noteTypeTitles = uiState.settings.noteTypeTitles,
          hiddenNoteKeys = uiState.settings.hiddenReportNoteKeys,
          hiddenCustomIds = uiState.settings.hiddenReportCustomIds,
          customCommentTypes = uiState.settings.customCommentTypes,
          onToggleNote = viewModel::setReportNoteIncluded,
          onToggleCustom = viewModel::setReportCustomIncluded,
          onDismiss = { activeSheet = ActiveSheet.None },
        )
      }

      ActiveSheet.None -> Unit
    }""", 1, "sheet cases")

# export loading overlay inside content Box after when(activeTab)
rep("""            }
          }
        }
      }
    }

    // Active Bottom Sheets""",
"""            }
          }

          if (isBusyExport) {
            Box(
              modifier =
                Modifier.fillMaxSize()
                  .background(Color.Black.copy(alpha = 0.28f))
                  .testTag("export_loading_overlay"),
              contentAlignment = Alignment.Center,
            ) {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                ) {
                  CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                  Text("جارٍ إنشاء التقرير…", style = MaterialTheme.typography.labelLarge)
                }
              }
            }
          }
        }
      }
    }

    // Active Bottom Sheets""", 1, "export overlay")

# bottom nav labels via strings
rep("""    AppTab.entries.forEach { tab ->
      val selected = tab == activeTab
      NavigationBarItem(""",
"""    val strings = LocalAppStrings.current
    AppTab.entries.forEach { tab ->
      val selected = tab == activeTab
      val tabLabel =
        when (tab) {
          AppTab.DASHBOARD -> strings.navDashboard
          AppTab.ROW -> strings.navRow
          AppTab.REPORTS -> strings.navReports
        }
      NavigationBarItem(""", 1, "nav labels")

rep("""              Icon(imageVector = iconVector, contentDescription = tab.label)""",
"""              Icon(imageVector = iconVector, contentDescription = tabLabel)""", 1, "nav icon desc badged")

rep("""          } else {
            Icon(imageVector = iconVector, contentDescription = tab.label)
          }""",
"""          } else {
            Icon(imageVector = iconVector, contentDescription = tabLabel)
          }""", 1, "nav icon desc")

rep("""          Text(
            text = tab.label,
            style = MaterialTheme.typography.labelMedium,""",
"""          Text(
            text = tabLabel,
            style = MaterialTheme.typography.labelMedium,""", 1, "nav text")

# splash + loading composables at end
rep("""private fun copyToClipboard(context: Context, text: String) {""",
"""@Composable
private fun SplashScreen() {
  val ext = LocalPilingColors.current
  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(if (ext.isDark) DeepSlateDark else LightBg)
        .testTag("splash_screen"),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      BrandEmblem(modifier = Modifier.size(104.dp))
      Spacer(Modifier.height(18.dp))
      Text(
        "ملاحظات الحفر",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.ExtraBold,
      )
      Text(
        "Mechanical pilling self 4",
        style = MaterialTheme.typography.labelMedium,
        color = ext.mutedText,
      )
      Spacer(Modifier.height(26.dp))
      CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp, color = AccentTeal)
    }
  }
}

@Composable
private fun LoadingScreen(message: String) {
  val ext = LocalPilingColors.current
  Box(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.Center,
  ) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      CircularProgressIndicator(modifier = Modifier.size(34.dp), strokeWidth = 3.dp, color = AccentTeal)
      Spacer(Modifier.height(14.dp))
      Text(message, style = MaterialTheme.typography.labelLarge, color = ext.mutedText)
    }
  }
}

private fun copyToClipboard(context: Context, text: String) {""", 1, "splash composables")

io.open(P, "w", encoding="utf-8", newline="\n").write(src)
print("app patched")
