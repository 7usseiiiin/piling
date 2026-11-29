package com.example.workforce.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.export.PhoneStorageManager
import com.example.domain.model.UserRole
import com.example.domain.model.UserSession
import com.example.workforce.data.AttendanceEntity
import com.example.workforce.data.AttendanceStatus
import com.example.workforce.data.DistributionMemberEntity
import com.example.workforce.data.EmployeeChangeLogEntity
import com.example.workforce.data.EmployeeChangeType
import com.example.workforce.data.EmployeeEntity
import com.example.workforce.data.JobTitle
import com.example.workforce.data.MainGroupEntity
import com.example.workforce.data.SubDistributionEntity
import com.example.workforce.data.TaskEntity
import com.example.workforce.data.TaskUsageRow
import com.example.workforce.data.WorkforceDatabase
import com.example.workforce.data.WorkforceRepository
import com.example.workforce.domain.EmployeeCsvEntry
import com.example.workforce.domain.EmployeeInput
import com.example.workforce.domain.GroupInput
import com.example.workforce.domain.SubDistributionDraft
import com.example.workforce.domain.TaskInput
import com.example.workforce.domain.WfError
import com.example.workforce.domain.WfErrorCode
import com.example.workforce.domain.WfResult
import com.example.workforce.domain.WorkDate
import com.example.workforce.domain.WorkforceLogic
import com.example.workforce.domain.WorkforceNames
import com.example.workforce.export.ReportGroup
import com.example.workforce.export.WorkforcePdfGenerator
import com.example.workforce.export.WorkforceReportBuilder
import com.example.ui.theme.stringsFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class WorkforceUiState(
  val isLoading: Boolean = true,
  val date: String = WorkDate.todayKey(),
  val employees: List<EmployeeEntity> = emptyList(),
  val groups: List<MainGroupEntity> = emptyList(),
  val tasks: List<TaskEntity> = emptyList(),
  val taskUsage: Map<Long, Int> = emptyMap(),
  val attendance: List<AttendanceEntity> = emptyList(),
  val distributions: List<SubDistributionEntity> = emptyList(),
  val members: List<DistributionMemberEntity> = emptyList(),
  val actorName: String = "",
  val role: UserRole? = null,
  val isBusy: Boolean = false,
) {
  val attendanceByGroup: Map<Long, AttendanceEntity>
    get() = attendance.associateBy { it.mainGroupId }

  val activeEmployees: List<EmployeeEntity>
    get() = employees.filter { it.isActive }

  val activeGroups: List<MainGroupEntity>
    get() = groups.filter { it.isActive }

  val activeTasks: List<TaskEntity>
    get() = tasks.filter { it.isActive }

  val supervisorId: Long?
    get() =
      employees.firstOrNull {
        it.isActive && it.jobTitle == JobTitle.SUPERVISOR && WorkforceNames.samePerson(it.name, actorName)
      }?.id

  val scopedGroups: List<MainGroupEntity>
    get() =
      when (role) {
        UserRole.SUPERVISOR -> groups.filter { it.isActive && it.supervisorId == supervisorId }
        else -> groups.filter { it.isActive }
      }

  val isAdmin: Boolean
    get() = role == UserRole.ENGINEER

  fun crewOf(group: MainGroupEntity): List<EmployeeEntity> = WorkforceLogic.crewOf(group, employees)

  fun supervisorOf(group: MainGroupEntity): EmployeeEntity? = WorkforceLogic.supervisorOf(group, employees)

  fun canManage(group: MainGroupEntity): Boolean =
    when (role) {
      UserRole.ENGINEER -> true
      UserRole.SUPERVISOR -> supervisorId != null && group.supervisorId == supervisorId
      else -> false
    }

  fun subsFor(groupId: Long): List<SubDistributionEntity> =
    distributions.filter { it.mainGroupId == groupId }.sortedBy { it.subNumber }

  fun membersFor(subId: Long): List<DistributionMemberEntity> =
    members.filter { it.subDistributionId == subId }.sortedBy { it.sortOrder }
}

data class CrewMessage(val text: String, val isError: Boolean = false)

data class DistributionSaveOutcome(
  val error: String? = null,
  val warning: String? = null,
  val savedDrafts: List<SubDistributionDraft> = emptyList(),
)

enum class CrewExportKind { GROUP_PDF, GROUP_IMAGE, DAY_PDF, DAY_ZIP }

