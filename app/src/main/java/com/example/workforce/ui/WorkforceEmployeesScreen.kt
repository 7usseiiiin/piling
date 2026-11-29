package com.example.workforce.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.workforce.data.EmployeeEntity
import com.example.workforce.data.JobTitle
import com.example.workforce.domain.EmployeeCsv
import com.example.workforce.domain.EmployeeCsvEntry
import com.example.workforce.domain.WorkforceLogic
import com.example.workforce.domain.WorkforceNames
import com.example.ui.theme.AccentIndigo
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors

@Composable
internal fun WorkforceEmployeesScreen(
  state: WorkforceUiState,
  viewModel: WorkforceViewModel,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  val context = LocalContext.current
  var query by remember { mutableStateOf("") }
  var jobFilter by remember { mutableStateOf<JobTitle?>(null) }
  var activeFilter by remember { mutableStateOf<Boolean?>(null) }
  var groupFilter by remember { mutableStateOf<Long?>(null) }
  var selectionMode by remember { mutableStateOf(false) }
  var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
  var targetGroupId by remember { mutableStateOf<Long?>(null) }
  var showEmployeeSheet by remember { mutableStateOf(false) }
  var editingEmployee by remember { mutableStateOf<EmployeeEntity?>(null) }
  var auditEmployee by remember { mutableStateOf<EmployeeEntity?>(null) }
  var showResetDialog by remember { mutableStateOf(false) }
  var toolbarMenu by remember { mutableStateOf(false) }
  var jobMenuFor by remember { mutableStateOf<Long?>(null) }
  var supervisorMenuFor by remember { mutableStateOf<Long?>(null) }
  var actionsMenuFor by remember { mutableStateOf<Long?>(null) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var importText by remember { mutableStateOf<String?>(null) }

  val allSupervisors =
    state.activeEmployees.filter { it.jobTitle == JobTitle.SUPERVISOR }.sortedBy { it.name }
  val supervisors =
    allSupervisors.filter { employee ->
      state.activeGroups.any { it.supervisorId == employee.id }
    }
  val importLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri != null) {
        try {
          val text =
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
          if (text.isNullOrBlank()) {
            errorText = strings["Could not read the selected file"]
          } else {
            importText = text
            errorText = null
          }
        } catch (_: Exception) {
          errorText = strings["Could not read the selected file"]
        }
      }
    }
  val normalizedQuery = WorkforceNames.normalize(query)
  val filtered =
    state.employees.filter { employee ->
      val queryMatch =
        normalizedQuery.isBlank() ||
          WorkforceNames.normalize(employee.name).contains(normalizedQuery) ||
          employee.employeeNumber.orEmpty().contains(query, ignoreCase = true)
      val jobMatch = jobFilter == null || employee.jobTitle == jobFilter
      val activeMatch = activeFilter == null || employee.isActive == activeFilter
      val groupMatch =
        groupFilter == null || employeeGroupId(employee, state.employees, state.groups) == groupFilter
      queryMatch && jobMatch && activeMatch && groupMatch
    }
  val supervisorsWithoutGroup =
    state.employees.count { it.jobTitle == JobTitle.SUPERVISOR && WorkforceLogic.supervisorWithoutGroup(it.id, state.groups) }
  val workersWithoutGroup =
    state.employees.count {
      it.jobTitle.isFieldWorker && employeeGroupId(it, state.employees, state.groups) == null
    }

  Column(modifier = modifier.fillMaxSize()) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          label = { Text(strings["Search by name"]) },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          singleLine = true,
          shape = RoundedCornerShape(13.dp),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        )
        IconButton(
          onClick = {
            editingEmployee = null
            showEmployeeSheet = true
          },
          modifier = Modifier.size(46.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)),
        ) {
          Icon(Icons.Default.Add, contentDescription = strings["New employee"], tint = MaterialTheme.colorScheme.onPrimary)
        }
        Box {
          IconButton(onClick = { toolbarMenu = true }, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Default.MoreVert, contentDescription = strings["Actions"])
          }
          DropdownMenu(expanded = toolbarMenu, onDismissRequest = { toolbarMenu = false }) {
            DropdownMenuItem(
              text = { Text(if (selectionMode) strings["Cancel"] else strings["Select"]) },
              leadingIcon = { Icon(if (selectionMode) Icons.Default.Close else Icons.Default.Check, contentDescription = null) },
              onClick = {
                toolbarMenu = false
                selectionMode = !selectionMode
                selectedIds = emptySet()
              },
            )
            DropdownMenuItem(
              text = { Text(strings["Import CSV"]) },
              leadingIcon = { Icon(Icons.Default.FileUpload, contentDescription = null, tint = AccentIndigo) },
              onClick = {
                toolbarMenu = false
                importLauncher.launch(arrayOf("text/*"))
              },
            )
            DropdownMenuItem(
              text = { Text(strings["Reset supervisors"]) },
              leadingIcon = { Icon(Icons.Default.Groups, contentDescription = null, tint = AccentIndigo) },
              onClick = {
                toolbarMenu = false
                showResetDialog = true
              },
            )
          }
        }
      }
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      ) {
        CrewFilterChip(
          label = strings["All"],
          selected = jobFilter == null && activeFilter == null && groupFilter == null,
          onClick = {
            jobFilter = null
            activeFilter = null
            groupFilter = null
          },
        )
        JobTitle.entries.forEach { job ->
          CrewFilterChip(
            label = jobLabel(job, strings),
            selected = jobFilter == job,
            onClick = { jobFilter = job },
          )
        }
        CrewFilterChip(
          label = strings["Active"],
          selected = activeFilter == true,
          onClick = { activeFilter = true },
        )
        CrewFilterChip(
          label = strings["Inactive"],
          selected = activeFilter == false,
          onClick = { activeFilter = false },
        )
      }
      CrewDropdownField(
        label = strings["Group"],
        selectedKey = groupFilter,
        selectedLabel = state.groups.firstOrNull { it.id == groupFilter }?.name ?: strings["All"],
        options = listOf(CrewDropdownOption(null, strings["All"])) + state.groups.map { CrewDropdownOption(it.id, it.name) },
        onSelect = { groupFilter = it.key },
        modifier = Modifier.fillMaxWidth(),
      )
      if (supervisorsWithoutGroup > 0 || workersWithoutGroup > 0) {
        val warnings =
          buildList {
            if (supervisorsWithoutGroup > 0) add("${strings["Supervisor without group"]}: $supervisorsWithoutGroup")
            if (workersWithoutGroup > 0) add("${strings["Worker or technician without group"]}: $workersWithoutGroup")
          }.joinToString(" · ")
        CrewInfoBanner(title = strings["Warnings"], body = warnings, tone = CrewBadgeTone.AMBER, icon = Icons.Default.Warning)
      }
      errorText?.let {
        CrewInfoBanner(title = strings["Warning"], body = it, tone = CrewBadgeTone.RED)
      }
      if (selectionMode) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              "${strings["Selected"]}: ${selectedIds.size}",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.ExtraBold,
            )
            CrewDropdownField(
              label = strings["Move to group"],
              selectedKey = targetGroupId,
              selectedLabel = state.groups.firstOrNull { it.id == targetGroupId }?.name ?: strings["Select group"],
              options = state.activeGroups.map { CrewDropdownOption(it.id, it.name) },
              onSelect = { targetGroupId = it.key },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = {
                  val target = targetGroupId
                  if (target == null) {
                    errorText = strings["Select a group to move to"]
                  } else {
                    viewModel.moveEmployees(selectedIds.toList(), target) { error, _ ->
                      if (error == null) {
                        selectedIds = emptySet()
                        errorText = null
                      } else {
                        errorText = error
                      }
                    }
                  }
                },
                enabled = selectedIds.isNotEmpty() && targetGroupId != null,
              ) {
                Text(strings["Move"])
              }
              TextButton(onClick = {
                selectionMode = false
                selectedIds = emptySet()
              }) {
                Text(strings["Cancel"])
              }
            }
          }
        }
      }
    }

    if (filtered.isEmpty()) {
      CrewEmpty(
        title = strings["No employees yet"],
        body = strings["Add employees first"],
        icon = Icons.Default.Add,
        modifier = Modifier.padding(horizontal = 14.dp),
      )
    } else {
      val columns =
        buildList {
          if (selectionMode) add("" to 44.dp)
          add(strings["Name"] to 148.dp)
          add(strings["Job"] to 100.dp)
          add(strings["Supervisor"] to 128.dp)
          add(strings["Group"] to 118.dp)
          add(strings["Status"] to 76.dp)
          add(strings["Actions"] to 124.dp)
        }
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.lineBorder),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
      ) {
        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
          Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
            CrewTableHeader(columns)
            filtered.forEachIndexed { index, employee ->
              EmployeeTableRow(
                index = index,
                employee = employee,
                state = state,
                selectionMode = selectionMode,
                selected = employee.id in selectedIds,
                jobMenuOpen = jobMenuFor == employee.id,
                supervisorMenuOpen = supervisorMenuFor == employee.id,
                actionsMenuOpen = actionsMenuFor == employee.id,
                supervisors = supervisors,
                onToggleSelection = {
                  selectedIds =
                    if (employee.id in selectedIds) selectedIds - employee.id else selectedIds + employee.id
                },
                onEdit = {
                  editingEmployee = employee
                  showEmployeeSheet = true
                },
                onAudit = { auditEmployee = employee },
                onJobMenu = { jobMenuFor = if (it) employee.id else null },
                onSupervisorMenu = { supervisorMenuFor = if (it) employee.id else null },
                onActionsMenu = { actionsMenuFor = if (it) employee.id else null },
                onChangeJob = { job ->
                  jobMenuFor = null
                  viewModel.changeJob(employee.id, job) { error -> errorText = error }
                },
                onChangeSupervisor = { supervisorId ->
                  supervisorMenuFor = null
                  if (supervisorId != null) {
                    viewModel.changeSupervisor(employee.id, supervisorId) { error -> errorText = error }
                  }
                },
                onToggleActive = {
                  actionsMenuFor = null
                  viewModel.setEmployeeActive(employee.id, !employee.isActive) { error -> errorText = error }
                },
              )
            }
          }
        }
      }
    }
  }

  importText?.let { raw ->
    val entries = remember(raw) { EmployeeCsv.parse(raw) }
    WorkforceImportEmployeesDialog(
      entries = entries,
      supervisors = supervisors,
      onDismiss = { importText = null },
      onConfirm = { parsedEntries, supervisorId ->
        importText = null
        viewModel.importEmployees(parsedEntries, supervisorId) { error, _ -> errorText = error }
      },
    )
  }

  if (showEmployeeSheet) {
    WorkforceEmployeeSheet(
      employee = editingEmployee,
      employees = state.employees,
      groups = state.groups,
      viewModel = viewModel,
      onDismiss = { showEmployeeSheet = false },
    )
  }
  auditEmployee?.let { employee ->
    WorkforceAuditSheet(employee = employee, viewModel = viewModel, onDismiss = { auditEmployee = null })
  }
  if (showResetDialog) {
    ResetSupervisorsDialog(
      fromSupervisors = allSupervisors,
      toSupervisors = supervisors,
      onDismiss = { showResetDialog = false },
      onConfirm = { from, to ->
        viewModel.resetSupervisors(from, to) { error ->
          if (error == null) showResetDialog = false else errorText = error
        }
      },
    )
  }
}

