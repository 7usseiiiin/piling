package com.example.workforce.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.UserRole
import com.example.workforce.data.AttendanceStatus
import com.example.workforce.data.MainGroupEntity
import com.example.workforce.domain.WorkDate
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors
import com.example.ui.theme.StatusOkGreen
import kotlinx.coroutines.flow.StateFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WorkforceDailyScreen(
  state: WorkforceUiState,
  onRecordAttendance: (MainGroupEntity) -> Unit,
  onOpenGroup: (MainGroupEntity) -> Unit,
  onExportGroup: (MainGroupEntity, CrewExportKind, Boolean) -> Unit,
  onShiftDate: (Int) -> Unit,
  onPickDate: (String) -> Unit,
  onToday: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  var showDatePicker by remember { mutableStateOf(false) }
  var exportGroupId by remember { mutableStateOf<Long?>(null) }
  val groups = state.scopedGroups
  val present = groups.count { state.attendanceByGroup[it.id]?.status == AttendanceStatus.PRESENT }
  val distributed = groups.count { state.subsFor(it.id).isNotEmpty() }

  Column(modifier = modifier.fillMaxSize()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        IconButton(onClick = { onShiftDate(-1) }, modifier = Modifier.size(42.dp)) {
          Icon(Icons.Default.ChevronRight, contentDescription = strings["Previous day"], tint = ext.mutedText)
        }
        Surface(
          onClick = { showDatePicker = true },
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, ext.lineBorder),
          modifier = Modifier.weight(1f).heightIn(min = 44.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
          ) {
            Icon(Icons.Default.DateRange, contentDescription = null, tint = AccentIndigo, modifier = Modifier.size(18.dp))
            Text(
              text = WorkDate.display(state.date, strings.language),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
          }
        }
        IconButton(onClick = { onShiftDate(1) }, modifier = Modifier.size(42.dp)) {
          Icon(Icons.Default.ChevronLeft, contentDescription = strings["Tomorrow"], tint = ext.mutedText)
        }
      }
      if (!WorkDate.isToday(state.date)) {
        TextButton(onClick = onToday, modifier = Modifier.align(Alignment.End)) {
          Icon(Icons.Default.Today, contentDescription = null, modifier = Modifier.size(16.dp))
          Text(strings["Today"])
        }
      }
      if (state.role == UserRole.SUPERVISOR && state.supervisorId == null) {
        CrewInfoBanner(
          title = strings["Account not linked to a supervisor"],
          body = strings["Ask an engineer to link your login name to a supervisor employee."],
          tone = CrewBadgeTone.AMBER,
        )
      } else if (state.role == UserRole.SUPERVISOR) {
        CrewInfoBanner(
          title = strings["Supervisor scope"],
          body = strings["You are viewing only your group"],
          tone = CrewBadgeTone.INDIGO,
        )
      }
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        DayStat(strings["Groups"], groups.size.toString(), Modifier.weight(1f))
        DayStat(strings["Present"], present.toString(), Modifier.weight(1f), color = StatusOkGreen)
        DayStat(strings["Distribution"], distributed.toString(), Modifier.weight(1f), color = AccentIndigo)
      }
    }

    if (groups.isEmpty()) {
      CrewEmpty(
        title = strings["No groups for this day"],
        body = if (state.isAdmin) strings["Add a group from the Groups tab to begin."] else strings["No groups yet"],
        icon = Icons.Default.Groups,
        modifier = Modifier.padding(horizontal = 14.dp),
      )
    } else {
      val columns =
        listOf(
          strings["Group"] to 132.dp,
          strings["Supervisor"] to 124.dp,
          strings["Attendance"] to 96.dp,
          strings["Count"] to 58.dp,
          strings["Tasks"] to 58.dp,
          strings["Actions"] to 172.dp,
        )
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.lineBorder),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
      ) {
        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
          Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            CrewTableHeader(columns)
            groups.forEachIndexed { index, group ->
              DailyGroupRow(
                index = index,
                state = state,
                group = group,
                onRecordAttendance = onRecordAttendance,
                onOpenGroup = onOpenGroup,
                onExportGroup = onExportGroup,
                exportMenuOpen = exportGroupId == group.id,
                onExportMenuChange = { exportGroupId = if (it) group.id else null },
              )
            }
          }
        }
      }
    }
  }

  if (showDatePicker) {
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = WorkDate.toPickerMillis(state.date))
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            pickerState.selectedDateMillis?.let { onPickDate(WorkDate.fromPickerMillis(it)) }
            showDatePicker = false
          },
        ) {
          Text(strings["Save"])
        }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) { Text(strings["Cancel"]) }
      },
    ) {
      DatePicker(state = pickerState)
    }
  }
}

