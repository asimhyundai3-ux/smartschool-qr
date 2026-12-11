package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "students")
data class StudentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val className: String,
    val parentName: String,
    val parentPhone: String,
    val feePaid: Boolean = false,
    val feeAmount: Int = 2500,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "teachers")
data class TeacherEntity(
    @PrimaryKey val id: String,
    val name: String,
    val subject: String,
    val phone: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "attendance_logs")
data class AttendanceLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val studentId: String,
    val studentName: String,
    val className: String,
    val parentName: String,
    val parentPhone: String,
    val status: String, // "ON", "LATE", "OFF", "P"
    val scanMode: String, // "QR", "FACE", "MANUAL_P"
    val scanTime: String, // HH:mm
    val dateKey: String, // yyyy-MM-dd
    val parentMessage: String,
    val autoMessageSent: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)