class WorkforceViewModel(application: Application) : AndroidViewModel(application) {
  private val db = WorkforceDatabase.getInstance(application)
  private val repository = WorkforceRepository(db)
  private val storage = PhoneStorageManager(application)
  private val pdfGenerator = WorkforcePdfGenerator(application)

  private val dateFlow = MutableStateFlow(WorkDate.todayKey())
  private val sessionFlow = MutableStateFlow<SessionInfo?>(null)
  private val languageFlow = MutableStateFlow("ar")
  private val busyFlow = MutableStateFlow(false)

  private val _messages = MutableSharedFlow<CrewMessage>(extraBufferCapacity = 8)
  val messages = _messages.asSharedFlow()

  private data class SessionInfo(val name: String, val role: UserRole)

  private data class CoreSnapshot(
    val date: String,
    val employees: List<EmployeeEntity>,
    val groups: List<MainGroupEntity>,
    val tasks: List<TaskEntity>,
    val taskUsage: List<TaskUsageRow>,
    val attendance: List<AttendanceEntity>,
    val distributions: List<SubDistributionEntity> = emptyList(),
    val members: List<DistributionMemberEntity> = emptyList(),
    val session: SessionInfo? = null,
  )

  @OptIn(ExperimentalCoroutinesApi::class)
  val uiState: StateFlow<WorkforceUiState> =
    dateFlow
      .flatMapLatest { date ->
        combine(
          repository.observeEmployees(),
          repository.observeGroups(),
          repository.observeTasks(),
          repository.observeTaskUsage(),
          repository.observeAttendance(date),
        ) { employees, groups, tasks, usage, attendance ->
          CoreSnapshot(date, employees, groups, tasks, usage, attendance)
        }
          .combine(repository.observeDistributions(date)) { snap, distributions ->
            snap.copy(distributions = distributions)
          }
          .combine(repository.observeMembers(date)) { snap, members -> snap.copy(members = members) }
          .combine(sessionFlow) { snap, session -> snap.copy(session = session) }
          .combine(busyFlow) { snap, busy ->
            WorkforceUiState(
              isLoading = false,
              date = snap.date,
              employees = snap.employees,
              groups = snap.groups,
              tasks = snap.tasks,
              taskUsage = snap.taskUsage.associate { it.taskId to it.usageCount },
              attendance = snap.attendance,
              distributions = snap.distributions,
              members = snap.members,
              actorName = snap.session?.name.orEmpty(),
              role = snap.session?.role,
              isBusy = busy,
            )
          }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WorkforceUiState())

  fun setSession(session: UserSession) {
    sessionFlow.value = SessionInfo(session.name, session.role)
  }

  fun setLanguage(language: String) {
    languageFlow.value = language
  }

  fun setDate(date: String) {
    dateFlow.value = date
  }

  fun shiftDate(days: Int) {
    dateFlow.value = WorkDate.shift(dateFlow.value, days)
  }

  fun changes(employeeId: Long): Flow<List<EmployeeChangeLogEntity>> =
    repository.observeChanges(employeeId)

  fun saveEmployee(input: EmployeeInput, onResult: (String?) -> Unit = {}) {
    if (!isAdmin()) {
      onResult(errorText(WfError(WfErrorCode.NOT_ALLOWED)))
      return
    }
    viewModelScope.launch {
      busyFlow.value = true
      try {
        when (val result = repository.saveEmployee(input, actor())) {
          is WfResult.Ok -> {
            onResult(null)
            emit(strings()["Saved"])
          }
          is WfResult.Err -> onResult(errorText(result.error))
        }
      } finally {
        busyFlow.value = false
      }
    }
  }

  fun importEmployees(
    entries: List<EmployeeCsvEntry>,
    defaultSupervisorId: Long?,
    onResult: (String?, Int) -> Unit = { _, _ -> },
  ) {
    if (!isAdmin()) {
      onResult(errorText(WfError(WfErrorCode.NOT_ALLOWED)), 0)
      return
    }
    viewModelScope.launch {
      busyFlow.value = true
      try {
        when (val result = repository.importEmployees(entries, defaultSupervisorId, actor())) {
          is WfResult.Ok -> {
            onResult(null, result.value)
            emit(strings().format("Imported %1\$d employees", result.value))
          }
          is WfResult.Err -> onResult(errorText(result.error), 0)
        }
      } finally {
        busyFlow.value = false
      }
    }
  }

