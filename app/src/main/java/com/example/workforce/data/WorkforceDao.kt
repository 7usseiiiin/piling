package com.example.workforce.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkforceDao {
  // Employees -------------------------------------------------------------------------------
  @Query("SELECT * FROM wf_employees ORDER BY isActive DESC, name COLLATE NOCASE")
  fun observeEmployees(): Flow<List<EmployeeEntity>>

  @Query("SELECT * FROM wf_employees ORDER BY isActive DESC, name COLLATE NOCASE")
  suspend fun employeesOnce(): List<EmployeeEntity>

  @Query("SELECT * FROM wf_employees WHERE id = :id")
  suspend fun employeeById(id: Long): EmployeeEntity?

  @Query("SELECT * FROM wf_employees WHERE supervisorId = :supervisorId AND isActive = 1 ORDER BY name")
  suspend fun activeCrewOfSupervisor(supervisorId: Long): List<EmployeeEntity>

  @Query("SELECT COUNT(*) FROM wf_employees WHERE supervisorId = :supervisorId AND jobTitle IN ('worker','technician') AND isActive = 1")
  suspend fun activeCrewCount(supervisorId: Long): Int

  @Insert
  suspend fun insertEmployee(employee: EmployeeEntity): Long

  @Update
  suspend fun updateEmployee(employee: EmployeeEntity)

  @Query("UPDATE wf_employees SET supervisorId = :supervisorId WHERE id = :employeeId")
  suspend fun setSupervisor(employeeId: Long, supervisorId: Long?)

  @Query("UPDATE wf_employees SET mainGroupId = :groupId WHERE id = :employeeId")
  suspend fun setEngineerGroup(employeeId: Long, groupId: Long?)

  @Query("SELECT * FROM wf_employees WHERE supervisorId = :supervisorId AND jobTitle IN ('worker','technician')")
  suspend fun crewOfSupervisor(supervisorId: Long): List<EmployeeEntity>

  // Groups ----------------------------------------------------------------------------------
  @Query("SELECT * FROM wf_groups ORDER BY isActive DESC, sortOrder, name COLLATE NOCASE")
  fun observeGroups(): Flow<List<MainGroupEntity>>

  @Query("SELECT * FROM wf_groups ORDER BY isActive DESC, sortOrder, name COLLATE NOCASE")
  suspend fun groupsOnce(): List<MainGroupEntity>

  @Query("SELECT * FROM wf_groups WHERE id = :id")
  suspend fun groupById(id: Long): MainGroupEntity?

  @Query("SELECT * FROM wf_groups WHERE nameKey = :nameKey AND id != :excludeId LIMIT 1")
  suspend fun groupByNameKey(nameKey: String, excludeId: Long = 0): MainGroupEntity?

  @Query("SELECT * FROM wf_groups WHERE supervisorId = :supervisorId LIMIT 1")
  suspend fun groupBySupervisor(supervisorId: Long): MainGroupEntity?

  @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM wf_groups")
  suspend fun maxGroupSortOrder(): Int

  @Insert
  suspend fun insertGroup(group: MainGroupEntity): Long

  @Update
  suspend fun updateGroup(group: MainGroupEntity)

  @Query("UPDATE wf_groups SET supervisorId = NULL WHERE id = :groupId")
  suspend fun clearGroupSupervisor(groupId: Long)

  // Tasks -----------------------------------------------------------------------------------
  @Query("SELECT * FROM wf_tasks ORDER BY isActive DESC, sortOrder, name COLLATE NOCASE")
  fun observeTasks(): Flow<List<TaskEntity>>

  @Query("SELECT * FROM wf_tasks ORDER BY isActive DESC, sortOrder, name COLLATE NOCASE")
  suspend fun tasksOnce(): List<TaskEntity>

  @Query("SELECT * FROM wf_tasks WHERE id = :id")
  suspend fun taskById(id: Long): TaskEntity?

  @Query("SELECT * FROM wf_tasks WHERE nameKey = :nameKey AND id != :excludeId LIMIT 1")
  suspend fun taskByNameKey(nameKey: String, excludeId: Long = 0): TaskEntity?

  @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM wf_tasks")
  suspend fun maxTaskSortOrder(): Int

  @Insert
  suspend fun insertTask(task: TaskEntity): Long

  @Update
  suspend fun updateTask(task: TaskEntity)

  @Query("SELECT taskId, COUNT(*) AS usageCount FROM wf_sub_distributions GROUP BY taskId")
  fun observeTaskUsage(): Flow<List<TaskUsageRow>>

  @Query("SELECT COUNT(*) FROM wf_sub_distributions WHERE taskId = :taskId")
  suspend fun taskUsageCount(taskId: Long): Int

  // Attendance ------------------------------------------------------------------------------
  @Query("SELECT * FROM wf_attendance WHERE workDate = :workDate")
  fun observeAttendance(workDate: String): Flow<List<AttendanceEntity>>

  @Query("SELECT * FROM wf_attendance WHERE mainGroupId = :groupId AND workDate = :workDate")
  suspend fun attendanceFor(groupId: Long, workDate: String): AttendanceEntity?

  @Query("SELECT * FROM wf_attendance WHERE id = :id")
  suspend fun attendanceById(id: Long): AttendanceEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAttendance(attendance: AttendanceEntity): Long

  @Query("DELETE FROM wf_attendance WHERE mainGroupId = :groupId AND workDate = :workDate")
  suspend fun deleteAttendance(groupId: Long, workDate: String)

  // Distributions ---------------------------------------------------------------------------
  @Query("SELECT * FROM wf_sub_distributions WHERE workDate = :workDate ORDER BY mainGroupId, subNumber")
  fun observeDistributions(workDate: String): Flow<List<SubDistributionEntity>>

  @Query("SELECT * FROM wf_sub_distributions WHERE workDate = :workDate ORDER BY mainGroupId, subNumber")
  suspend fun distributionsForDate(workDate: String): List<SubDistributionEntity>

  @Query("SELECT * FROM wf_sub_distributions WHERE mainGroupId = :groupId AND workDate = :workDate ORDER BY subNumber")
  suspend fun distributionsForGroup(groupId: Long, workDate: String): List<SubDistributionEntity>

  @Query("SELECT COALESCE(SUM(plannedCount), 0) FROM wf_sub_distributions WHERE mainGroupId = :groupId AND workDate = :workDate")
  suspend fun plannedTotal(groupId: Long, workDate: String): Int

  @Insert
  suspend fun insertSubDistribution(sub: SubDistributionEntity): Long

  @Query("DELETE FROM wf_sub_distributions WHERE mainGroupId = :groupId AND workDate = :workDate")
  suspend fun deleteDistributionForGroup(groupId: Long, workDate: String)

  @Query("DELETE FROM wf_distribution_members WHERE subDistributionId IN (SELECT id FROM wf_sub_distributions WHERE mainGroupId = :groupId AND workDate = :workDate)")
  suspend fun deleteMembersForGroup(groupId: Long, workDate: String)

  // Distribution members --------------------------------------------------------------------
  @Query("SELECT * FROM wf_distribution_members WHERE subDistributionId IN (SELECT id FROM wf_sub_distributions WHERE workDate = :workDate)")
  fun observeMembersForDate(workDate: String): Flow<List<DistributionMemberEntity>>

  @Query("SELECT m.* FROM wf_distribution_members m JOIN wf_sub_distributions s ON s.id = m.subDistributionId WHERE s.workDate = :workDate")
  suspend fun membersForDate(workDate: String): List<DistributionMemberEntity>

  @Query("SELECT m.* FROM wf_distribution_members m JOIN wf_sub_distributions s ON s.id = m.subDistributionId WHERE s.mainGroupId = :groupId AND s.workDate = :workDate ORDER BY s.subNumber, m.sortOrder")
  suspend fun membersForGroup(groupId: Long, workDate: String): List<DistributionMemberEntity>

  @Insert
  suspend fun insertMember(member: DistributionMemberEntity): Long

  @Query(
    """
    SELECT m.employeeId AS employeeId, g.id AS groupId, g.name AS groupName,
           t.name AS taskName, s.workDate AS workDate
    FROM wf_distribution_members m
    JOIN wf_sub_distributions s ON s.id = m.subDistributionId
    JOIN wf_groups g ON g.id = s.mainGroupId
    JOIN wf_tasks t ON t.id = s.taskId
    WHERE m.employeeId = :employeeId AND s.workDate = :workDate
    """
  )
  suspend fun memberUsages(employeeId: Long, workDate: String): List<MemberUsageRow>

  // Audit log -------------------------------------------------------------------------------
  @Query("SELECT * FROM wf_employee_changes WHERE employeeId = :employeeId ORDER BY changedAt DESC, id DESC")
  fun observeChanges(employeeId: Long): Flow<List<EmployeeChangeLogEntity>>

  @Query("SELECT * FROM wf_employee_changes WHERE employeeId = :employeeId ORDER BY changedAt DESC, id DESC LIMIT :limit")
  fun observeRecentChanges(employeeId: Long, limit: Int = 100): Flow<List<EmployeeChangeLogEntity>>

  @Insert
  suspend fun insertChange(change: EmployeeChangeLogEntity): Long
}