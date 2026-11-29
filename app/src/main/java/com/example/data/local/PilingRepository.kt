package com.example.data.local

import com.example.domain.model.AppSettings
import com.example.domain.model.CenterSlopeActual
import com.example.domain.model.CustomCommentType
import com.example.domain.model.DefaultSlopeData
import com.example.domain.model.DistanceLimit
import com.example.domain.model.PileNotes
import com.example.domain.model.PilingConstants
import com.example.domain.model.PointCoord
import com.example.domain.model.ReportAppearanceConfig
import com.example.domain.model.SiteDirections
import com.example.domain.model.SlopeRowData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

data class UndoSnapshot(
  val cells: List<PileCellEntity>,
  val actualSlopes: List<ActualSlopeEntity>,
)

data class BlockDataBundle(
  // Key: row (1..3) -> Map<PointCoord, PileNotes>
  val cellsByRow: Map<Int, Map<PointCoord, PileNotes>>,
  // Key: row (1..3) -> Map<line, CenterSlopeActual>
  val actualSlopesByRow: Map<Int, Map<Int, CenterSlopeActual>>,
  val rowCommentCounts: List<Int>, // index 1..3
)

internal fun visibleBlockCommentCounts(
  cells: List<PileCellEntity>,
  settings: AppSettings,
): Map<String, Int> =
  cells
    .filter { it.hasComment && settings.isLineVisible(it.line) }
    .groupingBy { it.block }
    .eachCount()

internal fun completedProjectsTodayCount(
  reports: List<ReportSnapshotEntity>,
  cells: List<PileCellEntity>,
  settings: AppSettings,
  startOfDayMillis: Long,
): Int {
  val blocks =
    reports
      .filter { it.createdAt >= startOfDayMillis }
      .map { it.block }
      .toMutableSet()
  cells
    .filter {
      it.updatedAt >= startOfDayMillis &&
        settings.isLineVisible(it.line) &&
        PilingSerializer.decodePileNotes(it.notesJson).handover != null
    }
    .forEach { blocks += it.block }
  return blocks.size
}

