package com.example.data.local

import com.example.domain.model.AugerNote
import com.example.domain.model.CenterSlopeActual
import com.example.domain.model.CustomCommentType
import com.example.domain.model.DistMoveNote
import com.example.domain.model.DistanceLimit
import com.example.domain.model.DthNote
import com.example.domain.model.LineDistMeasurement
import com.example.domain.model.NoteType
import com.example.domain.model.PileNotes
import com.example.domain.model.PilingConstants
import com.example.domain.model.PilingMath
import com.example.domain.model.PointCoord
import com.example.domain.model.ReportAppearanceConfig
import com.example.domain.model.SiteDirections
import com.example.domain.model.SlopeRowData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
  val block: String?,
  val row: Int?,
  val cells: List<PileCellEntity>,
  val limits: Map<Int, DistanceLimit>,
  val exteriorLimits: Map<Int, DistanceLimit> = emptyMap(),
  val actualSlopes: List<ActualSlopeEntity>,
  val importedSlopes: List<ImportedSlopeEntity>,
  val linePrefix: String? = null,
  val reportAppearance: ReportAppearanceConfig? = null,
  val customCommentTypes: List<CustomCommentType>? = null,
  val noteTypeTitles: Map<String, String>? = null,
  val siteDirections: SiteDirections? = null,
  val centerByRow: Map<Int, Int>? = null,
  val language: String? = null,
  val hiddenReportNoteKeys: Set<String>? = null,
  val hiddenReportCustomIds: Set<String>? = null,
  val autoMoveComments: Boolean? = null,
  val autoAdjustOnSave: Boolean? = null,
  val slopeArrowFlip: Boolean? = null,
  val visibleRows: Set<Int>? = null,
  val visibleExteriorLines: Set<Int>? = null,
  val tJointLines: Set<Int>? = null,
)

object PilingSerializer {
  fun encodePileNotes(notes: PileNotes): String {
    val obj = JSONObject()
    notes.auger?.let { a ->
      val ao = JSONObject()
      ao.put("sg", a.sg)
      ao.put("note", a.note)
      obj.put("auger", ao)
    }
    notes.dth?.let { d ->
      val doObj = JSONObject()
      doObj.put("mode", d.mode)
      doObj.put("sg", d.sg)
      val dirsObj = JSONObject()
      d.dirs.forEach { (k, v) -> dirsObj.put(k, v) }
      doObj.put("dirs", dirsObj)
      doObj.put("note", d.note)
      obj.put("dth", doObj)
    }
    notes.sign?.let { obj.put("sign", it) }
    notes.level?.let { obj.put("level", it) }
    notes.alignment?.let { obj.put("alignment", it) }
    notes.dist?.let { dm ->
      val dmo = JSONObject()
      dmo.put("v", dm.v)
      dmo.put("unit", dm.unit)
      dmo.put("dir", dm.dir)
      if (dm.auto) dmo.put("auto", true)
      obj.put("dist", dmo)
    }
    notes.ready?.let { obj.put("ready", it) }
    notes.handover?.let { obj.put("handover", it) }
    if (notes.customNotes.isNotEmpty()) {
      val customObj = JSONObject()
      notes.customNotes.forEach { (k, v) -> customObj.put(k, v) }
      obj.put("custom", customObj)
    }
    notes.lineDist?.let { ld ->
      val ldo = JSONObject()
      ldo.put("to", ld.to)
      ldo.put("v", ld.v)
      obj.put("lineDist", ldo)
    }
    return obj.toString()
  }

  fun decodePileNotes(json: String?): PileNotes {
    if (json.isNullOrBlank()) return PileNotes()
    return try {
      decodePileNotesObject(JSONObject(json))
    } catch (_: Exception) {
      PileNotes()
    }
  }

