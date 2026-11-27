package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities =
    [
      PileCellEntity::class,
      ActualSlopeEntity::class,
      ImportedSlopeEntity::class,
      SavedFileEntity::class,
      ReportSnapshotEntity::class,
    ],
  version = 2,
  exportSchema = false,
)
abstract class PilingDatabase : RoomDatabase() {
  abstract fun pilingDao(): PilingDao

  companion object {
    @Volatile private var INSTANCE: PilingDatabase? = null

    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `piling_reports` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `reportTitle` TEXT NOT NULL,
              `block` TEXT NOT NULL,
              `row` INTEGER NOT NULL,
              `scopeLabel` TEXT NOT NULL,
              `modeKey` TEXT NOT NULL,
              `reportText` TEXT NOT NULL,
              `noteCount` INTEGER NOT NULL,
              `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_piling_reports_block_row_createdAt` ON `piling_reports` (`block`, `row`, `createdAt`)"
          )
        }
      }

    fun getInstance(context: Context): PilingDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                PilingDatabase::class.java,
                "piling_notes.db",
              )
              .addMigrations(MIGRATION_1_2)
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
