package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "pile_cells",
  indices = [Index(value = ["block", "row"])],
)
data class PileCellEntity(
  @PrimaryKey val id: String, // "$block|$row|$line|$col"
  val block: String,
  val row: Int,
  val line: Int,
  val col: Int,
  val notesJson: String,
  val hasComment: Boolean,
  val updatedAt: Long,
)

@Entity(
  tableName = "actual_slopes",
  indices = [Index(value = ["block", "row"])],
)
data class ActualSlopeEntity(
  @PrimaryKey val id: String, // "$block|$row|$line"
  val block: String,
  val row: Int,
  val line: Int,
  val actualValue: String,
  val relation: String,
)

@Entity(tableName = "imported_slopes")
data class ImportedSlopeEntity(
  @PrimaryKey val id: String, // "$block|$row"
  val block: String,
  val row: Int,
  val valuesJson: String,
  val directions: String,
)

@Entity(tableName = "saved_files")
data class SavedFileEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val fileName: String,
  val fileType: String, // "PDF" | "BACKUP" | "TEMPLATE"
  val block: String,
  val row: Int,
  val localPath: String,
  val contentUri: String,
  val sizeBytes: Long,
  val createdAt: Long,
)

@Entity(
  tableName = "piling_reports",
  indices = [Index(value = ["block", "row", "createdAt"])],
)
data class ReportSnapshotEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val reportTitle: String = "Mechanical pilling self 4",
  val block: String,
  val row: Int,
  val scopeLabel: String, // "Row 1" | "Row 2" | "Row 3"
  val modeKey: String, // "list" | "matrix" | "dist" | "circles" | "summary" | "issues"
  val reportText: String,
  val noteCount: Int,
  val createdAt: Long,
)
