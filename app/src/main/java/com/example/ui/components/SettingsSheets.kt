package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.AccentTealDark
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
      Text("إعداد السنتر", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
      Text(
        "لكل صف على حدة. الافتراضي P6 للخطوط القياسية و P7 للخطوط الخارجية.",
        style = MaterialTheme.typography.bodySmall,
        color = ext.mutedText,
        modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
      )
      for (row in 1..PilingConstants.ROWS) {
        val override = centerByRow[row]
        val currentLabel =
          when {
            override == null -> "افتراضي (P6 / P7)"
            override == 0 -> "بدون سنتر"
            else -> "السنتر P$override"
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
              shape = RoundedCornerShape(8.dp),
              color = AccentTeal.copy(alpha = if (ext.isDark) 0.24f else 0.15f),
            ) {
              Text(
                "ROW $row",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.ExtraBold,
                color = if (ext.isDark) AccentTeal else AccentTealDark,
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
              label = "افتراضي",
              selected = override == null,
              onClick = { onSelectCenter(row, -1) },
              modifier = Modifier.testTag("center_row_${row}_default"),
            )
            CenterOptionChip(
              label = "بدون سنتر",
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
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("center_settings_done"),
      ) {
        Text("تم", fontWeight = FontWeight.ExtraBold)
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
        if (ext.isDark) AccentTeal.copy(alpha = 0.30f) else AccentTeal.copy(alpha = 0.18f)
      } else {
        MaterialTheme.colorScheme.background
      },
    border =
      BorderStroke(
        if (selected) 1.5.dp else 1.dp,
        if (selected) AccentTeal else ext.lineBorder,
      ),
    modifier = modifier.height(36.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 12.dp),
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
      Text("إعدادات المسافات", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
      Text(
        "الضبط التلقائي والكومنتات أثناء حفظ مسافات الخط.",
        style = MaterialTheme.typography.bodySmall,
        color = ext.mutedText,
        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
      )
      SettingSwitchRow(
        title = "الضبط التلقائي عند الحفظ",
        subtitle = "إعادة توزيع المسافات على البايلات للوصول لأقرب حدود مسموحة.",
        checked = autoAdjustOnSave,
        onCheckedChange = onToggleAutoAdjust,
        testTag = "distance_auto_adjust_switch",
      )
      SettingSwitchRow(
        title = "إدراج كومنتات التحريك تلقائيًا",
        subtitle = "تسجيل كومنت المسافة (كم تحرّك البايل) أثناء ضبط المسافات.",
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
          modifier = Modifier.weight(1f).testTag("open_limits_button"),
        ) {
          Text("حدود 4–54", maxLines = 1)
        }
        OutlinedButton(
          onClick = onOpenExteriorLimits,
          modifier = Modifier.weight(1f).testTag("open_exterior_limits_button"),
        ) {
          Text("حدود 1–3", maxLines = 1)
        }
      }
      Spacer(Modifier.height(10.dp))
      Button(
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("distance_settings_done"),
      ) {
        Text("تم", fontWeight = FontWeight.ExtraBold)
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
      Text("محتوى التقارير", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
      Text(
        "اختر الكومنتات التي تظهر في التقارير والتعليمات.",
        style = MaterialTheme.typography.bodySmall,
        color = ext.mutedText,
        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
      )
      NoteType.selectable.forEach { type ->
        SettingSwitchRow(
          title = type.displayName(noteTypeTitles),
          subtitle = type.englishName,
          checked = type.key !in hiddenNoteKeys,
          onCheckedChange = { onToggleNote(type.key, it) },
          testTag = "report_toggle_${type.key}",
        )
      }
      if (customCommentTypes.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        Text(
          "كومنتات مخصصة",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.ExtraBold,
        )
        customCommentTypes.forEach { ct ->
          SettingSwitchRow(
            title = ct.name,
            subtitle = ct.symbol,
            checked = ct.id !in hiddenCustomIds,
            onCheckedChange = { onToggleCustom(ct.id, it) },
            testTag = "report_toggle_custom_${ct.id}",
          )
        }
      }
      Spacer(Modifier.height(10.dp))
      Button(
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("report_content_done"),
      ) {
        Text("تم", fontWeight = FontWeight.ExtraBold)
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
