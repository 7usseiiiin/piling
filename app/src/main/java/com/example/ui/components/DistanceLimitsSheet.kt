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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.domain.model.DistanceLimit
import com.example.domain.model.PilingConstants
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DistanceLimitsSheet(
  currentLimits: Map<Int, DistanceLimit>,
  currentExteriorLimits: Map<Int, DistanceLimit> = emptyMap(),
  initialExterior: Boolean = false,
  onSaveLimits: (standardLimits: Map<Int, DistanceLimit>, exteriorLimits: Map<Int, DistanceLimit>) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  var isExteriorTab by remember(initialExterior) { mutableStateOf(initialExterior) }

  val stdGapCount = PilingConstants.COLS - 1 // 10 gaps (lines 4..54)
  val extGapCount = PilingConstants.EXTERIOR_COLS - 1 // 11 gaps (lines 1..3)

  var stdAllMin by remember { mutableStateOf("") }
  var stdAllMax by remember { mutableStateOf("") }
  val stdMinMap =
    remember(currentLimits) {
      mutableStateMapOf<Int, String>().apply {
        for (g in 1..stdGapCount) put(g, currentLimits[g]?.min.orEmpty())
      }
    }
  val stdMaxMap =
    remember(currentLimits) {
      mutableStateMapOf<Int, String>().apply {
        for (g in 1..stdGapCount) put(g, currentLimits[g]?.max.orEmpty())
      }
    }

  var extAllMin by remember { mutableStateOf("") }
  var extAllMax by remember { mutableStateOf("") }
  val extMinMap =
    remember(currentExteriorLimits) {
      mutableStateMapOf<Int, String>().apply {
        for (g in 1..extGapCount) put(g, currentExteriorLimits[g]?.min.orEmpty())
      }
    }
  val extMaxMap =
    remember(currentExteriorLimits) {
      mutableStateMapOf<Int, String>().apply {
        for (g in 1..extGapCount) put(g, currentExteriorLimits[g]?.max.orEmpty())
      }
    }

  val stdConfiguredCount =
    (1..stdGapCount).count { g ->
      stdMinMap[g].orEmpty().isNotBlank() || stdMaxMap[g].orEmpty().isNotBlank()
    }
  val extConfiguredCount =
    (1..extGapCount).count { g ->
      extMinMap[g].orEmpty().isNotBlank() || extMaxMap[g].orEmpty().isNotBlank()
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
      SheetHeader(
        icon = Icons.Default.Straighten,
        title = strings["Fixed distance limits"],
        subtitle = strings["Exterior distances (rows 1–3) have their own limits window, separate from the remaining rows (4–54)."],
      )

      // Dedicated window selector tabs: Standard (4..54) vs Exterior (1..3)
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
      ) {
        LimitsWindowTab(
          title = strings["Other rows (4–54)"],
          subtitle = strings.format("%1\$d / %2\$d pairs · center P6", stdConfiguredCount, stdGapCount),
          selected = !isExteriorTab,
          onClick = { isExteriorTab = false },
          modifier = Modifier.weight(1f).testTag("limits_tab_standard"),
        )
        LimitsWindowTab(
          title = strings["Exterior rows (1–3)"],
          subtitle = strings.format("%1\$d / %2\$d pairs · center P7", extConfiguredCount, extGapCount),
          selected = isExteriorTab,
          onClick = { isExteriorTab = true },
          modifier = Modifier.weight(1f).testTag("limits_tab_exterior"),
        )
      }

      if (isExteriorTab) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
          modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        ) {
          Column(modifier = Modifier.padding(10.dp)) {
            Text(
              text = strings["Custom Exterior limits window (C1 – C3 · 12 piles)"],
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.ExtraBold,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = strings["Changes here apply only to Exterior rows (1–3), without affecting the other rows."],
              style = MaterialTheme.typography.bodySmall,
              color = ext.mutedText,
              modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
            )
            OutlinedButton(
              onClick = {
                for (g in 1..stdGapCount) {
                  extMinMap[g] = stdMinMap[g].orEmpty()
                  extMaxMap[g] = stdMaxMap[g].orEmpty()
                }
              },
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).testTag("limits_copy_standard_to_ext"),
            ) {
              Text(strings["Copy current values from other rows (P1–P11)"])
            }
          }
        }
      }

      val activeAllMin = if (isExteriorTab) extAllMin else stdAllMin
      val activeAllMax = if (isExteriorTab) extAllMax else stdAllMax
      val activeGapCount = if (isExteriorTab) extGapCount else stdGapCount
      val activeMinMap = if (isExteriorTab) extMinMap else stdMinMap
      val activeMaxMap = if (isExteriorTab) extMaxMap else stdMaxMap

      // Apply to all pairs helper for active window
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.background)
            .border(1.dp, ext.lineBorder, RoundedCornerShape(14.dp))
            .padding(10.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = if (isExteriorTab) strings["All Exterior"] else strings["All rows"],
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.width(76.dp),
          )
          OutlinedTextField(
            value = activeAllMin,
            onValueChange = { if (isExteriorTab) extAllMin = it else stdAllMin = it },
            placeholder = { Text(strings["Minimum"]) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("limits_all_min_input"),
          )
          OutlinedTextField(
            value = activeAllMax,
            onValueChange = { if (isExteriorTab) extAllMax = it else stdAllMax = it },
            placeholder = { Text(strings["Maximum"]) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("limits_all_max_input"),
          )
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
          onClick = {
            if (activeAllMin.isNotBlank() || activeAllMax.isNotBlank()) {
              for (g in 1..activeGapCount) {
                if (activeAllMin.isNotBlank()) activeMinMap[g] = activeAllMin.trim()
                if (activeAllMax.isNotBlank()) activeMaxMap[g] = activeAllMax.trim()
              }
            }
          },
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("limits_apply_all_button"),
        ) {
          Text(
            if (isExteriorTab) strings["Apply to all Exterior pairs (11)"]
            else strings["Apply to all pairs in other rows (10)"]
          )
        }
      }

      Spacer(Modifier.height(10.dp))

      for (g in 1..activeGapCount) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) {
          CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Text(
              text =
                if (isExteriorTab) strings.format("P%1\$d → P%2\$d (Ext)", g, g + 1)
                else strings.format("P%1\$d → P%2\$d", g, g + 1),
              style = MaterialTheme.typography.labelLarge,
              color =
                if (isExteriorTab && g == PilingConstants.COLS) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.width(if (isExteriorTab) 98.dp else 76.dp),
            )
          }
          OutlinedTextField(
            value = activeMinMap[g].orEmpty(),
            onValueChange = { activeMinMap[g] = it },
            placeholder = { Text(strings["Minimum"]) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("limit_min_${if (isExteriorTab) "ext" else "std"}_$g"),
          )
          OutlinedTextField(
            value = activeMaxMap[g].orEmpty(),
            onValueChange = { activeMaxMap[g] = it },
            placeholder = { Text(strings["Maximum"]) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("limit_max_${if (isExteriorTab) "ext" else "std"}_$g"),
          )
        }
      }

      Spacer(Modifier.height(8.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
          onClick = {
            val stdMap = buildMap {
              for (g in 1..stdGapCount) {
                put(g, DistanceLimit(min = stdMinMap[g].orEmpty(), max = stdMaxMap[g].orEmpty()))
              }
            }
            val extMap = buildMap {
              for (g in 1..extGapCount) {
                put(g, DistanceLimit(min = extMinMap[g].orEmpty(), max = extMaxMap[g].orEmpty()))
              }
            }
            onSaveLimits(stdMap, extMap)
            onDismiss()
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("limits_save_button"),
        ) {
          Text(strings["Save"])
        }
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

@Composable
private fun LimitsWindowTab(
  title: String,
  subtitle: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color =
      if (selected) MaterialTheme.colorScheme.primary
      else MaterialTheme.colorScheme.background,
    border =
      BorderStroke(
        width = if (selected) 2.dp else 1.dp,
        color = if (selected) MaterialTheme.colorScheme.primary else ext.lineBorder,
      ),
    modifier = modifier.heightIn(min = 54.dp),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
        color =
          if (selected) MaterialTheme.colorScheme.onPrimary
          else MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        textAlign = TextAlign.Center,
        color =
          if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
          else ext.mutedText,
      )
    }
  }
}
