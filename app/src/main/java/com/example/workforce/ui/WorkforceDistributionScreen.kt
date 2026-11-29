package com.example.workforce.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.workforce.data.AttendanceStatus
import com.example.workforce.data.MainGroupEntity
import com.example.workforce.data.TaskEntity
import com.example.workforce.domain.MemberDraft
import com.example.workforce.domain.SubDistributionDraft
import com.example.workforce.domain.WorkDate
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors

private val DistributionTableWidth = 638.dp

@Composable
internal fun WorkforceDistributionScreen(
  state: WorkforceUiState,
  group: MainGroupEntity,
  viewModel: WorkforceViewModel,
  onBack: () -> Unit,
  onRecordAttendance: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  val savedDrafts = savedDistributionDrafts(state, group.id)
  var drafts by remember(group.id, state.date) { mutableStateOf(savedDrafts) }
  var nextKey by remember { mutableStateOf(-1L) }
  var pickerSubKey by remember { mutableStateOf<Long?>(null) }
  var menuExpanded by remember { mutableStateOf(false) }
  var showDiscardDialog by remember { mutableStateOf(false) }
  var saveError by remember { mutableStateOf<String?>(null) }
  var saveWarning by remember { mutableStateOf<String?>(null) }
  val canManage = state.canManage(group)
  val attendance = state.attendanceByGroup[group.id]
  val plannedTotal = drafts.sumOf { it.plannedCount }
  val selectedTotal = drafts.sumOf { it.members.size }
  val dirty = drafts != savedDrafts
  val taskOptions = state.activeTasks + state.tasks.filter { task -> !task.isActive && drafts.any { it.taskId == task.id } }

  fun requestBack() {
    if (dirty) showDiscardDialog = true else onBack()
  }

  fun updateSub(key: Long, transform: (SubDistributionDraft) -> SubDistributionDraft) {
    drafts = drafts.map { if (it.key == key) transform(it) else it }
    saveError = null
    saveWarning = null
  }

  fun addSub() {
    nextKey--
    drafts = drafts + SubDistributionDraft(key = nextKey)
    saveError = null
    saveWarning = null
  }

  BackHandler(enabled = dirty) { showDiscardDialog = true }

  Column(modifier = modifier.fillMaxSize().testTag("workforce_distribution_screen")) {
    DistributionTopBar(
      group = group,
      supervisorName = state.supervisorOf(group)?.name,
      menuExpanded = menuExpanded,
      onMenuExpanded = { menuExpanded = it },
      onBack = ::requestBack,
      onExportPdf = {
        menuExpanded = false
        viewModel.export(CrewExportKind.GROUP_PDF, group.id)
      },
      onExportImage = {
        menuExpanded = false
        viewModel.export(CrewExportKind.GROUP_IMAGE, group.id)
      },
      onSharePdf = {
        menuExpanded = false
        viewModel.export(CrewExportKind.GROUP_PDF, group.id, share = true)
      },
    )
    Column(
      modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = WorkDate.display(state.date, strings.language),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.weight(1f),
          )
          attendanceBadge(attendance?.status, strings)
        }
        if (attendance == null || attendance.status != AttendanceStatus.PRESENT) {
          CrewInfoBanner(
            title = strings["Record attendance before distributing"],
            body = if (canManage) strings["Record attendance"] else strings["Read only"],
            tone = CrewBadgeTone.AMBER,
            icon = Icons.Default.EditCalendar,
          )
          if (canManage) {
            OutlinedButton(onClick = onRecordAttendance, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
              Icon(Icons.Default.EditCalendar, contentDescription = null, modifier = Modifier.size(17.dp))
              Text(strings["Record attendance"], modifier = Modifier.padding(start = 6.dp))
            }
          }
        }
        if (attendance?.status == AttendanceStatus.PRESENT && drafts.isNotEmpty() && plannedTotal != attendance.presentCount) {
          CrewInfoBanner(
            title = strings["Planned differs from attendance"],
            body = strings.format("Planned %1\$d · Present %2\$d", plannedTotal, attendance.presentCount),
            tone = CrewBadgeTone.AMBER,
          )
        }
        saveWarning?.let {
          CrewInfoBanner(title = strings["Saved"], body = it, tone = CrewBadgeTone.GREEN)
        }
        saveError?.let {
          CrewInfoBanner(title = strings["Warning"], body = it, tone = CrewBadgeTone.RED)
        }
      }

      if (drafts.isEmpty()) {
        CrewEmpty(
          title = strings["No sub-distributions"],
          body = if (canManage) strings["Add sub-distribution"] else strings["No sub-distributions"],
          icon = Icons.Default.PersonAdd,
          modifier = Modifier.padding(horizontal = 14.dp),
        )
      } else {
        val columns =
          listOf(
            "#" to 34.dp,
            strings["Task"] to 172.dp,
            strings["Planned"] to 104.dp,
            strings["Names"] to 88.dp,
            strings["Notes"] to 176.dp,
            strings["Actions"] to 64.dp,
          )
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, ext.lineBorder),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        ) {
          Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            CrewTableHeader(columns)
            drafts.forEachIndexed { index, draft ->
              DistributionTableRow(
                index = index,
                draft = draft,
                tasks = taskOptions,
                employees = state.employees,
                canManage = canManage,
                onTaskChange = { taskId -> updateSub(draft.key) { it.copy(taskId = taskId) } },
                onCountChange = { count -> updateSub(draft.key) { it.copy(plannedCount = count) } },
                onNotesChange = { notes -> updateSub(draft.key) { it.copy(notes = notes) } },
                onSelectNames = { pickerSubKey = draft.key },
                onDelete = {
                  drafts = drafts.filterNot { it.key == draft.key }
                  saveError = null
                  saveWarning = null
                },
              )
              DistributionMembersStrip(
                index = index,
                draft = draft,
                employees = state.employees,
                canManage = canManage,
                onRemoveMember = { member ->
                  updateSub(draft.key) { it.copy(members = it.members - member) }
                },
              )
            }
          }
        }
      }

      if (canManage) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          OutlinedButton(
            onClick = ::addSub,
            enabled = state.activeTasks.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
          ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(strings["Add sub-distribution"], modifier = Modifier.padding(start = 6.dp))
          }
          if (state.activeTasks.isEmpty()) {
            Text(
              text = strings["Add a task before creating a distribution"],
              style = MaterialTheme.typography.bodySmall,
              color = ext.mutedText,
            )
          }
          Text(
            text = strings["Zero names or fewer names than planned are allowed"],
            style = MaterialTheme.typography.bodySmall,
            color = ext.mutedText,
          )
        }
      }
    }

    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
      Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
        ) {
          Text(
            text = strings.format("Planned %1\$d · Present %2\$d", plannedTotal, attendance?.presentCount ?: 0),
            style = MaterialTheme.typography.labelMedium,
            color = ext.mutedText,
            modifier = Modifier.weight(1f),
          )
          Text(
            text = strings.format("%1\$d names", selectedTotal),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = AccentIndigo,
          )
        }
        if (canManage) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
              onClick = { drafts = savedDrafts },
              enabled = dirty,
              modifier = Modifier.weight(1f).heightIn(min = 46.dp),
            ) {
              Text(strings["Discard"])
            }
            Button(
              onClick = {
                if (drafts.any { it.taskId == null }) {
                  saveError = strings["Choose a task for every distribution"]
                  return@Button
                }
                if (drafts.any { it.plannedCount <= 0 }) {
                  saveError = strings["Count must be greater than zero"]
                  return@Button
                }
                saveError = null
                saveWarning = null
                viewModel.saveDistribution(group.id, drafts) { outcome ->
                  when {
                    outcome.error != null -> saveError = outcome.error
                    else -> {
                      drafts = outcome.savedDrafts
                      saveWarning = outcome.warning
                    }
                  }
                }
              },
              enabled = dirty && attendance?.status == AttendanceStatus.PRESENT,
              modifier = Modifier.weight(1f).heightIn(min = 46.dp),
            ) {
              Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(17.dp))
              Text(strings["Save distribution"], modifier = Modifier.padding(start = 6.dp))
            }
          }
        }
      }
    }
  }

  pickerSubKey?.let { key ->
    val draft = drafts.firstOrNull { it.key == key }
    if (draft != null) {
      WorkforceMemberPicker(
        group = group,
        state = state,
        subKey = key,
        initialMembers = draft.members,
        drafts = drafts,
        plannedCount = draft.plannedCount,
        readOnly = !canManage,
        onDismiss = { pickerSubKey = null },
        onConfirm = { members ->
          updateSub(key) { it.copy(members = members) }
          pickerSubKey = null
        },
      )
    }
  }

  if (showDiscardDialog) {
    AlertDialog(
      onDismissRequest = { showDiscardDialog = false },
      title = { Text(strings["Discard changes?"]) },
      text = { Text(strings["Unsaved changes will be lost"]) },
      confirmButton = {
        TextButton(onClick = {
          showDiscardDialog = false
          onBack()
        }) {
          Text(strings["Discard"], color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDiscardDialog = false }) { Text(strings["Keep editing"]) }
      },
    )
  }
}

