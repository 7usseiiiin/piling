package com.example.workforce.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

enum class JobTitle(val key: String) {
  ENGINEER("engineer"),
  SUPERVISOR("supervisor"),
  WORKER("worker"),
  TECHNICIAN("technician"),
  ;

  val isFieldWorker: Boolean
    get() = this == WORKER || this == TECHNICIAN

  companion object {
    fun fromKey(key: String?): JobTitle =
      entries.firstOrNull { it.key == key } ?: WORKER
  }
}

enum class AttendanceStatus(val key: String) {
  PRESENT("present"),
  NOT_ATTENDING("not_attending"),
  ;

  companion object {
    fun fromKey(key: String?): AttendanceStatus =
      entries.firstOrNull { it.key == key } ?: PRESENT
  }
}

enum class EmployeeChangeType(val key: String) {
  CREATED("created"),
  JOB_TITLE("job_title"),
  SUPERVISOR("supervisor"),
  GROUP("group"),
  NAME("name"),
  STATUS("status"),
  ;

  companion object {
    fun fromKey(key: String?): EmployeeChangeType =
      entries.firstOrNull { it.key == key } ?: JOB_TITLE
  }
}

class WorkforceConverters {
  @TypeConverter fun jobTitleToString(value: JobTitle): String = value.key

  @TypeConverter fun stringToJobTitle(value: String?): JobTitle = JobTitle.fromKey(value)

  @TypeConverter
  fun attendanceStatusToString(value: AttendanceStatus): String = value.key

  @TypeConverter
  fun stringToAttendanceStatus(value: String?): AttendanceStatus =
    AttendanceStatus.fromKey(value)

  @TypeConverter
  fun changeTypeToString(value: EmployeeChangeType): String = value.key

  @TypeConverter
  fun stringToChangeType(value: String?): EmployeeChangeType = EmployeeChangeType.fromKey(value)
}

@Entity(
  tableName = "wf_employees",
  indices =
    [
      Index("supervisorId"),
      Index("mainGroupId"),
      Index("name"),
      Index("isActive"),
    ],
)
data class EmployeeEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val employeeNumber: String? = null,
  val name: String,
  val jobTitle: JobTitle,
  val supervisorId: Long? = null,
  val mainGroupId: Long? = null,
  val phone: String? = null,
  val nationalId: String? = null,
  val isActive: Boolean = true,
  val notes: String? = null,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "wf_groups",
  indices =
    [
      Index(value = ["nameKey"], unique = true),
      Index(value = ["supervisorId"], unique = true),
      Index("isActive"),
    ],
)
data class MainGroupEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val nameKey: String,
  val supervisorId: Long? = null,
  val isActive: Boolean = true,
  val sortOrder: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "wf_tasks",
  indices = [Index(value = ["nameKey"], unique = true), Index("isActive")],
)
data class TaskEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val nameKey: String,
  val code: String? = null,
  val isActive: Boolean = true,
  val sortOrder: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "wf_attendance",
  indices =
    [
      Index(value = ["mainGroupId", "workDate"], unique = true),
      Index("workDate"),
    ],
)
data class AttendanceEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val mainGroupId: Long,
  val workDate: String,
  val status: AttendanceStatus,
  val presentCount: Int = 0,
  val notes: String? = null,
  val createdBy: String,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "wf_sub_distributions",
  indices =
    [
      Index(value = ["mainGroupId", "workDate", "subNumber"], unique = true),
      Index("workDate"),
      Index("taskId"),
    ],
)
data class SubDistributionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val mainGroupId: Long,
  val workDate: String,
  val subNumber: Int,
  val taskId: Long,
  val plannedCount: Int,
  val notes: String? = null,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "wf_distribution_members",
  indices = [Index("subDistributionId"), Index("employeeId")],
)
data class DistributionMemberEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val subDistributionId: Long,
  val employeeId: Long? = null,
  val adHocName: String? = null,
  val employeeNameSnapshot: String,
  val jobTitleSnapshot: String,
  val groupSnapshot: String,
  val sortOrder: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "wf_employee_changes",
  indices = [Index("employeeId"), Index("changedAt")],
)
data class EmployeeChangeLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val employeeId: Long,
  val changeType: EmployeeChangeType,
  val oldValue: String? = null,
  val newValue: String? = null,
  val changedBy: String,
  val changedAt: Long = System.currentTimeMillis(),
  val reason: String? = null,
  val notes: String? = null,
)

data class TaskUsageRow(val taskId: Long, val usageCount: Int)

data class MemberUsageRow(
  val employeeId: Long,
  val groupId: Long,
  val groupName: String,
  val taskName: String,
  val workDate: String,
)

const val AD_HOC_JOB_KEY = "ad_hoc"