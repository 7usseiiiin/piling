package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.workforce.data.AttendanceStatus
import com.example.workforce.data.EmployeeChangeType
import com.example.workforce.data.JobTitle
import com.example.workforce.data.WorkforceDatabase
import com.example.workforce.data.WorkforceRepository
import com.example.workforce.domain.EmployeeCsv
import com.example.workforce.domain.EmployeeCsvEntry
import com.example.workforce.domain.EmployeeInput
import com.example.workforce.domain.GroupInput
import com.example.workforce.domain.MemberDraft
import com.example.workforce.domain.SubDistributionDraft
import com.example.workforce.domain.TaskInput
import com.example.workforce.domain.WfErrorCode
import com.example.workforce.domain.WfResult
import com.example.workforce.domain.WfWarningCode
import com.example.workforce.domain.WorkDate
import com.example.workforce.domain.WorkforceLogic
import com.example.workforce.domain.WorkforceNames
import com.example.workforce.export.WorkforceReportBuilder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkforceRepositoryTest {
  private lateinit var database: WorkforceDatabase
  private lateinit var repository: WorkforceRepository
  private val date = "2026-11-29"

  @Before
  fun setUp() {
    database =
      Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(),
        WorkforceDatabase::class.java,
      ).allowMainThreadQueries().build()
    repository = WorkforceRepository(database)
  }

  @After
  fun tearDown() {
    database.close()
  }

  @Test
  fun `field workers require a supervisor and metadata changes are audited`() = runTest {
    val missingSupervisor =
      repository.saveEmployee(EmployeeInput(name = "عامل بدون مشرف", jobTitle = JobTitle.WORKER), "مهندس")
    assertEquals(WfErrorCode.SUPERVISOR_REQUIRED, (missingSupervisor as WfResult.Err).error.code)

    val supervisorId =
      ok(
        repository.saveEmployee(
          EmployeeInput(name = "سالم العتيبي", jobTitle = JobTitle.SUPERVISOR),
          "مهندس",
        )
      )
    val groupId =
      ok(
        repository.saveGroup(
          GroupInput(name = "مجموعة سالم", supervisorId = supervisorId),
          "مهندس",
        )
      )
    val workerId =
      ok(
        repository.saveEmployee(
          EmployeeInput(name = "أحمد علي", jobTitle = JobTitle.WORKER, supervisorId = supervisorId),
          "مهندس",
        )
      )
    ok(
      repository.saveEmployee(
        EmployeeInput(
          id = workerId,
          name = "أحمد علي حسن",
          jobTitle = JobTitle.TECHNICIAN,
          supervisorId = supervisorId,
        ),
        "مهندس",
      )
    )

    val changes = database.workforceDao().observeChanges(workerId).first()
    assertTrue(changes.any { it.changeType == EmployeeChangeType.NAME })
    assertTrue(changes.any { it.changeType == EmployeeChangeType.JOB_TITLE })
    assertTrue(changes.all { it.changedBy == "مهندس" })

    val group = database.workforceDao().groupById(groupId)!!
    val crew = WorkforceLogic.crewOf(group, database.workforceDao().employeesOnce())
    assertEquals(listOf(workerId), crew.map { it.id })
    assertEquals(JobTitle.TECHNICIAN, crew.single().jobTitle)
  }

  @Test
  fun `field workers require a supervisor linked to an active group`() = runTest {
    val supervisorId = supervisor("سالم")
    val withoutGroup =
      repository.saveEmployee(
        EmployeeInput(name = "عامل", jobTitle = JobTitle.WORKER, supervisorId = supervisorId),
        "مهندس",
      )
    assertEquals(WfErrorCode.SUPERVISOR_GROUP_REQUIRED, (withoutGroup as WfResult.Err).error.code)

    val groupId = group("المجموعة", supervisorId)
    val workerId = worker("عامل", supervisorId)
    val technicianId =
      ok(
        repository.saveEmployee(
          EmployeeInput(name = "فني", jobTitle = JobTitle.TECHNICIAN, supervisorId = supervisorId),
          "مهندس",
        )
      )

    val crew =
      WorkforceLogic.crewOf(
        database.workforceDao().groupById(groupId)!!,
        database.workforceDao().employeesOnce(),
      )
    assertEquals(setOf(workerId, technicianId), crew.map { it.id }.toSet())
  }

  @Test
  fun `supervisor cannot lead two groups without an explicit move`() = runTest {
    val supervisorId =
      ok(
        repository.saveEmployee(
          EmployeeInput(name = "سالم", jobTitle = JobTitle.SUPERVISOR),
          "مهندس",
        )
      )
    val firstGroupId = ok(repository.saveGroup(GroupInput(name = "المجموعة الأولى", supervisorId = supervisorId), "مهندس"))
    val conflict =
      repository.saveGroup(GroupInput(name = "المجموعة الثانية", supervisorId = supervisorId), "مهندس")
    assertEquals(WfErrorCode.SUPERVISOR_ALREADY_LEADS, (conflict as WfResult.Err).error.code)

    val secondGroupId =
      ok(repository.saveGroup(GroupInput(name = "المجموعة الثانية", supervisorId = supervisorId), "مهندس", moveSupervisor = true))
    assertNull(database.workforceDao().groupById(firstGroupId)?.supervisorId)
    assertEquals(supervisorId, database.workforceDao().groupById(secondGroupId)?.supervisorId)
  }

  @Test
  fun `distribution rejects duplicate names and employees used by another group`() = runTest {
    val firstSupervisorId = supervisor("مشرف أول")
    val secondSupervisorId = supervisor("مشرف ثاني")
    val firstGroupId = group("المجموعة الأولى", firstSupervisorId)
    val secondGroupId = group("المجموعة الثانية", secondSupervisorId)
    val taskId = task("حفر")
    val workerId = worker("أحمد", firstSupervisorId)
    ok(repository.recordAttendance(firstGroupId, date, AttendanceStatus.PRESENT, 3, null, "مهندس"))

    val duplicate =
      repository.saveDistribution(
        firstGroupId,
        date,
        listOf(
          SubDistributionDraft(key = 1, taskId = taskId, plannedCount = 1, members = listOf(MemberDraft(employeeId = workerId))),
          SubDistributionDraft(key = 2, taskId = taskId, plannedCount = 1, members = listOf(MemberDraft(employeeId = workerId))),
        ),
        "مهندس",
      )
    assertEquals(WfErrorCode.MEMBER_DUPLICATE, (duplicate as WfResult.Err).error.code)

    ok(
      repository.saveDistribution(
        firstGroupId,
        date,
        listOf(
          SubDistributionDraft(
            key = 1,
            taskId = taskId,
            plannedCount = 1,
            members = listOf(MemberDraft(employeeId = workerId), MemberDraft(adHocName = "اسم مؤقت")),
          ),
        ),
        "مهندس",
      )
    )
    ok(repository.changeSupervisor(workerId, secondSupervisorId, "مهندس"))
    ok(repository.recordAttendance(secondGroupId, date, AttendanceStatus.PRESENT, 1, null, "مهندس"))
    val usedElsewhere =
      repository.saveDistribution(
        secondGroupId,
        date,
        listOf(
          SubDistributionDraft(key = 2, taskId = taskId, plannedCount = 1, members = listOf(MemberDraft(employeeId = workerId))),
        ),
        "مهندس",
      )
    assertEquals(WfErrorCode.MEMBER_USED_ELSEWHERE, (usedElsewhere as WfResult.Err).error.code)
  }

  @Test
  fun `saved reports keep historical member names jobs and groups`() = runTest {
    val supervisorId = supervisor("مشرف")
    val groupId = group("المجموعة", supervisorId)
    val taskId = task("حفر")
    val workerId = worker("أحمد", supervisorId)
    ok(repository.recordAttendance(groupId, date, AttendanceStatus.PRESENT, 1, null, "مهندس"))
    ok(
      repository.saveDistribution(
        groupId,
        date,
        listOf(
          SubDistributionDraft(key = 1, taskId = taskId, plannedCount = 1, members = listOf(MemberDraft(employeeId = workerId))),
        ),
        "مهندس",
      )
    )

    ok(
      repository.saveEmployee(
        EmployeeInput(
          id = workerId,
          name = "أحمد الجديد",
          jobTitle = JobTitle.ENGINEER,
          mainGroupId = groupId,
        ),
        "مهندس",
      )
    )
    val report =
      WorkforceReportBuilder.build(
        group = database.workforceDao().groupById(groupId)!!,
        date = date,
        employees = database.workforceDao().employeesOnce(),
        tasks = database.workforceDao().tasksOnce(),
        attendance = database.workforceDao().observeAttendance(date).first(),
        distributions = database.workforceDao().distributionsForDate(date),
        members = database.workforceDao().membersForDate(date),
      )

    assertEquals("أحمد", report.subs.single().members.single().name)
    assertEquals(JobTitle.WORKER.key, report.subs.single().members.single().jobKey)
    assertEquals("المجموعة", database.workforceDao().membersForDate(date).single().groupSnapshot)
  }

  @Test
  fun `zero selected names are allowed and planned mismatch returns a warning`() = runTest {
    val supervisorId = supervisor("مشرف")
    val groupId = group("المجموعة", supervisorId)
    val taskId = task("حفر")
    ok(repository.recordAttendance(groupId, date, AttendanceStatus.PRESENT, 5, null, "مهندس"))
    val result =
      repository.saveDistribution(
        groupId,
        date,
        listOf(SubDistributionDraft(key = 1, taskId = taskId, plannedCount = 3)),
        "مهندس",
      )

    val saved = result as WfResult.Ok
    assertEquals(3, saved.value.plannedTotal)
    assertEquals(WfWarningCode.PLAN_MISMATCH, saved.warning?.code)
    assertTrue(database.workforceDao().membersForGroup(groupId, date).isEmpty())
  }

  @Test
  fun `not attending clears distributions only after confirmation`() = runTest {
    val supervisorId = supervisor("مشرف")
    val groupId = group("المجموعة", supervisorId)
    val taskId = task("حفر")
    ok(repository.recordAttendance(groupId, date, AttendanceStatus.PRESENT, 1, null, "مهندس"))
    ok(
      repository.saveDistribution(
        groupId,
        date,
        listOf(SubDistributionDraft(key = 1, taskId = taskId, plannedCount = 1)),
        "مهندس",
      )
    )

    val blocked =
      repository.recordAttendance(groupId, date, AttendanceStatus.NOT_ATTENDING, 0, null, "مهندس")
    assertEquals(WfErrorCode.DISTRIBUTIONS_EXIST, (blocked as WfResult.Err).error.code)
    assertTrue(database.workforceDao().distributionsForGroup(groupId, date).isNotEmpty())

    ok(repository.recordAttendance(groupId, date, AttendanceStatus.NOT_ATTENDING, 0, null, "مهندس", clearExistingDistributions = true))
    assertTrue(database.workforceDao().distributionsForGroup(groupId, date).isEmpty())
  }

  @Test
  fun `employee CSV parsing handles Arabic roles BOM and quoted names`() {
    val csv =
      "\uFEFFالاسم,الوظيفة,الهاتف\r\n" +
        "\"علي, الأول\",عامل,0501111111\r\n" +
        "رامي,فني,0502222222\r\n" +
        "طارق,مهندس,0503333333\r\n" +
        "سالم,مشرف,0504444444"
    val entries = EmployeeCsv.parse(csv)

    assertEquals(4, entries.size)
    assertEquals("علي, الأول", entries[0].name)
    assertEquals(JobTitle.WORKER, entries[0].jobTitle)
    assertEquals("0502222222", entries[1].phone)
    assertEquals(JobTitle.TECHNICIAN, entries[1].jobTitle)
    assertEquals(JobTitle.ENGINEER, entries[2].jobTitle)
    assertEquals(JobTitle.SUPERVISOR, entries[3].jobTitle)

    val tabbed = EmployeeCsv.parse("Name\tJob\tPhone\nSara\ttechnician\t0505555555")
    assertEquals(JobTitle.TECHNICIAN, tabbed.single().jobTitle)
  }

  @Test
  fun `employee CSV import assigns the default supervisor and audits creation`() = runTest {
    val supervisorId = supervisor("سالم المشرف")
    group("مجموعة سالم", supervisorId)
    val entries =
      listOf(
        EmployeeCsvEntry("عامل أول", JobTitle.WORKER, "0501111111"),
        EmployeeCsvEntry("فني أول", JobTitle.TECHNICIAN, "0502222222"),
        EmployeeCsvEntry("مهندس أول", JobTitle.ENGINEER),
        EmployeeCsvEntry("مشرف ثانٍ", JobTitle.SUPERVISOR),
      )

    assertEquals(4, ok(repository.importEmployees(entries, supervisorId, "مهندس")))
    val employees = database.workforceDao().employeesOnce()
    assertEquals(supervisorId, employees.single { it.name == "عامل أول" }.supervisorId)
    assertEquals(supervisorId, employees.single { it.name == "فني أول" }.supervisorId)
    assertNull(employees.single { it.name == "مهندس أول" }.supervisorId)
    assertNull(employees.single { it.name == "مشرف ثانٍ" }.supervisorId)
    assertEquals("0501111111", employees.single { it.name == "عامل أول" }.phone)

    val workerId = employees.single { it.name == "عامل أول" }.id
    val changes = database.workforceDao().observeChanges(workerId).first()
    assertEquals(EmployeeChangeType.CREATED, changes.single().changeType)
    assertEquals("CSV import", changes.single().reason)
    assertEquals("مهندس", changes.single().changedBy)
  }

  @Test
  fun `employee CSV import validates empty duplicate and supervisor requirements`() = runTest {
    assertEquals(WfErrorCode.IMPORT_EMPTY, (repository.importEmployees(emptyList(), null, "مهندس") as WfResult.Err).error.code)
    assertEquals(
      WfErrorCode.SUPERVISOR_REQUIRED,
      (
        repository.importEmployees(
          listOf(EmployeeCsvEntry("عامل", JobTitle.WORKER)),
          null,
          "مهندس",
        ) as WfResult.Err
      ).error.code,
    )
    val duplicate =
      repository.importEmployees(
        listOf(
          EmployeeCsvEntry("أحمد علي", JobTitle.WORKER),
          EmployeeCsvEntry("احمد على", JobTitle.TECHNICIAN),
        ),
        null,
        "مهندس",
      )
    assertEquals(WfErrorCode.EMPLOYEE_DUPLICATE, (duplicate as WfResult.Err).error.code)
    assertTrue(database.workforceDao().employeesOnce().isEmpty())
  }

  @Test
  fun `arabic name matching and picker dates are stable`() {
    assertTrue(WorkforceNames.samePerson("أحمد علي", "احمد على"))
    assertTrue(WorkforceNames.samePerson("  سالم   العتيبي  ", "سالم العتيبي"))
    assertEquals("2026-11-29", WorkDate.fromPickerMillis(WorkDate.toPickerMillis(date)))
  }

  private suspend fun supervisor(name: String): Long =
    ok(repository.saveEmployee(EmployeeInput(name = name, jobTitle = JobTitle.SUPERVISOR), "مهندس"))

  private suspend fun group(name: String, supervisorId: Long): Long =
    ok(repository.saveGroup(GroupInput(name = name, supervisorId = supervisorId), "مهندس"))

  private suspend fun task(name: String): Long =
    ok(repository.saveTask(TaskInput(name = name)))

  private suspend fun worker(name: String, supervisorId: Long): Long =
    ok(
      repository.saveEmployee(
        EmployeeInput(name = name, jobTitle = JobTitle.WORKER, supervisorId = supervisorId),
        "مهندس",
      )
    )

  private fun <T> ok(result: WfResult<T>): T = (result as WfResult.Ok).value
}
