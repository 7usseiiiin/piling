package com.example.workforce.data

import androidx.room.withTransaction
import com.example.workforce.domain.EmployeeCsvEntry
import com.example.workforce.domain.EmployeeInput
import com.example.workforce.domain.GroupInput
import com.example.workforce.domain.MemberDraft
import com.example.workforce.domain.SubDistributionDraft
import com.example.workforce.domain.TaskInput
import com.example.workforce.domain.WfError
import com.example.workforce.domain.WfErrorCode
import com.example.workforce.domain.WfResult
import com.example.workforce.domain.WfWarning
import com.example.workforce.domain.WfWarningCode
import com.example.workforce.domain.WorkforceLogic
import com.example.workforce.domain.WorkforceNames

data class SavedDistribution(
  val subs: List<SubDistributionEntity>,
  val members: List<DistributionMemberEntity>,
  val plannedTotal: Int,
)

class WorkforceRepository(private val db: WorkforceDatabase) {
  private val dao = db.workforceDao()

  fun observeEmployees() = dao.observeEmployees()

  fun observeGroups() = dao.observeGroups()

  fun observeTasks() = dao.observeTasks()

  fun observeTaskUsage() = dao.observeTaskUsage()

  fun observeAttendance(workDate: String) = dao.observeAttendance(workDate)

  fun observeDistributions(workDate: String) = dao.observeDistributions(workDate)

  fun observeMembers(workDate: String) = dao.observeMembersForDate(workDate)

  fun observeChanges(employeeId: Long) = dao.observeChanges(employeeId)

