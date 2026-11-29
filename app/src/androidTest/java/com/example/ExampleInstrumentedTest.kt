package com.example

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.export.PdfReportGenerator
import com.example.domain.model.AugerNote
import com.example.domain.model.CenterSlopeActual
import com.example.domain.model.LineDistMeasurement
import com.example.domain.model.PileNotes
import com.example.domain.model.PointCoord
import com.example.domain.model.ReportMode
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
  @Test
  fun useAppContext() {
    val appContext = InstrumentationRegistry.getInstrumentation().targetContext
    assertEquals(BuildConfig.APPLICATION_ID, appContext.packageName)
  }

  @Test
  fun pdfReports_hiddenExteriorLinesStillRenderStandardLines() {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    val generator = PdfReportGenerator(context)
    val cells =
      mapOf(
        PointCoord(1, 1) to PileNotes(auger = AugerNote(sg = "y", note = "HIDDEN_EXTERIOR")),
        PointCoord(4, 1) to
          PileNotes(
            auger = AugerNote(sg = "y", note = "VISIBLE_STANDARD"),
            lineDist = LineDistMeasurement(to = 2, v = "5.45"),
          ),
      )
    val actuals =
      mapOf(
        1 to CenterSlopeActual(v = "77.77", rel = "same"),
        4 to CenterSlopeActual(v = "88.50", rel = "same"),
      )

    for (row in 1..com.example.domain.model.PilingConstants.ROWS) {
      for (mode in ReportMode.entries) {
        for (language in listOf("en", "ar")) {
          val pdf =
            requireNotNull(
              generator.generatePdfBytes(
                mode = mode,
                block = "B12",
                row = row,
                rowCells = cells,
                rowActualSlopes = actuals,
                fixedSlopeRow = null,
                limits = emptyMap(),
                visibleExteriorLines = emptySet(),
                language = language,
              ),
            ) { "PDF generation failed for $mode in Row $row in $language" }
          assertTrue("PDF for $mode in Row $row in $language should not be empty", pdf.size > 1000)
          assertEquals("%PDF", String(pdf.copyOfRange(0, 4), Charsets.US_ASCII))
        }
      }
    }
  }
}
