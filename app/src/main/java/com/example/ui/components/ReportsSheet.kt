package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ReportSnapshotEntity
import com.example.domain.model.CenterSlopeActual
import com.example.domain.model.CustomCommentType
import com.example.domain.model.PileNotes
import com.example.domain.model.PilingConstants
import com.example.domain.model.PilingMath
import com.example.domain.model.PointCoord
import com.example.domain.model.ReportAppearanceConfig
import com.example.domain.model.ReportMode
import com.example.domain.model.SiteDirections
import com.example.domain.model.SlopeRowData
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.StatusBadRed
import com.example.ui.theme.StatusOkGreen
import com.example.ui.theme.WhatsAppGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReportsScreen(
  block: String,
  row: Int,
  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  siteDirections: SiteDirections = SiteDirections(),
  appearance: ReportAppearanceConfig = ReportAppearanceConfig(),
  customCommentTypes: List<CustomCommentType> = emptyList(),
  noteTypeTitles: Map<String, String> = emptyMap(),
  blockCommentCounts: Map<String, Int>,
  savedFilesCount: Int,
  rowCells: Map<PointCoord, PileNotes>,
  rowActualSlopes: Map<Int, CenterSlopeActual>,
  fixedSlopeRow: SlopeRowData?,
  blockCellsByRow: Map<Int, Map<PointCoord, PileNotes>>,
  blockActualSlopesByRow: Map<Int, Map<Int, CenterSlopeActual>>,
  blockFixedSlopesByRow: Map<Int, SlopeRowData>,
  savedReports: List<ReportSnapshotEntity>,
  previewBitmaps: List<Bitmap>,
  isBusyExport: Boolean,
  isBusyPreview: Boolean = false,
  onSelectBlock: (String) -> Unit,
  onSelectRow: (Int) -> Unit,
  onSelectLinePrefix: (String) -> Unit = {},
  onOpenAppearance: () -> Unit = {},
  centerByRow: Map<Int, Int> = emptyMap(),
  hiddenNoteKeys: Set<String> = emptySet(),
  hiddenCustomIds: Set<String> = emptySet(),
  onOpenReportContent: () -> Unit = {},
  onOpenMenu: () -> Unit,
  onRefreshPreview: (ReportMode) -> Unit,
  onSaveReportToRoom: (scopeFullBlock: Boolean, mode: ReportMode, reportText: String) -> Unit,
  onDeleteSavedReport: (Long) -> Unit,
  onSavePdfToPhone: (ReportMode) -> Unit,
  onSavePdfViaSaf: (ReportMode) -> Unit,
  onSharePdf: (ReportMode) -> Unit,
  onSaveImageToPhone: (ReportMode) -> Unit = {},
  onShareImage: (ReportMode) -> Unit = {},
  onSendWhatsApp: (String) -> Unit,
  onShareText: (String) -> Unit,
  onCopyText: (String) -> Unit,
  onOpenLimits: () -> Unit,
  onOpenExteriorLimits: () -> Unit = onOpenLimits,
  limitsKey: Any? = null,
  onWipeRow: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  var showBlockPicker by remember { mutableStateOf(false) }
  var showLinePrefixPicker by remember { mutableStateOf(false) }
  val headerTitleColor =
    if (ext.isDark && appearance.titleColorHex.equals("#10222B", ignoreCase = true)) {
      MaterialTheme.colorScheme.onSurface
    } else {
      PilingMath.parseComposeColor(appearance.titleColorHex, MaterialTheme.colorScheme.onSurface)
    }

  Column(modifier = modifier.fillMaxSize()) {
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shadowElevation = 2.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
          BrandEmblem(modifier = Modifier.size(34.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = appearance.reportTitle.ifBlank { "Mechanical pilling self 4" },
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.ExtraBold,
              color = headerTitleColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          LinePrefixPillButton(
            linePrefix = linePrefix,
            onClick = { showLinePrefixPicker = true },
            modifier = Modifier.testTag("reports_line_prefix_button"),
          )

          Surface(
            onClick = { showBlockPicker = true },
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.lineBorder),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
              Text(
                text = block,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
              )
              Spacer(Modifier.width(4.dp))
              Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = "اختر البلوك",
                tint = ext.mutedText,
                modifier = Modifier.size(18.dp),
              )
            }
          }

          Box {
            IconButton(
              onClick = onOpenMenu,
              modifier =
                Modifier.size(48.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .border(1.dp, ext.lineBorder, RoundedCornerShape(10.dp)),
            ) {
              Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = "القائمة والتخزين",
                tint = MaterialTheme.colorScheme.onSurface,
              )
            }
            if (savedFilesCount > 0) {
              Box(
                modifier =
                  Modifier.align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(AccentTeal)
              )
            }
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 10.dp),
        ) {
          for (r in 1..PilingConstants.ROWS) {
            val selected = r == row
            Surface(
              onClick = { onSelectRow(r) },
              shape = RoundedCornerShape(10.dp),
              color =
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.background,
              border =
                BorderStroke(
                  1.dp,
                  if (selected) MaterialTheme.colorScheme.primary else ext.lineBorder,
                ),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(
                  text = "Row $r",
                  style = MaterialTheme.typography.labelLarge,
                  color =
                    if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
      }
    }

    Column(
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 14.dp)
          .testTag("reports_screen"),
    ) {
      ReportsContent(
        block = block,
        row = row,
        linePrefix = linePrefix,
        siteDirections = siteDirections,
        appearance = appearance,
        customCommentTypes = customCommentTypes,
        noteTypeTitles = noteTypeTitles,
        rowCells = rowCells,
        rowActualSlopes = rowActualSlopes,
        fixedSlopeRow = fixedSlopeRow,
        blockCellsByRow = blockCellsByRow,
        blockActualSlopesByRow = blockActualSlopesByRow,
        blockFixedSlopesByRow = blockFixedSlopesByRow,
        savedReports = savedReports,
        previewBitmaps = previewBitmaps,
        isBusyExport = isBusyExport,
        isBusyPreview = isBusyPreview,
        showCloseButton = false,
        onOpenAppearance = onOpenAppearance,
        centerByRow = centerByRow,
        hiddenNoteKeys = hiddenNoteKeys,
        hiddenCustomIds = hiddenCustomIds,
        onOpenReportContent = onOpenReportContent,
        onRefreshPreview = onRefreshPreview,
        onSaveReportToRoom = onSaveReportToRoom,
        onDeleteSavedReport = onDeleteSavedReport,
        onSavePdfToPhone = onSavePdfToPhone,
        onSavePdfViaSaf = onSavePdfViaSaf,
        onSharePdf = onSharePdf,
        onSaveImageToPhone = onSaveImageToPhone,
        onShareImage = onShareImage,
        onSendWhatsApp = onSendWhatsApp,
        onShareText = onShareText,
        onCopyText = onCopyText,
        onOpenLimits = onOpenLimits,
        onOpenExteriorLimits = onOpenExteriorLimits,
        limitsKey = limitsKey,
        onWipeRow = onWipeRow,
        onDismiss = {},
      )
    }
  }

  if (showBlockPicker) {
    BlockPickerDialog(
      currentBlock = block,
      blockCommentCounts = blockCommentCounts,
      onSelect = {
        onSelectBlock(it)
        showBlockPicker = false
      },
      onDismiss = { showBlockPicker = false },
    )
  }

  if (showLinePrefixPicker) {
    LinePrefixPickerDialog(
      currentPrefix = linePrefix,
      onSelect = {
        onSelectLinePrefix(it)
        showLinePrefixPicker = false
      },
      onDismiss = { showLinePrefixPicker = false },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsSheet(
  block: String,
  row: Int,
  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  siteDirections: SiteDirections = SiteDirections(),
  appearance: ReportAppearanceConfig = ReportAppearanceConfig(),
  customCommentTypes: List<CustomCommentType> = emptyList(),
  noteTypeTitles: Map<String, String> = emptyMap(),
  rowCells: Map<PointCoord, PileNotes>,
  rowActualSlopes: Map<Int, CenterSlopeActual>,
  fixedSlopeRow: SlopeRowData?,
  blockCellsByRow: Map<Int, Map<PointCoord, PileNotes>>,
  blockActualSlopesByRow: Map<Int, Map<Int, CenterSlopeActual>>,
  blockFixedSlopesByRow: Map<Int, SlopeRowData>,
  savedReports: List<ReportSnapshotEntity>,
  previewBitmaps: List<Bitmap>,
  isBusyExport: Boolean,
  isBusyPreview: Boolean = false,
  onOpenAppearance: () -> Unit = {},
  centerByRow: Map<Int, Int> = emptyMap(),
  hiddenNoteKeys: Set<String> = emptySet(),
  hiddenCustomIds: Set<String> = emptySet(),
  onOpenReportContent: () -> Unit = {},
  onRefreshPreview: (ReportMode) -> Unit,
  onSaveReportToRoom: (scopeFullBlock: Boolean, mode: ReportMode, reportText: String) -> Unit,
  onDeleteSavedReport: (Long) -> Unit,
  onSavePdfToPhone: (ReportMode) -> Unit,
  onSavePdfViaSaf: (ReportMode) -> Unit,
  onSharePdf: (ReportMode) -> Unit,
  onSaveImageToPhone: (ReportMode) -> Unit = {},
  onShareImage: (ReportMode) -> Unit = {},
  onSendWhatsApp: (String) -> Unit,
  onShareText: (String) -> Unit,
  onCopyText: (String) -> Unit,
  onOpenLimits: () -> Unit,
  onOpenExteriorLimits: () -> Unit = onOpenLimits,
  limitsKey: Any? = null,
  onWipeRow: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ext = LocalPilingColors.current
  val sheetTitleColor =
    if (ext.isDark && appearance.titleColorHex.equals("#10222B", ignoreCase = true)) {
      MaterialTheme.colorScheme.onSurface
    } else {
      PilingMath.parseComposeColor(appearance.titleColorHex, MaterialTheme.colorScheme.onSurface)
    }
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 16.dp)
          .padding(bottom = 16.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
      ) {
        Text(
          text = appearance.reportTitle.ifBlank { "Mechanical pilling self 4" },
          style = MaterialTheme.typography.titleLarge,
          color = sheetTitleColor,
          modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onOpenAppearance) {
          Icon(
            imageVector = Icons.Default.Palette,
            contentDescription = "تخصيص الألوان والعناوين",
            tint = PilingMath.parseComposeColor(appearance.p6ColorHex, AccentTeal),
          )
        }
      }
      ReportsContent(
        block = block,
        row = row,
        linePrefix = linePrefix,
        siteDirections = siteDirections,
        appearance = appearance,
        customCommentTypes = customCommentTypes,
        noteTypeTitles = noteTypeTitles,
        rowCells = rowCells,
        rowActualSlopes = rowActualSlopes,
        fixedSlopeRow = fixedSlopeRow,
        blockCellsByRow = blockCellsByRow,
        blockActualSlopesByRow = blockActualSlopesByRow,
        blockFixedSlopesByRow = blockFixedSlopesByRow,
        savedReports = savedReports,
        previewBitmaps = previewBitmaps,
        isBusyExport = isBusyExport,
        isBusyPreview = isBusyPreview,
        showCloseButton = true,
        onOpenAppearance = onOpenAppearance,
        onRefreshPreview = onRefreshPreview,
        onSaveReportToRoom = onSaveReportToRoom,
        onDeleteSavedReport = onDeleteSavedReport,
        onSavePdfToPhone = onSavePdfToPhone,
        onSavePdfViaSaf = onSavePdfViaSaf,
        onSharePdf = onSharePdf,
        onSaveImageToPhone = onSaveImageToPhone,
        onShareImage = onShareImage,
        onSendWhatsApp = onSendWhatsApp,
        onShareText = onShareText,
        onCopyText = onCopyText,
        onOpenLimits = {
          onDismiss()
          onOpenLimits()
        },
        onOpenExteriorLimits = {
          onDismiss()
          onOpenExteriorLimits()
        },
        limitsKey = limitsKey,
        onWipeRow = onWipeRow,
        centerByRow = centerByRow,
        hiddenNoteKeys = hiddenNoteKeys,
        hiddenCustomIds = hiddenCustomIds,
        onOpenReportContent = onOpenReportContent,
        onDismiss = onDismiss,
      )
    }
  }
}

