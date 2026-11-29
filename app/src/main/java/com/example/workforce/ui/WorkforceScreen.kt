package com.example.workforce.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.model.UserRole
import com.example.domain.model.UserSession
import com.example.ui.components.BrandEmblem
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors
import com.example.workforce.domain.WorkDate

private enum class CrewTab(val key: String) {
  DAILY("Daily distribution"),
  EMPLOYEES("Employees"),
  GROUPS("Groups"),
  TASKS("Tasks"),
}

@Composable
fun WorkforceScreen(
  session: UserSession,
  viewModel: WorkforceViewModel = viewModel(),
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  val snackbarHostState = remember { SnackbarHostState() }
  var selectedTabName by rememberSaveable { mutableStateOf(CrewTab.DAILY.name) }
  var selectedGroupId by rememberSaveable { mutableStateOf<Long?>(null) }
  var attendanceGroupId by remember { mutableStateOf<Long?>(null) }
  var menuExpanded by remember { mutableStateOf(false) }

  LaunchedEffect(session.name, session.role) { viewModel.setSession(session) }
  LaunchedEffect(strings.language) { viewModel.setLanguage(strings.language) }
  LaunchedEffect(Unit) {
    viewModel.messages.collect { message ->
      snackbarHostState.currentSnackbarData?.dismiss()
      snackbarHostState.showSnackbar(message.text)
    }
  }

  val selectedTab = CrewTab.entries.firstOrNull { it.name == selectedTabName } ?: CrewTab.DAILY
  val selectedGroup = selectedGroupId?.let { id -> state.groups.firstOrNull { it.id == id } }
  val tabs = if (session.role == UserRole.ENGINEER) CrewTab.entries else listOf(CrewTab.DAILY)

  BackHandler(enabled = selectedGroupId != null) {
    selectedGroupId = null
    attendanceGroupId = null
  }

  Box(modifier = modifier.fillMaxSize().testTag("workforce_screen")) {
    Column(modifier = Modifier.fillMaxSize()) {
      CrewTopBar(
        date = state.date,
        role = session.role,
        menuExpanded = menuExpanded,
        onMenuExpanded = { menuExpanded = it },
        onExportDayPdf = {
          menuExpanded = false
          viewModel.export(CrewExportKind.DAY_PDF, share = false)
        },
        onExportDayZip = {
          menuExpanded = false
          viewModel.export(CrewExportKind.DAY_ZIP, share = false)
        },
      )
      if (tabs.size > 1) {
        CrewTabStrip(
          selected = selectedTab,
          onSelect = {
            selectedGroupId = null
            selectedTabName = it.name
          },
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
        )
      }
      Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when {
          state.isLoading -> CrewLoading()
          selectedGroup != null -> {
            WorkforceDistributionScreen(
              state = state,
              group = selectedGroup,
              viewModel = viewModel,
              onBack = { selectedGroupId = null },
              onRecordAttendance = { attendanceGroupId = selectedGroup.id },
            )
          }
          else -> {
            when (selectedTab) {
              CrewTab.DAILY ->
                WorkforceDailyScreen(
                  state = state,
                  onRecordAttendance = { attendanceGroupId = it.id },
                  onOpenGroup = { selectedGroupId = it.id },
                  onExportGroup = { group, kind, share ->
                    viewModel.export(kind, group.id, share)
                  },
                  onShiftDate = viewModel::shiftDate,
                  onPickDate = viewModel::setDate,
                  onToday = { viewModel.setDate(WorkDate.todayKey()) },
                  modifier = Modifier.fillMaxSize(),
                )
              CrewTab.EMPLOYEES ->
                WorkforceEmployeesScreen(
                  state = state,
                  viewModel = viewModel,
                  modifier = Modifier.fillMaxSize(),
                )
              CrewTab.GROUPS ->
                WorkforceGroupsScreen(
                  state = state,
                  viewModel = viewModel,
                  modifier = Modifier.fillMaxSize(),
                )
              CrewTab.TASKS ->
                WorkforceTasksScreen(
                  state = state,
                  viewModel = viewModel,
                  modifier = Modifier.fillMaxSize(),
                )
            }
          }
        }
      }
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 14.dp, vertical = 10.dp),
    ) { data ->
      Snackbar(shape = RoundedCornerShape(18.dp), containerColor = MaterialTheme.colorScheme.onSurface) {
        Text(data.visuals.message, color = MaterialTheme.colorScheme.surface)
      }
    }
    if (state.isBusy) {
      CrewBusyOverlay(strings["Working…"])
    }
  }

  attendanceGroupId?.let { groupId ->
    val group = state.groups.firstOrNull { it.id == groupId }
    if (group != null) {
      WorkforceAttendanceSheet(
        group = group,
        date = state.date,
        attendance = state.attendanceByGroup[group.id],
        crewCount = state.crewOf(group).size,
        hasDistributions = state.subsFor(group.id).isNotEmpty(),
        viewModel = viewModel,
        onDismiss = { attendanceGroupId = null },
      )
    }
  }
}

