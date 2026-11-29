package com.example.workforce.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.workforce.data.MainGroupEntity
import com.example.workforce.domain.WorkforceLogic
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors

@Composable
internal fun WorkforceGroupsScreen(
  state: WorkforceUiState,
  viewModel: WorkforceViewModel,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  var showGroupSheet by remember { mutableStateOf(false) }
  var editingGroup by remember { mutableStateOf<MainGroupEntity?>(null) }
  var showEmployeeSheet by remember { mutableStateOf(false) }
  var employeeGroupId by remember { mutableStateOf<Long?>(null) }
  var actionsMenuFor by remember { mutableStateOf<Long?>(null) }
  var errorText by remember { mutableStateOf<String?>(null) }
  val groups = state.groups

  Column(modifier = modifier.fillMaxSize()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      CrewSectionTitle(
        title = strings["Groups"],
        subtitle = "${strings["Active"]}: ${state.activeGroups.size} · ${strings["Total"]}: ${groups.size}",
        trailing = {
          IconButton(
            onClick = {
              editingGroup = null
              showGroupSheet = true
            },
            modifier = Modifier.size(44.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)),
          ) {
            Icon(Icons.Default.Add, contentDescription = strings["New group"], tint = MaterialTheme.colorScheme.onPrimary)
          }
        },
      )
      errorText?.let {
        CrewInfoBanner(title = strings["Warning"], body = it, tone = CrewBadgeTone.RED)
      }
    }

    if (groups.isEmpty()) {
      CrewEmpty(
        title = strings["No groups yet"],
        body = strings["New group"],
        icon = Icons.Default.Groups,
        modifier = Modifier.padding(horizontal = 14.dp),
      )
    } else {
      val columns =
        listOf(
          strings["Group name"] to 140.dp,
          strings["Supervisor"] to 126.dp,
          strings["Workers"] to 64.dp,
          strings["Technicians"] to 70.dp,
          strings["Total"] to 58.dp,
          strings["Status"] to 76.dp,
          strings["Actions"] to 72.dp,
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
              val counts = WorkforceLogic.countsOf(group, state.employees)
              val supervisor = state.supervisorOf(group)
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = CrewRowBackground(index).heightIn(min = 56.dp),
              ) {
                TableTextCell(140.dp, group.name, bold = true)
                TableTextCell(126.dp, supervisor?.name ?: strings["No supervisor"])
                TableNumberCell(64.dp, counts.workers.toString())
                TableNumberCell(70.dp, counts.technicians.toString())
                TableNumberCell(58.dp, counts.total.toString(), accent = true)
                Box(
                  contentAlignment = Alignment.CenterStart,
                  modifier = Modifier.width(76.dp).fillMaxHeight().padding(horizontal = 6.dp),
                ) {
                  CrewBadge(
                    if (group.isActive) strings["Active"] else strings["Inactive"],
                    if (group.isActive) CrewBadgeTone.GREEN else CrewBadgeTone.NEUTRAL,
                  )
                }
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.width(72.dp).heightIn(min = 56.dp),
                ) {
                  IconButton(onClick = {
                    editingGroup = group
                    showGroupSheet = true
                  }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = strings["Edit"], tint = AccentIndigo, modifier = Modifier.size(17.dp))
                  }
                  Box {
                    IconButton(onClick = { actionsMenuFor = group.id }, modifier = Modifier.size(34.dp)) {
                      Icon(Icons.Default.MoreVert, contentDescription = strings["Actions"], tint = ext.mutedText, modifier = Modifier.size(17.dp))
                    }
                    DropdownMenu(expanded = actionsMenuFor == group.id, onDismissRequest = { actionsMenuFor = null }) {
                      DropdownMenuItem(
                        text = { Text(strings["Add worker or technician"]) },
                        leadingIcon = {
                          Icon(Icons.Default.PersonAdd, contentDescription = null, tint = AccentIndigo)
                        },
                        onClick = {
                          actionsMenuFor = null
                          employeeGroupId = group.id
                          showEmployeeSheet = true
                        },
                      )
                      DropdownMenuItem(
                        text = { Text(if (group.isActive) strings["Deactivate"] else strings["Activate"]) },
                        onClick = {
                          actionsMenuFor = null
                          viewModel.setGroupActive(group.id, !group.isActive) { error -> errorText = error }
                        },
                      )
                    }
                  }
                }
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(ext.lineBorder))
              }
            }
          }
        }
      }
    }
  }

  if (showGroupSheet) {
    WorkforceGroupSheet(
      group = editingGroup,
      employees = state.employees,
      viewModel = viewModel,
      onDismiss = { showGroupSheet = false },
    )
  }

  if (showEmployeeSheet) {
    WorkforceEmployeeSheet(
      employee = null,
      employees = state.employees,
      groups = state.groups,
      initialGroupId = employeeGroupId,
      viewModel = viewModel,
      onDismiss = {
        showEmployeeSheet = false
        employeeGroupId = null
      },
    )
  }
}

@Composable
private fun TableTextCell(width: androidx.compose.ui.unit.Dp, text: String, bold: Boolean = false) {
  Box(
    contentAlignment = Alignment.CenterStart,
    modifier = Modifier.width(width).fillMaxHeight().padding(horizontal = 8.dp, vertical = 8.dp),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun TableNumberCell(width: androidx.compose.ui.unit.Dp, text: String, accent: Boolean = false) {
  Box(contentAlignment = Alignment.Center, modifier = Modifier.width(width).fillMaxHeight()) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Bold,
      color = if (accent) AccentIndigo else MaterialTheme.colorScheme.onSurface,
    )
  }
}