private fun savedDistributionDrafts(state: WorkforceUiState, groupId: Long): List<SubDistributionDraft> =
  state.subsFor(groupId).map { sub ->
    SubDistributionDraft(
      key = sub.id,
      taskId = sub.taskId,
      plannedCount = sub.plannedCount,
      notes = sub.notes.orEmpty(),
      members = state.membersFor(sub.id).map { MemberDraft(employeeId = it.employeeId, adHocName = it.adHocName) },
    )
  }

@Composable
private fun DistributionTopBar(
  group: MainGroupEntity,
  supervisorName: String?,
  menuExpanded: Boolean,
  onMenuExpanded: (Boolean) -> Unit,
  onBack: () -> Unit,
  onExportPdf: () -> Unit,
  onExportImage: () -> Unit,
  onSharePdf: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
      IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
        Icon(Icons.Default.ArrowBack, contentDescription = strings["Back"], tint = MaterialTheme.colorScheme.onSurface)
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = group.name,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.ExtraBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = supervisorName?.let { "${strings["Supervisor"]}: $it" } ?: strings["No supervisor"],
          style = MaterialTheme.typography.labelSmall,
          color = ext.mutedText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Box {
        IconButton(onClick = { onMenuExpanded(true) }, modifier = Modifier.size(44.dp)) {
          Icon(Icons.Default.MoreVert, contentDescription = strings["Actions"], tint = MaterialTheme.colorScheme.onSurface)
        }
        DropdownMenu(expanded = menuExpanded, onDismissRequest = { onMenuExpanded(false) }) {
          DropdownMenuItem(
            text = { Text(strings["Export PDF"]) },
            leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = AccentIndigo) },
            onClick = onExportPdf,
          )
          DropdownMenuItem(
            text = { Text(strings["Export image"]) },
            leadingIcon = { Icon(Icons.Default.Image, contentDescription = null, tint = AccentIndigo) },
            onClick = onExportImage,
          )
          DropdownMenuItem(
            text = { Text(strings["Share PDF"]) },
            leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = AccentIndigo) },
            onClick = onSharePdf,
          )
        }
      }
    }
  }
}

