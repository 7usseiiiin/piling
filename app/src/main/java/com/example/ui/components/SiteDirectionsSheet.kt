package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.PilingConstants
import com.example.domain.model.SiteDirections
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.StatusOkGreen

private val CompassBlue = Color(0xFF0284C7)
private val CompassTeal = Color(0xFF0E8F8A)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteDirectionsSheet(
  currentDirections: SiteDirections,
  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  onSave: (SiteDirections) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val ext = LocalPilingColors.current
  var draft by remember(currentDirections) { mutableStateOf(currentDirections) }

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
          .testTag("site_directions_sheet")
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(40.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(CompassBlue.copy(alpha = 0.14f)),
        ) {
          Icon(
            imageVector = Icons.Default.Explore,
            contentDescription = "تحديد الاتجاهات",
            tint = CompassBlue,
            modifier = Modifier.size(22.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "تحديد اتجاهات الموقع",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
          )
          Text(
            text = "حدد اتجاه ${linePrefix}1 واتجاه بايل P1 ليتم استنتاج باقي الاتجاهات وأسهم التحريك تلقائيًا في الشبكة والتقارير.",
            style = MaterialTheme.typography.bodySmall,
            color = ext.mutedText,
          )
        }
      }

      Spacer(Modifier.height(14.dp))

      // Visual Compass & Block Blueprint Preview
      SiteCompassBlueprintCard(directions = draft, linePrefix = linePrefix)

      Spacer(Modifier.height(14.dp))

      // 1. Line 1 orientation (West vs East)
      Text(
        text = "1. موقع بداية الصف (${linePrefix}1):",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.padding(bottom = 4.dp),
      )
      Text(
        text = "بناءً على اختيارك، يصبح ${linePrefix}${PilingConstants.LINES} تلقائيًا في الجهة المقابلة (${draft.lineEndLabelAr()}).",
        style = MaterialTheme.typography.bodySmall,
        color = ext.mutedText,
        modifier = Modifier.padding(bottom = 8.dp),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        DirectionChoiceTile(
          title = "${linePrefix}1 غرب (W)",
          subtitle = "${linePrefix}${PilingConstants.LINES} شرق · ↑ للغرب",
          selected = draft.normalizedLine1Dir == "W",
          accent = CompassBlue,
          onClick = { draft = draft.copy(line1Dir = "W") },
          modifier = Modifier.weight(1f).testTag("dir_line1_W"),
        )
        DirectionChoiceTile(
          title = "${linePrefix}1 شرق (E)",
          subtitle = "${linePrefix}${PilingConstants.LINES} غرب · ↑ للشرق",
          selected = draft.normalizedLine1Dir == "E",
          accent = CompassBlue,
          onClick = { draft = draft.copy(line1Dir = "E") },
          modifier = Modifier.weight(1f).testTag("dir_line1_E"),
        )
      }

      Spacer(Modifier.height(14.dp))

      // 2. Pile 1 orientation (North vs South)
      Text(
        text = "2. موقع بايل P1 داخل الصف:",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.padding(bottom = 4.dp),
      )
      Text(
        text = "بناءً على اختيارك، يصبح آخر بايل (P11/P12) تلقائيًا في ${draft.pileEndLabelAr()}.",
        style = MaterialTheme.typography.bodySmall,
        color = ext.mutedText,
        modifier = Modifier.padding(bottom = 8.dp),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        DirectionChoiceTile(
          title = "P1 شمال (N)",
          subtitle = "P11/P12 جنوب · ← شمال",
          selected = draft.normalizedPile1Dir == "N",
          accent = CompassTeal,
          onClick = { draft = draft.copy(pile1Dir = "N") },
          modifier = Modifier.weight(1f).testTag("dir_pile1_N"),
        )
        DirectionChoiceTile(
          title = "P1 جنوب (S)",
          subtitle = "P11/P12 شمال · ← جنوب",
          selected = draft.normalizedPile1Dir == "S",
          accent = CompassTeal,
          onClick = { draft = draft.copy(pile1Dir = "S") },
          modifier = Modifier.weight(1f).testTag("dir_pile1_S"),
        )
      }

      Spacer(Modifier.height(14.dp))

      // Derived summary card
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = CompassBlue.copy(alpha = if (ext.isDark) 0.14f else 0.08f),
        border = BorderStroke(1.dp, CompassBlue.copy(alpha = 0.38f)),
        modifier = Modifier.fillMaxWidth().testTag("site_directions_summary"),
      ) {
        Column(modifier = Modifier.padding(12.dp)) {
          Text(
            text = "ملخص الاتجاهات المعتمدة:",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = CompassBlue,
          )
          Spacer(Modifier.height(4.dp))
          Text(
            text = draft.fullSummaryAr(linePrefix),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
          )
          Spacer(Modifier.height(3.dp))
          Text(
            text = "أسهم الألاينمنت: ${draft.eastWestArrow("W")} تحريك للغرب · ${draft.eastWestArrow("E")} تحريك للشرق",
            style = MaterialTheme.typography.labelSmall,
            color = ext.mutedText,
          )
        }
      }

      Spacer(Modifier.height(14.dp))

      Button(
        onClick = {
          onSave(draft)
          onDismiss()
        },
        colors =
          ButtonDefaults.buttonColors(
            containerColor = StatusOkGreen,
            contentColor = Color.White,
          ),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("site_directions_save_button"),
      ) {
        Text("حفظ الاتجاهات", fontWeight = FontWeight.ExtraBold)
      }

      Spacer(Modifier.height(8.dp))

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
          onClick = { draft = SiteDirections() },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("site_directions_reset_button"),
        ) {
          Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text("الافتراضي")
        }
        OutlinedButton(
          onClick = onDismiss,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
          Text("إلغاء")
        }
      }
    }
  }
}