@Composable
private fun ReportsContent(
  block: String,
  row: Int,
  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  siteDirections: SiteDirections = SiteDirections(),
  appearance: ReportAppearanceConfig = ReportAppearanceConfig(),
  customCommentTypes: List<CustomCommentType> = emptyList(),
  noteTypeTitles: Map<String, String> = emptyMap(),
  rowCells: Map<PointCoord, PileNotes>,
  rowActualSlopes: Map<Int, CenterSlopeActual>,
  fixedSlopeRow: SlopeRowData?,
  blockCellsByRow: Map<Int, Map<PointCoord, PileNotes>>,
  blockActualSlopesByRow: Map<Int, Map<Int, CenterSlopeActual>>,
  blockFixedSlopesByRow: Map<Int, SlopeRowData>,
  savedReports: List<ReportSnapshotEntity>,
  previewBitmaps: List<Bitmap>,
  isBusyExport: Boolean,
  isBusyPreview: Boolean = false,
  showCloseButton: Boolean,
  onOpenAppearance: () -> Unit = {},
  onRefreshPreview: (ReportMode) -> Unit,
  onSaveReportToRoom: (scopeFullBlock: Boolean, mode: ReportMode, reportText: String) -> Unit,
  onDeleteSavedReport: (Long) -> Unit,
  onSavePdfToPhone: (ReportMode) -> Unit,
  onSavePdfViaSaf: (ReportMode) -> Unit,
  onSharePdf: (ReportMode) -> Unit,
  onSaveImageToPhone: (ReportMode) -> Unit = {},
  onShareImage: (ReportMode) -> Unit = {},
  onSendWhatsApp: (String) -> Unit,
  onShareText: (String) -> Unit,
  onCopyText: (String) -> Unit,
  onOpenLimits: () -> Unit,
  onOpenExteriorLimits: () -> Unit = onOpenLimits,
  limitsKey: Any? = null,
  onWipeRow: () -> Unit,
  centerByRow: Map<Int, Int> = emptyMap(),
  hiddenNoteKeys: Set<String> = emptySet(),
  hiddenCustomIds: Set<String> = emptySet(),
  onOpenReportContent: () -> Unit = {},
  onDismiss: () -> Unit,
) {
  val ext = LocalPilingColors.current
  var reportMode by remember { mutableStateOf(ReportMode.LIST) }
  var fullBlockScope by remember { mutableStateOf(false) }
  var showListVisualPreview by remember { mutableStateOf(false) }
  var fullscreenPage by remember { mutableStateOf<Int?>(null) }
  var wipeArmed by remember { mutableStateOf(false) }
  val rowStats = remember(rowCells, rowActualSlopes) { computeRowReportStats(rowCells, rowActualSlopes) }

  val initialReportText =
    remember(
      block,
      row,
      linePrefix,
      siteDirections,
      appearance.reportTitle,
      customCommentTypes,
      noteTypeTitles,
      fullBlockScope,
      rowCells,
      rowActualSlopes,
      fixedSlopeRow,
      blockCellsByRow,
      blockActualSlopesByRow,
      blockFixedSlopesByRow,
      centerByRow,
      hiddenNoteKeys,
      hiddenCustomIds,
    ) {
      if (fullBlockScope) {
        PilingMath.buildScopedTextReport(
          block = block,
          scopeRow = null,
          cellsByRow = blockCellsByRow,
          actualSlopesByRow = blockActualSlopesByRow,
          fixedSlopesByRow = blockFixedSlopesByRow,
          linePrefix = linePrefix,
          reportTitle = appearance.reportTitle,
          customCommentTypes = customCommentTypes,
          noteTypeTitles = noteTypeTitles,
          siteDirections = siteDirections,
          centerByRow = centerByRow,
          hiddenNoteKeys = hiddenNoteKeys,
          hiddenCustomIds = hiddenCustomIds,
        )
      } else {
        PilingMath.buildTextReport(
          block = block,
          row = row,
          rowCells = rowCells,
          rowActualSlopes = rowActualSlopes,
          fixedSlopeRow = fixedSlopeRow,
          linePrefix = linePrefix,
          reportTitle = appearance.reportTitle,
          customCommentTypes = customCommentTypes,
          noteTypeTitles = noteTypeTitles,
          siteDirections = siteDirections,
          centerCol = centerByRow[row],
          hiddenNoteKeys = hiddenNoteKeys,
          hiddenCustomIds = hiddenCustomIds,
        )
      }
    }
  var editableText by remember(initialReportText) { mutableStateOf(initialReportText) }

  LaunchedEffect(reportMode, block, row, linePrefix, siteDirections, appearance, customCommentTypes, noteTypeTitles, rowCells, rowActualSlopes, limitsKey) {
    onRefreshPreview(reportMode)
  }

  Column(modifier = Modifier.fillMaxWidth()) {
    ReportSummaryStrip(
      block = block,
      row = row,
      commentedPilesCount = rowStats.commentedPiles,
      activeLinesCount = rowStats.activeLines,
      distancesCount = rowStats.distancesCount,
      actualSlopesCount = rowStats.actualSlopesCount,
      modifier = Modifier.padding(bottom = 10.dp),
    )

    OutlinedButton(
      onClick = onOpenAppearance,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, PilingMath.parseComposeColor(appearance.p6ColorHex, AccentTeal).copy(alpha = 0.55f)),
      modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).heightIn(min = 48.dp).testTag("customize_report_appearance_button"),
    ) {
      Icon(
        imageVector = Icons.Default.Palette,
        contentDescription = null,
        tint = PilingMath.parseComposeColor(appearance.p6ColorHex, AccentTeal),
      )
      Spacer(Modifier.width(8.dp))
      Text("تخصيص الألوان والعناوين")
    }
    OutlinedButton(
      onClick = onOpenReportContent,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, ext.lineBorder),
      modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).heightIn(min = 48.dp).testTag("report_content_button"),
    ) {
      Icon(
        imageVector = Icons.Default.Checklist,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(Modifier.width(8.dp))
      Text("محتوى التقارير (تحديد الكومنتات)")
    }
    // 2x2 segmented report mode selector
    Column(
      verticalArrangement = Arrangement.spacedBy(4.dp),
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(MaterialTheme.colorScheme.surface)
          .border(1.dp, ext.lineBorder, RoundedCornerShape(14.dp))
          .padding(4.dp),
    ) {
      val pairs =
        listOf(ReportMode.LIST to ReportMode.MATRIX, ReportMode.DISTANCES to ReportMode.CIRCLES)
      pairs.forEach { (leftMode, rightMode) ->
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
          listOf(leftMode, rightMode).forEach { mode ->
            val selected = reportMode == mode
            Surface(
              onClick = { reportMode = mode },
              shape = RoundedCornerShape(10.dp),
              color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
              shadowElevation = if (selected) 2.dp else 0.dp,
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("report_tab_${mode.key}"),
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(
                  text = mode.label,
                  style = MaterialTheme.typography.labelLarge,
                  color =
                    if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                )
              }
            }
          }
        }
      }
    }

    Spacer(Modifier.height(12.dp))

    if (reportMode == ReportMode.LIST) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
      ) {
        SegmentChoiceButton(
          label = "تعديل النص / واتساب",
          selected = !showListVisualPreview,
          onClick = { showListVisualPreview = false },
          modifier = Modifier.weight(1f).testTag("list_submode_text"),
        )
        SegmentChoiceButton(
          label = "معاينة صفحة A4",
          selected = showListVisualPreview,
          onClick = { showListVisualPreview = true },
          modifier = Modifier.weight(1f).testTag("list_submode_preview"),
        )
      }

      if (showListVisualPreview) {
        ZoomableA4Preview(
          bitmaps = previewBitmaps,
          row = row,
          block = block,
          mode = ReportMode.LIST,
          isBusyPreview = isBusyPreview,
          onOpenFullscreen = { page -> fullscreenPage = page },
        )
      } else {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) {
          SegmentChoiceButton(
            label = "Row $row فقط",
            selected = !fullBlockScope,
            onClick = { fullBlockScope = false },
            modifier = Modifier.weight(1f),
          )
          SegmentChoiceButton(
            label = "كامل البلوك (R1–R3)",
            selected = fullBlockScope,
            onClick = { fullBlockScope = true },
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = editableText,
          onValueChange = { editableText = it },
          modifier = Modifier.fillMaxWidth().heightIn(min = 210.dp),
        )
      }
      Spacer(Modifier.height(10.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
          onClick = { onSavePdfToPhone(ReportMode.LIST) },
          enabled = !isBusyExport,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("report_save_pdf_button"),
        ) {
          Icon(Icons.Default.Download, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text(if (isBusyExport) "جارٍ الحفظ..." else "حفظ PDF على الهاتف")
        }
        OutlinedButton(
          onClick = { onSavePdfViaSaf(ReportMode.LIST) },
          enabled = !isBusyExport,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Icon(Icons.Default.FolderOpen, contentDescription = "اختر مجلد")
        }
      }

      Spacer(Modifier.height(8.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = { onSaveImageToPhone(ReportMode.LIST) },
          enabled = !isBusyExport,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("list_save_image_button"),
        ) {
          Icon(Icons.Default.Image, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text("حفظ كصورة HD", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(
          onClick = { onShareImage(ReportMode.LIST) },
          enabled = !isBusyExport,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("list_share_image_button"),
        ) {
          Icon(Icons.Default.Share, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text("مشاركة كصورة", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }

      Spacer(Modifier.height(8.dp))

      Button(
        onClick = { onSendWhatsApp(editableText) },
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("report_whatsapp_button"),
      ) {
        Text("إرسال على واتساب")
      }

      Spacer(Modifier.height(8.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
          onClick = { onShareText(editableText) },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
          Text("مشاركة النص")
        }
        OutlinedButton(
          onClick = { onCopyText(editableText) },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
          Text("نسخ")
        }
      }

      Spacer(Modifier.height(8.dp))

      OutlinedButton(
        onClick = { onSaveReportToRoom(fullBlockScope, ReportMode.LIST, editableText) },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_report_room_button"),
      ) {
        Icon(Icons.Default.BookmarkAdd, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("حفظ التقرير في قاعدة البيانات المحلية")
      }
    } else {
      // Zoomable & Pannable A4 Preview
      ZoomableA4Preview(
        bitmaps = previewBitmaps,
        row = row,
        block = block,
        mode = reportMode,
        isBusyPreview = isBusyPreview,
        onOpenFullscreen = { page -> fullscreenPage = page },
      )

      Spacer(Modifier.height(10.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
          onClick = { onSavePdfToPhone(reportMode) },
          enabled = !isBusyExport,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("matrix_save_pdf_button"),
        ) {
          Icon(Icons.Default.Download, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text(
            if (isBusyExport) "جارٍ الحفظ..."
            else when (reportMode) {
              ReportMode.CIRCLES -> "حفظ كشف الدوائر PDF"
              ReportMode.DISTANCES -> "حفظ كشف المسافات PDF"
              else -> "حفظ الكشف PDF على الهاتف"
            }
          )
        }
        OutlinedButton(
          onClick = { onSavePdfViaSaf(reportMode) },
          enabled = !isBusyExport,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Icon(Icons.Default.FolderOpen, contentDescription = "اختر مجلد الحفظ")
        }
      }

      Spacer(Modifier.height(8.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
          onClick = { onSaveImageToPhone(reportMode) },
          enabled = !isBusyExport,
          shape = RoundedCornerShape(14.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.secondary,
              contentColor = MaterialTheme.colorScheme.onSecondary,
            ),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("report_save_image_button"),
        ) {
          Icon(Icons.Default.Image, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text("حفظ كصورة HD", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(
          onClick = { onShareImage(reportMode) },
          enabled = !isBusyExport,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("report_share_image_button"),
        ) {
          Icon(Icons.Default.Share, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text("مشاركة كصورة", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }

      Spacer(Modifier.height(8.dp))

      Button(
        onClick = { onSharePdf(reportMode) },
        enabled = !isBusyExport,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
      ) {
        Icon(Icons.Default.Share, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text(if (reportMode == ReportMode.CIRCLES) "مشاركة كشف الدوائر PDF" else "مشاركة الكشف PDF")
      }

      if (reportMode == ReportMode.DISTANCES) {
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(
            onClick = onOpenLimits,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("report_standard_limits_button"),
          ) {
            Text("⚙ حدود باقي الصفوف", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          OutlinedButton(
            onClick = onOpenExteriorLimits,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("report_exterior_limits_button"),
          ) {
            Text("⚙ حدود Exterior", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }

    Spacer(Modifier.height(14.dp))

    if (savedReports.isNotEmpty()) {
      val dateFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.US) }
      Text(
        text = "التقارير المحفوظة في قاعدة البيانات (${savedReports.size})",
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
      )
      savedReports.take(10).forEach { rep ->
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, ext.lineBorder),
          modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${rep.reportTitle} · ${rep.block} (${rep.scopeLabel})",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${rep.noteCount} نقطة · ${dateFmt.format(Date(rep.createdAt))}",
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            IconButton(
              onClick = {
                reportMode = ReportMode.LIST
                editableText = rep.reportText
              },
            ) {
              Icon(Icons.Default.FolderOpen, contentDescription = "عرض التقرير", tint = StatusOkGreen)
            }
            IconButton(onClick = { onShareText(rep.reportText) }) {
              Icon(Icons.Default.Share, contentDescription = "مشاركة التقرير")
            }
            IconButton(onClick = { onDeleteSavedReport(rep.id) }) {
              Icon(Icons.Default.Delete, contentDescription = "حذف التقرير", tint = StatusBadRed)
            }
          }
        }
      }
      Spacer(Modifier.height(6.dp))
    }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      OutlinedButton(
        onClick = {
          if (!wipeArmed) {
            wipeArmed = true
          } else {
            wipeArmed = false
            onWipeRow()
          }
        },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, StatusBadRed),
        colors =
          if (wipeArmed) {
            ButtonDefaults.outlinedButtonColors(containerColor = StatusBadRed, contentColor = Color.White)
          } else {
            ButtonDefaults.outlinedButtonColors(contentColor = StatusBadRed)
          },
        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
      ) {
        Text(if (wipeArmed) "اضغط مرة أخرى للتأكيد" else "مسح بيانات Row $row")
      }

      if (showCloseButton) {
        OutlinedButton(
          onClick = onDismiss,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
          Text("إغلاق")
        }
      }
    }
  }

  fullscreenPage?.let { initialPage ->
    FullscreenReportPreviewDialog(
      bitmaps = previewBitmaps,
      initialPage = initialPage,
      block = block,
      row = row,
      mode = reportMode,
      isBusyExport = isBusyExport,
      onSavePdf = { onSavePdfToPhone(reportMode) },
      onSaveImage = { onSaveImageToPhone(reportMode) },
      onSharePdf = { onSharePdf(reportMode) },
      onDismiss = { fullscreenPage = null },
    )
  }
}
