package com.example.workforce.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.workforce.data.AttendanceStatus
import com.example.workforce.data.EmployeeEntity
import com.example.workforce.data.JobTitle
import com.example.workforce.data.MainGroupEntity
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.AppStrings
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.StatusBadRed
import com.example.ui.theme.StatusOkGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun CrewLoading(modifier: Modifier = Modifier) {
  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    CircularProgressIndicator(color = AccentIndigo, strokeWidth = 2.5.dp)
  }
}

@Composable
internal fun CrewBusyOverlay(message: String, modifier: Modifier = Modifier) {
  Box(
    modifier = modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)),
    contentAlignment = Alignment.Center,
  ) {
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
      ) {
        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
        Text(text = message, style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}

@Composable
internal fun CrewSectionTitle(
  title: String,
  subtitle: String? = null,
  trailing: (@Composable () -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = modifier.fillMaxWidth().padding(bottom = 10.dp),
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      if (subtitle != null) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = LocalPilingColors.current.mutedText,
        )
      }
    }
    trailing?.invoke()
  }
}

@Composable
internal fun CrewBadge(
  text: String,
  tone: CrewBadgeTone = CrewBadgeTone.NEUTRAL,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  val background =
    when (tone) {
      CrewBadgeTone.GREEN -> if (ext.isDark) Color(0xFF173D2B) else Color(0xFFE6F6EC)
      CrewBadgeTone.RED -> if (ext.isDark) Color(0xFF46222B) else Color(0xFFFDECEC)
      CrewBadgeTone.AMBER -> if (ext.isDark) Color(0xFF46391F) else Color(0xFFFFF4E0)
      CrewBadgeTone.INDIGO ->
        if (ext.isDark) MaterialTheme.colorScheme.primaryContainer else Color(0xFFEFEBFF)
      CrewBadgeTone.NEUTRAL -> MaterialTheme.colorScheme.surfaceVariant
    }
  val foreground =
    when (tone) {
      CrewBadgeTone.GREEN -> StatusOkGreen
      CrewBadgeTone.RED -> StatusBadRed
      CrewBadgeTone.AMBER -> Color(0xFFB57109)
      CrewBadgeTone.INDIGO -> AccentIndigo
      CrewBadgeTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }
  Surface(
    shape = CircleShape,
    color = background,
    modifier = modifier,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      fontWeight = FontWeight.Bold,
      color = foreground,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
    )
  }
}

enum class CrewBadgeTone { GREEN, RED, AMBER, INDIGO, NEUTRAL }

@Composable
internal fun CrewInfoBanner(
  title: String,
  body: String,
  tone: CrewBadgeTone = CrewBadgeTone.INDIGO,
  icon: ImageVector? = null,
  modifier: Modifier = Modifier,
) {
  val ext = LocalPilingColors.current
  val accent =
    when (tone) {
      CrewBadgeTone.GREEN -> StatusOkGreen
      CrewBadgeTone.RED -> StatusBadRed
      CrewBadgeTone.AMBER -> Color(0xFFB57109)
      CrewBadgeTone.INDIGO -> AccentIndigo
      CrewBadgeTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = accent.copy(alpha = if (ext.isDark) 0.16f else 0.07f),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
    modifier = modifier.fillMaxWidth().padding(bottom = 12.dp),
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.padding(top = 1.dp).size(18.dp),
        )
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.ExtraBold,
          color = accent,
        )
        Text(
          text = body,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

@Composable
internal fun CrewTableHeader(cells: List<Pair<String, Dp>>) {
  val ext = LocalPilingColors.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier.fillMaxWidth().height(38.dp).background(MaterialTheme.colorScheme.primary),
  ) {
    cells.forEachIndexed { index, (label, width) ->
      Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier.width(width).fillMaxHeight().padding(horizontal = 8.dp),
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (index < cells.lastIndex) {
        Box(
          modifier =
            Modifier.width(1.dp).fillMaxHeight().background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f))
        )
      }
    }
    if (cells.isEmpty()) {
      Box(modifier = Modifier.fillMaxWidth().background(ext.lineBorder))
    }
  }
}

@Composable
internal fun CrewRowBackground(index: Int, modifier: Modifier = Modifier): Modifier {
  val ext = LocalPilingColors.current
  val color =
    if (index % 2 == 1) {
      MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (ext.isDark) 0.45f else 0.38f)
    } else {
      MaterialTheme.colorScheme.surface
    }
  return modifier.fillMaxWidth().background(color)
}

@Composable
internal fun CrewEmpty(
  title: String,
  body: String,
  icon: ImageVector? = null,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, LocalPilingColors.current.lineBorder),
    modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = LocalPilingColors.current.mutedText,
          modifier = Modifier.size(28.dp),
        )
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = body,
        style = MaterialTheme.typography.bodySmall,
        color = LocalPilingColors.current.mutedText,
      )
    }
  }
}

@Composable
internal fun CrewFilterChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    label = {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      )
    },
    shape = CircleShape,
    modifier = modifier.heightIn(min = 36.dp),
  )
}

@Composable
internal fun attendanceBadge(status: AttendanceStatus?, strings: AppStrings, modifier: Modifier = Modifier) {
  when (status) {
    AttendanceStatus.PRESENT -> CrewBadge(strings["Present"], CrewBadgeTone.GREEN, modifier)
    AttendanceStatus.NOT_ATTENDING -> CrewBadge(strings["Not attending"], CrewBadgeTone.RED, modifier)
    null -> CrewBadge(strings["Not recorded"], CrewBadgeTone.AMBER, modifier)
  }
}

@Composable
internal fun jobLabel(job: JobTitle, strings: AppStrings): String =
  when (job) {
    JobTitle.ENGINEER -> strings["Engineer"]
    JobTitle.SUPERVISOR -> strings["Supervisor"]
    JobTitle.WORKER -> strings["Worker"]
    JobTitle.TECHNICIAN -> strings["Technician"]
  }

internal fun employeeGroupName(
  employee: EmployeeEntity,
  employees: List<EmployeeEntity>,
  groups: List<MainGroupEntity>,
): String? =
  when (employee.jobTitle) {
    JobTitle.ENGINEER -> groups.firstOrNull { it.id == employee.mainGroupId }?.name
    JobTitle.WORKER,
    JobTitle.TECHNICIAN ->
      groups.firstOrNull { it.supervisorId == employee.supervisorId }?.name
    JobTitle.SUPERVISOR -> groups.firstOrNull { it.supervisorId == employee.id }?.name
  }

internal fun employeeSupervisorName(
  employee: EmployeeEntity,
  employees: List<EmployeeEntity>,
): String? =
  employee.supervisorId?.let { id -> employees.firstOrNull { it.id == id }?.name }

internal fun formatAuditTime(millis: Long): String =
  SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(millis))