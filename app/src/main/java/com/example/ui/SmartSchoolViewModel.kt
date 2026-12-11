package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppUiPreferences
import com.example.data.local.AttendanceLogEntity
import com.example.data.local.RosterConfig
import com.example.data.local.SchoolConfig
import com.example.data.local.SchoolSettingsStore
import com.example.data.local.SmartSchoolDatabase
import com.example.data.local.StudentEntity
import com.example.data.local.TeacherEntity
import com.example.BuildConfig
import com.example.data.repo.ScanMode
import com.example.data.repo.ScanResult
import com.example.data.repo.SmartSchoolRepository
import com.example.util.AppReleaseInfo
import com.example.util.UpdateCheckResult
import com.example.util.UpdateChecker
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SmartSchoolUiState(
    val students: List<StudentEntity> = emptyList(),
    val teachers: List<TeacherEntity> = emptyList(),
    val logs: List<AttendanceLogEntity> = emptyList(),
    val schoolConfig: SchoolConfig = SchoolConfig(),
    val rosterConfig: RosterConfig = RosterConfig(),
    val uiPreferences: AppUiPreferences = AppUiPreferences(),
    val latestEvent: AttendanceLogEntity? = null,
    val selectedScanMode: ScanMode = ScanMode.QR,
    val isCameraActive: Boolean = false,
    val availableUpdate: AppReleaseInfo? = null,
    val showUpdateDialog: Boolean = false,
    val isCheckingUpdate: Boolean = false
) {
    val todayKey: String get() = SmartSchoolRepository.currentDateKey()

    val presentTodayCount: Int
        get() = logs
            .filter { it.dateKey == todayKey && it.status in listOf("ON", "LATE", "P") }
            .map { it.studentId }
            .distinct()
            .size

    val offTodayCount: Int
        get() = logs
            .filter { it.dateKey == todayKey && it.status == "OFF" }
            .map { it.studentId }
            .distinct()
            .size

    val parentAlertsCount: Int
        get() = logs.count { it.autoMessageSent }

    val effectiveTime: String
        get() = if (uiPreferences.useLiveClock) {
            SmartSchoolRepository.currentHHmm()
        } else {
            uiPreferences.simTime
        }
}

class SmartSchoolViewModel(application: Application) : AndroidViewModel(application) {

    private val database = SmartSchoolDatabase.getInstance(application)
    private val settingsStore = SchoolSettingsStore(application)
    private val repository = SmartSchoolRepository(
        studentDao = database.studentDao(),
        teacherDao = database.teacherDao(),
        attendanceLogDao = database.attendanceLogDao(),
        settingsStore = settingsStore
    )

    private val selectedMode = MutableStateFlow(ScanMode.QR)
    private val cameraActive = MutableStateFlow(false)
    private val availableUpdate = MutableStateFlow<AppReleaseInfo?>(null)
    private val showUpdateDialog = MutableStateFlow(false)
    private val isCheckingUpdate = MutableStateFlow(false)

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private data class UpdateUiBundle(
        val update: AppReleaseInfo?,
        val showDialog: Boolean,
        val checking: Boolean
    )

    private val updateBundle = combine(
        availableUpdate,
        showUpdateDialog,
        isCheckingUpdate
    ) { upd, show, checking ->
        UpdateUiBundle(upd, show, checking)
    }

    val uiState: StateFlow<SmartSchoolUiState> = combine(
        repository.students,
        repository.teachers,
        repository.logs,
        repository.schoolConfig,
        repository.rosterConfig,
        repository.uiPreferences,
        selectedMode,
        cameraActive,
        updateBundle
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val students = values[0] as List<StudentEntity>
        @Suppress("UNCHECKED_CAST")
        val teachers = values[1] as List<TeacherEntity>
        @Suppress("UNCHECKED_CAST")
        val logs = values[2] as List<AttendanceLogEntity>
        val school = values[3] as SchoolConfig
        val roster = values[4] as RosterConfig
        val uiPrefs = values[5] as AppUiPreferences
        val mode = values[6] as ScanMode
        val isCam = values[7] as Boolean
        val updBundle = values[8] as UpdateUiBundle

        val resolvedMode = resolveAvailableMode(mode, roster)
        SmartSchoolUiState(
            students = students,
            teachers = teachers,
            logs = logs,
            schoolConfig = school,
            rosterConfig = roster,
            uiPreferences = uiPrefs,
            latestEvent = logs.firstOrNull(),
            selectedScanMode = resolvedMode,
            isCameraActive = isCam && resolvedMode == ScanMode.QR,
            availableUpdate = updBundle.update,
            showUpdateDialog = updBundle.showDialog,
            isCheckingUpdate = updBundle.checking
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SmartSchoolUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            val repo = repository.schoolConfig.first().githubRepo
            if (repo.isNotBlank()) {
                checkForUpdates(manual = false, repoOverride = repo)
            }
        }
    }

    private fun resolveAvailableMode(current: ScanMode, roster: RosterConfig): ScanMode {
        val isCurrentEnabled = when (current) {
            ScanMode.QR -> roster.qrEnabled
            ScanMode.FACE -> roster.faceEnabled
            ScanMode.MANUAL_P -> roster.manualPEnabled
        }
        if (isCurrentEnabled) return current
        return when {
            roster.qrEnabled -> ScanMode.QR
            roster.faceEnabled -> ScanMode.FACE
            roster.manualPEnabled -> ScanMode.MANUAL_P
            else -> ScanMode.QR
        }
    }

    fun selectScanMode(mode: ScanMode) {
        selectedMode.value = mode
        if (mode != ScanMode.QR) {
            cameraActive.value = false
        }
    }

    fun setCameraActive(active: Boolean) {
        cameraActive.value = active
    }