@Composable
private fun DistributionTableRow(
  index: Int,
  draft: SubDistributionDraft,
  tasks: List<TaskEntity>,
  employees: List<com.example.workforce.data.EmployeeEntity>,
  canManage: Boolean,
  onTaskChange: (Long?) -> Unit,
  onCountChange: (Int) -> Unit,
  onNotesChange: (String) -> Unit,
  onSelectNames: () -> Unit,
  onDelete: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = CrewRowBackground(index).width(DistributionTableWidth).heightIn(min = 76.dp),
  ) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.width(34.dp).fillMaxHeight()) {
      Text((index + 1).toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
    Box(modifier = Modifier.width(172.dp).fillMaxHeight().padding(horizontal = 5.dp, vertical = 8.dp)) {
      CrewDropdownField(
        label = strings["Task"],
        selectedKey = draft.taskId,
        selectedLabel = tasks.firstOrNull { it.id == draft.taskId }?.name ?: strings["Choose task"],
        options =
          listOf(CrewDropdownOption(null, strings["Choose task"])) +
            tasks.map { CrewDropdownOption(it.id, it.name) },
        onSelect = { onTaskChange(it.key) },
        enabled = canManage,
      )
    }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
      modifier = Modifier.width(104.dp).fillMaxHeight(),
    ) {
      IconButton(onClick = { onCountChange((draft.plannedCount - 1).coerceAtLeast(0)) }, enabled = canManage, modifier = Modifier.size(30.dp)) {
        Icon(Icons.Default.Remove, contentDescription = strings["Decrease"], modifier = Modifier.size(15.dp))
      }
      Text(
        text = draft.plannedCount.toString(),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.ExtraBold,
        color = AccentIndigo,
        modifier = Modifier.width(30.dp),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
      )
      IconButton(onClick = { onCountChange((draft.plannedCount + 1).coerceAtMost(9999)) }, enabled = canManage, modifier = Modifier.size(30.dp)) {
        Icon(Icons.Default.Add, contentDescription = strings["Increase"], modifier = Modifier.size(15.dp))
      }
    }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.width(88.dp).fillMaxHeight()) {
      OutlinedButton(onClick = onSelectNames, modifier = Modifier.heightIn(min = 42.dp)) {
        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(15.dp))
        Text(draft.members.size.toString(), modifier = Modifier.padding(start = 4.dp))
      }
    }
    Box(modifier = Modifier.width(176.dp).fillMaxHeight().padding(horizontal = 5.dp, vertical = 8.dp)) {
      OutlinedTextField(
        value = draft.notes,
        onValueChange = onNotesChange,
        readOnly = !canManage,
        label = { Text(strings["Notes (optional)"]) },
        singleLine = true,
        textStyle = MaterialTheme.typography.labelSmall,
        modifier = Modifier.fillMaxWidth(),
      )
    }
    Box(contentAlignment = Alignment.Center, modifier = Modifier.width(64.dp).fillMaxHeight()) {
      IconButton(onClick = onDelete, enabled = canManage, modifier = Modifier.size(34.dp)) {
        Icon(Icons.Default.Delete, contentDescription = strings["Delete"], tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(17.dp))
      }
    }
    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(ext.lineBorder))
  }
}

