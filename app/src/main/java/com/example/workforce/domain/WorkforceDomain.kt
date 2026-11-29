package com.example.workforce.domain

import com.example.workforce.data.EmployeeEntity
import com.example.workforce.data.JobTitle
import com.example.workforce.data.MainGroupEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class GroupCounts(
  val workers: Int,
  val technicians: Int,
  val engineers: Int,
) {
  val total: Int
    get() = workers + technicians + engineers
}

object WorkforceNames {
  private val diacritics = Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]")
  private val spaces = Regex("\\s+")

  /** Normalizes Arabic names for account matching and uniqueness keys. */
  fun normalize(value: String): String {
    val stripped =
      value
        .trim()
        .replace('\u0640', ' ')
        .replace(diacritics, "")
        .replace('أ', 'ا')
        .replace('إ', 'ا')
        .replace('آ', 'ا')
        .replace('ى', 'ي')
        .replace('ة', 'ه')
        .replace(spaces, " ")
    return stripped.lowercase(Locale.ROOT)
  }

  fun key(value: String): String = normalize(value)

  fun samePerson(a: String, b: String): Boolean {
    val left = normalize(a)
    return left.isNotEmpty() && left == normalize(b)
  }
}

object WorkforceLogic {
  fun supervisorOf(group: MainGroupEntity, employees: List<EmployeeEntity>): EmployeeEntity? =
    group.supervisorId?.let { id -> employees.firstOrNull { it.id == id } }

  fun crewOf(group: MainGroupEntity, employees: List<EmployeeEntity>): List<EmployeeEntity> {
    val supervisorId = group.supervisorId
    return employees.filter { employee ->
      employee.isActive &&
        when (employee.jobTitle) {
          JobTitle.WORKER,
          JobTitle.TECHNICIAN -> supervisorId != null && employee.supervisorId == supervisorId
          JobTitle.ENGINEER -> employee.mainGroupId == group.id
          JobTitle.SUPERVISOR -> false
        }
    }
  }

  fun countsOf(group: MainGroupEntity, employees: List<EmployeeEntity>): GroupCounts {
    val crew = crewOf(group, employees)
    return GroupCounts(
      workers = crew.count { it.jobTitle == JobTitle.WORKER },
      technicians = crew.count { it.jobTitle == JobTitle.TECHNICIAN },
      engineers = crew.count { it.jobTitle == JobTitle.ENGINEER },
    )
  }

  fun groupLedBy(supervisorId: Long, groups: List<MainGroupEntity>): MainGroupEntity? =
    groups.firstOrNull { it.supervisorId == supervisorId }

  fun activeSupervisors(employees: List<EmployeeEntity>): List<EmployeeEntity> =
    employees
      .filter { it.isActive && it.jobTitle == JobTitle.SUPERVISOR }
      .sortedBy { it.name }

  fun supervisorWithoutGroup(
    supervisorId: Long,
    groups: List<MainGroupEntity>,
  ): Boolean = groupLedBy(supervisorId, groups) == null

  fun isEligibleForGroup(
    employee: EmployeeEntity,
    group: MainGroupEntity,
  ): Boolean =
    employee.isActive &&
      when (employee.jobTitle) {
        JobTitle.WORKER,
        JobTitle.TECHNICIAN ->
          group.supervisorId != null && employee.supervisorId == group.supervisorId
        JobTitle.ENGINEER -> employee.mainGroupId == group.id
        JobTitle.SUPERVISOR -> false
      }
}

object WorkDate {
  private const val ISO_PATTERN = "yyyy-MM-dd"

  private val arabicMonths =
    arrayOf(
      "يناير",
      "فبراير",
      "مارس",
      "أبريل",
      "مايو",
      "يونيو",
      "يوليو",
      "أغسطس",
      "سبتمبر",
      "أكتوبر",
      "نوفمبر",
      "ديسمبر",
    )

  private val arabicDays =
    arrayOf("الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")

  private val englishMonths =
    arrayOf(
      "Jan",
      "Feb",
      "Mar",
      "Apr",
      "May",
      "Jun",
      "Jul",
      "Aug",
      "Sep",
      "Oct",
      "Nov",
      "Dec",
    )

