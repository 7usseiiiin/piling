package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.BlockDashboardMetrics
import com.example.domain.model.CustomCommentType
import com.example.domain.model.NoteType
import com.example.domain.model.PilingConstants
import com.example.domain.model.PilingMath
import com.example.domain.model.ReportAppearanceConfig
import com.example.domain.model.RowMetricsSummary
import com.example.domain.model.UserRole
import com.example.ui.auth.roleAccent
import com.example.ui.auth.roleIcon
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AccentIndigoSoft
import com.example.ui.theme.CenterTintDark
import com.example.ui.theme.CenterTintLight
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.MintGreen
import com.example.ui.theme.NavyPanel
import com.example.ui.theme.StatusOkGreen

private val RowAccent1 = Color(0xFF6366F1)
private val RowAccent2 = Color(0xFF0EA5E9)
private val RowAccent3 = Color(0xFF10B981)
private val AmberAccent = Color(0xFFF5A524)

@Composable
fun DashboardScreen(
  activeBlock: String,
  activeRow: Int,
  linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
  appearance: ReportAppearanceConfig = ReportAppearanceConfig(),
  customCommentTypes: List<CustomCommentType> = emptyList(),
  noteTypeTitles: Map<String, String> = emptyMap(),
  blockCommentCounts: Map<String, Int>,
  metrics: BlockDashboardMetrics,
  visibleRows: Set<Int> = setOf(1, 2, 3),
  visibleExteriorLines: Set<Int> = PilingConstants.ALL_EXTERIOR_LINES,
  totalReportsCount: Int,
  completedProjectsTodayCount: Int,
  savedFilesCount: Int,
  sessionName: String = "",
  sessionRole: UserRole? = null,
  onSelectBlock: (String) -> Unit,
  onSelectRow: (Int) -> Unit = {},
  onSelectLinePrefix: (String) -> Unit = {},
  onFilterCommentClick: (NoteType) -> Unit,
  onFilterCustomCommentClick: (String) -> Unit = {},
  onOpenAddCustomComment: () -> Unit = {},
  onOpenCommentsManager: () -> Unit = {},
  onOpenMenu: () -> Unit,
  onOpenExteriorLines: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  var showBlockPicker by remember { mutableStateOf(false) }
  var showLinePrefixPicker by remember { mutableStateOf(false) }
  var rowFilter by rememberSaveable { mutableIntStateOf(0) }
  val headerTitleColor =
    if (ext.isDark && appearance.titleColorHex.equals("#10222B", ignoreCase = true)) {
      MaterialTheme.colorScheme.onSurface
    } else {
      PilingMath.parseComposeColor(appearance.titleColorHex, MaterialTheme.colorScheme.onSurface)
    }

  val availableRows =
    (1..PilingConstants.ROWS).filter { it in visibleRows }.ifEmpty {
      (1..PilingConstants.ROWS).toList()
    }
  val activeRowFilter = if (rowFilter == 0 || rowFilter in availableRows) rowFilter else 0
  val allRows =
    metrics.rowSummaries.ifEmpty { (1..PilingConstants.ROWS).map { RowMetricsSummary(row = it) } }
  val gaugeRows = allRows.filter { it.row in availableRows }
  val scopedRows =
    gaugeRows
      .filter { activeRowFilter == 0 || it.row == activeRowFilter }
      .ifEmpty { gaugeRows }
  val perRowPiles =
    visibleExteriorLines.size * PilingConstants.EXTERIOR_COLS +
      (PilingConstants.LINES - PilingConstants.EXTERIOR_LINES_MAX) * PilingConstants.COLS
  val totalPiles = (perRowPiles * scopedRows.size).coerceAtLeast(1)
  val handoverPiles =
    scopedRows.sumOf { it.handoverPilesCount }.coerceIn(0, totalPiles)
  val incompletePiles =
    scopedRows.sumOf { it.incompletePilesCount }.coerceIn(0, totalPiles - handoverPiles)
  val (scopedTypeCounts, scopedCustomCounts) = scopedNoteCounts(scopedRows)
  val notesTotal =
    scopedTypeCounts.filterKeys { it != NoteType.HANDOVER }.values.sum() +
      scopedCustomCounts.values.sum()

  Column(modifier = modifier.fillMaxSize()) {
    DashboardTopBar(
      title = appearance.dashboardTitle(strings.language),
      subtitle = appearance.reportTitle.trim().ifBlank { strings["Drilling notes"] },
      titleColor = headerTitleColor,
      savedFilesCount = savedFilesCount,
      onOpenMenu = onOpenMenu,
    )

    Column(
      verticalArrangement = Arrangement.spacedBy(14.dp),
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 14.dp, vertical = 14.dp)
          .testTag("dashboard_screen"),
    ) {
      GreetingSection(
        activeBlock = activeBlock,
        activeRow = activeRow,
        linePrefix = linePrefix,
        sessionName = sessionName,
        sessionRole = sessionRole,
        onOpenBlockPicker = { showBlockPicker = true },
        onOpenLinePrefixPicker = { showLinePrefixPicker = true },
      )

      KpiStrip(
        reportsCount = totalReportsCount,
        completedTodayCount = completedProjectsTodayCount,
        notesCount = notesTotal,
      )

      DashboardScopeBar(
        availableRows = availableRows,
        selectedRow = activeRowFilter,
        onSelectRow = { rowFilter = it },
        visibleExteriorLines = visibleExteriorLines,
        linePrefix = linePrefix,
        onOpenExteriorLines = onOpenExteriorLines,
      )

      ReadinessHeroCard(
        rows = scopedRows,
        handoverPiles = handoverPiles,
        incompletePiles = incompletePiles,
        totalPiles = totalPiles,
      )

      RowsGaugeCard(
        rows = scopedRows,
        activeRow = activeRow,
        perRowPiles = perRowPiles,
        onSelectRow = onSelectRow,
      )

      NotesRingCard(
        noteTypeTitles = noteTypeTitles,
        customCommentTypes = customCommentTypes,
        countsByType = scopedTypeCounts,
        customCounts = scopedCustomCounts,
        notesTotal = notesTotal,
        onFilterCommentClick = onFilterCommentClick,
        onFilterCustomCommentClick = onFilterCustomCommentClick,
        onOpenAddCustomComment = onOpenAddCustomComment,
        onOpenCommentsManager = onOpenCommentsManager,
      )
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

private fun scopedNoteCounts(
  rows: List<RowMetricsSummary>,
): Pair<Map<NoteType, Int>, Map<String, Int>> {
  val types = mutableMapOf<NoteType, Int>()
  val customs = mutableMapOf<String, Int>()
  rows.forEach { row ->
    row.countsByType.forEach { (type, count) ->
      if (count != 0) types[type] = (types[type] ?: 0) + count
    }
    row.customCounts.forEach { (id, count) ->
      if (count != 0) customs[id] = (customs[id] ?: 0) + count
    }
  }
  return types to customs
}

@Composable
private fun DashboardScopeBar(
  availableRows: List<Int>,
  selectedRow: Int,
  onSelectRow: (Int) -> Unit,
  visibleExteriorLines: Set<Int>,
  linePrefix: String,
  onOpenExteriorLines: () -> Unit,
) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, ext.lineBorder.copy(alpha = 0.7f)),
    modifier = Modifier.fillMaxWidth().testTag("dashboard_scope_bar"),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        ScopePill(
          label = strings.scopeAllRows,
          selected = selectedRow == 0,
          tag = "dashboard_row_filter_all",
          onClick = { onSelectRow(0) },
        )
        availableRows.forEach { row ->
          ScopePill(
            label = "${strings.rowLabel} $row",
            selected = selectedRow == row,
            tag = "dashboard_row_filter_$row",
            onClick = { onSelectRow(row) },
          )
        }
      }
      Spacer(Modifier.height(8.dp))
      val visibleLabels =
        visibleExteriorLines.sorted().joinToString(" · ") { "$linePrefix$it" }
          .ifEmpty { strings["No exterior lines visible"] }
      Surface(
        onClick = onOpenExteriorLines,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.background,
        border = BorderStroke(1.dp, ext.lineBorder),
        modifier = Modifier.fillMaxWidth().testTag("dashboard_open_exterior_lines"),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
          Icon(
            imageVector = Icons.Default.Visibility,
            contentDescription = null,
            tint = if (visibleExteriorLines.isEmpty()) AmberAccent else AccentIndigo,
            modifier = Modifier.size(18.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = strings.exteriorLinesTitle,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
            )
            Text(
              text = visibleLabels,
              style = MaterialTheme.typography.labelSmall,
              fontSize = 9.5.sp,
              fontWeight = FontWeight.Medium,
              color = if (visibleExteriorLines.isEmpty()) AmberAccent else StatusOkGreen,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Text(
            text = strings["Edit"],
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = AccentIndigo,
          )
        }
      }
    }
  }
}