  fun changeJob(employeeId: Long, job: JobTitle, onResult: (String?) -> Unit = {}) {
    if (!isAdmin()) {
      onResult(errorText(WfError(WfErrorCode.NOT_ALLOWED)))
      return
    }
    viewModelScope.launch {
      busyFlow.value = true
      try {
        when (val result = repository.changeJob(employeeId, job, actor())) {
          is WfResult.Ok -> {
            onResult(null)
            emit(strings()["Saved"])
          }
          is WfResult.Err -> onResult(errorText(result.error))
        }
      } finally {
        busyFlow.value = false
      }
    }
  }

  fun changeSupervisor(employeeId: Long, supervisorId: Long, onResult: (String?) -> Unit = {}) {
    if (!isAdmin()) {
      onResult(errorText(WfError(WfErrorCode.NOT_ALLOWED)))
      return
    }
    viewModelScope.launch {
      busyFlow.value = true
      try {
        when (val result = repository.changeSupervisor(employeeId, supervisorId, actor())) {
          is WfResult.Ok -> {
            onResult(null)
            emit(strings()["Saved"])
          }
          is WfResult.Err -> onResult(errorText(result.error))
        }
      } finally {
        busyFlow.value = false
      }
    }
  }

  fun setEmployeeActive(employeeId: Long, active: Boolean, onResult: (String?) -> Unit = {}) {
    if (!isAdmin()) {
      onResult(errorText(WfError(WfErrorCode.NOT_ALLOWED)))
      return
    }
    viewModelScope.launch {
      busyFlow.value = true
      try {
        when (val result = repository.setEmployeeActive(employeeId, active, actor())) {
          is WfResult.Ok -> {
            onResult(null)
            emit(if (active) strings()["Activate"] else strings()["Deactivate"])
          }
          is WfResult.Err -> onResult(errorText(result.error))
        }
      } finally {
        busyFlow.value = false
      }
    }
  }

  fun moveEmployees(
    employeeIds: List<Long>,
    targetGroupId: Long,
    onResult: (String?, Int) -> Unit = { _, _ -> },
  ) {
    if (!isAdmin()) {
      onResult(errorText(WfError(WfErrorCode.NOT_ALLOWED)), 0)
      return
    }
    viewModelScope.launch {
      busyFlow.value = true
      try {
        when (val result = repository.moveEmployees(employeeIds, targetGroupId, actor())) {
          is WfResult.Ok -> {
            onResult(null, result.value)
            emit(strings().format("Moved %1\$d employees", result.value))
          }
          is WfResult.Err -> onResult(errorText(result.error), 0)
        }
      } finally {
        busyFlow.value = false
      }
    }
  }

  fun resetSupervisors(
    fromSupervisorId: Long,
    toSupervisorId: Long,
    onResult: (String?) -> Unit = {},
  ) {
    if (!isAdmin()) {
      onResult(errorText(WfError(WfErrorCode.NOT_ALLOWED)))
      return
    }
    viewModelScope.launch {
      busyFlow.value = true
      try {
        when (
          val result = repository.resetSupervisors(fromSupervisorId, toSupervisorId, actor())
        ) {
          is WfResult.Ok -> {
            onResult(null)
            emit(strings().format("Supervisors reset for %1\$d employees", result.value))
          }
          is WfResult.Err -> onResult(errorText(result.error))
        }
      } finally {
        busyFlow.value = false
      }
    }
  }

  fun saveGroup(
    input: GroupInput,
    moveSupervisor: Boolean = false,
    onResult: (WfError?) -> Unit = {},
  ) {
    if (!isAdmin()) {
      onResult(WfError(WfErrorCode.NOT_ALLOWED))
      return
    }
    viewModelScope.launch {
      busyFlow.value = true
      try {
        when (val result = repository.saveGroup(input, actor(), moveSupervisor)) {
          is WfResult.Ok -> {
            onResult(null)
            emit(strings()["Saved"])
          }
          is WfResult.Err -> onResult(result.error)
        }
      } finally {
        busyFlow.value = false
      }
    }
  }

  fun createGroupWithSupervisor(
    groupName: String,
    supervisorName: String,
    onResult: (WfError?) -> Unit = {},
  ) {
    if (!isAdmin()) {
      onResult(WfError(WfErrorCode.NOT_ALLOWED))
      return
    }
    viewModelScope.launch {
      busyFlow.value = true
      try {
        when (
          val result = repository.createGroupWithSupervisor(groupName, supervisorName, actor())
        ) {
          is WfResult.Ok -> {
            onResult(null)
            emit(strings()["Saved"])
          }
          is WfResult.Err -> onResult(result.error)
        }
      } finally {
        busyFlow.value = false
      }
    }
  }

