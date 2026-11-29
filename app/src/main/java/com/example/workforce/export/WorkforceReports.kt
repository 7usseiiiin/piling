package com.example.workforce.export

import com.example.workforce.data.AD_HOC_JOB_KEY
import com.example.workforce.data.AttendanceStatus
import com.example.workforce.data.DistributionMemberEntity
import com.example.workforce.data.EmployeeEntity
import com.example.workforce.data.JobTitle
import com.example.workforce.data.MainGroupEntity
import com.example.workforce.data.SubDistributionEntity
import com.example.workforce.data.TaskEntity
import com.example.workforce.domain.WorkforceLogic

data class ReportMember(
  val name: String,
  val jobKey: String,
)

data class ReportSub(
  val number: Int,
  val taskName: String,
  val plannedCount: Int,
  val members: List<ReportMember>,
)

data class ReportGroup(
  val groupId: Long,
  val groupName: String,
  val supervisorName: String?,
  val date: String,
  val attendance: AttendanceStatus?,
  val presentCount: Int,
  val subs: List<ReportSub>,
) {
  val plannedTotal: Int
    get() = subs.sumOf { it.plannedCount }

  val membersTotal: Int
    get() = subs.sumOf { it.members.size }
}

object WorkforceReportBuilder {
  fun build(
    group: MainGroupEntity,
    date: String,
    employees: List<EmployeeEntity>,
    tasks: List<TaskEntity>,
    attendance: List<com.example.workforce.data.AttendanceEntity>,
    distributions: List<SubDistributionEntity>,
    members: List<DistributionMemberEntity>,
  ): ReportGroup {
    val taskNames = tasks.associate { it.id to it.name }
    val employeeNames = employees.associate { it.id to it }
    val groupSubs =
      distributions
        .filter { it.mainGroupId == group.id && it.workDate == date }
        .sortedBy { it.subNumber }
    val membersBySub = members.groupBy { it.subDistributionId }
    val attendanceRow = attendance.firstOrNull { it.mainGroupId == group.id }
    val supervisor = WorkforceLogic.supervisorOf(group, employees)
    val subs =
      groupSubs.map { sub ->
        ReportSub(
          number = sub.subNumber,
          taskName = taskNames[sub.taskId] ?: "—",
          plannedCount = sub.plannedCount,
          members =
            (membersBySub[sub.id].orEmpty())
              .sortedBy { it.sortOrder }
              .map { member ->
                ReportMember(
                  name =
                    member.employeeNameSnapshot.ifBlank {
                      member.adHocName ?: employeeNames[member.employeeId]?.name.orEmpty()
                    },
                  jobKey = member.jobTitleSnapshot,
                )
              },
        )
      }
    return ReportGroup(
      groupId = group.id,
      groupName = group.name,
      supervisorName = supervisor?.name,
      date = date,
      attendance = attendanceRow?.status,
      presentCount = attendanceRow?.presentCount ?: 0,
      subs = subs,
    )
  }

  fun jobLabel(jobKey: String, language: String): String {
    val english = language == "en"
    return when (jobKey) {
      JobTitle.ENGINEER.key -> if (english) "Engineer" else "مهندس"
      JobTitle.SUPERVISOR.key -> if (english) "Supervisor" else "مشرف"
      JobTitle.WORKER.key -> if (english) "Worker" else "عامل"
      JobTitle.TECHNICIAN.key -> if (english) "Technician" else "فني"
      AD_HOC_JOB_KEY -> if (english) "Unregistered" else "غير مسجّل"
      else -> jobKey
    }
  }
}