  private val englishDays =
    arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

  private fun isoFormat(): SimpleDateFormat =
    SimpleDateFormat(ISO_PATTERN, Locale.US).apply { isLenient = false }

  fun todayKey(): String = isoFormat().format(Date())

  fun key(date: Date): String = isoFormat().format(date)

  fun parse(key: String): Calendar =
    Calendar.getInstance().apply {
      time = isoFormat().parse(key) ?: Date()
      set(Calendar.HOUR_OF_DAY, 12)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }

  fun shift(key: String, days: Int): String {
    val calendar = parse(key)
    calendar.add(Calendar.DAY_OF_YEAR, days)
    return key(calendar.time)
  }

  fun isToday(key: String): Boolean = key == todayKey()

  fun display(key: String, language: String): String {
    val calendar = parse(key)
    return if (language == "en") {
      "${englishDays[calendar.get(Calendar.DAY_OF_WEEK) - 1]} " +
        "${calendar.get(Calendar.DAY_OF_MONTH)} " +
        "${englishMonths[calendar.get(Calendar.MONTH)]} ${calendar.get(Calendar.YEAR)}"
    } else {
      "${arabicDays[calendar.get(Calendar.DAY_OF_WEEK) - 1]} " +
        "${calendar.get(Calendar.DAY_OF_MONTH)} " +
        "${arabicMonths[calendar.get(Calendar.MONTH)]} ${calendar.get(Calendar.YEAR)}"
    }
  }

  fun shortDisplay(key: String, language: String): String {
    val calendar = parse(key)
    return if (language == "en") {
      "${englishDays[calendar.get(Calendar.DAY_OF_WEEK) - 1]} " +
        "${calendar.get(Calendar.DAY_OF_MONTH)} ${englishMonths[calendar.get(Calendar.MONTH)]}"
    } else {
      "${arabicDays[calendar.get(Calendar.DAY_OF_WEEK) - 1]} " +
        "${calendar.get(Calendar.DAY_OF_MONTH)} ${arabicMonths[calendar.get(Calendar.MONTH)]}"
    }
  }

  fun fileStamp(key: String): String = key.replace("-", "")

  /** Material DatePicker works in UTC midnight, while work dates are local calendar days. */
  fun fromPickerMillis(millis: Long): String {
    val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    calendar.timeInMillis = millis
    return String.format(
      Locale.US,
      "%04d-%02d-%02d",
      calendar.get(Calendar.YEAR),
      calendar.get(Calendar.MONTH) + 1,
      calendar.get(Calendar.DAY_OF_MONTH),
    )
  }

  fun toPickerMillis(key: String): Long {
    val parsed = parse(key)
    val utc =
      Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(parsed.get(Calendar.YEAR), parsed.get(Calendar.MONTH), parsed.get(Calendar.DAY_OF_MONTH))
      }
    return utc.timeInMillis
  }
}

data class EmployeeInput(
  val id: Long = 0,
  val name: String = "",
  val jobTitle: JobTitle = JobTitle.WORKER,
  val employeeNumber: String? = null,
  val supervisorId: Long? = null,
  val mainGroupId: Long? = null,
  val phone: String? = null,
  val nationalId: String? = null,
  val notes: String? = null,
  val isActive: Boolean = true,
)

data class EmployeeCsvEntry(
  val name: String,
  val jobTitle: JobTitle,
  val phone: String? = null,
)

