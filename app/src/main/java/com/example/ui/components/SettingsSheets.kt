package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.CustomCommentType
import com.example.domain.model.NoteType
import com.example.domain.model.PilingConstants
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AccentIndigoDark
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CenterSettingsSheet(
  centerByRow: Map<Int, Int>,
  onSelectCenter: (row: Int, col: Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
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
          .padding(bottom = 20.dp),
    ) {
      SheetHeader(
        icon = Icons.Default.MyLocation,
        title = strings["Center settings"],
        subtitle = strings["Set separately for each row. Default: P6 for standard lines and P7 for Exterior lines."],
      )
      for (row in 1..PilingConstants.ROWS) {
        val override = centerByRow[row]
        val currentLabel =
          when {
            override == null -> strings["Default (P6 / P7)"]
            override == 0 -> strings["No center"]
            else -> strings.format("Center P%1\$d", override)
          }
        Column(
          modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = AccentIndigo.copy(alpha = if (ext.isDark) 0.24f else 0.15f),
            ) {
              Text(
                strings.format("Row %1\$d", row),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = if (ext.isDark) AccentIndigo else AccentIndigoDark,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
            Text(
              currentLabel,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = ext.mutedText,
            )
          }
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier =
              Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("center_row_${row}_options"),
          ) {
            CenterOptionChip(
              label = strings["Default"],
              selected = override == null,
              onClick = { onSelectCenter(row, -1) },
              modifier = Modifier.testTag("center_row_${row}_default"),
            )
            CenterOptionChip(
              label = strings["No center"],
              selected = override == 0,
              onClick = { onSelectCenter(row, 0) },
              modifier = Modifier.testTag("center_row_${row}_none"),
            )
            for (col in 1..PilingConstants.MAX_COLS) {
              CenterOptionChip(
                label = "P$col",
                selected = override == col,
                onClick = { onSelectCenter(row, col) },
                modifier = Modifier.testTag("center_row_${row}_p$col"),
              )
            }
          }
        }
      }
      Button(
        onClick = onDismiss,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("center_settings_done"),
      ) {
        Text(strings["Done"], fontWeight = FontWeight.ExtraBold)
      }
    }
  }
}