@Composable
private fun CrewTopBar(
  date: String,
  role: UserRole,
  menuExpanded: Boolean,
  onMenuExpanded: (Boolean) -> Unit,
  onExportDayPdf: () -> Unit,
  onExportDayZip: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
      BrandEmblem(modifier = Modifier.size(34.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = strings["Crew & daily distribution"],
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.ExtraBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text =
            "${WorkDate.shortDisplay(date, strings.language)} · ${
              if (role == UserRole.TECHNICIAN) strings["Read only"] else if (role == UserRole.SUPERVISOR) strings["Supervisor scope"] else strings["Engineer"]
            }",
          style = MaterialTheme.typography.labelSmall,
          color = ext.mutedText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Box {
        IconButton(
          onClick = { onMenuExpanded(true) },
          modifier =
            Modifier.size(44.dp)
              .border(BorderStroke(1.dp, ext.lineBorder), RoundedCornerShape(11.dp)),
        ) {
          Icon(Icons.Default.MoreVert, contentDescription = strings["Actions"], tint = MaterialTheme.colorScheme.onSurface)
        }
        DropdownMenu(expanded = menuExpanded, onDismissRequest = { onMenuExpanded(false) }) {
          DropdownMenuItem(
            text = { Text(strings["Export all (PDF)"]) },
            leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = AccentIndigo) },
            onClick = onExportDayPdf,
          )
          DropdownMenuItem(
            text = { Text(strings["Export images (ZIP)"]) },
            leadingIcon = { Icon(Icons.Default.Image, contentDescription = null, tint = AccentIndigo) },
            onClick = onExportDayZip,
          )
        }
      }
    }
  }
}

@Composable
private fun CrewTabStrip(
  selected: CrewTab,
  onSelect: (CrewTab) -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  Surface(
    shape = RoundedCornerShape(15.dp),
    color = MaterialTheme.colorScheme.background,
    border = BorderStroke(1.dp, ext.lineBorder.copy(alpha = 0.7f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(4.dp),
    ) {
      CrewTab.entries.forEach { tab ->
        val isSelected = tab == selected
        val icon =
          when (tab) {
            CrewTab.DAILY -> Icons.Default.Assignment
            CrewTab.EMPLOYEES -> Icons.Default.People
            CrewTab.GROUPS -> Icons.Default.Groups
            CrewTab.TASKS -> Icons.Default.Build
          }
        Surface(
          onClick = { onSelect(tab) },
          shape = RoundedCornerShape(11.dp),
          color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
          modifier = Modifier.heightIn(min = 42.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
          ) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else ext.mutedText,
              modifier = Modifier.size(17.dp),
            )
            Text(
              text = strings[tab.key],
              style = MaterialTheme.typography.labelMedium,
              fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
              color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}