@Composable
internal fun WorkforceImportEmployeesDialog(
  entries: List<EmployeeCsvEntry>,
  supervisors: List<EmployeeEntity>,
  onDismiss: () -> Unit,
  onConfirm: (List<EmployeeCsvEntry>, Long?) -> Unit,
) {
  val strings = LocalAppStrings.current
  var selectedSupervisorId by remember(entries, supervisors) { mutableStateOf(supervisors.firstOrNull()?.id) }
  var supervisorMenu by remember(entries, supervisors) { mutableStateOf(false) }
  val requiresSupervisor = entries.any { it.jobTitle.isFieldWorker }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings["Import employees"]) },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "${strings["Employees"]}: ${entries.size}",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.ExtraBold,
        )
        Text(text = strings["CSV columns: name, job, phone"], style = MaterialTheme.typography.bodySmall)
        Text(
          text = strings["Workers and technicians use the selected supervisor. Engineers and supervisors are imported without a supervisor."],
          style = MaterialTheme.typography.bodySmall,
        )
        if (entries.isEmpty()) {
          CrewInfoBanner(
            title = strings["Warning"],
            body = strings["No valid employee rows in the file"],
            tone = CrewBadgeTone.RED,
          )
        }
        if (requiresSupervisor) {
          Text(text = strings["Select supervisor"], style = MaterialTheme.typography.labelLarge)
          Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
              onClick = { supervisorMenu = true },
              enabled = supervisors.isNotEmpty(),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text =
                  supervisors.firstOrNull { it.id == selectedSupervisorId }?.name
                    ?: strings["No supervisor chosen"],
                modifier = Modifier.weight(1f),
              )
              Icon(Icons.Default.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(
              expanded = supervisorMenu,
              onDismissRequest = { supervisorMenu = false },
            ) {
              supervisors.forEach { supervisor ->
                DropdownMenuItem(
                  text = { Text(supervisor.name) },
                  onClick = {
                    selectedSupervisorId = supervisor.id
                    supervisorMenu = false
                  },
                )
              }
            }
          }
          if (supervisors.isEmpty()) {
            CrewInfoBanner(
              title = strings["Warning"],
              body = strings["Add a supervisor before importing workers or technicians."],
              tone = CrewBadgeTone.RED,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(entries, selectedSupervisorId.takeIf { requiresSupervisor }) },
        enabled = entries.isNotEmpty() && (!requiresSupervisor || selectedSupervisorId != null),
      ) {
        Text(strings["Import CSV"])
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings["Cancel"]) }
    },
  )
}