@Composable
private fun CenterOptionChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color =
      if (selected) {
        if (ext.isDark) AccentIndigo.copy(alpha = 0.30f) else AccentIndigo.copy(alpha = 0.18f)
      } else {
        MaterialTheme.colorScheme.background
      },
    border =
      BorderStroke(
        if (selected) 1.5.dp else 1.dp,
        if (selected) AccentIndigo else ext.lineBorder,
      ),
    modifier = modifier.heightIn(min = 38.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
      Text(
        label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
        color = if (selected) MaterialTheme.colorScheme.onSurface else ext.mutedText,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DistanceSettingsSheet(
  autoAdjustOnSave: Boolean,
  autoMoveComments: Boolean,
  onToggleAutoAdjust: (Boolean) -> Unit,
  onToggleAutoMove: (Boolean) -> Unit,
  onOpenLimits: () -> Unit,
  onOpenExteriorLimits: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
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
          .padding(bottom = 20.dp),
    ) {
      SheetHeader(
        icon = Icons.Default.Straighten,
        title = strings["Distance settings"],
        subtitle = strings["Automatic adjustment and comments when saving line distances."],
      )
      SettingSwitchRow(
        title = strings["Auto-adjust on save"],
        subtitle = strings["Redistribute distances across piles to reach the nearest allowed limits."],
        checked = autoAdjustOnSave,
        onCheckedChange = onToggleAutoAdjust,
        testTag = "distance_auto_adjust_switch",
      )
      SettingSwitchRow(
        title = strings["Add movement comments automatically"],
        subtitle = strings["Record a distance comment (how far the pile moved) while adjusting distances."],
        checked = autoMoveComments,
        onCheckedChange = onToggleAutoMove,
        testTag = "distance_auto_move_switch",
      )
      Spacer(Modifier.height(6.dp))
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = onOpenLimits,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("open_limits_button"),
        ) {
          Text(strings["Limits 4–54"], maxLines = 1)
        }
        OutlinedButton(
          onClick = onOpenExteriorLimits,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("open_exterior_limits_button"),
        ) {
          Text(strings["Limits 1–3"], maxLines = 1)
        }
      }
      Spacer(Modifier.height(10.dp))
      Button(
        onClick = onDismiss,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("distance_settings_done"),
      ) {
        Text(strings["Done"], fontWeight = FontWeight.ExtraBold)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportContentSheet(
  noteTypeTitles: Map<String, String> = emptyMap(),
  hiddenNoteKeys: Set<String> = emptySet(),
  hiddenCustomIds: Set<String> = emptySet(),
  customCommentTypes: List<CustomCommentType> = emptyList(),
  onToggleNote: (String, Boolean) -> Unit,
  onToggleCustom: (String, Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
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
          .padding(bottom = 20.dp),
    ) {
      SheetHeader(
        icon = Icons.Default.Checklist,
        title = strings["Report content"],
        subtitle = strings["Choose the comments that appear in reports and instructions."],
      )
      NoteType.selectable.forEach { type ->
        SettingSwitchRow(
          title = type.displayName(noteTypeTitles, strings.language),
          subtitle = type.placeholder(strings.language),
          checked = type.key !in hiddenNoteKeys,
          onCheckedChange = { onToggleNote(type.key, it) },
          testTag = "report_toggle_${type.key}",
        )
      }
      if (customCommentTypes.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        Text(
          strings["Custom comments"],
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.ExtraBold,
        )
        customCommentTypes.forEach { ct ->
          SettingSwitchRow(
            title = ct.name,
            subtitle = ct.placeholder(strings.language),
            checked = ct.id !in hiddenCustomIds,
            onCheckedChange = { onToggleCustom(ct.id, it) },
            testTag = "report_toggle_custom_${ct.id}",
          )
        }
      }
      Spacer(Modifier.height(10.dp))
      Button(
        onClick = onDismiss,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("report_content_done"),
      ) {
        Text(strings["Done"], fontWeight = FontWeight.ExtraBold)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisibleRowsSheet(
  visibleRows: Set<Int>,
  onToggleRow: (row: Int, visible: Boolean) -> Unit,
  onShowAll: () -> Unit,
  onHideAll: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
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
          .padding(bottom = 20.dp),
    ) {
      SheetHeader(
        icon = Icons.Default.Visibility,
        title = strings["Visible rows"],
        subtitle = strings["Choose the rows shown in screens and reports. Data from hidden rows is kept."],
      )
      for (row in 1..PilingConstants.ROWS) {
        SettingSwitchRow(
          title = strings.format("Row %1\$d", row),
          subtitle = if (row in visibleRows) strings["Visible in screens and reports"] else strings["Hidden"],
          checked = row in visibleRows,
          onCheckedChange = { onToggleRow(row, it) },
          testTag = "visible_row_${row}_switch",
        )
      }
      Spacer(Modifier.height(10.dp))
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = onShowAll,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("visible_rows_show_all"),
        ) {
          Text(strings["Show all"], fontWeight = FontWeight.ExtraBold)
        }
        OutlinedButton(
          onClick = onHideAll,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("visible_rows_hide_all"),
        ) {
          Text(strings["Hide all"], fontWeight = FontWeight.ExtraBold)
        }
      }
      Spacer(Modifier.height(8.dp))
      Button(
        onClick = onDismiss,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("visible_rows_done"),
      ) {
        Text(strings["Done"], fontWeight = FontWeight.ExtraBold)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExteriorLinesSheet(
  linePrefix: String,
  visibleExteriorLines: Set<Int>,
  onToggleLine: (line: Int, visible: Boolean) -> Unit,
  onShowAll: () -> Unit,
  onHideAll: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val strings = LocalAppStrings.current
  val allVisible = visibleExteriorLines.containsAll(PilingConstants.ALL_EXTERIOR_LINES)
  val allHidden = visibleExteriorLines.isEmpty()
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    modifier = Modifier.testTag("exterior_lines_sheet"),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 16.dp)
          .padding(bottom = 20.dp),
    ) {
      SheetHeader(
        icon = Icons.Default.Visibility,
        title = strings["Show lines"],
        subtitle = strings["Choose the drilling lines shown in screens and reports. Hidden line data is not deleted."],
      )
      for (line in PilingConstants.ALL_EXTERIOR_LINES) {
        SettingSwitchRow(
          title = "$linePrefix$line",
          subtitle = if (line in visibleExteriorLines) strings["Visible · 12 piles"] else strings["Hidden · data kept"],
          checked = line in visibleExteriorLines,
          onCheckedChange = { onToggleLine(line, it) },
          testTag = "exterior_line_${line}_switch",
        )
      }
      Spacer(Modifier.height(10.dp))
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = onHideAll,
          enabled = !allHidden,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("hide_all_exterior_lines_button"),
        ) {
          Text(strings["Hide all"], maxLines = 1)
        }
        Button(
          onClick = onShowAll,
          enabled = !allVisible,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("show_all_exterior_lines_button"),
        ) {
          Text(strings["Show all"], maxLines = 1)
        }
      }
      Spacer(Modifier.height(10.dp))
      Button(
        onClick = onDismiss,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("exterior_lines_done"),
      ) {
        Text(strings["Done"], fontWeight = FontWeight.ExtraBold)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TJointLinesSheet(
  linePrefix: String,
  tJointLines: Set<Int>,
  onToggleLine: (line: Int, selected: Boolean) -> Unit,
  onSelectAll: () -> Unit,
  onClearAll: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val strings = LocalAppStrings.current
  val allSelected = (1..PilingConstants.LINES).all { it in tJointLines }
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    modifier = Modifier.testTag("t_joint_lines_sheet"),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 16.dp)
          .padding(bottom = 20.dp),
    ) {
      SheetHeader(
        icon = Icons.Default.Straighten,
        title = strings["T-Jointing lines"],
        subtitle =
          strings["Choose the lines with T-jointing. They will be marked in the grid and reports."],
      )
      for (line in 1..PilingConstants.LINES) {
        SettingSwitchRow(
          title = "$linePrefix$line",
          subtitle = if (line in tJointLines) strings["T-Jointing"] else strings["Not selected"],
          checked = line in tJointLines,
          onCheckedChange = { onToggleLine(line, it) },
          testTag = "t_joint_line_${line}_switch",
        )
      }
      Spacer(Modifier.height(10.dp))
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        OutlinedButton(
          onClick = onClearAll,
          enabled = tJointLines.isNotEmpty(),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("clear_all_t_joint_lines_button"),
        ) {
          Text(strings["Clear all"], maxLines = 1)
        }
        Button(
          onClick = onSelectAll,
          enabled = !allSelected,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("select_all_t_joint_lines_button"),
        ) {
          Text(strings["Select all"], maxLines = 1)
        }
      }
      Spacer(Modifier.height(8.dp))
      Button(
        onClick = onDismiss,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("t_joint_lines_done"),
      ) {
        Text(strings["Done"], fontWeight = FontWeight.ExtraBold)
      }
    }
  }
}

@Composable
internal fun SettingSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String,
) {
  val ext = LocalPilingColors.current
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.background,
    border = BorderStroke(1.dp, ext.lineBorder),
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          title,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
        )
        Text(
          subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = ext.mutedText,
          maxLines = 2,
        )
      }
      Spacer(Modifier.width(8.dp))
      Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = Modifier.testTag(testTag),
      )
    }
  }
}