  suspend fun saveEmployee(input: EmployeeInput, actor: String): WfResult<Long> {
    val name = input.name.trim()
    if (name.isEmpty()) return err(WfErrorCode.NAME_REQUIRED)

    val existing = if (input.id > 0) dao.employeeById(input.id) else null
    if (input.id > 0 && existing == null) return err(WfErrorCode.EMPLOYEE_NOT_FOUND)

    if (existing != null &&
      existing.jobTitle == JobTitle.SUPERVISOR &&
      input.jobTitle != JobTitle.SUPERVISOR &&
      dao.groupBySupervisor(existing.id) != null
    ) {
      return err(WfErrorCode.SUPERVISOR_HAS_GROUP)
    }

    val supervisor =
      if (input.jobTitle.isFieldWorker) {
        when (val result = fieldSupervisor(input.supervisorId)) {
          is WfResult.Ok -> result.value
          is WfResult.Err -> return result
        }
      } else {
        null
      }
    val supervisorId = supervisor?.id

    var mainGroupId: Long? = null
    if (input.jobTitle == JobTitle.ENGINEER && input.mainGroupId != null) {
      val group = dao.groupById(input.mainGroupId)
      if (group == null) return err(WfErrorCode.GROUP_NOT_FOUND)
      if (!group.isActive && existing?.mainGroupId != group.id) {
        return err(WfErrorCode.GROUP_INACTIVE)
      }
      mainGroupId = group.id
    }

    val oldSupervisorName =
      existing?.supervisorId?.let { dao.employeeById(it)?.name }.orEmpty()
    val newSupervisorName = supervisorId?.let { dao.employeeById(it)?.name }.orEmpty()
    val oldGroupName =
      existing?.mainGroupId?.let { dao.groupById(it)?.name }
        ?: existing?.supervisorId?.let { sup -> dao.groupBySupervisor(sup)?.name }
    val newGroupName =
      when {
        mainGroupId != null -> dao.groupById(mainGroupId)?.name
        supervisorId != null -> dao.groupBySupervisor(supervisorId)?.name
        else -> null
      }

    val updated =
      EmployeeEntity(
        id = existing?.id ?: 0,
        employeeNumber = input.employeeNumber?.trim()?.takeIf { it.isNotEmpty() },
        name = name,
        jobTitle = input.jobTitle,
        supervisorId = supervisorId,
        mainGroupId = mainGroupId,
        phone = input.phone?.trim()?.takeIf { it.isNotEmpty() },
        nationalId = input.nationalId?.trim()?.takeIf { it.isNotEmpty() },
        isActive = input.isActive,
        notes = input.notes?.trim()?.takeIf { it.isNotEmpty() },
        createdAt = existing?.createdAt ?: System.currentTimeMillis(),
      )

    val stamp = System.currentTimeMillis()
    val safeActor = actor.ifBlank { "—" }
    val id =
      db.withTransaction {
        val employeeId =
          if (existing == null) {
            dao.insertEmployee(updated)
          } else {
            dao.updateEmployee(updated)
            existing.id
          }
        if (existing != null) {
          if (existing.name != name) {
            dao.insertChange(
              log(employeeId, EmployeeChangeType.NAME, existing.name, name, safeActor, stamp)
            )
          }
          if (existing.jobTitle != updated.jobTitle) {
            dao.insertChange(
              log(
                employeeId,
                EmployeeChangeType.JOB_TITLE,
                existing.jobTitle.key,
                updated.jobTitle.key,
                safeActor,
                stamp,
              )
            )
          }
          if (existing.supervisorId != updated.supervisorId) {
            dao.insertChange(
              log(
                employeeId,
                EmployeeChangeType.SUPERVISOR,
                oldSupervisorName,
                newSupervisorName,
                safeActor,
                stamp,
              )
            )
          }
          if (existing.mainGroupId != updated.mainGroupId) {
            dao.insertChange(
              log(
                employeeId,
                EmployeeChangeType.GROUP,
                oldGroupName.orEmpty(),
                newGroupName.orEmpty(),
                safeActor,
                stamp,
              )
            )
          } else if (existing.supervisorId != updated.supervisorId &&
            oldGroupName != newGroupName
          ) {
            dao.insertChange(
              log(
                employeeId,
                EmployeeChangeType.GROUP,
                oldGroupName.orEmpty(),
                newGroupName.orEmpty(),
                safeActor,
                stamp,
              )
            )
          }
          if (existing.isActive != updated.isActive) {
            dao.insertChange(
              log(
                employeeId,
                EmployeeChangeType.STATUS,
                if (existing.isActive) "active" else "inactive",
                if (updated.isActive) "active" else "inactive",
                safeActor,
                stamp,
              )
            )
          }
        } else {
          dao.insertChange(
            log(employeeId, EmployeeChangeType.CREATED, null, updated.jobTitle.key, safeActor, stamp)
          )
        }
        employeeId
      }
    return WfResult.Ok(id)
  }

  suspend fun importEmployees(
    entries: List<EmployeeCsvEntry>,
    defaultSupervisorId: Long?,
    actor: String,
  ): WfResult<Int> {
    if (entries.isEmpty()) return err(WfErrorCode.IMPORT_EMPTY)
    if (entries.any { it.name.isBlank() }) return err(WfErrorCode.NAME_REQUIRED)
    val seenNames = mutableSetOf<String>()
    entries.forEach { entry ->
      val name = entry.name.trim()
      if (!seenNames.add(WorkforceNames.key(name))) {
        return WfResult.Err(WfError(WfErrorCode.EMPLOYEE_DUPLICATE, listOf(name)))
      }
    }

    val supervisor =
      if (entries.any { it.jobTitle.isFieldWorker }) {
        when (val result = fieldSupervisor(defaultSupervisorId)) {
          is WfResult.Ok -> result.value
          is WfResult.Err -> return result
        }
      } else {
        null
      }

    val stamp = System.currentTimeMillis()
    val safeActor = actor.ifBlank { "—" }
    db.withTransaction {
      entries.forEach { entry ->
        val employeeId =
          dao.insertEmployee(
            EmployeeEntity(
              name = entry.name.trim(),
              jobTitle = entry.jobTitle,
              supervisorId = if (entry.jobTitle.isFieldWorker) supervisor?.id else null,
              phone = entry.phone?.trim()?.take(30)?.takeIf { it.isNotEmpty() },
              isActive = true,
              createdAt = stamp,
            )
          )
        dao.insertChange(
          log(employeeId, EmployeeChangeType.CREATED, null, entry.jobTitle.key, safeActor, stamp)
            .copy(reason = "CSV import")
        )
      }
    }
    return WfResult.Ok(entries.size)
  }