  private fun decodePileNotesObject(obj: JSONObject): PileNotes {
    val auger =
      if (obj.has("auger") && !obj.isNull("auger")) {
        val raw = obj.opt("auger")
        if (raw is JSONObject) {
          AugerNote(sg = raw.optString("sg", ""), note = raw.optString("note", ""))
        } else {
          AugerNote(note = obj.optString("auger", ""))
        }
      } else null

    val dth =
      if (obj.has("dth") && !obj.isNull("dth")) {
        val raw = obj.opt("dth")
        if (raw is JSONObject) {
          val dirsMap = mutableMapOf<String, String>()
          val dirsObj = raw.optJSONObject("dirs")
          if (dirsObj != null) {
            val keys = dirsObj.keys()
            while (keys.hasNext()) {
              val dk = keys.next()
              dirsMap[dk] = dirsObj.optString(dk, "")
            }
          }
          DthNote(
            mode = raw.optString("mode", ""),
            sg = raw.optString("sg", ""),
            dirs = dirsMap,
            note = raw.optString("note", ""),
          )
        } else {
          DthNote(note = obj.optString("dth", ""))
        }
      } else null

    var dist: DistMoveNote? = null
    var lineDist: LineDistMeasurement? = null

    if (obj.has("lineDist") && !obj.isNull("lineDist")) {
      val ldObj = obj.optJSONObject("lineDist")
      if (ldObj != null) {
        lineDist =
          LineDistMeasurement(
            to = ldObj.optInt("to", 0),
            v = ldObj.optString("v", ""),
          )
      }
    }

    if (obj.has("dist") && !obj.isNull("dist")) {
      val raw = obj.opt("dist")
      if (raw is JSONObject) {
        if (raw.has("to")) {
          // Legacy v1 line distance stored inside dist
          if (lineDist == null) {
            lineDist =
              LineDistMeasurement(
                to = raw.optInt("to", 0),
                v = raw.optString("v", ""),
              )
          }
        } else {
          dist =
            DistMoveNote(
              v = raw.optString("v", ""),
              unit = raw.optString("unit", "cm").ifBlank { "cm" },
              dir = raw.optString("dir", "N").ifBlank { "N" },
              auto = raw.optBoolean("auto", false),
            )
        }
      } else {
        dist = DistMoveNote(v = obj.optString("dist", ""))
      }
    }

    val customMap = mutableMapOf<String, String>()
    val customObj = obj.optJSONObject("custom")
    if (customObj != null) {
      val keys = customObj.keys()
      while (keys.hasNext()) {
        val ck = keys.next()
        if (ck.isNotBlank()) {
          customMap[ck] = customObj.optString(ck, "")
        }
      }
    }

    return PileNotes(
      auger = auger,
      dth = dth,
      sign = if (obj.has("sign") && !obj.isNull("sign")) obj.optString("sign", "") else null,
      level = if (obj.has("level") && !obj.isNull("level")) obj.optString("level", "") else null,
      alignment =
        when {
          obj.has("alignment") && !obj.isNull("alignment") -> obj.optString("alignment", "")
          obj.has("layman") && !obj.isNull("layman") -> obj.optString("layman", "")
          else -> null
        },
      dist = dist,
      ready = if (obj.has("ready") && !obj.isNull("ready")) obj.optString("ready", "") else null,
      handover =
        if (obj.has("handover") && !obj.isNull("handover")) obj.optString("handover", "") else null,
      customNotes = customMap,
      lineDist = lineDist,
    )
  }

  fun encodeLimits(limits: Map<Int, DistanceLimit>): String {
    val g = JSONObject()
    limits.forEach { (gap, lim) ->
      if (lim.min.isNotBlank() || lim.max.isNotBlank()) {
        val lo = JSONObject()
        lo.put("min", lim.min)
        lo.put("max", lim.max)
        g.put(gap.toString(), lo)
      }
    }
    return JSONObject().put("g", g).toString()
  }

