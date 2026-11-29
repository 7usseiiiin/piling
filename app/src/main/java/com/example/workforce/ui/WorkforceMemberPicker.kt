package com.example.workforce.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.workforce.data.EmployeeEntity
import com.example.workforce.data.JobTitle
import com.example.workforce.data.MainGroupEntity
import com.example.workforce.domain.MemberDraft
import com.example.workforce.domain.SubDistributionDraft
import com.example.workforce.domain.WorkforceNames
import com.example.ui.components.SheetHeader
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPilingColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WorkforceMemberPicker(
  group: MainGroupEntity,
  state: WorkforceUiState,
  subKey: Long,
  initialMembers: List<MemberDraft>,
  drafts: List<SubDistributionDraft>,
  plannedCount: Int,
  readOnly: Boolean,
  onDismiss: () -> Unit,
  onConfirm: (List<MemberDraft>) -> Unit,
) {
  val strings = LocalAppStrings.current
  val ext = LocalPilingColors.current
  var selected by remember(subKey) { mutableStateOf(initialMembers) }
  var query by remember { mutableStateOf("") }
  var jobFilter by remember { mutableStateOf<JobTitle?>(null) }
  var adHocName by remember { mutableStateOf("") }
  var errorText by remember { mutableStateOf<String?>(null) }

  val selectedElsewhere =
    drafts.filter { it.key != subKey }.flatMap { it.members }.mapNotNull { it.employeeId }.toSet()
  val selectedCurrent = selected.mapNotNull { it.employeeId }.toSet()
  val usageByEmployee =
    state.members.mapNotNull { member ->
      val employeeId = member.employeeId ?: return@mapNotNull null
      val distribution = state.distributions.firstOrNull { it.id == member.subDistributionId }
      val usedGroup = distribution?.let { state.groups.firstOrNull { group -> group.id == it.mainGroupId } }
      if (distribution == null || usedGroup == null || usedGroup.id == group.id) null
      else {
        val task = state.tasks.firstOrNull { it.id == distribution.taskId }
        employeeId to "${usedGroup.name} · ${task?.name ?: strings["Task"]}"
      }
    }.toMap()
  val allDraftNames =
    drafts.filter { it.key != subKey }.flatMap { sub ->
      sub.members.mapNotNull { member ->
        member.employeeId?.let { id -> state.employees.firstOrNull { it.id == id }?.name }
          ?: member.adHocName
      }
    }.map(WorkforceNames::key).toSet()

  val currentRegistered =
    selected.mapNotNull { draft -> draft.employeeId?.let { id -> state.employees.firstOrNull { it.id == id } } }
  val available =
    state.crewOf(group).filter { employee ->
      employee.id !in selectedCurrent &&
        (jobFilter == null || employee.jobTitle == jobFilter) &&
        (query.isBlank() ||
          employee.name.contains(query.trim(), ignoreCase = true) ||
          employee.employeeNumber?.contains(query.trim(), ignoreCase = true) == true)
    }.sortedBy { it.name }
  val rows = currentRegistered + available

  fun toggle(employee: EmployeeEntity, checked: Boolean) {
    if (readOnly) return
    selected =
      if (checked) selected + MemberDraft(employeeId = employee.id)
      else selected.filterNot { it.employeeId == employee.id }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    modifier = Modifier.fillMaxHeight(0.94f),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .fillMaxHeight(0.94f)
          .imePadding()
          .navigationBarsPadding()
          .padding(horizontal = 16.dp),
    ) {
      SheetHeader(
        icon = Icons.Default.PersonAdd,
        title = strings["Select names"],
        subtitle = "${group.name} · ${strings.format("%1\$d selected · %2\$d planned", selected.size, plannedCount)}",
      )
      if (readOnly) {
        CrewInfoBanner(
          title = strings["Read only"],
          body = strings["You do not have permission"],
          tone = CrewBadgeTone.NEUTRAL,
        )
      }
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text(strings["Search employees"]) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
      ) {
        CrewFilterChip(label = strings["All"], selected = jobFilter == null, onClick = { jobFilter = null })
        JobTitle.entries.filter { it != JobTitle.SUPERVISOR }.forEach { job ->
          CrewFilterChip(
            label = jobLabel(job, strings),
            selected = jobFilter == job,
            onClick = { jobFilter = job },
          )
        }
      }
      if (!readOnly) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          OutlinedTextField(
            value = adHocName,
            onValueChange = { adHocName = it },
            label = { Text(strings["Unregistered name"]) },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          IconButton(
            onClick = {
              val name = adHocName.trim()
              if (name.isEmpty()) {
                errorText = strings["Name is required"]
              } else if (WorkforceNames.key(name) in allDraftNames ||
                selected.any {
                  WorkforceNames.key(it.adHocName.orEmpty()) == WorkforceNames.key(name) ||
                    it.employeeId?.let { id ->
                      state.employees.firstOrNull { employee -> employee.id == id }?.name
                    }?.let { WorkforceNames.key(it) } == WorkforceNames.key(name)
                }
              ) {
                errorText = strings["Name is already added"]
              } else {
                selected = selected + MemberDraft(adHocName = name)
                adHocName = ""
                errorText = null
              }
            },
            modifier = Modifier.size(48.dp),
          ) {
            Icon(Icons.Default.Add, contentDescription = strings["Add name"], tint = MaterialTheme.colorScheme.primary)
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          TextButton(
            onClick = {
              val addable =
                state.crewOf(group).filter { employee ->
                  employee.id !in selectedCurrent &&
                    employee.id !in selectedElsewhere &&
                    employee.id !in usageByEmployee &&
                    (query.isBlank() ||
                      employee.name.contains(query.trim(), ignoreCase = true) ||
                      employee.employeeNumber?.contains(query.trim(), ignoreCase = true) == true) &&
                    (jobFilter == null || employee.jobTitle == jobFilter)
                }
              selected = selected + addable.map { MemberDraft(employeeId = it.id) }
            },
          ) {
            Text(strings["Select all"])
          }
          TextButton(onClick = { selected = emptyList() }) { Text(strings["Clear all"]) }
        }
      }
      errorText?.let {
        Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
      }
      if (selected.size > plannedCount) {
        CrewInfoBanner(
          title = strings["Warning"],
          body = strings["Selected names exceed the planned count"],
          tone = CrewBadgeTone.AMBER,
        )
      } else if (selected.size < plannedCount) {
        CrewInfoBanner(
          title = strings["Names"],
          body = strings["Fewer names than planned are allowed"],
          tone = CrewBadgeTone.NEUTRAL,
        )
      }
      HorizontalDivider(color = ext.lineBorder)
      LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
        if (selected.any { it.employeeId == null }) {
          item {
            Text(
              text = strings["Unregistered names"],
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.ExtraBold,
              modifier = Modifier.padding(vertical = 8.dp),
            )
          }
          items(selected.filter { it.employeeId == null }, key = { "ad-hoc-${it.adHocName}" }) { draft ->
            MemberRow(
              name = draft.adHocName.orEmpty(),
              detail = strings["Unregistered"],
              reason = null,
              checked = true,
              enabled = !readOnly,
              onCheckedChange = { checked ->
                if (!checked) selected = selected.filterNot { it.adHocName == draft.adHocName }
              },
            )
          }
        }
        if (rows.isEmpty() && selected.none { it.employeeId == null }) {
          item {
            CrewEmpty(
              title = strings["No eligible employees"],
              body = strings["No eligible employees"],
              icon = Icons.Default.PersonAdd,
              modifier = Modifier.padding(vertical = 8.dp),
            )
          }
        }
        items(rows, key = { it.id }) { employee ->
          val checked = employee.id in selectedCurrent
          val elsewhereReason =
            if (employee.id in selectedElsewhere) strings["Already selected in another distribution"]
            else usageByEmployee[employee.id]?.let { strings.format("Used today in %1\$s", it) }
          MemberRow(
            name = employee.name,
            detail = "${jobLabel(employee.jobTitle, strings)}${employee.employeeNumber?.let { " · $it" }.orEmpty()}",
            reason = elsewhereReason,
            checked = checked,
            enabled = !readOnly && (checked || elsewhereReason == null),
            onCheckedChange = { toggle(employee, it) },
          )
        }
      }
      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
      ) {
        OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).heightIn(min = 46.dp)) {
          Text(strings["Cancel"])
        }
        Button(
          onClick = { onConfirm(selected) },
          enabled = !readOnly,
          modifier = Modifier.weight(1f).heightIn(min = 46.dp),
        ) {
          Text(strings["Done"])
        }
      }
    }
  }
}

@Composable
private fun MemberRow(
  name: String,
  detail: String,
  reason: String?,
  checked: Boolean,
  enabled: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  val ext = LocalPilingColors.current
  Surface(
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, ext.lineBorder.copy(alpha = 0.65f)),
    shape = RoundedCornerShape(12.dp),
    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
      Checkbox(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
      Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
        Text(
          text = name,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(text = detail, style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
        reason?.let {
          Text(text = it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
      }
    }
  }
}