@Composable
private fun ScopePill(
  label: String,
  selected: Boolean,
  tag: String,
  onClick: () -> Unit,
) {
  val ext = LocalPilingColors.current
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color =
      if (selected) AccentIndigo
      else if (ext.isDark) MaterialTheme.colorScheme.surfaceVariant else Color.White,
    border = if (selected) null else BorderStroke(1.dp, ext.lineBorder.copy(alpha = 0.7f)),
    modifier = Modifier.testTag(tag),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
      fontSize = 11.sp,
      color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
    )
  }
}

@Composable
private fun DashboardTopBar(
  title: String,
  subtitle: String,
  titleColor: Color,
  savedFilesCount: Int,
  onOpenMenu: () -> Unit,
) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  Surface(
    color = MaterialTheme.colorScheme.surface,
    shadowElevation = 1.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier =
        Modifier.fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
      BrandEmblem(modifier = Modifier.size(34.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.ExtraBold,
          color = titleColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = ext.mutedText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Box {
        IconButton(
          onClick = onOpenMenu,
          modifier =
            Modifier.size(42.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.primaryContainer)
              .testTag("dashboard_menu_button"),
        ) {
          Icon(
            imageVector = Icons.Default.Menu,
            contentDescription = strings["Menu & storage"],
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
        }
        if (savedFilesCount > 0) {
          Box(
            modifier =
              Modifier.align(Alignment.TopEnd)
                .padding(6.dp)
                .size(8.dp)
                .clip(CircleShape)
                .background(MintGreen)
          )
        }
      }
    }
  }
}

@Composable
private fun GreetingSection(
  activeBlock: String,
  activeRow: Int,
  linePrefix: String,
  sessionName: String = "",
  sessionRole: UserRole? = null,
  onOpenBlockPicker: () -> Unit,
  onOpenLinePrefixPicker: () -> Unit,
) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  Column(modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Text(
        text =
          if (sessionName.isNotBlank()) strings.format("Welcome back, %1\$s", sessionName)
          else strings.welcome,
        style = MaterialTheme.typography.bodySmall,
        color = ext.mutedText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f, fill = false),
      )
      if (sessionRole != null) {
        Spacer(Modifier.width(6.dp))
        RoleBadge(role = sessionRole)
      }
    }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      modifier =
        Modifier.clip(RoundedCornerShape(12.dp))
          .clickable(onClick = onOpenBlockPicker)
          .padding(vertical = 2.dp, horizontal = 2.dp)
          .testTag("dashboard_block_selector"),
    ) {
      Text(
        text = "${strings.blockLabel} $activeBlock",
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Icon(
        imageVector = Icons.Default.KeyboardArrowDown,
        contentDescription = strings["Choose block"],
        tint = ext.mutedText,
        modifier = Modifier.size(22.dp),
      )
    }

    Spacer(Modifier.height(10.dp))

    Row(
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth(),
    ) {
      InfoChip(
        text = PilingMath.todayFormatted(),
        icon = Icons.Default.DateRange,
        tint = ext.mutedText,
      )
      InfoChip(
        text = "${strings.rowLabel} $activeRow",
        icon = null,
        tint = AccentIndigo,
        containerColor = MaterialTheme.colorScheme.primaryContainer,
      )
      InfoChip(
        text = "$linePrefix 1–$linePrefix ${PilingConstants.LINES}",
        icon = null,
        tint = ext.mutedText,
        onClick = onOpenLinePrefixPicker,
        modifier = Modifier.testTag("dashboard_line_prefix_button"),
      )
    }
  }
}

