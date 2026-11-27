package com.example.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.model.PileNotes
import com.example.domain.model.PilingConstants
import com.example.domain.model.PilingMath
import com.example.domain.model.PointCoord
import com.example.domain.model.ReportMode
import com.example.ui.components.AddCustomCommentDialog
import com.example.ui.components.AppearanceSettingsSheet
import com.example.ui.components.BrandEmblem
import com.example.ui.components.CenterSettingsSheet
import com.example.ui.components.CustomCommentsManagerSheet
import com.example.ui.components.DistanceSettingsSheet
import com.example.ui.components.ReportContentSheet
import com.example.ui.components.DashboardScreen
import com.example.ui.components.DistanceLimitsSheet
import com.example.ui.components.FilterSheet
import com.example.ui.components.LineDistancesSheet
import com.example.ui.components.LinePrefixPickerDialog
import com.example.ui.components.MenuSheet
import com.example.ui.components.MultiSelectStickyBar
import com.example.ui.components.PenModeStickyStrip
import com.example.ui.components.PilingGridBoard
import com.example.ui.components.PilingTopHeader
import com.example.ui.components.PointEditorSheet
import com.example.ui.components.PointEditorTab
import com.example.ui.components.ReportsScreen
import com.example.ui.components.ReportsSheet
import com.example.ui.components.SavedFilesSheet
import com.example.ui.components.SiteDirectionsSheet
import com.example.ui.theme.DeepSlateDark
import com.example.ui.theme.LightBg
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.PilingNotesTheme
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.AccentTealDark
import com.example.ui.theme.StatusBadRed
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AppTab(
  val label: String,
  val testTag: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
) {
  DASHBOARD("الرئيسية", "nav_tab_dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
  ROW("row", "nav_tab_row", Icons.Filled.GridView, Icons.Outlined.GridView),
  REPORTS("التقارير", "nav_tab_reports", Icons.Filled.Assessment, Icons.Outlined.Assessment),
}

private sealed interface ActiveSheet {
  data object None : ActiveSheet
  data class PointEditor(
    val coord: PointCoord?,
    val isBulk: Boolean,
    val initialTab: PointEditorTab = PointEditorTab.COMMENTS,
  ) : ActiveSheet
  data class LineDistances(val line: Int) : ActiveSheet
  data class DistanceLimits(
    val returnToLine: Int? = null,
    val initialExterior: Boolean = false,
    val returnToPointCoord: PointCoord? = null,
    val returnToPointTab: PointEditorTab = PointEditorTab.DISTANCES,
  ) : ActiveSheet
  data object Reports : ActiveSheet
  data object Filter : ActiveSheet
  data object Menu : ActiveSheet
  data object SavedFiles : ActiveSheet
  data object LinePrefixPicker : ActiveSheet
  data object SiteDirectionsSheet : ActiveSheet
  data object AppearanceSettings : ActiveSheet
  data object CenterSettings : ActiveSheet
  data object DistanceSettings : ActiveSheet
  data object ReportContent : ActiveSheet
  data class CustomCommentsManager(
    val returnToPointCoord: PointCoord? = null,
    val returnToPointTab: PointEditorTab = PointEditorTab.COMMENTS,
  ) : ActiveSheet
}

@Composable
fun PilingApp(viewModel: PilingViewModel = viewModel()) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val previewBitmaps by viewModel.previewBitmaps.collectAsStateWithLifecycle()
  val isBusyExport by viewModel.isBusyExport.collectAsStateWithLifecycle()
  val isBusyPreview by viewModel.isBusyPreview.collectAsStateWithLifecycle()

  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  var activeTab by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
  var activeSheet by remember { mutableStateOf<ActiveSheet>(ActiveSheet.None) }
  var showAddCustomCommentDialog by remember { mutableStateOf(false) }
  var editingCustomComment by remember { mutableStateOf<com.example.domain.model.CustomCommentType?>(null) }
  var pendingSafPdfMode by remember { mutableStateOf<ReportMode?>(null) }
  var lastToastIsError by remember { mutableStateOf(false) }
  var showSplash by remember { mutableStateOf(true) }
  val gridListState = rememberLazyListState()

  LaunchedEffect(Unit) {
    delay(1100)
    showSplash = false
  }

  // SAF Launchers for direct phone storage access (zero storage permissions needed!)
  val backupOpenLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      uri?.let { viewModel.importBackupFromUri(it) }
    }

  val backupCreateLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
      uri: Uri? ->
      uri?.let { viewModel.exportBackupToPhone(customUri = it) }
    }

  val pdfCreateLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) {
      uri: Uri? ->
      val mode = pendingSafPdfMode
      pendingSafPdfMode = null
      if (uri != null && mode != null) {
        viewModel.savePdfToCustomUri(mode, uri)
      }
    }

  val slopeOpenLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      uri?.let {
        val name = queryDisplayName(context, it) ?: "slope.xlsx"
        viewModel.importSlopeFromUri(it, name)
      }
    }

  val folderPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
      viewModel.onFolderPermissionGranted(uri)
    }

  val legacyStoragePermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted: Boolean ->
      viewModel.onLegacyStoragePermissionResult(granted)
    }

  fun requestPhoneStoragePermission() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      folderPermissionLauncher.launch(null)
    } else {
      legacyStoragePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }
  }

  LaunchedEffect(Unit) {
    viewModel.events.collect { ev ->
      when (ev) {
        is UiEvent.Toast -> {
          lastToastIsError = ev.isError
          snackbarHostState.currentSnackbarData?.dismiss()
          val res =
            snackbarHostState.showSnackbar(
              message = ev.message,
              actionLabel = if (ev.canUndo) "تراجع" else null,
              duration = if (ev.canUndo) SnackbarDuration.Long else SnackbarDuration.Short,
            )
          if (res == SnackbarResult.ActionPerformed) {
            viewModel.undo()
          }
        }
        is UiEvent.OpenWhatsApp -> viewModel.sendWhatsAppText(ev.text)
        is UiEvent.ShareText -> viewModel.sharePlainText(ev.text)
        is UiEvent.CopyText -> copyToClipboard(context, ev.text)
      }
    }
  }

  LaunchedEffect(Unit) {
    viewModel.scrollToLineEvents.collect { targetLine ->
      activeTab = AppTab.ROW
      delay(60)
      val stateNow = viewModel.uiState.value
      val hasActuals = stateNow.currentRowActualSlopes.values.any { it.v.isNotBlank() || it.rel.isNotBlank() }
      val hasNotes = stateNow.currentRowCells.values.any { it.hasAnyComment() }
      val hasInfoBanner = hasActuals || (!hasNotes && stateNow.currentSlopeRow == null)
      val offset = (if (hasInfoBanner) 1 else 0) + 1
      val idx = (offset + (targetLine - 1)).coerceAtLeast(0)
      gridListState.animateScrollToItem(idx)
    }
  }

  // Handle back press when a sheet, mode, or secondary tab is open
  BackHandler(
    enabled =
      activeSheet !is ActiveSheet.None ||
        uiState.penMode ||
        uiState.multiSelectMode ||
        activeTab != AppTab.DASHBOARD
  ) {
    when {
      activeSheet is ActiveSheet.LineDistances -> {
        scope.launch {
          lastToastIsError = false
          snackbarHostState.currentSnackbarData?.dismiss()
          snackbarHostState.showSnackbar("اضغط «حفظ وإغلاق» لإغلاق نافذة المسافات")
        }
      }
      activeSheet is ActiveSheet.PointEditor && (activeSheet as ActiveSheet.PointEditor).coord != null -> {
        scope.launch {
          lastToastIsError = false
          snackbarHostState.currentSnackbarData?.dismiss()
          snackbarHostState.showSnackbar("اضغط «حفظ وإغلاق» لإغلاق نافذة النقطة")
        }
      }
      activeSheet !is ActiveSheet.None -> activeSheet = ActiveSheet.None
      uiState.penMode -> viewModel.closePenMode()
      uiState.multiSelectMode -> viewModel.toggleMultiSelectMode()
      activeTab != AppTab.DASHBOARD -> activeTab = AppTab.DASHBOARD
    }
  }

  PilingNotesTheme(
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
    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      bottomBar = {
        PilingBottomNavigationBar(
          activeTab = activeTab,
          totalReportsCount = uiState.totalReportsCount,
          onSelectTab = { activeTab = it },
        )
      },
      snackbarHost = {
        SnackbarHost(hostState = snackbarHostState) { data ->
          Snackbar(
            shape = RoundedCornerShape(24.dp),
            containerColor =
              if (lastToastIsError) StatusBadRed else MaterialTheme.colorScheme.onSurface,
            contentColor =
              if (lastToastIsError) Color.White else MaterialTheme.colorScheme.background,
            action = {
              data.visuals.actionLabel?.let { act ->
                TextButton(onClick = { data.performAction() }) {
                  Text(
                    text = act,
                    color = if (lastToastIsError) Color.White else AccentTeal,
                    fontWeight = FontWeight.ExtraBold,
                  )
                }
              }
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
          ) {
            Text(text = data.visuals.message, style = MaterialTheme.typography.labelLarge)
          }
        }
      },
    ) { innerPadding ->
      Box(
        contentAlignment = Alignment.TopCenter,
        modifier =
          Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(bottom = innerPadding.calculateBottomPadding()),
      ) {
        Box(modifier = Modifier.fillMaxSize().widthIn(max = 820.dp)) {
          when (activeTab) {
            AppTab.DASHBOARD -> {
              DashboardScreen(
                activeBlock = uiState.settings.activeBlock,
                activeRow = uiState.settings.activeRow,
                linePrefix = uiState.settings.linePrefix,
                appearance = uiState.settings.reportAppearance,
                customCommentTypes = uiState.settings.customCommentTypes,
                noteTypeTitles = uiState.settings.noteTypeTitles,
                blockCommentCounts = uiState.blockCommentCounts,
                metrics = uiState.dashboardMetrics,
                totalReportsCount = uiState.totalReportsCount,
                completedProjectsTodayCount = uiState.completedProjectsTodayCount,
                savedFilesCount = uiState.savedFiles.size,
                onSelectBlock = viewModel::selectBlock,
                onSelectRow = { r ->
                  viewModel.selectRow(r)
                  activeTab = AppTab.ROW
                },
                onSelectLinePrefix = viewModel::setLinePrefix,
                onOpenSiteDirections = { activeSheet = ActiveSheet.SiteDirectionsSheet },
                onFilterCommentClick = { noteType ->
                  viewModel.setFilter(noteType)
                  activeTab = AppTab.ROW
                },
                onFilterCustomCommentClick = { customId ->
                  viewModel.setCustomFilter(customId)
                  activeTab = AppTab.ROW
                },
                onOpenAddCustomComment = { showAddCustomCommentDialog = true },
                onOpenCommentsManager = { activeSheet = ActiveSheet.CustomCommentsManager() },
                onOpenMenu = { activeSheet = ActiveSheet.Menu },
              )
            }

            AppTab.ROW -> {
              val activeCustomFilterName =
                uiState.activeCustomFilterId?.let { cid ->
                  uiState.settings.customCommentTypes.firstOrNull { it.id == cid }?.name
                }
              val lastEditedInCurrentRow =
                if (uiState.settings.lastEditedBlock == uiState.settings.activeBlock &&
                  uiState.settings.lastEditedRow == uiState.settings.activeRow &&
                  uiState.settings.lastEditedLine in 1..PilingConstants.LINES
                ) {
                  uiState.settings.lastEditedLine
                } else null
              Column(modifier = Modifier.fillMaxSize()) {
                PilingTopHeader(
                  activeBlock = uiState.settings.activeBlock,
                  activeRow = uiState.settings.activeRow,
                  linePrefix = uiState.settings.linePrefix,
                  siteDirections = uiState.settings.siteDirections,
                  centerCol = uiState.settings.centerColFor(4),
                  appearance = uiState.settings.reportAppearance,
                  rowCounts = uiState.rowCommentCounts,
                  blockCommentCounts = uiState.blockCommentCounts,
                  activeFilter = uiState.activeFilter,
                  activeCustomFilterName = activeCustomFilterName,
                  noteTypeTitles = uiState.settings.noteTypeTitles,
                  lastEditedBlock = uiState.settings.lastEditedBlock,
                  lastEditedRow = uiState.settings.lastEditedRow,
                  lastEditedLine = uiState.settings.lastEditedLine,
                  penMode = uiState.penMode,
                  multiSelectMode = uiState.multiSelectMode,
                  fieldMode = uiState.settings.fieldMode,
                  savedFilesCount = uiState.savedFiles.size,
                  onSelectBlock = viewModel::selectBlock,
                  onSelectRow = viewModel::selectRow,
                  onSelectLinePrefix = viewModel::setLinePrefix,
                  onOpenSiteDirections = { activeSheet = ActiveSheet.SiteDirectionsSheet },
                  onOpenCenterSettings = { activeSheet = ActiveSheet.CenterSettings },
                  onOpenFilter = { activeSheet = ActiveSheet.Filter },
                  onTogglePen = viewModel::togglePenMode,
                  onToggleMultiSelect = viewModel::toggleMultiSelectMode,
                  onToggleFieldMode = viewModel::toggleFieldMode,
                  onJumpToLastEdited = viewModel::jumpToLastEdited,
                  onOpenMenu = { activeSheet = ActiveSheet.Menu },
                  onHeaderColClick = { col ->
                    if (uiState.multiSelectMode) viewModel.toggleColSelection(col)
                  },
                )

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                  PilingGridBoard(
                    rowCells = uiState.currentRowCells,
                    rowActualSlopes = uiState.currentRowActualSlopes,
                    slopeRow = uiState.currentSlopeRow,
                    linePrefix = uiState.settings.linePrefix,
                    siteDirections = uiState.settings.siteDirections,
                    centerForLine = { line ->
                      uiState.settings.centerColFor(line, uiState.settings.activeRow)
                    },
                    slopeArrowFlip = uiState.settings.slopeArrowFlip,
                    p6ColorHex = uiState.settings.reportAppearance.p6ColorHex,
                    customCommentTypes = uiState.settings.customCommentTypes,
                    lastEditedLine = lastEditedInCurrentRow,
                    activeFilter = uiState.activeFilter,
                    activeCustomFilterId = uiState.activeCustomFilterId,
                    multiSelectMode = uiState.multiSelectMode,
                    selectedPoints = uiState.selectedPoints,
                    penMode = uiState.penMode,
                    listState = gridListState,
                    onDotClick = { coord ->
                      when {
                        uiState.multiSelectMode -> viewModel.togglePointSelection(coord)
                        uiState.penMode -> {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                          viewModel.penToggleDot(coord)
                        }
                        else -> activeSheet = ActiveSheet.PointEditor(coord = coord, isBulk = false)
                      }
                    },
                    onLineLabelClick = { line ->
                      if (uiState.multiSelectMode) {
                        viewModel.toggleLineSelection(line)
                      } else {
                        activeSheet = ActiveSheet.LineDistances(line)
                      }
                    },
                  )

                  PenModeStickyStrip(
                    visible = uiState.penMode,
                    selectedType = uiState.penType,
                    selectedCustomId = uiState.penCustomId,
                    customCommentTypes = uiState.settings.customCommentTypes,
                    noteTypeTitles = uiState.settings.noteTypeTitles,
                    onSelectType = viewModel::selectPenType,
                    onSelectCustom = viewModel::selectPenCustom,
                    onClose = viewModel::closePenMode,
                    modifier = Modifier.align(Alignment.BottomCenter),
                  )

                  MultiSelectStickyBar(
                    visible = uiState.multiSelectMode,
                    selectedCount = uiState.selectedPoints.size,
                    onApply = { activeSheet = ActiveSheet.PointEditor(coord = null, isBulk = true) },
                    onSelectAll = viewModel::selectAllPoints,
                    onClearSelection = viewModel::clearSelectedPoints,
                    onExit = viewModel::toggleMultiSelectMode,
                    modifier = Modifier.align(Alignment.BottomCenter),
                  )
                }
              }
            }

            AppTab.REPORTS -> {
              ReportsScreen(
                block = uiState.settings.activeBlock,
                row = uiState.settings.activeRow,
                linePrefix = uiState.settings.linePrefix,
                siteDirections = uiState.settings.siteDirections,
                appearance = uiState.settings.reportAppearance,
                customCommentTypes = uiState.settings.customCommentTypes,
                noteTypeTitles = uiState.settings.noteTypeTitles,
                blockCommentCounts = uiState.blockCommentCounts,
                savedFilesCount = uiState.savedFiles.size,
                rowCells = uiState.currentRowCells,
                rowActualSlopes = uiState.currentRowActualSlopes,
                fixedSlopeRow = uiState.currentSlopeRow,
                blockCellsByRow = uiState.blockCellsByRow,
                blockActualSlopesByRow = uiState.blockActualSlopesByRow,
                blockFixedSlopesByRow = uiState.blockFixedSlopesByRow,
                savedReports = uiState.savedReports,
                previewBitmaps = previewBitmaps,
                isBusyExport = isBusyExport,
                isBusyPreview = isBusyPreview,
                onSelectBlock = viewModel::selectBlock,
                onSelectRow = viewModel::selectRow,
                onSelectLinePrefix = viewModel::setLinePrefix,
                onOpenAppearance = { activeSheet = ActiveSheet.AppearanceSettings },
                centerByRow = uiState.settings.centerByRow,
                hiddenNoteKeys = uiState.settings.hiddenReportNoteKeys,
                hiddenCustomIds = uiState.settings.hiddenReportCustomIds,
                onOpenReportContent = { activeSheet = ActiveSheet.ReportContent },
                onOpenMenu = { activeSheet = ActiveSheet.Menu },
                onRefreshPreview = viewModel::refreshReportPreview,
                onSaveReportToRoom = viewModel::saveReportSnapshotToRoom,
                onDeleteSavedReport = viewModel::deleteReportSnapshot,
                onSavePdfToPhone = { mode -> viewModel.exportReportPdf(mode, shareAfter = false) },
                onSavePdfViaSaf = { mode ->
                  pendingSafPdfMode = mode
                  val prefix =
                    when (mode) {
                      ReportMode.LIST -> "Piling_"
                      ReportMode.MATRIX -> "Piling_Matrix_"
                      ReportMode.DISTANCES -> "Piling_Distances_"
                      ReportMode.CIRCLES -> "Piling_Circles_"
                    }
                  pdfCreateLauncher.launch(
                    "${prefix}${uiState.settings.activeBlock}_R${uiState.settings.activeRow}_${PilingMath.todayFormatted()}.pdf"
                  )
                },
                onSharePdf = { mode -> viewModel.exportReportPdf(mode, shareAfter = true) },
                onSaveImageToPhone = { mode -> viewModel.exportReportImage(mode, shareAfter = false) },
                onShareImage = { mode -> viewModel.exportReportImage(mode, shareAfter = true) },
                onSendWhatsApp = viewModel::sendWhatsAppText,
                onShareText = viewModel::sharePlainText,
                onCopyText = { txt ->
                  copyToClipboard(context, txt)
                  scope.launch {
                    lastToastIsError = false
                    snackbarHostState.showSnackbar("تم النسخ")
                  }
                },
                onOpenLimits = { activeSheet = ActiveSheet.DistanceLimits(initialExterior = false) },
                onOpenExteriorLimits = { activeSheet = ActiveSheet.DistanceLimits(initialExterior = true) },
                limitsKey = uiState.settings.distanceLimits to uiState.settings.exteriorDistanceLimits,
                onWipeRow = viewModel::wipeCurrentRow,
              )
            }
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

    // Active Bottom Sheets
    when (val sheet = activeSheet) {
      is ActiveSheet.PointEditor -> {
        val coord = sheet.coord
        PointEditorSheet(
          coord = coord,
          bulkCount = uiState.selectedPoints.size,
          block = uiState.settings.activeBlock,
          row = uiState.settings.activeRow,
          linePrefix = uiState.settings.linePrefix,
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
            } else null,
          fixedSlopeRow = uiState.currentSlopeRow,
          onSaveSingle = { pt, notes, act, silent ->
            viewModel.saveSinglePoint(pt, notes, act, silent)
          },
          onClearSingle = { pt -> viewModel.clearSinglePoint(pt) },
          onSaveAndNext = { pt, notes, act ->
            viewModel.saveSinglePoint(pt, notes, act, silent = true)
            if (pt.col < PilingConstants.colsForLine(pt.line)) {
              activeSheet = ActiveSheet.PointEditor(PointCoord(pt.line, pt.col + 1), isBulk = false)
            } else if (pt.line < PilingConstants.LINES) {
              activeSheet = ActiveSheet.PointEditor(PointCoord(pt.line + 1, 1), isBulk = false)
            } else {
              activeSheet = ActiveSheet.None
              scope.launch {
                lastToastIsError = false
                snackbarHostState.showSnackbar("تم الحفظ - آخر خط")
              }
            }
          },
          onApplyBulk = { template, remove ->
            viewModel.applyBulkEdit(template, remove)
            activeSheet = ActiveSheet.None
          },
          onOpenLineDistances = { line -> activeSheet = ActiveSheet.LineDistances(line) },
          onAddCustomComment = viewModel::addCustomCommentType,
          onOpenCommentsManager = {
            activeSheet =
              ActiveSheet.CustomCommentsManager(
                returnToPointCoord = coord,
                returnToPointTab = sheet.initialTab,
              )
          },
          onShowError = { msg ->
            scope.launch {
              lastToastIsError = true
              snackbarHostState.showSnackbar(msg)
            }
          },
          onDismiss = { activeSheet = ActiveSheet.None },
          initialTab = sheet.initialTab,
          rowCells = uiState.currentRowCells,
          rowActualSlopes = uiState.currentRowActualSlopes,
          limits = if (coord != null) uiState.settings.limitsForLine(coord.line) else emptyMap(),
          onSelectPile = { nextPt ->
            activeSheet =
              ActiveSheet.PointEditor(
                coord = nextPt,
                isBulk = false,
                initialTab = PointEditorTab.COMMENTS,
              )
          },
          onSaveLineDistances = viewModel::saveLineDistances,
          onAutoAdjustLine = viewModel::autoAdjustLine,
          onOpenLimitsFromDistances = { line, pt, tab ->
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
        )
      }

      is ActiveSheet.LineDistances -> {
        LineDistancesSheet(
          line = sheet.line,
          linePrefix = uiState.settings.linePrefix,
          siteDirections = uiState.settings.siteDirections,
          rowCells = uiState.currentRowCells,
          limits = uiState.settings.limitsForLine(sheet.line),
          actualSlope = uiState.currentRowActualSlopes[sheet.line],
          fixedSlopeRow = uiState.currentSlopeRow,
          onChangeLine = { nextLine -> activeSheet = ActiveSheet.LineDistances(nextLine) },
          onSaveLine = { l, gaps, toast -> viewModel.saveLineDistances(l, gaps, toast) },
          onAutoAdjust = { l, gaps -> viewModel.autoAdjustLine(l, gaps) },
          onOpenLimits = {
            activeSheet =
              ActiveSheet.DistanceLimits(
                returnToLine = sheet.line,
                initialExterior = PilingConstants.isExteriorLine(sheet.line),
              )
          },
          onDismiss = { activeSheet = ActiveSheet.None },
        )
      }

      is ActiveSheet.DistanceLimits -> {
        DistanceLimitsSheet(
          currentLimits = uiState.settings.distanceLimits,
          currentExteriorLimits = uiState.settings.exteriorDistanceLimits,
          initialExterior = sheet.initialExterior,
          onSaveLimits = viewModel::saveDistanceLimits,
          onDismiss = {
            activeSheet =
              when {
                sheet.returnToPointCoord != null ->
                  ActiveSheet.PointEditor(
                    coord = sheet.returnToPointCoord,
                    isBulk = false,
                    initialTab = sheet.returnToPointTab,
                  )
                sheet.returnToLine != null -> ActiveSheet.LineDistances(sheet.returnToLine)
                else -> ActiveSheet.None
              }
          },
        )
      }

      is ActiveSheet.Reports -> {
        ReportsSheet(
          block = uiState.settings.activeBlock,
          row = uiState.settings.activeRow,
          linePrefix = uiState.settings.linePrefix,
          siteDirections = uiState.settings.siteDirections,
          appearance = uiState.settings.reportAppearance,
          customCommentTypes = uiState.settings.customCommentTypes,
          noteTypeTitles = uiState.settings.noteTypeTitles,
          rowCells = uiState.currentRowCells,
          rowActualSlopes = uiState.currentRowActualSlopes,
          fixedSlopeRow = uiState.currentSlopeRow,
          blockCellsByRow = uiState.blockCellsByRow,
          blockActualSlopesByRow = uiState.blockActualSlopesByRow,
          blockFixedSlopesByRow = uiState.blockFixedSlopesByRow,
          savedReports = uiState.savedReports,
          previewBitmaps = previewBitmaps,
          isBusyExport = isBusyExport,
          isBusyPreview = isBusyPreview,
          onOpenAppearance = { activeSheet = ActiveSheet.AppearanceSettings },
          centerByRow = uiState.settings.centerByRow,
          hiddenNoteKeys = uiState.settings.hiddenReportNoteKeys,
          hiddenCustomIds = uiState.settings.hiddenReportCustomIds,
          onOpenReportContent = { activeSheet = ActiveSheet.ReportContent },
          onRefreshPreview = viewModel::refreshReportPreview,
          onSaveReportToRoom = viewModel::saveReportSnapshotToRoom,
          onDeleteSavedReport = viewModel::deleteReportSnapshot,
          onSavePdfToPhone = { mode -> viewModel.exportReportPdf(mode, shareAfter = false) },
          onSavePdfViaSaf = { mode ->
            pendingSafPdfMode = mode
            val prefix =
              when (mode) {
                ReportMode.LIST -> "Piling_"
                ReportMode.MATRIX -> "Piling_Matrix_"
                ReportMode.DISTANCES -> "Piling_Distances_"
                ReportMode.CIRCLES -> "Piling_Circles_"
              }
            pdfCreateLauncher.launch(
              "${prefix}${uiState.settings.activeBlock}_R${uiState.settings.activeRow}_${PilingMath.todayFormatted()}.pdf"
            )
          },
          onSharePdf = { mode -> viewModel.exportReportPdf(mode, shareAfter = true) },
          onSaveImageToPhone = { mode -> viewModel.exportReportImage(mode, shareAfter = false) },
          onShareImage = { mode -> viewModel.exportReportImage(mode, shareAfter = true) },
          onSendWhatsApp = viewModel::sendWhatsAppText,
          onShareText = viewModel::sharePlainText,
          onCopyText = { txt ->
            copyToClipboard(context, txt)
            scope.launch {
              lastToastIsError = false
              snackbarHostState.showSnackbar("تم النسخ")
            }
          },
          onOpenLimits = { activeSheet = ActiveSheet.DistanceLimits(initialExterior = false) },
          onOpenExteriorLimits = { activeSheet = ActiveSheet.DistanceLimits(initialExterior = true) },
          limitsKey = uiState.settings.distanceLimits to uiState.settings.exteriorDistanceLimits,
          onWipeRow = viewModel::wipeCurrentRow,
          onDismiss = { activeSheet = ActiveSheet.None },
        )
      }

      is ActiveSheet.Filter -> {
        FilterSheet(
          activeFilter = uiState.activeFilter,
          activeCustomFilterId = uiState.activeCustomFilterId,
          customCommentTypes = uiState.settings.customCommentTypes,
          noteTypeTitles = uiState.settings.noteTypeTitles,
          rowCells = uiState.currentRowCells,
          totalRowCount = uiState.rowCommentCounts.getOrElse(uiState.settings.activeRow) { 0 },
          onSelectFilter = viewModel::setFilter,
          onSelectCustomFilter = viewModel::setCustomFilter,
          onDismiss = { activeSheet = ActiveSheet.None },
        )
      }

      is ActiveSheet.Menu -> {
        MenuSheet(
          activeRow = uiState.settings.activeRow,
          linePrefix = uiState.settings.linePrefix,
          siteDirections = uiState.settings.siteDirections,
          customCommentsCount = uiState.settings.customCommentTypes.size,
          fieldMode = uiState.settings.fieldMode,
          themeMode = uiState.settings.themeMode,
          penMode = uiState.penMode,
          multiSelectMode = uiState.multiSelectMode,
          importedBlocksCount = uiState.importedBlocksCount,
          totalCommentCellsCount = uiState.totalCommentCellsCount,
          usedBlocksCount = uiState.usedBlocksCount,
          savedFilesCount = uiState.savedFiles.size,
          autoPhoneStorage = uiState.settings.autoPhoneStorage,
          hasExplicitStorageGrant = uiState.hasExplicitStorageGrant,
          storageFolderLabel = uiState.storageFolderLabel,
          lastAutoSaveAt = uiState.settings.lastAutoSaveAt,
          onToggleAutoPhoneStorage = viewModel::setAutoPhoneStorage,
          onRequestStoragePermission = { requestPhoneStoragePermission() },
          onToggleFieldMode = viewModel::toggleFieldMode,
          onChangeThemeMode = viewModel::setThemeMode,
          onTogglePenMode = viewModel::togglePenMode,
          onToggleMultiSelect = viewModel::toggleMultiSelectMode,
          onImportSlope = {
            slopeOpenLauncher.launch(
              arrayOf(
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "text/csv",
                "text/comma-separated-values",
                "application/octet-stream",
              )
            )
          },
          onExportSlopeTemplate = viewModel::exportSlopeTemplate,
          onClearImportedSlope = viewModel::clearImportedSlopes,
          onOpenLinePrefixPicker = { activeSheet = ActiveSheet.LinePrefixPicker },
          onOpenSiteDirections = { activeSheet = ActiveSheet.SiteDirectionsSheet },
          onOpenCustomComments = { activeSheet = ActiveSheet.CustomCommentsManager() },
          onOpenAppearance = { activeSheet = ActiveSheet.AppearanceSettings },
          language = uiState.settings.language,
          onSetLanguage = viewModel::setLanguage,
          onOpenCenterSettings = { activeSheet = ActiveSheet.CenterSettings },
          onOpenDistanceSettings = { activeSheet = ActiveSheet.DistanceSettings },
          onOpenReportContent = { activeSheet = ActiveSheet.ReportContent },
          slopeArrowFlip = uiState.settings.slopeArrowFlip,
          onToggleSlopeArrowFlip = viewModel::toggleSlopeArrowFlip,
          onOpenLineDistances = { activeSheet = ActiveSheet.LineDistances(1) },
          onOpenLimits = { activeSheet = ActiveSheet.DistanceLimits(initialExterior = false) },
          onOpenExteriorLimits = { activeSheet = ActiveSheet.DistanceLimits(initialExterior = true) },
          onExportBackupToPhone = { viewModel.exportBackupToPhone(null) },
          onExportBackupViaSaf = {
            backupCreateLauncher.launch("Piling_Backup_${PilingMath.todayFormatted()}.json")
          },
          onRestoreBackup = {
            backupOpenLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
          },
          onOpenSavedFiles = { activeSheet = ActiveSheet.SavedFiles },
          onWipeCurrentRow = viewModel::wipeCurrentRow,
          onDismiss = { activeSheet = ActiveSheet.None },
        )
      }

      is ActiveSheet.SavedFiles -> {
        SavedFilesSheet(
          files = uiState.savedFiles,
          onOpenFile = viewModel::openSavedFile,
          onShareFile = viewModel::shareSavedFile,
          onRestoreBackup = { file ->
            viewModel.restoreSavedBackup(file)
            activeSheet = ActiveSheet.None
          },
          onDeleteFile = viewModel::deleteSavedFile,
          onDismiss = { activeSheet = ActiveSheet.None },
        )
      }

      is ActiveSheet.LinePrefixPicker -> {
        LinePrefixPickerDialog(
          currentPrefix = uiState.settings.linePrefix,
          onSelect = { prefix ->
            viewModel.setLinePrefix(prefix)
            activeSheet = ActiveSheet.None
          },
          onDismiss = { activeSheet = ActiveSheet.None },
        )
      }

      is ActiveSheet.SiteDirectionsSheet -> {
        SiteDirectionsSheet(
          currentDirections = uiState.settings.siteDirections,
          linePrefix = uiState.settings.linePrefix,
          onSave = { directions -> viewModel.setSiteDirections(directions) },
          onDismiss = { activeSheet = ActiveSheet.None },
        )
      }

      is ActiveSheet.AppearanceSettings -> {
        AppearanceSettingsSheet(
          current = uiState.settings.reportAppearance,
          onSave = { config -> viewModel.setReportAppearance(config) },
          onDismiss = { activeSheet = ActiveSheet.None },
        )
      }

      is ActiveSheet.CustomCommentsManager -> {
        CustomCommentsManagerSheet(
          customTypes = uiState.settings.customCommentTypes,
          noteTypeTitles = uiState.settings.noteTypeTitles,
          onAddNew = { showAddCustomCommentDialog = true },
          onEditCustom = { editingCustomComment = it },
          onEditBuiltInTitle = viewModel::updateBuiltInNoteTitle,
          onResetBuiltInTitles = viewModel::resetBuiltInNoteTitles,
          onDelete = viewModel::deleteCustomCommentType,
          onDismiss = {
            val returnPt = sheet.returnToPointCoord
            activeSheet =
              if (returnPt != null) {
                ActiveSheet.PointEditor(
                  coord = returnPt,
                  isBulk = false,
                  initialTab = sheet.returnToPointTab,
                )
              } else {
                ActiveSheet.None
              }
          },
        )
      }

      is ActiveSheet.CenterSettings -> {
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
    }

    if (showAddCustomCommentDialog) {
      AddCustomCommentDialog(
        onConfirm = { name, symbol, colorHex ->
          viewModel.addCustomCommentType(name, symbol, colorHex)
          showAddCustomCommentDialog = false
        },
        onDismiss = { showAddCustomCommentDialog = false },
      )
    }

    editingCustomComment?.let { ct ->
      AddCustomCommentDialog(
        initialName = ct.name,
        initialSymbol = ct.symbol,
        initialColorHex = ct.colorHex,
        isEdit = true,
        onConfirm = { name, symbol, colorHex ->
          viewModel.updateCustomCommentType(ct.id, name, symbol, colorHex)
          editingCustomComment = null
        },
        onDismiss = { editingCustomComment = null },
      )
    }

    if (uiState.isSettingsLoaded && !uiState.settings.storagePromptDismissed && !uiState.hasExplicitStorageGrant) {
      AlertDialog(
        onDismissRequest = {
          viewModel.dismissStoragePrompt(useDownloadsFallback = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
        },
        title = {
          Text(
            text = "السماح بالتخزين التلقائي على الهاتف",
            style = MaterialTheme.typography.titleMedium,
          )
        },
        text = {
          Text(
            text =
              "يحفظ التطبيق جميع الملاحظات والنسخ الاحتياطية تلقائيًا على الهاتف لحماية بيانات العمل. يرجى السماح للتطبيق بالوصول إلى مجلد التخزين.",
            style = MaterialTheme.typography.bodyMedium,
          )
        },
        confirmButton = {
          Button(
            onClick = { requestPhoneStoragePermission() },
            modifier = Modifier.testTag("grant_storage_permission_button"),
          ) {
            Text("السماح بالتخزين")
          }
        },
        dismissButton = {
          TextButton(
            onClick = {
              viewModel.dismissStoragePrompt(
                useDownloadsFallback = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
              )
            },
            modifier = Modifier.testTag("dismiss_storage_permission_button"),
          ) {
            Text(
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "حفظ في Downloads تلقائيًا"
              else "لاحقًا"
            )
          }
        },
      )
    }
  }
}

@Composable
internal fun PilingBottomNavigationBar(
  activeTab: AppTab,
  totalReportsCount: Int,
  onSelectTab: (AppTab) -> Unit,
) {
  val ext = LocalPilingColors.current
  NavigationBar(
    containerColor = MaterialTheme.colorScheme.surface,
    tonalElevation = 4.dp,
    windowInsets = NavigationBarDefaults.windowInsets,
    modifier = Modifier.testTag("bottom_navigation_bar"),
  ) {
    val strings = LocalAppStrings.current
    AppTab.entries.forEach { tab ->
      val selected = tab == activeTab
      val tabLabel =
        when (tab) {
          AppTab.DASHBOARD -> strings.navDashboard
          AppTab.ROW -> strings.navRow
          AppTab.REPORTS -> strings.navReports
        }
      NavigationBarItem(
        selected = selected,
        onClick = { onSelectTab(tab) },
        icon = {
          val iconVector = if (selected) tab.selectedIcon else tab.unselectedIcon
          if (tab == AppTab.REPORTS && totalReportsCount > 0) {
            BadgedBox(
              badge = {
                Badge(
                  containerColor = AccentTeal,
                  contentColor = Color(0xFF10222B),
                ) {
                  Text(totalReportsCount.toString())
                }
              }
            ) {
              Icon(imageVector = iconVector, contentDescription = tabLabel)
            }
          } else {
            Icon(imageVector = iconVector, contentDescription = tabLabel)
          }
        },
        label = {
          Text(
            text = tabLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
          )
        },
        colors =
          NavigationBarItemDefaults.colors(
            selectedIconColor = if (ext.isDark) AccentTeal else AccentTealDark,
            selectedTextColor = if (ext.isDark) AccentTeal else AccentTealDark,
            indicatorColor = AccentTeal.copy(alpha = if (ext.isDark) 0.22f else 0.18f),
            unselectedIconColor = ext.mutedText,
            unselectedTextColor = ext.mutedText,
          ),
        modifier = Modifier.testTag(tab.testTag),
      )
    }
  }
}

@Composable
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

private fun copyToClipboard(context: Context, text: String) {
  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
  cm.setPrimaryClip(ClipData.newPlainText("تقرير ملاحظات الحفر", text))
}

private fun queryDisplayName(context: Context, uri: Uri): String? {
  return runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
      if (it.moveToFirst()) it.getString(0) else null
    }
  }.getOrNull()
}
