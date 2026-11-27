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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.BlockDashboardMetrics
import com.example.domain.model.CustomCommentType
import com.example.domain.model.NoteType
import com.example.domain.model.PilingConstants
import com.example.domain.model.PilingMath
import com.example.domain.model.ReportAppearanceConfig
import com.example.domain.model.RowMetricsSummary
import com.example.ui.theme.DeepSlate
import com.example.ui.theme.DthOrange
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.AccentTealDark
import com.example.ui.theme.StatusOkGreen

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
  totalReportsCount: Int,
  completedProjectsTodayCount: Int,
  savedFilesCount: Int,
  onSelectBlock: (String) -> Unit,
  onSelectRow: (Int) -> Unit = {},
  onSelectLinePrefix: (String) -> Unit = {},
  onOpenSiteDirections: () -> Unit = {},
  onFilterCommentClick: (NoteType) -> Unit,
  onFilterCustomCommentClick: (String) -> Unit = {},
  onOpenAddCustomComment: () -> Unit = {},
  onOpenCommentsManager: () -> Unit = {},
  onOpenMenu: () -> Unit,
  modifier: Modifier = Modifier,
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

  Column(modifier = modifier.fillMaxSize()) {
    // Clean single-row Header
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shadowElevation = 2.dp,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
          Modifier.fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
      ) {
        BrandEmblem(modifier = Modifier.size(36.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = appearance.dashboardTitle.ifBlank { strings.dashboardTitle },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = headerTitleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${appearance.reportTitle.ifBlank { "Mechanical pilling self 4" }} · $activeBlock · $linePrefix",
            style = MaterialTheme.typography.labelSmall,
            color = ext.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        LinePrefixPillButton(
          linePrefix = linePrefix,
          onClick = { showLinePrefixPicker = true },
          modifier = Modifier.testTag("dashboard_line_prefix_button"),
        )

        Surface(
          onClick = { showBlockPicker = true },
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.background,
          border = BorderStroke(1.dp, ext.lineBorder),
          modifier = Modifier.heightIn(min = 48.dp).testTag("dashboard_block_selector"),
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
                .testTag("dashboard_menu_button"),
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
    }

    // Executive Scrollable Dashboard Content (No duplicated shortcuts)
    Column(
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier =
        Modifier.weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 12.dp, vertical = 12.dp)
          .testTag("dashboard_screen"),
    ) {
      // 1. Hero Executive Card: Ready Rows (Handover + Distance) + Room Reports/Projects KPIs
      ExecutiveReadinessHeroCard(
        activeBlock = activeBlock,
        activeRow = activeRow,
        linePrefix = linePrefix,
        metrics = metrics,
        totalReportsCount = totalReportsCount,
        completedProjectsTodayCount = completedProjectsTodayCount,
      )

      // Separated ROW Cards Section (Row 1 / Row 2 / Row 3)
      DashboardRowsSection(
        activeBlock = activeBlock,
        activeRow = activeRow,
        linePrefix = linePrefix,
        metrics = metrics,
        onSelectRow = onSelectRow,
      )

      HorizontalDivider(
        color = ext.lineBorder.copy(alpha = 0.7f),
        thickness = 1.dp,
        modifier = Modifier.padding(vertical = 2.dp),
      )

      // 3. Individual Comment Cards (2-Column Grid for 8 NoteTypes + Custom Comments)
      Column(modifier = Modifier.fillMaxWidth()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp, start = 2.dp, end = 2.dp),
        ) {
          Text(
            text = strings.notesTitle,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              onClick = onOpenCommentsManager,
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, ext.lineBorder),
              modifier = Modifier.heightIn(min = 36.dp).testTag("dashboard_manage_comments_button"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.Edit,
                  contentDescription = "تعديل أسماء الكومنتات",
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                  text = "تعديل الأسماء",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
            Surface(
              onClick = onOpenAddCustomComment,
              shape = CircleShape,
              color = AccentTeal.copy(alpha = if (ext.isDark) 0.18f else 0.14f),
              border = BorderStroke(1.dp, AccentTeal.copy(alpha = 0.6f)),
              modifier = Modifier.heightIn(min = 36.dp).testTag("dashboard_add_custom_comment_button"),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.Add,
                  contentDescription = "إضافة كومنت جديد",
                  tint = if (ext.isDark) AccentTeal else AccentTealDark,
                  modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                  text = "كومنت جديد",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = if (ext.isDark) AccentTeal else DeepSlate,
                )
              }
            }
          }
        }

        val rows = NoteType.selectable.chunked(2)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          rows.forEach { pair ->
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              pair.forEach { type ->
                val count = metrics.countsByType[type] ?: 0
                val displayName = type.displayName(noteTypeTitles)
                CommentStatCard(
                  primaryTitle = displayName,
                  secondaryTitle =
                    if (displayName != type.arabicName) type.arabicName else type.englishName,
                  accentColor = type.color,
                  count = count,
                  onClick = { onFilterCommentClick(type) },
                  modifier = Modifier.weight(1f).testTag("comment_card_${type.key}"),
                )
              }
            }
          }

          if (customCommentTypes.isNotEmpty()) {
            customCommentTypes.chunked(2).forEach { pair ->
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                pair.forEach { ct ->
                  val count = metrics.customCounts[ct.id] ?: 0
                  val color = PilingMath.parseComposeColor(ct.colorHex, Color(0xFF0EA5E9))
                  CommentStatCard(
                    primaryTitle = ct.name,
                    secondaryTitle = "كومنت مخصص · ${ct.symbol}",
                    accentColor = color,
                    count = count,
                    onClick = { onFilterCustomCommentClick(ct.id) },
                    modifier = Modifier.weight(1f).testTag("comment_card_custom_${ct.id}"),
                  )
                }
                if (pair.size == 1) {
                  Spacer(Modifier.weight(1f))
                }
              }
            }
          }
        }
      }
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
private fun ExecutiveReadinessHeroCard(
  activeBlock: String,
  activeRow: Int,
  linePrefix: String,
  metrics: BlockDashboardMetrics,
  totalReportsCount: Int,
  completedProjectsTodayCount: Int,
) {
  val strings = LocalAppStrings.current
  val totalPiles = PilingConstants.TOTAL_PILES_PER_BLOCK
  val progress =
    (metrics.handoverPilesCount.toFloat() / totalPiles.toFloat()).coerceIn(0f, 1f)
  val pct = (progress * 100f).toInt()

  val heroBrush =
    Brush.linearGradient(colors = listOf(DeepSlate, Color(0xFF172F3B), Color(0xFF1E3C4B)))

  Box(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(heroBrush)
        .border(1.dp, AccentTeal.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
        .testTag("dashboard_ready_lines_card")
  ) {
    // Subtle decorative engineering grid watermark
    Canvas(modifier = Modifier.matchParentSize()) {
      val step = 16.dp.toPx()
      val baseX = 18.dp.toPx()
      val baseY = 18.dp.toPx()
      for (r in 0 until 3) {
        for (c in 0 until 4) {
          drawCircle(
            color = AccentTeal.copy(alpha = 0.08f),
            radius = 2.5.dp.toPx(),
            center = Offset(baseX + c * step, baseY + r * step),
          )
        }
      }
    }

    Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        // Readiness Ring
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(86.dp)) {
          Canvas(modifier = Modifier.size(86.dp)) {
            val strokePx = 8.dp.toPx()
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)
            drawArc(
              color = Color.White.copy(alpha = 0.14f),
              startAngle = 0f,
              sweepAngle = 360f,
              useCenter = false,
              topLeft = topLeft,
              size = arcSize,
              style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            if (progress > 0f) {
              drawArc(
                color = Color(0xFF4ADE80),
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
              )
            }
          }
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = "${metrics.handoverPilesCount}",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.ExtraBold,
              color = Color.White,
            )
            Text(
              text = "$pct%",
              style = MaterialTheme.typography.labelSmall,
              fontSize = 10.sp,
              color = Color(0xFF4ADE80),
              fontWeight = FontWeight.Bold,
            )
          }
        }

        Column(modifier = Modifier.weight(1f)) {
          Surface(
            shape = CircleShape,
            color = AccentTeal.copy(alpha = 0.18f),
            border = BorderStroke(1.dp, AccentTeal.copy(alpha = 0.45f)),
          ) {
            Text(
              text = "$activeBlock · Row $activeRow · ${linePrefix}1–${linePrefix}${PilingConstants.LINES}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = AccentTeal,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            )
          }
          Spacer(Modifier.height(6.dp))
          Text(
            text = strings.heroReadyTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
          )
          Text(
            text = "${metrics.handoverPilesCount} ${strings.ofTotal} $totalPiles ${strings.pileUnit} · $pct%",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF4ADE80),
          )
        }
      }

      Spacer(Modifier.height(12.dp))

      // Room Global KPIs: Total Reports & Completed Projects Today
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        HeroRoomStatTile(
          label = "إجمالي التقارير المسجلة",
          value = totalReportsCount,
          icon = Icons.Default.Assessment,
          tint = AccentTeal,
          modifier = Modifier.weight(1f).testTag("hero_total_reports"),
        )
        HeroRoomStatTile(
          label = "المشاريع المكتملة اليوم",
          value = completedProjectsTodayCount,
          icon = Icons.Default.CheckCircle,
          tint = Color(0xFF4ADE80),
          modifier = Modifier.weight(1f).testTag("hero_completed_today"),
        )
      }
    }
  }
}

