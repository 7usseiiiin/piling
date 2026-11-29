package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Visibility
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
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.StatusBadRed
import com.example.ui.theme.StatusOkGreen
import com.example.ui.theme.WhatsAppGreen
import com.example.ui.theme.localizedAppearanceText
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
  visibleRows: Set<Int> = setOf(1, 2, 3),
  visibleExteriorLines: Set<Int> = PilingConstants.ALL_EXTERIOR_LINES,
  tJointLines: Set<Int> = emptySet(),
  rowCells: Map<PointCoord, PileNotes>,
  rowActualSlopes: Map<Int, CenterSlopeActual>,
  fixedSlopeRow: SlopeRowData?,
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
  onOpenVisibleRows: () -> Unit = {},
  onOpenExteriorLines: () -> Unit = {},
  onOpenMenu: () -> Unit,
  onRefreshPreview: (ReportMode) -> Unit,
  onSaveReportToRoom: (mode: ReportMode, reportText: String) -> Unit,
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
  canWipeRow: Boolean = true,
  modifier: Modifier = Modifier,
  language: String = "ar",
) {
  val strings = LocalAppStrings.current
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
              text = localizedAppearanceText(
                appearance.reportTitle,
                "Mechanical pilling self 4",
                "Mechanical pilling self 4",
                strings,
              ),
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.ExtraBold,
              color = headerTitleColor,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }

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
                contentDescription = strings["Choose block"],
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
                contentDescription = strings["Menu & phone storage"],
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
                    .background(AccentIndigo)
              )
            }
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 10.dp),
        ) {
          LinePrefixPillButton(
            linePrefix = linePrefix,
            onClick = { showLinePrefixPicker = true },
            modifier = Modifier.testTag("reports_line_prefix_button"),
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier =
              Modifier.weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.background)
                .border(1.dp, ext.lineBorder, RoundedCornerShape(14.dp))
                .padding(3.dp),
          ) {
            for (r in (1..PilingConstants.ROWS).filter { it in visibleRows }) {
              val selected = r == row
              Surface(
                onClick = { onSelectRow(r) },
                shape = RoundedCornerShape(11.dp),
                color =
                  if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shadowElevation = if (selected) 1.dp else 0.dp,
                modifier = Modifier.weight(1f).heightIn(min = 42.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = strings.format("Row %1\$d", r),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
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
        visibleRows = visibleRows,
        onOpenVisibleRows = onOpenVisibleRows,
        visibleExteriorLines = visibleExteriorLines,
        tJointLines = tJointLines,
        onOpenExteriorLines = onOpenExteriorLines,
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
        canWipeRow = canWipeRow,
        onDismiss = {},
        language = language,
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
  visibleExteriorLines: Set<Int> = PilingConstants.ALL_EXTERIOR_LINES,
  tJointLines: Set<Int> = emptySet(),
  savedReports: List<ReportSnapshotEntity>,
  previewBitmaps: List<Bitmap>,
  isBusyExport: Boolean,
  isBusyPreview: Boolean = false,
  onOpenAppearance: () -> Unit = {},
  centerByRow: Map<Int, Int> = emptyMap(),
  hiddenNoteKeys: Set<String> = emptySet(),
  hiddenCustomIds: Set<String> = emptySet(),
  onOpenReportContent: () -> Unit = {},
  visibleRows: Set<Int> = setOf(1, 2, 3),
  onOpenVisibleRows: () -> Unit = {},
  onOpenExteriorLines: () -> Unit = {},
  onRefreshPreview: (ReportMode) -> Unit,
  onSaveReportToRoom: (mode: ReportMode, reportText: String) -> Unit,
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
  canWipeRow: Boolean = true,
  onDismiss: () -> Unit,
  language: String = "ar",
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val strings = LocalAppStrings.current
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
          text = localizedAppearanceText(
            appearance.reportTitle,
            "Mechanical pilling self 4",
            "Mechanical pilling self 4",
            strings,
          ),
          style = MaterialTheme.typography.titleLarge,
          color = sheetTitleColor,
          modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onOpenAppearance) {
          Icon(
            imageVector = Icons.Default.Palette,
            contentDescription = strings["Customize colors and titles"],
            tint = PilingMath.parseComposeColor(appearance.p6ColorHex, AccentIndigo),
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
        canWipeRow = canWipeRow,
        centerByRow = centerByRow,
        hiddenNoteKeys = hiddenNoteKeys,
        hiddenCustomIds = hiddenCustomIds,
        onOpenReportContent = onOpenReportContent,
        visibleExteriorLines = visibleExteriorLines,
        tJointLines = tJointLines,
        onOpenExteriorLines = {
          onDismiss()
          onOpenExteriorLines()
        },
        onDismiss = onDismiss,
        language = language,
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
  visibleExteriorLines: Set<Int> = PilingConstants.ALL_EXTERIOR_LINES,
  tJointLines: Set<Int> = emptySet(),
  savedReports: List<ReportSnapshotEntity>,
  previewBitmaps: List<Bitmap>,
  isBusyExport: Boolean,
  isBusyPreview: Boolean = false,
  showCloseButton: Boolean,
  onOpenAppearance: () -> Unit = {},
  onRefreshPreview: (ReportMode) -> Unit,
  onSaveReportToRoom: (mode: ReportMode, reportText: String) -> Unit,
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
  canWipeRow: Boolean = true,
  centerByRow: Map<Int, Int> = emptyMap(),
  hiddenNoteKeys: Set<String> = emptySet(),
  hiddenCustomIds: Set<String> = emptySet(),
  onOpenReportContent: () -> Unit = {},
  visibleRows: Set<Int> = setOf(1, 2, 3),
  onOpenVisibleRows: () -> Unit = {},
  onOpenExteriorLines: () -> Unit = {},
  onDismiss: () -> Unit,
  language: String,
) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  var reportMode by remember { mutableStateOf(ReportMode.LIST) }
  var showListVisualPreview by remember { mutableStateOf(false) }
  var fullscreenPage by remember { mutableStateOf<Int?>(null) }
  var wipeArmed by remember { mutableStateOf(false) }
  val rowStats =
    remember(rowCells, rowActualSlopes, visibleExteriorLines) {
      computeRowReportStats(rowCells, rowActualSlopes, visibleExteriorLines)
    }

  val initialReportText =
    remember(
      block,
      row,
      linePrefix,
      siteDirections,
      appearance.reportTitle,
      customCommentTypes,
      noteTypeTitles,
      rowCells,
      rowActualSlopes,
      fixedSlopeRow,
      centerByRow,
      hiddenNoteKeys,
      hiddenCustomIds,
      visibleExteriorLines,
      tJointLines,
      language,
    ) {
      PilingMath.buildTextReport(
        block = block,
        row = row,
        rowCells = rowCells,
        rowActualSlopes = rowActualSlopes,
        fixedSlopeRow = fixedSlopeRow,
        linePrefix = linePrefix,
        reportTitle = localizedAppearanceText(
          appearance.reportTitle,
          "Mechanical pilling self 4",
          "Mechanical pilling self 4",
          strings,
        ),
        customCommentTypes = customCommentTypes,
        noteTypeTitles = noteTypeTitles,
        siteDirections = siteDirections,
        centerCol = centerByRow[row],
        hiddenNoteKeys = hiddenNoteKeys,
        hiddenCustomIds = hiddenCustomIds,
        visibleExteriorLines = visibleExteriorLines,
        tJointLines = tJointLines,
        language = language,
      )
    }
  var editableText by remember(initialReportText) { mutableStateOf(initialReportText) }

  LaunchedEffect(
    reportMode,
    block,
    row,
    linePrefix,
    siteDirections,
    appearance,
    customCommentTypes,
    noteTypeTitles,
    rowCells,
    rowActualSlopes,
    limitsKey,
    visibleExteriorLines,
    tJointLines,
    language,
  ) {
    onRefreshPreview(reportMode)
  }

  Column(modifier = Modifier.fillMaxWidth()) {
    ReportSummaryStrip(
      commentedPilesCount = rowStats.commentedPiles,
      activeLinesCount = rowStats.activeLines,
      distancesCount = rowStats.distancesCount,
      actualSlopesCount = rowStats.actualSlopesCount,
      modifier = Modifier.padding(bottom = 10.dp),
    )

    val visibleLineLabels =
      visibleExteriorLines.sorted().joinToString(" · ") { "$linePrefix$it" }
        .ifEmpty { strings["Hidden"] }
    val visibleRowLabels =
      visibleRows.sorted().joinToString(" · ") { it.toString() }
        .ifEmpty { strings["Hidden"] }
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
    ) {
      OutlinedButton(
        onClick = onOpenVisibleRows,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ext.lineBorder),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = Modifier.weight(1f).heightIn(min = 56.dp).testTag("reports_open_visible_rows"),
      ) {
        Icon(
          imageVector = Icons.Default.Visibility,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = strings["Visible rows"],
            style = MaterialTheme.typography.labelSmall,
            color = ext.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = visibleRowLabels,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
      OutlinedButton(
        onClick = onOpenExteriorLines,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ext.lineBorder),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = Modifier.weight(1f).heightIn(min = 56.dp).testTag("reports_open_exterior_lines"),
      ) {
        Icon(
          imageVector = Icons.Default.Visibility,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = strings["Visible lines"],
            style = MaterialTheme.typography.labelSmall,
            color = ext.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = visibleLineLabels,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    OutlinedButton(
      onClick = onOpenAppearance,
      shape = RoundedCornerShape(12.dp),
      border = BorderStroke(1.dp, PilingMath.parseComposeColor(appearance.p6ColorHex, AccentIndigo).copy(alpha = 0.55f)),
      modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).heightIn(min = 48.dp).testTag("customize_report_appearance_button"),
    ) {
      Icon(
        imageVector = Icons.Default.Palette,
        contentDescription = null,
        tint = PilingMath.parseComposeColor(appearance.p6ColorHex, AccentIndigo),
      )
      Spacer(Modifier.width(8.dp))
      Text(strings["Customize colors and titles"])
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
      Text(strings["Report content (select comments)"])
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
        listOf(
          ReportMode.LIST to ReportMode.MATRIX,
          ReportMode.DISTANCES to ReportMode.CIRCLES,
          ReportMode.SUMMARY to ReportMode.ISSUES,
        )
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
                  text = mode.label(language),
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
          label = strings["Edit text / WhatsApp"],
          selected = !showListVisualPreview,
          onClick = { showListVisualPreview = false },
          modifier = Modifier.weight(1f).testTag("list_submode_text"),
        )
        SegmentChoiceButton(
          label = strings["A4 page preview"],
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
          Text(strings[if (isBusyExport) "Saving…" else "Save PDF to phone"])
        }
        OutlinedButton(
          onClick = { onSavePdfViaSaf(ReportMode.LIST) },
          enabled = !isBusyExport,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Icon(Icons.Default.FolderOpen, contentDescription = strings["Choose folder"])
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
          Text(strings["Save as HD image"], maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(
          onClick = { onShareImage(ReportMode.LIST) },
          enabled = !isBusyExport,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("list_share_image_button"),
        ) {
          Icon(Icons.Default.Share, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text(strings["Share as image"], maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }

      Spacer(Modifier.height(8.dp))

      Button(
        onClick = { onSendWhatsApp(editableText) },
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("report_whatsapp_button"),
      ) {
        Text(strings["Send via WhatsApp"])
      }

      Spacer(Modifier.height(8.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
          onClick = { onShareText(editableText) },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
          Text(strings["Share text"])
        }
        OutlinedButton(
          onClick = { onCopyText(editableText) },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
          Text(strings["Copy"])
        }
      }

      Spacer(Modifier.height(8.dp))

      OutlinedButton(
        onClick = { onSaveReportToRoom(ReportMode.LIST, editableText) },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_report_room_button"),
      ) {
        Icon(Icons.Default.BookmarkAdd, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text(strings["Save report to local database"])
      }
    } else {
      // Zoomable & Pannable A4 Preview
      ZoomableA4Preview(
        bitmaps = previewBitmaps,
        row = row,
        block = block,
        mode = reportMode,
        scopeLabel = null,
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
            if (isBusyExport) strings["Saving…"]
            else when (reportMode) {
              ReportMode.CIRCLES -> strings["Save circle sheet PDF"]
              ReportMode.DISTANCES -> strings["Save distance sheet PDF"]
              ReportMode.SUMMARY -> strings["Save executive summary PDF"]
              ReportMode.ISSUES -> strings["Save non-conformance report PDF"]
              else -> strings["Save sheet PDF to phone"]
            }
          )
        }
        OutlinedButton(
          onClick = { onSavePdfViaSaf(reportMode) },
          enabled = !isBusyExport,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Icon(Icons.Default.FolderOpen, contentDescription = strings["Choose save folder"])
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
          Text(strings["Save as HD image"], maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(
          onClick = { onShareImage(reportMode) },
          enabled = !isBusyExport,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("report_share_image_button"),
        ) {
          Icon(Icons.Default.Share, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text(strings["Share as image"], maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        Text(
          when (reportMode) {
            ReportMode.CIRCLES -> strings["Share circle sheet PDF"]
            ReportMode.SUMMARY -> strings["Share executive summary PDF"]
            ReportMode.ISSUES -> strings["Share non-conformance report PDF"]
            else -> strings["Share sheet PDF"]
          }
        )
      }

      if (reportMode == ReportMode.DISTANCES) {
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          OutlinedButton(
            onClick = onOpenLimits,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("report_standard_limits_button"),
          ) {
            Text(strings["⚙ Limits for other rows"], maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
          OutlinedButton(
            onClick = onOpenExteriorLimits,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("report_exterior_limits_button"),
          ) {
            Text(strings["⚙ Exterior limits"], maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }

    Spacer(Modifier.height(14.dp))

    if (savedReports.isNotEmpty()) {
      val dateFmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.US) }
      Text(
        text = strings.format("Saved reports in local database (%1\$d)", savedReports.size),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
      )
      savedReports.take(10).forEach { rep ->
        val savedMode = ReportMode.entries.firstOrNull { it.key == rep.modeKey }
        val savedModeLabel = savedMode?.label(language) ?: rep.modeKey
        val savedScopeLabel = strings.format("Row %1\$d", rep.row)
        val savedTitle = localizedAppearanceText(
          rep.reportTitle,
          "Mechanical pilling self 4",
          "Mechanical pilling self 4",
          strings,
        )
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
                text = "$savedTitle · ${rep.block} ($savedScopeLabel) · $savedModeLabel",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = strings.format(
                  "%1\$d points · %2\$s",
                  rep.noteCount,
                  dateFmt.format(Date(rep.createdAt)),
                ),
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
              Icon(Icons.Default.FolderOpen, contentDescription = strings["View report"], tint = StatusOkGreen)
            }
            IconButton(onClick = { onShareText(rep.reportText) }) {
              Icon(Icons.Default.Share, contentDescription = strings["Share report"])
            }
            IconButton(onClick = { onDeleteSavedReport(rep.id) }) {
              Icon(Icons.Default.Delete, contentDescription = strings["Delete report"], tint = StatusBadRed)
            }
          }
        }
      }
      Spacer(Modifier.height(6.dp))
    }

    if (canWipeRow || showCloseButton) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        if (canWipeRow) {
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
            Text(
              if (wipeArmed) strings["Tap again to confirm"]
              else strings.format("Clear data for Row %1\$d", row)
            )
          }
        }

        if (showCloseButton) {
          OutlinedButton(
            onClick = onDismiss,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          ) {
            Text(strings["Close"])
          }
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
      scopeLabel = null,
      isBusyExport = isBusyExport,
      onSavePdf = { onSavePdfToPhone(reportMode) },
      onSaveImage = { onSaveImageToPhone(reportMode) },
      onSharePdf = { onSharePdf(reportMode) },
      onDismiss = { fullscreenPage = null },
    )
  }
}
