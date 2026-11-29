package com.example.workforce.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
  entities =
    [
      EmployeeEntity::class,
      MainGroupEntity::class,
      TaskEntity::class,
      AttendanceEntity::class,
      SubDistributionEntity::class,
      DistributionMemberEntity::class,
      EmployeeChangeLogEntity::class,
    ],
  version = 1,
  exportSchema = false,
)
@TypeConverters(WorkforceConverters::class)
abstract class WorkforceDatabase : RoomDatabase() {
  abstract fun workforceDao(): WorkforceDao

  companion object {
    @Volatile private var INSTANCE: WorkforceDatabase? = null

    fun getInstance(context: Context): WorkforceDatabase =
      INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                WorkforceDatabase::class.java,
                "workforce.db",
              )
              .build()
              .also { INSTANCE = it }
        }
  }
}