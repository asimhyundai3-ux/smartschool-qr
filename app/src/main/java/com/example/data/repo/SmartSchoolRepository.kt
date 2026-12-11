package com.example.data.repo

import com.example.data.local.AppUiPreferences
import com.example.data.local.AttendanceLogDao
import com.example.data.local.AttendanceLogEntity
import com.example.data.local.RosterConfig
import com.example.data.local.SchoolConfig
import com.example.data.local.SchoolSettingsStore
import com.example.data.local.StudentDao
import com.example.data.local.StudentEntity
import com.example.data.local.TeacherDao
import com.example.data.local.TeacherEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ScanMode(val label: String) {
    QR("QR"),
    FACE("FACE"),
    MANUAL_P("MANUAL_P")
}

sealed class ScanResult {
    data class Success(val log: AttendanceLogEntity, val student: StudentEntity) : ScanResult()
    data class NotFound(val rawCode: String) : ScanResult()
    data class ModeDisabled(val mode: ScanMode) : ScanResult()
}

class SmartSchoolRepository(
    private val studentDao: StudentDao,
    private val teacherDao: TeacherDao,
    private val attendanceLogDao: AttendanceLogDao,
    private val settingsStore: SchoolSettingsStore
) {
    private val seedMutex = Mutex()

    val students: Flow<List<StudentEntity>> = studentDao.observeAll()
    val teachers: Flow<List<TeacherEntity>> = teacherDao.observeAll()
    val logs: Flow<List<AttendanceLogEntity>> = attendanceLogDao.observeAll()
    val schoolConfig: Flow<SchoolConfig> = settingsStore.schoolConfig
    val rosterConfig: Flow<RosterConfig> = settingsStore.rosterConfig
    val uiPreferences: Flow<AppUiPreferences> = settingsStore.uiPreferences

    suspend fun ensureSeeded() {
        seedMutex.withLock {
            if (!settingsStore.hasSeeded()) {
                if (studentDao.getAllOnce().isEmpty()) {
                    studentDao.insertAll(defaultStudents())
                }
                if (teacherDao.getAllOnce().isEmpty()) {
                    teacherDao.insertAll(defaultTeachers())
                }
                settingsStore.markSeeded()
            }
        }
    }

    suspend fun resetSampleData() {
        studentDao.deleteAll()
        teacherDao.deleteAll()
        attendanceLogDao.deleteAll()
        studentDao.insertAll(defaultStudents())
        teacherDao.insertAll(defaultTeachers())
        settingsStore.saveSchoolConfig(SchoolConfig())
        settingsStore.saveRosterConfig(RosterConfig())
        settingsStore.setSimTime("07:45")
        settingsStore.markSeeded()
    }

    suspend fun addStudent(
        name: String,
        className: String,
        parentName: String,
        parentPhone: String,
        feeAmount: Int
    ): StudentEntity {
        val existing = studentDao.getAllOnce()
        val maxNum = existing.mapNotNull {
            it.id.removePrefix("STU-").toIntOrNull()
        }.maxOrNull() ?: 100
        val nextId = "STU-${maxNum + 1}"
        val student = StudentEntity(
            id = nextId,
            name = name.trim(),
            className = className.trim(),
            parentName = parentName.trim(),
            parentPhone = parentPhone.trim(),
            feePaid = false,
            feeAmount = feeAmount.coerceAtLeast(0)
        )
        studentDao.insert(student)
        return student
    }

    suspend fun deleteStudent(studentId: String) {
        studentDao.deleteById(studentId)
    }

    suspend fun toggleFeePaid(studentId: String, paid: Boolean) {
        studentDao.updateFeePaid(studentId, paid)
    }

    suspend fun generateMonthlyFeesForAll(amount: Int) {
        studentDao.generateMonthlyFeesForAll(amount.coerceAtLeast(0))
    }

    suspend fun addTeacher(name: String, subject: String, phone: String): TeacherEntity {
        val existing = teacherDao.getAllOnce()
        val maxNum = existing.mapNotNull {
            it.id.removePrefix("TCH-").toIntOrNull()
        }.maxOrNull() ?: 0
        val nextId = "TCH-${(maxNum + 1).toString().padStart(2, '0')}"
        val teacher = TeacherEntity(
            id = nextId,
            name = name.trim(),
            subject = subject.trim(),
            phone = phone.trim()
        )
        teacherDao.insert(teacher)
        return teacher
    }

    suspend fun deleteTeacher(teacherId: String) {
        teacherDao.deleteById(teacherId)
    }

    suspend fun clearAttendanceLogs() {
        attendanceLogDao.deleteAll()
    }

    suspend fun saveSchoolConfig(config: SchoolConfig) {
        settingsStore.saveSchoolConfig(config)
    }

    suspend fun saveRosterConfig(config: RosterConfig) {
        settingsStore.saveRosterConfig(config)
    }

    suspend fun setSimTime(timeHHmm: String) {
        settingsStore.setSimTime(timeHHmm)
    }

    suspend fun setUseLiveClock(useLive: Boolean) {
        settingsStore.setUseLiveClock(useLive)
    }

    suspend fun setDarkTheme(dark: Boolean) {
        settingsStore.setDarkTheme(dark)
    }

    suspend fun processScan(rawCode: String, mode: ScanMode): ScanResult {
        val roster = settingsStore.rosterConfig.first()
        val school = settingsStore.schoolConfig.first()
        val ui = settingsStore.uiPreferences.first()

        val enabled = when (mode) {
            ScanMode.QR -> roster.qrEnabled
            ScanMode.FACE -> roster.faceEnabled
            ScanMode.MANUAL_P -> roster.manualPEnabled
        }
        if (!enabled) return ScanResult.ModeDisabled(mode)

        val cleanedCode = extractStudentId(rawCode)
        val student = studentDao.getById(cleanedCode) ?: return ScanResult.NotFound(rawCode.trim())

        val activeTime = if (ui.useLiveClock) currentHHmm() else ui.simTime
        val status = evaluateStatus(activeTime, roster, mode)
        val template = if (status == "OFF") roster.tplOff else roster.tplIn
        val message = formatTemplate(
            template = template,
            schoolName = school.name,
            studentName = student.name,
            time = activeTime,
            status = status
        )

        val log = AttendanceLogEntity(
            studentId = student.id,
            studentName = student.name,
            className = student.className,
            parentName = student.parentName,
            parentPhone = student.parentPhone,
            status = status,
            scanMode = mode.label,
            scanTime = activeTime,
            dateKey = currentDateKey(),
            parentMessage = message,
            autoMessageSent = roster.autoMsg
        )
        val insertedId = attendanceLogDao.insert(log)
        return ScanResult.Success(log.copy(id = insertedId), student)
    }

    suspend fun exportBackupJson(): String {
        val school = settingsStore.schoolConfig.first()
        val roster = settingsStore.rosterConfig.first()
        val students = studentDao.getAllOnce()
        val teachers = teacherDao.getAllOnce()
        val logs = attendanceLogDao.getAllOnce()

        val root = JSONObject().apply {
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            put("school", JSONObject().apply {
                put("name", school.name)
                put("code", school.code)
                put("phone", school.phone)
                put("githubRepo", school.githubRepo)
            })
            put("roster", JSONObject().apply {
                put("onStart", roster.onStart)
                put("onEnd", roster.onEnd)
                put("offStart", roster.offStart)
                put("qrEnabled", roster.qrEnabled)
                put("faceEnabled", roster.faceEnabled)
                put("manualPEnabled", roster.manualPEnabled)
                put("autoMsg", roster.autoMsg)
                put("tplIn", roster.tplIn)
                put("tplOff", roster.tplOff)
            })
            put("students", JSONArray().apply {
                students.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("name", s.name)
                        put("className", s.className)
                        put("parentName", s.parentName)
                        put("parentPhone", s.parentPhone)
                        put("feePaid", s.feePaid)
                        put("feeAmount", s.feeAmount)
                    })
                }
            })
            put("teachers", JSONArray().apply {
                teachers.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("name", t.name)
                        put("subject", t.subject)
                        put("phone", t.phone)
                    })
                }
            })
            put("logs", JSONArray().apply {
                logs.forEach { l ->
                    put(JSONObject().apply {
                        put("studentId", l.studentId)
                        put("studentName", l.studentName)
                        put("className", l.className)
                        put("parentName", l.parentName)
                        put("parentPhone", l.parentPhone)
                        put("status", l.status)
                        put("scanMode", l.scanMode)
                        put("scanTime", l.scanTime)
                        put("dateKey", l.dateKey)
                        put("parentMessage", l.parentMessage)
                        put("autoMessageSent", l.autoMessageSent)
                        put("timestamp", l.timestamp)
                    })
                }
            })
        }
        return root.toString(2)
    }

    suspend fun importBackupJson(jsonText: String): Boolean {
        return try {
            val root = JSONObject(jsonText)
            val schoolObj = root.optJSONObject("school")
            if (schoolObj != null) {
                settingsStore.saveSchoolConfig(
                    SchoolConfig(
                        name = schoolObj.optString("name", "Al-Noor Smart School"),
                        code = schoolObj.optString("code", "SCH-101"),
                        phone = schoolObj.optString("phone", ""),
                        githubRepo = schoolObj.optString("githubRepo", "")
                    )
                )
            }
            val rosterObj = root.optJSONObject("roster")
            if (rosterObj != null) {
                settingsStore.saveRosterConfig(
                    RosterConfig(
                        onStart = rosterObj.optString("onStart", "07:00"),
                        onEnd = rosterObj.optString("onEnd", "08:15"),
                        offStart = rosterObj.optString("offStart", "13:00"),
                        qrEnabled = rosterObj.optBoolean("qrEnabled", true),
                        faceEnabled = rosterObj.optBoolean("faceEnabled", true),
                        manualPEnabled = rosterObj.optBoolean("manualPEnabled", true),
                        autoMsg = rosterObj.optBoolean("autoMsg", true),
                        tplIn = rosterObj.optString("tplIn", "{school}: {student} arrived at {time} ({status})."),
                        tplOff = rosterObj.optString("tplOff", "{school}: {student} left school at {time} ({status}).")
                    )
                )
            }
            val stuArr = root.optJSONArray("students")
            if (stuArr != null) {
                val list = buildList {
                    for (i in 0 until stuArr.length()) {
                        val o = stuArr.getJSONObject(i)
                        add(
                            StudentEntity(
                                id = o.getString("id"),
                                name = o.getString("name"),
                                className = o.optString("className", ""),
                                parentName = o.optString("parentName", ""),
                                parentPhone = o.optString("parentPhone", ""),
                                feePaid = o.optBoolean("feePaid", false),
                                feeAmount = o.optInt("feeAmount", 2500)
                            )
                        )
                    }
                }
                studentDao.deleteAll()
                studentDao.insertAll(list)
            }
            val tchArr = root.optJSONArray("teachers")
            if (tchArr != null) {
                val list = buildList {
                    for (i in 0 until tchArr.length()) {
                        val o = tchArr.getJSONObject(i)
                        add(
                            TeacherEntity(
                                id = o.getString("id"),
                                name = o.getString("name"),
                                subject = o.optString("subject", ""),
                                phone = o.optString("phone", "")
                            )
                        )
                    }
                }
                teacherDao.deleteAll()
                teacherDao.insertAll(list)
            }
            val logsArr = root.optJSONArray("logs")
            if (logsArr != null) {
                val list = buildList {
                    for (i in 0 until logsArr.length()) {
                        val o = logsArr.getJSONObject(i)
                        add(
                            AttendanceLogEntity(
                                studentId = o.getString("studentId"),
                                studentName = o.getString("studentName"),
                                className = o.optString("className", ""),
                                parentName = o.optString("parentName", ""),
                                parentPhone = o.optString("parentPhone", ""),
                                status = o.optString("status", "ON"),
                                scanMode = o.optString("scanMode", "QR"),
                                scanTime = o.optString("scanTime", "07:45"),
                                dateKey = o.optString("dateKey", currentDateKey()),
                                parentMessage = o.optString("parentMessage", ""),
                                autoMessageSent = o.optBoolean("autoMessageSent", true),
                                timestamp = o.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                    }
                }
                attendanceLogDao.deleteAll()
                attendanceLogDao.insertAll(list)
            }
            settingsStore.markSeeded()
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        fun extractStudentId(rawCode: String): String {
            val trimmed = rawCode.trim()
            if (trimmed.contains("|")) {
                return trimmed.substringAfterLast("|").trim()
            }
            if (trimmed.contains(":")) {
                val after = trimmed.substringAfterLast(":").trim()
                if (after.startsWith("STU-", ignoreCase = true)) return after
            }
            return trimmed
        }

        fun toMinutes(hhMm: String): Int {
            val parts = hhMm.split(":")
            val h = parts.getOrNull(0)?.toIntOrNull() ?: 7
            val m = parts.getOrNull(1)?.toIntOrNull() ?: 45
            return (h.coerceIn(0, 23) * 60) + m.coerceIn(0, 59)
        }

        fun evaluateStatus(timeHHmm: String, roster: RosterConfig, mode: ScanMode): String {
            if (mode == ScanMode.MANUAL_P) return "P"
            val currentMin = toMinutes(timeHHmm)
            val onEndMin = toMinutes(roster.onEnd)
            val offStartMin = toMinutes(roster.offStart)

            return when {
                currentMin >= offStartMin -> "OFF"
                currentMin <= onEndMin -> "ON"
                else -> "LATE"
            }
        }

        fun formatTemplate(
            template: String,
            schoolName: String,
            studentName: String,
            time: String,
            status: String
        ): String {
            val humanStatus = when (status) {
                "ON" -> "On-Time"
                "LATE" -> "Late"
                "OFF" -> "Checked-Out"
                "P" -> "Present"
                else -> status
            }
            return template
                .replace("{school}", schoolName)
                .replace("{student}", studentName)
                .replace("{time}", time)
                .replace("{status}", humanStatus)
        }

        fun currentHHmm(): String =
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

        fun currentDateKey(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

        fun defaultStudents(): List<StudentEntity> = listOf(
            StudentEntity(
                id = "STU-101",
                name = "Zainab Tariq",
                className = "7th-A",
                parentName = "Tariq Mehmood (Baba)",
                parentPhone = "03007654321",
                feePaid = false,
                feeAmount = 2500
            ),
            StudentEntity(
                id = "STU-102",
                name = "Hamza Ali",
                className = "9th-B",
                parentName = "Rubina Ali (Mama)",
                parentPhone = "03216543210",
                feePaid = true,
                feeAmount = 3000
            ),
            StudentEntity(
                id = "STU-103",
                name = "Amina Usman",
                className = "5th-A",
                parentName = "Usman Ghani (Baba)",
                parentPhone = "03335554433",
                feePaid = false,
                feeAmount = 2200
            )
        )

        fun defaultTeachers(): List<TeacherEntity> = listOf(
            TeacherEntity(
                id = "TCH-01",
                name = "Sir Bilal Ahmad",
                subject = "Physics & Math",
                phone = "03014445566"
            ),
            TeacherEntity(
                id = "TCH-02",
                name = "Miss Sana Khalid",
                subject = "English & Science",
                phone = "03457778899"
            )
        )
    }
}