  suspend fun changeJob(employeeId: Long, newJob: JobTitle, actor: String): WfResult<Long> {
    val employee = dao.employeeById(employeeId) ?: return err(WfErrorCode.EMPLOYEE_NOT_FOUND)
    if (employee.jobTitle == newJob) return WfResult.Ok(employeeId)
    if (employee.jobTitle == JobTitle.SUPERVISOR &&
      newJob != JobTitle.SUPERVISOR &&
      dao.groupBySupervisor(employee.id) != null
    ) {
      return err(WfErrorCode.SUPERVISOR_HAS_GROUP)
    }
    if (newJob.isFieldWorker && employee.supervisorId == null) {
      return err(WfErrorCode.SUPERVISOR_REQUIRED)
    }
    return saveEmployee(
      EmployeeInput(
        id = employee.id,
        name = employee.name,
        jobTitle = newJob,
        employeeNumber = employee.employeeNumber,
        supervisorId = if (newJob.isFieldWorker) employee.supervisorId else null,
        mainGroupId = if (newJob == JobTitle.ENGINEER) employee.mainGroupId else null,
        phone = employee.phone,
        nationalId = employee.nationalId,
        notes = employee.notes,
        isActive = employee.isActive,
      ),
      actor,
    )
  }

  suspend fun changeSupervisor(
    employeeId: Long,
    supervisorId: Long,
    actor: String,
  ): WfResult<Long> {
    val employee = dao.employeeById(employeeId) ?: return err(WfErrorCode.EMPLOYEE_NOT_FOUND)
    if (!employee.jobTitle.isFieldWorker) return err(WfErrorCode.SUPERVISOR_SELECTION)
    return saveEmployee(
      EmployeeInput(
        id = employee.id,
        name = employee.name,
        jobTitle = employee.jobTitle,
        employeeNumber = employee.employeeNumber,
        supervisorId = supervisorId,
        phone = employee.phone,
        nationalId = employee.nationalId,
        notes = employee.notes,
        isActive = employee.isActive,
      ),
      actor,
    )
  }

  suspend fun setEmployeeActive(
    employeeId: Long,
    active: Boolean,
    actor: String,
  ): WfResult<Long> {
    val employee = dao.employeeById(employeeId) ?: return err(WfErrorCode.EMPLOYEE_NOT_FOUND)
    return saveEmployee(
      EmployeeInput(
        id = employee.id,
        name = employee.name,
        jobTitle = employee.jobTitle,
        employeeNumber = employee.employeeNumber,
        supervisorId = employee.supervisorId,
        mainGroupId = employee.mainGroupId,
        phone = employee.phone,
        nationalId = employee.nationalId,
        notes = employee.notes,
        isActive = active,
      ),
      actor,
    )
  }

