package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.domain.model.CustomCommentType
import com.example.domain.model.PileNotes
import com.example.domain.model.PilingConstants
import com.example.domain.model.PilingMath
import com.example.domain.model.SiteDirections
import com.example.ui.theme.HandoverGreen
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AccentIndigoDark

enum class PointEditorTab {
  COMMENTS,
  DISTANCES,
  INSTRUCTIONS,
}

@Composable
fun PointEditorTabsBar(
  activeTab: PointEditorTab,
  onSelectTab: (PointEditorTab) -> Unit,
  modifier: Modifier = Modifier,
  instructionsCount: Int = 0,
) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  val currentOnSelectTab by rememberUpdatedState(onSelectTab)
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.background,
    border = BorderStroke(1.dp, ext.lineBorder),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      modifier = Modifier.fillMaxWidth().padding(4.dp),
    ) {
      PointEditorTabButton(
        label = strings["Comments"],
        icon = Icons.Default.Edit,
        selected = activeTab == PointEditorTab.COMMENTS,
        onClick = { currentOnSelectTab(PointEditorTab.COMMENTS) },
        testTag = "point_editor_tab_comments",
        modifier = Modifier.weight(1f),
      )
      PointEditorTabButton(
        label = strings["Distances"],
        icon = Icons.Default.Straighten,
        selected = activeTab == PointEditorTab.DISTANCES,
        onClick = { currentOnSelectTab(PointEditorTab.DISTANCES) },
        testTag = "point_editor_tab_distances",
        modifier = Modifier.weight(1f),
      )
      PointEditorTabButton(
        label = if (instructionsCount > 0) strings.format("Instructions (%1\$d)", instructionsCount) else strings["Instructions"],
        icon = Icons.AutoMirrored.Filled.ListAlt,
        selected = activeTab == PointEditorTab.INSTRUCTIONS,
        onClick = { currentOnSelectTab(PointEditorTab.INSTRUCTIONS) },
        testTag = "point_editor_tab_instructions",
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun PointEditorTabButton(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(10.dp),
    color =
      if (selected) MaterialTheme.colorScheme.primary
      else Color.Transparent,
    contentColor =
      if (selected) MaterialTheme.colorScheme.onPrimary
      else ext.mutedText,
    modifier = modifier.heightIn(min = 48.dp).testTag(testTag),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        modifier = Modifier.size(16.dp),
      )
      Spacer(Modifier.width(4.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun InlineLinePilesSelector(
  line: Int,
  selectedCol: Int,
  linePrefix: String,
  customCommentTypes: List<CustomCommentType>,
  notesForCol: (Int) -> PileNotes,
  onSelectCol: (Int) -> Unit,
  modifier: Modifier = Modifier,
  siteDirections: SiteDirections = SiteDirections(),
  centerCol: Int = PilingConstants.MID,
  implicitHandoverCols: Set<Int> = emptySet(),
) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  val currentOnSelectCol by rememberUpdatedState(onSelectCol)
  val colsCount = PilingConstants.colsForLine(line)
  val isExterior = PilingConstants.isExteriorLine(line)
  val slotsPerRow = 6

  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.background,
    border = BorderStroke(1.dp, ext.lineBorder),
    modifier = modifier.fillMaxWidth().testTag("inline_piles_selector"),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
      ) {
        Text(
          text = strings.format(
            "Piles %1\$s%2\$d%3\$s",
            linePrefix,
            line,
            if (isExterior) " (${strings["Exterior"]})" else "",
          ),
          style = MaterialTheme.typography.labelMedium,
          color = ext.mutedText,
          fontWeight = FontWeight.SemiBold,
        )
        Text(
          text =
            if (centerCol > 0) strings.format("Center P%1\$d", centerCol)
            else strings["No center"],
          style = MaterialTheme.typography.labelSmall,
          color = ext.mutedText,
        )
      }

      // Render all piles in LTR grid (2 rows of 6 slots) so P1..P11/P12 appear left-to-right at once
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
          val rowsCount = (colsCount + slotsPerRow - 1) / slotsPerRow
          for (r in 0 until rowsCount) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              for (slot in 0 until slotsPerRow) {
                val col = r * slotsPerRow + slot + 1
                if (col <= colsCount) {
                  val isSelected = col == selectedCol
                  val isCenter = centerCol > 0 && col == centerCol
                  val isImplicitOk = col in implicitHandoverCols
                  val colNotes = notesForCol(col)
                  val activeBuiltIn = colNotes.activeNoteTypes()
                  val customById = customCommentTypes.associateBy { it.id }
                  val dotColors = buildList {
                    activeBuiltIn.forEach { add(it.color) }
                    colNotes.customNotes.keys.forEach { cid ->
                      val ct = customById[cid]
                      add(PilingMath.parseComposeColor(ct?.colorHex ?: "#0EA5E9", Color(0xFF0EA5E9)))
                    }
                    if (isEmpty() && isImplicitOk) {
                      add(HandoverGreen)
                    }
                  }
                  val containerBg =
                    when {
                      isSelected -> MaterialTheme.colorScheme.primaryContainer
                      isCenter -> AccentIndigo.copy(alpha = 0.14f)
                      isImplicitOk -> HandoverGreen.copy(alpha = 0.10f)
                      dotColors.isNotEmpty() -> MaterialTheme.colorScheme.surface
                      else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                    }
                  val borderColor =
                    when {
                      isSelected -> MaterialTheme.colorScheme.primary
                      isCenter -> AccentIndigoDark
                      isImplicitOk -> HandoverGreen.copy(alpha = 0.7f)
                      dotColors.isNotEmpty() -> dotColors.first().copy(alpha = 0.7f)
                      else -> ext.lineBorder
                    }
                  Surface(
                    onClick = { currentOnSelectCol(col) },
                    shape = RoundedCornerShape(10.dp),
                    color = containerBg,
                    border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("sheet_pile_$col"),
                  ) {
                    Column(
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.Center,
                      modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                    ) {
                      Text(
                        text = if (isCenter) "P$col★" else "P$col",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected || isCenter) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color =
                          when {
                            isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                            isCenter -> AccentIndigoDark
                            isImplicitOk -> HandoverGreen
                            else -> MaterialTheme.colorScheme.onSurface
                          },
                        maxLines = 1,
                      )
                      Spacer(Modifier.height(3.dp))
                      Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.height(6.dp),
                      ) {
                        dotColors.take(4).forEach { c ->
                          Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(c))
                        }
                      }
                    }
                  }
                } else {
                  Spacer(Modifier.weight(1f))
                }
              }
            }
          }
        }
      }
    }
  }
}