  fun decodeLimits(json: String?): Map<Int, DistanceLimit> {
    if (json.isNullOrBlank()) return emptyMap()
    return try {
      val root = JSONObject(json)
      val g = root.optJSONObject("g") ?: return emptyMap()
      val result = mutableMapOf<Int, DistanceLimit>()
      val keys = g.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val idx = k.toIntOrNull() ?: continue
        val lo = g.optJSONObject(k) ?: continue
        result[idx] =
          DistanceLimit(
            min = lo.optString("min", ""),
            max = lo.optString("max", ""),
          )
      }
      result
    } catch (_: Exception) {
      emptyMap()
    }
  }

  fun encodeSlopeValues(values: List<Double?>): String {
    val arr = JSONArray()
    values.forEach { v -> if (v == null) arr.put(JSONObject.NULL) else arr.put(v) }
    return arr.toString()
  }

  fun decodeSlopeValues(json: String?): List<Double?> {
    if (json.isNullOrBlank()) return emptyList()
    return try {
      val arr = JSONArray(json)
      List(arr.length()) { i -> if (arr.isNull(i)) null else arr.optDouble(i) }
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun encodeAppearance(config: ReportAppearanceConfig): String =
    encodeAppearanceObject(config).toString()

  private fun normalizeOptionalLabel(raw: String?, vararg legacyDefaults: String): String =
    raw?.trim()?.takeUnless { it in legacyDefaults }.orEmpty()

  private fun encodeAppearanceObject(config: ReportAppearanceConfig): JSONObject {
    val def = ReportAppearanceConfig()
    return JSONObject().apply {
      put("reportTitle", config.reportTitle.trim().ifEmpty { def.reportTitle })
      put("dashboardTitle", normalizeOptionalLabel(config.dashboardTitle, "لوحة التحكم", "Dashboard"))
      put("rowScreenTitle", normalizeOptionalLabel(config.rowScreenTitle, "شبكة الحفر", "Drilling grid"))
      put("fixedSlopeLabel", normalizeOptionalLabel(config.fixedSlopeLabel, "ثابت", "Fixed"))
      put("actualSlopeLabel", normalizeOptionalLabel(config.actualSlopeLabel, "فعلي", "Actual"))
      put("p6ColorHex", PilingMath.normalizeHexColor(config.p6ColorHex, def.p6ColorHex))
      put("titleColorHex", PilingMath.normalizeHexColor(config.titleColorHex, def.titleColorHex))
      put("textColorHex", PilingMath.normalizeHexColor(config.textColorHex, def.textColorHex))
      put("reportHeaderBgHex", PilingMath.normalizeHexColor(config.reportHeaderBgHex, def.reportHeaderBgHex))
      put("reportAccentHex", PilingMath.normalizeHexColor(config.reportAccentHex, def.reportAccentHex))
      put("slopeHeaderHex", PilingMath.normalizeHexColor(config.slopeHeaderHex, def.slopeHeaderHex))
    }
  }

  fun decodeAppearance(json: String?): ReportAppearanceConfig {
    if (json.isNullOrBlank()) return ReportAppearanceConfig()
    return try {
      decodeAppearanceObject(JSONObject(json))
    } catch (_: Exception) {
      ReportAppearanceConfig()
    }
  }

  private fun decodeAppearanceObject(obj: JSONObject): ReportAppearanceConfig {
    val def = ReportAppearanceConfig()
    return ReportAppearanceConfig(
      reportTitle = obj.optString("reportTitle", def.reportTitle).trim().ifEmpty { def.reportTitle },
      dashboardTitle = normalizeOptionalLabel(obj.optString("dashboardTitle", ""), "لوحة التحكم", "Dashboard"),
      rowScreenTitle = normalizeOptionalLabel(obj.optString("rowScreenTitle", ""), "شبكة الحفر", "Drilling grid"),
      fixedSlopeLabel = normalizeOptionalLabel(obj.optString("fixedSlopeLabel", ""), "ثابت", "Fixed"),
      actualSlopeLabel = normalizeOptionalLabel(obj.optString("actualSlopeLabel", ""), "فعلي", "Actual"),
      p6ColorHex = PilingMath.normalizeHexColor(obj.optString("p6ColorHex", ""), def.p6ColorHex),
      titleColorHex = PilingMath.normalizeHexColor(obj.optString("titleColorHex", ""), def.titleColorHex),
      textColorHex = PilingMath.normalizeHexColor(obj.optString("textColorHex", ""), def.textColorHex),
      reportHeaderBgHex = PilingMath.normalizeHexColor(obj.optString("reportHeaderBgHex", ""), def.reportHeaderBgHex),
      reportAccentHex = PilingMath.normalizeHexColor(obj.optString("reportAccentHex", ""), def.reportAccentHex),
      slopeHeaderHex = PilingMath.normalizeHexColor(obj.optString("slopeHeaderHex", ""), def.slopeHeaderHex),
    )
  }

  fun encodeCustomCommentTypes(list: List<CustomCommentType>): String =
    encodeCustomCommentArray(list).toString()

  private fun encodeCustomCommentArray(list: List<CustomCommentType>): JSONArray {
    val arr = JSONArray()
    list.forEach { ct ->
      if (ct.id.isNotBlank() && ct.name.isNotBlank()) {
        arr.put(
          JSONObject().apply {
            put("id", ct.id)
            put("name", ct.name.trim())
            put("symbol", ct.symbol.trim().ifEmpty { "★" }.take(2))
            put("colorHex", PilingMath.normalizeHexColor(ct.colorHex, "#0891B2"))
            put("placeholder", normalizeOptionalLabel(ct.placeholder, "ملاحظة (اختياري)", "Note (optional)"))
          }
        )
      }
    }
    return arr
  }

  fun decodeCustomCommentTypes(json: String?): List<CustomCommentType> {
    if (json.isNullOrBlank()) return emptyList()
    return try {
      decodeCustomCommentArray(JSONArray(json))
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun decodeCustomCommentArray(arr: JSONArray): List<CustomCommentType> {
    val list = mutableListOf<CustomCommentType>()
    val seen = mutableSetOf<String>()
    for (i in 0 until arr.length()) {
      val o = arr.optJSONObject(i) ?: continue
      val id = o.optString("id", "").trim()
      val name = o.optString("name", "").trim()
      if (id.isNotEmpty() && name.isNotEmpty() && seen.add(id)) {
        list.add(
          CustomCommentType(
            id = id,
            name = name,
            symbol = o.optString("symbol", "★").trim().ifEmpty { "★" }.take(2),
            colorHex = PilingMath.normalizeHexColor(o.optString("colorHex", ""), "#0891B2"),
            placeholder = normalizeOptionalLabel(o.optString("placeholder", ""), "ملاحظة (اختياري)", "Note (optional)"),
          )
        )
      }
    }
    return list
  }

  fun encodeNoteTypeTitles(map: Map<String, String>): String =
    encodeNoteTypeTitlesObject(map).toString()

  private fun encodeNoteTypeTitlesObject(map: Map<String, String>): JSONObject {
    val obj = JSONObject()
    map.forEach { (k, v) ->
      val type = NoteType.fromKey(k)
      val clean = v.trim()
      if (type != null && clean.isNotEmpty() && clean != type.arabicName && clean != type.englishName) {
        obj.put(type.key, clean)
      }
    }
    return obj
  }

  fun decodeNoteTypeTitles(json: String?): Map<String, String> {
    if (json.isNullOrBlank()) return emptyMap()
    return try {
      decodeNoteTypeTitlesObject(JSONObject(json))
    } catch (_: Exception) {
      emptyMap()
    }
  }

  private fun decodeNoteTypeTitlesObject(obj: JSONObject): Map<String, String> {
    val map = linkedMapOf<String, String>()
    val keys = obj.keys()
    while (keys.hasNext()) {
      val k = keys.next()
      val type = NoteType.fromKey(k) ?: continue
      val v = obj.optString(k, "").trim()
      if (v.isNotEmpty() && v != type.arabicName && v != type.englishName) {
        map[type.key] = v
      }
    }
    return map
  }

  fun encodeSiteDirections(directions: SiteDirections): String =
    encodeSiteDirectionsObject(directions).toString()

  private fun encodeSiteDirectionsObject(directions: SiteDirections): JSONObject =
    JSONObject().apply {
      put("line1Dir", directions.normalizedLine1Dir)
      put("pile1Dir", directions.normalizedPile1Dir)
    }

  fun decodeSiteDirections(json: String?): SiteDirections {
    if (json.isNullOrBlank()) return SiteDirections()
    return try {
      decodeSiteDirectionsObject(JSONObject(json))
    } catch (_: Exception) {
      SiteDirections()
    }
  }

  private fun decodeSiteDirectionsObject(obj: JSONObject): SiteDirections =
    SiteDirections(
      line1Dir = if (obj.optString("line1Dir", "W").equals("E", ignoreCase = true)) "E" else "W",
      pile1Dir = if (obj.optString("pile1Dir", "N").equals("S", ignoreCase = true)) "S" else "N",
    )

  fun encodeCenterByRow(map: Map<Int, Int>): String {
    val obj = JSONObject()
    map.forEach { (row, col) ->
      if (row in 1..PilingConstants.ROWS && col in 0..PilingConstants.MAX_COLS) {
        obj.put(row.toString(), col)
      }
    }
    return obj.toString()
  }

  fun decodeCenterByRow(json: String?): Map<Int, Int> {
    if (json.isNullOrBlank()) return emptyMap()
    return try {
      val obj = JSONObject(json)
      val out = linkedMapOf<Int, Int>()
      val keys = obj.keys()
      while (keys.hasNext()) {
        val k = keys.next()
        val row = k.toIntOrNull() ?: continue
        val col = obj.optInt(k, -1)
        if (row in 1..PilingConstants.ROWS && col in 0..PilingConstants.MAX_COLS) out[row] = col
      }
      out
    } catch (_: Exception) {
      emptyMap()
    }
  }

  fun encodeStringSet(values: Set<String>): String {
    val arr = JSONArray()
    values.filter { it.isNotBlank() }.sorted().forEach { arr.put(it) }
    return arr.toString()
  }

  fun decodeStringSet(json: String?): Set<String> {
    if (json.isNullOrBlank()) return emptySet()
    return try {
      val arr = JSONArray(json)
      buildSet { for (i in 0 until arr.length()) arr.optString(i, "").takeIf { it.isNotBlank() }?.let(::add) }
    } catch (_: Exception) {
      emptySet()
    }
  }

  fun encodeBackupJson(
    activeBlock: String,
    activeRow: Int,
    cells: List<PileCellEntity>,
    limits: Map<Int, DistanceLimit>,
    exteriorLimits: Map<Int, DistanceLimit> = emptyMap(),
    actualSlopes: List<ActualSlopeEntity>,
    importedSlopes: List<ImportedSlopeEntity>,
    linePrefix: String = PilingConstants.DEFAULT_LINE_PREFIX,
    reportAppearance: ReportAppearanceConfig = ReportAppearanceConfig(),
    customCommentTypes: List<CustomCommentType> = emptyList(),
    noteTypeTitles: Map<String, String> = emptyMap(),
    siteDirections: SiteDirections = SiteDirections(),
    centerByRow: Map<Int, Int> = emptyMap(),
    language: String = "ar",
    hiddenReportNoteKeys: Set<String> = emptySet(),
    hiddenReportCustomIds: Set<String> = emptySet(),
    autoMoveComments: Boolean = true,
    autoAdjustOnSave: Boolean = true,
    slopeArrowFlip: Boolean = false,
    visibleRows: Set<Int> = setOf(1, 2, 3),
    visibleExteriorLines: Set<Int> = PilingConstants.ALL_EXTERIOR_LINES,
    tJointLines: Set<Int> = emptySet(),
  ): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
    sdf.timeZone = TimeZone.getTimeZone("UTC")
    val root = JSONObject()
    root.put("app", "piling-notes")
    root.put("v", 3)
    root.put("at", sdf.format(Date()))
    root.put("block", activeBlock)
    root.put("row", activeRow)
    root.put("linePrefix", PilingMath.normalizeLinePrefix(linePrefix))
    root.put("appearance", encodeAppearanceObject(reportAppearance))
    root.put("siteDirections", encodeSiteDirectionsObject(siteDirections))
    root.put("language", language)
    root.put("autoMoveComments", autoMoveComments)
    root.put("autoAdjustOnSave", autoAdjustOnSave)
    root.put("slopeArrowFlip", slopeArrowFlip)
    root.put("visibleRows", JSONArray(visibleRows.sorted()))
    root.put(
      "visibleExteriorLines",
      JSONArray(visibleExteriorLines.filter { PilingConstants.isExteriorLine(it) }.sorted()),
    )
    root.put(
      "tJointLines",
      JSONArray(tJointLines.filter { it in 1..PilingConstants.LINES }.sorted()),
    )
    if (centerByRow.isNotEmpty()) {
      root.put("centerByRow", JSONObject(encodeCenterByRow(centerByRow)))
    }
    if (hiddenReportNoteKeys.isNotEmpty()) {
      root.put("hiddenReportNotes", JSONArray(hiddenReportNoteKeys.toList()))
    }
    if (hiddenReportCustomIds.isNotEmpty()) {
      root.put("hiddenReportCustoms", JSONArray(hiddenReportCustomIds.toList()))
    }
    if (customCommentTypes.isNotEmpty()) {
      root.put("customComments", encodeCustomCommentArray(customCommentTypes))
    }
    val titlesObj = encodeNoteTypeTitlesObject(noteTypeTitles)
    if (titlesObj.length() > 0) {
      root.put("noteTypeTitles", titlesObj)
    }

    val dataObj = JSONObject()
    cells.forEach { cell ->
      runCatching { JSONObject(cell.notesJson) }.getOrNull()?.let { obj ->
        if (obj.length() > 0) dataObj.put(cell.id, obj)
      }
    }
    root.put("data", dataObj)

    val cfgObj = JSONObject(encodeLimits(limits))
    root.put("cfg", cfgObj)
    if (exteriorLimits.isNotEmpty()) {
      root.put("extCfg", JSONObject(encodeLimits(exteriorLimits)))
    }

    val actObj = JSONObject()
    actualSlopes.forEach { a ->
      val ao = JSONObject()
      ao.put("v", a.actualValue)
      ao.put("rel", a.relation)
      actObj.put(a.id, ao)
    }
    root.put("act", actObj)

    val slopeObj = JSONObject()
    importedSlopes.forEach { s ->
      val bObj = slopeObj.optJSONObject(s.block) ?: JSONObject().also { slopeObj.put(s.block, it) }
      val rObj = JSONObject()
      rObj.put("v", JSONArray(decodeSlopeValues(s.valuesJson).map { it ?: JSONObject.NULL }))
      rObj.put("d", s.directions)
      bObj.put(s.row.toString(), rObj)
    }
    root.put("slope", slopeObj)

    return root.toString(2)
  }

  fun decodeBackupJson(rawJson: String): BackupPayload {
    val root = JSONObject(rawJson)
    require(root.optString("app") == "piling-notes") { "Invalid backup header" }
    val dataObj = root.optJSONObject("data") ?: throw IllegalArgumentException("Missing data")

    val now = System.currentTimeMillis()
    val cells = mutableListOf<PileCellEntity>()
    val dataKeys = dataObj.keys()
    while (dataKeys.hasNext()) {
      val id = dataKeys.next()
      val parts = id.split("|")
      if (parts.size != 4) continue
      val block = parts[0]
      val row = parts[1].toIntOrNull() ?: continue
      val line = parts[2].toIntOrNull() ?: continue
      val col = parts[3].toIntOrNull() ?: continue
      val cellJson = dataObj.optJSONObject(id) ?: continue
      val notes = decodePileNotesObject(cellJson)
      if (!notes.isCompletelyEmpty()) {
        cells.add(
          PileCellEntity(
            id = id,
            block = block,
            row = row,
            line = line,
            col = col,
            notesJson = encodePileNotes(notes),
            hasComment = notes.hasAnyComment(),
            updatedAt = now,
          )
        )
      }
    }

    val cfgObj = root.optJSONObject("cfg")
    val limits = decodeLimits(cfgObj?.toString())
    val exteriorLimits = decodeLimits(root.optJSONObject("extCfg")?.toString())

    val actualSlopes = mutableListOf<ActualSlopeEntity>()
    val actObj = root.optJSONObject("act")
    if (actObj != null) {
      val actKeys = actObj.keys()
      while (actKeys.hasNext()) {
        val id = actKeys.next()
        val parts = id.split("|")
        if (parts.size != 3) continue
        val block = parts[0]
        val row = parts[1].toIntOrNull() ?: continue
        val line = parts[2].toIntOrNull() ?: continue
        val ao = actObj.optJSONObject(id) ?: continue
        val v = ao.optString("v", "")
        val rel = ao.optString("rel", "")
        if (v.isNotBlank() || rel.isNotBlank()) {
          actualSlopes.add(
            ActualSlopeEntity(
              id = id,
              block = block,
              row = row,
              line = line,
              actualValue = v,
              relation = rel,
            )
          )
        }
      }
    }

    val importedSlopes = mutableListOf<ImportedSlopeEntity>()
    val slopeObj = root.optJSONObject("slope")
    if (slopeObj != null) {
      val bKeys = slopeObj.keys()
      while (bKeys.hasNext()) {
        val block = bKeys.next()
        val bObj = slopeObj.optJSONObject(block) ?: continue
        val rKeys = bObj.keys()
        while (rKeys.hasNext()) {
          val rStr = rKeys.next()
          val row = rStr.toIntOrNull() ?: continue
          val rObj = bObj.optJSONObject(rStr) ?: continue
          val vArr = rObj.optJSONArray("v") ?: continue
          val vals = List(PilingConstants.LINES) { idx ->
            if (idx < vArr.length() && !vArr.isNull(idx)) vArr.optDouble(idx) else null
          }
          val dirs = rObj.optString("d", "")
          importedSlopes.add(
            ImportedSlopeEntity(
              id = "$block|$row",
              block = block,
              row = row,
              valuesJson = encodeSlopeValues(vals),
              directions = dirs,
            )
          )
        }
      }
    }

    val blk = root.optString("block", "").takeIf {
      Regex("^B\\d+$").matches(it) && (it.drop(1).toIntOrNull() ?: 0) in 1..PilingConstants.BLOCKS
    }
    val row = root.optInt("row", -1).takeIf { it in 1..PilingConstants.ROWS }
    val linePrefix =
      root.optString("linePrefix", "").takeIf { it.isNotBlank() }?.let {
        PilingMath.normalizeLinePrefix(it)
      }
    val appearance = root.optJSONObject("appearance")?.let { decodeAppearanceObject(it) }
    val customTypes = root.optJSONArray("customComments")?.let { decodeCustomCommentArray(it) }
    val noteTypeTitles = root.optJSONObject("noteTypeTitles")?.let { decodeNoteTypeTitlesObject(it) }
    val siteDirections = root.optJSONObject("siteDirections")?.let { decodeSiteDirectionsObject(it) }
    val centerByRow = root.optJSONObject("centerByRow")?.let { decodeCenterByRow(it.toString()) }
    val language = root.optString("language", "").takeIf { it == "ar" || it == "en" }
    val hiddenNoteKeys = root.optJSONArray("hiddenReportNotes")?.let { decodeStringSet(it.toString()) }
    val hiddenCustomIds = root.optJSONArray("hiddenReportCustoms")?.let { decodeStringSet(it.toString()) }
    val autoMoveComments = if (root.has("autoMoveComments")) root.optBoolean("autoMoveComments", true) else null
    val autoAdjustOnSave = if (root.has("autoAdjustOnSave")) root.optBoolean("autoAdjustOnSave", true) else null
    val slopeArrowFlip = if (root.has("slopeArrowFlip")) root.optBoolean("slopeArrowFlip", false) else null
    val visibleRows =
      root.optJSONArray("visibleRows")?.let { arr ->
        (0 until arr.length())
          .mapNotNull { i -> arr.optInt(i, -1).takeIf { it in 1..PilingConstants.ROWS } }
          .toSet()
      }
    val visibleExteriorLines =
      root.optJSONArray("visibleExteriorLines")?.let { arr ->
        (0 until arr.length())
          .mapNotNull { i -> arr.optInt(i, -1).takeIf { PilingConstants.isExteriorLine(it) } }
          .toSet()
      }
        ?: if (root.has("includeExteriorLines")) {
          if (root.optBoolean("includeExteriorLines", true)) PilingConstants.ALL_EXTERIOR_LINES
          else emptySet()
        } else null

    val tJointLines =
      root.optJSONArray("tJointLines")?.let { arr ->
        (0 until arr.length())
          .mapNotNull { i -> arr.optInt(i, -1).takeIf { it in 1..PilingConstants.LINES } }
          .toSet()
      }

    return BackupPayload(
      block = blk,
      row = row,
      cells = cells,
      limits = limits,
      exteriorLimits = exteriorLimits,
      actualSlopes = actualSlopes,
      importedSlopes = importedSlopes,
      linePrefix = linePrefix,
      reportAppearance = appearance,
      customCommentTypes = customTypes,
      noteTypeTitles = noteTypeTitles,
      siteDirections = siteDirections,
      centerByRow = centerByRow,
      language = language,
      hiddenReportNoteKeys = hiddenNoteKeys,
      hiddenReportCustomIds = hiddenCustomIds,
      autoMoveComments = autoMoveComments,
      autoAdjustOnSave = autoAdjustOnSave,
      slopeArrowFlip = slopeArrowFlip,
      visibleRows = visibleRows,
      visibleExteriorLines = visibleExteriorLines,
      tJointLines = tJointLines,
    )
  }

  fun toSlopeMap(entities: List<ImportedSlopeEntity>): Map<String, Map<Int, SlopeRowData>> {
    val map = mutableMapOf<String, MutableMap<Int, SlopeRowData>>()
    entities.forEach { entity ->
      val rowMap = map.getOrPut(entity.block) { mutableMapOf() }
      rowMap[entity.row] =
        SlopeRowData(
          values = decodeSlopeValues(entity.valuesJson),
          directions = entity.directions,
        )
    }
    return map
  }
}