  suspend fun moveEmployees(
    employeeIds: List<Long>,
    targetGroupId: Long,
    actor: String,
  ): WfResult<Int> {
    if (employeeIds.isEmpty()) return WfResult.Ok(0)
    val target = dao.groupById(targetGroupId) ?: return err(WfErrorCode.GROUP_NOT_FOUND)
    if (!target.isActive) return err(WfErrorCode.GROUP_INACTIVE)
    val employees = employeeIds.distinct().mapNotNull { dao.employeeById(it) }
    val supervisor =
      if (employees.any { it.jobTitle.isFieldWorker }) {
        val supervisorId = target.supervisorId ?: return err(WfErrorCode.SUPERVISOR_REQUIRED)
        val found = dao.employeeById(supervisorId) ?: return err(WfErrorCode.SUPERVISOR_INVALID)
        if (!found.isActive || found.jobTitle != JobTitle.SUPERVISOR) {
          return err(WfErrorCode.SUPERVISOR_INVALID)
        }
        found
      } else null

    val supervisorEmployee = employees.firstOrNull { it.jobTitle == JobTitle.SUPERVISOR }
    if (supervisorEmployee != null) {
      return WfResult.Err(
        WfError(WfErrorCode.EMPLOYEE_IS_SUPERVISOR, listOf(supervisorEmployee.name))
      )
    }

    val stamp = System.currentTimeMillis()
    val safeActor = actor.ifBlank { "—" }
    var moved = 0
    db.withTransaction {
      employees.forEach { employee ->
        val oldGroupName =
          when {
            employee.jobTitle.isFieldWorker ->
              employee.supervisorId?.let { dao.groupBySupervisor(it)?.name }
            employee.jobTitle == JobTitle.ENGINEER ->
              employee.mainGroupId?.let { dao.groupById(it)?.name }
            else -> null
          }
        when (employee.jobTitle) {
          JobTitle.WORKER,
          JobTitle.TECHNICIAN -> {
            if (supervisor != null && employee.supervisorId != supervisor.id) {
              dao.setSupervisor(employee.id, supervisor.id)
              dao.insertChange(
                log(
                  employee.id,
                  EmployeeChangeType.SUPERVISOR,
                  employee.supervisorId?.let { dao.employeeById(it)?.name }.orEmpty(),
                  supervisor.name,
                  safeActor,
                  stamp,
                )
              )
              dao.insertChange(
                log(
                  employee.id,
                  EmployeeChangeType.GROUP,
                  oldGroupName.orEmpty(),
                  target.name,
                  safeActor,
                  stamp,
                )
              )
              moved++
            }
          }
          JobTitle.ENGINEER -> {
            if (employee.mainGroupId != target.id) {
              dao.setEngineerGroup(employee.id, target.id)
              dao.insertChange(
                log(
                  employee.id,
                  EmployeeChangeType.GROUP,
                  oldGroupName.orEmpty(),
                  target.name,
                  safeActor,
                  stamp,
                )
              )
              moved++
            }
          }
          JobTitle.SUPERVISOR -> Unit
        }
      }
    }
    return WfResult.Ok(moved)
  }

  suspend fun resetSupervisors(
    fromSupervisorId: Long,
    toSupervisorId: Long,
    actor: String,
  ): WfResult<Int> {
    if (fromSupervisorId == toSupervisorId) return err(WfErrorCode.SUPERVISOR_SELECTION)
    val from = dao.employeeById(fromSupervisorId) ?: return err(WfErrorCode.SUPERVISOR_INVALID)
    val to = dao.employeeById(toSupervisorId) ?: return err(WfErrorCode.SUPERVISOR_INVALID)
    if (from.jobTitle != JobTitle.SUPERVISOR || to.jobTitle != JobTitle.SUPERVISOR) {
      return err(WfErrorCode.SUPERVISOR_INVALID)
    }
    if (!to.isActive) return err(WfErrorCode.SUPERVISOR_INVALID)
    if (dao.groupBySupervisor(toSupervisorId)?.isActive != true) {
      return err(WfErrorCode.SUPERVISOR_GROUP_REQUIRED)
    }
    val crew = dao.crewOfSupervisor(fromSupervisorId)
    val oldGroupName = dao.groupBySupervisor(fromSupervisorId)?.name.orEmpty()
    val newGroupName = dao.groupBySupervisor(toSupervisorId)?.name.orEmpty()
    val stamp = System.currentTimeMillis()
    val safeActor = actor.ifBlank { "—" }
    db.withTransaction {
      crew.forEach { employee ->
        dao.setSupervisor(employee.id, toSupervisorId)
        dao.insertChange(
          log(
            employee.id,
            EmployeeChangeType.SUPERVISOR,
            from.name,
            to.name,
            safeActor,
            stamp,
          )
        )
        dao.insertChange(
          log(
            employee.id,
            EmployeeChangeType.GROUP,
            oldGroupName,
            newGroupName,
            safeActor,
            stamp,
          )
        )
      }
    }
    return WfResult.Ok(crew.size)
  }

