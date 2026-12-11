package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SchoolSettingsStore
import com.example.data.local.SmartSchoolDatabase
import com.example.data.repo.ScanMode
import com.example.data.repo.ScanResult
import com.example.data.repo.SmartSchoolRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartSchoolDatabaseTest {

    private lateinit var db: SmartSchoolDatabase
    private lateinit var repo: SmartSchoolRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, SmartSchoolDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = SmartSchoolRepository(
            studentDao = db.studentDao(),
            teacherDao = db.teacherDao(),
            attendanceLogDao = db.attendanceLogDao(),
            settingsStore = SchoolSettingsStore(context)
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun repository_crudAndAllScanModes_workEndToEnd() = runBlocking {
        repo.ensureSeeded()
        assertEquals(3, repo.students.first().size)
        assertEquals(2, repo.teachers.first().size)

        val addedStu = repo.addStudent("Bilal Khan", "8th-A", "Imran Khan", "03001112233", 2800)
        assertEquals("STU-104", addedStu.id)

        val addedTch = repo.addTeacher("Miss Ayesha", "Math", "03009998877")
        assertEquals("TCH-03", addedTch.id)

        repo.toggleFeePaid("STU-104", true)
        assertTrue(repo.students.first().first { it.id == "STU-104" }.feePaid)

        repo.setSimTime("07:45")
        val qrRes = repo.processScan("STU-104", ScanMode.QR) as ScanResult.Success
        assertEquals("ON", qrRes.log.status)

        repo.setSimTime("08:35")
        val faceRes = repo.processScan("STU-104", ScanMode.FACE) as ScanResult.Success
        assertEquals("LATE", faceRes.log.status)

        repo.setSimTime("13:30")
        val offRes = repo.processScan("STU-104", ScanMode.QR) as ScanResult.Success
        assertEquals("OFF", offRes.log.status)

        val manualPRes = repo.processScan("STU-104", ScanMode.MANUAL_P) as ScanResult.Success
        assertEquals("P", manualPRes.log.status)

        assertEquals(4, repo.logs.first().size)
    }
}
