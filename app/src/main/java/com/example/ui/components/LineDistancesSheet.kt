package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.domain.model.CenterSlopeActual
import com.example.domain.model.DistStatus
import com.example.domain.model.DistanceLimit
import com.example.domain.model.PileNotes
import com.example.domain.model.PilingConstants
import com.example.domain.model.PilingMath
import com.example.domain.model.PointCoord
import com.example.domain.model.SiteDirections
import com.example.domain.model.SlopeRowData
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.StatusBadBg
import com.example.ui.theme.StatusBadRed
import com.example.ui.theme.StatusOkBg
import com.example.ui.theme.StatusOkGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LineDistancesSheet(
  line: Int,
  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  siteDirections: SiteDirections = SiteDirections(),
  rowCells: Map<PointCoord, PileNotes>,
  limits: Map<Int, DistanceLimit>,
  actualSlope: CenterSlopeActual?,
  fixedSlopeRow: SlopeRowData?,
  onChangeLine: (Int) -> Unit,
  onSaveLine: (Int, Map<Int, String>, Boolean) -> Unit,
  onAutoAdjust: (Int, Map<Int, String>) -> Unit,
  onOpenLimits: () -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  var allowDismiss by remember { mutableStateOf(false) }
  var showDiscardConfirm by remember { mutableStateOf(false) }
  val sheetState =
    rememberModalBottomSheetState(
      skipPartiallyExpanded = true,
      confirmValueChange = { target -> target != SheetValue.Hidden || allowDismiss },
    )

  ModalBottomSheet(
    onDismissRequest = { showDiscardConfirm = true },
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
      LineDistancesFormContent(
        line = line,
        linePrefix = linePrefix,
        siteDirections = siteDirections,
        rowCells = rowCells,
        limits = limits,
        actualSlope = actualSlope,
        fixedSlopeRow = fixedSlopeRow,
        showHeader = true,
        onChangeLine = onChangeLine,
        onSaveLine = onSaveLine,
        onAutoAdjust = onAutoAdjust,
        onOpenLimits = {
          allowDismiss = true
          onOpenLimits()
        },
        onSaveAndClose = {
          allowDismiss = true
          onDismiss()
        },
      )
    }
  }

  if (showDiscardConfirm) {
    AlertDialog(
      onDismissRequest = { showDiscardConfirm = false },
      title = { Text(strings["Close line distances?"]) },
      text = { Text(strings["Unsaved values will be discarded. Saved values remain unchanged."]) },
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
}

@Composable
fun LineDistancesFormContent(
  line: Int,
  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  siteDirections: SiteDirections = SiteDirections(),
  rowCells: Map<PointCoord, PileNotes>,
  limits: Map<Int, DistanceLimit>,
  actualSlope: CenterSlopeActual?,
  fixedSlopeRow: SlopeRowData?,
  showHeader: Boolean = true,
  onChangeLine: ((Int) -> Unit)? = null,
  onSaveLine: (Int, Map<Int, String>, Boolean) -> Unit,
  onAutoAdjust: (Int, Map<Int, String>) -> Unit,
  onOpenLimits: () -> Unit,
  onSaveAndClose: (() -> Unit)? = null,
  onDraftGapsChanged: ((line: Int, gaps: Map<Int, String>, dirty: Boolean) -> Unit)? = null,
) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current

  val colsCount = PilingConstants.colsForLine(line)
  val isExterior = PilingConstants.isExteriorLine(line)
  val centerCol = PilingConstants.centerColForLine(line)

  val initialGaps =
    remember(line) {
      buildMap {
        for (c in 1 until colsCount) {
          val ld = rowCells[PointCoord(line, c)]?.lineDist
          put(c, if (ld != null && ld.to == c + 1) ld.v else "")
        }
      }
    }

  val gapValues =
    remember(line) {
      mutableStateMapOf<Int, String>().apply {
        putAll(initialGaps)
      }
    }

  fun notifyDraftChanged() {
    val snapshot = gapValues.toMap()
    val isDirty = (1 until colsCount).any { c -> snapshot[c].orEmpty() != initialGaps[c].orEmpty() }
    onDraftGapsChanged?.invoke(line, snapshot, isDirty)
  }

  val parsedList =
    (1 until colsCount).map { c -> PilingMath.parseNum(gapValues[c]) }
  val adviceText =
    PilingMath.buildLineAdvice(
      line = line,
      vals = parsedList,
      limits = limits,
      actualSlope = actualSlope,
      fixedSlopeRow = fixedSlopeRow,
      siteDirections = siteDirections,
      language = strings.language,
    )

  if (showHeader) {
    SheetHeader(
      icon = Icons.Default.Straighten,
      title = strings["Line distances"],
      subtitle = strings["Enter distances in meters — they are included in reports when saved."],
    )
  }

  // Line switcher C{l}
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier.fillMaxWidth().padding(bottom = if (isExterior) 4.dp else 10.dp),
  ) {
    if (onChangeLine != null) {
      OutlinedButton(
        onClick = {
          onSaveLine(line, gapValues.toMap(), false)
          onChangeLine((line - 1).coerceAtLeast(1))
        },
        enabled = line > 1,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.heightIn(min = 48.dp).testTag("dist_prev_line_button"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(2.dp))
        Text(strings["Previous"])
      }
    }
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.weight(1f),
    ) {
      Text(
        text = "$linePrefix$line" + if (isExterior) " · ${strings["Exterior"]}" else "",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
      )
      Text(
        text = strings.format(
          "%1\$d piles (← P1 %2\$s · P%3\$d %4\$s →) · Center P%5\$d",
          colsCount,
          siteDirections.dirLabel(siteDirections.normalizedPile1Dir, strings.language),
          colsCount,
          siteDirections.dirLabel(siteDirections.pileEndDir, strings.language),
          centerCol,
        ),
        style = MaterialTheme.typography.labelSmall,
        color = if (isExterior) MaterialTheme.colorScheme.primary else ext.mutedText,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
      )
      Text(
        text = if (isExterior) strings["Uses custom Exterior limits"] else strings["Uses limits for the other rows"],
        style = MaterialTheme.typography.labelSmall,
        color = ext.mutedText,
        textAlign = TextAlign.Center,
      )
    }
    if (onChangeLine != null) {
      OutlinedButton(
        onClick = {
          onSaveLine(line, gapValues.toMap(), false)
          onChangeLine((line + 1).coerceAtMost(PilingConstants.LINES))
        },
        enabled = line < PilingConstants.LINES,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.heightIn(min = 48.dp).testTag("dist_next_line_button"),
      ) {
        Text(strings["Next"])
        Spacer(Modifier.width(2.dp))
        Icon(
          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }

  // Status tints need dark-mode variants so field text stays readable
  val okBg = if (ext.isDark) Color(0xFF10382A) else StatusOkBg
  val badBg = if (ext.isDark) Color(0xFF3B1A1C) else StatusBadBg
  val okBorder = if (ext.isDark) Color(0xFF48D597) else StatusOkGreen
  val badBorder = if (ext.isDark) Color(0xFFFF7B7B) else StatusBadRed

  // 11 adjacent gaps for Exterior (1..3), 10 for standard (4..54)
  for (c in 1 until colsCount) {
    val currentVal = gapValues[c].orEmpty()
    val status = PilingMath.distStatus(currentVal, c, limits, colsCount = colsCount)
    val containerColor =
      when (status) {
        DistStatus.OK -> okBg
        DistStatus.LOW, DistStatus.HIGH -> badBg
        DistStatus.NONE -> MaterialTheme.colorScheme.background
      }
    val borderColor =
      when (status) {
        DistStatus.OK -> okBorder
        DistStatus.LOW, DistStatus.HIGH -> badBorder
        DistStatus.NONE -> ext.lineBorder
      }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
          text = "P$c → P${c + 1}",
          style = MaterialTheme.typography.labelLarge,
          modifier = Modifier.width(86.dp),
        )
      }
      OutlinedTextField(
        value = currentVal,
        onValueChange = {
          gapValues[c] = it
          notifyDraftChanged()
        },
        placeholder = {
          Text(PilingMath.rangeText(c, limits).ifEmpty { strings["m"] })
        },
        keyboardOptions =
          KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = if (c < colsCount - 1) ImeAction.Next else ImeAction.Done,
          ),
        keyboardActions =
          KeyboardActions(
            onDone = {
              onSaveLine(line, gapValues.toMap(), true)
            }
          ),
        singleLine = true,
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedContainerColor = containerColor,
            unfocusedContainerColor = containerColor,
            focusedBorderColor = borderColor,
            unfocusedBorderColor = borderColor,
          ),
        modifier = Modifier.weight(1f).testTag("dist_gap_$c"),
      )
    }
  }

  // Advisor panel
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .padding(vertical = 8.dp)
        .clip(RoundedCornerShape(14.dp))
        .background(MaterialTheme.colorScheme.background)
        .border(1.dp, ext.lineBorder, RoundedCornerShape(14.dp))
        .padding(12.dp)
  ) {
    Text(
      text = adviceText,
      style = MaterialTheme.typography.bodyMedium,
      fontWeight = FontWeight.SemiBold,
    )
  }

  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
    OutlinedButton(
      onClick = { onAutoAdjust(line, gapValues.toMap()) },
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("auto_adjust_button"),
    ) {
      Icon(
        imageVector = Icons.Default.AutoFixHigh,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Spacer(Modifier.width(6.dp))
      Text(strings["Auto-adjust"], maxLines = 1)
    }
    OutlinedButton(
      onClick = {
        onSaveLine(line, gapValues.toMap(), false)
        onOpenLimits()
      },
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.dp, ext.lineBorder),
      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dist_limits_button"),
    ) {
      Icon(
        imageVector = Icons.Default.Settings,
        contentDescription = null,
        modifier = Modifier.size(18.dp),
      )
      Spacer(Modifier.width(6.dp))
      Text(if (isExterior) strings["Exterior limits"] else strings["Limits"], maxLines = 1)
    }
  }

  Spacer(Modifier.height(8.dp))

  if (onSaveAndClose != null) {
    Button(
      onClick = {
        onSaveLine(line, gapValues.toMap(), true)
        onSaveAndClose()
      },
      colors =
        ButtonDefaults.buttonColors(
          containerColor = StatusOkGreen,
          contentColor = Color.White,
        ),
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dist_save_and_close_button"),
    ) {
      Text(strings["Save & close"], fontWeight = FontWeight.ExtraBold)
    }

    Spacer(Modifier.height(8.dp))

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      OutlinedButton(
        onClick = {
          onSaveLine(line, gapValues.toMap(), true)
          onDraftGapsChanged?.invoke(line, gapValues.toMap(), false)
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dist_save_line_button"),
      ) {
        Text(strings["Save line"])
      }
      OutlinedButton(
        onClick = {
          onSaveLine(line, gapValues.toMap(), true)
          onDraftGapsChanged?.invoke(line, gapValues.toMap(), false)
          if (line < PilingConstants.LINES) onChangeLine?.invoke(line + 1)
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dist_save_next_button"),
      ) {
        Text(strings["Save & next"])
      }
    }
  } else {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
      Button(
        onClick = {
          onSaveLine(line, gapValues.toMap(), true)
          onDraftGapsChanged?.invoke(line, gapValues.toMap(), false)
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dist_save_line_button"),
      ) {
        Text(strings["Save line"], fontWeight = FontWeight.ExtraBold)
      }
      if (onChangeLine != null) {
        OutlinedButton(
          onClick = {
            onSaveLine(line, gapValues.toMap(), true)
            onDraftGapsChanged?.invoke(line, gapValues.toMap(), false)
            if (line < PilingConstants.LINES) onChangeLine(line + 1)
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dist_save_next_button"),
        ) {
          Text(strings["Save & next"])
        }
      }
    }
  }
}