@Composable
private fun DayStat(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
  color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
  val ext = LocalPilingColors.current
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, ext.lineBorder),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
      Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
      Text(label, style = MaterialTheme.typography.labelSmall, color = ext.mutedText, maxLines = 1)
    }
  }
}

@Composable
private fun DailyGroupRow(
  index: Int,
  state: WorkforceUiState,
  group: MainGroupEntity,
  onRecordAttendance: (MainGroupEntity) -> Unit,
  onOpenGroup: (MainGroupEntity) -> Unit,
  onExportGroup: (MainGroupEntity, CrewExportKind, Boolean) -> Unit,
  exportMenuOpen: Boolean,
  onExportMenuChange: (Boolean) -> Unit,
) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  val attendance = state.attendanceByGroup[group.id]
  val supervisor = state.supervisorOf(group)
  val subs = state.subsFor(group.id)
  val canManage = state.canManage(group)
  val widths = listOf(132.dp, 124.dp, 96.dp, 58.dp, 58.dp, 172.dp)

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = CrewRowBackground(index).heightIn(min = 62.dp),
  ) {
    TableCell(widths[0]) {
      Text(
        text = group.name,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clickable { onOpenGroup(group) },
      )
    }
    TableCell(widths[1]) {
      Text(
        text = supervisor?.name ?: "—",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
    TableCell(widths[2]) { attendanceBadge(attendance?.status, strings) }
    TableCell(widths[3]) {
      Text(
        text = attendance?.presentCount?.toString() ?: "—",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
      )
    }
    TableCell(widths[4]) {
      Text(
        text = subs.size.toString(),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = if (subs.isEmpty()) ext.mutedText else AccentIndigo,
      )
    }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.width(widths[5]).heightIn(min = 62.dp).padding(horizontal = 4.dp),
    ) {
      IconButton(onClick = { onRecordAttendance(group) }, enabled = canManage, modifier = Modifier.size(40.dp)) {
        Icon(
          Icons.Default.EditCalendar,
          contentDescription = strings["Record attendance"],
          tint = if (canManage) AccentIndigo else ext.mutedText,
          modifier = Modifier.size(19.dp),
        )
      }
      IconButton(onClick = { onOpenGroup(group) }, modifier = Modifier.size(40.dp)) {
        Icon(
          Icons.Default.AccountTree,
          contentDescription = strings["Open distribution"],
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(19.dp),
        )
      }
      Box {
        IconButton(onClick = { onExportMenuChange(true) }, modifier = Modifier.size(40.dp)) {
          Icon(Icons.Default.MoreVert, contentDescription = strings["Export"], tint = ext.mutedText, modifier = Modifier.size(19.dp))
        }
        DropdownMenu(expanded = exportMenuOpen, onDismissRequest = { onExportMenuChange(false) }) {
          DropdownMenuItem(
            text = { Text(strings["Export PDF"]) },
            leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = AccentIndigo) },
            onClick = {
              onExportMenuChange(false)
              onExportGroup(group, CrewExportKind.GROUP_PDF, false)
            },
          )
          DropdownMenuItem(
            text = { Text(strings["Export image"]) },
            leadingIcon = { Icon(Icons.Default.Image, contentDescription = null, tint = AccentIndigo) },
            onClick = {
              onExportMenuChange(false)
              onExportGroup(group, CrewExportKind.GROUP_IMAGE, false)
            },
          )
        }
      }
    }
    Box(
      modifier = Modifier.width(1.dp).fillMaxHeight().background(ext.lineBorder),
    )
  }
}

@Composable
private fun TableCell(width: Dp, content: @Composable () -> Unit) {
  Box(
    contentAlignment = Alignment.CenterStart,
    modifier = Modifier.width(width).fillMaxHeight().padding(horizontal = 8.dp, vertical = 8.dp),
  ) {
    content()
  }
}