@Composable
private fun RoleBadge(role: UserRole) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  val accent = roleAccent(role, ext.isDark)
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    modifier =
      Modifier.clip(CircleShape)
        .background(accent.copy(alpha = if (ext.isDark) 0.20f else 0.10f))
        .padding(horizontal = 8.dp, vertical = 3.dp),
  ) {
    Icon(
      imageVector = roleIcon(role),
      contentDescription = null,
      tint = accent,
      modifier = Modifier.size(11.dp),
    )
    Text(
      text = strings[role.englishLabel],
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.Bold,
      color = accent,
    )
  }
}

@Composable
private fun InfoChip(
  text: String,
  icon: ImageVector?,
  tint: Color,
  modifier: Modifier = Modifier,
  containerColor: Color? = null,
  onClick: (() -> Unit)? = null,
) {
  val ext = LocalPilingColors.current
  val isAccent = containerColor != null
  val bg = containerColor ?: if (ext.isDark) MaterialTheme.colorScheme.surface else Color.White
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
    modifier =
      modifier
        .clip(CircleShape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .background(bg)
        .heightIn(min = 30.dp)
        .padding(horizontal = 10.dp, vertical = 6.dp),
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = text,
        tint = tint,
        modifier = Modifier.size(13.dp),
      )
    }
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.Bold,
      color = if (isAccent) AccentIndigo else MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
    )
  }
}

