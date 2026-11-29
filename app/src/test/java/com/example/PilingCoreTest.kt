package com.example

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.example.data.export.SlopeSpreadsheetCodec
import com.example.data.local.ActualSlopeEntity
import com.example.data.local.PileCellEntity
import com.example.data.local.PilingSerializer
import com.example.data.local.completedProjectsTodayCount
import com.example.data.local.visibleBlockCommentCounts
import com.example.domain.model.AppSettings
import com.example.domain.model.AugerNote
import com.example.domain.model.DistMoveNote
import com.example.domain.model.DistStatus
import com.example.domain.model.DistanceLimit
import com.example.domain.model.LineDistMeasurement
import com.example.domain.model.PileNotes
import com.example.domain.model.PilingConstants
import com.example.domain.model.PilingMath
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PilingCoreTest {
  @Test
  fun parseNum_handlesArabicDigitsAndCommas() {
    assertEquals(3.55, PilingMath.parseNum("٣٫٥٥")!!, 0.0001)
    assertEquals(12.4, PilingMath.parseNum("12,4")!!, 0.0001)
    assertEquals(null, PilingMath.parseNum("abc"))
  }

  @Test
  fun solveLineMoves_bringsAllGapsWithinLimits() {
    val limits = (1 until PilingConstants.COLS).associateWith { DistanceLimit(min = "5.40", max = "5.50") }
    val vals = doubleArrayOf(5.35, 5.45, 5.45, 5.45, 5.45, 5.45, 5.45, 5.45, 5.45, 5.56)
    val moves = PilingMath.solveLineMoves(vals, limits)
    assertNotNull(moves)
    for (i in 1 until PilingConstants.COLS) {
      val adjustedMm = (vals[i - 1] * 1000.0).roundToInt() + moves!![i + 1] - moves[i]
      assertTrue("Gap $i adjusted=$adjustedMm", adjustedMm in 5400..5500)
    }
    // P6 (Center) has highest weight (4.0), so it should stay unmoved here
    assertEquals(0, moves!![PilingConstants.MID])
    assertEquals(DistStatus.LOW, PilingMath.distStatus("5.35", 1, limits))
    assertEquals(DistStatus.OK, PilingMath.distStatus("5.45", 1, limits))
    assertEquals(DistStatus.HIGH, PilingMath.distStatus("5.56", 10, limits))
  }

  @Test
  fun serializer_backupRoundTripPreservesDataAndLimits() {
    val notes =
      PileNotes(
        auger = AugerNote(sg = "y", note = "Rock"),
        dist = DistMoveNote(v = "5.0", unit = "cm", dir = "N", auto = true),
        lineDist = LineDistMeasurement(to = 2, v = "5.45"),
      )
    val cell =
      PileCellEntity(
        id = "B85|1|10|1",
        block = "B85",
        row = 1,
        line = 10,
        col = 1,
        notesJson = PilingSerializer.encodePileNotes(notes),
        hasComment = true,
        updatedAt = 1L,
      )
    val limits = mapOf(1 to DistanceLimit("5.40", "5.50"))
    val actual = ActualSlopeEntity("B85|1|10", "B85", 1, 10, "89.25", "same")

    val json =
      PilingSerializer.encodeBackupJson(
        activeBlock = "B85",
        activeRow = 1,
        cells = listOf(cell),
        limits = limits,
        actualSlopes = listOf(actual),
        importedSlopes = emptyList(),
      )
    val decoded = PilingSerializer.decodeBackupJson(json)
    assertEquals("B85", decoded.block)
    assertEquals(1, decoded.row)
    assertEquals(1, decoded.cells.size)
    assertEquals("5.40", decoded.limits[1]?.min)
    assertEquals("89.25", decoded.actualSlopes.first().actualValue)
    val decodedNotes = PilingSerializer.decodePileNotes(decoded.cells.first().notesJson)
    assertEquals("y", decodedNotes.auger?.sg)
    assertEquals("5.45", decodedNotes.lineDist?.v)
    assertEquals(true, decodedNotes.dist?.auto)
  }

  @Test
  fun serializer_visibleExteriorLinesRoundTripPreservesSubsetsAndEmptySet() {
    val subsetJson =
      PilingSerializer.encodeBackupJson(
        activeBlock = "B1",
        activeRow = 1,
        cells = emptyList(),
        limits = emptyMap(),
        actualSlopes = emptyList(),
        importedSlopes = emptyList(),
        visibleExteriorLines = setOf(1, 3),
      )
    assertEquals(setOf(1, 3), PilingSerializer.decodeBackupJson(subsetJson).visibleExteriorLines)

    val emptyJson =
      PilingSerializer.encodeBackupJson(
        activeBlock = "B1",
        activeRow = 1,
        cells = emptyList(),
        limits = emptyMap(),
        actualSlopes = emptyList(),
        importedSlopes = emptyList(),
        visibleExteriorLines = emptySet(),
      )
    assertEquals(emptySet<Int>(), PilingSerializer.decodeBackupJson(emptyJson).visibleExteriorLines)
  }

  @Test
  fun serializer_legacyExteriorFlagMigratesAndNewSetTakesPrecedence() {
    val legacyHidden =
      PilingSerializer.decodeBackupJson(
        """{"app":"piling-notes","data":{},"includeExteriorLines":false}"""
      )
    assertEquals(emptySet<Int>(), legacyHidden.visibleExteriorLines)

    val legacyVisible =
      PilingSerializer.decodeBackupJson(
        """{"app":"piling-notes","data":{},"includeExteriorLines":true}"""
      )
    assertEquals(PilingConstants.ALL_EXTERIOR_LINES, legacyVisible.visibleExteriorLines)

    val explicitEmpty =
      PilingSerializer.decodeBackupJson(
        """{"app":"piling-notes","data":{},"includeExteriorLines":true,"visibleExteriorLines":[]}"""
      )
    assertEquals(emptySet<Int>(), explicitEmpty.visibleExteriorLines)
  }

  @Test
  fun exteriorLineVisibilityPreference_persistsSubsetAndEmptySet() = runTest {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val store = com.example.data.local.PreferencesStore(context)
    try {
      store.setVisibleExteriorLines(setOf(2))
      assertEquals(setOf(2), store.settingsFlow.first().visibleExteriorLines)
      store.setVisibleExteriorLines(emptySet())
      assertEquals(emptySet<Int>(), store.settingsFlow.first().visibleExteriorLines)
    } finally {
      store.setVisibleExteriorLines(PilingConstants.ALL_EXTERIOR_LINES)
    }
  }

  @Test
  fun serializer_tJointLinesRoundTripPreservesSubsetEmptyAndLegacyCompatibility() {
    val subsetJson =
      PilingSerializer.encodeBackupJson(
        activeBlock = "B1",
        activeRow = 1,
        cells = emptyList(),
        limits = emptyMap(),
        actualSlopes = emptyList(),
        importedSlopes = emptyList(),
        tJointLines = setOf(54, 2, 0, 55),
      )
    assertEquals(setOf(2, 54), PilingSerializer.decodeBackupJson(subsetJson).tJointLines)

    val emptyJson =
      PilingSerializer.encodeBackupJson(
        activeBlock = "B1",
        activeRow = 1,
        cells = emptyList(),
        limits = emptyMap(),
        actualSlopes = emptyList(),
        importedSlopes = emptyList(),
        tJointLines = emptySet(),
      )
    assertEquals(emptySet<Int>(), PilingSerializer.decodeBackupJson(emptyJson).tJointLines)
    org.junit.Assert.assertNull(
      PilingSerializer.decodeBackupJson("""{"app":"piling-notes","data":{}}""").tJointLines
    )
    assertEquals(
      setOf(2),
      PilingSerializer.decodeBackupJson(
        """{"app":"piling-notes","data":{},"tJointLines":[0,2,55,"bad"]}"""
      ).tJointLines,
    )
  }

  @Test
  fun tJointLinePreference_filtersInvalidLinesAndPersistsSubsetAndEmptySet() = runTest {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val store = com.example.data.local.PreferencesStore(context)
    try {
      store.setTJointLines(setOf(1, 54, 0, 55, -2))
      assertEquals(setOf(1, 54), store.settingsFlow.first().tJointLines)
      store.setTJointLines(emptySet())
      assertEquals(emptySet<Int>(), store.settingsFlow.first().tJointLines)
    } finally {
      store.setTJointLines(emptySet())
    }
  }

  @Test
  fun textReport_tJointLinesAreListedFilteredAndCountAsReportContent() {
    val report =
      PilingMath.buildTextReport(
        block = "B1",
        row = 1,
        rowCells = emptyMap(),
        rowActualSlopes = emptyMap(),
        linePrefix = "C",
        visibleExteriorLines = setOf(2),
        tJointLines = setOf(54, 2, 1, 0, 55),
        language = "en",
      )

    assertTrue(report.contains("*T-Jointing lines* (2)"))
    assertTrue(report.contains("C2 · C54"))
    assertFalse(report.contains("C1"))
    assertFalse(report.contains("No comments are recorded in this scope."))
  }

  @Test
  fun textReport_hiddenExteriorLinesExcludeCommentsSlopesAndImplicitHandover() {
    val cells =
      mapOf(
        com.example.domain.model.PointCoord(1, 1) to
          PileNotes(auger = AugerNote(sg = "y", note = "HIDDEN_T1_NOTE")),
        com.example.domain.model.PointCoord(1, 6) to
          PileNotes(lineDist = LineDistMeasurement(to = 7, v = "5.45")),
        com.example.domain.model.PointCoord(1, 7) to
          PileNotes(lineDist = LineDistMeasurement(to = 8, v = "5.46")),
        com.example.domain.model.PointCoord(2, 1) to
          PileNotes(auger = AugerNote(sg = "y", note = "VISIBLE_T2_NOTE")),
      )
    val actuals =
      mapOf(
        1 to com.example.domain.model.CenterSlopeActual(v = "77.77", rel = "same"),
        2 to com.example.domain.model.CenterSlopeActual(v = "88.50", rel = "opp"),
      )
    val fixed =
      com.example.domain.model.SlopeRowData(
        values = List(PilingConstants.LINES) { index -> if (index == 0) 77.0 else null },
        directions = "N".repeat(PilingConstants.LINES),
      )

    val report =
      PilingMath.buildTextReport(
        block = "B1",
        row = 1,
        rowCells = cells,
        rowActualSlopes = actuals,
        fixedSlopeRow = fixed,
        linePrefix = "T",
        language = "en",
        visibleExteriorLines = setOf(2),
      )

    assertFalse(report.contains("T1"))
    assertFalse(report.contains("HIDDEN_T1_NOTE"))
    assertFalse(report.contains("77.77"))
    assertFalse(report.contains("Ready for Handover (Auto)"))
    assertTrue(report.contains("T2"))
    assertTrue(report.contains("VISIBLE_T2_NOTE"))
    assertTrue(report.contains("88.50"))
    assertEquals(4, cells.size)
  }

  @Test
  fun dashboardMetrics_hiddenExteriorLinesAreExcludedFromCounts() {
    val cells =
      mapOf(
        com.example.domain.model.PointCoord(1, 1) to PileNotes(auger = AugerNote(sg = "y")),
        com.example.domain.model.PointCoord(4, 1) to PileNotes(auger = AugerNote(sg = "y")),
      )

    val hiddenExterior = PilingMath.computeBlockDashboardMetrics(mapOf(1 to cells), emptyMap(), emptySet())
    assertEquals(51, hiddenExterior.rowSummaries.first { it.row == 1 }.totalLines)
    assertEquals(1, hiddenExterior.incompletePilesCount)
    assertEquals(1, hiddenExterior.countsByType[com.example.domain.model.NoteType.AUGER])

    val visibleFirst = PilingMath.computeBlockDashboardMetrics(mapOf(1 to cells), emptyMap(), setOf(1))
    assertEquals(52, visibleFirst.rowSummaries.first { it.row == 1 }.totalLines)
    assertEquals(2, visibleFirst.incompletePilesCount)
    assertEquals(2, visibleFirst.countsByType[com.example.domain.model.NoteType.AUGER])
    assertEquals(2, cells.size)
  }

  @Test
  fun serializer_legacyDefaultLabelsDoNotForceArabicInEnglishMode() {
    val appearance =
      PilingSerializer.decodeAppearance(
        """{"dashboardTitle":"لوحة التحكم","rowScreenTitle":"شبكة الحفر","fixedSlopeLabel":"ثابت","actualSlopeLabel":"فعلي"}"""
      )
    assertEquals("", appearance.dashboardTitle)
    assertEquals("", appearance.rowScreenTitle)
    assertEquals("", appearance.fixedSlopeLabel)
    assertEquals("", appearance.actualSlopeLabel)

    val englishDefaults =
      PilingSerializer.decodeAppearance(
        """{"dashboardTitle":"Dashboard","rowScreenTitle":"Drilling grid","fixedSlopeLabel":"Fixed","actualSlopeLabel":"Actual"}"""
      )
    assertEquals("", englishDefaults.dashboardTitle)
    assertEquals("", englishDefaults.rowScreenTitle)
    assertEquals("", englishDefaults.fixedSlopeLabel)
    assertEquals("", englishDefaults.actualSlopeLabel)

    val customTypes =
      PilingSerializer.decodeCustomCommentTypes(
        """[{"id":"c1","name":"Checklist","placeholder":"ملاحظة (اختياري)"},{"id":"c2","name":"Safety","placeholder":"Enter details"},{"id":"c3","name":"Review","placeholder":"Note (optional)"}]"""
      )
    assertEquals("", customTypes.first { it.id == "c1" }.placeholder)
    assertEquals("Enter details", customTypes.first { it.id == "c2" }.placeholder)
    assertEquals("", customTypes.first { it.id == "c3" }.placeholder)

    val roundTrip = PilingSerializer.decodeAppearance(PilingSerializer.encodeAppearance(appearance))
    assertEquals("", roundTrip.dashboardTitle)
    assertEquals("", roundTrip.fixedSlopeLabel)
  }

  @Test
  fun languagePreference_persistsBothDirections() = runTest {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val store = com.example.data.local.PreferencesStore(context)
    store.setLanguage("en")
    assertEquals("en", store.settingsFlow.first().language)
    store.setLanguage("ar")
    assertEquals("ar", store.settingsFlow.first().language)
  }

  @Test
  fun builtInLabelsAndDirectionsFollowSelectedLanguage() {
    val auger = com.example.domain.model.NoteType.AUGER
    assertEquals("Auger Drilling", auger.displayName(language = "en"))
    assertEquals("حفر أوجر", auger.displayName(language = "ar"))
    assertEquals("Custom auger", auger.displayName(mapOf(auger.key to "Custom auger"), language = "en"))
    assertEquals("Auger Drilling", auger.displayName(mapOf(auger.key to "حفر أوجر"), language = "en"))
    assertEquals("حفر أوجر", auger.displayName(mapOf(auger.key to "Auger Drilling"), language = "ar"))
    assertEquals("North", com.example.domain.model.SiteDirections().dirLabel("N", language = "en"))
    assertEquals("شمال", com.example.domain.model.SiteDirections().dirLabel("N", language = "ar"))
    com.example.domain.model.ReportMode.entries.forEach { mode ->
      assertFalse(mode.label("en").any { it in '\u0600'..'\u06FF' })
      assertTrue(mode.label("ar").any { it in '\u0600'..'\u06FF' })
    }
  }

  @Test
  fun instructionTitles_useDirectImperativeCommandsForEveryCommentType() {
    val expected =
      mapOf(
        com.example.domain.model.NoteType.DTH to "احفر باستخدام DTH",
        com.example.domain.model.NoteType.AUGER to "احفر بالمثقاب",
        com.example.domain.model.NoteType.SIGN to "وقّع البايل",
        com.example.domain.model.NoteType.ALIGNMENT to "اضبط المحاذاة",
        com.example.domain.model.NoteType.LEVEL to "اضبط المستوى",
        com.example.domain.model.NoteType.READY to "جهّز البايل للخرسانة",
        com.example.domain.model.NoteType.DIST to "حرّك البايل (وفق المسافة)",
        com.example.domain.model.NoteType.HANDOVER to "جهّز البايل للتسليم",
      )
    expected.forEach { (type, title) ->
      val notes = if (type == com.example.domain.model.NoteType.DIST) PileNotes(dist = DistMoveNote(v = "2")) else PileNotes()
      assertEquals(title, PilingMath.instructionTitleAr(type, notes, language = "ar"))
    }
    assertEquals(
      "احفر لأسفل باستخدام DTH",
      PilingMath.instructionTitleAr(
        com.example.domain.model.NoteType.DTH,
        PileNotes(dth = com.example.domain.model.DthNote(mode = "down")),
      ),
    )
    assertEquals(
      "حرّك البايل (الحفر بطريقة DTH)",
      PilingMath.instructionTitleAr(
        com.example.domain.model.NoteType.DTH,
        PileNotes(dth = com.example.domain.model.DthNote(mode = "shift")),
      ),
    )
  }

  @Test
  fun uiTranslationCatalog_coversCoreScreensAndReportControls() {
    val keys =
      listOf(
        "Notes options",
        "Close point editor?",
        "Apply to %1\$d points",
        "Invalid movement value",
        "A4 preview · All pages (%1\$d)",
        "Set site directions",
        "Save non-conformance report PDF",
        "Distance (m)",
        "Move amount (cm - optional)",
        "Note (optional)",
        "Value (cm)",
        "Ready for handover status",
      )
    val arabic = com.example.ui.theme.stringsFor("ar")
    val english = com.example.ui.theme.stringsFor("en")
    assertEquals("جهّز البايل للتسليم", arabic["Ready for handover"])
    assertEquals("جاهز للتسليم", arabic["Ready for handover status"])
    keys.forEach { key ->
      val translation = arabic[key]
      assertTrue("$key must have an Arabic UI translation", translation.any { it in '\u0600'..'\u06FF' })
      assertEquals(key, english[key])
    }
  }

  @Test
  fun legacyDefaultLabelsAndPlaceholdersRemainLanguageNeutral() {
    val appearance =
      com.example.domain.model.ReportAppearanceConfig(
        dashboardTitle = "Dashboard",
        rowScreenTitle = "Drilling grid",
        fixedSlopeLabel = "Fixed",
        actualSlopeLabel = "Actual",
      )
    assertEquals("Dashboard", appearance.dashboardTitle(language = "en"))
    assertEquals("لوحة التحكم", appearance.dashboardTitle(language = "ar"))
    assertEquals("Drilling grid", appearance.rowScreenTitle(language = "en"))
    assertEquals("شبكة الحفر", appearance.rowScreenTitle(language = "ar"))
    assertEquals("Fixed", appearance.fixedSlopeLabel(language = "en"))
    assertEquals("ثابت", appearance.fixedSlopeLabel(language = "ar"))
    assertEquals("Actual", appearance.actualSlopeLabel(language = "en"))
    assertEquals("فعلي", appearance.actualSlopeLabel(language = "ar"))

    listOf("", "ملاحظة (اختياري)", "Note (optional)").forEach { value ->
      val comment = com.example.domain.model.CustomCommentType(id = "c1", name = "Review", placeholder = value)
      assertEquals("Note (optional)", comment.placeholder(language = "en"))
      assertEquals("ملاحظة (اختياري)", comment.placeholder(language = "ar"))
    }
    val custom = com.example.domain.model.CustomCommentType(id = "c2", name = "Review", placeholder = "Enter details")
    assertEquals("Enter details", custom.placeholder(language = "en"))
    assertEquals("Enter details", custom.placeholder(language = "ar"))

    val decodedTitles =
      PilingSerializer.decodeNoteTypeTitles(
        """{"auger":"Auger Drilling","dth":"حفر DTH","level":"Custom level"}"""
      )
    assertEquals(mapOf("level" to "Custom level"), decodedTitles)
    val encodedTitles =
      PilingSerializer.decodeNoteTypeTitles(
        PilingSerializer.encodeNoteTypeTitles(
          mapOf("auger" to "حفر أوجر", "dth" to "DTH Drilling", "level" to "Custom level")
        )
      )
    assertEquals(mapOf("level" to "Custom level"), encodedTitles)
  }

  @Test
  fun textReportsAndInstructionsSwitchLanguageWithoutTranslatingUserNotes() {
    val cells =
      mapOf(
        com.example.domain.model.PointCoord(4, 2) to
          PileNotes(auger = AugerNote(sg = "y", note = "Hard rock"), ready = ""),
      )
    val english =
      PilingMath.buildTextReport(
        block = "B12",
        row = 1,
        rowCells = cells,
        rowActualSlopes = emptyMap(),
        noteTypeTitles = mapOf("auger" to "حفر أوجر"),
        language = "en",
      )
    val arabic =
      PilingMath.buildTextReport(
        block = "B12",
        row = 1,
        rowCells = cells,
        rowActualSlopes = emptyMap(),
        noteTypeTitles = mapOf("auger" to "Auger Drilling"),
        language = "ar",
      )
    assertTrue(english.contains("Auger Drilling"))
    assertTrue(english.contains("Ready for Concrete"))
    assertTrue(english.contains("Hard rock"))
    assertFalse(english.any { it in '\u0600'..'\u06FF' })
    assertTrue(arabic.contains("حفر أوجر"))
    assertTrue(arabic.contains("جاهز للخرسانة"))
    assertTrue(arabic.contains("Hard rock"))
    assertFalse(arabic.contains("Auger Drilling"))

    val limits = (1 until PilingConstants.COLS).associateWith { DistanceLimit("5.40", "5.50") }
    val gaps = (1 until PilingConstants.COLS).associateWith { "5.45" }
    val instructions =
      PilingMath.buildStructuredLineInstructions(
        line = 4,
        cells = emptyMap(),
        gapInputs = gaps,
        limits = limits,
        actualSlope = null,
        fixedSlopeRow = null,
        language = "en",
      )
    assertTrue(instructions.isNotEmpty())
    assertFalse((instructions.flatMap { it.items }.flatMap { listOf(it.title, it.detail) }).any { it.any { ch -> ch in '\u0600'..'\u06FF' } })
    val instructionText =
      PilingMath.formatLineInstructionsAsText(
        block = "B12",
        row = 1,
        line = 4,
        groups = instructions,
        language = "en",
      )
    assertFalse(instructionText.any { it in '\u0600'..'\u06FF' })
  }

  @Test
  fun slopeSpreadsheetTemplateFollowsSelectedLanguage() {
    fun xml(language: String): String =
      java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(com.example.data.export.SlopeSpreadsheetCodec.createTemplateXlsxBytes(language = language)))
        .use { zip ->
          buildString {
            while (true) {
              val entry = zip.nextEntry ?: break
              if (entry.name.endsWith(".xml")) append(zip.readBytes().toString(Charsets.UTF_8))
            }
          }
        }
    assertFalse(xml("en").any { it in '\u0600'..'\u06FF' })
    assertTrue(xml("ar").any { it in '\u0600'..'\u06FF' })
  }

  @Test
  fun xlsxTemplate_roundTripsThroughSlopeImporter() {
    val xlsxBytes = SlopeSpreadsheetCodec.createTemplateXlsxBytes()
    val res = SlopeSpreadsheetCodec.importFromStream(xlsxBytes, "Slope_Template.xlsx", "B1", 1)
    assertEquals(1, res.blocksCount)
    assertEquals(1, res.rowsCount)
    val entity = res.entities.first()
    assertEquals("B85", entity.block)
    assertEquals(1, entity.row)
    val vals = PilingSerializer.decodeSlopeValues(entity.valuesJson)
    assertEquals(88.5221, vals[0]!!, 0.0001)
    assertEquals('S', entity.directions[4])
  }

  @Test
  fun scopedTextReport_keepsRowsSeparateWhenScopeIsSet() {
    val cellsByRow =
      mapOf(
        1 to mapOf(com.example.domain.model.PointCoord(1, 2) to PileNotes(ready = "")),
        3 to mapOf(com.example.domain.model.PointCoord(5, 6) to PileNotes(customNotes = mapOf("c1" to "OK"))),
      )
    val report =
      PilingMath.buildScopedTextReport(
        block = "B12",
        scopeRow = 3,
        cellsByRow = cellsByRow,
        actualSlopesByRow = emptyMap(),
      )
    assertTrue(report.contains("Mechanical pilling self 4"))
    assertTrue(report.contains("*B12 - R3*"))
    assertTrue(!report.contains("▫️ *R1*"))
    assertTrue(!report.contains("*C1*"))
    assertTrue(report.contains("• *C5* P6 (OK)"))
  }

  @Test
  fun alignment_labelAndLegacyJsonMigrationWork() {
    assertEquals("ألاينمنت", com.example.domain.model.NoteType.ALIGNMENT.arabicName)
    assertEquals("Alignment", com.example.domain.model.NoteType.ALIGNMENT.englishName)
    assertEquals("Al", com.example.domain.model.NoteType.ALIGNMENT.symbol)
    assertEquals(
      com.example.domain.model.NoteType.ALIGNMENT,
      com.example.domain.model.NoteType.fromKey("layman"),
    )
    val legacyDecoded = PilingSerializer.decodePileNotes("""{"layman":"2.5"}""")
    assertEquals("2.5", legacyDecoded.alignment)
    assertEquals("Al 2.5", PilingMath.matrixTokenLabel(com.example.domain.model.NoteType.ALIGNMENT, legacyDecoded))
    assertEquals("2.5 سم", PilingMath.formatArabicDetail(com.example.domain.model.NoteType.ALIGNMENT, legacyDecoded))
  }

  @Test
  fun roomDatabase_persistsMechanicalPilingReportData() = runTest {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val db =
      androidx.room.Room.inMemoryDatabaseBuilder(
          context,
          com.example.data.local.PilingDatabase::class.java,
        )
        .allowMainThreadQueries()
        .build()
    try {
      val dao = db.pilingDao()
      val report =
        com.example.data.local.ReportSnapshotEntity(
          reportTitle = "Mechanical pilling self 4",
          block = "B12",
          row = 2,
          scopeLabel = "Row 2",
          modeKey = "list",
          reportText = "*Mechanical pilling self 4*\n📍 *B12 - R2*",
          noteCount = 4,
          createdAt = 123456L,
        )
      val id = dao.insertReportSnapshot(report)
      assertTrue(id > 0L)
      val list = dao.observeReportSnapshots().first()
      assertEquals(1, list.size)
      assertEquals("Mechanical pilling self 4", list.first().reportTitle)
      assertEquals("B12", list.first().block)
      assertEquals(4, list.first().noteCount)
      dao.deleteReportSnapshot(id)
      val afterDelete = dao.observeReportSnapshots().first()
      assertTrue(afterDelete.isEmpty())
    } finally {
      db.close()
    }
  }

  @Test
  fun roomDashboard_countsTotalReportsAndCompletedProjectsToday() = runTest {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val db =
      androidx.room.Room.inMemoryDatabaseBuilder(
          context,
          com.example.data.local.PilingDatabase::class.java,
        )
        .allowMainThreadQueries()
        .build()
    try {
      val dao = db.pilingDao()
      val startOfToday = 1_000_000L
      val yesterday = startOfToday - 10_000L
      val today = startOfToday + 5_000L

      // 1 report yesterday (counted in total reports, NOT in projects completed today)
      dao.insertReportSnapshot(
        com.example.data.local.ReportSnapshotEntity(
          reportTitle = "Mechanical pilling self 4",
          block = "B5",
          row = 1,
          scopeLabel = "Row 1",
          modeKey = "list",
          reportText = "old report",
          noteCount = 2,
          createdAt = yesterday,
        )
      )
      // 1 report today on B12
      dao.insertReportSnapshot(
        com.example.data.local.ReportSnapshotEntity(
          reportTitle = "Mechanical pilling self 4",
          block = "B12",
          row = 1,
          scopeLabel = "Row 1",
          modeKey = "circles",
          reportText = "today report",
          noteCount = 3,
          createdAt = today,
        )
      )
      // 1 handover cell today on B85 (adds another completed project today) + 1 non-handover today on B90
      dao.upsertCell(
        PileCellEntity(
          id = "B85|1|1|1",
          block = "B85",
          row = 1,
          line = 1,
          col = 1,
          notesJson = PilingSerializer.encodePileNotes(PileNotes(handover = "OK")),
          hasComment = true,
          updatedAt = today,
        )
      )
      dao.upsertCell(
        PileCellEntity(
          id = "B90|1|1|1",
          block = "B90",
          row = 1,
          line = 1,
          col = 1,
          notesJson = PilingSerializer.encodePileNotes(PileNotes(ready = "")),
          hasComment = true,
          updatedAt = today,
        )
      )

      val reports = dao.observeReportSnapshots().first()
      val cells = dao.observeAllCells().first()
      assertEquals(2, dao.observeTotalReportsCount().first())
      assertEquals(2, completedProjectsTodayCount(reports, cells, AppSettings(), startOfToday))
      assertEquals(
        1,
        completedProjectsTodayCount(
          reports,
          cells,
          AppSettings(visibleExteriorLines = emptySet()),
          startOfToday,
        ),
      )
    } finally {
      db.close()
    }
  }

  @Test
  fun dashboardBlockCounts_ignoreCommentsOnHiddenExteriorLines() {
    fun cell(block: String, line: Int) =
      PileCellEntity(
        id = "$block|1|$line|1",
        block = block,
        row = 1,
        line = line,
        col = 1,
        notesJson = PilingSerializer.encodePileNotes(PileNotes(auger = AugerNote(sg = "y"))),
        hasComment = true,
        updatedAt = 1L,
      )
    val cells = listOf(cell("B1", 1), cell("B1", 4), cell("B2", 2))

    assertEquals(
      mapOf("B1" to 2, "B2" to 1),
      visibleBlockCommentCounts(cells, AppSettings()),
    )
    assertEquals(
      mapOf("B1" to 1),
      visibleBlockCommentCounts(cells, AppSettings(visibleExteriorLines = setOf(3))),
    )
    assertEquals(
      mapOf("B1" to 1),
      visibleBlockCommentCounts(cells, AppSettings(visibleExteriorLines = emptySet())),
    )
    assertEquals(3, cells.size)
  }

  @Test
  fun gridJumpIndex_usesFilteredLinePositionAndFixedHeaders() {
    val visibleLines = listOf(2, 4, 5, 6)
    assertEquals(3, com.example.ui.components.gridItemIndexForLine(4, visibleLines, hasInfoBanner = false))
    assertEquals(4, com.example.ui.components.gridItemIndexForLine(4, visibleLines, hasInfoBanner = true))
    assertEquals(null, com.example.ui.components.gridItemIndexForLine(1, visibleLines, hasInfoBanner = false))
  }

  @Test
  @Config(qualifiers = "w360dp-h900dp-xhdpi")
  fun tJointLinesSheet_togglesSelectsAllAndClears() {
    var selected by androidx.compose.runtime.mutableStateOf(emptySet<Int>())
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme(themeMode = "light", language = "en") {
        com.example.ui.components.TJointLinesSheet(
          linePrefix = "C",
          tJointLines = selected,
          onToggleLine = { line, checked ->
            selected = if (checked) selected + line else selected - line
          },
          onSelectAll = { selected = (1..PilingConstants.LINES).toSet() },
          onClearAll = { selected = emptySet() },
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("t_joint_lines_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("t_joint_line_1_switch").performScrollTo().assertIsOff().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("t_joint_line_1_switch").assertIsOn()
    assertEquals(setOf(1), selected)

    composeTestRule.onNodeWithTag("select_all_t_joint_lines_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals((1..PilingConstants.LINES).toSet(), selected)

    composeTestRule.onNodeWithTag("clear_all_t_joint_lines_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(emptySet<Int>(), selected)
    composeTestRule.onNodeWithTag("t_joint_line_1_switch").assertIsOff()
  }

  @Test
  @Config(qualifiers = "w360dp-h900dp-xhdpi")
  fun tJointLinesSheet_fits360dpDarkMode() = assertTJointLinesSheetFits("dark")

  @Test
  @Config(qualifiers = "w393dp-h900dp-xhdpi")
  fun tJointLinesSheet_fits393dpLightMode() = assertTJointLinesSheetFits("light")

  @Test
  @Config(qualifiers = "w393dp-h900dp-xhdpi")
  fun tJointLinesSheet_fits393dpDarkMode() = assertTJointLinesSheetFits("dark")

  @Test
  @Config(qualifiers = "w412dp-h900dp-xhdpi")
  fun tJointLinesSheet_fits412dpLightMode() = assertTJointLinesSheetFits("light")

  @Test
  @Config(qualifiers = "w412dp-h900dp-xhdpi")
  fun tJointLinesSheet_fits412dpDarkMode() = assertTJointLinesSheetFits("dark")

  private fun assertTJointLinesSheetFits(themeMode: String) {
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme(themeMode = themeMode, language = "ar") {
        com.example.ui.components.TJointLinesSheet(
          linePrefix = "C",
          tJointLines = setOf(2, 54),
          onToggleLine = { _, _ -> },
          onSelectAll = {},
          onClearAll = {},
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("t_joint_lines_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("t_joint_line_1_switch").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("t_joint_line_54_switch").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("select_all_t_joint_lines_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("clear_all_t_joint_lines_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("t_joint_lines_done").performScrollTo().assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w360dp-h900dp-xhdpi")
  fun gridBoard_marksOnlySelectedTJointLines() {
    var themeMode by androidx.compose.runtime.mutableStateOf("light")
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme(themeMode = themeMode, language = "en") {
        com.example.ui.components.PilingGridBoard(
          rowCells = emptyMap(),
          rowActualSlopes = emptyMap(),
          slopeRow = null,
          linePrefix = "C",
          tJointLines = setOf(2, 54),
          activeFilter = null,
          multiSelectMode = false,
          selectedPoints = emptySet(),
          penMode = false,
          onDotClick = {},
          onLineLabelClick = {},
        )
      }
    }

    listOf("light", "dark").forEach { mode ->
      composeTestRule.runOnIdle { themeMode = mode }
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("piling_grid_list").performScrollToNode(hasTestTag("line_header_2"))
      composeTestRule.onNodeWithTag("t_joint_badge_2", useUnmergedTree = true).assertIsDisplayed()
      composeTestRule.onNodeWithTag("t_joint_badge_3", useUnmergedTree = true).assertDoesNotExist()
      composeTestRule.onNodeWithTag("piling_grid_list").performScrollToNode(hasTestTag("line_header_54"))
      composeTestRule.onNodeWithTag("t_joint_badge_54", useUnmergedTree = true).assertIsDisplayed()
    }
  }

  @Test
  fun matrixReport_hiddenOnlyFixedSlopesDoNotCreateBlankPages() {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val generator = com.example.data.export.PdfReportGenerator(context)
    val fixed =
      com.example.domain.model.SlopeRowData(
        values = List(PilingConstants.LINES) { if (it == 0) 88.52 else null },
        directions = "N".repeat(PilingConstants.LINES),
      )

    assertEquals(
      null,
      generator.generatePdfBytes(
        mode = com.example.domain.model.ReportMode.MATRIX,
        block = "B12",
        row = 1,
        rowCells = emptyMap(),
        rowActualSlopes = emptyMap(),
        fixedSlopeRow = fixed,
        limits = emptyMap(),
        visibleExteriorLines = emptySet(),
      ),
    )
    assertEquals(
      null,
      generator.generateHighResPngBytes(
        mode = com.example.domain.model.ReportMode.MATRIX,
        block = "B12",
        row = 1,
        rowCells = emptyMap(),
        rowActualSlopes = emptyMap(),
        fixedSlopeRow = fixed,
        limits = emptyMap(),
        visibleExteriorLines = emptySet(),
      ),
    )
  }

  @Test
  fun reportImages_tJointSelectionAloneCreatesContentInEveryVisualMode() {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val generator = com.example.data.export.PdfReportGenerator(context)
    val modes =
      listOf(
        com.example.domain.model.ReportMode.LIST,
        com.example.domain.model.ReportMode.MATRIX,
        com.example.domain.model.ReportMode.DISTANCES,
        com.example.domain.model.ReportMode.CIRCLES,
        com.example.domain.model.ReportMode.SUMMARY,
      )

    modes.forEach { mode ->
      val bytes =
        generator.generateHighResPngBytes(
          mode = mode,
          block = "B12",
          row = 1,
          rowCells = emptyMap(),
          rowActualSlopes = emptyMap(),
          fixedSlopeRow = null,
          limits = emptyMap(),
          linePrefix = "C",
          tJointLines = setOf(2),
          language = "en",
        )
      assertNotNull("$mode should export T-jointing metadata", bytes)
      assertTrue("$mode PNG should not be empty", bytes!!.isNotEmpty())
    }
  }

  @Test
  fun summaryLimitStatus_ignoresExteriorLimitsWhenAllExteriorLinesAreHidden() {
    val generator = com.example.data.export.PdfReportGenerator
    val exteriorLimits = mapOf(1 to DistanceLimit("6.00", "6.15"))
    assertFalse(generator.hasConfiguredDistanceLimits(emptyMap(), exteriorLimits, emptySet()))
    assertTrue(generator.hasConfiguredDistanceLimits(emptyMap(), exteriorLimits, setOf(2)))
    assertTrue(generator.hasConfiguredDistanceLimits(mapOf(1 to DistanceLimit("5.40", "5.50")), emptyMap(), emptySet()))
  }

  @Test
  fun reportCenterSlope_placesFixedAtStartAndActualNextToCenterPile() {
    val fixed =
      com.example.domain.model.SlopeRowData(
        values = List(PilingConstants.LINES) { idx ->
          when (idx) {
            0 -> 88.52 // Line 1 (Exterior, center P7)
            4 -> 89.10 // Line 5 (Standard, center P6)
            else -> null
          }
        },
        directions = String(CharArray(PilingConstants.LINES) { if (it == 0) 'S' else 'N' }),
      )
    val actuals =
      mapOf(
        1 to com.example.domain.model.CenterSlopeActual(v = "88.50", rel = "same"),
        5 to com.example.domain.model.CenterSlopeActual(v = "89.15", rel = "opp"),
      )
    val cells =
      mapOf(
        com.example.domain.model.PointCoord(1, 7) to PileNotes(ready = ""),
        com.example.domain.model.PointCoord(1, 12) to PileNotes(auger = AugerNote(sg = "y")),
        com.example.domain.model.PointCoord(5, 6) to PileNotes(handover = "OK"),
        com.example.domain.model.PointCoord(5, 7) to
          PileNotes(lineDist = LineDistMeasurement(to = 8, v = "5.45")),
      )
    val textReport =
      PilingMath.buildTextReport(
        block = "B12",
        row = 1,
        rowCells = cells,
        rowActualSlopes = actuals,
        fixedSlopeRow = fixed,
        language = "en",
      )
    assertTrue(textReport.contains("• *C1* (Exterior) P12"))
    assertTrue(textReport.contains("*C1* (Exterior) (Fixed →88.52°) — [P7] Actual =88.50° (Matching)"))
    assertTrue(textReport.contains("*C5* (Fixed ←89.10°) — [P6] Actual ⇄89.15° (Reversed)"))

    assertEquals(
      "→88.52°",
      com.example.data.export.PdfReportGenerator.formatFixedSlopeText(88.52, 'S'),
    )
    assertEquals(
      "=88.50°",
      com.example.data.export.PdfReportGenerator.formatActualSlopeText(actuals[1]!!),
    )

    val geom = com.example.data.export.PdfReportGenerator.computeCirclesLayout(hasFixed = true, hasActual = true)
    assertTrue("Circles should be enlarged (>= 30f)", geom.circleSize >= 30f)
    assertTrue("Fixed slope slot sits before P1", geom.fixedSlopeRight < geom.p1CenterX)
    assertTrue("Actual slope slot sits immediately after P6", geom.actualSlotLeft > geom.p6CenterX + geom.circleSize / 2f)
    assertTrue("Actual slope slot sits before P7", geom.actualSlotRight < geom.p7CenterX - geom.circleSize / 2f)
  }

  @Test
  fun circlesLayout_keepsTwelveColumnsStableAndMovesActualWithCustomCenter() {
    val generator = com.example.data.export.PdfReportGenerator
    val layout = generator.computeCirclesLayout(hasFixed = true, hasActual = true)
    val radius = layout.circleSize / 2f
    val centers = (1..PilingConstants.MAX_COLS).map { layout.circleCenterX(it, true) }

    assertEquals(PilingConstants.MAX_COLS, centers.size)
    assertTrue("P1 must stay inside the left margin", centers.first() - radius >= 30f)
    assertTrue("P12 must stay inside the right margin", centers.last() + radius <= generator.PAGE_W - 30f)
    assertEquals(centers[1] - centers[0], centers[5] - centers[4], 0.01f)
    assertEquals(centers[6] - centers[5] - 54f, centers[7] - centers[6], 0.01f)

    val beforeFirst = generator.computeCirclesLayout(hasFixed = true, hasActual = true, actualAfterCol = 0)
    assertTrue(beforeFirst.actualSlotRight < beforeFirst.p1CenterX - beforeFirst.circleSize / 2f)
    assertTrue(
      "Moving the actual slot before P1 must not push P12 outside the page",
      beforeFirst.circleCenterX(PilingConstants.MAX_COLS, true) + radius <=
        generator.PAGE_W - 30f,
    )

    val custom = generator.computeCirclesLayout(hasFixed = true, hasActual = true, actualAfterCol = 4)
    val p4 = custom.circleCenterX(4, true)
    val p5 = custom.circleCenterX(5, true)
    assertTrue(custom.actualSlotLeft > p4 + custom.circleSize / 2f)
    assertTrue(custom.actualSlotRight < p5 - custom.circleSize / 2f)
  }

  @Test
  fun circlesLayout_usesElevenColumnsWhenExteriorLinesAreHidden() {
    val generator = com.example.data.export.PdfReportGenerator
    val layout =
      generator.computeCirclesLayout(
        hasFixed = false,
        hasActual = true,
        colsCount = PilingConstants.COLS,
      )
    val radius = layout.circleSize / 2f
    val centers = (1..PilingConstants.COLS).map { layout.circleCenterX(it, true) }

    assertEquals(PilingConstants.COLS, centers.size)
    assertTrue(centers.first() - radius >= 30f)
    assertTrue(centers.last() + radius <= generator.PAGE_W - 30f)
    assertEquals(centers[1] - centers[0], centers[5] - centers[4], 0.01f)
    assertEquals(centers[6] - centers[5] - 54f, centers[7] - centers[6], 0.01f)
    assertTrue(layout.actualSlotLeft > centers[5] + radius)
    assertTrue(layout.actualSlotRight < centers[6] - radius)
  }

  @Test
  fun circlesLayout_allSlopePositionsStayInsidePageWithoutOverlap() {
    val generator = com.example.data.export.PdfReportGenerator
    for (cols in listOf(PilingConstants.COLS, PilingConstants.MAX_COLS)) {
      for (after in 0 until cols) {
        val layout =
          generator.computeCirclesLayout(
            hasFixed = true,
            hasActual = true,
            actualAfterCol = after,
            colsCount = cols,
          )
        val radius = layout.circleSize / 2f
        val centers = (1..cols).map { layout.circleCenterX(it, true) }
        assertTrue(centers.first() - radius >= 30f)
        assertTrue(centers.last() + radius <= generator.PAGE_W - 30f)
        for (col in 1 until cols) {
          val available =
            centers[col] - radius - (centers[col - 1] + radius) -
              if (after > 0 && col == after) 54f else 0f
          assertTrue("Columns overlap at P$col with slope after P$after", available >= 0f)
        }
      }
    }
  }

  @get:org.junit.Rule
  val composeTestRule = androidx.compose.ui.test.junit4.createComposeRule()

  @Test
  fun bottomNavigation_switchesBetweenDashboardRowAndReports() {
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        var tab by androidx.compose.runtime.remember {
          androidx.compose.runtime.mutableStateOf(com.example.ui.AppTab.DASHBOARD)
        }
        androidx.compose.material3.Scaffold(
          bottomBar = {
            com.example.ui.PilingBottomNavigationBar(
              activeTab = tab,
              totalReportsCount = 5,
              onSelectTab = { tab = it },
            )
          }
        ) { innerPadding ->
          androidx.compose.foundation.layout.Box(
            modifier = androidx.compose.ui.Modifier.padding(innerPadding)
          ) {
            when (tab) {
              com.example.ui.AppTab.DASHBOARD -> {
                com.example.ui.components.DashboardScreen(
                  activeBlock = "B12",
                  activeRow = 1,
                  blockCommentCounts = mapOf("B12" to 4),
                  metrics =
                    com.example.domain.model.BlockDashboardMetrics(
                      readyLinesCount = 2,
                      readyLinesByRow = listOf(0, 2, 0, 0),
                      startedLinesCount = 5,
                      handoverPilesCount = 22,
                      readyLinesPilesCount = 22,
                      incompletePilesCount = 8,
                      countsByType =
                        mapOf(
                          com.example.domain.model.NoteType.AUGER to 30,
                          com.example.domain.model.NoteType.HANDOVER to 22,
                        ),
                    ),
                  totalReportsCount = 5,
                  completedProjectsTodayCount = 2,
                  savedFilesCount = 0,
                  onSelectBlock = {},
                  onFilterCommentClick = { tab = com.example.ui.AppTab.ROW },
                  onOpenMenu = {},
                )
              }
              com.example.ui.AppTab.ROW -> {
                androidx.compose.material3.Text(
                  text = "Piling Row Workspace",
                  modifier = androidx.compose.ui.Modifier.testTag("row_workspace_marker"),
                )
              }
              com.example.ui.AppTab.REPORTS -> {
                com.example.ui.components.ReportsScreen(
                  block = "B12",
                  row = 1,
                  blockCommentCounts = emptyMap(),
                  savedFilesCount = 0,
                  rowCells = emptyMap(),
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
                )
              }
              com.example.ui.AppTab.CREW -> Unit
            }
          }
        }
      }
    }

    composeTestRule.onNodeWithTag("dashboard_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dashboard_ready_lines_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("dashboard_handover_piles_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("dashboard_incomplete_piles_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("comment_card_auger").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_row").performClick()
    composeTestRule.onNodeWithTag("row_workspace_marker").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_reports").performClick()
    composeTestRule.onNodeWithTag("reports_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_crew").assertExists()
    composeTestRule.onNodeWithTag("nav_tab_dashboard").performClick()
    composeTestRule.onNodeWithTag("dashboard_screen").assertIsDisplayed()
  }

  @Test
  fun dashboardMetrics_computesReadyLinesFor12PileExteriorAnd11PileStandardLines() {
    val row1 = mutableMapOf<com.example.domain.model.PointCoord, PileNotes>()
    // Line 1 (Exterior): all 12 piles have HANDOVER + all 11 gaps have distance -> READY Exterior line!
    for (col in 1..PilingConstants.EXTERIOR_COLS) {
      row1[com.example.domain.model.PointCoord(1, col)] =
        PileNotes(
          handover = "OK",
          lineDist = if (col < PilingConstants.EXTERIOR_COLS) LineDistMeasurement(to = col + 1, v = "5.45") else null,
        )
    }
    // Line 2 (Exterior): all 12 piles have HANDOVER, but gap 11->12 missing -> NOT ready line!
    for (col in 1..PilingConstants.EXTERIOR_COLS) {
      row1[com.example.domain.model.PointCoord(2, col)] =
        PileNotes(
          handover = "OK",
          lineDist = if (col < PilingConstants.EXTERIOR_COLS - 1) LineDistMeasurement(to = col + 1, v = "5.45") else null,
        )
    }
    // Line 4 (Standard): all 11 piles have HANDOVER + all 10 gaps have distance -> READY Standard line!
    for (col in 1..PilingConstants.COLS) {
      row1[com.example.domain.model.PointCoord(4, col)] =
        PileNotes(
          handover = "OK",
          lineDist = if (col < PilingConstants.COLS) LineDistMeasurement(to = col + 1, v = "5.45") else null,
        )
    }
    // Line 5: 3 piles with AUGER (incomplete)
    for (col in 1..3) {
      row1[com.example.domain.model.PointCoord(5, col)] = PileNotes(auger = AugerNote(sg = "y"))
    }

    val metrics = PilingMath.computeBlockDashboardMetrics(mapOf(1 to row1))
    assertEquals(2, metrics.readyLinesCount)
    assertEquals(2, metrics.readyLinesByRow[1])
    assertEquals(35, metrics.handoverPilesCount) // 12 + 12 + 11
    assertEquals(23, metrics.readyLinesPilesCount) // 12 (Line 1) + 11 (Line 4)
    assertEquals(3, metrics.incompletePilesCount)
    assertEquals(3, metrics.countsByType[com.example.domain.model.NoteType.AUGER])
    assertEquals(35, metrics.countsByType[com.example.domain.model.NoteType.HANDOVER])
  }

  @Test
  fun lineDistancesSheet_staysOpenOnSaveAndClosesOnlyOnSaveAndClose() {
    var open = true
    var saveCount = 0
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        if (open) {
          com.example.ui.components.LineDistancesSheet(
            line = 1,
            rowCells = emptyMap(),
            limits = emptyMap(),
            actualSlope = null,
            fixedSlopeRow = null,
            onChangeLine = {},
            onSaveLine = { _, _, _ -> saveCount++ },
            onAutoAdjust = { _, _ -> },
            onOpenLimits = {},
            onDismiss = { open = false },
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("dist_gap_1").performTextInput("5.45")
    composeTestRule.onNodeWithTag("dist_save_line_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue("Sheet must stay open after saving line", open)
    assertEquals(1, saveCount)

    composeTestRule.onNodeWithTag("dist_save_and_close_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue("Sheet must close when pressing Save & Close", !open)
    assertEquals(2, saveCount)
  }

  @Test
  fun linePrefix_customizationUpdatesTextReportsAndUiLabels() {
    assertEquals("M", PilingMath.normalizeLinePrefix(" m "))
    assertEquals("C", PilingMath.normalizeLinePrefix("   "))
    assertEquals("س", PilingMath.normalizeLinePrefix("س"))
    assertEquals("M12", PilingMath.formatLineCode(12, "m"))

    val cells =
      mapOf(
        com.example.domain.model.PointCoord(1, 3) to PileNotes(ready = ""),
        com.example.domain.model.PointCoord(4, 3) to PileNotes(ready = ""),
      )
    val textReport =
      PilingMath.buildTextReport(
        block = "B12",
        row = 1,
        rowCells = cells,
        rowActualSlopes = emptyMap(),
        fixedSlopeRow = null,
        linePrefix = "M",
        language = "en",
      )
    assertTrue(textReport.contains("• *M1* (Exterior) P3"))
    assertTrue(textReport.contains("• *M4* P3"))

    val scopedReport =
      PilingMath.buildScopedTextReport(
        block = "B12",
        scopeRow = null,
        cellsByRow = mapOf(2 to cells),
        actualSlopesByRow = emptyMap(),
        linePrefix = "K",
        language = "en",
      )
    assertTrue(scopedReport.contains("• *K1* (Exterior) P3"))
    assertTrue(scopedReport.contains("• *K4* P3"))

    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        var prefix by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("C") }
        var showPicker by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        androidx.compose.foundation.layout.Column {
          com.example.ui.components.LinePrefixPillButton(
            linePrefix = prefix,
            onClick = { showPicker = true },
            modifier = androidx.compose.ui.Modifier.testTag("test_prefix_pill"),
          )
          androidx.compose.material3.Text(
            text = PilingMath.formatLineCode(1, prefix),
            modifier = androidx.compose.ui.Modifier.testTag("test_line_code_text"),
          )
          if (showPicker) {
            com.example.ui.components.LinePrefixPickerDialog(
              currentPrefix = prefix,
              onSelect = {
                prefix = it
                showPicker = false
              },
              onDismiss = { showPicker = false },
            )
          }
        }
      }
    }

    composeTestRule.onNodeWithTag("test_prefix_pill").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("line_prefix_option_M").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("M1").assertIsDisplayed()
  }

  @Test
  fun highResImageExport_producesValidHighResolutionPngBytes() {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val generator = com.example.data.export.PdfReportGenerator(context)
    assertEquals("Mechanical pilling self 4", com.example.data.export.PdfReportGenerator.REPORT_BRAND_TITLE)

    val cells =
      mapOf(
        com.example.domain.model.PointCoord(1, 1) to PileNotes(auger = AugerNote(sg = "y")),
        com.example.domain.model.PointCoord(1, 6) to PileNotes(handover = "OK"),
        com.example.domain.model.PointCoord(1, 7) to
          PileNotes(lineDist = LineDistMeasurement(to = 8, v = "5.45")),
        com.example.domain.model.PointCoord(2, 6) to PileNotes(ready = ""),
        com.example.domain.model.PointCoord(2, 7) to
          PileNotes(lineDist = LineDistMeasurement(to = 8, v = "5.30")),
      )
    val fixed =
      com.example.domain.model.SlopeRowData(
        values = List(PilingConstants.LINES) { idx -> if (idx == 0) 88.52 else if (idx == 1) 89.10 else null },
        directions = String(CharArray(PilingConstants.LINES) { idx -> if (idx == 0) 'S' else 'N' }),
      )
    val actuals =
      mapOf(
        1 to com.example.domain.model.CenterSlopeActual(v = "88.50", rel = "same"),
        2 to com.example.domain.model.CenterSlopeActual(v = "89.15", rel = "opp"),
      )

    for (mode in com.example.domain.model.ReportMode.entries) {
      val pngBytes =
        generator.generateHighResPngBytes(
          mode = mode,
          block = "B12",
          row = 1,
          rowCells = cells,
          rowActualSlopes = actuals,
          fixedSlopeRow = fixed,
          limits = mapOf(7 to DistanceLimit("5.40", "5.50")),
          linePrefix = "M",
        )!!
      assertTrue("PNG bytes for $mode should be non-empty", pngBytes.size > 1000)
      assertEquals(0x89.toByte(), pngBytes[0])
      assertEquals(0x50.toByte(), pngBytes[1])
      assertEquals(0x4E.toByte(), pngBytes[2])
      assertEquals(0x47.toByte(), pngBytes[3])

      val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
      android.graphics.BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size, opts)
      assertTrue("HD PNG width for $mode should be >= 1900px, was ${opts.outWidth}", opts.outWidth >= 1900)
      assertTrue("HD PNG height for $mode should be >= 2500px, was ${opts.outHeight}", opts.outHeight >= 2500)
    }
  }

  @Test
  fun appearanceConfig_serializationAndReportCustomizationWork() {
    assertEquals("#7C4DFF", PilingMath.normalizeHexColor(" 7c4dff ", "#0284C7"))
    assertEquals("#0284C7", PilingMath.normalizeHexColor("bad", "#0284C7"))

    val custom =
      com.example.domain.model.ReportAppearanceConfig(
        reportTitle = "مشروع البرج الشمالي",
        dashboardTitle = "لوحة الموقع",
        rowScreenTitle = "صفوف البايلات",
        fixedSlopeLabel = "المصمم",
        actualSlopeLabel = "المنفذ",
        p6ColorHex = "#7C4DFF",
        titleColorHex = "#1E3A8A",
        textColorHex = "#065F46",
        reportHeaderBgHex = "#134E4A",
        reportAccentHex = "#D6336C",
        slopeHeaderHex = "#7C2D12",
      )

    val backupJson =
      PilingSerializer.encodeBackupJson(
        activeBlock = "B12",
        activeRow = 2,
        cells = emptyList(),
        limits = emptyMap(),
        actualSlopes = emptyList(),
        importedSlopes = emptyList(),
        linePrefix = "M",
        reportAppearance = custom,
      )
    val decoded = PilingSerializer.decodeBackupJson(backupJson)
    assertEquals("M", decoded.linePrefix)
    assertEquals(custom, decoded.reportAppearance)

    val cells =
      mapOf(
        com.example.domain.model.PointCoord(1, 6) to PileNotes(handover = "OK"),
        com.example.domain.model.PointCoord(1, 7) to
          PileNotes(lineDist = LineDistMeasurement(to = 8, v = "5.45")),
      )
    val textReport =
      PilingMath.buildTextReport(
        block = "B12",
        row = 2,
        rowCells = cells,
        rowActualSlopes = mapOf(1 to com.example.domain.model.CenterSlopeActual(v = "88.90", rel = "same")),
        fixedSlopeRow = null,
        linePrefix = "M",
        reportTitle = custom.reportTitle,
      )
    assertTrue(textReport.contains("*مشروع البرج الشمالي*"))

    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val generator = com.example.data.export.PdfReportGenerator(context)
    val png =
      generator.generateHighResPngBytes(
        mode = com.example.domain.model.ReportMode.CIRCLES,
        block = "B12",
        row = 2,
        rowCells = cells,
        rowActualSlopes = mapOf(1 to com.example.domain.model.CenterSlopeActual(v = "88.90", rel = "same")),
        fixedSlopeRow =
          com.example.domain.model.SlopeRowData(
            values = List(PilingConstants.LINES) { if (it == 0) 88.80 else null },
            directions = String(CharArray(PilingConstants.LINES) { 'N' }),
          ),
        limits = mapOf(7 to DistanceLimit("5.40", "5.50")),
        linePrefix = "M",
        appearance = custom,
      )!!
    assertTrue(png.size > 1000)

    var savedConfig: com.example.domain.model.ReportAppearanceConfig? = null
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.AppearanceSettingsSheet(
          current = com.example.domain.model.ReportAppearanceConfig(),
          onSave = { savedConfig = it },
          onDismiss = {},
        )
      }
    }

    composeTestRule
      .onNodeWithTag("appearance_report_title_input")
      .performScrollTo()
      .performTextReplacement("تقرير القطاع A")
    composeTestRule
      .onNodeWithTag("appearance_dashboard_title_input")
      .performScrollTo()
      .performTextReplacement("متابعة القطاع")
    composeTestRule.onNodeWithTag("color_p6_7C4DFF").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("color_title_color_1E3A8A").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("color_text_color_065F46").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("color_header_bg_134E4A").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("appearance_save_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertNotNull(savedConfig)
    val cfg = savedConfig!!
    assertEquals("تقرير القطاع A", cfg.reportTitle)
    assertEquals("متابعة القطاع", cfg.dashboardTitle)
    assertEquals("#7C4DFF", cfg.p6ColorHex)
    assertEquals("#1E3A8A", cfg.titleColorHex)
    assertEquals("#065F46", cfg.textColorHex)
    assertEquals("#134E4A", cfg.reportHeaderBgHex)
  }

  @Test
  fun readyNoteType_usesDistinctColorFromAlignment() {
    assertEquals("#475569", com.example.domain.model.NoteType.READY.colorHex)
    assertTrue(
      "READY color must differ from ALIGNMENT color",
      com.example.domain.model.NoteType.READY.color != com.example.domain.model.NoteType.ALIGNMENT.color,
    )
  }

  @Test
  fun partialLineDistances_generateMovesAndFormatMoveText() {
    val limits = (1 until PilingConstants.COLS).associateWith { DistanceLimit(min = "5.40", max = "5.50") }
    // Only fill gaps 4 (P4->P5 = 5.38) and 5 (P5->P6 = 5.45); remaining 8 gaps are null.
    val partialVals = List<Double?>(PilingConstants.COLS - 1) { idx ->
      when (idx + 1) {
        4 -> 5.38
        5 -> 5.45
        else -> null
      }
    }
    val moves = PilingMath.solvePartialLineMoves(partialVals, limits)
    assertNotNull(moves)
    // Gap 4 needs +20mm; P6 has weight 4.0 vs P4/P5 weight 1.0, so P4 moves -20mm (2 cm) or P5 moves +20mm.
    val adjustedGap4Mm = (5.38 * 1000.0).roundToInt() + moves!![5] - moves[4]
    assertTrue("Partial gap 4 must fall within limits: $adjustedGap4Mm", adjustedGap4Mm in 5400..5500)
    // Unentered piles stay 0
    assertEquals(0, moves[1])
    assertEquals(0, moves[11])

    val planText = PilingMath.movePlanText(partialVals, limits)
    assertTrue("Move plan text should contain direct move instructions: $planText", planText.contains("حرّك 2 سم"))

    val advice = PilingMath.buildLineAdvice(4, partialVals, limits, actualSlope = null, fixedSlopeRow = null)
    assertTrue("Line advice should contain live partial move plan: $advice", advice.contains("حرّك 2 سم"))
    val adviceExt = PilingMath.buildLineAdvice(1, partialVals, limits, actualSlope = null, fixedSlopeRow = null)
    assertTrue("Exterior line advice should mention P7 and move plan: $adviceExt", adviceExt.contains("P7") && adviceExt.contains("حرّك 2 سم"))
  }

  @Test
  fun customCommentTypes_roundTripInBackupReportsMetricsAndImages() {
    val customType =
      com.example.domain.model.CustomCommentType(
        id = "custom_grout",
        name = "حقن خرسانة",
        symbol = "★",
        colorHex = "#8B5CF6",
      )
    val notes =
      PileNotes(
        ready = "تم",
        customNotes = mapOf("custom_grout" to "2 كيس"),
      )
    val cell =
      PileCellEntity(
        id = "B85|1|3|5",
        block = "B85",
        row = 1,
        line = 3,
        col = 5,
        notesJson = PilingSerializer.encodePileNotes(notes),
        hasComment = true,
        updatedAt = 555L,
      )
    val json =
      PilingSerializer.encodeBackupJson(
        activeBlock = "B85",
        activeRow = 1,
        cells = listOf(cell),
        limits = emptyMap(),
        actualSlopes = emptyList(),
        importedSlopes = emptyList(),
        customCommentTypes = listOf(customType),
      )
    val decoded = PilingSerializer.decodeBackupJson(json)
    val decodedCustom = decoded.customCommentTypes!!
    assertEquals(1, decodedCustom.size)
    assertEquals("حقن خرسانة", decodedCustom.first().name)
    assertEquals("★", decodedCustom.first().symbol)
    val decodedNotes = PilingSerializer.decodePileNotes(decoded.cells.first().notesJson)
    assertEquals("2 كيس", decodedNotes.customNotes["custom_grout"])

    val rowCells = mapOf(com.example.domain.model.PointCoord(3, 5) to decodedNotes)
    val reportText =
      PilingMath.buildTextReport(
        block = "B85",
        row = 1,
        rowCells = rowCells,
        rowActualSlopes = emptyMap(),
        customCommentTypes = listOf(customType),
        language = "en",
      )
    assertTrue("Report should include custom comment section: $reportText", reportText.contains("*حقن خرسانة* (1)"))
    assertTrue("Report should include custom pile detail: $reportText", reportText.contains("• *C3* (Exterior) P5 (2 كيس)"))

    val metrics = PilingMath.computeBlockDashboardMetrics(mapOf(1 to rowCells))
    assertEquals(1, metrics.customCounts["custom_grout"])

    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val generator = com.example.data.export.PdfReportGenerator(context)
    val png =
      generator.generateHighResPngBytes(
        mode = com.example.domain.model.ReportMode.CIRCLES,
        block = "B85",
        row = 1,
        rowCells = rowCells,
        rowActualSlopes = emptyMap(),
        fixedSlopeRow = null,
        limits = emptyMap(),
        customCommentTypes = listOf(customType),
      )!!
    assertTrue(png.size > 1000)
  }

  @Test
  fun lastEditedLine_highlightAndJumpButtonWorkInUi() {
    var jumped = false
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        androidx.compose.foundation.layout.Column {
          com.example.ui.components.PilingTopHeader(
            activeBlock = "B85",
            activeRow = 1,
            rowCounts = listOf(0, 1, 0, 0),
            blockCommentCounts = emptyMap(),
            activeFilter = null,
            lastEditedBlock = "B85",
            lastEditedRow = 1,
            lastEditedLine = 2,
            penMode = false,
            multiSelectMode = false,
            fieldMode = false,
            savedFilesCount = 0,
            onSelectBlock = {},
            onSelectRow = {},
            onOpenFilter = {},
            onTogglePen = {},
            onToggleMultiSelect = {},
            onToggleFieldMode = {},
            onJumpToLastEdited = { jumped = true },
            onOpenMenu = {},
            onHeaderColClick = {},
          )
          com.example.ui.components.PilingGridBoard(
            rowCells = mapOf(com.example.domain.model.PointCoord(2, 1) to PileNotes(auger = AugerNote(sg = "y"))),
            rowActualSlopes = emptyMap(),
            slopeRow = null,
            lastEditedLine = 2,
            activeFilter = null,
            multiSelectMode = false,
            selectedPoints = emptySet(),
            penMode = false,
            onDotClick = {},
            onLineLabelClick = {},
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("jump_last_edited_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertTrue("Jump to last edited callback must fire", jumped)
    composeTestRule.onNodeWithTag("piling_grid_list").performScrollToNode(hasTestTag("line_header_2"))
    composeTestRule.onNodeWithTag("line_header_2").assertIsDisplayed()
    composeTestRule.onNodeWithTag("last_edited_badge_2", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun rowHeader_hiddenExteriorLinesRemoveExtGeometryAndHiddenJumpTarget() {
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.PilingTopHeader(
          activeBlock = "B85",
          activeRow = 1,
          rowCounts = listOf(0, 0, 0, 0),
          blockCommentCounts = emptyMap(),
          activeFilter = null,
          lastEditedBlock = "B85",
          lastEditedRow = 1,
          lastEditedLine = 1,
          visibleExteriorLines = emptySet(),
          penMode = false,
          multiSelectMode = false,
          fieldMode = false,
          savedFilesCount = 0,
          onSelectBlock = {},
          onSelectRow = {},
          onOpenFilter = {},
          onTogglePen = {},
          onToggleMultiSelect = {},
          onToggleFieldMode = {},
          onOpenMenu = {},
          onHeaderColClick = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("jump_last_edited_button").assertDoesNotExist()
    composeTestRule.onNodeWithText("P11").assertIsDisplayed()
    composeTestRule.onNodeWithText("P12").assertDoesNotExist()
    composeTestRule.onNodeWithText("Ext★").assertDoesNotExist()
    composeTestRule.onNodeWithText("Ext").assertDoesNotExist()
  }

  @Test
  fun pointEditorSheet_showsCustomCommentAndInlineAddDialog() {
    var addedName: String? = null
    val existingCustom =
      com.example.domain.model.CustomCommentType(
        id = "c_1",
        name = "معالجة تربة",
        symbol = "T",
        colorHex = "#10B981",
      )
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.PointEditorSheet(
          coord = com.example.domain.model.PointCoord(1, 2),
          bulkCount = 0,
          block = "B85",
          row = 1,
          customCommentTypes = listOf(existingCustom),
          initialNotes = PileNotes(),
          initialCenterActual = null,
          fixedSlopeRow = null,
          onSaveSingle = { _, _, _, _ -> },
          onClearSingle = {},
          onSaveAndNext = { _, _, _ -> },
          onApplyBulk = { _, _ -> },
          onOpenLineDistances = {},
          onAddCustomComment = { name, _, _ -> addedName = name },
          onShowError = {},
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("pick_custom_c_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("add_custom_comment_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("custom_comment_name_input").performTextReplacement("حقن إسمنتي")
    composeTestRule.onNodeWithTag("custom_comment_save_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals("حقن إسمنتي", addedName)
  }

  @Test
  fun customCommentText_isReplacedOnEveryKeystroke() {
    val selected = PileNotes().withCustomType("c_1", "")
    assertEquals("", selected.customNotes["c_1"])
    val halfTyped = selected.withCustomType("c_1", "حق")
    assertEquals("حق", halfTyped.customNotes["c_1"])
    assertEquals("حقن", halfTyped.withCustomType("c_1", "حقن").customNotes["c_1"])
  }

  @Test
  fun pointEditorSheet_customCommentFieldAcceptsTyping() {
    val existingCustom =
      com.example.domain.model.CustomCommentType(
        id = "c_1",
        name = "معالجة تربة",
        symbol = "T",
        colorHex = "#10B981",
      )
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.PointEditorSheet(
          coord = com.example.domain.model.PointCoord(1, 2),
          bulkCount = 0,
          block = "B85",
          row = 1,
          customCommentTypes = listOf(existingCustom),
          initialNotes = PileNotes(),
          initialCenterActual = null,
          fixedSlopeRow = null,
          onSaveSingle = { _, _, _, _ -> },
          onClearSingle = {},
          onSaveAndNext = { _, _, _ -> },
          onApplyBulk = { _, _ -> },
          onShowError = {},
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("pick_custom_c_1").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("input_custom_c_1").performScrollTo().performTextInput("حقن")
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("input_custom_c_1").assertTextContains("حقن")
  }

  @Test
  fun noteTypeTitles_roundTripInBackupTextReportAndHdImage() {
    val titles = mapOf(
      com.example.domain.model.NoteType.AUGER.key to "أوجر معدل",
      com.example.domain.model.NoteType.READY.key to "جاهز للصب النهائي",
    )
    assertEquals("أوجر معدل", com.example.domain.model.NoteType.AUGER.displayName(titles))
    assertEquals(
      com.example.domain.model.NoteType.DTH.arabicName,
      com.example.domain.model.NoteType.DTH.displayName(titles),
    )

    val backupJson =
      PilingSerializer.encodeBackupJson(
        activeBlock = "B10",
        activeRow = 1,
        cells = emptyList(),
        limits = emptyMap(),
        actualSlopes = emptyList(),
        importedSlopes = emptyList(),
        noteTypeTitles = titles,
      )
    val decoded = PilingSerializer.decodeBackupJson(backupJson)
    assertEquals(titles, decoded.noteTypeTitles)

    val rowCells =
      mapOf(
        com.example.domain.model.PointCoord(1, 3) to PileNotes(auger = AugerNote(sg = "y")),
      )
    val report =
      PilingMath.buildTextReport(
        block = "B10",
        row = 1,
        rowCells = rowCells,
        rowActualSlopes = emptyMap(),
        noteTypeTitles = titles,
      )
    assertTrue("Text report must contain custom built-in title", report.contains("*أوجر معدل* (1)"))

    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val generator = com.example.data.export.PdfReportGenerator(context)
    val png =
      generator.generateHighResPngBytes(
        mode = com.example.domain.model.ReportMode.LIST,
        block = "B10",
        row = 1,
        rowCells = rowCells,
        rowActualSlopes = emptyMap(),
        fixedSlopeRow = null,
        limits = emptyMap(),
        noteTypeTitles = titles,
      )!!
    assertTrue(png.size > 1000)
  }

  @Test
  fun customCommentsManagerSheet_editsBuiltInTitleAndCustomComment() {
    var updatedBuiltInType: com.example.domain.model.NoteType? = null
    var updatedBuiltInTitle: String? = null
    var editCustomClicked = false
    val customList =
      listOf(
        com.example.domain.model.CustomCommentType(
          id = "c_1",
          name = "فحص تربة",
          symbol = "S",
          colorHex = "#10B981",
        )
      )

    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.CustomCommentsManagerSheet(
          customTypes = customList,
          noteTypeTitles = mapOf("auger" to "أوجر قديم"),
          onAddNew = {},
          onEditCustom = { editCustomClicked = true },
          onEditBuiltInTitle = { t, title ->
            updatedBuiltInType = t
            updatedBuiltInTitle = title
          },
          onDelete = {},
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithText("أوجر قديم").assertIsDisplayed()
    composeTestRule.onNodeWithTag("edit_builtin_title_auger").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("builtin_comment_title_input").performTextReplacement("حفر أوجر مطور")
    composeTestRule.onNodeWithTag("builtin_comment_save_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(com.example.domain.model.NoteType.AUGER, updatedBuiltInType)
    assertEquals("حفر أوجر مطور", updatedBuiltInTitle)

    composeTestRule.onNodeWithTag("edit_custom_c_1").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertTrue("Edit custom comment callback should fire", editCustomClicked)
  }

  @Test
  fun exteriorLines1To3_have12PilesAndCenterP7WhileLines4To54Have11PilesAndCenterP6() {
    for (l in 1..3) {
      assertTrue(PilingConstants.isExteriorLine(l))
      assertEquals(12, PilingConstants.colsForLine(l))
      assertEquals(7, PilingConstants.centerColForLine(l))
      assertTrue(PilingConstants.isCenterPile(l, 7))
      assertTrue(!PilingConstants.isCenterPile(l, 6))
      assertEquals(" (Exterior)", PilingConstants.lineLabelSuffix(l))
    }
    for (l in 4..PilingConstants.LINES) {
      assertTrue(!PilingConstants.isExteriorLine(l))
      assertEquals(11, PilingConstants.colsForLine(l))
      assertEquals(6, PilingConstants.centerColForLine(l))
      assertTrue(PilingConstants.isCenterPile(l, 6))
      assertTrue(!PilingConstants.isCenterPile(l, 7))
      assertEquals("", PilingConstants.lineLabelSuffix(l))
    }

    // 12-pile Exterior solver uses 11 gaps with P7 as center (weight 4.0)
    val limits = (1 until PilingConstants.EXTERIOR_COLS).associateWith { DistanceLimit(min = "5.40", max = "5.50") }
    val vals11Gaps = doubleArrayOf(5.35, 5.45, 5.45, 5.45, 5.45, 5.45, 5.45, 5.45, 5.45, 5.45, 5.56)
    val moves = PilingMath.solveLineMoves(vals11Gaps, limits)
    assertNotNull(moves)
    assertEquals(13, moves!!.size)
    for (i in 1 until PilingConstants.EXTERIOR_COLS) {
      val adjustedMm = (vals11Gaps[i - 1] * 1000.0).roundToInt() + moves[i + 1] - moves[i]
      assertTrue("Exterior gap $i adjusted=$adjustedMm", adjustedMm in 5400..5500)
    }
    assertEquals("Center P7 on Exterior should stay at 0", 0, moves[PilingConstants.EXTERIOR_MID])

    // HD PNG export succeeds with P12 data and Exterior lines 1..3
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val generator = com.example.data.export.PdfReportGenerator(context)
    val cells =
      mapOf(
        com.example.domain.model.PointCoord(1, 7) to PileNotes(ready = ""),
        com.example.domain.model.PointCoord(1, 11) to PileNotes(lineDist = LineDistMeasurement(to = 12, v = "5.46")),
        com.example.domain.model.PointCoord(1, 12) to PileNotes(handover = "OK"),
        com.example.domain.model.PointCoord(4, 6) to PileNotes(handover = "OK"),
        com.example.domain.model.PointCoord(4, 7) to PileNotes(lineDist = LineDistMeasurement(to = 8, v = "5.44")),
      )
    val actuals =
      mapOf(
        1 to com.example.domain.model.CenterSlopeActual(v = "88.50", rel = "same"),
        4 to com.example.domain.model.CenterSlopeActual(v = "89.10", rel = "opp"),
      )
    for (mode in com.example.domain.model.ReportMode.entries) {
      val png =
        generator.generateHighResPngBytes(
          mode = mode,
          block = "B12",
          row = 1,
          rowCells = cells,
          rowActualSlopes = actuals,
          fixedSlopeRow = null,
          limits = limits,
        )!!
      assertTrue("HD PNG for $mode with Exterior lines should be valid", png.size > 1000)
    }
  }

  @Test
  fun reportGenerators_hiddenExteriorLinesStillRenderStandardLines() {
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val generator = com.example.data.export.PdfReportGenerator(context)
    val cells =
      mapOf(
        com.example.domain.model.PointCoord(1, 1) to
          PileNotes(auger = AugerNote(sg = "y", note = "HIDDEN_EXTERIOR")),
        com.example.domain.model.PointCoord(4, 1) to
          PileNotes(
            auger = AugerNote(sg = "y", note = "VISIBLE_STANDARD"),
            lineDist = LineDistMeasurement(to = 2, v = "5.45"),
          ),
      )
    val actuals =
      mapOf(
        1 to com.example.domain.model.CenterSlopeActual(v = "77.77", rel = "same"),
        4 to com.example.domain.model.CenterSlopeActual(v = "88.50", rel = "same"),
      )

    // Robolectric has no working PdfDocument backend; HD PNG exercises the same drawing path.
    fun assertRenders(mode: com.example.domain.model.ReportMode, language: String) {
      val png =
        generator.generateHighResPngBytes(
          mode = mode,
          block = "B12",
          row = 1,
          rowCells = cells,
          rowActualSlopes = actuals,
          fixedSlopeRow = null,
          limits = emptyMap(),
          visibleExteriorLines = emptySet(),
          language = language,
        )
      assertNotNull("HD image for $mode in $language should render standard lines", png)
      assertTrue("HD image for $mode in $language should not be empty", png!!.size > 1000)
    }

    for (mode in com.example.domain.model.ReportMode.entries) {
      assertRenders(mode, "en")
      assertRenders(mode, "ar")
    }
  }

  @Test
  fun dashboard_rowFilterScopesChartsToSelectedRow() {
    val cellsByRow =
      mapOf(
        1 to mapOf(com.example.domain.model.PointCoord(4, 1) to PileNotes(auger = AugerNote(sg = "y"))),
        2 to mapOf(com.example.domain.model.PointCoord(4, 1) to PileNotes(ready = "")),
        3 to emptyMap(),
      )
    val metrics = PilingMath.computeBlockDashboardMetrics(cellsByRow)

    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme(language = "en") {
        com.example.ui.components.DashboardScreen(
          activeBlock = "B1",
          activeRow = 1,
          blockCommentCounts = emptyMap(),
          metrics = metrics,
          totalReportsCount = 0,
          completedProjectsTodayCount = 0,
          savedFilesCount = 0,
          onSelectBlock = {},
          onFilterCommentClick = {},
          onOpenMenu = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("dashboard_row_filter_2").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("dashboard_row_card_1").assertDoesNotExist()
    composeTestRule.onNodeWithTag("dashboard_row_card_2").assertExists()
    composeTestRule.onNodeWithTag("dashboard_row_card_3").assertDoesNotExist()

    composeTestRule.onNodeWithTag("dashboard_row_filter_all").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("dashboard_row_card_1").assertExists()
    composeTestRule.onNodeWithTag("dashboard_row_card_2").assertExists()
    composeTestRule.onNodeWithTag("dashboard_row_card_3").assertExists()
  }

  @Test
  fun gridBoardAndSheets_render12PilesOnExteriorLinesAndCenterP7() {
    var clickedCoord: com.example.domain.model.PointCoord? = null
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.PilingGridBoard(
          rowCells = mapOf(com.example.domain.model.PointCoord(1, 12) to PileNotes(auger = AugerNote(sg = "y"))),
          rowActualSlopes = mapOf(1 to com.example.domain.model.CenterSlopeActual(v = "88.5", rel = "same")),
          slopeRow = null,
          activeFilter = null,
          multiSelectMode = false,
          selectedPoints = emptySet(),
          penMode = false,
          onDotClick = { clickedCoord = it },
          onLineLabelClick = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("exterior_section_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("standard_section_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dot_1_12").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    assertEquals(com.example.domain.model.PointCoord(1, 12), clickedCoord)
    composeTestRule.onNodeWithTag("dot_4_12").assertDoesNotExist()
  }

  @Test
  fun exteriorLinesSheet_togglesEachLineAndCanHideAll() {
    var dismissed = false
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        var visible by androidx.compose.runtime.remember {
          androidx.compose.runtime.mutableStateOf(setOf(1, 3))
        }
        com.example.ui.components.ExteriorLinesSheet(
          linePrefix = "T",
          visibleExteriorLines = visible,
          onToggleLine = { line, show ->
            visible = if (show) visible + line else visible - line
          },
          onShowAll = { visible = PilingConstants.ALL_EXTERIOR_LINES },
          onHideAll = { visible = emptySet() },
          onDismiss = { dismissed = true },
        )
      }
    }

    composeTestRule.onNodeWithText("T1").assertIsDisplayed()
    composeTestRule.onNodeWithText("T2").assertIsDisplayed()
    composeTestRule.onNodeWithText("T3").assertIsDisplayed()
    composeTestRule.onNodeWithTag("exterior_line_1_switch").assertIsOn()
    composeTestRule.onNodeWithTag("exterior_line_2_switch").assertIsOff()
    composeTestRule.onNodeWithTag("exterior_line_3_switch").assertIsOn()

    composeTestRule.onNodeWithTag("exterior_line_2_switch").performClick()
    composeTestRule.onNodeWithTag("exterior_line_2_switch").assertIsOn()
    composeTestRule.onNodeWithTag("hide_all_exterior_lines_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("exterior_line_1_switch").assertIsOff()
    composeTestRule.onNodeWithTag("exterior_line_2_switch").assertIsOff()
    composeTestRule.onNodeWithTag("exterior_line_3_switch").assertIsOff()
    composeTestRule.onNodeWithTag("show_all_exterior_lines_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("exterior_line_1_switch").assertIsOn()
    composeTestRule.onNodeWithTag("exterior_line_2_switch").assertIsOn()
    composeTestRule.onNodeWithTag("exterior_line_3_switch").assertIsOn()
    composeTestRule.onNodeWithTag("exterior_lines_done").performScrollTo().performClick()
    composeTestRule.runOnIdle { assertTrue(dismissed) }
  }

  @Test
  fun gridBoard_hiddenExteriorLinesLeaveNoBlankRows() {
    var visible by androidx.compose.runtime.mutableStateOf(setOf(1, 3))
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.PilingGridBoard(
          rowCells = emptyMap(),
          rowActualSlopes = emptyMap(),
          slopeRow = null,
          linePrefix = "T",
          activeFilter = null,
          visibleExteriorLines = visible,
          multiSelectMode = false,
          selectedPoints = emptySet(),
          penMode = false,
          onDotClick = {},
          onLineLabelClick = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("line_header_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("line_header_2").assertDoesNotExist()
    composeTestRule.onNodeWithTag("line_header_3").assertIsDisplayed()
    composeTestRule.onNodeWithTag("line_header_4").assertIsDisplayed()

    composeTestRule.runOnUiThread { visible = emptySet() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("line_header_1").assertDoesNotExist()
    composeTestRule.onNodeWithTag("line_header_3").assertDoesNotExist()
    composeTestRule.onNodeWithTag("line_header_4").assertIsDisplayed()
    composeTestRule.onNodeWithTag("exterior_section_banner").assertDoesNotExist()
    composeTestRule.onNodeWithTag("standard_section_banner").assertIsDisplayed()
    composeTestRule.onNodeWithText("T4 – T54").assertIsDisplayed()
    composeTestRule.onNodeWithText("P1 – P11").assertIsDisplayed()
    composeTestRule.onNodeWithText("P11→").assertIsDisplayed()
    composeTestRule.onNodeWithText("P7★").assertDoesNotExist()
    composeTestRule.onNodeWithText("P12→").assertDoesNotExist()
  }

  @Test
  fun lineDistancesAndPointEditorSheets_adaptForExteriorLine1AndStandardLine4() {
    var line by androidx.compose.runtime.mutableIntStateOf(1)
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.LineDistancesSheet(
          line = line,
          rowCells = emptyMap(),
          limits = emptyMap(),
          actualSlope = null,
          fixedSlopeRow = null,
          onChangeLine = { line = it },
          onSaveLine = { _, _, _ -> },
          onAutoAdjust = { _, _ -> },
          onOpenLimits = {},
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("dist_gap_11").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("C1 · الخارجي").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("12 بايل (← P1 شمال · P12 جنوب →) · المركز P7").performScrollTo().assertIsDisplayed()

    composeTestRule.runOnUiThread { line = 4 }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("dist_gap_10").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("11 بايل (← P1 شمال · P11 جنوب →) · المركز P6").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("dist_gap_11").assertDoesNotExist()
  }

  @Test
  fun pointEditorSheet_showsCenterPanelOnP7ForExteriorLine1() {
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.PointEditorSheet(
          coord = com.example.domain.model.PointCoord(1, 7),
          bulkCount = 0,
          block = "B12",
          row = 1,
          centerCol = 7,
          initialNotes = PileNotes(),
          initialCenterActual = com.example.domain.model.CenterSlopeActual(v = "88.7", rel = "same"),
          fixedSlopeRow = null,
          onSaveSingle = { _, _, _, _ -> },
          onClearSingle = {},
          onSaveAndNext = { _, _, _ -> },
          onApplyBulk = { _, _ -> },
          onOpenLineDistances = {},
          onShowError = {},
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithText("C1 (الخارجي) - P7 (المركز)").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("ميل المركز (P7) · الخارجي").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun pileOrientation_p1NorthAndLastPileSouth_matchesMoveDirectionsAndLabels() {
    assertEquals("N", PilingMath.moveDirectionCode(-20))
    assertEquals("S", PilingMath.moveDirectionCode(20))

    val limits = (1 until PilingConstants.MAX_COLS).associateWith { DistanceLimit(min = "5.40", max = "5.50") }

    // Gap 1 (P1->P2) short (5.38), Gap 2 (P2->P3) already at min (5.40) -> P1 must move -20mm (North, away from P2)
    val p1Vals = listOf<Double?>(5.38, 5.40, 5.45, 5.45, 5.45, 5.45, 5.45, 5.45, 5.45, 5.45)
    val p1Moves = PilingMath.solvePartialLineMoves(p1Vals, limits, colsCount = 11, midCol = 6)!!
    assertTrue("P1 should shift negative (toward North): ${p1Moves[1]}", p1Moves[1] < 0)
    val p1Plan = PilingMath.movePlanText(p1Vals, limits, colsCount = 11, midCol = 6)
    assertTrue("P1 move should state North: $p1Plan", p1Plan.contains("P1 (بعيدًا عن P2 · شمال ←)"))

    // Gap 10 (P10->P11) short (5.38), Gap 9 (P9->P10) at min (5.40) -> P11 must move +20mm (South, away from P10)
    val p11Vals = listOf<Double?>(5.45, 5.45, 5.45, 5.45, 5.45, 5.45, 5.45, 5.45, 5.40, 5.38)
    val p11Moves = PilingMath.solvePartialLineMoves(p11Vals, limits, colsCount = 11, midCol = 6)!!
    assertTrue("P11 should shift positive (toward South): ${p11Moves[11]}", p11Moves[11] > 0)
    val p11Plan = PilingMath.movePlanText(p11Vals, limits, colsCount = 11, midCol = 6)
    assertTrue("P11 move should state South: $p11Plan", p11Plan.contains("P11 (بعيدًا عن P10 · جنوب →)"))

    // Exterior Gap 11 (P11->P12) short (5.38), Gap 10 (P10->P11) at min (5.40) -> P12 must move +20mm (South)
    val p12Vals = listOf<Double?>(5.45, 5.45, 5.45, 5.45, 5.45, 5.45, 5.45, 5.45, 5.45, 5.40, 5.38)
    val p12Moves = PilingMath.solvePartialLineMoves(p12Vals, limits, colsCount = 12, midCol = 7)!!
    assertTrue("P12 should shift positive (toward South): ${p12Moves[12]}", p12Moves[12] > 0)
    val p12Plan = PilingMath.movePlanText(p12Vals, limits, colsCount = 12, midCol = 7)
    assertTrue("P12 move should state South: $p12Plan", p12Plan.contains("P12 (بعيدًا عن P11 · جنوب →)"))
  }

  @Test
  fun shiftComment_autoAndManualAttachAndRenderAboveDistancesInReports() {
    val limits = (1 until PilingConstants.MAX_COLS).associateWith { DistanceLimit(min = "5.40", max = "5.50") }
    val rowCells =
      mapOf(
        // Exterior line 1: gap 4 (5.38 LOW) & gap 5 (5.45 OK), P5 has auto DistMoveNote ("2" cm S)
        com.example.domain.model.PointCoord(1, 4) to
          PileNotes(lineDist = LineDistMeasurement(to = 5, v = "5.38")),
        com.example.domain.model.PointCoord(1, 5) to
          PileNotes(
            dist = com.example.domain.model.DistMoveNote(v = "2", unit = "cm", dir = "S", auto = true),
            lineDist = LineDistMeasurement(to = 6, v = "5.45"),
          ),
        // Line 1: P12 manual shift without gap 11 written -> attaches to gap 11
        com.example.domain.model.PointCoord(1, 12) to
          PileNotes(dist = com.example.domain.model.DistMoveNote(v = "3", unit = "cm", dir = "S", auto = false)),
        // Line 4: P2 manual shift, only gap 2 (P2->P3) written -> attaches to gap 2
        com.example.domain.model.PointCoord(4, 2) to
          PileNotes(
            dist = com.example.domain.model.DistMoveNote(v = "0.5", unit = "m", dir = "N", auto = false),
            lineDist = LineDistMeasurement(to = 3, v = "5.44"),
          ),
        // Line 5: only a manual DistMoveNote without any lineDist
        com.example.domain.model.PointCoord(5, 1) to
          PileNotes(dist = com.example.domain.model.DistMoveNote(v = "4", unit = "cm", dir = "N", auto = false)),
      )

    val extGaps = mapOf("1|4" to "5.38", "1|5" to "5.45")
    val extResolved = com.example.data.export.PdfReportGenerator.resolveLineGapDistMoves(1, rowCells, extGaps, limits)
    assertEquals(1, extResolved[4]?.size)
    assertEquals(5, extResolved[4]?.first()?.first)
    assertEquals(
      "P5 2سم →",
      com.example.data.export.PdfReportGenerator.formatGapShiftBadge(5, extResolved[4]!!.first().second),
    )
    assertEquals(1, extResolved[11]?.size)
    assertEquals(12, extResolved[11]?.first()?.first)

    val line4Gaps = mapOf("4|2" to "5.44")
    val line4Resolved = com.example.data.export.PdfReportGenerator.resolveLineGapDistMoves(4, rowCells, line4Gaps, limits)
    assertEquals(1, line4Resolved[2]?.size)
    assertEquals(
      "← P2 0.5م",
      com.example.data.export.PdfReportGenerator.formatGapShiftBadge(2, line4Resolved[2]!!.first().second),
    )

    // User example: Pile 4 moved 2cm North points left toward P3 (←), South points right toward P5 (→)
    val p4North = com.example.domain.model.DistMoveNote(v = "2", unit = "cm", dir = "N", auto = true)
    val p4South = com.example.domain.model.DistMoveNote(v = "2", unit = "cm", dir = "S", auto = true)
    assertEquals("← P4 2سم", com.example.data.export.PdfReportGenerator.formatGapShiftBadge(4, p4North))
    assertEquals("P4 2سم →", com.example.data.export.PdfReportGenerator.formatGapShiftBadge(4, p4South))
    assertEquals("← D 2سم", PilingMath.matrixTokenLabel(com.example.domain.model.NoteType.DIST, PileNotes(dist = p4North)))
    assertEquals("D 2سم →", PilingMath.matrixTokenLabel(com.example.domain.model.NoteType.DIST, PileNotes(dist = p4South)))

    // Multi-move gap: both P4 (N) and P5 (S) attach to gap 4 when gap 4 is out-of-limits
    val multiMoveCells =
      rowCells +
        (com.example.domain.model.PointCoord(1, 4) to
          PileNotes(
            dist = com.example.domain.model.DistMoveNote(v = "1.5", unit = "cm", dir = "N", auto = true),
            lineDist = LineDistMeasurement(to = 5, v = "5.38"),
          ))
    val multiResolved = com.example.data.export.PdfReportGenerator.resolveLineGapDistMoves(1, multiMoveCells, extGaps, limits)
    assertEquals(2, multiResolved[4]?.size)
    assertEquals(listOf(4, 5), multiResolved[4]?.map { it.first })
    assertEquals(
      "← P5",
      com.example.data.export.PdfReportGenerator.formatGapShiftBadge(
        5,
        com.example.domain.model.DistMoveNote(v = "", unit = "cm", dir = "N", auto = false),
      ),
    )

    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
    val generator = com.example.data.export.PdfReportGenerator(context)
    for (mode in listOf(com.example.domain.model.ReportMode.DISTANCES, com.example.domain.model.ReportMode.CIRCLES)) {
      val pngBytes =
        generator.generateHighResPngBytes(
          mode = mode,
          block = "B12",
          row = 1,
          rowCells = multiMoveCells,
          rowActualSlopes = emptyMap(),
          fixedSlopeRow = null,
          limits = limits,
          exteriorLimits = limits,
        )
      assertNotNull("HD PNG for $mode with auto & manual dist moves must be non-null", pngBytes)
      assertTrue(pngBytes!!.size > 1000)
      assertEquals(0x89.toByte(), pngBytes[0])
      assertEquals(0x50.toByte(), pngBytes[1])
      assertEquals(0x4E.toByte(), pngBytes[2])
      assertEquals(0x47.toByte(), pngBytes[3])

      val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
      android.graphics.BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size, bounds)
      assertTrue("Expected high-res width >= 1900 for $mode, got ${bounds.outWidth}", bounds.outWidth >= 1900)
      assertTrue("Expected high-res height >= 2500 for $mode, got ${bounds.outHeight}", bounds.outHeight >= 2500)
    }

    // Also verify DISTANCES report generates even when ONLY manual DistMoveNote exists (no lineDist)
    val distOnlyCells =
      mapOf(
        com.example.domain.model.PointCoord(5, 1) to
          PileNotes(dist = com.example.domain.model.DistMoveNote(v = "4", unit = "cm", dir = "N", auto = false))
      )
    val distOnlyPng =
      generator.generateHighResPngBytes(
        mode = com.example.domain.model.ReportMode.DISTANCES,
        block = "B12",
        row = 1,
        rowCells = distOnlyCells,
        rowActualSlopes = emptyMap(),
        fixedSlopeRow = null,
        limits = limits,
      )
    assertNotNull("DISTANCES report should generate for manual DistMoveNote even without lineDist", distOnlyPng)
    assertTrue(distOnlyPng!!.size > 1000)
    assertEquals(0x89.toByte(), distOnlyPng[0])
    assertEquals(0x50.toByte(), distOnlyPng[1])
    assertEquals(0x4E.toByte(), distOnlyPng[2])
    assertEquals(0x47.toByte(), distOnlyPng[3])
  }

  @Test
  fun exteriorDistanceLimits_areSeparateFromStandardLimitsAndSavedAcrossWindowsAndBackup() {
    val stdLimits = (1..10).associateWith { DistanceLimit(min = "5.40", max = "5.50") }
    val extLimits = (1..11).associateWith { DistanceLimit(min = "6.00", max = "6.15") }
    val settings =
      com.example.domain.model.AppSettings(
        distanceLimits = stdLimits,
        exteriorDistanceLimits = extLimits,
      )

    // Exterior lines 1..3 use extLimits, standard lines 4..54 use stdLimits
    assertEquals(extLimits, settings.limitsForLine(1))
    assertEquals(extLimits, settings.limitsForLine(3))
    assertEquals(stdLimits, settings.limitsForLine(4))
    assertEquals(stdLimits, settings.limitsForLine(54))

    assertEquals(DistStatus.OK, PilingMath.distStatus("6.08", 1, settings.limitsForLine(1), colsCount = 12))
    assertEquals(DistStatus.HIGH, PilingMath.distStatus("6.08", 1, settings.limitsForLine(4), colsCount = 11))
    assertEquals(DistStatus.OK, PilingMath.distStatus("6.10", 11, settings.limitsForLine(1), colsCount = 12))

    // Backup JSON round-trip preserves both limits and exteriorLimits
    val json =
      PilingSerializer.encodeBackupJson(
        activeBlock = "B1",
        activeRow = 1,
        cells = emptyList(),
        limits = stdLimits,
        exteriorLimits = extLimits,
        actualSlopes = emptyList(),
        importedSlopes = emptyList(),
      )
    val decoded = PilingSerializer.decodeBackupJson(json)
    assertEquals("5.40", decoded.limits[1]?.min)
    assertEquals("6.00", decoded.exteriorLimits[1]?.min)
    assertEquals("6.15", decoded.exteriorLimits[11]?.max)

    // UI DistanceLimitsSheet exposes dedicated Standard (10 gaps) and Exterior (11 gaps) windows and saves both
    var savedStd: Map<Int, DistanceLimit>? = null
    var savedExt: Map<Int, DistanceLimit>? = null
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.DistanceLimitsSheet(
          currentLimits = stdLimits,
          currentExteriorLimits = extLimits,
          initialExterior = true,
          onSaveLimits = { std, ext ->
            savedStd = std
            savedExt = ext
          },
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("limits_tab_exterior").assertIsDisplayed()
    composeTestRule.onNodeWithTag("limits_tab_standard").assertIsDisplayed()
    composeTestRule.onNodeWithTag("limit_min_ext_11").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("limits_tab_standard").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("limit_min_std_10").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("limit_min_ext_11").assertDoesNotExist()
    composeTestRule.onNodeWithTag("limits_save_button").performScrollTo().performClick()

    assertEquals("5.40", savedStd?.get(1)?.min)
    assertEquals("6.00", savedExt?.get(11)?.min)
  }

  @Test
  fun pointEditorSheet_twoTabsAndInlinePileSwitchingAutoSavesWithoutClosing() {
    val savedEvents = mutableListOf<Triple<com.example.domain.model.PointCoord, PileNotes, Boolean>>()
    var rowCells by androidx.compose.runtime.mutableStateOf<Map<com.example.domain.model.PointCoord, PileNotes>>(emptyMap())

    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.PointEditorSheet(
          coord = com.example.domain.model.PointCoord(4, 4),
          bulkCount = 0,
          block = "B1",
          row = 2,
          initialNotes = PileNotes(),
          initialCenterActual = null,
          fixedSlopeRow = null,
          rowCells = rowCells,
          limits = mapOf(1 to DistanceLimit(min = "5.40", max = "5.50")),
          onSaveSingle = { pt, notes, _, silent ->
            savedEvents.add(Triple(pt, notes, silent))
            rowCells = rowCells + (pt to notes)
          },
          onClearSingle = {},
          onSaveAndNext = { _, _, _ -> },
          onApplyBulk = { _, _ -> },
          onShowError = {},
          onDismiss = {},
        )
      }
    }

    // Both tabs and all 11 piles for standard line 4 are visible inside the sheet
    composeTestRule.onNodeWithTag("point_editor_tab_comments").assertIsDisplayed()
    composeTestRule.onNodeWithTag("point_editor_tab_distances").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sheet_pile_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sheet_pile_4").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sheet_pile_11").assertIsDisplayed()
    composeTestRule.onNodeWithTag("sheet_pile_12").assertDoesNotExist()
    composeTestRule.onNodeWithText("C4 - P4").assertIsDisplayed()

    // Select a comment on P4, then tap P5 directly without tapping Save first
    composeTestRule.onNodeWithTag("pick_ready").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("sheet_pile_5").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // P4 must have been silently auto-saved and active selection moved to P5
    assertEquals(1, savedEvents.size)
    assertEquals(com.example.domain.model.PointCoord(4, 4), savedEvents[0].first)
    assertTrue(savedEvents[0].second.hasType(com.example.domain.model.NoteType.READY))
    assertTrue(savedEvents[0].third)
    composeTestRule.onNodeWithText("C4 - P5").performScrollTo().assertIsDisplayed()

    // Add a comment on P5, then tap P6 -> P5 auto-saves and P6 center panel opens
    composeTestRule.onNodeWithTag("pick_sign").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("sheet_pile_6").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertEquals(2, savedEvents.size)
    assertEquals(com.example.domain.model.PointCoord(4, 5), savedEvents[1].first)
    assertTrue(savedEvents[1].second.hasType(com.example.domain.model.NoteType.SIGN))
    composeTestRule.onNodeWithText("C4 - P6 (المركز)").performScrollTo().assertIsDisplayed()

    // Switch to Distances tab inside the same sheet
    composeTestRule.onNodeWithTag("point_editor_tab_distances").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("dist_gap_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("dist_gap_10").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("auto_adjust_button").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun pointEditorSheet_exteriorLineShowsAll12PilesInCommentsTabAnd11GapsInDistancesTab() {
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.PointEditorSheet(
          coord = com.example.domain.model.PointCoord(1, 2),
          bulkCount = 0,
          block = "B1",
          row = 1,
          initialNotes = PileNotes(),
          initialCenterActual = null,
          fixedSlopeRow = null,
          onSaveSingle = { _, _, _, _ -> },
          onClearSingle = {},
          onSaveAndNext = { _, _, _ -> },
          onApplyBulk = { _, _ -> },
          onShowError = {},
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("sheet_pile_12").assertIsDisplayed()
    composeTestRule.onNodeWithTag("point_editor_tab_distances").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("dist_gap_11").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun dthUnspecifiedMode_omitsDrillDownAndSupportsThreeWayToggleInSheet() {
    val dthOnly = com.example.domain.model.DthNote()
    assertEquals("", dthOnly.mode)
    assertEquals("", PilingMath.formatDthEnglish(dthOnly))
    assertEquals("", PilingMath.formatArabicDetail(com.example.domain.model.NoteType.DTH, PileNotes(dth = dthOnly)))
    assertEquals("4", PilingMath.formatReportPileEnglish(com.example.domain.model.NoteType.DTH, 4, PileNotes(dth = dthOnly)))

    val dthSignedOnly = com.example.domain.model.DthNote(mode = "", sg = "y", note = "Hard rock")
    assertEquals("Signed, Hard rock", PilingMath.formatDthEnglish(dthSignedOnly))
    assertEquals("تم التوقيع · Hard rock", PilingMath.formatArabicDetail(com.example.domain.model.NoteType.DTH, PileNotes(dth = dthSignedOnly)))

    val dthDown = com.example.domain.model.DthNote(mode = "down", sg = "y")
    assertEquals("Drill Down, Signed", PilingMath.formatDthEnglish(dthDown))
    assertEquals("احفر لأسفل · تم التوقيع", PilingMath.formatArabicDetail(com.example.domain.model.NoteType.DTH, PileNotes(dth = dthDown)))

    val decodedUnspecified = PilingSerializer.decodePileNotes("""{"dth":{"sg":"n","note":""}}""")
    assertEquals("", decodedUnspecified.dth?.mode)
    val decodedExplicitDown = PilingSerializer.decodePileNotes("""{"dth":{"mode":"down","sg":"n","note":""}}""")
    assertEquals("down", decodedExplicitDown.dth?.mode)

    var latestNotes: PileNotes? = null
    var dismissed = false
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.PointEditorSheet(
          coord = com.example.domain.model.PointCoord(4, 3),
          bulkCount = 0,
          block = "B1",
          row = 1,
          initialNotes = PileNotes(),
          initialCenterActual = null,
          fixedSlopeRow = null,
          onSaveSingle = { _, n, _, _ -> latestNotes = n },
          onClearSingle = {},
          onSaveAndNext = { _, _, _ -> },
          onApplyBulk = { _, _ -> },
          onShowError = {},
          onDismiss = { dismissed = true },
        )
      }
    }

    composeTestRule.onNodeWithTag("pick_dth").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("dth_mode_none").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("dth_mode_down").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("dth_mode_shift").performScrollTo().assertIsDisplayed()

    // Select down, then toggle back to unspecified
    composeTestRule.onNodeWithTag("dth_mode_down").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("dth_mode_none").performScrollTo().performClick()

    // Sheet closes ONLY when pressing Save & Close
    composeTestRule.onNodeWithTag("point_close_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("point_save_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("point_save_button").assertTextContains("حفظ وإغلاق")
    composeTestRule.onNodeWithTag("point_save_button").performClick()
    composeTestRule.waitForIdle()

    assertTrue("Sheet must dismiss on Save & Close", dismissed)
    assertNotNull(latestNotes?.dth)
    assertEquals("", latestNotes?.dth?.mode)
  }

  @Test
  fun penMode_togglesDotWithoutEmittingToast() = runTest {
    val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
    val vm = com.example.ui.PilingViewModel(app)
    val emittedEvents = mutableListOf<com.example.ui.UiEvent>()
    val collectJob =
      launch(kotlinx.coroutines.Dispatchers.Unconfined) {
        vm.events.collect { emittedEvents.add(it) }
      }
    try {
      vm.penToggleDot(com.example.domain.model.PointCoord(1, 2))
      Thread.sleep(200)
      org.robolectric.shadows.ShadowLooper.idleMainLooper()
      val toasts = emittedEvents.filterIsInstance<com.example.ui.UiEvent.Toast>()
      assertTrue("Pen mode must not emit any toast, found: $toasts", toasts.isEmpty())
    } finally {
      collectJob.cancel()
    }
  }

  @Test
  fun reportPreviewScreen_displaysSummaryStatsMultiPageControlsAndFullscreenViewer() {
    val bmp1 = android.graphics.Bitmap.createBitmap(200, 280, android.graphics.Bitmap.Config.ARGB_8888)
    val bmp2 = android.graphics.Bitmap.createBitmap(200, 280, android.graphics.Bitmap.Config.ARGB_8888)
    val rowCells =
      mapOf(
        com.example.domain.model.PointCoord(1, 3) to PileNotes(auger = AugerNote(sg = "y")),
        com.example.domain.model.PointCoord(1, 4) to PileNotes(lineDist = LineDistMeasurement(to = 5, v = "5.45")),
      )

    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.ReportsScreen(
          block = "B12",
          row = 1,
          blockCommentCounts = mapOf("B12" to 2),
          savedFilesCount = 0,
          rowCells = rowCells,
          rowActualSlopes = mapOf(1 to com.example.domain.model.CenterSlopeActual(v = "89.1", rel = "same")),
          fixedSlopeRow = null,
          savedReports = emptyList(),
          previewBitmaps = listOf(bmp1, bmp2),
          isBusyExport = false,
          isBusyPreview = false,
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
        )
      }
    }

    composeTestRule.onNodeWithTag("report_summary_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("list_submode_preview").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("report_preview_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("preview_page_chip_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("preview_page_chip_2").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("معاينة A4 · صفحة 2 من 2").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("preview_zoom_in_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("preview_zoom_reset_button").assertIsDisplayed()

    composeTestRule.onNodeWithTag("report_fullscreen_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("report_fullscreen_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("fullscreen_close_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("report_fullscreen_dialog").assertDoesNotExist()
  }

  @Test
  fun alignmentEastWest_pointEditorEncodingAndCirclePdfGeneration() {
    val defaultDir = com.example.domain.model.SiteDirections()
    val westEncoded = PilingMath.encodeAlignmentNote("W", "3.5")
    val decoded = PilingMath.parseAlignmentNote(westEncoded)
    assertEquals("W", decoded.dir)
    assertEquals("3.5", decoded.v)
    assertTrue(PilingMath.formatArabicDetail(com.example.domain.model.NoteType.ALIGNMENT, PileNotes(alignment = westEncoded), defaultDir).contains("تحريك للغرب"))
    assertTrue(PilingMath.formatArabicDetail(com.example.domain.model.NoteType.ALIGNMENT, PileNotes(alignment = westEncoded), defaultDir).contains("↑"))
    assertTrue(PilingMath.matrixTokenLabel(com.example.domain.model.NoteType.ALIGNMENT, PileNotes(alignment = westEncoded), defaultDir).contains("↑W"))

    // Legacy numeric alignment still parses gracefully
    val legacy = PilingMath.parseAlignmentNote("2.5")
    assertEquals("", legacy.dir)
    assertEquals("2.5", legacy.legacyText)

    var latestNotes: PileNotes? = null
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.PointEditorSheet(
          coord = com.example.domain.model.PointCoord(10, 4),
          bulkCount = 0,
          block = "B1",
          row = 1,
          initialNotes = PileNotes(),
          initialCenterActual = null,
          fixedSlopeRow = null,
          siteDirections = defaultDir,
          onSaveSingle = { _, n, _, _ -> latestNotes = n },
          onClearSingle = {},
          onSaveAndNext = { _, _, _ -> },
          onApplyBulk = { _, _ -> },
          onShowError = {},
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("pick_alignment").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("alignment_dir_W").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("alignment_dir_E").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("alignment_cm_input").performScrollTo().performTextReplacement("4")
    composeTestRule.onNodeWithTag("point_save_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    val savedParsed = PilingMath.parseAlignmentNote(latestNotes?.alignment)
    assertEquals("W", savedParsed.dir)
    assertEquals("4", savedParsed.v)

    val rowCells =
      mapOf(
        com.example.domain.model.PointCoord(10, 4) to PileNotes(alignment = westEncoded),
        com.example.domain.model.PointCoord(10, 5) to PileNotes(alignment = PilingMath.encodeAlignmentNote("E", "2")),
      )
    val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
    val circleBytes =
      com.example.data.export.PdfReportGenerator(context).generateHighResPngBytes(
        mode = com.example.domain.model.ReportMode.CIRCLES,
        block = "B1",
        row = 1,
        rowCells = rowCells,
        rowActualSlopes = emptyMap(),
        fixedSlopeRow = null,
        limits = emptyMap(),
        siteDirections = defaultDir,
      )
    assertNotNull(circleBytes)
    assertTrue("Circle PNG with Alignment arrows should be non-empty", circleBytes!!.isNotEmpty())
  }

  @Test
  fun siteDirections_flipsArrowsPersistsBackupAndUpdatesInSheet() {
    val flipped = com.example.domain.model.SiteDirections(line1Dir = "E", pile1Dir = "S")
    assertEquals("W", flipped.lineEndDir)
    assertEquals("N", flipped.pileEndDir)
    assertEquals("↓", flipped.eastWestArrow("W"))
    assertEquals("↑", flipped.eastWestArrow("E"))
    assertEquals("←", flipped.northSouthArrow("S"))
    assertEquals("→", flipped.northSouthArrow("N"))
    assertEquals("N", PilingMath.moveDirectionCode(1, flipped))
    assertEquals("S", PilingMath.moveDirectionCode(-1, flipped))
    assertTrue(PilingMath.formatArabicDetail(com.example.domain.model.NoteType.ALIGNMENT, PileNotes(alignment = PilingMath.encodeAlignmentNote("W", "2")), flipped).contains("↓"))

    val json =
      PilingSerializer.encodeBackupJson(
        activeBlock = "B1",
        activeRow = 1,
        cells = emptyList(),
        limits = emptyMap(),
        actualSlopes = emptyList(),
        importedSlopes = emptyList(),
        reportAppearance = com.example.domain.model.ReportAppearanceConfig(),
        siteDirections = flipped,
      )
    val decodedBackup = PilingSerializer.decodeBackupJson(json)
    assertEquals("E", decodedBackup.siteDirections?.line1Dir)
    assertEquals("S", decodedBackup.siteDirections?.pile1Dir)

    var savedDirections: com.example.domain.model.SiteDirections? = null
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.SiteDirectionsSheet(
          currentDirections = com.example.domain.model.SiteDirections(),
          onSave = { savedDirections = it },
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("site_directions_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dir_line1_E").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("dir_pile1_S").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("site_directions_save_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    assertNotNull(savedDirections)
    assertEquals("E", savedDirections?.line1Dir)
    assertEquals("S", savedDirections?.pile1Dir)
  }

  @Test
  fun dashboardSeparatedRowCards_andLastEditedSapphireBadgeRenderAndInteract() {
    val sampleCells =
      mapOf(
        1 to mapOf(com.example.domain.model.PointCoord(1, 1) to PileNotes(handover = "✓")),
        2 to mapOf(com.example.domain.model.PointCoord(19, 2) to PileNotes(auger = AugerNote(sg = "y"))),
        3 to mapOf(com.example.domain.model.PointCoord(37, 3) to PileNotes(handover = "✓")),
      )
    val metrics =
      PilingMath.computeBlockDashboardMetrics(
        cellsByRow = sampleCells,
      )
    assertEquals(3, metrics.rowSummaries.size)
    assertEquals(54, metrics.rowSummaries[0].totalLines)

    var selectedRow = 1
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.DashboardScreen(
          activeBlock = "B1",
          activeRow = selectedRow,
          blockCommentCounts = mapOf("B1" to 3),
          metrics = metrics,
          totalReportsCount = 2,
          completedProjectsTodayCount = 1,
          savedFilesCount = 0,
          onSelectBlock = {},
          onSelectRow = { selectedRow = it },
          onFilterCommentClick = {},
          onOpenMenu = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("dashboard_rows_section").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("dashboard_row_card_1").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("dashboard_row_card_2").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("dashboard_row_card_3").performScrollTo().assertIsDisplayed()
    assertEquals(2, selectedRow)
  }

  @Test
  fun gridBoard_rendersSapphireLastEditedBadgeWithoutIntrinsicCrash() {
    val sampleCells =
      mapOf(
        com.example.domain.model.PointCoord(2, 1) to PileNotes(handover = "✓"),
      )
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.PilingGridBoard(
          rowCells = sampleCells,
          rowActualSlopes = emptyMap(),
          slopeRow = null,
          lastEditedLine = 2,
          activeFilter = null,
          multiSelectMode = false,
          selectedPoints = emptySet(),
          penMode = false,
          onDotClick = {},
          onLineLabelClick = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("line_header_2").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("last_edited_badge_2", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun slopeAndDthArrows_andHighlightedLineTextFormatWorkEndToEnd() {
    val defaultDir = com.example.domain.model.SiteDirections()
    val flippedDir = com.example.domain.model.SiteDirections(line1Dir = "E", pile1Dir = "S")
    assertEquals("←", defaultDir.arrowFor("N"))
    assertEquals("→", defaultDir.arrowFor("S"))
    assertEquals("↑", defaultDir.arrowFor("W"))
    assertEquals("↓", defaultDir.arrowFor("E"))
    assertEquals("←88.50°", com.example.data.export.PdfReportGenerator.formatFixedSlopeText(88.50, 'N', defaultDir))
    assertEquals("→88.50°", com.example.data.export.PdfReportGenerator.formatFixedSlopeText(88.50, 'N', flippedDir))

    val dthShift = com.example.domain.model.DthNote(mode = "shift", dirs = mapOf("N" to "3", "E" to "2"), sg = "y")
    val dthEn = PilingMath.formatDthEnglish(dthShift, defaultDir)
    assertTrue("Expected North ← 3 cm in: $dthEn", dthEn.contains("North ← 3 cm"))
    assertTrue("Expected East ↓ 2 cm in: $dthEn", dthEn.contains("East ↓ 2 cm"))

    val cells = mapOf(com.example.domain.model.PointCoord(12, 1) to PileNotes(ready = ""))
    val tReport =
      PilingMath.buildTextReport(
        block = "B5",
        row = 2,
        rowCells = cells,
        rowActualSlopes = emptyMap(),
        linePrefix = "T",
      )
    assertTrue("Report must highlight *T12* P1: $tReport", tReport.contains("• *T12* P1"))
  }

  @Test
  fun implicitHandover_automaticallyMarksCleanPilesWhenCenterBracketDistancesRecorded() {
    val cells =
      mutableMapOf(
        // Line 4 (standard 11 piles, center P6): distance before Center (P5->P6) & after Center (P6->P7)
        com.example.domain.model.PointCoord(4, 2) to PileNotes(auger = AugerNote(sg = "y")),
        com.example.domain.model.PointCoord(4, 5) to PileNotes(lineDist = LineDistMeasurement(to = 6, v = "5.45")),
        com.example.domain.model.PointCoord(4, 6) to PileNotes(lineDist = LineDistMeasurement(to = 7, v = "5.46")),
      )
    assertTrue(PilingMath.hasCenterBracketDistances(4, cells))
    assertTrue(PilingMath.isImplicitHandoverPile(4, 1, cells))
    assertTrue(!PilingMath.isImplicitHandoverPile(4, 2, cells))
    assertTrue(PilingMath.isImplicitHandoverPile(4, 6, cells))

    val metrics = PilingMath.computeBlockDashboardMetrics(mapOf(1 to cells))
    // 10 clean piles on Line 4 are implicitly ready for handover; 1 pile (P2) has Auger (incomplete)
    assertEquals(10, metrics.handoverPilesCount)
    assertEquals(1, metrics.incompletePilesCount)

    val report =
      PilingMath.buildTextReport(
        block = "B1",
        row = 1,
        rowCells = cells,
        rowActualSlopes = emptyMap(),
        linePrefix = "T",
        language = "en",
      )
    assertTrue("Report must include implicit handover section: $report", report.contains("*Ready for Handover (Auto) (10)*"))
    assertTrue(report.contains("*T4* P1, P3, P4, P5, P6, P7, P8, P9, P10, P11"))
  }

  @Test
  fun pileWithComment_isNeverCountedReadyForHandoverEvenWithStoredHandoverFlag() {
    val commentedHandoverPile =
      PileNotes(
        handover = "",
        dist = DistMoveNote(v = "2", unit = "cm", dir = "N"),
      )
    val cleanHandoverPile = PileNotes(handover = "")
    assertTrue(!PilingMath.isExplicitHandoverPile(commentedHandoverPile))
    assertTrue(PilingMath.isExplicitHandoverPile(cleanHandoverPile))
    assertTrue(!PilingMath.isExplicitHandoverPile(PileNotes(handover = "", ready = "")))

    val cells =
      mapOf(
        com.example.domain.model.PointCoord(4, 5) to PileNotes(lineDist = LineDistMeasurement(to = 6, v = "5.45")),
        com.example.domain.model.PointCoord(4, 6) to PileNotes(lineDist = LineDistMeasurement(to = 7, v = "5.46")),
        com.example.domain.model.PointCoord(4, 2) to commentedHandoverPile,
        com.example.domain.model.PointCoord(4, 3) to cleanHandoverPile,
      )

    val metrics = PilingMath.computeBlockDashboardMetrics(mapOf(1 to cells))
    // Line 4 has 11 piles: P2 carries a comment so it blocks handover; the other 10 are ready.
    assertEquals(10, metrics.handoverPilesCount)
    assertEquals(1, metrics.incompletePilesCount)
    // P2 never becomes handover-ready, so the line itself is not ready for handover.
    assertEquals(0, metrics.readyLinesCount)
  }

  @Test
  fun gridBoard_showsPileAxisHeaderAndArrowsOnPiles() {
    val cells =
      mapOf(
        com.example.domain.model.PointCoord(1, 3) to
          PileNotes(dist = DistMoveNote(v = "2", unit = "cm", dir = "N", auto = true)),
        com.example.domain.model.PointCoord(1, 5) to
          PileNotes(lineDist = LineDistMeasurement(to = 6, v = "5.45")),
        com.example.domain.model.PointCoord(1, 7) to
          PileNotes(lineDist = LineDistMeasurement(to = 8, v = "5.45")),
        com.example.domain.model.PointCoord(1, 8) to
          PileNotes(alignment = PilingMath.encodeAlignmentNote("W", "3")),
      )
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.PilingGridBoard(
          rowCells = cells,
          rowActualSlopes = emptyMap(),
          slopeRow = null,
          activeFilter = null,
          multiSelectMode = false,
          selectedPoints = emptySet(),
          penMode = false,
          onDotClick = {},
          onLineLabelClick = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("grid_pile_axis_header").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pile_arrow_1_3", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("pile_arrow_1_8", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("implicit_handover_1_1", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun pointEditorSheet_instructionsTabAutoGeneratesOrderedSeparatedCards() {
    val initialCells =
      mapOf(
        com.example.domain.model.PointCoord(4, 2) to
          PileNotes(dth = com.example.domain.model.DthNote(mode = "shift", dirs = mapOf("N" to "4"))),
        com.example.domain.model.PointCoord(4, 4) to
          PileNotes(lineDist = LineDistMeasurement(to = 5, v = "5.38")),
        com.example.domain.model.PointCoord(4, 6) to
          PileNotes(lineDist = LineDistMeasurement(to = 7, v = "5.45")),
      )
    composeTestRule.setContent {
      com.example.ui.theme.PilingNotesTheme {
        com.example.ui.components.PointEditorSheet(
          coord = com.example.domain.model.PointCoord(4, 3),
          bulkCount = 0,
          block = "B8",
          row = 1,
          linePrefix = "T",
          initialNotes = PileNotes(alignment = PilingMath.encodeAlignmentNote("W", "2")),
          initialCenterActual = null,
          fixedSlopeRow = null,
          rowCells = initialCells,
          limits = (1..10).associateWith { DistanceLimit(min = "5.40", max = "5.50") },
          onSaveSingle = { _, _, _, _ -> },
          onClearSingle = {},
          onSaveAndNext = { _, _, _ -> },
          onApplyBulk = { _, _ -> },
          onShowError = {},
          onDismiss = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("implicit_handover_banner").assertDoesNotExist()
    composeTestRule.onNodeWithTag("point_editor_tab_instructions").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("point_editor_instructions_panel").assertIsDisplayed()
    composeTestRule.onNodeWithTag("instruction_group_distances").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("instruction_group_type_dth").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("instruction_group_type_alignment").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("instruction_group_handover").assertDoesNotExist()
    composeTestRule.onNodeWithTag("copy_line_instructions_button").performScrollTo().assertIsDisplayed()
  }
}