  fun setGroupActive(groupId: Long, active: Boolean, onResult: (String?) -> Unit = {}) {
    if (!isAdmin()) {
      onResult(errorText(WfError(WfErrorCode.NOT_ALLOWED)))
      return
    }
    viewModelScope.launch {
      busyFlow.value = true
      try {
        when (val result = repository.setGroupActive(groupId, active)) {
          is WfResult.Ok -> {
            onResult(null)
            emit(strings()["Saved"])
          }
          is WfResult.Err -> onResult(errorText(result.error))
        }
      } finally {
        busyFlow.value = false
      }
    }
  }

  fun saveTask(input: TaskInput, onResult: (String?) -> Unit = {}) {
    if (!isAdmin()) {
      onResult(errorText(WfError(WfErrorCode.NOT_ALLOWED)))
      return
    }
    viewModelScope.launch {
      busyFlow.value = true
      try {
        when (val result = repository.saveTask(input)) {
          is WfResult.Ok -> {
            onResult(null)
            emit(strings()["Saved"])
          }
          is WfResult.Err -> onResult(errorText(result.error))
        }
      } finally {
        busyFlow.value = false
      }
    }
  }

  fun setTaskActive(taskId: Long, active: Boolean, onResult: (String?) -> Unit = {}) {
    if (!isAdmin()) {
      onResult(errorText(WfError(WfErrorCode.NOT_ALLOWED)))
      return
    }
    viewModelScope.launch {
      busyFlow.value = true
      try {
        when (val result = repository.setTaskActive(taskId, active)) {
          is WfResult.Ok -> {
            onResult(null)
            emit(strings()["Saved"])
          }
          is WfResult.Err -> onResult(errorText(result.error))
        }
      } finally {
        busyFlow.value = false
      }
    }
  }

  fun recordAttendance(
    groupId: Long,
    status: AttendanceStatus,
    presentCount: Int,
    notes: String?,
    clearExistingDistributions: Boolean = false,
    onResult: (WfError?) -> Unit = {},
  ) {
    val group = uiState.value.groups.firstOrNull { it.id == groupId }
    if (group == null || !uiState.value.canManage(group)) {
      onResult(WfError(WfErrorCode.NOT_ALLOWED))
      return
    }
    viewModelScope.launch {
      busyFlow.value = true
      try {
        val result =
          repository.recordAttendance(
            groupId,
            dateFlow.value,
            status,
            presentCount,
            notes,
            actor(),
            clearExistingDistributions,
          )
        when (result) {
          is WfResult.Ok -> {
            onResult(null)
            emit(strings()["Saved"])
          }
          is WfResult.Err -> onResult(result.error)
        }
      } finally {
        busyFlow.value = false
      }
    }
  }

  fun clearAttendance(groupId: Long, onResult: (String?) -> Unit = {}) {
    val group = uiState.value.groups.firstOrNull { it.id == groupId }
    if (group == null || !uiState.value.canManage(group)) {
      onResult(errorText(WfError(WfErrorCode.NOT_ALLOWED)))
      return
    }
    viewModelScope.launch {
      busyFlow.value = true
      try {
        val result = repository.clearAttendance(groupId, dateFlow.value)
        when (result) {
          is WfResult.Ok -> {
            onResult(null)
            emit(strings()["Saved"])
          }
          is WfResult.Err -> onResult(errorText(result.error))
        }
      } finally {
        busyFlow.value = false
      }
    }
  }

  fun saveDistribution(
    groupId: Long,
    drafts: List<SubDistributionDraft>,
    onResult: (DistributionSaveOutcome) -> Unit,
  ) {
    val group = uiState.value.groups.firstOrNull { it.id == groupId }
    if (group == null || !uiState.value.canManage(group)) {
      onResult(DistributionSaveOutcome(error = errorText(WfError(WfErrorCode.NOT_ALLOWED))))
      return
    }
    viewModelScope.launch {
      busyFlow.value = true
      try {
        when (val result = repository.saveDistribution(groupId, dateFlow.value, drafts, actor())) {
          is WfResult.Ok -> {
            val warning =
              if (result.warning?.code == com.example.workforce.domain.WfWarningCode.PLAN_MISMATCH) {
                strings()["Planned differs from attendance"]
              } else {
                null
              }
            val savedDrafts =
              result.value.subs.map { sub ->
                SubDistributionDraft(
                  key = sub.id,
                  taskId = sub.taskId,
                  plannedCount = sub.plannedCount,
                  notes = sub.notes.orEmpty(),
                  members =
                    result.value.members.filter { it.subDistributionId == sub.id }
                      .sortedBy { it.sortOrder }
                      .map { com.example.workforce.domain.MemberDraft(it.employeeId, it.adHocName) },
                )
              }
            onResult(DistributionSaveOutcome(warning = warning, savedDrafts = savedDrafts))
            emit(strings()["Saved"])
          }
          is WfResult.Err ->
            onResult(DistributionSaveOutcome(error = errorText(result.error)))
        }
      } finally {
        busyFlow.value = false
      }
    }
  }