@Composable
private fun EmployeeTableRow(
  index: Int,
  employee: EmployeeEntity,
  state: WorkforceUiState,
  selectionMode: Boolean,
  selected: Boolean,
  jobMenuOpen: Boolean,
  supervisorMenuOpen: Boolean,
  actionsMenuOpen: Boolean,
  supervisors: List<EmployeeEntity>,
  onToggleSelection: () -> Unit,
  onEdit: () -> Unit,
  onAudit: () -> Unit,
  onJobMenu: (Boolean) -> Unit,
  onSupervisorMenu: (Boolean) -> Unit,
  onActionsMenu: (Boolean) -> Unit,
  onChangeJob: (JobTitle) -> Unit,
  onChangeSupervisor: (Long) -> Unit,
  onToggleActive: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  val supervisorName = employeeSupervisorName(employee, state.employees)
  val groupName = employeeGroupName(employee, state.employees, state.groups)
  val widths =
    buildList {
      if (selectionMode) add(44.dp)
      add(148.dp)
      add(100.dp)
      add(128.dp)
      add(118.dp)
      add(76.dp)
      add(124.dp)
    }
  var widthIndex = 0

  Row(verticalAlignment = Alignment.CenterVertically, modifier = CrewRowBackground(index).heightIn(min = 58.dp)) {
    if (selectionMode) {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.width(widths[widthIndex++]).fillMaxHeight()) {
        Checkbox(checked = selected, onCheckedChange = { onToggleSelection() })
      }
    }
    Box(
      contentAlignment = Alignment.CenterStart,
      modifier = Modifier.width(widths[widthIndex++]).fillMaxHeight().padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
      Column {
        Text(
          text = employee.name,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.clickable { onEdit() },
        )
        employee.employeeNumber?.takeIf { it.isNotBlank() }?.let {
          Text(it, style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
        }
        if (employee.jobTitle == JobTitle.SUPERVISOR && WorkforceLogic.supervisorWithoutGroup(employee.id, state.groups)) {
          CrewBadge(strings["Supervisor without group"], CrewBadgeTone.AMBER)
        }
        if (employee.jobTitle.isFieldWorker && employeeGroupId(employee, state.employees, state.groups) == null) {
          CrewBadge(strings["Worker or technician without group"], CrewBadgeTone.RED)
        }
      }
    }
    Box(
      contentAlignment = Alignment.CenterStart,
      modifier = Modifier.width(widths[widthIndex++]).fillMaxHeight().padding(horizontal = 5.dp, vertical = 8.dp),
    ) {
      Box {
        Surface(
          onClick = { onJobMenu(true) },
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Text(
            jobLabel(employee.jobTitle, strings),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
          )
        }
        DropdownMenu(expanded = jobMenuOpen, onDismissRequest = { onJobMenu(false) }) {
          JobTitle.entries.forEach { job ->
            DropdownMenuItem(
              text = { Text(jobLabel(job, strings)) },
              onClick = { onChangeJob(job) },
            )
          }
        }
      }
    }
    Box(
      contentAlignment = Alignment.CenterStart,
      modifier = Modifier.width(widths[widthIndex++]).fillMaxHeight().padding(horizontal = 6.dp, vertical = 8.dp),
    ) {
      if (employee.jobTitle.isFieldWorker) {
        Box {
          Text(
            text = supervisorName ?: strings["Select supervisor"],
            style = MaterialTheme.typography.bodySmall,
            color = if (supervisorName == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clickable { onSupervisorMenu(true) },
          )
          DropdownMenu(expanded = supervisorMenuOpen, onDismissRequest = { onSupervisorMenu(false) }) {
            supervisors.forEach { supervisor ->
              DropdownMenuItem(
                text = { Text(supervisor.name) },
                onClick = { onChangeSupervisor(supervisor.id) },
              )
            }
          }
        }
      } else {
        Text("—", style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
      }
    }
    Box(
      contentAlignment = Alignment.CenterStart,
      modifier = Modifier.width(widths[widthIndex++]).fillMaxHeight().padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
      Text(
        text = groupName ?: "—",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.width(widths[widthIndex++]).fillMaxHeight().padding(horizontal = 6.dp)) {
      CrewBadge(
        if (employee.isActive) strings["Active"] else strings["Inactive"],
        if (employee.isActive) CrewBadgeTone.GREEN else CrewBadgeTone.NEUTRAL,
      )
    }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.width(widths[widthIndex++]).heightIn(min = 58.dp).padding(horizontal = 3.dp),
    ) {
      IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
        Icon(Icons.Default.Edit, contentDescription = strings["Edit"], tint = AccentIndigo, modifier = Modifier.size(17.dp))
      }
      IconButton(onClick = onAudit, modifier = Modifier.size(34.dp)) {
        Icon(Icons.Default.History, contentDescription = strings["Audit"], tint = ext.mutedText, modifier = Modifier.size(17.dp))
      }
      Box {
        IconButton(onClick = { onActionsMenu(true) }, modifier = Modifier.size(34.dp)) {
          Icon(Icons.Default.MoreVert, contentDescription = strings["Actions"], tint = ext.mutedText, modifier = Modifier.size(17.dp))
        }
        DropdownMenu(expanded = actionsMenuOpen, onDismissRequest = { onActionsMenu(false) }) {
          DropdownMenuItem(
            text = { Text(if (employee.isActive) strings["Deactivate"] else strings["Activate"]) },
            onClick = onToggleActive,
          )
        }
      }
    }
    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(ext.lineBorder))
  }
}