  suspend fun saveGroup(
    input: GroupInput,
    actor: String,
    moveSupervisor: Boolean = false,
  ): WfResult<Long> {
    val name = input.name.trim()
    if (name.isEmpty()) return err(WfErrorCode.GROUP_NAME_REQUIRED)
    val nameKey = WorkforceNames.key(name)
    val duplicate = dao.groupByNameKey(nameKey, input.id)
    if (duplicate != null) {
      return WfResult.Err(WfError(WfErrorCode.GROUP_NAME_TAKEN, listOf(duplicate.name)))
    }

    var supervisor: EmployeeEntity? = null
    if (input.supervisorId != null) {
      supervisor = dao.employeeById(input.supervisorId) ?: return err(WfErrorCode.SUPERVISOR_INVALID)
      if (!supervisor.isActive || supervisor.jobTitle != JobTitle.SUPERVISOR) {
        return err(WfErrorCode.SUPERVISOR_INVALID)
      }
    }

    val convoy = supervisor?.let { dao.groupBySupervisor(it.id) }
    if (convoy != null && convoy.id != input.id && !moveSupervisor) {
      return WfResult.Err(
        WfError(WfErrorCode.SUPERVISOR_ALREADY_LEADS, listOf(convoy.name))
      )
    }

    val existing = if (input.id > 0) dao.groupById(input.id) else null
    if (input.id > 0 && existing == null) return err(WfErrorCode.GROUP_NOT_FOUND)

    val id =
      db.withTransaction {
        if (convoy != null && convoy.id != input.id) {
          dao.updateGroup(convoy.copy(supervisorId = null))
        }
        if (existing == null) {
          val order = input.sortOrder ?: (dao.maxGroupSortOrder() + 1)
          dao.insertGroup(
            MainGroupEntity(
              name = name,
              nameKey = nameKey,
              supervisorId = supervisor?.id,
              isActive = true,
              sortOrder = order,
            )
          )
        } else {
          dao.updateGroup(
            existing.copy(
              name = name,
              nameKey = nameKey,
              supervisorId = supervisor?.id,
              sortOrder = input.sortOrder ?: existing.sortOrder,
            )
          )
          existing.id
        }
      }
    return WfResult.Ok(id)
  }

  suspend fun createGroupWithSupervisor(
    groupName: String,
    supervisorName: String,
    actor: String,
  ): WfResult<Long> {
    val trimmedGroup = groupName.trim()
    if (trimmedGroup.isEmpty()) return err(WfErrorCode.GROUP_NAME_REQUIRED)
    val key = WorkforceNames.key(trimmedGroup)
    dao.groupByNameKey(key)?.let {
      return WfResult.Err(WfError(WfErrorCode.GROUP_NAME_TAKEN, listOf(it.name)))
    }
    val trimmedSupervisor = supervisorName.trim()
    if (trimmedSupervisor.isEmpty()) {
      return saveGroup(GroupInput(name = trimmedGroup), actor)
    }
    return db.withTransaction {
      val stamp = System.currentTimeMillis()
      val supervisorId =
        dao.insertEmployee(
          EmployeeEntity(
            name = trimmedSupervisor,
            jobTitle = JobTitle.SUPERVISOR,
            isActive = true,
            createdAt = stamp,
          )
        )
      dao.insertChange(
        log(
          supervisorId,
          EmployeeChangeType.CREATED,
          null,
          JobTitle.SUPERVISOR.key,
          actor.ifBlank { "—" },
          stamp,
        )
      )
      val groupId =
        dao.insertGroup(
          MainGroupEntity(
            name = trimmedGroup,
            nameKey = key,
            supervisorId = supervisorId,
            sortOrder = dao.maxGroupSortOrder() + 1,
          )
        )
      WfResult.Ok(groupId)
    }
  }