object EmployeeCsv {
  fun parse(rawText: String): List<EmployeeCsvEntry> {
    val text = rawText.removePrefix("\uFEFF")
    val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
    val delimiter =
      when {
        firstLine.contains('\t') -> '\t'
        firstLine.contains(';') -> ';'
        else -> ','
      }
    val entries = mutableListOf<EmployeeCsvEntry>()
    var headerChecked = false
    parseRows(text, delimiter).forEach { columns ->
      val name = columns.getOrNull(0)?.trim().orEmpty()
      if (name.isBlank()) return@forEach
      if (!headerChecked) {
        headerChecked = true
        val role = columns.getOrNull(1)?.trim().orEmpty()
        val nameKey = WorkforceNames.normalize(name)
        val roleKey = WorkforceNames.normalize(role)
        if (nameKey == "name" || nameKey == "الاسم" || roleKey == "job" || roleKey == "الوظيفه") {
          return@forEach
        }
      }
      val role = WorkforceNames.normalize(columns.getOrNull(1).orEmpty())
      val jobTitle =
        when {
          role.contains("مهندس") || role == "engineer" -> JobTitle.ENGINEER
          role.contains("مشرف") || role == "supervisor" -> JobTitle.SUPERVISOR
          role.contains("فني") || role == "technician" -> JobTitle.TECHNICIAN
          else -> JobTitle.WORKER
        }
      entries += EmployeeCsvEntry(name, jobTitle, columns.getOrNull(2)?.trim()?.takeIf { it.isNotEmpty() })
    }
    return entries
  }

  private fun parseRows(rawText: String, delimiter: Char): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    val row = mutableListOf<String>()
    val field = StringBuilder()
    var quoted = false
    var index = 0
    while (index < rawText.length) {
      val char = rawText[index]
      when {
        char == '"' && quoted && index + 1 < rawText.length && rawText[index + 1] == '"' -> {
          field.append('"')
          index++
        }
        char == '"' -> quoted = !quoted
        char == delimiter && !quoted -> {
          row += field.toString()
          field.clear()
        }
        (char == '\n' || char == '\r') && !quoted -> {
          if (char == '\r' && index + 1 < rawText.length && rawText[index + 1] == '\n') index++
          row += field.toString()
          rows += row.toList()
          row.clear()
          field.clear()
        }
        else -> field.append(char)
      }
      index++
    }
    if (field.isNotEmpty() || row.isNotEmpty()) {
      row += field.toString()
      rows += row.toList()
    }
    return rows
  }
}

data class GroupInput(
  val id: Long = 0,
  val name: String = "",
  val supervisorId: Long? = null,
  val sortOrder: Int? = null,
)

data class TaskInput(
  val id: Long = 0,
  val name: String = "",
  val code: String? = null,
  val sortOrder: Int? = null,
  val isActive: Boolean = true,
)

data class MemberDraft(
  val employeeId: Long? = null,
  val adHocName: String? = null,
)

data class SubDistributionDraft(
  val key: Long,
  val taskId: Long? = null,
  val plannedCount: Int = 0,
  val notes: String = "",
  val members: List<MemberDraft> = emptyList(),
)

sealed interface WfResult<out T> {
  data class Ok<T>(val value: T, val warning: WfWarning? = null) : WfResult<T>

  data class Err(val error: WfError) : WfResult<Nothing>
}

data class WfError(
  val code: WfErrorCode,
  val args: List<String> = emptyList(),
)

enum class WfErrorCode {
  NAME_REQUIRED,
  EMPLOYEE_NOT_FOUND,
  EMPLOYEE_DUPLICATE,
  IMPORT_EMPTY,
  SUPERVISOR_REQUIRED,
  SUPERVISOR_INVALID,
  SUPERVISOR_GROUP_REQUIRED,
  SUPERVISOR_HAS_GROUP,
  GROUP_NOT_FOUND,
  GROUP_INACTIVE,
  GROUP_NAME_REQUIRED,
  GROUP_NAME_TAKEN,
  TASK_NAME_TAKEN,
  SUPERVISOR_ALREADY_LEADS,
  TASK_NOT_FOUND,
  TASK_INACTIVE,
  COUNT_POSITIVE,
  ATTENDANCE_REQUIRED,
  ATTENDANCE_COUNT_INVALID,
  DISTRIBUTIONS_EXIST,
  MEMBER_INVALID,
  MEMBER_INACTIVE,
  MEMBER_OUTSIDE_GROUP,
  MEMBER_DUPLICATE,
  MEMBER_USED_ELSEWHERE,
  SUPERVISOR_SELECTION,
  EMPLOYEE_IS_SUPERVISOR,
  NOT_ALLOWED,
}

data class WfWarning(
  val code: WfWarningCode,
  val args: List<String> = emptyList(),
)

enum class WfWarningCode {
  PLAN_MISMATCH,
}