@Composable
private fun ResetSupervisorsDialog(
  fromSupervisors: List<EmployeeEntity>,
  toSupervisors: List<EmployeeEntity>,
  onDismiss: () -> Unit,
  onConfirm: (Long, Long) -> Unit,
) {
  val strings = LocalAppStrings.current
  var fromId by remember { mutableStateOf<Long?>(null) }
  var toId by remember { mutableStateOf<Long?>(null) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings["Reset supervisors"]) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        CrewDropdownField(
          label = strings["From supervisor"],
          selectedKey = fromId,
          selectedLabel = fromSupervisors.firstOrNull { it.id == fromId }?.name ?: strings["Select supervisor"],
          options = fromSupervisors.map { CrewDropdownOption(it.id, it.name) },
          onSelect = { fromId = it.key },
        )
        CrewDropdownField(
          label = strings["To supervisor"],
          selectedKey = toId,
          selectedLabel = toSupervisors.firstOrNull { it.id == toId }?.name ?: strings["Select supervisor"],
          options = toSupervisors.map { CrewDropdownOption(it.id, it.name) },
          onSelect = { toId = it.key },
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          val from = fromId
          val to = toId
          if (from != null && to != null && from != to) onConfirm(from, to)
        },
        enabled = fromId != null && toId != null && fromId != toId,
      ) {
        Text(strings["Confirm reset"])
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings["Cancel"]) }
    },
  )
}

private fun employeeGroupId(
  employee: EmployeeEntity,
  employees: List<EmployeeEntity>,
  groups: List<com.example.workforce.data.MainGroupEntity>,
): Long? =
  when (employee.jobTitle) {
    JobTitle.ENGINEER -> employee.mainGroupId
    JobTitle.WORKER,
    JobTitle.TECHNICIAN -> groups.firstOrNull { it.supervisorId == employee.supervisorId }?.id
    JobTitle.SUPERVISOR -> groups.firstOrNull { it.supervisorId == employee.id }?.id
  }