@Composable
private fun KpiStrip(
  reportsCount: Int,
  completedTodayCount: Int,
  notesCount: Int,
) {
  val strings = LocalAppStrings.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
  ) {
    KpiCell(
      value = reportsCount,
      label = strings.reportsRegistered,
      icon = Icons.Default.Assessment,
      tint = AccentIndigo,
      modifier = Modifier.weight(1f),
    )
    KpiDivider()
    KpiCell(
      value = completedTodayCount,
      label = strings.completedToday,
      icon = Icons.Default.CheckCircle,
      tint = StatusOkGreen,
      modifier = Modifier.weight(1f),
    )
    KpiDivider()
    KpiCell(
      value = notesCount,
      label = strings.notesRegistered,
      icon = Icons.AutoMirrored.Filled.List,
      tint = AmberAccent,
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun KpiDivider() {
  val ext = LocalPilingColors.current
  Box(
    Modifier
      .padding(horizontal = 8.dp)
      .width(1.dp)
      .height(30.dp)
      .background(ext.lineBorder.copy(alpha = 0.8f))
  )
}

@Composable
private fun KpiCell(
  value: Int,
  label: String,
  icon: ImageVector,
  tint: Color,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  Column(modifier = modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
      Text(
        text = value.toString(),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        modifier = Modifier.weight(1f),
      )
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.size(28.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(tint.copy(alpha = if (ext.isDark) 0.20f else 0.12f)),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = tint,
          modifier = Modifier.size(15.dp),
        )
      }
    }
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      fontSize = 9.5.sp,
      fontWeight = FontWeight.Medium,
      color = ext.mutedText,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun ReadinessHeroCard(
  rows: List<RowMetricsSummary>,
  handoverPiles: Int,
  incompletePiles: Int,
  totalPiles: Int,
) {
  val strings = LocalAppStrings.current
  val handover = handoverPiles.coerceIn(0, totalPiles)
  val incomplete = incompletePiles.coerceIn(0, totalPiles - handover)
  val remaining = totalPiles - handover - incomplete
  val progress = handover.toFloat() / totalPiles.coerceAtLeast(1).toFloat()
  val pct = (progress * 100f).toInt()
  val rowRange =
    when {
      rows.isEmpty() -> ""
      rows.size == 1 -> "${strings.rowLabel} ${rows.first().row}"
      else -> "${strings.rowLabel} ${rows.first().row}–${rows.last().row}"
    }

  Box(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(24.dp))
        .background(Brush.linearGradient(listOf(NavyPanel, Color(0xFF161134))))
        .testTag("dashboard_ready_lines_card")
  ) {
    Canvas(modifier = Modifier.matchParentSize()) {
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(AccentIndigo.copy(alpha = 0.45f), AccentIndigo.copy(alpha = 0f)),
            center = Offset(size.width * 0.88f, size.height * 0.05f),
            radius = size.width * 0.75f,
          ),
        radius = size.width * 0.75f,
        center = Offset(size.width * 0.88f, size.height * 0.05f),
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(MintGreen.copy(alpha = 0.10f), MintGreen.copy(alpha = 0f)),
            center = Offset(size.width * 0.0f, size.height * 1.24f),
            radius = size.width * 0.62f,
          ),
        radius = size.width * 0.62f,
        center = Offset(size.width * 0.0f, size.height * 1.24f),
      )
    }

    Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = strings.handoverReadiness,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
          )
          Text(
            text = rowRange,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.55f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(32.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.10f)),
        ) {
          Icon(
            imageVector = Icons.Default.Assessment,
            contentDescription = strings.handoverReadiness,
            tint = MintGreen,
            modifier = Modifier.size(16.dp),
          )
        }
      }

      Spacer(Modifier.height(14.dp))

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        DonutRing(
          fraction = progress,
          color = MintGreen,
          trackColor = Color.White.copy(alpha = 0.12f),
          strokeWidth = 13.dp,
          brush = Brush.linearGradient(listOf(MintGreen, AccentIndigoSoft)),
          modifier = Modifier.size(124.dp),
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = "$pct%",
              style = MaterialTheme.typography.headlineMedium,
              fontWeight = FontWeight.ExtraBold,
              color = Color.White,
            )
            Text(
              text = strings.readySuffix,
              style = MaterialTheme.typography.labelSmall,
              fontSize = 9.5.sp,
              fontWeight = FontWeight.Bold,
              color = MintGreen,
            )
          }
        }

        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.Bottom) {
            Text(
              text = "$handover",
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.ExtraBold,
              color = Color.White,
            )
            Text(
              text = " ${strings.ofTotal} $totalPiles ${strings.pileUnit}",
              style = MaterialTheme.typography.labelSmall,
              color = Color.White.copy(alpha = 0.6f),
              modifier = Modifier.padding(bottom = 4.dp),
            )
          }
          Text(
            text = "${strings.remaining} $remaining ${strings.pileUnit}",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = Color.White.copy(alpha = 0.55f),
          )

          Spacer(Modifier.height(12.dp))

          SegmentedProgressBar(
            delivered = handover,
            incomplete = incomplete,
            remaining = remaining,
            total = totalPiles,
          )
        }
      }

      Spacer(Modifier.height(14.dp))

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        LegendDot(
          color = MintGreen,
          label = strings.delivered,
          modifier = Modifier.weight(1f).testTag("dashboard_handover_piles_card"),
        )
        LegendDot(
          color = AmberAccent,
          label = strings.incomplete,
          modifier = Modifier.weight(1f).testTag("dashboard_incomplete_piles_card"),
        )
        LegendDot(
          color = Color.White.copy(alpha = 0.35f),
          label = strings.remaining,
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun SegmentedProgressBar(
  delivered: Int,
  incomplete: Int,
  remaining: Int,
  total: Int,
) {
  val safeTotal = total.coerceAtLeast(1).toFloat()
  val deliveredWeight = delivered.toFloat() / safeTotal
  val incompleteWeight = incomplete.toFloat() / safeTotal
  val remainingWeight = remaining.toFloat() / safeTotal
  Row(
    horizontalArrangement = Arrangement.spacedBy(3.dp),
    modifier = Modifier.fillMaxWidth().height(8.dp),
  ) {
    if (deliveredWeight > 0f) {
      Box(
        Modifier
          .weight(deliveredWeight.coerceAtLeast(0.02f))
          .fillMaxSize()
          .clip(CircleShape)
          .background(MintGreen)
      )
    }
    if (incompleteWeight > 0f) {
      Box(
        Modifier
          .weight(incompleteWeight.coerceAtLeast(0.02f))
          .fillMaxSize()
          .clip(CircleShape)
          .background(AmberAccent)
      )
    }
    if (remainingWeight > 0f) {
      Box(
        Modifier
          .weight(remainingWeight.coerceAtLeast(0.02f))
          .fillMaxSize()
          .clip(CircleShape)
          .background(Color.White.copy(alpha = 0.16f))
      )
    }
  }
}

@Composable
private fun LegendDot(
  color: Color,
  label: String,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    modifier = modifier,
  ) {
    Box(Modifier.size(6.dp).clip(CircleShape).background(color))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      fontSize = 9.sp,
      fontWeight = FontWeight.Medium,
      color = Color.White.copy(alpha = 0.7f),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun RowsGaugeCard(
  rows: List<RowMetricsSummary>,
  activeRow: Int,
  perRowPiles: Int,
  onSelectRow: (Int) -> Unit,
) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current

  Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, ext.lineBorder.copy(alpha = 0.7f)),
    modifier = Modifier.fillMaxWidth().testTag("dashboard_rows_section"),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
      Text(
        text = strings.rowsProgress,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(Modifier.height(12.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        rows.forEach { summary ->
          RowGaugeCell(
            summary = summary,
            isActive = summary.row == activeRow,
            perRowPiles = perRowPiles,
            onClick = { onSelectRow(summary.row) },
            modifier = Modifier.weight(1f).testTag("dashboard_row_card_${summary.row}"),
          )
        }
      }
    }
  }
}

