package com.example.data.export

import com.example.data.local.ImportedSlopeEntity
import com.example.data.local.PilingSerializer
import com.example.domain.model.PilingConstants
import com.example.domain.model.PilingMath
import com.example.ui.theme.stringsFor
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

data class SlopeImportResult(
  val entities: List<ImportedSlopeEntity>,
  val blocksCount: Int,
  val rowsCount: Int,
)

object SlopeSpreadsheetCodec {
  private val RX_BLK = Regex("block|بلوك|بلك", RegexOption.IGNORE_CASE)
  private val RX_LINE = Regex("line|خط|table|^[ctl]$", RegexOption.IGNORE_CASE)
  private val RX_SLOPE = Regex("slope|ميل|angle|زاوي|tilt|incl", RegexOption.IGNORE_CASE)
  private val RX_DIR = Regex("dir|اتجاه|جهة|side", RegexOption.IGNORE_CASE)
  private val RX_ROW_COL = Regex("(?:row|^r|صف)\\s*[-_ ]?(\\d)", RegexOption.IGNORE_CASE)
  private val RX_ROW_EXACT = Regex("^(row|صف|الصف)$", RegexOption.IGNORE_CASE)
  private val RX_SHEET_BLK = Regex("(?:^|[^a-z])b(?:lock)?[\\s_-]*(\\d+)|بلوك\\s*(\\d+)", RegexOption.IGNORE_CASE)
  private val RX_SHEET_ROW = Regex("(?:row|(?:^|[^a-z])r|صف)[\\s_-]*(\\d)", RegexOption.IGNORE_CASE)
  private val RX_SOUTH = Regex("جنوب|south|^s\\b", RegexOption.IGNORE_CASE)
  private val RX_NORTH = Regex("شمال|north|^n\\b", RegexOption.IGNORE_CASE)
  private val RX_NUM = Regex("[-+]?\\d+(\\.\\d+)?")

  fun importFromStream(
    bytes: ByteArray,
    fileName: String,
    defaultBlock: String,
    defaultRow: Int,
  ): SlopeImportResult {
    val isCsv = fileName.lowercase().endsWith(".csv") || fileName.lowercase().endsWith(".txt")
    val sheets: List<Pair<String, List<List<String>>>> =
      if (isCsv) {
        listOf("Slope" to parseCsv(bytes.toString(Charsets.UTF_8)))
      } else {
        parseXlsx(ByteArrayInputStream(bytes))
      }

    val acc = mutableMapOf<String, MutableMap<Int, Pair<Array<Double?>, CharArray>>>()
    var totalRowsParsed = 0

    for ((sheetName, grid) in sheets) {
      totalRowsParsed += processSheet(grid, sheetName, defaultBlock, defaultRow, acc)
    }

    if (totalRowsParsed == 0) {
      throw IllegalArgumentException("تعذر التعرف على أعمدة الميل في الملف")
    }

    val entities = mutableListOf<ImportedSlopeEntity>()
    var rowsCount = 0
    acc.forEach { (block, rowMap) ->
      rowMap.forEach { (row, pair) ->
        rowsCount++
        entities.add(
          ImportedSlopeEntity(
            id = "$block|$row",
            block = block,
            row = row,
            valuesJson = PilingSerializer.encodeSlopeValues(pair.first.toList()),
            directions = String(pair.second),
          )
        )
      }
    }

    return SlopeImportResult(
      entities = entities,
      blocksCount = acc.size,
      rowsCount = rowsCount,
    )
  }

  private fun norm(s: String?): String = s.orEmpty().trim().lowercase()

  private fun parseDir(s: String?): Char? {
    val n = norm(s)
    return when {
      RX_SOUTH.containsMatchIn(n) -> 'S'
      RX_NORTH.containsMatchIn(n) -> 'N'
      else -> null
    }
  }

  private fun parseRowNum(h: String): Int {
    val m = RX_ROW_COL.find(norm(h))
    return m?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
  }

  private fun parseCell(raw: String): Pair<Double?, Char?> {
    val normalized =
      raw.replace(Regex("[٠-٩]")) { m ->
        ('0'.code + (m.value[0].code - 0x0660)).toChar().toString()
      }.replace('٫', '.').replace(',', '.')
    val numVal = RX_NUM.find(normalized)?.value?.toDoubleOrNull()
    val dir = parseDir(raw)
    return numVal to dir
  }