@Composable
private fun HeroRoomStatTile(
  label: String,
  value: Int,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  tint: Color,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier =
      modifier
        .clip(RoundedCornerShape(12.dp))
        .background(Color.White.copy(alpha = 0.07f))
        .border(1.dp, tint.copy(alpha = 0.30f), RoundedCornerShape(12.dp))
        .padding(horizontal = 10.dp, vertical = 8.dp),
  ) {
    Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = value.toString(),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
        color = Color.White,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 9.5.sp,
        color = Color.White.copy(alpha = 0.75f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun PileStatusCard(
  title: String,
  count: Int,
  subtitle: String,
  accentColor: Color,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  onClick: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  Surface(
    onClick = { onClick?.invoke() },
    enabled = onClick != null,
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.38f)),
    modifier = modifier.heightIn(min = 98.dp),
  ) {
    Column(
      verticalArrangement = Arrangement.SpaceBetween,
      modifier =
        Modifier.fillMaxWidth()
          .background(accentColor.copy(alpha = if (ext.isDark) 0.10f else 0.06f))
          .padding(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = count.toString(),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.ExtraBold,
          color = accentColor,
        )
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(30.dp)
              .clip(RoundedCornerShape(9.dp))
              .background(accentColor.copy(alpha = 0.16f)),
        ) {
          Icon(
            imageVector = icon,
            contentDescription = title,
            tint = accentColor,
            modifier = Modifier.size(18.dp),
          )
        }
      }
      Spacer(Modifier.height(6.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 10.sp,
        color = ext.mutedText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun CommentStatCard(
  primaryTitle: String,
  secondaryTitle: String,
  accentColor: Color,
  count: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  val hasData = count > 0
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        width = if (hasData) 1.5.dp else 1.dp,
        color = if (hasData) accentColor.copy(alpha = 0.55f) else ext.lineBorder,
      ),
    modifier = modifier.heightIn(min = 68.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      Box(
        modifier =
          Modifier.width(4.dp)
            .height(34.dp)
            .clip(CircleShape)
            .background(if (hasData) accentColor else accentColor.copy(alpha = 0.35f))
      )
      Spacer(Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = primaryTitle,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = secondaryTitle,
          style = MaterialTheme.typography.labelSmall,
          fontSize = 10.sp,
          color = ext.mutedText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Box(
        contentAlignment = Alignment.Center,
        modifier =
          Modifier.clip(RoundedCornerShape(10.dp))
            .background(
              if (hasData) accentColor.copy(alpha = if (ext.isDark) 0.24f else 0.14f)
              else MaterialTheme.colorScheme.background
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
      ) {
        Text(
          text = count.toString(),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.ExtraBold,
          color =
            if (hasData) {
              if (ext.isDark) Color.White else accentColor
            } else ext.mutedText,
        )
      }
    }
  }
}

@Composable
private fun DashboardRowsSection(
  activeBlock: String,
  activeRow: Int,
  linePrefix: String,
  metrics: BlockDashboardMetrics,
  onSelectRow: (Int) -> Unit,
) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  val rowSummaries =
    if (metrics.rowSummaries.isNotEmpty()) metrics.rowSummaries
    else (1..PilingConstants.ROWS).map { RowMetricsSummary(row = it) }

  Column(
    verticalArrangement = Arrangement.spacedBy(10.dp),
    modifier = Modifier.fillMaxWidth().testTag("dashboard_rows_section"),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
    ) {
      Text(
        text = "${strings.rowsProgress} · $activeBlock",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.ExtraBold,
      )
    }

    rowSummaries.forEach { summary ->
      val accent =
        when (summary.row) {
          1 -> Color(0xFF0284C7)
          2 -> Color(0xFF0E8F8A)
          else -> Color(0xFF6366F1)
        }
      SeparatedRowCard(
        summary = summary,
        isActive = summary.row == activeRow,
        linePrefix = linePrefix,
        accent = accent,
        onClick = { onSelectRow(summary.row) },
      )
    }
  }
}

@Composable
private fun SeparatedRowCard(
  summary: RowMetricsSummary,
  isActive: Boolean,
  linePrefix: String,
  accent: Color,
  onClick: () -> Unit,
) {
  val ext = LocalPilingColors.current
  val strings = LocalAppStrings.current
  val totalPiles = PilingConstants.TOTAL_PILES_PER_ROW
  val progress =
    (summary.handoverPilesCount.toFloat() / totalPiles.toFloat()).coerceIn(0f, 1f)
  val pct = (progress * 100f).toInt()

  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        width = if (isActive) 1.8.dp else 1.dp,
        color = if (isActive) accent else ext.lineBorder,
      ),
    shadowElevation = if (isActive) 3.dp else 1.dp,
    modifier = Modifier.fillMaxWidth().testTag("dashboard_row_card_${summary.row}"),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .background(
            if (isActive) accent.copy(alpha = if (ext.isDark) 0.11f else 0.05f)
            else Color.Transparent
          )
          .padding(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.size(width = 56.dp, height = 36.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(accent),
        ) {
          Text(
            text = "ROW ${summary.row}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
          )
        }

        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "الصف الرئيسي ${summary.row}",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.ExtraBold,
            )
            if (isActive) {
              Box(
                contentAlignment = Alignment.Center,
                modifier =
                  Modifier.clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
                    .padding(horizontal = 7.dp, vertical = 1.dp),
              ) {
                Text(
                  text = "نشط",
                  fontSize = 9.5.sp,
                  fontWeight = FontWeight.ExtraBold,
                  color = accent,
                )
              }
            }
          }
          Text(
            text = "${linePrefix}1–${linePrefix}${PilingConstants.LINES}",
            style = MaterialTheme.typography.labelSmall,
            color = ext.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = "${summary.handoverPilesCount}/$totalPiles",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = if (summary.handoverPilesCount > 0) StatusOkGreen else accent,
          )
          Text(
            text = "$pct% ${strings.readySuffix}",
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            color = ext.mutedText,
          )
        }
      }

      Spacer(Modifier.height(8.dp))

      // Progress track
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(5.dp)
            .clip(CircleShape)
            .background(ext.lineBorder.copy(alpha = 0.55f)),
      ) {
        if (progress > 0f) {
          Box(
            modifier =
              Modifier.fillMaxWidth(progress)
                .height(5.dp)
                .clip(CircleShape)
                .background(if (summary.handoverPilesCount == totalPiles) StatusOkGreen else accent),
          )
        }
      }

      Spacer(Modifier.height(8.dp))

      // Separated per-ROW compact metric chips
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        RowMiniMetricChip(
          label = "ملاحظات",
          value = "${summary.commentedPilesCount}",
          color = accent,
          modifier = Modifier.weight(1f),
        )
        RowMiniMetricChip(
          label = "تسليم",
          value = "${summary.handoverPilesCount}",
          color = StatusOkGreen,
          modifier = Modifier.weight(1f),
        )
        RowMiniMetricChip(
          label = "ناقص",
          value = "${summary.incompletePilesCount}",
          color = DthOrange,
          modifier = Modifier.weight(1f),
        )
        RowMiniMetricChip(
          label = "مسافات",
          value = "${summary.recordedDistancesCount}",
          color = Color(0xFF0E8F8A),
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun RowMiniMetricChip(
  label: String,
  value: String,
  color: Color,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier =
      modifier
        .clip(RoundedCornerShape(9.dp))
        .background(MaterialTheme.colorScheme.background)
        .border(0.8.dp, ext.lineBorder, RoundedCornerShape(9.dp))
        .padding(horizontal = 4.dp, vertical = 5.dp),
  ) {
    Text(
      text = value,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.ExtraBold,
      color = if (value != "0") color else ext.mutedText,
    )
    Text(
      text = label,
      fontSize = 9.5.sp,
      color = ext.mutedText,
      maxLines = 1,
    )
  }
}