  suspend fun setGroupActive(groupId: Long, active: Boolean): WfResult<Long> {
    val group = dao.groupById(groupId) ?: return err(WfErrorCode.GROUP_NOT_FOUND)
    db.withTransaction {
      dao.updateGroup(
        group.copy(
          isActive = active,
          supervisorId = if (active) group.supervisorId else null,
        )
      )
    }
    return WfResult.Ok(groupId)
  }

  suspend fun saveTask(input: TaskInput): WfResult<Long> {
    val name = input.name.trim()
    if (name.isEmpty()) return err(WfErrorCode.NAME_REQUIRED)
    val key = WorkforceNames.key(name)
    dao.taskByNameKey(key, input.id)?.let {
      return WfResult.Err(WfError(WfErrorCode.TASK_NAME_TAKEN, listOf(it.name)))
    }
    val existing = if (input.id > 0) dao.taskById(input.id) else null
    if (input.id > 0 && existing == null) return err(WfErrorCode.TASK_NOT_FOUND)
    val id =
      if (existing == null) {
        dao.insertTask(
          TaskEntity(
            name = name,
            nameKey = key,
            code = input.code?.trim()?.takeIf { it.isNotEmpty() },
            isActive = true,
            sortOrder = input.sortOrder ?: (dao.maxTaskSortOrder() + 1),
          )
        )
      } else {
        dao.updateTask(
          existing.copy(
            name = name,
            nameKey = key,
            code = input.code?.trim()?.takeIf { it.isNotEmpty() },
            isActive = input.isActive,
            sortOrder = input.sortOrder ?: existing.sortOrder,
          )
        )
        existing.id
      }
    return WfResult.Ok(id)
  }

  suspend fun setTaskActive(taskId: Long, active: Boolean): WfResult<Long> {
    val task = dao.taskById(taskId) ?: return err(WfErrorCode.TASK_NOT_FOUND)
    dao.updateTask(task.copy(isActive = active))
    return WfResult.Ok(taskId)
  }

  suspend fun recordAttendance(
    groupId: Long,
    workDate: String,
    status: AttendanceStatus,
    presentCount: Int,
    notes: String?,
    actor: String,
    clearExistingDistributions: Boolean = false,
  ): WfResult<Unit> {
    val group = dao.groupById(groupId) ?: return err(WfErrorCode.GROUP_NOT_FOUND)
    if (!group.isActive) return err(WfErrorCode.GROUP_INACTIVE)
    val count =
      if (status == AttendanceStatus.PRESENT) {
        if (presentCount <= 0 || presentCount > 9999) {
          return err(WfErrorCode.ATTENDANCE_COUNT_INVALID)
        }
        presentCount
      } else {
        0
      }
    val existing = dao.attendanceFor(groupId, workDate)
    if (status == AttendanceStatus.NOT_ATTENDING && !clearExistingDistributions) {
      val planned = dao.plannedTotal(groupId, workDate)
      val subs = dao.distributionsForGroup(groupId, workDate)
      if (planned > 0 || subs.isNotEmpty()) return err(WfErrorCode.DISTRIBUTIONS_EXIST)
    }
    db.withTransaction {
      if (status == AttendanceStatus.NOT_ATTENDING) {
        dao.deleteMembersForGroup(groupId, workDate)
        dao.deleteDistributionForGroup(groupId, workDate)
      }
      val now = System.currentTimeMillis()
      dao.upsertAttendance(
        AttendanceEntity(
          id = existing?.id ?: 0,
          mainGroupId = groupId,
          workDate = workDate,
          status = status,
          presentCount = count,
          notes = notes?.trim()?.takeIf { it.isNotEmpty() },
          createdBy = existing?.createdBy ?: actor.ifBlank { "—" },
          createdAt = existing?.createdAt ?: now,
          updatedAt = now,
        )
      )
    }
    return WfResult.Ok(Unit)
  }