@Composable
private fun DirectionChoiceTile(
  title: String,
  subtitle: String,
  selected: Boolean,
  accent: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = if (selected) accent.copy(alpha = if (ext.isDark) 0.22f else 0.12f) else MaterialTheme.colorScheme.background,
    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accent else ext.lineBorder),
    modifier = modifier.heightIn(min = 58.dp),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold,
        color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 10.sp,
        color = ext.mutedText,
        textAlign = TextAlign.Center,
      )
    }
  }
}

@Composable
private fun SiteCompassBlueprintCard(
  directions: SiteDirections,
  linePrefix: String,
) {
  val ext = LocalPilingColors.current
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.background,
    border = BorderStroke(1.dp, ext.lineBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth().padding(12.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = CompassBlue.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, CompassBlue.copy(alpha = 0.45f)),
        ) {
          Text(
            text = "↑ ${linePrefix}1 · ${directions.line1LabelAr()} (${directions.normalizedLine1Dir})",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = CompassBlue,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
          )
        }

        Spacer(Modifier.height(8.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = CompassTeal.copy(alpha = 0.13f),
            border = BorderStroke(1.dp, CompassTeal.copy(alpha = 0.4f)),
          ) {
            Text(
              text = "← P1\n${directions.pile1LabelAr()}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = CompassTeal,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            )
          }

          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier.weight(1f)
                .height(64.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, ext.lineBorder, RoundedCornerShape(10.dp)),
          ) {
            Canvas(modifier = Modifier.matchParentSize()) {
              val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
              drawLine(
                color = CompassBlue.copy(alpha = 0.45f),
                start = Offset(size.width / 2f, 6.dp.toPx()),
                end = Offset(size.width / 2f, size.height - 6.dp.toPx()),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = dash,
              )
              drawLine(
                color = CompassTeal.copy(alpha = 0.45f),
                start = Offset(8.dp.toPx(), size.height / 2f),
                end = Offset(size.width - 8.dp.toPx(), size.height / 2f),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = dash,
              )
            }
            Text(
              text = "مخطط الشبكة\n${directions.normalizedLine1Dir} ↔ ${directions.lineEndDir} | ${directions.normalizedPile1Dir} ↔ ${directions.pileEndDir}",
              style = MaterialTheme.typography.labelSmall,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = ext.mutedText,
              textAlign = TextAlign.Center,
            )
          }

          Surface(
            shape = RoundedCornerShape(10.dp),
            color = CompassTeal.copy(alpha = 0.13f),
            border = BorderStroke(1.dp, CompassTeal.copy(alpha = 0.4f)),
          ) {
            Text(
              text = "P12 →\n${directions.pileEndLabelAr()}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = CompassTeal,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            )
          }
        }

        Spacer(Modifier.height(8.dp))

        Surface(
          shape = CircleShape,
          color = CompassBlue.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, CompassBlue.copy(alpha = 0.45f)),
        ) {
          Text(
            text = "↓ ${linePrefix}${PilingConstants.LINES} · ${directions.lineEndLabelAr()} (${directions.lineEndDir})",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = CompassBlue,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
          )
        }
      }
    }
  }
}
