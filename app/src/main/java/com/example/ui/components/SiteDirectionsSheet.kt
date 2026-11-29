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
import com.example.ui.theme.LocalAppStrings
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
  val strings = LocalAppStrings.current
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
      SheetHeader(
        icon = Icons.Default.Explore,
        title = strings["Set site directions"],
        subtitle = strings.format(
          "Set the direction of %1\$s1 and pile P1 so all other directions and movement arrows are inferred automatically in the grid and reports.",
          linePrefix,
        ),
        accent = CompassBlue,
      )

      Spacer(Modifier.height(14.dp))

      // Visual Compass & Block Blueprint Preview
      SiteCompassBlueprintCard(directions = draft, linePrefix = linePrefix)

      Spacer(Modifier.height(14.dp))

      // 1. Line 1 orientation (West vs East)
      SheetSectionLabel(text = strings.format("1 · Row start (%1\$s1)", linePrefix), accent = CompassBlue)
      Text(
        text = strings.format(
          "Based on your choice, %1\$s%2\$d is automatically on the opposite side (%3\$s).",
          linePrefix,
          PilingConstants.LINES,
          draft.dirLabel(draft.lineEndDir, strings.language),
        ),
        style = MaterialTheme.typography.bodySmall,
        color = ext.mutedText,
        modifier = Modifier.padding(bottom = 8.dp),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        DirectionChoiceTile(
          title = strings.format(
            "%1\$s1 %2\$s (%3\$s)",
            linePrefix,
            draft.dirLabel("W", strings.language),
            "W",
          ),
          subtitle = strings.format(
            "%1\$s%2\$d %3\$s · ↑ %4\$s",
            linePrefix,
            PilingConstants.LINES,
            draft.dirLabel("E", strings.language),
            draft.dirLabel("W", strings.language),
          ),
          selected = draft.normalizedLine1Dir == "W",
          accent = CompassBlue,
          onClick = { draft = draft.copy(line1Dir = "W") },
          modifier = Modifier.weight(1f).testTag("dir_line1_W"),
        )
        DirectionChoiceTile(
          title = strings.format(
            "%1\$s1 %2\$s (%3\$s)",
            linePrefix,
            draft.dirLabel("E", strings.language),
            "E",
          ),
          subtitle = strings.format(
            "%1\$s%2\$d %3\$s · ↑ %4\$s",
            linePrefix,
            PilingConstants.LINES,
            draft.dirLabel("W", strings.language),
            draft.dirLabel("E", strings.language),
          ),
          selected = draft.normalizedLine1Dir == "E",
          accent = CompassBlue,
          onClick = { draft = draft.copy(line1Dir = "E") },
          modifier = Modifier.weight(1f).testTag("dir_line1_E"),
        )
      }

      Spacer(Modifier.height(14.dp))

      // 2. Pile 1 orientation (North vs South)
      SheetSectionLabel(text = strings["2 · Pile P1 position within the row"], accent = CompassTeal)
      Text(
        text = strings.format(
          "Based on your choice, the last pile (P11/P12) is automatically %1\$s.",
          draft.dirLabel(draft.pileEndDir, strings.language),
        ),
        style = MaterialTheme.typography.bodySmall,
        color = ext.mutedText,
        modifier = Modifier.padding(bottom = 8.dp),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        DirectionChoiceTile(
          title = strings.format("P1 %1\$s (%2\$s)", draft.dirLabel("N", strings.language), "N"),
          subtitle = strings.format(
            "P11/P12 %1\$s · ← %2\$s",
            draft.dirLabel("S", strings.language),
            draft.dirLabel("N", strings.language),
          ),
          selected = draft.normalizedPile1Dir == "N",
          accent = CompassTeal,
          onClick = { draft = draft.copy(pile1Dir = "N") },
          modifier = Modifier.weight(1f).testTag("dir_pile1_N"),
        )
        DirectionChoiceTile(
          title = strings.format("P1 %1\$s (%2\$s)", draft.dirLabel("S", strings.language), "S"),
          subtitle = strings.format(
            "P11/P12 %1\$s · ← %2\$s",
            draft.dirLabel("N", strings.language),
            draft.dirLabel("S", strings.language),
          ),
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
            text = strings["Approved directions summary:"],
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = CompassBlue,
          )
          Spacer(Modifier.height(4.dp))
          Text(
            text = strings.format(
              "Rows: %1\$s1 %2\$s · %3\$s%4\$d %5\$s\nPiles: P1 %6\$s · P12 %7\$s",
              linePrefix,
              draft.dirLabel(draft.normalizedLine1Dir, strings.language),
              linePrefix,
              PilingConstants.LINES,
              draft.dirLabel(draft.lineEndDir, strings.language),
              draft.dirLabel(draft.normalizedPile1Dir, strings.language),
              draft.dirLabel(draft.pileEndDir, strings.language),
            ),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
          )
          Spacer(Modifier.height(3.dp))
          Text(
            text = strings.format(
              "Alignment arrows: %1\$s Move %2\$s · %3\$s Move %4\$s",
              draft.eastWestArrow("W"),
              draft.dirLabel("W", strings.language),
              draft.eastWestArrow("E"),
              draft.dirLabel("E", strings.language),
            ),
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
        Text(strings["Save directions"], fontWeight = FontWeight.ExtraBold)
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
          Text(strings["Default"])
        }
        OutlinedButton(
          onClick = onDismiss,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
          Text(strings["Cancel"])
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
  val strings = LocalAppStrings.current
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
            text = strings.format(
              "↑ %1\$s1 · %2\$s (%3\$s)",
              linePrefix,
              directions.dirLabel(directions.normalizedLine1Dir, strings.language),
              directions.normalizedLine1Dir,
            ),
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
              text = strings.format(
                "← P1\n%1\$s",
                directions.dirLabel(directions.normalizedPile1Dir, strings.language),
              ),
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
              text = strings.format(
                "Grid diagram\n%1\$s ↔ %2\$s | %3\$s ↔ %4\$s",
                directions.normalizedLine1Dir,
                directions.lineEndDir,
                directions.normalizedPile1Dir,
                directions.pileEndDir,
              ),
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
              text = strings.format(
                "P12 →\n%1\$s",
                directions.dirLabel(directions.pileEndDir, strings.language),
              ),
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
            text = strings.format(
              "↓ %1\$s%2\$d · %3\$s (%4\$s)",
              linePrefix,
              PilingConstants.LINES,
              directions.dirLabel(directions.lineEndDir, strings.language),
              directions.lineEndDir,
            ),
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
