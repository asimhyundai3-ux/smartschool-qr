package com.example

import com.example.util.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun isNewerVersion_comparesSemanticVersionsCorrectly() {
        assertTrue(UpdateChecker.isNewerVersion("1.0.1", "1.0"))
        assertTrue(UpdateChecker.isNewerVersion("1.1.0", "1.0.9"))
        assertTrue(UpdateChecker.isNewerVersion("2.0", "1.9.9"))
        assertFalse(UpdateChecker.isNewerVersion("1.0", "1.0"))
        assertFalse(UpdateChecker.isNewerVersion("1.0.0", "1.0"))
        assertFalse(UpdateChecker.isNewerVersion("0.9.9", "1.0"))
    }

    @Test
    fun normalizeRepo_cleansFullGitHubUrlsAndSlashes() {
        assertEquals(
            "asimhyundai3/smartschool-qr",
            UpdateChecker.normalizeRepo("https://github.com/asimhyundai3/smartschool-qr.git")
        )
        assertEquals(
            "asimhyundai3/smartschool-qr",
            UpdateChecker.normalizeRepo(" asimhyundai3/smartschool-qr/ ")
        )
    }
}
