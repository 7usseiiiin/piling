package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class BlockCommentCount(
  val block: String,
  val cnt: Int,
)

@Dao
interface PilingDao {
  @Query("SELECT * FROM pile_cells WHERE block = :block")
  fun observeBlockCells(block: String): Flow<List<PileCellEntity>>

  @Query("SELECT * FROM pile_cells")
  fun observeAllCells(): Flow<List<PileCellEntity>>

  @Query("SELECT * FROM pile_cells")
  suspend fun getAllCellsOnce(): List<PileCellEntity>

  @Query("SELECT COUNT(*) FROM pile_cells WHERE hasComment = 1")
  fun observeTotalCommentCellsCount(): Flow<Int>

  @Query("SELECT COUNT(DISTINCT block) FROM pile_cells")
  fun observeUsedBlocksCount(): Flow<Int>

  @Query("SELECT block, COUNT(*) AS cnt FROM pile_cells WHERE hasComment = 1 GROUP BY block")
  fun observeBlockCommentCounts(): Flow<List<BlockCommentCount>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCell(cell: PileCellEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertCells(cells: List<PileCellEntity>)

  @Query("DELETE FROM pile_cells WHERE id = :id")
  suspend fun deleteCell(id: String)

  @Query("DELETE FROM pile_cells WHERE block = :block AND row = :row")
  suspend fun deleteRowCells(block: String, row: Int)

  @Query("DELETE FROM pile_cells")
  suspend fun deleteAllCells()

  @Query("SELECT * FROM actual_slopes WHERE block = :block")
  fun observeBlockActualSlopes(block: String): Flow<List<ActualSlopeEntity>>

  @Query("SELECT * FROM actual_slopes")
  suspend fun getAllActualSlopesOnce(): List<ActualSlopeEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertActualSlope(entity: ActualSlopeEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertActualSlopes(entities: List<ActualSlopeEntity>)

  @Query("DELETE FROM actual_slopes WHERE id = :id")
  suspend fun deleteActualSlope(id: String)

  @Query("DELETE FROM actual_slopes WHERE block = :block AND row = :row")
  suspend fun deleteRowActualSlopes(block: String, row: Int)

  @Query("DELETE FROM actual_slopes")
  suspend fun deleteAllActualSlopes()

  @Query("SELECT * FROM imported_slopes")
  fun observeImportedSlopes(): Flow<List<ImportedSlopeEntity>>

  @Query("SELECT * FROM imported_slopes")
  suspend fun getImportedSlopesOnce(): List<ImportedSlopeEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertImportedSlopes(entities: List<ImportedSlopeEntity>)

  @Query("DELETE FROM imported_slopes")
  suspend fun deleteAllImportedSlopes()

  @Query("SELECT * FROM saved_files ORDER BY createdAt DESC")
  fun observeSavedFiles(): Flow<List<SavedFileEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSavedFile(entity: SavedFileEntity)

  @Query("DELETE FROM saved_files WHERE id = :id")
  suspend fun deleteSavedFile(id: Long)

  @Query("DELETE FROM saved_files WHERE fileType = 'AUTO_BACKUP'")
  suspend fun deleteAutoBackupRecords()

  @Transaction
  suspend fun replaceAutoBackupRecord(entity: SavedFileEntity) {
    deleteAutoBackupRecords()
    insertSavedFile(entity)
  }

  @Query("SELECT * FROM piling_reports ORDER BY createdAt DESC")
  fun observeReportSnapshots(): Flow<List<ReportSnapshotEntity>>

  @Query("SELECT COUNT(*) FROM piling_reports")
  fun observeTotalReportsCount(): Flow<Int>

  @Query(
    """
    SELECT COUNT(DISTINCT block) FROM (
      SELECT block FROM piling_reports WHERE createdAt >= :startOfDayMillis
      UNION
      SELECT block FROM pile_cells WHERE notesJson LIKE '%"handover":%' AND updatedAt >= :startOfDayMillis
    )
    """
  )
  fun observeCompletedProjectsTodayCount(startOfDayMillis: Long): Flow<Int>

  @Query("SELECT * FROM piling_reports ORDER BY createdAt DESC")
  suspend fun getAllReportSnapshotsOnce(): List<ReportSnapshotEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertReportSnapshot(entity: ReportSnapshotEntity): Long

  @Query("DELETE FROM piling_reports WHERE id = :id")
  suspend fun deleteReportSnapshot(id: Long)

  @Query("DELETE FROM piling_reports")
  suspend fun deleteAllReportSnapshots()

  @Transaction
  suspend fun replaceAllData(
    cells: List<PileCellEntity>,
    actualSlopes: List<ActualSlopeEntity>,
    importedSlopes: List<ImportedSlopeEntity>?,
  ) {
    deleteAllCells()
    deleteAllActualSlopes()
    if (cells.isNotEmpty()) upsertCells(cells)
    if (actualSlopes.isNotEmpty()) upsertActualSlopes(actualSlopes)
    if (importedSlopes != null) {
      deleteAllImportedSlopes()
      if (importedSlopes.isNotEmpty()) upsertImportedSlopes(importedSlopes)
    }
  }

  @Transaction
  suspend fun replaceSnapshotData(
    cells: List<PileCellEntity>,
    actualSlopes: List<ActualSlopeEntity>,
  ) {
    deleteAllCells()
    deleteAllActualSlopes()
    if (cells.isNotEmpty()) upsertCells(cells)
    if (actualSlopes.isNotEmpty()) upsertActualSlopes(actualSlopes)
  }
}