  private fun putPoint(
    acc: MutableMap<String, MutableMap<Int, Pair<Array<Double?>, CharArray>>>,
    block: String,
    row: Int,
    line: Int,
    value: Double?,
    dir: Char?,
  ): Int {
    if (line !in 1..PilingConstants.LINES || row !in 1..PilingConstants.ROWS || value == null || value.isNaN()) {
      return 0
    }
    val rowMap = acc.getOrPut(block) { mutableMapOf() }
    val pair =
      rowMap.getOrPut(row) {
        arrayOfNulls<Double>(PilingConstants.LINES) to CharArray(PilingConstants.LINES) { ' ' }
      }
    pair.first[line - 1] = value
    pair.second[line - 1] = dir ?: 'N'
    return 1
  }

  private fun processSheet(
    grid: List<List<String>>,
    sheetName: String,
    defaultBlock: String,
    defaultRow: Int,
    acc: MutableMap<String, MutableMap<Int, Pair<Array<Double?>, CharArray>>>,
  ): Int {
    var headerIdx = -1
    var headers = emptyList<String>()
    for (i in 0 until minOf(grid.size, 20)) {
      val rowNorm = grid[i].map { norm(it) }
      val rCount = rowNorm.count { parseRowNum(it) > 0 }
      val hasSlopeAndLine = rowNorm.any { RX_SLOPE.containsMatchIn(it) } && rowNorm.any { RX_LINE.containsMatchIn(it) }
      if (hasSlopeAndLine || rCount >= 2) {
        headerIdx = i
        headers = rowNorm
        break
      }
    }
    if (headerIdx < 0) return 0

    val sheetBlkMatch = RX_SHEET_BLK.find(sheetName)
    val sheetBlkNum = sheetBlkMatch?.groupValues?.getOrNull(1)?.ifEmpty { null }
      ?: sheetBlkMatch?.groupValues?.getOrNull(2)?.ifEmpty { null }
    val sheetBlock = sheetBlkNum?.let { "B${it.toInt()}" } ?: ""
    val sheetRow = RX_SHEET_ROW.find(sheetName)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

    val iBlk = headers.indexOfFirst { RX_BLK.containsMatchIn(it) }
    var iLine = headers.indexOfFirst { RX_LINE.containsMatchIn(it) }
    if (iLine < 0) iLine = 0
    val iSlope = headers.indexOfFirst { RX_SLOPE.containsMatchIn(it) }
    val iDir = headers.indexOfFirst { RX_DIR.containsMatchIn(it) }
    val iRow = headers.indexOfFirst { RX_ROW_EXACT.matches(it) }

    data class RowColSpec(val idx: Int, val rowNum: Int, val isDir: Boolean)
    val rowCols =
      headers.mapIndexedNotNull { idx, h ->
        val rn = parseRowNum(h)
        if (rn > 0) RowColSpec(idx, rn, RX_DIR.containsMatchIn(h)) else null
      }

    fun resolveBlock(row: List<String>): String {
      if (iBlk >= 0 && iBlk < row.size) {
        val m = Regex("\\d+").find(row[iBlk])
        if (m != null) return "B${m.value.toInt()}"
      }
      return sheetBlock.ifEmpty { defaultBlock }
    }

    var count = 0
    for (j in (headerIdx + 1) until grid.size) {
      val row = grid[j]
      val lineCell = row.getOrNull(iLine).orEmpty()
      val lineNum = Regex("\\d+").find(lineCell)?.value?.toIntOrNull() ?: continue
      val block = resolveBlock(row)
      if (iSlope >= 0) {
        val (numVal, cellDir) = parseCell(row.getOrNull(iSlope).orEmpty())
        val rowNum =
          if (iRow >= 0) {
            Regex("\\d").find(row.getOrNull(iRow).orEmpty())?.value?.toIntOrNull() ?: 0
          } else {
            if (sheetRow > 0) sheetRow else defaultRow
          }
        val dir = cellDir ?: if (iDir >= 0) parseDir(row.getOrNull(iDir)) else null
        count += putPoint(acc, block, rowNum, lineNum, numVal, dir)
      } else {
        for (rc in rowCols) {
          if (rc.isDir) continue
          val (numVal, cellDir) = parseCell(row.getOrNull(rc.idx).orEmpty())
          var dir = cellDir
          if (dir == null) {
            val dirCol = rowCols.firstOrNull { it.isDir && it.rowNum == rc.rowNum }
            if (dirCol != null) dir = parseDir(row.getOrNull(dirCol.idx))
          }
          count += putPoint(acc, block, rc.rowNum, lineNum, numVal, dir)
        }
      }
    }
    return count
  }

