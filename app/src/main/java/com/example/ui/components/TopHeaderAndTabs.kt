package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.AccentTealDark

@Composable
fun PilingTopHeader(
  activeBlock: String,
  activeRow: Int,
  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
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
  onOpenSiteDirections: () -> Unit = {},
  onOpenCenterSettings: () -> Unit = {},
  onOpenFilter: () -> Unit,
  onTogglePen: () -> Unit,
  onToggleMultiSelect: () -> Unit,
  onToggleFieldMode: () -> Unit,
  onJumpToLastEdited: () -> Unit = {},
  onOpenMenu: () -> Unit,
  onHeaderColClick: (Int) -> Unit,
) {
  val ext = LocalPilingColors.current
  var showBlockPicker by remember { mutableStateOf(false) }
  var showLinePrefixPicker by remember { mutableStateOf(false) }
  val headerTitleColor =
    if (ext.isDark && appearance.titleColorHex.equals("#10222B", ignoreCase = true)) {
      MaterialTheme.colorScheme.onSurface
    } else {
      PilingMath.parseComposeColor(appearance.titleColorHex, MaterialTheme.colorScheme.onSurface)
    }
  val p6HeaderColor = PilingMath.parseComposeColor(appearance.p6ColorHex, if (ext.isDark) AccentTeal else AccentTealDark)

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shadowElevation = if (fieldMode) 0.dp else 3.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
      // Top bar: Brand + Line Prefix + Block Selector + Menu
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
      ) {
        BrandEmblem(modifier = Modifier.size(34.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "${appearance.rowScreenTitle.ifBlank { "شبكة الحفر" }} · Row $activeRow",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = headerTitleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = activeBlock,
            style = MaterialTheme.typography.labelSmall,
            color = ext.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        LinePrefixPillButton(
          linePrefix = linePrefix,
          onClick = { showLinePrefixPicker = true },
          modifier = Modifier.testTag("line_prefix_selector_button"),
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
              contentDescription = "اختر البلوك",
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
              contentDescription = "القائمة والتخزين",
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
                  .background(AccentTeal)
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
        for (r in 1..PilingConstants.ROWS) {
          val selected = r == activeRow
          val count = rowCounts.getOrElse(r) { 0 }
          Surface(
            onClick = { onSelectRow(r) },
            shape = RoundedCornerShape(10.dp),
            color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
            shadowElevation = if (selected) 2.dp else 0.dp,
            modifier = Modifier.weight(1f).heightIn(min = 42.dp).testTag("row_tab_$r"),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
              Text(
                text = "Row $r",
                style = MaterialTheme.typography.labelLarge,
                color =
                  if (selected) MaterialTheme.colorScheme.onPrimary
                  else MaterialTheme.colorScheme.onSurface,
              )
              Spacer(Modifier.width(6.dp))
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.clip(CircleShape)
                    .background(if (selected) AccentTeal else ext.lineBorder)
                    .padding(horizontal = 7.dp, vertical = 1.dp),
              ) {
                Text(
                  text = count.toString(),
                  style = MaterialTheme.typography.labelSmall,
                  color = if (selected) DeepSlate else ext.mutedText,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }

      // Filter / Pen / Multi-Select / Field Action Strip
      val filterLabel =
        when {
          activeCustomFilterName != null -> "فلتر: $activeCustomFilterName"
          activeFilter != null -> "فلتر: ${activeFilter.displayName(noteTypeTitles)}"
          else -> "فلتر"
        }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier =
          Modifier.fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp)
            .padding(bottom = if (lastEditedLine in 1..PilingConstants.LINES) 6.dp else 8.dp),
      ) {
        ActionFilterChip(
          label = filterLabel,
          selected = activeFilter != null || activeCustomFilterName != null,
          icon = Icons.Default.FilterAlt,
          onClick = onOpenFilter,
          modifier = Modifier.testTag("filter_button"),
        )
        ActionFilterChip(
          label = "قلم",
          selected = penMode,
          icon = Icons.Default.Edit,
          onClick = onTogglePen,
          modifier = Modifier.testTag("pen_mode_button"),
        )
        ActionFilterChip(
          label = "تحديد",
          selected = multiSelectMode,
          icon = Icons.Default.CheckBox,
          onClick = onToggleMultiSelect,
          modifier = Modifier.testTag("multi_select_button"),
        )
        ActionFilterChip(
          label = "ميداني",
          selected = fieldMode,
          icon = Icons.Default.WbSunny,
          onClick = onToggleFieldMode,
          modifier = Modifier.testTag("field_mode_button"),
        )
        ActionFilterChip(
          label = if (centerCol > 0) "السنتر P$centerCol" else "بدون سنتر",
          selected = centerCol != PilingConstants.centerColForLine(4),
          icon = Icons.Default.MyLocation,
          onClick = onOpenCenterSettings,
          modifier = Modifier.testTag("center_settings_button"),
        )
      }

      if (lastEditedLine in 1..PilingConstants.LINES) {
        val lineText = "$linePrefix$lastEditedLine"
        val jumpLabel =
          if (lastEditedBlock.isNotBlank() &&
            (lastEditedBlock != activeBlock || (lastEditedRow in 1..PilingConstants.ROWS && lastEditedRow != activeRow))
          ) {
            "آخر تعديل: $lastEditedBlock · Row $lastEditedRow · $lineText"
          } else {
            "آخر تعديل: $lineText"
          }
        val sapphireAccent = Color(0xFF0284C7)
        val cyanHighlight = Color(0xFF38BDF8)
        Surface(
          onClick = onJumpToLastEdited,
          shape = CircleShape,
          color = Color(0xFF0F172A),
          border = BorderStroke(1.dp, sapphireAccent.copy(alpha = 0.75f)),
          shadowElevation = 2.dp,
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 12.dp)
              .padding(bottom = 8.dp)
              .heightIn(min = 38.dp)
              .testTag("jump_last_edited_button"),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f),
            ) {
              Icon(
                imageVector = Icons.Default.MyLocation,
                contentDescription = "الانتقال إلى آخر صف تم تعديله",
                tint = cyanHighlight,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = jumpLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier.clip(CircleShape)
                  .background(sapphireAccent)
                  .padding(horizontal = 10.dp, vertical = 2.dp),
            ) {
              Text(
                text = "انتقال",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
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
            text = "$linePrefix · ميل",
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
          for (col in 1..PilingConstants.MAX_COLS) {
            val isStdMid = col == PilingConstants.MID
            val isExtMid = col == PilingConstants.EXTERIOR_MID
            val isExtOnly = col > PilingConstants.COLS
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
                      isExtOnly -> if (ext.isDark) AccentTeal else AccentTealDark
                      else -> MaterialTheme.colorScheme.onSurface
                    },
                )
                if (isExtMid || isExtOnly) {
                  Text(
                    text = if (isExtMid) "Ext★" else "Ext",
                    fontSize = 7.sp,
                    lineHeight = 8.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    color = if (isExtOnly) (if (ext.isDark) AccentTeal else AccentTealDark) else p6HeaderColor,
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
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(10.dp),
    color = AccentTeal.copy(alpha = if (ext.isDark) 0.16f else 0.14f),
    border = BorderStroke(1.dp, AccentTeal.copy(alpha = 0.55f)),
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
        color = if (ext.isDark) AccentTeal else AccentTealDark,
      )
      Spacer(Modifier.width(3.dp))
      Icon(
        imageVector = Icons.Default.KeyboardArrowDown,
        contentDescription = "تغيير حرف الصف",
        tint = if (ext.isDark) AccentTeal else AccentTealDark,
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

@Composable
private fun ActionFilterChip(
  label: String,
  selected: Boolean,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(10.dp),
    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        width = 1.dp,
        color = if (selected) MaterialTheme.colorScheme.primary else ext.lineBorder,
      ),
    shadowElevation = if (selected) 2.dp else 0.dp,
    modifier = modifier.heightIn(min = 38.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(15.dp),
      )
      Spacer(Modifier.width(4.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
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
    drawCircle(color = AccentTeal, radius = r, center = Offset(pad, pad))
    drawCircle(color = AccentTeal, radius = r, center = Offset(far, pad))
    drawCircle(color = Color.White, radius = r * 1.15f, center = Offset(w / 2f, h / 2f))
    drawCircle(color = AccentTeal, radius = r, center = Offset(pad, far))
    drawCircle(color = AccentTeal, radius = r, center = Offset(far, far))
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
    title = { Text("اختر البلوك (B1 – B143)", style = MaterialTheme.typography.titleMedium) },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          label = { Text("ابحث برقم البلوك (مثلاً 85)") },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) {
          SegmentChoiceButton(
            label = "الكل (143)",
            selected = !onlyWithNotes,
            onClick = { onlyWithNotes = false },
            modifier = Modifier.weight(1f),
          )
          SegmentChoiceButton(
            label = "بها ملاحظات (${blockCommentCounts.size})",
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
              text = "لا توجد بلوكات مطابقة",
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
                        cnt > 0 -> AccentTeal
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
                      color = if (isSelected) AccentTeal else AccentTealDark,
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
      TextButton(onClick = onDismiss) { Text("إغلاق") }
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
  val alphabet = remember { ('A'..'Z').map { it.toString() } }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = "تغيير حرف الصف",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
      )
    },
    text = {
      Column(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "اختر أي حرف للخطوط (${currentPrefix}1 – ${currentPrefix}${PilingConstants.LINES}) في الشاشات والتقارير:",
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
            label = { Text("حرف مخصص") },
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
                text = "تطبيق",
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
          Text("إرجاع C")
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("إغلاق") }
    },
  )
}