  fun export(kind: CrewExportKind, groupId: Long? = null, share: Boolean = false) {
    val snapshot = uiState.value
    if (!canExport(snapshot, groupId)) {
      viewModelScope.launch { emit(strings()["You do not have permission"]) }
      return
    }
    viewModelScope.launch {
      busyFlow.value = true
      try {
        val reports = reportsFor(snapshot, groupId)
        if (reports.isEmpty()) {
          emit(strings()["No groups for this day"])
          return@launch
        }
        val language = languageFlow.value
        val (mime, extension, fileType, bytes) =
          withContext(Dispatchers.IO) {
            when (kind) {
              CrewExportKind.GROUP_PDF ->
                Quad(
                  "application/pdf",
                  "pdf",
                  "WORKFORCE_PDF",
                  pdfGenerator.generateGroupPdf(reports.first(), language),
                )
              CrewExportKind.GROUP_IMAGE ->
                Quad(
                  "image/png",
                  "png",
                  "WORKFORCE_IMAGE",
                  pdfGenerator.generateGroupPng(reports.first(), language),
                )
              CrewExportKind.DAY_PDF ->
                Quad(
                  "application/pdf",
                  "pdf",
                  "WORKFORCE_PDF",
                  pdfGenerator.generateDayPdf(reports, snapshot.date, language),
                )
              CrewExportKind.DAY_ZIP ->
                Quad(
                  "application/zip",
                  "zip",
                  "WORKFORCE_ZIP",
                  pdfGenerator.generateDayZip(reports, snapshot.date, language),
                )
            }
          }
        val group = groupId?.let { id -> snapshot.groups.firstOrNull { it.id == id } }
        val title =
          group?.let { strings().format("Group report · %1\$s", it.name) } ?: strings()["Daily report"]
        val scope = group?.let { "Group${it.id}" } ?: "AllGroups"
        val fileName = "Crew_${scope}_${WorkDate.fileStamp(snapshot.date)}.$extension"
        val stored =
          storage.saveBytesToPhoneStorage(
            bytes = bytes,
            fileName = fileName,
            mimeType = mime,
            title = title,
            fileType = fileType,
            block = "Workforce",
            row = 0,
            overwriteExisting = kind == CrewExportKind.DAY_PDF || kind == CrewExportKind.DAY_ZIP,
          )
        if (share) storage.shareFileUri(stored.shareUri, mime, title)
        else emit(strings()["Saved to phone"])
      } catch (error: Exception) {
        emit(strings()["Export failed"])
      } finally {
        busyFlow.value = false
      }
    }
  }

  private data class Quad(
    val mime: String,
    val extension: String,
    val fileType: String,
    val bytes: ByteArray,
  )

  private fun reportsFor(snapshot: WorkforceUiState, onlyGroupId: Long?): List<ReportGroup> {
    val groups =
      snapshot.groups.filter { group ->
        when {
          onlyGroupId != null -> group.id == onlyGroupId
          group.isActive -> true
          else ->
            snapshot.attendance.any { it.mainGroupId == group.id } ||
              snapshot.distributions.any { it.mainGroupId == group.id }
        }
      }
    if (snapshot.role == UserRole.SUPERVISOR) {
      val supervisorId = snapshot.supervisorId ?: return emptyList()
      return groups
        .filter { it.supervisorId == supervisorId }
        .map { group ->
          WorkforceReportBuilder.build(
            group,
            snapshot.date,
            snapshot.employees,
            snapshot.tasks,
            snapshot.attendance,
            snapshot.distributions,
            snapshot.members,
          )
        }
    }
    return groups.map { group ->
      WorkforceReportBuilder.build(
        group,
        snapshot.date,
        snapshot.employees,
        snapshot.tasks,
        snapshot.attendance,
        snapshot.distributions,
        snapshot.members,
      )
    }
  }

