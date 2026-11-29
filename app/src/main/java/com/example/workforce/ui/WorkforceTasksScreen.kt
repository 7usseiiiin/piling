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
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.workforce.data.TaskEntity
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors

@Composable
internal fun WorkforceTasksScreen(
  state: WorkforceUiState,
  viewModel: WorkforceViewModel,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  var query by remember { mutableStateOf("") }
  var activeOnly by remember { mutableStateOf(false) }
  var showTaskSheet by remember { mutableStateOf(false) }
  var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
  var actionsMenuFor by remember { mutableStateOf<Long?>(null) }
  var errorText by remember { mutableStateOf<String?>(null) }
  val tasks =
    state.tasks.filter { task ->
      (!activeOnly || task.isActive) &&
        (query.isBlank() ||
          task.name.contains(query.trim(), ignoreCase = true) ||
          task.code?.contains(query.trim(), ignoreCase = true) == true)
    }

  Column(modifier = modifier.fillMaxSize()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      CrewSectionTitle(
        title = strings["Tasks"],
        subtitle = "${strings["Active"]}: ${state.activeTasks.size} · ${strings["Total"]}: ${state.tasks.size}",
        trailing = {
          IconButton(
            onClick = {
              editingTask = null
              showTaskSheet = true
            },
            modifier = Modifier.size(44.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)),
          ) {
            Icon(Icons.Default.Add, contentDescription = strings["New task"], tint = MaterialTheme.colorScheme.onPrimary)
          }
        },
      )
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text(strings["Search tasks"]) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      CrewFilterChip(
        label = strings["Active only"],
        selected = activeOnly,
        onClick = { activeOnly = !activeOnly },
      )
      errorText?.let {
        CrewInfoBanner(title = strings["Warning"], body = it, tone = CrewBadgeTone.RED)
      }
    }

    if (tasks.isEmpty()) {
      CrewEmpty(
        title = strings["No tasks"],
        body = strings["New task"],
        icon = Icons.Default.Build,
        modifier = Modifier.padding(horizontal = 14.dp),
      )
    } else {
      val columns =
        listOf(
          strings["Task name"] to 164.dp,
          strings["Task code"] to 94.dp,
          strings["Uses"] to 60.dp,
          strings["Sort order"] to 70.dp,
          strings["Status"] to 78.dp,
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
            tasks.forEachIndexed { index, task ->
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = CrewRowBackground(index).heightIn(min = 56.dp),
              ) {
                TaskCell(164.dp, task.name, bold = true)
                TaskCell(94.dp, task.code ?: "—")
                TaskNumberCell(60.dp, (state.taskUsage[task.id] ?: 0).toString())
                TaskNumberCell(70.dp, task.sortOrder.toString())
                Box(
                  contentAlignment = Alignment.CenterStart,
                  modifier = Modifier.width(78.dp).fillMaxHeight().padding(horizontal = 6.dp),
                ) {
                  CrewBadge(
                    if (task.isActive) strings["Active"] else strings["Inactive"],
                    if (task.isActive) CrewBadgeTone.GREEN else CrewBadgeTone.NEUTRAL,
                  )
                }
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.width(72.dp).heightIn(min = 56.dp),
                ) {
                  IconButton(
                    onClick = {
                      editingTask = task
                      showTaskSheet = true
                    },
                    modifier = Modifier.size(34.dp),
                  ) {
                    Icon(Icons.Default.Edit, contentDescription = strings["Edit"], tint = AccentIndigo, modifier = Modifier.size(17.dp))
                  }
                  Box {
                    IconButton(onClick = { actionsMenuFor = task.id }, modifier = Modifier.size(34.dp)) {
                      Icon(Icons.Default.MoreVert, contentDescription = strings["Actions"], tint = ext.mutedText, modifier = Modifier.size(17.dp))
                    }
                    DropdownMenu(expanded = actionsMenuFor == task.id, onDismissRequest = { actionsMenuFor = null }) {
                      DropdownMenuItem(
                        text = { Text(if (task.isActive) strings["Deactivate"] else strings["Activate"]) },
                        onClick = {
                          actionsMenuFor = null
                          viewModel.setTaskActive(task.id, !task.isActive) { error -> errorText = error }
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

  if (showTaskSheet) {
    WorkforceTaskSheet(
      task = editingTask,
      viewModel = viewModel,
      onDismiss = { showTaskSheet = false },
    )
  }
}

@Composable
private fun TaskCell(width: androidx.compose.ui.unit.Dp, text: String, bold: Boolean = false) {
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
private fun TaskNumberCell(width: androidx.compose.ui.unit.Dp, text: String) {
  Box(contentAlignment = Alignment.Center, modifier = Modifier.width(width).fillMaxHeight()) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}
