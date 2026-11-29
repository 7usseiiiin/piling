package com.example

import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.UserRole
import com.example.workforce.data.AttendanceEntity
import com.example.workforce.data.AttendanceStatus
import com.example.workforce.data.DistributionMemberEntity
import com.example.workforce.data.EmployeeEntity
import com.example.workforce.data.JobTitle
import com.example.workforce.data.MainGroupEntity
import com.example.workforce.data.SubDistributionEntity
import com.example.workforce.data.TaskEntity
import com.example.workforce.domain.EmployeeCsvEntry
import com.example.workforce.domain.MemberDraft
import com.example.workforce.domain.SubDistributionDraft
import com.example.workforce.ui.WorkforceDailyScreen
import com.example.workforce.ui.WorkforceDistributionScreen
import com.example.workforce.ui.WorkforceEmployeeSheet
import com.example.workforce.ui.WorkforceEmployeesScreen
import com.example.workforce.ui.WorkforceGroupsScreen
import com.example.workforce.ui.WorkforceImportEmployeesDialog
import com.example.workforce.ui.WorkforceMemberPicker
import com.example.workforce.ui.WorkforceTasksScreen
import com.example.workforce.ui.WorkforceUiState
import com.example.workforce.ui.WorkforceViewModel
import com.example.ui.theme.PilingNotesTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkforceUiTest {
  @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

  @Test
  @Config(qualifiers = "w360dp-h900dp-xhdpi")
  fun `distribution fits a 360dp phone in light mode`() = assertDistributionFits("light")

  @Test
  @Config(qualifiers = "w360dp-h900dp-xhdpi")
  fun `distribution fits a 360dp phone in dark mode`() = assertDistributionFits("dark")

  @Test
  @Config(qualifiers = "w393dp-h900dp-xhdpi")
  fun `distribution fits a 393dp phone in light mode`() = assertDistributionFits("light")

  @Test
  @Config(qualifiers = "w393dp-h900dp-xhdpi")
  fun `distribution fits a 393dp phone in dark mode`() = assertDistributionFits("dark")

  @Test
  @Config(qualifiers = "w412dp-h900dp-xhdpi")
  fun `distribution fits a 412dp phone in light mode`() = assertDistributionFits("light")

  @Test
  @Config(qualifiers = "w412dp-h900dp-xhdpi")
  fun `distribution fits a 412dp phone in dark mode`() = assertDistributionFits("dark")

  @Test
  @Config(qualifiers = "w360dp-h900dp-xhdpi")
  fun `management screens fit a 360dp phone in light mode`() = assertManagementScreensFit("light")

  @Test
  @Config(qualifiers = "w360dp-h900dp-xhdpi")
  fun `management screens fit a 360dp phone in dark mode`() = assertManagementScreensFit("dark")

  @Test
  @Config(qualifiers = "w393dp-h900dp-xhdpi")
  fun `management screens fit a 393dp phone in light mode`() = assertManagementScreensFit("light")

  @Test
  @Config(qualifiers = "w393dp-h900dp-xhdpi")
  fun `management screens fit a 393dp phone in dark mode`() = assertManagementScreensFit("dark")

  @Test
  @Config(qualifiers = "w412dp-h900dp-xhdpi")
  fun `management screens fit a 412dp phone in light mode`() = assertManagementScreensFit("light")

  @Test
  @Config(qualifiers = "w412dp-h900dp-xhdpi")
  fun `management screens fit a 412dp phone in dark mode`() = assertManagementScreensFit("dark")

  @Test
  @Config(qualifiers = "w360dp-h900dp-xhdpi")
  fun `member picker adds an unregistered name and rejects a duplicate`() {
    val state = sampleState(UserRole.ENGINEER)
    val selected = listOf(MemberDraft(employeeId = 2))
    var confirmed: List<MemberDraft>? = null

    composeRule.setContent {
      PilingNotesTheme(themeMode = "light", language = "ar") {
        WorkforceMemberPicker(
          group = state.groups.single(),
          state = state,
          subKey = 1,
          initialMembers = selected,
          drafts = listOf(SubDistributionDraft(key = 1, taskId = 1, plannedCount = 2, members = selected)),
          plannedCount = 2,
          readOnly = false,
          onDismiss = {},
          onConfirm = { confirmed = it },
        )
      }
    }

    composeRule.onAllNodes(hasSetTextAction())[1].performTextInput("عامل مؤقت")
    composeRule.onNodeWithContentDescription("إضافة اسم").performClick()
    composeRule.onNodeWithText("عامل مؤقت").assertIsDisplayed()

    composeRule.onAllNodes(hasSetTextAction())[1].performTextInput("أحمد")
    composeRule.onNodeWithContentDescription("إضافة اسم").performClick()
    composeRule.onNodeWithText("الاسم مضاف بالفعل").assertIsDisplayed()

    composeRule.onNodeWithText("تم").performClick()
    composeRule.runOnIdle {
      assertEquals(2, confirmed?.size)
      assertEquals("عامل مؤقت", confirmed?.last()?.adHocName)
    }
  }

  @Test
  @Config(qualifiers = "w360dp-h900dp-xhdpi")
  fun `employee CSV import requires a supervisor for field workers`() {
    val entries =
      listOf(
        EmployeeCsvEntry("عامل جديد", JobTitle.WORKER, "0501111111"),
        EmployeeCsvEntry("مهندس جديد", JobTitle.ENGINEER),
      )
    var supervisors by mutableStateOf(emptyList<EmployeeEntity>())
    var confirmed: Pair<List<EmployeeCsvEntry>, Long?>? = null

    composeRule.setContent {
      PilingNotesTheme(themeMode = "light", language = "ar") {
        WorkforceImportEmployeesDialog(
          entries = entries,
          supervisors = supervisors,
          onDismiss = {},
          onConfirm = { parsed, supervisorId -> confirmed = parsed to supervisorId },
        )
      }
    }

    composeRule.onNodeWithText("أضف مشرفًا قبل استيراد العمال أو الفنيين.").assertIsDisplayed()
    composeRule.onNodeWithText("استيراد CSV").assertIsNotEnabled()

    composeRule.runOnIdle {
      supervisors = listOf(EmployeeEntity(id = 9, name = "سالم", jobTitle = JobTitle.SUPERVISOR))
    }
    composeRule.waitForIdle()
    composeRule.onNodeWithText("استيراد CSV").assertIsEnabled().performClick()
    composeRule.runOnIdle {
      assertEquals(entries, confirmed?.first)
      assertEquals(9L, confirmed?.second)
    }
  }

  @Test
  @Config(qualifiers = "w360dp-h900dp-xhdpi")
  fun `employee screen keeps activity result owner inside localized theme`() {
    val application = ApplicationProvider.getApplicationContext<android.app.Application>()
    val viewModel = WorkforceViewModel(application)

    composeRule.setContent {
      PilingNotesTheme(themeMode = "light", language = "ar") {
        WorkforceEmployeesScreen(state = sampleState(UserRole.ENGINEER), viewModel = viewModel)
      }
    }

    composeRule.onNodeWithText("أحمد").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w360dp-h900dp-xhdpi")
  fun `supervisor daily screen is limited to the linked group`() {
    val base = sampleState(UserRole.SUPERVISOR, actorName = "سالم")
    val otherSupervisor = EmployeeEntity(id = 3, name = "مشرف آخر", jobTitle = JobTitle.SUPERVISOR)
    val otherGroup = MainGroupEntity(id = 2, name = "المجموعة الثانية", nameKey = "other", supervisorId = 3)
    val state = base.copy(employees = base.employees + otherSupervisor, groups = base.groups + otherGroup)

    composeRule.setContent {
      PilingNotesTheme(themeMode = "light", language = "ar") {
        WorkforceDailyScreen(
          state = state,
          onRecordAttendance = {},
          onOpenGroup = {},
          onExportGroup = { _, _, _ -> },
          onShiftDate = {},
          onPickDate = {},
          onToday = {},
        )
      }
    }

    composeRule.onNodeWithText("المجموعة الأولى").assertIsDisplayed()
    composeRule.onNodeWithText("نطاق المشرف").assertIsDisplayed()
    composeRule.onNodeWithText("المجموعة الثانية").assertDoesNotExist()
  }

  @Test
  @Config(qualifiers = "w360dp-h900dp-xhdpi")
  fun `field worker sheet selects a group and excludes groups without supervisors`() {
    val application = ApplicationProvider.getApplicationContext<android.app.Application>()
    val viewModel = WorkforceViewModel(application)
    val supervisor = EmployeeEntity(id = 1, name = "سالم", jobTitle = JobTitle.SUPERVISOR)
    val secondSupervisor = EmployeeEntity(id = 2, name = "مشرف ثانٍ", jobTitle = JobTitle.SUPERVISOR)
    val group = MainGroupEntity(id = 1, name = "المجموعة الأولى", nameKey = "first", supervisorId = 1)
    val secondGroup = MainGroupEntity(id = 3, name = "المجموعة الثانية", nameKey = "third", supervisorId = 2)
    val withoutSupervisor =
      MainGroupEntity(id = 4, name = "مجموعة بدون مشرف", nameKey = "fourth", supervisorId = null)

    composeRule.setContent {
      PilingNotesTheme(themeMode = "light", language = "ar") {
        WorkforceEmployeeSheet(
          employee = null,
          employees = listOf(supervisor, secondSupervisor),
          groups = listOf(group, secondGroup, withoutSupervisor),
          initialGroupId = group.id,
          viewModel = viewModel,
          onDismiss = {},
        )
      }
    }

    composeRule.onNodeWithText("المجموعة الأولى").assertIsDisplayed()
    composeRule.onNodeWithText("اختر المشرف").assertDoesNotExist()
    composeRule.onNodeWithText("المجموعة الأولى").performScrollTo().performClick()
    composeRule.onNodeWithText("المجموعة الثانية").assertIsDisplayed()
    composeRule.onNodeWithText("مجموعة بدون مشرف").assertDoesNotExist()
  }

  @Test
  @Config(qualifiers = "w360dp-h900dp-xhdpi")
  fun `group action opens a new field employee for that group`() {
    val application = ApplicationProvider.getApplicationContext<android.app.Application>()
    val viewModel = WorkforceViewModel(application)
    val state = sampleState(UserRole.ENGINEER)

    composeRule.setContent {
      PilingNotesTheme(themeMode = "light", language = "ar") {
        WorkforceGroupsScreen(state = state, viewModel = viewModel)
      }
    }

    composeRule.onNodeWithContentDescription("إجراءات").performScrollTo().performClick()
    composeRule.onNodeWithText("إضافة عامل أو فني").performClick()
    composeRule.onNodeWithText("موظف جديد").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w360dp-h900dp-xhdpi")
  fun `unsaved distribution changes require discard confirmation`() {
    showDistribution(UserRole.ENGINEER)

    composeRule.onNodeWithText("إضافة توزيع فرعي").performClick()
    composeRule.onNodeWithContentDescription("رجوع").performClick()
    composeRule.onNodeWithText("تجاهل التغييرات؟").assertIsDisplayed()
    composeRule.onNodeWithText("متابعة التعديل").performClick()
    composeRule.onNodeWithTag("workforce_distribution_screen").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w360dp-h900dp-xhdpi")
  fun `technician sees exports but no editing controls`() {
    showDistribution(UserRole.TECHNICIAN)

    composeRule.onNodeWithTag("workforce_distribution_screen").assertIsDisplayed()
    composeRule.onNodeWithContentDescription("إجراءات").assertIsDisplayed()
    composeRule.onNodeWithText("إضافة توزيع فرعي").assertDoesNotExist()
    composeRule.onNodeWithText("حفظ التوزيع").assertDoesNotExist()
  }

  private enum class ManagementScreen { DAILY, EMPLOYEES, GROUPS, TASKS, IMPORT_EMPLOYEES }

  private fun assertDistributionFits(themeMode: String) {
    showDistribution(UserRole.ENGINEER, themeMode)
    composeRule.onNodeWithTag("workforce_distribution_screen").assertIsDisplayed()
    composeRule.onNodeWithText("حفظ التوزيع").assertIsDisplayed()
  }

  private fun assertManagementScreensFit(themeMode: String) {
    val application = ApplicationProvider.getApplicationContext<android.app.Application>()
    val viewModel = WorkforceViewModel(application)
    val state = sampleState(UserRole.ENGINEER)
    var screen by mutableStateOf(ManagementScreen.DAILY)

    composeRule.setContent {
      CompositionLocalProvider(LocalActivityResultRegistryOwner provides composeRule.activity) {
        PilingNotesTheme(themeMode = themeMode, language = "ar") {
          when (screen) {
            ManagementScreen.DAILY ->
              WorkforceDailyScreen(
                state = state,
                onRecordAttendance = {},
                onOpenGroup = {},
                onExportGroup = { _, _, _ -> },
                onShiftDate = {},
                onPickDate = {},
                onToday = {},
              )
            ManagementScreen.EMPLOYEES -> WorkforceEmployeesScreen(state = state, viewModel = viewModel)
            ManagementScreen.GROUPS -> WorkforceGroupsScreen(state = state, viewModel = viewModel)
            ManagementScreen.TASKS -> WorkforceTasksScreen(state = state, viewModel = viewModel)
            ManagementScreen.IMPORT_EMPLOYEES ->
              WorkforceImportEmployeesDialog(
                entries =
                  listOf(
                    EmployeeCsvEntry("عامل جديد", JobTitle.WORKER, "0501111111"),
                    EmployeeCsvEntry("مهندس جديد", JobTitle.ENGINEER),
                  ),
                supervisors = state.employees.filter { it.jobTitle == JobTitle.SUPERVISOR },
                onDismiss = {},
                onConfirm = { _, _ -> },
              )
          }
        }
      }
    }

    listOf(
      ManagementScreen.DAILY to "المجموعة الأولى",
      ManagementScreen.EMPLOYEES to "أحمد",
      ManagementScreen.GROUPS to "المجموعة الأولى",
      ManagementScreen.TASKS to "حفر",
      ManagementScreen.IMPORT_EMPLOYEES to "استيراد الموظفين",
    ).forEach { (target, marker) ->
      composeRule.runOnIdle { screen = target }
      composeRule.waitForIdle()
      composeRule.onNodeWithText(marker).assertIsDisplayed()
    }
  }

  private fun showDistribution(role: UserRole, themeMode: String = "light") {
    val application = ApplicationProvider.getApplicationContext<android.app.Application>()
    val viewModel = WorkforceViewModel(application)
    val state = sampleState(role, if (role == UserRole.SUPERVISOR) "سالم" else "مهندس")

    composeRule.setContent {
      PilingNotesTheme(themeMode = themeMode, language = "ar") {
        WorkforceDistributionScreen(
          state = state,
          group = state.groups.single(),
          viewModel = viewModel,
          onBack = {},
          onRecordAttendance = {},
        )
      }
    }
  }

  private fun sampleState(role: UserRole, actorName: String = "مهندس"): WorkforceUiState {
    val supervisor = EmployeeEntity(id = 1, name = "سالم", jobTitle = JobTitle.SUPERVISOR)
    val worker = EmployeeEntity(id = 2, name = "أحمد", jobTitle = JobTitle.WORKER, supervisorId = 1)
    val group = MainGroupEntity(id = 1, name = "المجموعة الأولى", nameKey = "group", supervisorId = 1)
    val task = TaskEntity(id = 1, name = "حفر", nameKey = "task")
    val sub = SubDistributionEntity(id = 1, mainGroupId = 1, workDate = "2026-11-29", subNumber = 1, taskId = 1, plannedCount = 1)
    return WorkforceUiState(
      isLoading = false,
      date = "2026-11-29",
      employees = listOf(supervisor, worker),
      groups = listOf(group),
      tasks = listOf(task),
      attendance =
        listOf(
          AttendanceEntity(
            id = 1,
            mainGroupId = 1,
            workDate = "2026-11-29",
            status = AttendanceStatus.PRESENT,
            presentCount = 1,
            createdBy = actorName,
          ),
        ),
      distributions = listOf(sub),
      members =
        listOf(
          DistributionMemberEntity(
            id = 1,
            subDistributionId = 1,
            employeeId = 2,
            employeeNameSnapshot = "أحمد",
            jobTitleSnapshot = JobTitle.WORKER.key,
            groupSnapshot = "المجموعة الأولى",
          ),
        ),
      actorName = actorName,
      role = role,
    )
  }
}
