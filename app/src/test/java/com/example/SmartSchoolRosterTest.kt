package com.example

import com.example.data.local.RosterConfig
import com.example.data.repo.ScanMode
import com.example.data.repo.SmartSchoolRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class SmartSchoolRosterTest {

    private val defaultRoster = RosterConfig(
        onStart = "07:00",
        onEnd = "08:15",
        offStart = "13:00"
    )

    @Test
    fun evaluateStatus_returnsOnBeforeCutoff() {
        assertEquals("ON", SmartSchoolRepository.evaluateStatus("07:45", defaultRoster, ScanMode.QR))
        assertEquals("ON", SmartSchoolRepository.evaluateStatus("08:15", defaultRoster, ScanMode.FACE))
    }

    @Test
    fun evaluateStatus_returnsLateBetweenCutoffAndOffStart() {
        assertEquals("LATE", SmartSchoolRepository.evaluateStatus("08:16", defaultRoster, ScanMode.QR))
        assertEquals("LATE", SmartSchoolRepository.evaluateStatus("08:35", defaultRoster, ScanMode.QR))
        assertEquals("LATE", SmartSchoolRepository.evaluateStatus("12:59", defaultRoster, ScanMode.FACE))
    }

    @Test
    fun evaluateStatus_returnsOffAtOrAfterOffStart() {
        assertEquals("OFF", SmartSchoolRepository.evaluateStatus("13:00", defaultRoster, ScanMode.QR))
        assertEquals("OFF", SmartSchoolRepository.evaluateStatus("13:30", defaultRoster, ScanMode.QR))
    }

    @Test
    fun evaluateStatus_manualPReturnsP() {
        assertEquals("P", SmartSchoolRepository.evaluateStatus("08:35", defaultRoster, ScanMode.MANUAL_P))
    }

    @Test
    fun extractStudentId_handlesPlainAndDelimitedPayloads() {
        assertEquals("STU-101", SmartSchoolRepository.extractStudentId(" STU-101 "))
        assertEquals("STU-102", SmartSchoolRepository.extractStudentId("SMARTSCHOOL|SCH-101|STU-102"))
        assertEquals("STU-103", SmartSchoolRepository.extractStudentId("QR:STU-103"))
    }

    @Test
    fun formatTemplate_replacesAllPlaceholders() {
        val formatted = SmartSchoolRepository.formatTemplate(
            template = "{school}: {student} arrived at {time} ({status}).",
            schoolName = "Al-Noor Smart School",
            studentName = "Zainab Tariq",
            time = "07:45",
            status = "ON"
        )
        assertEquals(
            "Al-Noor Smart School: Zainab Tariq arrived at 07:45 (On-Time).",
            formatted
        )
    }
}
