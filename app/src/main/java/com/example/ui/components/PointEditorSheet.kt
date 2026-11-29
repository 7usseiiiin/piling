package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.AugerNote
import com.example.domain.model.CenterSlopeActual
import com.example.domain.model.CustomCommentType
import com.example.domain.model.DistMoveNote
import com.example.domain.model.DistanceLimit
import com.example.domain.model.DthNote
import com.example.domain.model.LineDistMeasurement
import com.example.domain.model.LineInstructionGroup
import com.example.domain.model.NoteType
import com.example.domain.model.PileNotes
import com.example.domain.model.PilingConstants
import com.example.domain.model.PilingMath
import com.example.domain.model.PointCoord
import com.example.domain.model.SiteDirections
import com.example.domain.model.SlopeRowData
import com.example.ui.theme.DthOrange
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.StatusBadRed
import com.example.ui.theme.StatusOkGreen
import kotlinx.coroutines.delay

private const val LEGACY_ALIGNMENT_SAME_DIRECTION = "نفس الاتجاه"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PointEditorSheet(
  coord: PointCoord?,
  bulkCount: Int,
  block: String,
  row: Int,
  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  siteDirections: SiteDirections = SiteDirections(),
  centerCol: Int = PilingConstants.MID,
  slopeArrowFlip: Boolean = false,
  hiddenReportNoteKeys: Set<String> = emptySet(),
  hiddenReportCustomIds: Set<String> = emptySet(),
  customCommentTypes: List<CustomCommentType> = emptyList(),
  noteTypeTitles: Map<String, String> = emptyMap(),
  initialNotes: PileNotes,
  initialCenterActual: CenterSlopeActual?,
  fixedSlopeRow: SlopeRowData?,
  onSaveSingle: (PointCoord, PileNotes, CenterSlopeActual?, Boolean) -> Unit,
  onClearSingle: (PointCoord) -> Unit,
  onSaveAndNext: (PointCoord, PileNotes, CenterSlopeActual?) -> Unit,
  onApplyBulk: (PileNotes, Boolean) -> Unit,
  onOpenLineDistances: (Int) -> Unit = {},
  onAddCustomComment: (name: String, symbol: String, colorHex: String) -> Unit = { _, _, _ -> },
  onOpenCommentsManager: (() -> Unit)? = null,
  onShowError: (String) -> Unit,
  onDismiss: () -> Unit,
  initialTab: PointEditorTab = PointEditorTab.COMMENTS,
  rowCells: Map<PointCoord, PileNotes> = emptyMap(),
  rowActualSlopes: Map<Int, CenterSlopeActual> = emptyMap(),
  limits: Map<Int, DistanceLimit> = emptyMap(),
  onSelectPile: (PointCoord) -> Unit = {},
  onSaveLineDistances: (Int, Map<Int, String>, Boolean) -> Unit = { _, _, _ -> },
  onAutoAdjustLine: (Int, Map<Int, String>) -> Unit = { _, _ -> },
  onOpenLimitsFromDistances: ((Int, PointCoord?, PointEditorTab) -> Unit)? = null,
  onNavigateLine: (Int) -> Unit = {},
) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current

  var localCoord by remember(coord) { mutableStateOf(coord) }
  val effectiveCoord = localCoord
  var allowDismiss by remember(effectiveCoord == null) { mutableStateOf(false) }
  val allowDismissState by rememberUpdatedState(allowDismiss)
  val isBulkMode by rememberUpdatedState(effectiveCoord == null)
  val sheetState =
    rememberModalBottomSheetState(
      skipPartiallyExpanded = true,
      confirmValueChange = { target -> target != SheetValue.Hidden || allowDismissState || isBulkMode },
    )
  var activeTab by remember(initialTab) { mutableStateOf(initialTab) }

  val localSavedNotes = remember { mutableStateMapOf<PointCoord, PileNotes>() }
  val localSavedSlopes = remember { mutableStateMapOf<Int, CenterSlopeActual>() }

  fun resolveNotes(pt: PointCoord): PileNotes =
    localSavedNotes[pt] ?: rowCells[pt] ?: if (pt == coord) initialNotes else PileNotes()

  fun resolveActualSlope(line: Int): CenterSlopeActual =
    localSavedSlopes[line]
      ?: rowActualSlopes[line]
      ?: if (coord != null && line == coord.line) initialCenterActual ?: CenterSlopeActual()
      else CenterSlopeActual()

  var notes by remember(effectiveCoord, bulkCount) {
    mutableStateOf(if (effectiveCoord != null) resolveNotes(effectiveCoord) else initialNotes)
  }
  var actualSlope by remember(effectiveCoord) {
    mutableStateOf(
      if (effectiveCoord != null) resolveActualSlope(effectiveCoord.line)
      else initialCenterActual ?: CenterSlopeActual()
    )
  }
  var awaitingDistanceRefresh by remember { mutableStateOf(false) }
  var draftGapsLine by remember { mutableStateOf<Int?>(null) }
  var draftGapsMap by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
  var draftGapsDirty by remember { mutableStateOf(false) }

  var showAddCustomDialog by remember { mutableStateOf(false) }
  var showDiscardConfirm by remember { mutableStateOf(false) }
  var pendingSelectName by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(rowCells, awaitingDistanceRefresh) {
    val cur = localCoord
    if (awaitingDistanceRefresh && cur != null) {
      notes = rowCells[cur] ?: PileNotes()
      awaitingDistanceRefresh = false
    }
  }

  LaunchedEffect(customCommentTypes) {
    val targetName = pendingSelectName ?: return@LaunchedEffect
    val matched = customCommentTypes.lastOrNull { it.name == targetName }
    if (matched != null) {
      notes = notes.withCustomType(matched.id, notes.customNotes[matched.id].orEmpty())
      pendingSelectName = null
    }
  }

  fun validateDist(): Boolean {
    val d = notes.dist ?: return true
    if (d.v.isNotBlank()) {
      val n = PilingMath.parseNum(d.v)
      if (n == null) {
        onShowError(strings["Invalid movement value"])
        return false
      }
      if (n < 0) {
        onShowError(strings["Enter a positive amount and select a north/south direction"])
        return false
      }
    }
    return true
  }

  fun flushCurrentPileIfDirty(silent: Boolean = true): Boolean {
    val pt = localCoord ?: return true
    if (!validateDist()) return false
    val isCenter = centerCol > 0 && pt.col == centerCol
    val baseNotes = resolveNotes(pt)
    val baseSlope = resolveActualSlope(pt.line)
    if (notes != baseNotes || (isCenter && actualSlope != baseSlope)) {
      val slopeToSave = if (isCenter) actualSlope else null
      localSavedNotes[pt] = notes
      if (slopeToSave != null) {
        localSavedSlopes[pt.line] = slopeToSave
      }
      onSaveSingle(pt, notes, slopeToSave, silent)
    }
    return true
  }

  // Continuous automatic silent save while editing single piles
  LaunchedEffect(localCoord, notes, actualSlope) {
    if (localCoord == null) return@LaunchedEffect
    delay(250)
    flushCurrentPileIfDirty(silent = true)
  }

  fun switchToPile(targetCol: Int) {
    val pt = localCoord ?: return
    if (targetCol == pt.col) return
    if (!flushCurrentPileIfDirty(silent = true)) return
    val nextPt = PointCoord(pt.line, targetCol)
    localCoord = nextPt
    notes = resolveNotes(nextPt)
    actualSlope = resolveActualSlope(nextPt.line)
    onSelectPile(nextPt)
  }

  fun switchTab(targetTab: PointEditorTab) {
    if (targetTab == activeTab) return
    if (activeTab == PointEditorTab.COMMENTS) {
      if (!flushCurrentPileIfDirty(silent = true)) return
    } else if (activeTab == PointEditorTab.DISTANCES) {
      val dirtyLine = draftGapsLine
      if (draftGapsDirty && dirtyLine != null) {
        localSavedNotes.keys.filter { it.line == dirtyLine }.forEach { localSavedNotes.remove(it) }
        awaitingDistanceRefresh = true
        onSaveLineDistances(dirtyLine, draftGapsMap, false)
        draftGapsDirty = false
      }
    }
    if (targetTab == PointEditorTab.COMMENTS) {
      localCoord?.let { pt ->
        notes = resolveNotes(pt)
        actualSlope = resolveActualSlope(pt.line)
      }
    }
    activeTab = targetTab
  }

  val context = LocalContext.current
  val virtualLineCells: Map<PointCoord, PileNotes> =
    if (effectiveCoord != null) {
      val activeLine = effectiveCoord.line
      buildMap {
        rowCells.forEach { (pt, n) -> if (pt.line == activeLine) put(pt, n) }
        localSavedNotes.forEach { (pt, n) -> if (pt.line == activeLine) put(pt, n) }
        put(effectiveCoord, notes)
        if (draftGapsLine == activeLine) {
          val colsCount = PilingConstants.colsForLine(activeLine)
          for (g in 1 until colsCount) {
            val draftVal = draftGapsMap[g]?.trim()
            if (draftVal != null) {
              val pt = PointCoord(activeLine, g)
              val base = this[pt] ?: PileNotes()
              val nextLineDist =
                if (draftVal.isNotEmpty()) LineDistMeasurement(to = g + 1, v = draftVal) else null
              put(pt, base.copy(lineDist = nextLineDist))
            }
          }
        }
      }
    } else {
      emptyMap()
    }
  val hasCenterBracketDistances =
    effectiveCoord != null &&
      PilingMath.hasCenterBracketDistances(effectiveCoord.line, virtualLineCells, centerCol = centerCol)
  val implicitHandoverCols: Set<Int> =
    if (effectiveCoord != null && hasCenterBracketDistances) {
      val lineCols = PilingConstants.colsForLine(effectiveCoord.line)
      (1..lineCols).filterTo(HashSet()) { col ->
        PilingMath.isImplicitHandoverPile(
          line = effectiveCoord.line,
          col = col,
          cells = virtualLineCells,
          lineHasBracketDistances = true,
          centerCol = centerCol,
        )
      }
    } else {
      emptySet()
    }
  val lineInstructions: List<LineInstructionGroup> =
    if (effectiveCoord != null) {
      PilingMath.buildStructuredLineInstructions(
        line = effectiveCoord.line,
        linePrefix = linePrefix,
        cells = virtualLineCells,
        gapInputs = if (draftGapsLine == effectiveCoord.line) draftGapsMap else emptyMap(),
        limits = limits,
        actualSlope = actualSlope,
        fixedSlopeRow = fixedSlopeRow,
        customCommentTypes = customCommentTypes,
        noteTypeTitles = noteTypeTitles,
        siteDirections = siteDirections,
        centerCol = centerCol,
        language = strings.language,
      )
    } else {
      emptyList()
    }
  val instructionItemsCount = lineInstructions.sumOf { it.items.size }

  if (showDiscardConfirm) {
    AlertDialog(
      onDismissRequest = { showDiscardConfirm = false },
      title = { Text(strings["Close point editor?"]) },
      text = { Text(strings["Unsaved changes to this point will be discarded."]) },
      confirmButton = {
        TextButton(
          onClick = {
            showDiscardConfirm = false
            allowDismiss = true
            onDismiss()
          }
        ) {
          Text(strings["Close without saving"])
        }
      },
      dismissButton = {
        TextButton(onClick = { showDiscardConfirm = false }) {
          Text(strings["Continue editing"])
        }
      },
    )
  }

  ModalBottomSheet(
    onDismissRequest = {
      if (allowDismiss || effectiveCoord == null) {
        onDismiss()
      } else {
        showDiscardConfirm = true
      }
    },
    sheetState = sheetState,
    properties = ModalBottomSheetProperties(shouldDismissOnBackPress = true),
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .imePadding()
          .navigationBarsPadding()
          .padding(horizontal = 16.dp)
          .padding(bottom = 16.dp)
    ) {
      // Title row
      val isExtLine = effectiveCoord != null && PilingConstants.isExteriorLine(effectiveCoord.line)
      val isCenterPt = effectiveCoord != null && centerCol > 0 && effectiveCoord.col == centerCol
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text =
              if (effectiveCoord == null) strings.format("Apply to %1\$d points", bulkCount)
              else
                strings.format(
                  "%1\$s%2\$s - P%3\$d%4\$s",
                  "${linePrefix}${effectiveCoord.line}",
                  if (isExtLine) " (${strings["Exterior"]})" else "",
                  effectiveCoord.col,
                  if (isCenterPt) " (${strings["Center"]})" else "",
                ),
            style = MaterialTheme.typography.titleLarge,
          )
          Text(
            text = "$block - ${strings["Row"]} $row",
            style = MaterialTheme.typography.bodySmall,
            color = ext.mutedText,
          )
        }
        if (effectiveCoord != null) {
          Surface(
            onClick = {
              if (flushCurrentPileIfDirty(silent = true)) onNavigateLine(-1)
            },
            enabled = effectiveCoord.line > 1,
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.lineBorder),
            modifier = Modifier.heightIn(min = 44.dp).padding(end = 6.dp).testTag("editor_prev_line_button"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = null,
                tint =
                  if (effectiveCoord.line > 1) MaterialTheme.colorScheme.onSurface
                  else ext.mutedText,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = strings["Previous"],
                style = MaterialTheme.typography.labelMedium,
                color = if (effectiveCoord.line > 1) MaterialTheme.colorScheme.onSurface else ext.mutedText,
              )
            }
          }
          Surface(
            onClick = {
              if (flushCurrentPileIfDirty(silent = true)) onNavigateLine(1)
            },
            enabled = effectiveCoord.line < PilingConstants.LINES,
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.lineBorder),
            modifier = Modifier.heightIn(min = 44.dp).testTag("editor_next_line_button"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
              Text(
                text = strings["Next"],
                style = MaterialTheme.typography.labelMedium,
                color = if (effectiveCoord.line < PilingConstants.LINES) MaterialTheme.colorScheme.onSurface else ext.mutedText,
              )
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint =
                  if (effectiveCoord.line < PilingConstants.LINES) MaterialTheme.colorScheme.onSurface
                  else ext.mutedText,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      Spacer(Modifier.height(10.dp))

      if (effectiveCoord != null) {
        PointEditorTabsBar(
          activeTab = activeTab,
          instructionsCount = instructionItemsCount,
          onSelectTab = { tab -> switchTab(tab) },
        )
        Spacer(Modifier.height(10.dp))
      }

      if (effectiveCoord != null && activeTab == PointEditorTab.DISTANCES) {
        LineDistancesFormContent(
          line = effectiveCoord.line,
          linePrefix = linePrefix,
          siteDirections = siteDirections,
          rowCells = rowCells,
          limits = limits,
          actualSlope = resolveActualSlope(effectiveCoord.line),
          fixedSlopeRow = fixedSlopeRow,
          showHeader = false,
          onChangeLine = null,
          onSaveLine = { l, gaps, showToast ->
            localSavedNotes.keys.filter { it.line == l }.forEach { localSavedNotes.remove(it) }
            awaitingDistanceRefresh = true
            draftGapsDirty = false
            onSaveLineDistances(l, gaps, showToast)
          },
          onAutoAdjust = { l, gaps ->
            localSavedNotes.keys.filter { it.line == l }.forEach { localSavedNotes.remove(it) }
            awaitingDistanceRefresh = true
            draftGapsDirty = false
            onAutoAdjustLine(l, gaps)
          },
          onOpenLimits = {
            allowDismiss = true
            val openLimits = onOpenLimitsFromDistances
            if (openLimits != null) {
              openLimits(effectiveCoord.line, localCoord, PointEditorTab.DISTANCES)
            } else {
              onOpenLineDistances(effectiveCoord.line)
            }
          },
          onSaveAndClose = {
            draftGapsDirty = false
            allowDismiss = true
            onDismiss()
          },
          onDraftGapsChanged = { l, gaps, dirty ->
            draftGapsLine = l
            draftGapsMap = gaps
            draftGapsDirty = dirty
          },
        )
      } else if (effectiveCoord != null && activeTab == PointEditorTab.INSTRUCTIONS) {
        PointEditorInstructionsPanel(
          block = block,
          row = row,
          line = effectiveCoord.line,
          linePrefix = linePrefix,
          groups = lineInstructions,
          onCopyText = { text ->
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("LineInstructions", text))
          },
          onSaveAndClose = {
            if (!flushCurrentPileIfDirty(silent = true)) return@PointEditorInstructionsPanel
            allowDismiss = true
            onDismiss()
          },
        )
      } else {
        if (effectiveCoord != null) {
          InlineLinePilesSelector(
            line = effectiveCoord.line,
            selectedCol = effectiveCoord.col,
            linePrefix = linePrefix,
            siteDirections = siteDirections,
            implicitHandoverCols = implicitHandoverCols,
            customCommentTypes = customCommentTypes,
            notesForCol = { col ->
              if (col == effectiveCoord.col) notes
              else resolveNotes(PointCoord(effectiveCoord.line, col))
            },
            onSelectCol = { col -> switchToPile(col) },
          )
          Spacer(Modifier.height(12.dp))
        }

        // Center slope actual panel (P7 on Exterior lines 1..3, P6 on lines 4..54)
        if (effectiveCoord != null && isCenterPt) {
          val fixedVal = fixedSlopeRow?.values?.getOrNull(effectiveCoord.line - 1)
          val fixedDirChar = fixedSlopeRow?.directions?.getOrNull(effectiveCoord.line - 1)
          val baseArrow = siteDirections.northSouthArrow(if (fixedDirChar == 'S') "S" else "N")
          val fixedArrow = if (slopeArrowFlip) (if (baseArrow == "←") "→" else "←") else baseArrow
          DashedPanel {
            Text(
              text =
                strings.format(
                  "Center slope (P%1\$d)%2\$s",
                  effectiveCoord.col,
                  if (isExtLine) " · ${strings["Exterior"]}" else "",
                ),
              style = MaterialTheme.typography.labelLarge,
            )
            if (fixedVal != null) {
              Text(
                text = strings.format("Fixed slope: %1\$s%2\$.2f°", fixedArrow, fixedVal),
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText,
                modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
              )
            } else {
              Spacer(Modifier.height(6.dp))
            }
            OutlinedTextField(
              value = actualSlope.v,
              onValueChange = { actualSlope = actualSlope.copy(v = it) },
              label = { Text(strings["Actual degree (example 89.60)"]) },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              SegmentChoiceButton(
                label = strings["Matching"],
                selected = actualSlope.rel == "same",
                onClick = {
                  actualSlope = actualSlope.copy(rel = if (actualSlope.rel == "same") "" else "same")
                },
                modifier = Modifier.weight(1f),
              )
              SegmentChoiceButton(
                label = strings["Reversed"],
                selected = actualSlope.rel == "opp",
                onClick = {
                  actualSlope = actualSlope.copy(rel = if (actualSlope.rel == "opp") "" else "opp")
                },
                modifier = Modifier.weight(1f),
              )
            }
          }
          Spacer(Modifier.height(10.dp))
        }

        // Selectable note types (handover is automatic, never typed)
        NoteType.selectable.forEach { type ->
          if (effectiveCoord == null && type == NoteType.DIST) return@forEach
          if (type == NoteType.AUGER && notes.dth != null) return@forEach
          if (type == NoteType.DTH && notes.auger != null) return@forEach
          if (type == NoteType.SIGN && (notes.auger != null || notes.dth != null)) return@forEach

        val selected = notes.hasType(type)

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) {
          Surface(
            onClick = {
              notes = if (selected) notes.withoutType(type) else notes.withDefaultType(type)
            },
            shape = RoundedCornerShape(14.dp),
            color =
              if (selected) type.color.copy(alpha = 0.14f)
              else MaterialTheme.colorScheme.background,
            border =
              BorderStroke(
                width = 1.5.dp,
                color = if (selected) type.color else ext.lineBorder,
              ),
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .testTag("pick_${type.key}"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
              Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(type.color))
              Spacer(Modifier.width(10.dp))
              Text(
                text = type.displayName(noteTypeTitles, strings.language),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.weight(1f),
              )
              if (selected) {
                Icon(
                  imageVector = Icons.Default.Check,
                  contentDescription = null,
                  tint = type.color,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }

          if (selected && type != NoteType.DTH && type != NoteType.DIST && type != NoteType.AUGER && type != NoteType.ALIGNMENT) {
            val valText =
              when (type) {
                NoteType.SIGN -> notes.sign.orEmpty()
                NoteType.LEVEL -> notes.level.orEmpty()
                NoteType.READY -> notes.ready.orEmpty()
                NoteType.HANDOVER -> notes.handover.orEmpty()
                NoteType.AUGER, NoteType.DTH, NoteType.DIST, NoteType.ALIGNMENT -> ""
              }
            OutlinedTextField(
              value = valText,
              onValueChange = { nv ->
                notes =
                  when (type) {
                    NoteType.SIGN -> notes.copy(sign = nv)
                    NoteType.LEVEL -> notes.copy(level = nv)
                    NoteType.READY -> notes.copy(ready = nv)
                    NoteType.HANDOVER -> notes.copy(handover = nv)
                    NoteType.AUGER, NoteType.DTH, NoteType.DIST, NoteType.ALIGNMENT -> notes
                  }
              },
              placeholder = { Text(type.placeholder(strings.language), style = MaterialTheme.typography.bodySmall) },
              keyboardOptions =
                KeyboardOptions(
                  keyboardType =
                    if (type == NoteType.LEVEL) KeyboardType.Decimal
                    else KeyboardType.Text
                ),
              singleLine = true,
              modifier = Modifier.width(148.dp).testTag("input_${type.key}"),
            )
          }
        }

        // Alignment East/West shift direction + arrow sub-panel
        if (selected && type == NoteType.ALIGNMENT) {
          val parsedAlign = PilingMath.parseAlignmentNote(notes.alignment)
          val currentDir = parsedAlign.dir
          val currentV = parsedAlign.v
          val currentLegacy = parsedAlign.legacyText
          val westArrow = siteDirections.eastWestArrow("W")
          val eastArrow = siteDirections.eastWestArrow("E")
          DashedPanel {
            Text(
              text = strings["Alignment movement direction:"],
              style = MaterialTheme.typography.bodySmall,
              color = ext.mutedText,
              modifier = Modifier.padding(bottom = 8.dp),
            )
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            ) {
              SegmentChoiceButton(
                label =
                  strings.format(
                    "%1\$s move %2\$s",
                    westArrow,
                    siteDirections.dirLabel("W", strings.language),
                  ),
                selected = currentDir == "W",
                onClick = {
                  val nextDir = if (currentDir == "W") "" else "W"
                  notes =
                    notes.copy(
                      alignment = PilingMath.encodeAlignmentNote(dir = nextDir, v = currentV, legacyText = ""),
                    )
                },
                modifier = Modifier.weight(1f).testTag("alignment_dir_W"),
              )
              SegmentChoiceButton(
                label =
                  strings.format(
                    "%1\$s move %2\$s",
                    eastArrow,
                    siteDirections.dirLabel("E", strings.language),
                  ),
                selected = currentDir == "E",
                onClick = {
                  val nextDir = if (currentDir == "E") "" else "E"
                  notes =
                    notes.copy(
                      alignment = PilingMath.encodeAlignmentNote(dir = nextDir, v = currentV, legacyText = ""),
                    )
                },
                modifier = Modifier.weight(1f).testTag("alignment_dir_E"),
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              OutlinedTextField(
                value =
                  if (currentLegacy.isNotEmpty() && currentLegacy != LEGACY_ALIGNMENT_SAME_DIRECTION) currentLegacy
                  else currentV,
                onValueChange = { nv ->
                  notes =
                    notes.copy(
                      alignment = PilingMath.encodeAlignmentNote(dir = currentDir, v = nv, legacyText = ""),
                    )
                },
                label = { Text(type.placeholder(strings.language)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("alignment_cm_input"),
              )
              SegmentChoiceButton(
                label = strings["Same direction"],
                selected = currentLegacy == LEGACY_ALIGNMENT_SAME_DIRECTION,
                onClick = {
                  val next =
                    if (currentLegacy == LEGACY_ALIGNMENT_SAME_DIRECTION) ""
                    else LEGACY_ALIGNMENT_SAME_DIRECTION
                  notes = notes.copy(alignment = next)
                },
                modifier = Modifier.widthIn(min = 104.dp).testTag("alignment_same_dir_button"),
              )
            }
          }
          Spacer(Modifier.height(8.dp))
        }

        // Auger sub-panel
        if (selected && type == NoteType.AUGER) {
          val aug = notes.auger ?: AugerNote()
          DashedPanel {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              SegmentChoiceButton(
                label = strings["Signed"],
                selected = aug.sg == "y",
                onClick = { notes = notes.copy(auger = aug.copy(sg = if (aug.sg == "y") "" else "y")) },
                modifier = Modifier.weight(1f),
              )
              SegmentChoiceButton(
                label = strings["Unsigned"],
                selected = aug.sg == "n",
                onClick = { notes = notes.copy(auger = aug.copy(sg = if (aug.sg == "n") "" else "n")) },
                modifier = Modifier.weight(1f),
              )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
              value = aug.note,
              onValueChange = { notes = notes.copy(auger = aug.copy(note = it)) },
              label = { Text(type.placeholder(strings.language)) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          Spacer(Modifier.height(8.dp))
        }

        // DTH sub-panel (supports DTH-only unspecified, drill down, or shift)
        if (selected && type == NoteType.DTH) {
          val dth = notes.dth ?: DthNote()
          DashedPanel {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
              SegmentChoiceButton(
                label = strings["Unspecified"],
                selected = dth.mode != "down" && dth.mode != "shift",
                onClick = { notes = notes.copy(dth = dth.copy(mode = "")) },
                modifier = Modifier.weight(1f).testTag("dth_mode_none"),
              )
              SegmentChoiceButton(
                label = strings["Drill down"],
                selected = dth.mode == "down",
                onClick = {
                  val nextMode = if (dth.mode == "down") "" else "down"
                  notes = notes.copy(dth = dth.copy(mode = nextMode))
                },
                modifier = Modifier.weight(1f).testTag("dth_mode_down"),
              )
              SegmentChoiceButton(
                label = strings["Shift"],
                selected = dth.mode == "shift",
                onClick = {
                  val nextMode = if (dth.mode == "shift") "" else "shift"
                  notes = notes.copy(dth = dth.copy(mode = nextMode))
                },
                modifier = Modifier.weight(1f).testTag("dth_mode_shift"),
              )
            }
            if (dth.mode == "shift") {
              Spacer(Modifier.height(8.dp))
              listOf("N", "S", "E", "W").forEach { dk ->
                val activeDir = dth.dirs.containsKey(dk)
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                ) {
                  Surface(
                    onClick = {
                      val nextDirs = dth.dirs.toMutableMap()
                      if (activeDir) nextDirs.remove(dk) else nextDirs[dk] = ""
                      notes = notes.copy(dth = dth.copy(dirs = nextDirs))
                    },
                    shape = RoundedCornerShape(12.dp),
                    color =
                      if (activeDir) DthOrange.copy(alpha = 0.14f)
                      else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.5.dp, if (activeDir) DthOrange else ext.lineBorder),
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp),
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                      val dirArrow = siteDirections.arrowFor(dk)
                      Text(
                        text = "${siteDirections.dirLabel(dk, strings.language)} ($dk) $dirArrow",
                        style = MaterialTheme.typography.labelLarge,
                      )
                    }
                  }
                  if (activeDir) {
                    OutlinedTextField(
                      value = dth.dirs[dk].orEmpty(),
                      onValueChange = { nv ->
                        val nextDirs = dth.dirs.toMutableMap()
                        nextDirs[dk] = nv
                        notes = notes.copy(dth = dth.copy(dirs = nextDirs))
                      },
                      placeholder = { Text(strings["cm"]) },
                      keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                      singleLine = true,
                      modifier = Modifier.width(120.dp),
                    )
                  }
                }
              }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              SegmentChoiceButton(
                label = strings["Signed"],
                selected = dth.sg == "y",
                onClick = { notes = notes.copy(dth = dth.copy(sg = if (dth.sg == "y") "" else "y")) },
                modifier = Modifier.weight(1f),
              )
              SegmentChoiceButton(
                label = strings["Unsigned"],
                selected = dth.sg == "n",
                onClick = { notes = notes.copy(dth = dth.copy(sg = if (dth.sg == "n") "" else "n")) },
                modifier = Modifier.weight(1f),
              )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
              value = dth.note,
              onValueChange = { notes = notes.copy(dth = dth.copy(note = it)) },
              label = { Text(type.placeholder(strings.language)) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          Spacer(Modifier.height(8.dp))
        }

        // Dist move sub-panel
        if (selected && type == NoteType.DIST && effectiveCoord != null) {
          val dist = notes.dist ?: DistMoveNote()
          val p1Code = siteDirections.normalizedPile1Dir
          val endCode = siteDirections.pileEndDir
          val p1Label = siteDirections.dirLabel(p1Code, strings.language)
          val endLabel = siteDirections.dirLabel(endCode, strings.language)
          DashedPanel {
            val lineCols = PilingConstants.colsForLine(effectiveCoord.line)
            Text(
              text =
                strings.format(
                  "Set the movement amount and direction for this pile (← %1\$s toward P1 · %2\$s → toward P%3\$d). This comment is independent of line distances.",
                  p1Label,
                  endLabel,
                  lineCols,
                ),
              style = MaterialTheme.typography.bodySmall,
              color = ext.mutedText,
              modifier = Modifier.padding(bottom = 8.dp),
            )
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            ) {
              OutlinedTextField(
                value = dist.v,
                onValueChange = { notes = notes.copy(dist = dist.copy(v = it, auto = false)) },
                label = { Text(strings["Movement amount"]) },
                placeholder = { Text(strings["Example: 12"]) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
              SegmentChoiceButton(
                label = strings["cm"],
                selected = dist.unit != "m",
                onClick = { notes = notes.copy(dist = dist.copy(unit = "cm")) },
                modifier = Modifier.width(64.dp),
              )
              SegmentChoiceButton(
                label = strings["m"],
                selected = dist.unit == "m",
                onClick = { notes = notes.copy(dist = dist.copy(unit = "m")) },
                modifier = Modifier.width(64.dp),
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              SegmentChoiceButton(
                label = strings.format("← %1\$s (toward P1)", p1Label),
                selected = siteDirections.isLeftDirection(dist.dir),
                onClick = { notes = notes.copy(dist = dist.copy(dir = p1Code, auto = false)) },
                modifier = Modifier.weight(1f),
              )
              SegmentChoiceButton(
                label = strings.format("%1\$s (toward P%2\$d) →", endLabel, lineCols),
                selected = !siteDirections.isLeftDirection(dist.dir),
                onClick = { notes = notes.copy(dist = dist.copy(dir = endCode, auto = false)) },
                modifier = Modifier.weight(1f),
              )
            }
          }
          Spacer(Modifier.height(8.dp))
        }
      }

      // User-defined custom comments
      if (customCommentTypes.isNotEmpty()) {
        Text(
          text = strings["Custom comments"],
          style = MaterialTheme.typography.labelMedium,
          color = ext.mutedText,
          modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
        )
        customCommentTypes.forEach { ct ->
          val ctColor = PilingMath.parseComposeColor(ct.colorHex, Color(0xFF0EA5E9))
          val selected = notes.hasCustomType(ct.id)
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
          ) {
            Surface(
              onClick = {
                notes =
                  if (selected) notes.withoutCustomType(ct.id)
                  else notes.withCustomType(ct.id, "")
              },
              shape = RoundedCornerShape(14.dp),
              color =
                if (selected) ctColor.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.background,
              border =
                BorderStroke(
                  width = 1.5.dp,
                  color = if (selected) ctColor else ext.lineBorder,
                ),
              modifier =
                Modifier.weight(1f)
                  .heightIn(min = 48.dp)
                  .testTag("pick_custom_${ct.id}"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.size(18.dp).clip(CircleShape).background(ctColor),
                ) {
                  Text(
                    text = ct.symbol.ifBlank { "★" },
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                  )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                  text = ct.name,
                  style = MaterialTheme.typography.labelLarge,
                  modifier = Modifier.weight(1f),
                )
                if (selected) {
                  Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = ctColor,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }

            if (selected) {
              OutlinedTextField(
                value = notes.customNotes[ct.id].orEmpty(),
                onValueChange = { nv -> notes = notes.withCustomType(ct.id, nv) },
                placeholder = { Text(ct.placeholder(strings.language), style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                modifier = Modifier.width(148.dp).testTag("input_custom_${ct.id}"),
              )
            }
          }
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = { showAddCustomDialog = true },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("add_custom_comment_button"),
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(strings["Add new comment"])
        }
        if (onOpenCommentsManager != null) {
          OutlinedButton(
            onClick = {
              flushCurrentPileIfDirty(silent = true)
              allowDismiss = true
              onOpenCommentsManager()
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.heightIn(min = 48.dp).testTag("point_editor_manage_comments_button"),
          ) {
            Icon(
              Icons.Default.Edit,
              contentDescription = strings["Rename notes"],
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(strings["Rename notes"])
          }
        }
      }

      Spacer(Modifier.height(10.dp))

        // Action buttons
        Button(
          onClick = {
            val pt = effectiveCoord
            if (pt == null) {
              onApplyBulk(notes, false)
            } else {
              if (!validateDist()) return@Button
              val centerToSave =
                if (PilingConstants.isCenterPile(pt.line, pt.col)) actualSlope else null
              localSavedNotes[pt] = notes
              if (centerToSave != null) localSavedSlopes[pt.line] = centerToSave
              onSaveSingle(pt, notes, centerToSave, false)
              allowDismiss = true
              onDismiss()
            }
          },
          colors =
            if (effectiveCoord != null) {
              ButtonDefaults.buttonColors(
                containerColor = StatusOkGreen,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              )
            } else {
              ButtonDefaults.buttonColors()
            },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("point_save_button"),
        ) {
          Text(
            text =
              if (effectiveCoord == null) strings["Add to selected points"] else strings["Save & close"],
            fontWeight = FontWeight.ExtraBold,
          )
        }

        Spacer(Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
          if (effectiveCoord != null) {
            OutlinedButton(
              onClick = {
                if (!validateDist()) return@OutlinedButton
                val centerToSave =
                  if (PilingConstants.isCenterPile(effectiveCoord.line, effectiveCoord.col)) actualSlope else null
                localSavedNotes[effectiveCoord] = notes
                if (centerToSave != null) localSavedSlopes[effectiveCoord.line] = centerToSave
                onSaveAndNext(effectiveCoord, notes, centerToSave)
              },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("point_save_next_button"),
            ) {
              Text(strings["Save & next"])
              Spacer(Modifier.width(4.dp))
              Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
              )
            }
          }

          OutlinedButton(
            onClick = {
              val pt = effectiveCoord
              if (pt == null) {
                onApplyBulk(notes, true)
              } else {
                notes = PileNotes()
                if (PilingConstants.isCenterPile(pt.line, pt.col)) {
                  actualSlope = CenterSlopeActual()
                  localSavedSlopes[pt.line] = CenterSlopeActual()
                }
                localSavedNotes[pt] = PileNotes()
                onClearSingle(pt)
              }
            },
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, StatusBadRed),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusBadRed),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("point_clear_button"),
          ) {
            Text(
              if (effectiveCoord == null) strings["Remove from selected points"] else strings["Clear point"]
            )
          }

          if (effectiveCoord == null) {
            OutlinedButton(
              onClick = onDismiss,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("point_close_button"),
            ) {
              Text(strings["Close"])
            }
          }
        }
      }
    }
  }

  if (showAddCustomDialog) {
    AddCustomCommentDialog(
      onConfirm = { name, symbol, colorHex ->
        pendingSelectName = name.trim()
        onAddCustomComment(name, symbol, colorHex)
        showAddCustomDialog = false
      },
      onDismiss = { showAddCustomDialog = false },
    )
  }
}

@Composable
private fun PointEditorInstructionsPanel(
  block: String,
  row: Int,
  line: Int,
  linePrefix: String,
  groups: List<LineInstructionGroup>,
  onCopyText: (String) -> Unit,
  onSaveAndClose: () -> Unit,
) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  val lineCode = PilingMath.formatLineCode(line, linePrefix)
  val isExterior = PilingConstants.isExteriorLine(line)
  var copiedRecently by remember(groups, strings.language) { mutableStateOf(false) }

  Column(
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxWidth().testTag("point_editor_instructions_panel"),
  ) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = MaterialTheme.colorScheme.background,
      border = BorderStroke(1.dp, ext.lineBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(12.dp),
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text =
              strings.format(
                "Instructions for %1\$s%2\$s",
                lineCode,
                if (isExterior) " (${strings["Exterior"]})" else "",
              ),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
          )
          Text(
            text =
              if (groups.isEmpty()) strings["Add comments or distances to generate instructions automatically"]
              else
                strings.format(
                  "Sorted by priority and separated automatically (%1\$d categories)",
                  groups.size,
                ),
            style = MaterialTheme.typography.bodySmall,
            color = ext.mutedText,
          )
        }
        if (groups.isNotEmpty()) {
          OutlinedButton(
            onClick = {
              val text =
                PilingMath.formatLineInstructionsAsText(
                  block = block,
                  row = row,
                  line = line,
                  linePrefix = linePrefix,
                  groups = groups,
                  language = strings.language,
                )
              onCopyText(text)
              copiedRecently = true
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.heightIn(min = 44.dp).testTag("copy_line_instructions_button"),
          ) {
            Icon(
              imageVector = if (copiedRecently) Icons.Default.Check else Icons.Default.ContentCopy,
              contentDescription = strings["Copy instructions"],
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(if (copiedRecently) strings["Copied"] else strings["Copy instructions"])
          }
        }
      }
    }

    if (groups.isEmpty()) {
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, ext.lineBorder),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = strings.format("No instructions or tasks are recorded for %1\$s yet.", lineCode),
          style = MaterialTheme.typography.bodyMedium,
          color = ext.mutedText,
          modifier = Modifier.padding(16.dp),
        )
      }
    } else {
      groups.forEach { group ->
        val groupColor = PilingMath.parseComposeColor(group.accentHex, MaterialTheme.colorScheme.primary)
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.5.dp, groupColor.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("instruction_group_${group.id}"),
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .background(groupColor.copy(alpha = 0.12f))
                  .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(24.dp).clip(CircleShape).background(groupColor),
              ) {
                Text(
                  text = "${group.priority}",
                  color = Color.White,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.ExtraBold,
                )
              }
              Text(
                text = group.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = groupColor.copy(alpha = 0.18f),
              ) {
                Text(
                  text = group.subtitle,
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = groupColor,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
            }

            group.items.forEachIndexed { idx, item ->
              val itemColor = PilingMath.parseComposeColor(item.accentHex, groupColor)
              if (idx > 0) {
                HorizontalDivider(color = ext.lineBorder.copy(alpha = 0.45f), thickness = 1.dp)
              }
              Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = itemColor.copy(alpha = 0.14f),
                  border = BorderStroke(1.dp, itemColor.copy(alpha = 0.45f)),
                ) {
                  Text(
                    text = item.badge,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = itemColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                  )
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Spacer(Modifier.height(2.dp))
                  Text(
                    text = item.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.mutedText,
                  )
                }
              }
            }
          }
        }
      }
    }

    Button(
      onClick = onSaveAndClose,
      colors =
        ButtonDefaults.buttonColors(
          containerColor = StatusOkGreen,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("instructions_close_button"),
    ) {
      Text(strings["Save & close"], fontWeight = FontWeight.ExtraBold)
    }
  }
}

@Composable
private fun DashedPanel(content: @Composable () -> Unit) {
  val ext = LocalPilingColors.current
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(14.dp))
        .background(MaterialTheme.colorScheme.background)
        .border(1.dp, ext.lineBorder, RoundedCornerShape(14.dp))
        .padding(10.dp)
  ) {
    content()
  }
}

@Composable
fun SegmentChoiceButton(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(10.dp),
    color =
      if (selected) MaterialTheme.colorScheme.primary
      else MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        1.5.dp,
        if (selected) MaterialTheme.colorScheme.primary else ext.lineBorder,
      ),
    modifier = modifier.heightIn(min = 44.dp),
  ) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color =
          if (selected) MaterialTheme.colorScheme.onPrimary
          else MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}