@Composable
private fun RowGaugeCell(
  summary: RowMetricsSummary,
  isActive: Boolean,
  perRowPiles: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  val accent =
    when (summary.row) {
      1 -> RowAccent1
      2 -> RowAccent2
      else -> RowAccent3
    }
  val delivered = summary.handoverPilesCount
  val progress =
    (delivered.toFloat() / perRowPiles.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
  val pct = (progress * 100f).toInt()
  val ringColor = if (isActive) AccentIndigo else accent

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(18.dp),
    color =
      if (isActive) {
        if (ext.isDark) CenterTintDark else CenterTintLight
      } else {
        MaterialTheme.colorScheme.background
      },
    border =
      BorderStroke(
        width = if (isActive) 1.4.dp else 1.dp,
        color = if (isActive) AccentIndigo.copy(alpha = 0.45f) else ext.lineBorder.copy(alpha = 0.6f),
      ),
    modifier = modifier,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 6.dp),
    ) {
      DonutRing(
        fraction = progress,
        color = ringColor,
        trackColor = ringColor.copy(alpha = if (ext.isDark) 0.16f else 0.12f),
        strokeWidth = 7.dp,
        modifier = Modifier.size(66.dp),
      ) {
        Text(
          text = "$pct%",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.ExtraBold,
          color = ringColor,
        )
      }
      Spacer(Modifier.height(8.dp))
      Text(
        text = "${strings.rowLabel} ${summary.row}",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )
      Text(
        text = "$delivered/$perRowPiles",
        style = MaterialTheme.typography.labelSmall,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Medium,
        color = ext.mutedText,
        maxLines = 1,
      )
    }
  }
}