class PilingRepository(
  private val dao: PilingDao,
  private val prefs: PreferencesStore,
) {
  val settingsFlow: Flow<AppSettings> = prefs.settingsFlow

  val totalCommentCellsFlow: Flow<Int> = dao.observeTotalCommentCellsCount()
  val usedBlocksCountFlow: Flow<Int> = dao.observeUsedBlocksCount()
  val blockCommentCountsFlow: Flow<Map<String, Int>> =
    combine(dao.observeAllCells(), prefs.settingsFlow) { cells, settings ->
      visibleBlockCommentCounts(cells, settings)
    }.flowOn(Dispatchers.Default)
  val savedFilesFlow: Flow<List<SavedFileEntity>> = dao.observeSavedFiles()
  val reportSnapshotsFlow: Flow<List<ReportSnapshotEntity>> = dao.observeReportSnapshots()
  val totalReportsCountFlow: Flow<Int> = dao.observeTotalReportsCount()

  fun observeCompletedProjectsTodayCount(startOfDayMillis: Long): Flow<Int> =
    combine(
      dao.observeReportSnapshots(),
      dao.observeAllCells(),
      prefs.settingsFlow,
    ) { reports, cells, settings ->
      completedProjectsTodayCount(reports, cells, settings, startOfDayMillis)
    }.flowOn(Dispatchers.Default)

  val mergedSlopesFlow: Flow<Map<String, Map<Int, SlopeRowData>>> =
    dao.observeImportedSlopes().map { entities ->
      DefaultSlopeData.merge(PilingSerializer.toSlopeMap(entities))
    }.flowOn(Dispatchers.Default)

  val importedBlocksCountFlow: Flow<Int> =
    dao.observeImportedSlopes().map { entities ->
      entities.map { it.block }.distinct().size
    }.flowOn(Dispatchers.Default)

  fun observeBlockCells(block: String): Flow<Map<Int, Map<PointCoord, PileNotes>>> =
    dao.observeBlockCells(block).map { list ->
      val result = mutableMapOf<Int, MutableMap<PointCoord, PileNotes>>()
      for (r in 1..3) result[r] = mutableMapOf()
      list.forEach { entity ->
        val notes = PilingSerializer.decodePileNotes(entity.notesJson)
        if (!notes.isCompletelyEmpty()) {
          result.getOrPut(entity.row) { mutableMapOf() }[PointCoord(entity.line, entity.col)] =
            notes
        }
      }
      result
    }.flowOn(Dispatchers.Default)

  fun observeBlockActualSlopes(block: String): Flow<Map<Int, Map<Int, CenterSlopeActual>>> =
    dao.observeBlockActualSlopes(block).map { list ->
      val result = mutableMapOf<Int, MutableMap<Int, CenterSlopeActual>>()
      for (r in 1..3) result[r] = mutableMapOf()
      list.forEach { entity ->
        if (entity.actualValue.isNotBlank() || entity.relation.isNotBlank()) {
          result.getOrPut(entity.row) { mutableMapOf() }[entity.line] =
            CenterSlopeActual(v = entity.actualValue, rel = entity.relation)
        }
      }
      result
    }.flowOn(Dispatchers.Default)

  suspend fun captureSnapshot(): UndoSnapshot {
    return UndoSnapshot(
      cells = dao.getAllCellsOnce(),
      actualSlopes = dao.getAllActualSlopesOnce(),
    )
  }

  suspend fun restoreSnapshot(snapshot: UndoSnapshot) {
    dao.replaceSnapshotData(snapshot.cells, snapshot.actualSlopes)
  }

  suspend fun saveCell(
    block: String,
    row: Int,
    line: Int,
    col: Int,
    notes: PileNotes,
  ) {
    val id = "$block|$row|$line|$col"
    if (notes.isCompletelyEmpty()) {
      dao.deleteCell(id)
    } else {
      dao.upsertCell(
        PileCellEntity(
          id = id,
          block = block,
          row = row,
          line = line,
          col = col,
          notesJson = PilingSerializer.encodePileNotes(notes),
          hasComment = notes.hasAnyComment(),
          updatedAt = System.currentTimeMillis(),
        )
      )
    }
  }

  suspend fun saveCellsBatch(
    block: String,
    row: Int,
    updates: Map<PointCoord, PileNotes>,
  ) {
    val toUpsert = mutableListOf<PileCellEntity>()
    val now = System.currentTimeMillis()
    for ((coord, notes) in updates) {
      val id = "$block|$row|${coord.line}|${coord.col}"
      if (notes.isCompletelyEmpty()) {
        dao.deleteCell(id)
      } else {
        toUpsert.add(
          PileCellEntity(
            id = id,
            block = block,
            row = row,
            line = coord.line,
            col = coord.col,
            notesJson = PilingSerializer.encodePileNotes(notes),
            hasComment = notes.hasAnyComment(),
            updatedAt = now,
          )
        )
      }
    }
    if (toUpsert.isNotEmpty()) {
      dao.upsertCells(toUpsert)
    }
  }

  suspend fun saveActualSlope(
    block: String,
    row: Int,
    line: Int,
    actual: CenterSlopeActual,
  ) {
    val id = "$block|$row|$line"
    val vTrim = actual.v.trim()
    if (vTrim.isEmpty() && actual.rel.isEmpty()) {
      dao.deleteActualSlope(id)
    } else {
      dao.upsertActualSlope(
        ActualSlopeEntity(
          id = id,
          block = block,
          row = row,
          line = line,
          actualValue = vTrim,
          relation = actual.rel,
        )
      )
    }
  }

  suspend fun wipeRow(block: String, row: Int) {
    dao.deleteRowCells(block, row)
    dao.deleteRowActualSlopes(block, row)
  }

  suspend fun setActiveBlock(block: String) = prefs.setActiveBlock(block)

  suspend fun setActiveRow(row: Int) = prefs.setActiveRow(row)

  suspend fun setFieldMode(enabled: Boolean) = prefs.setFieldMode(enabled)

  suspend fun setThemeMode(mode: String) = prefs.setThemeMode(mode)

  suspend fun setDistanceLimits(limits: Map<Int, DistanceLimit>) = prefs.setDistanceLimits(limits)

  suspend fun setExteriorDistanceLimits(limits: Map<Int, DistanceLimit>) =
    prefs.setExteriorDistanceLimits(limits)

  suspend fun setAutoPhoneStorage(enabled: Boolean) = prefs.setAutoPhoneStorage(enabled)

  suspend fun setStorageTreeUri(uri: String) = prefs.setStorageTreeUri(uri)

  suspend fun setStoragePromptDismissed(dismissed: Boolean) = prefs.setStoragePromptDismissed(dismissed)

  suspend fun setLastAutoSaveAt(timestamp: Long) = prefs.setLastAutoSaveAt(timestamp)

  suspend fun setLinePrefix(prefix: String) = prefs.setLinePrefix(prefix)

  suspend fun setReportAppearance(config: ReportAppearanceConfig) = prefs.setReportAppearance(config)

  suspend fun setCustomCommentTypes(types: List<CustomCommentType>) = prefs.setCustomCommentTypes(types)

  suspend fun setNoteTypeTitles(titles: Map<String, String>) = prefs.setNoteTypeTitles(titles)

  suspend fun setSiteDirections(directions: SiteDirections) = prefs.setSiteDirections(directions)

  suspend fun setLastEditedLocation(block: String, row: Int, line: Int) =
    prefs.setLastEditedLocation(block, row, line)

  suspend fun setCenterByRow(map: Map<Int, Int>) = prefs.setCenterByRow(map)

  suspend fun setLanguage(language: String) = prefs.setLanguage(language)

  suspend fun setHiddenReportNoteKeys(keys: Set<String>) = prefs.setHiddenReportNoteKeys(keys)

  suspend fun setHiddenReportCustomIds(ids: Set<String>) = prefs.setHiddenReportCustomIds(ids)

  suspend fun setAutoMoveComments(enabled: Boolean) = prefs.setAutoMoveComments(enabled)

  suspend fun setAutoAdjustOnSave(enabled: Boolean) = prefs.setAutoAdjustOnSave(enabled)

  suspend fun setSlopeArrowFlip(enabled: Boolean) = prefs.setSlopeArrowFlip(enabled)

  suspend fun setVisibleRows(rows: Set<Int>) = prefs.setVisibleRows(rows)

  suspend fun setVisibleExteriorLines(lines: Set<Int>) =
    prefs.setVisibleExteriorLines(lines)

  suspend fun setTJointLines(lines: Set<Int>) = prefs.setTJointLines(lines)

  suspend fun upsertImportedSlopes(entities: List<ImportedSlopeEntity>) {
    dao.upsertImportedSlopes(entities)
  }

  suspend fun clearImportedSlopes() {
    dao.deleteAllImportedSlopes()
  }

  suspend fun exportFullBackupJson(
    activeBlock: String,
    activeRow: Int,
    limits: Map<Int, DistanceLimit>,
    exteriorLimits: Map<Int, DistanceLimit> = emptyMap(),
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
    val cells = dao.getAllCellsOnce()
    val actuals = dao.getAllActualSlopesOnce()
    val imported = dao.getImportedSlopesOnce()
    return PilingSerializer.encodeBackupJson(
      activeBlock = activeBlock,
      activeRow = activeRow,
      cells = cells,
      limits = limits,
      exteriorLimits = exteriorLimits,
      actualSlopes = actuals,
      importedSlopes = imported,
      linePrefix = linePrefix,
      reportAppearance = reportAppearance,
      customCommentTypes = customCommentTypes,
      noteTypeTitles = noteTypeTitles,
      siteDirections = siteDirections,
      centerByRow = centerByRow,
      language = language,
      hiddenReportNoteKeys = hiddenReportNoteKeys,
      hiddenReportCustomIds = hiddenReportCustomIds,
      autoMoveComments = autoMoveComments,
      autoAdjustOnSave = autoAdjustOnSave,
      slopeArrowFlip = slopeArrowFlip,
      visibleRows = visibleRows,
      visibleExteriorLines = visibleExteriorLines,
      tJointLines = tJointLines,
    )
  }

  suspend fun importFullBackupJson(rawJson: String): BackupPayload {
    val payload = PilingSerializer.decodeBackupJson(rawJson)
    val validCells =
      payload.cells.filter { c ->
        c.block.isNotBlank() &&
          c.row in 1..PilingConstants.ROWS &&
          c.line in 1..PilingConstants.LINES &&
          c.col in 1..PilingConstants.colsForLine(c.line)
      }
    val validActuals =
      payload.actualSlopes.filter { a ->
        a.block.isNotBlank() &&
          a.row in 1..PilingConstants.ROWS &&
          a.line in 1..PilingConstants.LINES
      }
    dao.replaceAllData(
      cells = validCells,
      actualSlopes = validActuals,
      importedSlopes = payload.importedSlopes,
    )
    prefs.setDistanceLimits(payload.limits)
    prefs.setExteriorDistanceLimits(payload.exteriorLimits)
    payload.block?.let { prefs.setActiveBlock(it) }
    payload.row?.let { prefs.setActiveRow(it) }
    payload.linePrefix?.let { prefs.setLinePrefix(it) }
    payload.reportAppearance?.let { prefs.setReportAppearance(it) }
    payload.customCommentTypes?.let { prefs.setCustomCommentTypes(it) }
    payload.noteTypeTitles?.let { prefs.setNoteTypeTitles(it) }
    payload.siteDirections?.let { prefs.setSiteDirections(it) }
    payload.centerByRow?.let { prefs.setCenterByRow(it) }
    payload.language?.let { prefs.setLanguage(it) }
    payload.hiddenReportNoteKeys?.let { prefs.setHiddenReportNoteKeys(it) }
    payload.hiddenReportCustomIds?.let { prefs.setHiddenReportCustomIds(it) }
    payload.autoMoveComments?.let { prefs.setAutoMoveComments(it) }
    payload.autoAdjustOnSave?.let { prefs.setAutoAdjustOnSave(it) }
    payload.slopeArrowFlip?.let { prefs.setSlopeArrowFlip(it) }
    payload.visibleRows?.takeIf { it.isNotEmpty() }?.let { prefs.setVisibleRows(it) }
    payload.visibleExteriorLines?.let { prefs.setVisibleExteriorLines(it) }
    payload.tJointLines?.let { prefs.setTJointLines(it) }
    return payload
  }

  suspend fun recordSavedFile(entity: SavedFileEntity) {
    dao.insertSavedFile(entity)
  }

  suspend fun replaceAutoBackupRecord(entity: SavedFileEntity) {
    dao.replaceAutoBackupRecord(entity)
  }

  suspend fun deleteSavedFileRecord(id: Long) {
    dao.deleteSavedFile(id)
  }

  suspend fun saveReportSnapshot(entity: ReportSnapshotEntity): Long {
    return dao.insertReportSnapshot(entity)
  }

  suspend fun deleteReportSnapshot(id: Long) {
    dao.deleteReportSnapshot(id)
  }
}