    fun setSimTime(timeHHmm: String) {
        viewModelScope.launch {
            repository.setSimTime(timeHHmm)
        }
    }

    fun setUseLiveClock(useLive: Boolean) {
        viewModelScope.launch {
            repository.setUseLiveClock(useLive)
        }
    }

    fun setDarkTheme(dark: Boolean) {
        viewModelScope.launch {
            repository.setDarkTheme(dark)
        }
    }

    fun processScan(rawCode: String, mode: ScanMode = uiState.value.selectedScanMode) {
        if (rawCode.isBlank()) {
            _toastEvents.tryEmit("Enter or scan a Student ID (e.g. STU-101)")
            return
        }
        viewModelScope.launch {
            when (val result = repository.processScan(rawCode, mode)) {
                is ScanResult.Success -> {
                    val badge = when (result.log.status) {
                        "ON" -> "On-Time"
                        "LATE" -> "Late"
                        "OFF" -> "Checked-Out"
                        "P" -> "Present (P)"
                        else -> result.log.status
                    }
                    _toastEvents.tryEmit("${result.student.name} marked $badge at ${result.log.scanTime}")
                }
                is ScanResult.NotFound -> {
                    _toastEvents.tryEmit("No student found for code \"${result.rawCode}\"")
                }
                is ScanResult.ModeDisabled -> {
                    _toastEvents.tryEmit("${result.mode.label} mode is disabled in Roster settings")
                }
            }
        }
    }

    fun addStudent(
        name: String,
        className: String,
        parentName: String,
        parentPhone: String,
        feeAmount: Int
    ) {
        if (name.isBlank() || className.isBlank() || parentName.isBlank() || parentPhone.isBlank()) {
            _toastEvents.tryEmit("Please fill in all student & parent fields")
            return
        }
        viewModelScope.launch {
            val student = repository.addStudent(name, className, parentName, parentPhone, feeAmount)
            _toastEvents.tryEmit("Saved ${student.name} (${student.id}) & generated QR card")
        }
    }

    fun deleteStudent(studentId: String) {
        viewModelScope.launch {
            repository.deleteStudent(studentId)
            _toastEvents.tryEmit("Removed student $studentId")
        }
    }

    fun toggleFeePaid(studentId: String, paid: Boolean) {
        viewModelScope.launch {
            repository.toggleFeePaid(studentId, paid)
        }
    }

    fun generateMonthlyFeesForAll(amount: Int) {
        viewModelScope.launch {
            repository.generateMonthlyFeesForAll(amount)
            _toastEvents.tryEmit("Generated monthly fee of $amount for all students")
        }
    }

    fun addTeacher(name: String, subject: String, phone: String) {
        if (name.isBlank() || subject.isBlank() || phone.isBlank()) {
            _toastEvents.tryEmit("Please fill in all teacher fields")
            return
        }
        viewModelScope.launch {
            val teacher = repository.addTeacher(name, subject, phone)
            _toastEvents.tryEmit("Added ${teacher.name} (${teacher.id})")
        }
    }

    fun deleteTeacher(teacherId: String) {
        viewModelScope.launch {
            repository.deleteTeacher(teacherId)
            _toastEvents.tryEmit("Removed teacher $teacherId")
        }
    }

    fun clearAttendanceLogs() {
        viewModelScope.launch {
            repository.clearAttendanceLogs()
            _toastEvents.tryEmit("Attendance logs cleared")
        }
    }

    fun saveRosterConfig(config: RosterConfig) {
        viewModelScope.launch {
            repository.saveRosterConfig(config)
            _toastEvents.tryEmit("Roster timings & attendance modes saved")
        }
    }

    fun saveSchoolConfig(config: SchoolConfig) {
        viewModelScope.launch {
            repository.saveSchoolConfig(config)
            _toastEvents.tryEmit("School profile saved")
        }
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    fun importBackupJson(jsonText: String) {
        viewModelScope.launch {
            val ok = repository.importBackupJson(jsonText)
            _toastEvents.tryEmit(
                if (ok) "Backup restored successfully" else "Invalid backup JSON file"
            )
        }
    }

    fun resetSampleData() {
        viewModelScope.launch {
            repository.resetSampleData()
            _toastEvents.tryEmit("Sample school data restored")
        }
    }

    fun checkForUpdates(manual: Boolean = true, repoOverride: String? = null) {
        viewModelScope.launch {
            val repo = repoOverride ?: uiState.value.schoolConfig.githubRepo
            isCheckingUpdate.value = true
            when (val res = UpdateChecker.checkGitHubRelease(repo, BuildConfig.VERSION_NAME)) {
                is UpdateCheckResult.UpdateAvailable -> {
                    availableUpdate.value = res.release
                    showUpdateDialog.value = true
                    if (manual) {
                        _toastEvents.tryEmit("Update ${res.release.tagName} available!")
                    }
                }
                is UpdateCheckResult.UpToDate -> {
                    availableUpdate.value = null
                    showUpdateDialog.value = false
                    if (manual) {
                        _toastEvents.tryEmit("You are on the latest version (v${res.currentVersion})")
                    }
                }
                UpdateCheckResult.RepoNotConfigured -> {
                    if (manual) {
                        _toastEvents.tryEmit("Enter your GitHub repo (owner/repo) first")
                    }
                }
                is UpdateCheckResult.Error -> {
                    if (manual) {
                        _toastEvents.tryEmit("Update check failed: ${res.message}")
                    }
                }
            }
            isCheckingUpdate.value = false
        }
    }

    fun openUpdateDialog() {
        if (availableUpdate.value != null) {
            showUpdateDialog.value = true
        }
    }

    fun dismissUpdateDialog() {
        showUpdateDialog.value = false
    }
}
