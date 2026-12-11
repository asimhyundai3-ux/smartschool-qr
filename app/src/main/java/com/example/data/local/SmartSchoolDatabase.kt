package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [StudentEntity::class, TeacherEntity::class, AttendanceLogEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SmartSchoolDatabase : RoomDatabase() {
    abstract fun studentDao(): StudentDao
    abstract fun teacherDao(): TeacherDao
    abstract fun attendanceLogDao(): AttendanceLogDao

    companion object {
        @Volatile
        private var INSTANCE: SmartSchoolDatabase? = null

        fun getInstance(context: Context): SmartSchoolDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SmartSchoolDatabase::class.java,
                    "smartschool_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