  suspend fun clearAttendance(groupId: Long, workDate: String): WfResult<Unit> {
    dao.attendanceFor(groupId, workDate) ?: return WfResult.Ok(Unit)
    db.withTransaction {
      dao.deleteMembersForGroup(groupId, workDate)
      dao.deleteDistributionForGroup(groupId, workDate)
      dao.deleteAttendance(groupId, workDate)
    }
    return WfResult.Ok(Unit)
  }

  suspend fun saveDistribution(
    groupId: Long,
    workDate: String,
    subs: List<SubDistributionDraft>,
    actor: String,
  ): WfResult<SavedDistribution> {
    val group = dao.groupById(groupId) ?: return err(WfErrorCode.GROUP_NOT_FOUND)
    if (!group.isActive) return err(WfErrorCode.GROUP_INACTIVE)
    val attendance = dao.attendanceFor(groupId, workDate) ?: return err(WfErrorCode.ATTENDANCE_REQUIRED)
    if (attendance.status != AttendanceStatus.PRESENT) {
      return err(WfErrorCode.ATTENDANCE_REQUIRED)
    }

    val tasks = dao.tasksOnce().associateBy { it.id }
    val employees = dao.employeesOnce().associateBy { it.id }
    val seenEmployees = mutableSetOf<Long>()
    val seenMemberNames = mutableSetOf<String>()

    subs.forEach { sub ->
      if (sub.taskId == null) return err(WfErrorCode.TASK_NOT_FOUND)
      val task = tasks[sub.taskId] ?: return err(WfErrorCode.TASK_NOT_FOUND)
      if (!task.isActive) return err(WfErrorCode.TASK_INACTIVE)
      if (sub.plannedCount <= 0) return err(WfErrorCode.COUNT_POSITIVE)
      sub.members.forEach { member ->
        val adHocName = member.adHocName?.trim()
        if (member.employeeId == null && adHocName.isNullOrBlank()) {
          return err(WfErrorCode.MEMBER_INVALID)
        }
        val memberName = employees[member.employeeId]?.name ?: adHocName.orEmpty()
        if (!seenMemberNames.add(WorkforceNames.key(memberName))) {
          return WfResult.Err(
            WfError(WfErrorCode.MEMBER_DUPLICATE, listOf(memberName))
          )
        }
        member.employeeId?.let { employeeId ->
          val employee = employees[employeeId] ?: return err(WfErrorCode.MEMBER_INVALID)
          if (!employee.isActive) {
            return WfResult.Err(
              WfError(WfErrorCode.MEMBER_INACTIVE, listOf(employee.name))
            )
          }
          if (!WorkforceLogic.isEligibleForGroup(employee, group)) {
            return WfResult.Err(
              WfError(WfErrorCode.MEMBER_OUTSIDE_GROUP, listOf(employee.name))
            )
          }
          if (!seenEmployees.add(employeeId)) {
            return WfResult.Err(
              WfError(WfErrorCode.MEMBER_DUPLICATE, listOf(employee.name))
            )
          }
          val usage = dao.memberUsages(employeeId, workDate).firstOrNull { it.groupId != groupId }
          if (usage != null) {
            return WfResult.Err(
              WfError(
                WfErrorCode.MEMBER_USED_ELSEWHERE,
                listOf(employee.name, "${usage.groupName} · ${usage.taskName}"),
              )
            )
          }
        }
      }
    }

    val plannedTotal = subs.sumOf { it.plannedCount }
    val stamp = System.currentTimeMillis()
    val savedSubs = mutableListOf<SubDistributionEntity>()
    val savedMembers = mutableListOf<DistributionMemberEntity>()
    db.withTransaction {
      dao.deleteMembersForGroup(groupId, workDate)
      dao.deleteDistributionForGroup(groupId, workDate)
      subs.forEachIndexed { index, sub ->
        val subId =
          dao.insertSubDistribution(
            SubDistributionEntity(
              mainGroupId = groupId,
              workDate = workDate,
              subNumber = index + 1,
              taskId = sub.taskId!!,
              plannedCount = sub.plannedCount,
              notes = sub.notes.trim().takeIf { it.isNotEmpty() },
              createdAt = stamp,
              updatedAt = stamp,
            )
          )
        savedSubs +=
          SubDistributionEntity(
            id = subId,
            mainGroupId = groupId,
            workDate = workDate,
            subNumber = index + 1,
            taskId = sub.taskId!!,
            plannedCount = sub.plannedCount,
            notes = sub.notes.trim().takeIf { it.isNotEmpty() },
            createdAt = stamp,
            updatedAt = stamp,
          )
        sub.members.forEachIndexed { memberIndex, member ->
          val employee = member.employeeId?.let(employees::get)
          val snapshotName = employee?.name ?: member.adHocName.orEmpty().trim()
          val snapshotJob = employee?.jobTitle?.key ?: AD_HOC_JOB_KEY
          val memberId =
            dao.insertMember(
              DistributionMemberEntity(
                subDistributionId = subId,
                employeeId = employee?.id,
                adHocName = if (employee == null) member.adHocName?.trim() else null,
                employeeNameSnapshot = snapshotName,
                jobTitleSnapshot = snapshotJob,
                groupSnapshot = group.name,
                sortOrder = memberIndex,
                createdAt = stamp,
              )
            )
          savedMembers +=
            DistributionMemberEntity(
              id = memberId,
              subDistributionId = subId,
              employeeId = employee?.id,
              adHocName = if (employee == null) member.adHocName?.trim() else null,
              employeeNameSnapshot = snapshotName,
              jobTitleSnapshot = snapshotJob,
              groupSnapshot = group.name,
              sortOrder = memberIndex,
              createdAt = stamp,
            )
        }
      }
    }

    val warning =
      if (subs.isNotEmpty() && plannedTotal != attendance.presentCount) {
        WfWarning(
          WfWarningCode.PLAN_MISMATCH,
          listOf(plannedTotal.toString(), attendance.presentCount.toString()),
        )
      } else null
    return WfResult.Ok(
      SavedDistribution(savedSubs, savedMembers, plannedTotal),
      warning,
    )
  }

  private suspend fun fieldSupervisor(supervisorId: Long?): WfResult<EmployeeEntity> {
    val id = supervisorId ?: return err(WfErrorCode.SUPERVISOR_REQUIRED)
    val supervisor = dao.employeeById(id)
    if (supervisor == null ||
      !supervisor.isActive ||
      supervisor.jobTitle != JobTitle.SUPERVISOR
    ) {
      return err(WfErrorCode.SUPERVISOR_INVALID)
    }
    if (dao.groupBySupervisor(id)?.isActive != true) {
      return err(WfErrorCode.SUPERVISOR_GROUP_REQUIRED)
    }
    return WfResult.Ok(supervisor)
  }

  private fun err(code: WfErrorCode): WfResult.Err = WfResult.Err(WfError(code))

  private fun log(
    employeeId: Long,
    type: EmployeeChangeType,
    oldValue: String?,
    newValue: String?,
    actor: String,
    stamp: Long,
  ): EmployeeChangeLogEntity =
    EmployeeChangeLogEntity(
      employeeId = employeeId,
      changeType = type,
      oldValue = oldValue?.takeIf { it.isNotEmpty() },
      newValue = newValue?.takeIf { it.isNotEmpty() },
      changedBy = actor,
      changedAt = stamp,
    )
}