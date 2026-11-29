package com.example

import android.content.Context
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.AugerNote
import com.example.domain.model.PileNotes
import com.example.domain.model.PointCoord
import com.example.ui.components.ReportsScreen
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.PilingNotesTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {
  @get:Rule val composeRule = createComposeRule()

  @Test
  fun `theme switches strings and layout direction immediately`() {
    var language by mutableStateOf("ar")
    var direction by mutableStateOf(LayoutDirection.Rtl)
    var configurationLanguage by mutableStateOf("")
    composeRule.setContent {
      PilingNotesTheme(language = language) {
        val currentDirection = LocalLayoutDirection.current
        val currentLanguage = LocalConfiguration.current.locales[0].language
        SideEffect {
          direction = currentDirection
          configurationLanguage = currentLanguage
        }
        androidx.compose.material3.Text(LocalAppStrings.current["Reports"])
      }
    }

    composeRule.onNodeWithText("التقارير").assertExists()
    composeRule.runOnIdle {
      assertEquals(LayoutDirection.Rtl, direction)
      assertEquals("ar", configurationLanguage)
      language = "en"
    }
    composeRule.onNodeWithText("Reports").assertExists()
    composeRule.runOnIdle {
      assertEquals(LayoutDirection.Ltr, direction)
      assertEquals("en", configurationLanguage)
    }
  }

  @Test
  fun `report text preview switches language without translating notes`() {
    var language by mutableStateOf("ar")
    val cells =
      mapOf(
        PointCoord(4, 1) to
          PileNotes(auger = AugerNote(sg = "y", note = "Hard rock"), ready = "")
      )
    composeRule.setContent {
      PilingNotesTheme(language = language) {
        ReportsScreen(
          block = "B1",
          row = 1,
          linePrefix = "T",
          blockCommentCounts = emptyMap(),
          savedFilesCount = 0,
          rowCells = cells,
          rowActualSlopes = emptyMap(),
          fixedSlopeRow = null,
          savedReports = emptyList(),
          previewBitmaps = emptyList(),
          isBusyExport = false,
          onSelectBlock = {},
          onSelectRow = {},
          onOpenMenu = {},
          onRefreshPreview = {},
          onSaveReportToRoom = { _, _ -> },
          onDeleteSavedReport = {},
          onSavePdfToPhone = {},
          onSavePdfViaSaf = {},
          onSharePdf = {},
          onSendWhatsApp = {},
          onShareText = {},
          onCopyText = {},
          onOpenLimits = {},
          onWipeRow = {},
          language = language,
        )
      }
    }

    composeRule.onNodeWithText("حفر أوجر", substring = true).assertExists()
    composeRule.onNodeWithText("Hard rock", substring = true).assertExists()
    composeRule.onNodeWithText("Auger Drilling", substring = true).assertDoesNotExist()

    composeRule.runOnIdle { language = "en" }

    composeRule.onNodeWithText("Auger Drilling", substring = true).assertExists()
    composeRule.onNodeWithText("حفر أوجر", substring = true).assertDoesNotExist()
    composeRule.onNodeWithText("Hard rock", substring = true).assertExists()
  }

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("ملاحظات الحفر", appName)
  }
}
