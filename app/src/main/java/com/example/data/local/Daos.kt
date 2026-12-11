package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StudentDao {
    @Query("SELECT * FROM students ORDER BY id ASC")
    fun observeAll(): Flow<List<StudentEntity>>

    @Query("SELECT * FROM students ORDER BY id ASC")
    suspend fun getAllOnce(): List<StudentEntity>

    @Query("SELECT * FROM students WHERE UPPER(id) = UPPER(:id) LIMIT 1")
    suspend fun getById(id: String): StudentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(students: List<StudentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(student: StudentEntity)

    @Query("UPDATE students SET feePaid = :paid WHERE id = :studentId")
    suspend fun updateFeePaid(studentId: String, paid: Boolean)

    @Query("UPDATE students SET feeAmount = :amount, feePaid = 0")
    suspend fun generateMonthlyFeesForAll(amount: Int)

    @Query("DELETE FROM students WHERE id = :studentId")
    suspend fun deleteById(studentId: String)

    @Query("DELETE FROM students")
    suspend fun deleteAll()
}

@Dao
interface TeacherDao {
    @Query("SELECT * FROM teachers ORDER BY id ASC")
    fun observeAll(): Flow<List<TeacherEntity>>

    @Query("SELECT * FROM teachers ORDER BY id ASC")
    suspend fun getAllOnce(): List<TeacherEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(teachers: List<TeacherEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(teacher: TeacherEntity)

    @Query("DELETE FROM teachers WHERE id = :teacherId")
    suspend fun deleteById(teacherId: String)

    @Query("DELETE FROM teachers")
    suspend fun deleteAll()
}

@Dao
interface AttendanceLogDao {
    @Query("SELECT * FROM attendance_logs ORDER BY timestamp DESC, id DESC")
    fun observeAll(): Flow<List<AttendanceLogEntity>>

    @Query("SELECT * FROM attendance_logs ORDER BY timestamp DESC, id DESC")
    suspend fun getAllOnce(): List<AttendanceLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: AttendanceLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<AttendanceLogEntity>)

    @Query("DELETE FROM attendance_logs")
    suspend fun deleteAll()
}