@Composable
private fun DistributionMembersStrip(
  index: Int,
  draft: SubDistributionDraft,
  employees: List<com.example.workforce.data.EmployeeEntity>,
  canManage: Boolean,
  onRemoveMember: (MemberDraft) -> Unit,
) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    modifier =
      CrewRowBackground(index).width(DistributionTableWidth).padding(horizontal = 10.dp, vertical = 6.dp),
  ) {
    Text(
      text = "#${index + 1}",
      style = MaterialTheme.typography.labelSmall,
      color = ext.mutedText,
    )
    if (draft.members.isEmpty()) {
      Text(text = strings["No names selected"], style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
    }
    Row(
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier.horizontalScroll(rememberScrollState()),
    ) {
      draft.members.forEach { member ->
        val name =
          member.employeeId?.let { id -> employees.firstOrNull { it.id == id }?.name }
            ?: member.adHocName.orEmpty()
        if (canManage) {
          InputChip(
            selected = true,
            onClick = { onRemoveMember(member) },
            label = { Text(name, maxLines = 1) },
            trailingIcon = {
              Icon(Icons.Default.Close, contentDescription = strings["Remove"], modifier = Modifier.size(14.dp))
            },
          )
        } else {
          CrewBadge(text = name, tone = CrewBadgeTone.INDIGO)
        }
      }
    }
  }
  HorizontalDivider(color = ext.lineBorder)
}