private data class NoteStat(
  val label: String,
  val count: Int,
  val color: Color,
  val tag: String,
  val onClick: () -> Unit,
)

@Composable
private fun NotesRingCard(
  noteTypeTitles: Map<String, String>,
  customCommentTypes: List<CustomCommentType>,
  countsByType: Map<NoteType, Int>,
  customCounts: Map<String, Int>,
  notesTotal: Int,
  onFilterCommentClick: (NoteType) -> Unit,
  onFilterCustomCommentClick: (String) -> Unit,
  onOpenAddCustomComment: () -> Unit,
  onOpenCommentsManager: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  var showMenu by remember { mutableStateOf(false) }

  val stats = buildList {
    NoteType.selectable.forEach { type ->
      add(
        NoteStat(
          label = type.displayName(noteTypeTitles, strings.language),
          count = countsByType[type] ?: 0,
          color = type.color,
          tag = "comment_card_${type.key}",
          onClick = { onFilterCommentClick(type) },
        )
      )
    }
    customCommentTypes.forEach { ct ->
      add(
        NoteStat(
          label = ct.name,
          count = customCounts[ct.id] ?: 0,
          color = PilingMath.parseComposeColor(ct.colorHex, Color(0xFF0EA5E9)),
          tag = "comment_card_custom_${ct.id}",
          onClick = { onFilterCustomCommentClick(ct.id) },
        )
      )
    }
  }
  val activeTypes = stats.count { it.count > 0 }
  val subtitle =
    when {
      notesTotal <= 0 -> strings.noNotesYet
      stats.isNotEmpty() ->
        "$activeTypes ${strings.ofTotal} ${stats.size} ${strings.typesLogged}"
      else -> ""
    }

  Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, ext.lineBorder.copy(alpha = 0.7f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = strings.notesDistribution,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = ext.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Box {
          IconButton(
            onClick = { showMenu = true },
            modifier = Modifier.size(36.dp).clip(CircleShape),
          ) {
            Icon(
              imageVector = Icons.Default.MoreVert,
              contentDescription = strings["Notes options"],
              tint = ext.mutedText,
              modifier = Modifier.size(20.dp),
            )
          }
          DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(
              text = { Text(strings.addNoteType, style = MaterialTheme.typography.labelLarge) },
              leadingIcon = {
                Icon(Icons.Default.Add, contentDescription = null, tint = AccentIndigo)
              },
              onClick = {
                showMenu = false
                onOpenAddCustomComment()
              },
              modifier = Modifier.testTag("dashboard_add_custom_comment_button"),
            )
            DropdownMenuItem(
              text = { Text(strings.renameNotes, style = MaterialTheme.typography.labelLarge) },
              leadingIcon = {
                Icon(Icons.Default.Edit, contentDescription = null, tint = ext.mutedText)
              },
              onClick = {
                showMenu = false
                onOpenCommentsManager()
              },
              modifier = Modifier.testTag("dashboard_manage_comments_button"),
            )
          }
        }
      }

      Spacer(Modifier.height(8.dp))

      stats.chunked(3).forEachIndexed { index, rowStats ->
        if (index > 0) Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
          rowStats.forEach { stat ->
            NoteRingCell(stat = stat, total = notesTotal, modifier = Modifier.weight(1f))
          }
          repeat(3 - rowStats.size) { Spacer(Modifier.weight(1f)) }
        }
      }
    }
  }
}