  private fun parseCsv(text: String): List<List<String>> {
    val clean = text.removePrefix("\uFEFF")
    val rows = mutableListOf<List<String>>()
    val lines = clean.split(Regex("\\r?\\n"))
    for (line in lines) {
      if (line.isBlank()) continue
      val cells = mutableListOf<String>()
      val current = StringBuilder()
      var inQuotes = false
      var i = 0
      while (i < line.length) {
        val ch = line[i]
        if (ch == '"') {
          if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
            current.append('"')
            i++
          } else {
            inQuotes = !inQuotes
          }
        } else if ((ch == ',' || ch == ';') && !inQuotes) {
          cells.add(current.toString().trim())
          current.clear()
        } else {
          current.append(ch)
        }
        i++
      }
      cells.add(current.toString().trim())
      rows.add(cells)
    }
    return rows
  }

  private fun parseXlsx(input: InputStream): List<Pair<String, List<List<String>>>> {
    val entries = mutableMapOf<String, ByteArray>()
    ZipInputStream(input).use { zis ->
      var entry = zis.nextEntry
      while (entry != null) {
        if (!entry.isDirectory) {
          entries[entry.name] = zis.readBytes()
        }
        entry = zis.nextEntry
      }
    }

    val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()
    val sheetNamesMap = parseWorkbookSheetNames(entries["xl/workbook.xml"], entries["xl/_rels/workbook.xml.rels"])
    val sheetEntries =
      entries.keys
        .filter { it.startsWith("xl/worksheets/sheet") && it.endsWith(".xml") }
        .sorted()

    return sheetEntries.map { path ->
      val name = sheetNamesMap[path] ?: path.substringAfterLast('/').substringBefore('.')
      val rows = parseWorksheetXml(entries[path]!!, sharedStrings)
      name to rows
    }
  }

  private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
    val list = mutableListOf<String>()
    val parser = XmlPullParserFactory.newInstance().newPullParser()
    parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
    var event = parser.eventType
    var inSi = false
    val sb = StringBuilder()
    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          if (parser.name == "si") {
            inSi = true
            sb.clear()
          } else if (inSi && parser.name == "t") {
            sb.append(parser.nextText())
          }
        }
        XmlPullParser.END_TAG -> {
          if (parser.name == "si") {
            list.add(sb.toString())
            inSi = false
          }
        }
      }
      event = parser.next()
    }
    return list
  }

  private fun parseWorkbookSheetNames(workbookXml: ByteArray?, relsXml: ByteArray?): Map<String, String> {
    if (workbookXml == null || relsXml == null) return emptyMap()
    val relTargets = mutableMapOf<String, String>()
    runCatching {
      val p = XmlPullParserFactory.newInstance().newPullParser()
      p.setInput(ByteArrayInputStream(relsXml), "UTF-8")
      var ev = p.eventType
      while (ev != XmlPullParser.END_DOCUMENT) {
        if (ev == XmlPullParser.START_TAG && p.name == "Relationship") {
          val id = p.getAttributeValue(null, "Id")
          val target = p.getAttributeValue(null, "Target")
          if (id != null && target != null) {
            val normalized = if (target.startsWith("/")) target.drop(1) else "xl/$target"
            relTargets[id] = normalized
          }
        }
        ev = p.next()
      }
    }
    val result = mutableMapOf<String, String>()
    runCatching {
      val p = XmlPullParserFactory.newInstance().newPullParser()
      p.setInput(ByteArrayInputStream(workbookXml), "UTF-8")
      var ev = p.eventType
      while (ev != XmlPullParser.END_DOCUMENT) {
        if (ev == XmlPullParser.START_TAG && p.name == "sheet") {
          val name = p.getAttributeValue(null, "name")
          val rId =
            p.getAttributeValue("http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id")
              ?: p.getAttributeValue(null, "r:id")
          val path = rId?.let { relTargets[it] }
          if (name != null && path != null) {
            result[path] = name
          }
        }
        ev = p.next()
      }
    }
    return result
  }

  private fun parseWorksheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
    val rows = mutableListOf<List<String>>()
    val parser = XmlPullParserFactory.newInstance().newPullParser()
    parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
    var event = parser.eventType
    var currentRow = mutableListOf<String>()
    var cellType: String? = null
    var cellColIndex = 0
    var inCell = false

    while (event != XmlPullParser.END_DOCUMENT) {
      when (event) {
        XmlPullParser.START_TAG -> {
          when (parser.name) {
            "row" -> currentRow = mutableListOf()
            "c" -> {
              inCell = true
              cellType = parser.getAttributeValue(null, "t")
              val ref = parser.getAttributeValue(null, "r")
              cellColIndex = refToColIndex(ref, currentRow.size)
              while (currentRow.size <= cellColIndex) currentRow.add("")
            }
            "v" -> {
              if (inCell) {
                val raw = parser.nextText()
                val value =
                  if (cellType == "s") {
                    raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: ""
                  } else {
                    raw
                  }
                if (cellColIndex in currentRow.indices) currentRow[cellColIndex] = value
              }
            }
            "t" -> {
              if (inCell && cellType == "inlineStr") {
                val value = parser.nextText()
                if (cellColIndex in currentRow.indices) currentRow[cellColIndex] = value
              }
            }
          }
        }
        XmlPullParser.END_TAG -> {
          when (parser.name) {
            "c" -> inCell = false
            "row" -> if (currentRow.any { it.isNotBlank() }) rows.add(currentRow)
          }
        }
      }
      event = parser.next()
    }
    return rows
  }

  private fun refToColIndex(ref: String?, fallback: Int): Int {
    if (ref.isNullOrBlank()) return fallback
    var col = 0
    for (ch in ref) {
      if (ch in 'A'..'Z') {
        col = col * 26 + (ch - 'A' + 1)
      } else if (ch in 'a'..'z') {
        col = col * 26 + (ch - 'a' + 1)
      } else break
    }
    return if (col > 0) col - 1 else fallback
  }

  /** Builds a minimal valid .xlsx Excel template matching Block, Row, Line, Slope, Direction. */
  fun createTemplateXlsxBytes(language: String = "ar"): ByteArray {
    val strings = stringsFor(language)
    val sampleValues = listOf(88.5221, 88.6445, 88.7183, 88.7740, 88.8976)
    val sheetRows = StringBuilder()
    // Header row
    sheetRows.append("<row r=\"1\">")
    listOf("Block", "Row", "Line", "Slope", "Direction").map { strings[it] }.forEachIndexed { idx, h ->
      val colChar = ('A'.code + idx).toChar()
      sheetRows.append("<c r=\"${colChar}1\" t=\"inlineStr\"><is><t>$h</t></is></c>")
    }
    sheetRows.append("</row>")

    for (i in 0 until 5) {
      val r = i + 2
      val dir = if (i < 4) "N" else "S"
      sheetRows.append("<row r=\"$r\">")
      sheetRows.append("<c r=\"A$r\" t=\"inlineStr\"><is><t>B85</t></is></c>")
      sheetRows.append("<c r=\"B$r\"><v>1</v></c>")
      sheetRows.append("<c r=\"C$r\"><v>${i + 1}</v></c>")
      sheetRows.append("<c r=\"D$r\"><v>${sampleValues[i]}</v></c>")
      sheetRows.append("<c r=\"E$r\" t=\"inlineStr\"><is><t>$dir</t></is></c>")
      sheetRows.append("</row>")
    }

    val worksheetXml =
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<sheetData>$sheetRows</sheetData>
</worksheet>"""

    val contentTypesXml =
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
</Types>"""

    val rootRelsXml =
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    val sheetName = strings["Slope"]
    val workbookXml =
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheets><sheet name="$sheetName" sheetId="1" r:id="rId1"/></sheets>
</workbook>"""

    val workbookRelsXml =
      """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
</Relationships>"""

    val baos = ByteArrayOutputStream()
    ZipOutputStream(baos).use { zos ->
      fun writeEntry(name: String, content: String) {
        zos.putNextEntry(ZipEntry(name))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
      }
      writeEntry("[Content_Types].xml", contentTypesXml)
      writeEntry("_rels/.rels", rootRelsXml)
      writeEntry("xl/workbook.xml", workbookXml)
      writeEntry("xl/_rels/workbook.xml.rels", workbookRelsXml)
      writeEntry("xl/worksheets/sheet1.xml", worksheetXml)
    }
    return baos.toByteArray()
  }
}
