package com.example.workforce.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.workforce.data.AttendanceEntity
import com.example.workforce.data.AttendanceStatus
import com.example.workforce.data.EmployeeChangeLogEntity
import com.example.workforce.data.EmployeeChangeType
import com.example.workforce.data.EmployeeEntity
import com.example.workforce.data.JobTitle
import com.example.workforce.data.MainGroupEntity
import com.example.workforce.data.TaskEntity
import com.example.workforce.domain.EmployeeInput
import com.example.workforce.domain.GroupInput
import com.example.workforce.domain.TaskInput
import com.example.workforce.domain.WfErrorCode
import com.example.workforce.domain.WorkDate
import com.example.workforce.domain.WorkforceLogic
import com.example.ui.components.SheetHeader
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors

internal data class CrewDropdownOption(val key: Long?, val label: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WorkforceAttendanceSheet(
  group: MainGroupEntity,
  date: String,
  attendance: AttendanceEntity?,
  crewCount: Int,
  hasDistributions: Boolean,
  viewModel: WorkforceViewModel,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var status by remember { mutableStateOf(attendance?.status ?: AttendanceStatus.PRESENT) }
  var count by remember { mutableStateOf((attendance?.presentCount ?: crewCount.coerceAtLeast(1)).toString()) }
  var notes by remember { mutableStateOf(attendance?.notes.orEmpty()) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var showClearConfirm by remember { mutableStateOf(false) }
  var showCancelAttendanceConfirm by remember { mutableStateOf(false) }

  fun save(clearExisting: Boolean) {
    viewModel.recordAttendance(
      groupId = group.id,
      status = status,
      presentCount = count.toIntOrNull() ?: 0,
      notes = notes,
      clearExistingDistributions = clearExisting,
    ) { error ->
      when (error?.code) {
        null -> onDismiss()
        WfErrorCode.DISTRIBUTIONS_EXIST -> showClearConfirm = true
        else -> errorText = error?.let(viewModel::localizeError)
      }
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .imePadding()
          .navigationBarsPadding()
          .padding(horizontal = 16.dp)
          .padding(bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      SheetHeader(
        icon = Icons.Default.EditCalendar,
        title = strings["Record attendance"],
        subtitle = "${group.name} · ${WorkDate.display(date, strings.language)}",
      )
      Text(
        text = strings["Attendance"],
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        CrewFilterChip(
          label = strings["Present"],
          selected = status == AttendanceStatus.PRESENT,
          onClick = {
            status = AttendanceStatus.PRESENT
            if (count.toIntOrNull() == 0) count = crewCount.coerceAtLeast(1).toString()
          },
          modifier = Modifier.weight(1f),
        )
        CrewFilterChip(
          label = strings["Not attending"],
          selected = status == AttendanceStatus.NOT_ATTENDING,
          onClick = { status = AttendanceStatus.NOT_ATTENDING },
          modifier = Modifier.weight(1f),
        )
      }
      if (status == AttendanceStatus.PRESENT) {
        Text(
          text = "${strings["Present count"]} · ${strings["Crew members"]}: $crewCount",
          style = MaterialTheme.typography.labelMedium,
          color = LocalPilingColors.current.mutedText,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          IconButton(onClick = { count = ((count.toIntOrNull() ?: 0) - 1).coerceAtLeast(0).toString() }) {
            Icon(Icons.Default.Remove, contentDescription = strings["Count"])
          }
          OutlinedTextField(
            value = count,
            onValueChange = { value -> if (value.all { it.isDigit() } && value.length <= 4) count = value },
            label = { Text(strings["Count"]) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = { count = ((count.toIntOrNull() ?: 0) + 1).coerceAtMost(9999).toString() }) {
            Icon(Icons.Default.Add, contentDescription = strings["Count"])
          }
        }
      } else if (hasDistributions) {
        CrewInfoBanner(
          title = strings["Distributions exist for this group"],
          body = strings["This will delete the saved distributions for the day."],
          tone = CrewBadgeTone.AMBER,
        )
      }
      OutlinedTextField(
        value = notes,
        onValueChange = { notes = it },
        label = { Text(strings["Notes (optional)"]) },
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
      )
      errorText?.let {
        Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Button(onClick = { save(false) }, modifier = Modifier.weight(1f)) {
          Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(17.dp))
          Text(strings["Save"], modifier = Modifier.padding(start = 6.dp))
        }
        if (attendance != null) {
          OutlinedButton(
            onClick = { showCancelAttendanceConfirm = true },
          ) {
            Text(strings["Cancel attendance"])
          }
        }
      }
    }
  }

  if (showCancelAttendanceConfirm) {
    AlertDialog(
      onDismissRequest = { showCancelAttendanceConfirm = false },
      title = { Text(strings["Cancel attendance"]) },
      text = {
        Text(
          if (hasDistributions) strings["This will delete the saved distributions for the day."]
          else strings["Remove attendance for this day?"],
        )
      },
      confirmButton = {
        TextButton(onClick = {
          showCancelAttendanceConfirm = false
          viewModel.clearAttendance(group.id) { error ->
            if (error == null) onDismiss() else errorText = error
          }
        }) {
          Text(strings["Cancel attendance"], color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { showCancelAttendanceConfirm = false }) { Text(strings["Keep editing"]) }
      },
    )
  }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      title = { Text(strings["Clear distributions"]) },
      text = { Text(strings["This will delete the saved distributions for the day."]) },
      confirmButton = {
        TextButton(onClick = {
          showClearConfirm = false
          save(true)
        }) {
          Text(strings["Clear and save"], color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) { Text(strings["Cancel"]) }
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WorkforceEmployeeSheet(
  employee: EmployeeEntity?,
  employees: List<EmployeeEntity>,
  groups: List<MainGroupEntity>,
  initialGroupId: Long? = null,
  viewModel: WorkforceViewModel,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var name by remember { mutableStateOf(employee?.name.orEmpty()) }
  var employeeNumber by remember { mutableStateOf(employee?.employeeNumber.orEmpty()) }
  var job by remember { mutableStateOf(employee?.jobTitle ?: JobTitle.WORKER) }
  var fieldGroupId by remember {
    mutableStateOf(
      employee?.supervisorId?.let { supervisorId ->
        groups.firstOrNull { it.supervisorId == supervisorId }?.id
      } ?: initialGroupId
    )
  }
  var mainGroupId by remember { mutableStateOf(employee?.mainGroupId) }
  var phone by remember { mutableStateOf(employee?.phone.orEmpty()) }
  var nationalId by remember { mutableStateOf(employee?.nationalId.orEmpty()) }
  var notes by remember { mutableStateOf(employee?.notes.orEmpty()) }
  var active by remember { mutableStateOf(employee?.isActive ?: true) }
  var errorText by remember { mutableStateOf<String?>(null) }

  val activeSupervisorIds =
    employees.filter { it.isActive && it.jobTitle == JobTitle.SUPERVISOR }.map { it.id }.toSet()
  val activeGroups = groups.filter { it.isActive }.sortedBy { it.sortOrder }
  val fieldGroups = activeGroups.filter { it.supervisorId in activeSupervisorIds }
  val selectedFieldGroup = groups.firstOrNull { it.id == fieldGroupId }
  val selectedFieldSupervisor =
    selectedFieldGroup?.takeIf { it.isActive }?.supervisorId?.let { supervisorId ->
      employees.firstOrNull {
        it.id == supervisorId && it.isActive && it.jobTitle == JobTitle.SUPERVISOR
      }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .imePadding()
          .navigationBarsPadding()
          .padding(horizontal = 16.dp)
          .padding(bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      SheetHeader(
        icon = Icons.Default.PersonAdd,
        title = if (employee == null) strings["New employee"] else strings["Edit employee"],
        subtitle = strings["Employee"],
      )
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("${strings["Name"]} · ${strings["Required"]}") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = employeeNumber,
        onValueChange = { employeeNumber = it },
        label = { Text(strings["Employee number"]) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Text(text = strings["Job title"], style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth(),
      ) {
        JobTitle.entries.forEach { title ->
          CrewFilterChip(
            label = jobLabel(title, strings),
            selected = job == title,
            onClick = { job = title },
            modifier = Modifier.weight(1f),
          )
        }
      }
      if (job.isFieldWorker) {
        CrewDropdownField(
          label = "${strings["Choose group"]} · ${strings["Required"]}",
          selectedKey = fieldGroupId,
          selectedLabel = selectedFieldGroup?.name ?: strings["Select group"],
          options =
            listOf(CrewDropdownOption(null, strings["Select group"])) +
              fieldGroups.map { CrewDropdownOption(it.id, it.name) },
          onSelect = { fieldGroupId = it.key },
        )
        if (fieldGroups.isEmpty()) {
          CrewInfoBanner(
            title = strings["No groups yet"],
            body = strings["Create a group with a supervisor first"],
            tone = CrewBadgeTone.AMBER,
          )
        }
      }
      if (job == JobTitle.ENGINEER) {
        CrewDropdownField(
          label = strings["Choose group"],
          selectedKey = mainGroupId,
          selectedLabel = groups.firstOrNull { it.id == mainGroupId }?.name ?: strings["No group"],
          options =
            listOf(CrewDropdownOption(null, strings["No group"])) +
              activeGroups.map { CrewDropdownOption(it.id, it.name) },
          onSelect = { mainGroupId = it.key },
        )
      }
      OutlinedTextField(
        value = phone,
        onValueChange = { phone = it },
        label = { Text(strings["Phone"]) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = nationalId,
        onValueChange = { nationalId = it },
        label = { Text(strings["National ID"]) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = notes,
        onValueChange = { notes = it },
        label = { Text(strings["Notes (optional)"]) },
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
      )
      if (employee != null) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.weight(1f)) {
            Text(strings["Active"], style = MaterialTheme.typography.labelLarge)
            Text(strings["Status"], style = MaterialTheme.typography.bodySmall, color = LocalPilingColors.current.mutedText)
          }
          Switch(checked = active, onCheckedChange = { active = it })
        }
      }
      errorText?.let {
        Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
      }
      Button(
        onClick = {
          if (name.isBlank()) {
            errorText = strings["Name is required"]
            return@Button
          }
          if (job.isFieldWorker && selectedFieldSupervisor == null) {
            errorText = strings["Choose a group for workers and technicians"]
            return@Button
          }
          viewModel.saveEmployee(
            EmployeeInput(
              id = employee?.id ?: 0,
              name = name,
              employeeNumber = employeeNumber,
              jobTitle = job,
              supervisorId = if (job.isFieldWorker) selectedFieldSupervisor?.id else null,
              mainGroupId = if (job == JobTitle.ENGINEER) mainGroupId else null,
              phone = phone,
              nationalId = nationalId,
              notes = notes,
              isActive = active,
            ),
          ) { error ->
            if (error == null) onDismiss() else errorText = error
          }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
      ) {
        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(strings["Save"], modifier = Modifier.padding(start = 6.dp))
      }
    }
  }
}

private enum class SupervisorMode { EXISTING, NEW, LATER }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WorkforceGroupSheet(
  group: MainGroupEntity?,
  employees: List<EmployeeEntity>,
  viewModel: WorkforceViewModel,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var name by remember { mutableStateOf(group?.name.orEmpty()) }
  var mode by remember { mutableStateOf(if (group?.supervisorId != null) SupervisorMode.EXISTING else SupervisorMode.LATER) }
  var supervisorId by remember { mutableStateOf(group?.supervisorId) }
  var newSupervisorName by remember { mutableStateOf("") }
  var sortOrder by remember { mutableStateOf(group?.sortOrder?.toString().orEmpty()) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var showMoveConfirm by remember { mutableStateOf(false) }

  val supervisors = employees.filter { it.isActive && it.jobTitle == JobTitle.SUPERVISOR }.sortedBy { it.name }
  val currentSupervisor = employees.firstOrNull { it.id == group?.supervisorId }
  val supervisorOptions =
    supervisors.map { CrewDropdownOption(it.id, it.name) } +
      listOfNotNull(currentSupervisor?.takeIf { sup -> supervisors.none { it.id == sup.id } }?.let {
        CrewDropdownOption(it.id, it.name)
      })

  fun submit(moveSupervisor: Boolean = false) {
    if (name.isBlank()) {
      errorText = strings["Group name is required"]
      return
    }
    when (mode) {
      SupervisorMode.NEW -> {
        if (newSupervisorName.isBlank()) {
          errorText = strings["Supervisor name"]
          return
        }
        viewModel.createGroupWithSupervisor(name, newSupervisorName) { error ->
          if (error == null) onDismiss() else errorText = viewModel.localizeError(error)
        }
      }
      else -> {
        val input =
          GroupInput(
            id = group?.id ?: 0,
            name = name,
            supervisorId = if (mode == SupervisorMode.EXISTING) supervisorId else null,
            sortOrder = sortOrder.toIntOrNull(),
          )
        viewModel.saveGroup(input, moveSupervisor) { error ->
          when (error?.code) {
            null -> onDismiss()
            WfErrorCode.SUPERVISOR_ALREADY_LEADS -> showMoveConfirm = true
            else -> errorText = error?.let(viewModel::localizeError)
          }
        }
      }
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .imePadding()
          .navigationBarsPadding()
          .padding(horizontal = 16.dp)
          .padding(bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      SheetHeader(
        icon = Icons.Default.PersonAdd,
        title = if (group == null) strings["New group"] else strings["Edit group"],
        subtitle = strings["Groups"],
      )
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("${strings["Group name"]} · ${strings["Required"]}") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Text(text = strings["Supervisor"], style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        SupervisorMode.entries.filter { group == null || it != SupervisorMode.NEW }.forEach { item ->
          CrewFilterChip(
            label =
              when (item) {
                SupervisorMode.EXISTING -> strings["Existing supervisor"]
                SupervisorMode.NEW -> strings["New supervisor"]
                SupervisorMode.LATER -> strings["Later"]
              },
            selected = mode == item,
            onClick = { mode = item },
            modifier = Modifier.weight(1f),
          )
        }
      }
      when (mode) {
        SupervisorMode.EXISTING ->
          CrewDropdownField(
            label = strings["Select supervisor"],
            selectedKey = supervisorId,
            selectedLabel = employees.firstOrNull { it.id == supervisorId }?.name ?: strings["No supervisor chosen"],
            options = listOf(CrewDropdownOption(null, strings["No supervisor chosen"])) + supervisorOptions,
            onSelect = { supervisorId = it.key },
          )
        SupervisorMode.NEW ->
          OutlinedTextField(
            value = newSupervisorName,
            onValueChange = { newSupervisorName = it },
            label = { Text(strings["Supervisor name"]) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        SupervisorMode.LATER -> Unit
      }
      OutlinedTextField(
        value = sortOrder,
        onValueChange = { value -> if (value.all { it.isDigit() } && value.length <= 3) sortOrder = value },
        label = { Text(strings["Sort order"]) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
      )
      errorText?.let {
        Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
      }
      Button(onClick = { submit(false) }, modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)) {
        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(strings["Save"], modifier = Modifier.padding(start = 6.dp))
      }
    }
  }

  if (showMoveConfirm) {
    AlertDialog(
      onDismissRequest = { showMoveConfirm = false },
      title = { Text(strings["Supervisor leads another group"]) },
      text = { Text(strings["Move supervisor to this group?"]) },
      confirmButton = {
        TextButton(onClick = {
          showMoveConfirm = false
          submit(true)
        }) {
          Text(strings["Move"])
        }
      },
      dismissButton = {
        TextButton(onClick = { showMoveConfirm = false }) { Text(strings["Cancel"]) }
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WorkforceTaskSheet(
  task: TaskEntity?,
  viewModel: WorkforceViewModel,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var name by remember { mutableStateOf(task?.name.orEmpty()) }
  var code by remember { mutableStateOf(task?.code.orEmpty()) }
  var sortOrder by remember { mutableStateOf(task?.sortOrder?.toString().orEmpty()) }
  var active by remember { mutableStateOf(task?.isActive ?: true) }
  var errorText by remember { mutableStateOf<String?>(null) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .imePadding()
          .navigationBarsPadding()
          .padding(horizontal = 16.dp)
          .padding(bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      SheetHeader(
        icon = Icons.Default.Save,
        title = if (task == null) strings["New task"] else strings["Edit task"],
        subtitle = strings["Tasks"],
      )
      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text("${strings["Task name"]} · ${strings["Required"]}") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = code,
        onValueChange = { code = it },
        label = { Text(strings["Task code"]) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = sortOrder,
        onValueChange = { value -> if (value.all { it.isDigit() } && value.length <= 3) sortOrder = value },
        label = { Text(strings["Sort order"]) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
      )
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
          Text(strings["Active"], style = MaterialTheme.typography.labelLarge)
          Text(strings["Status"], style = MaterialTheme.typography.bodySmall, color = LocalPilingColors.current.mutedText)
        }
        Switch(checked = active, onCheckedChange = { active = it })
      }
      errorText?.let {
        Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
      }
      Button(
        onClick = {
          if (name.isBlank()) {
            errorText = strings["Name is required"]
            return@Button
          }
          viewModel.saveTask(
            TaskInput(
              id = task?.id ?: 0,
              name = name,
              code = code,
              sortOrder = sortOrder.toIntOrNull(),
              isActive = active,
            ),
          ) { error ->
            if (error == null) onDismiss() else errorText = error
          }
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
      ) {
        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
        Text(strings["Save"], modifier = Modifier.padding(start = 6.dp))
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WorkforceAuditSheet(
  employee: EmployeeEntity,
  viewModel: WorkforceViewModel,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val changes by remember(employee.id) { viewModel.changes(employee.id) }
    .collectAsStateWithLifecycle(initialValue = emptyList())

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 16.dp)
          .padding(bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      SheetHeader(
        icon = Icons.Default.History,
        title = strings["Change log"],
        subtitle = employee.name,
      )
      if (changes.isEmpty()) {
        CrewEmpty(title = strings["No changes recorded"], body = strings["No changes recorded"])
      } else {
        changes.forEach { change -> AuditChangeCard(change) }
      }
    }
  }
}

@Composable
private fun AuditChangeCard(change: EmployeeChangeLogEntity) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  val label =
    when (change.changeType) {
      EmployeeChangeType.CREATED -> strings["Created"]
      EmployeeChangeType.JOB_TITLE -> strings["Job title"]
      EmployeeChangeType.SUPERVISOR -> strings["Supervisor"]
      EmployeeChangeType.GROUP -> strings["Group"]
      EmployeeChangeType.NAME -> strings["Name"]
      EmployeeChangeType.STATUS -> strings["Status"]
    }
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (ext.isDark) 0.55f else 0.35f),
    border = BorderStroke(1.dp, ext.lineBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
        Text(formatAuditTime(change.changedAt), style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        Text("${strings["Old value"]}: ${change.oldValue ?: "—"}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text("${strings["New value"]}: ${change.newValue ?: "—"}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
      }
      Text("${strings["Changed by"]}: ${change.changedBy}", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
      change.reason?.let { Text("${strings["Notes"]}: $it", style = MaterialTheme.typography.bodySmall) }
      change.notes?.let { Text("${strings["Notes"]}: $it", style = MaterialTheme.typography.bodySmall) }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CrewDropdownField(
  label: String,
  selectedKey: Long?,
  selectedLabel: String,
  options: List<CrewDropdownOption>,
  onSelect: (CrewDropdownOption) -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  var expanded by remember { mutableStateOf(false) }
  ExposedDropdownMenuBox(
    expanded = expanded,
    onExpandedChange = { if (enabled) expanded = it },
    modifier = modifier.fillMaxWidth(),
  ) {
    OutlinedTextField(
      value = selectedLabel,
      onValueChange = {},
      readOnly = true,
      enabled = enabled,
      label = { Text(label) },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).menuAnchor(),
    )
    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      options.forEach { option ->
        DropdownMenuItem(
          text = { Text(option.label) },
          onClick = {
            expanded = false
            onSelect(option)
          },
        )
      }
    }
  }
}