  private fun canExport(snapshot: WorkforceUiState, groupId: Long?): Boolean =
    when (snapshot.role) {
      UserRole.ENGINEER, UserRole.TECHNICIAN -> true
      UserRole.SUPERVISOR -> {
        val supervisorId = snapshot.supervisorId ?: return false
        groupId == null || snapshot.groups.any { it.id == groupId && it.supervisorId == supervisorId }
      }
      null -> false
    }

  private fun isAdmin(): Boolean = uiState.value.role == UserRole.ENGINEER

  private fun actor(): String = uiState.value.actorName.ifBlank { "—" }

  private fun strings() = stringsFor(languageFlow.value)

  fun localizeError(error: WfError): String = errorText(error)

  private fun errorText(error: WfError): String {
    val strings = strings()
    return when (error.code) {
      WfErrorCode.NAME_REQUIRED -> strings["Name is required"]
      WfErrorCode.EMPLOYEE_NOT_FOUND -> strings["Employee not found"]
      WfErrorCode.EMPLOYEE_DUPLICATE -> strings["Employee name is duplicated in the import file"]
      WfErrorCode.IMPORT_EMPTY -> strings["No valid employee rows in the file"]
      WfErrorCode.SUPERVISOR_REQUIRED ->
        strings["Supervisor is required for workers and technicians"]
      WfErrorCode.SUPERVISOR_INVALID -> strings["Choose a valid supervisor"]
      WfErrorCode.SUPERVISOR_GROUP_REQUIRED ->
        strings["Supervisor must be linked to an active group"]
      WfErrorCode.SUPERVISOR_HAS_GROUP -> strings["This supervisor leads a group"]
      WfErrorCode.GROUP_NOT_FOUND -> strings["Group not found"]
      WfErrorCode.GROUP_INACTIVE -> strings["Group is inactive"]
      WfErrorCode.GROUP_NAME_REQUIRED -> strings["Group name is required"]
      WfErrorCode.GROUP_NAME_TAKEN ->
        strings.format("Group name is already used (%1\$s)", error.args.firstOrNull().orEmpty())
      WfErrorCode.TASK_NAME_TAKEN ->
        strings.format("Task name is already used (%1\$s)", error.args.firstOrNull().orEmpty())
      WfErrorCode.SUPERVISOR_ALREADY_LEADS ->
        strings.format("This supervisor already leads (%1\$s)", error.args.firstOrNull().orEmpty())
      WfErrorCode.TASK_NOT_FOUND -> strings["Task not found"]
      WfErrorCode.TASK_INACTIVE -> strings["Task is inactive"]
      WfErrorCode.COUNT_POSITIVE -> strings["Count must be greater than zero"]
      WfErrorCode.ATTENDANCE_REQUIRED -> strings["Record attendance before distributing"]
      WfErrorCode.ATTENDANCE_COUNT_INVALID -> strings["Present count is invalid"]
      WfErrorCode.DISTRIBUTIONS_EXIST -> strings["Distributions exist for this group"]
      WfErrorCode.MEMBER_INVALID -> strings["Member is invalid"]
      WfErrorCode.MEMBER_INACTIVE -> strings["Employee is inactive"]
      WfErrorCode.MEMBER_OUTSIDE_GROUP -> strings["This employee is not in this group"]
      WfErrorCode.MEMBER_DUPLICATE -> strings["Employee is already added"]
      WfErrorCode.MEMBER_USED_ELSEWHERE ->
        if (error.args.size >= 2) {
          strings.format("%1\$s is used today in %2\$s", error.args[0], error.args[1])
        } else {
          strings["Used in another distribution"]
        }
      WfErrorCode.SUPERVISOR_SELECTION -> strings["Choose a valid supervisor"]
      WfErrorCode.EMPLOYEE_IS_SUPERVISOR -> strings["Employee is a supervisor"]
      WfErrorCode.NOT_ALLOWED -> strings["You do not have permission"]
    }
  }

  private suspend fun emit(text: String) {
    _messages.emit(CrewMessage(text, isError = false))
  }

  private fun changeTypeLabel(type: EmployeeChangeType, language: String): String {
    val strings = stringsFor(language)
    return when (type) {
      EmployeeChangeType.CREATED -> strings["Created"]
      EmployeeChangeType.JOB_TITLE -> strings["Job title"]
      EmployeeChangeType.SUPERVISOR -> strings["Supervisor"]
      EmployeeChangeType.GROUP -> strings["Group"]
      EmployeeChangeType.NAME -> strings["Name"]
      EmployeeChangeType.STATUS -> strings["Status"]
    }
  }
}