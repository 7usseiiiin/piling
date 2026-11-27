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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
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
  var allowDismiss by remember { mutableStateOf(false) }
  val sheetState =
    rememberModalBottomSheetState(
      skipPartiallyExpanded = true,
      confirmValueChange = { target -> target != SheetValue.Hidden || allowDismiss },
    )

  ModalBottomSheet(
    onDismissRequest = {
      // Prevent closing on scrim tap; sheet closes only when user presses "حفظ وإغلاق"
    },
    sheetState = sheetState,
    properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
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
    )

  if (showHeader) {
    Text("مسافات الخط", style = MaterialTheme.typography.titleLarge)
    Text(
      "أدخل المسافات بالمتر — تُضاف للتقارير عند الحفظ.",
      style = MaterialTheme.typography.bodySmall,
      color = ext.mutedText,
      modifier = Modifier.padding(bottom = 10.dp),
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
        Text("▶ السابق")
      }
    }
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.weight(1f),
    ) {
      Text(
        text = "$linePrefix$line" + if (isExterior) " · Exterior" else "",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
      )
      Text(
        text = "$colsCount بايل (← P1 ${siteDirections.pile1LabelAr()} · P$colsCount ${siteDirections.pileEndLabelAr()} →) · السنتر P$centerCol",
        style = MaterialTheme.typography.labelSmall,
        color = if (isExterior) MaterialTheme.colorScheme.primary else ext.mutedText,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
      )
      Text(
        text = if (isExterior) "يستخدم حدود Exterior المخصصة" else "يستخدم حدود باقي الصفوف",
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
        Text("التالي ◀")
      }
    }
  }

  // 11 adjacent gaps for Exterior (1..3), 10 for standard (4..54)
  for (c in 1 until colsCount) {
    val currentVal = gapValues[c].orEmpty()
    val status = PilingMath.distStatus(currentVal, c, limits, colsCount = colsCount)
    val containerColor =
      when (status) {
        DistStatus.OK -> StatusOkBg
        DistStatus.LOW, DistStatus.HIGH -> StatusBadBg
        DistStatus.NONE -> MaterialTheme.colorScheme.background
      }
    val borderColor =
      when (status) {
        DistStatus.OK -> StatusOkGreen
        DistStatus.LOW, DistStatus.HIGH -> StatusBadRed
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
          Text(PilingMath.rangeText(c, limits).ifEmpty { "م" })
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

  Button(
    onClick = { onAutoAdjust(line, gapValues.toMap()) },
    shape = RoundedCornerShape(14.dp),
    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("auto_adjust_button"),
  ) {
    Text("⚙ ضبط تلقائي وإدراج كومنتات التحريك")
  }

  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
    Button(
      onClick = {
        onSaveLine(line, gapValues.toMap(), true)
        onDraftGapsChanged?.invoke(line, gapValues.toMap(), false)
      },
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dist_save_line_button"),
    ) {
      Text("حفظ الخط")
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
        Text("حفظ والتالي")
      }
    }
  }

  Spacer(Modifier.height(8.dp))

  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
    OutlinedButton(
      onClick = {
        onSaveLine(line, gapValues.toMap(), false)
        onOpenLimits()
      },
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.dp, ext.lineBorder),
      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dist_limits_button"),
    ) {
      Text(if (isExterior) "⚙ حدود Exterior" else "⚙ الحدود")
    }
    if (onSaveAndClose != null) {
      Button(
        onClick = {
          onSaveLine(line, gapValues.toMap(), true)
          onSaveAndClose()
        },
        colors =
          ButtonDefaults.buttonColors(
            containerColor = StatusOkGreen,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("dist_save_and_close_button"),
      ) {
        Text("حفظ وإغلاق")
      }
    }
  }
}
