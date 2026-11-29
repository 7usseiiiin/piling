package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.NoteType
import com.example.domain.model.PilingConstants
import com.example.domain.model.PilingMath
import com.example.domain.model.ReportAppearanceConfig
import com.example.domain.model.SiteDirections
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.localizedAppearanceText
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AccentIndigoDark

@Composable
fun PilingTopHeader(
  activeBlock: String,
  activeRow: Int,
  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  visibleRows: Set<Int> = setOf(1, 2, 3),
  visibleExteriorLines: Set<Int> = PilingConstants.ALL_EXTERIOR_LINES,
  siteDirections: SiteDirections = SiteDirections(),
  centerCol: Int = PilingConstants.MID,
  appearance: ReportAppearanceConfig = ReportAppearanceConfig(),
  rowCounts: List<Int>,
  blockCommentCounts: Map<String, Int>,
  activeFilter: NoteType?,
  activeCustomFilterName: String? = null,
  noteTypeTitles: Map<String, String> = emptyMap(),
  lastEditedBlock: String = "",
  lastEditedRow: Int = 0,
  lastEditedLine: Int = 0,
  penMode: Boolean,
  multiSelectMode: Boolean,
  fieldMode: Boolean,
  savedFilesCount: Int,
  onSelectBlock: (String) -> Unit,
  onSelectRow: (Int) -> Unit,
  onSelectLinePrefix: (String) -> Unit = {},
  onOpenFilter: () -> Unit,
  onTogglePen: () -> Unit,
  onToggleMultiSelect: () -> Unit,
  onToggleFieldMode: () -> Unit,
  onJumpToLastEdited: () -> Unit = {},
  onOpenMenu: () -> Unit,
  onHeaderColClick: (Int) -> Unit,
) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  var showBlockPicker by remember { mutableStateOf(false) }
  var showLinePrefixPicker by remember { mutableStateOf(false) }
  val headerTitleColor =
    if (ext.isDark && appearance.titleColorHex.equals("#10222B", ignoreCase = true)) {
      MaterialTheme.colorScheme.onSurface
    } else {
      PilingMath.parseComposeColor(appearance.titleColorHex, MaterialTheme.colorScheme.onSurface)
    }
  val p6HeaderColor = PilingMath.parseComposeColor(appearance.p6ColorHex, if (ext.isDark) AccentIndigo else AccentIndigoDark)
  val hasVisibleExterior = visibleExteriorLines.any(PilingConstants::isExteriorLine)
  val maxCols = if (hasVisibleExterior) PilingConstants.MAX_COLS else PilingConstants.COLS
  val canJumpToLastEdited =
    lastEditedLine in 1..PilingConstants.LINES &&
      (!PilingConstants.isExteriorLine(lastEditedLine) || lastEditedLine in visibleExteriorLines)

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shadowElevation = if (fieldMode) 0.dp else 3.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
      // Identity bar: brand emblem + screen name + block chooser + menu
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
      ) {
        BrandEmblem(modifier = Modifier.size(34.dp))
        Text(
          text = localizedAppearanceText(appearance.rowScreenTitle, "شبكة الحفر", "Drilling grid", strings),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.ExtraBold,
          color = headerTitleColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )

        // Block selector pill
        Surface(
          onClick = { showBlockPicker = true },
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.background,
          border = BorderStroke(1.dp, ext.lineBorder),
          modifier = Modifier.heightIn(min = 48.dp).testTag("block_selector_button"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          ) {
            Text(
              text = activeBlock,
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
                .border(1.dp, ext.lineBorder, RoundedCornerShape(10.dp))
                .testTag("menu_button"),
          ) {
            Icon(
              imageVector = Icons.Default.Menu,
              contentDescription = strings["Menu & storage"],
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

      // Row 1 / 2 / 3 Tabs
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.background)
            .border(1.dp, ext.lineBorder, RoundedCornerShape(14.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        for (r in (1..PilingConstants.ROWS).filter { it in visibleRows }) {
          val selected = r == activeRow
          val count = rowCounts.getOrElse(r) { 0 }
          Surface(
            onClick = { onSelectRow(r) },
            shape = RoundedCornerShape(11.dp),
            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
            shadowElevation = if (selected) 1.dp else 0.dp,
            modifier = Modifier.weight(1f).heightIn(min = 42.dp).testTag("row_tab_$r"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
              Text(
                text = strings.format("Row %1\$d", r),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                color =
                  if (selected) MaterialTheme.colorScheme.onPrimary
                  else MaterialTheme.colorScheme.onSurface,
              )
              Spacer(Modifier.width(6.dp))
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.clip(CircleShape)
                    .background(
                      if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)
                      else ext.lineBorder.copy(alpha = 0.65f)
                    )
                    .padding(horizontal = 7.dp, vertical = 1.dp),
              ) {
                Text(
                  text = count.toString(),
                  style = MaterialTheme.typography.labelSmall,
                  color =
                    if (selected) MaterialTheme.colorScheme.onPrimary else ext.mutedText,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }

      // Tool dock: edit modes as one segmented control + filter sheet entry
      val filterActive = activeFilter != null || activeCustomFilterName != null
      val filterName =
        when {
          activeCustomFilterName != null -> activeCustomFilterName
          activeFilter != null -> activeFilter.displayName(noteTypeTitles, strings.language)
          else -> null
        }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(bottom = if (canJumpToLastEdited) 6.dp else 8.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp),
          modifier =
            Modifier.weight(1f)
              .clip(RoundedCornerShape(12.dp))
              .background(MaterialTheme.colorScheme.background)
              .border(1.dp, ext.lineBorder, RoundedCornerShape(12.dp))
              .padding(3.dp),
        ) {
          ToolToggleSegment(
            label = strings["Pen"],
            icon = Icons.Default.Edit,
            selected = penMode,
            onClick = onTogglePen,
            modifier = Modifier.weight(1f).testTag("pen_mode_button"),
          )
          ToolToggleSegment(
            label = strings["Select"],
            icon = Icons.Default.CheckBox,
            selected = multiSelectMode,
            onClick = onToggleMultiSelect,
            modifier = Modifier.weight(1f).testTag("multi_select_button"),
          )
          ToolToggleSegment(
            label = strings["Field"],
            icon = Icons.Default.WbSunny,
            selected = fieldMode,
            onClick = onToggleFieldMode,
            modifier = Modifier.weight(1f).testTag("field_mode_button"),
          )
        }

        Surface(
          onClick = onOpenFilter,
          shape = RoundedCornerShape(12.dp),
          color =
            if (filterActive) {
              MaterialTheme.colorScheme.primary.copy(alpha = if (ext.isDark) 0.20f else 0.09f)
            } else {
              MaterialTheme.colorScheme.surface
            },
          border =
            BorderStroke(
              1.dp,
              if (filterActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
              else ext.lineBorder,
            ),
          modifier = Modifier.heightIn(min = 46.dp).testTag("filter_button"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
          ) {
            Icon(
              imageVector = Icons.Default.FilterAlt,
              contentDescription = if (filterName == null) strings["Filter comments"] else null,
              tint =
                if (filterActive) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(16.dp),
            )
            if (filterName != null) {
              Spacer(Modifier.width(4.dp))
              Text(
                text = filterName,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 72.dp),
              )
            }
          }
        }
      }

      if (canJumpToLastEdited) {
        val lineText = "$linePrefix$lastEditedLine"
        val jumpLabel =
          if (lastEditedBlock.isNotBlank() &&
            (lastEditedBlock != activeBlock || (lastEditedRow in 1..PilingConstants.ROWS && lastEditedRow != activeRow))
          ) {
            strings.format(
              "Last edited: %1\$s · Row %2\$d · %3\$s",
              lastEditedBlock,
              lastEditedRow,
              lineText,
            )
          } else {
            strings.format("Last edited: %1\$s", lineText)
          }
        Surface(
          onClick = onJumpToLastEdited,
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primary.copy(alpha = if (ext.isDark) 0.16f else 0.07f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 12.dp)
              .padding(bottom = 8.dp)
              .heightIn(min = 40.dp)
              .testTag("jump_last_edited_button"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
          ) {
            Icon(
              imageVector = Icons.Default.MyLocation,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = jumpLabel,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(6.dp))
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.clip(RoundedCornerShape(7.dp))
                  .background(MaterialTheme.colorScheme.primary)
                  .padding(horizontal = 9.dp, vertical = 3.dp),
            ) {
              Text(
                text = strings["Go"],
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            }
          }
        }
      }

      HorizontalDivider(color = ext.lineBorder, thickness = if (fieldMode) 2.dp else 1.dp)

      // Sticky LTR Column Header (خط | P1..P12)
      CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier =
            Modifier.fillMaxWidth()
              .background(MaterialTheme.colorScheme.surface)
              .padding(vertical = 6.dp, horizontal = 12.dp),
        ) {
          Text(
            text = strings.format("%1\$s · %2\$s", linePrefix, strings["Slope"]),
            style = MaterialTheme.typography.labelSmall,
            color = ext.mutedText,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier =
              Modifier.width(56.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable { showLinePrefixPicker = true }
                .padding(vertical = 2.dp),
          )
          for (col in 1..maxCols) {
            // centerCol == 0 means the row has no center pile, so nothing is highlighted
            val isStdMid = centerCol in 1..PilingConstants.COLS && col == centerCol
            val isExtMid = hasVisibleExterior && col == PilingConstants.EXTERIOR_MID
            val isExtOnly = hasVisibleExterior && col > PilingConstants.COLS
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.weight(1f)
                  .clip(RoundedCornerShape(6.dp))
                  .then(
                    if (multiSelectMode) {
                      Modifier.clickable { onHeaderColClick(col) }
                    } else Modifier
                  )
                  .padding(vertical = 2.dp),
            ) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                  text = "P$col",
                  style = MaterialTheme.typography.labelSmall,
                  fontSize = 10.5.sp,
                  fontWeight = FontWeight.ExtraBold,
                  maxLines = 1,
                  softWrap = false,
                  color =
                    when {
                      isStdMid || isExtMid -> p6HeaderColor
                      isExtOnly -> if (ext.isDark) AccentIndigo else AccentIndigoDark
                      else -> MaterialTheme.colorScheme.onSurface
                    },
                )
                if (isExtMid || isExtOnly) {
                  Text(
                    text = if (isExtMid) strings["Ext★"] else strings["Ext"],
                    fontSize = 7.sp,
                    lineHeight = 8.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    color = if (isExtOnly) (if (ext.isDark) AccentIndigo else AccentIndigoDark) else p6HeaderColor,
                  )
                }
              }
            }
          }
        }
      }
      HorizontalDivider(color = ext.lineBorder, thickness = 1.dp)
    }
  }

  if (showBlockPicker) {
    BlockPickerDialog(
      currentBlock = activeBlock,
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

@Composable
fun LinePrefixPillButton(
  linePrefix: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(10.dp),
    color = AccentIndigo.copy(alpha = if (ext.isDark) 0.16f else 0.14f),
    border = BorderStroke(1.dp, AccentIndigo.copy(alpha = 0.55f)),
    modifier = modifier.heightIn(min = 48.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
      Text(
        text = linePrefix,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold,
        color = if (ext.isDark) AccentIndigo else AccentIndigoDark,
      )
      Spacer(Modifier.width(3.dp))
      Icon(
        imageVector = Icons.Default.KeyboardArrowDown,
        contentDescription = strings["Change line prefix"],
        tint = if (ext.isDark) AccentIndigo else AccentIndigoDark,
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

@Composable
private fun ToolToggleSegment(
  label: String,
  selected: Boolean,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(9.dp),
    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
    shadowElevation = if (selected) 1.dp else 0.dp,
    modifier = modifier.heightIn(min = 40.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      modifier = Modifier.padding(horizontal = 3.dp, vertical = 6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint =
          if (selected) MaterialTheme.colorScheme.onPrimary
          else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(15.dp),
      )
      Spacer(Modifier.width(3.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
        color =
          if (selected) MaterialTheme.colorScheme.onPrimary
          else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
fun BrandEmblem(modifier: Modifier = Modifier) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    drawRoundRect(
      color = DeepSlate,
      cornerRadius = CornerRadius(w * 0.26f, w * 0.26f),
    )
    val r = w * 0.095f
    val pad = w * 0.29f
    val far = w - pad
    drawCircle(color = AccentIndigo, radius = r, center = Offset(pad, pad))
    drawCircle(color = AccentIndigo, radius = r, center = Offset(far, pad))
    drawCircle(color = Color.White, radius = r * 1.15f, center = Offset(w / 2f, h / 2f))
    drawCircle(color = AccentIndigo, radius = r, center = Offset(pad, far))
    drawCircle(color = AccentIndigo, radius = r, center = Offset(far, far))
  }
}

@Composable
fun BlockPickerDialog(
  currentBlock: String,
  blockCommentCounts: Map<String, Int>,
  onSelect: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var query by remember { mutableStateOf("") }
  var onlyWithNotes by remember { mutableStateOf(false) }
  val strings = LocalAppStrings.current
  val allBlocks = remember { (1..PilingConstants.BLOCKS).map { "B$it" } }
  val filtered =
    remember(query, onlyWithNotes, blockCommentCounts) {
      val q = query.trim().uppercase()
      allBlocks.filter { blk ->
        val matchesQ = q.isEmpty() || blk.contains(q) || blk.drop(1) == q
        val matchesNotes = !onlyWithNotes || (blockCommentCounts[blk] ?: 0) > 0
        matchesQ && matchesNotes
      }
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings["Choose block (B1 – B143)"], style = MaterialTheme.typography.titleMedium) },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          label = { Text(strings["Search by block number (e.g. 85)"]) },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) {
          SegmentChoiceButton(
            label = strings["All (143)"],
            selected = !onlyWithNotes,
            onClick = { onlyWithNotes = false },
            modifier = Modifier.weight(1f),
          )
          SegmentChoiceButton(
            label = strings.format("With notes (%1\$d)", blockCommentCounts.size),
            selected = onlyWithNotes,
            onClick = { onlyWithNotes = true },
            modifier = Modifier.weight(1f),
          )
        }
        if (filtered.isEmpty()) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth().height(160.dp),
          ) {
            Text(
              text = strings["No matching blocks"],
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        } else {
          LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().height(260.dp),
          ) {
            items(filtered) { blk ->
              val isSelected = blk == currentBlock
              val cnt = blockCommentCounts[blk] ?: 0
              Surface(
                onClick = { onSelect(blk) },
                shape = RoundedCornerShape(10.dp),
                color =
                  if (isSelected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.background,
                border =
                  BorderStroke(
                    width = if (cnt > 0 && !isSelected) 1.5.dp else 1.dp,
                    color =
                      when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        cnt > 0 -> AccentIndigo
                        else -> MaterialTheme.colorScheme.outline
                      },
                  ),
                modifier = Modifier.heightIn(min = 48.dp),
              ) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.Center,
                  modifier = Modifier.padding(vertical = 4.dp),
                ) {
                  Text(
                    text = blk,
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = 13.sp,
                    color =
                      if (isSelected) MaterialTheme.colorScheme.onPrimary
                      else MaterialTheme.colorScheme.onSurface,
                  )
                  if (cnt > 0) {
                    Text(
                      text = "$cnt",
                      fontSize = 9.5.sp,
                      fontWeight = FontWeight.Bold,
                      color = if (isSelected) AccentIndigo else AccentIndigoDark,
                    )
                  }
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text(strings["Close"]) }
    },
  )
}

@Composable
fun LinePrefixPickerDialog(
  currentPrefix: String,
  onSelect: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var customInput by remember(currentPrefix) { mutableStateOf(currentPrefix) }
  val strings = LocalAppStrings.current
  val alphabet = remember { ('A'..'Z').map { it.toString() } }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = strings["Change line prefix"],
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
      )
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = strings.format(
            "Choose a letter for the lines (%1\$s1 – %2\$s%3\$d) in screens and reports:",
            currentPrefix,
            currentPrefix,
            PilingConstants.LINES,
          ),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(bottom = 10.dp),
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        ) {
          OutlinedTextField(
            value = customInput,
            onValueChange = { raw ->
              if (raw.length <= 4) customInput = raw
            },
            label = { Text(strings["Custom prefix"]) },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("custom_line_prefix_input"),
          )
          Surface(
            onClick = {
              val trimmed = customInput.trim()
              if (trimmed.isNotEmpty()) onSelect(trimmed)
            },
            enabled = customInput.trim().isNotEmpty(),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.heightIn(min = 48.dp).testTag("apply_custom_line_prefix_button"),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
              Text(
                text = strings["Apply"],
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            }
          }
        }

        LazyVerticalGrid(
          columns = GridCells.Fixed(6),
          verticalArrangement = Arrangement.spacedBy(6.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth().height(230.dp),
        ) {
          items(alphabet) { letter ->
            val isSelected = letter.equals(currentPrefix, ignoreCase = true)
            Surface(
              onClick = { onSelect(letter) },
              shape = RoundedCornerShape(10.dp),
              color =
                if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.background,
              border =
                BorderStroke(
                  width = if (isSelected) 1.5.dp else 1.dp,
                  color =
                    if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline,
                ),
              modifier = Modifier.heightIn(min = 48.dp).testTag("line_prefix_option_$letter"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(
                  text = letter,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.ExtraBold,
                  color =
                    if (isSelected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      if (!currentPrefix.equals(PilingConstants.DEFAULT_LINE_PREFIX, ignoreCase = true)) {
        TextButton(onClick = { onSelect(PilingConstants.DEFAULT_LINE_PREFIX) }) {
          Text(strings["Reset C"])
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings["Close"]) }
    },
  )
}