@Composable
private fun NoteRingCell(
  stat: NoteStat,
  total: Int,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  val share = if (total > 0) stat.count.toFloat() / total.toFloat() else 0f
  val hasData = stat.count > 0

  Surface(
    onClick = stat.onClick,
    shape = RoundedCornerShape(16.dp),
    color =
      if (hasData) stat.color.copy(alpha = if (ext.isDark) 0.10f else 0.06f)
      else Color.Transparent,
    modifier = modifier.testTag(stat.tag),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp),
    ) {
      DonutRing(
        fraction = share,
        color = stat.color,
        trackColor =
          if (hasData) stat.color.copy(alpha = 0.16f) else ext.lineBorder.copy(alpha = 0.7f),
        strokeWidth = 5.dp,
        modifier = Modifier.size(52.dp),
      ) {
        Text(
          text = stat.count.toString(),
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.ExtraBold,
          color = if (hasData) stat.color else ext.mutedText,
        )
      }
      Spacer(Modifier.height(6.dp))
      Text(
        text = stat.label,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        color = if (hasData) MaterialTheme.colorScheme.onSurface else ext.mutedText,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun DonutRing(
  fraction: Float,
  color: Color,
  trackColor: Color,
  strokeWidth: Dp,
  modifier: Modifier = Modifier,
  brush: Brush? = null,
  center: @Composable () -> Unit = {},
) {
  val animated by
    animateFloatAsState(
      targetValue = fraction.coerceIn(0f, 1f),
      animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
      label = "donutSweep",
    )
  Box(modifier = modifier, contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val stroke = strokeWidth.toPx()
      val inset = stroke / 2f
      val arcSize = Size(size.width - stroke, size.height - stroke)
      val topLeft = Offset(inset, inset)
      drawArc(
        color = trackColor,
        startAngle = 0f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = stroke),
      )
      if (animated > 0.001f) {
        if (brush != null) {
          drawArc(
            brush = brush,
            startAngle = -90f,
            sweepAngle = 360f * animated,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
          )
        } else {
          drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * animated,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
          )
        }
      }
    }
    center()
  }
}
