package com.example.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.MarkChatRead
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.AttendanceLogEntity
import com.example.data.local.StudentEntity
import com.example.data.repo.ScanMode
import com.example.data.repo.SmartSchoolRepository
import com.example.ui.SmartSchoolUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiCard
import com.example.ui.components.QrCameraPreview
import com.example.ui.components.StatusPill
import com.example.util.QrUtils
import java.util.Locale

@Composable
fun GateScannerScreen(
    state: SmartSchoolUiState,
    onSelectMode: (ScanMode) -> Unit,
    onSetCameraActive: (Boolean) -> Unit,
    onProcessScan: (String, ScanMode) -> Unit,
    onSetSimTime: (String) -> Unit,
    onSetUseLiveClock: (Boolean) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmClearLogs by remember { mutableStateOf(false) }

    if (confirmClearLogs) {
        AlertDialog(
            onDismissRequest = { confirmClearLogs = false },
            title = { Text("Clear Attendance Logs?") },
            text = { Text("This removes all recorded gate events and parent alert history from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearLogs = false
                        onClearLogs()
                    },
                    modifier = Modifier.testTag("confirm_clear_logs_button")
                ) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearLogs = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 840.dp

        if (isWide) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item { KpiStripRow(state) }
                item {
                    RosterSimulatorCard(
                        state = state,
                        onSetSimTime = onSetSimTime,
                        onSetUseLiveClock = onSetUseLiveClock
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        ScannerControlCard(
                            state = state,
                            onSelectMode = onSelectMode,
                            onSetCameraActive = onSetCameraActive,
                            onProcessScan = onProcessScan,
                            modifier = Modifier.weight(1f)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            LatestGateEventCard(latest = state.latestEvent)
                            AttendanceFeedHeader(
                                logCount = state.logs.size,
                                onClearClick = { confirmClearLogs = true }
                            )
                            if (state.logs.isEmpty()) {
                                EmptyStateCard(
                                    icon = Icons.Filled.MarkChatRead,
                                    title = "No Gate Events Yet",
                                    subtitle = "Scan a student QR card or tap a quick test chip to preview In / Late / Off status and parent alerts."
                                )
                            } else {
                                state.logs.forEach { log ->
                                    AttendanceLogRow(log = log)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item { KpiStripGrid(state) }
                item {
                    RosterSimulatorCard(
                        state = state,
                        onSetSimTime = onSetSimTime,
                        onSetUseLiveClock = onSetUseLiveClock
                    )
                }
                item {
                    ScannerControlCard(
                        state = state,
                        onSelectMode = onSelectMode,
                        onSetCameraActive = onSetCameraActive,
                        onProcessScan = onProcessScan
                    )
                }
                item {
                    LatestGateEventCard(latest = state.latestEvent)
                }
                item {
                    AttendanceFeedHeader(
                        logCount = state.logs.size,
                        onClearClick = { confirmClearLogs = true }
                    )
                }
                if (state.logs.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.MarkChatRead,
                            title = "No Gate Events Yet",
                            subtitle = "Scan a student QR card or tap a quick test chip to preview In / Late / Off status and parent alerts."
                        )
                    }
                } else {
                    items(state.logs, key = { it.id }) { log ->
                        AttendanceLogRow(log = log)
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiStripGrid(state: SmartSchoolUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiCard(
                label = "Total Students",
                value = state.students.size.toString(),
                accentColor = MaterialTheme.colorScheme.onSurface,
                icon = Icons.Filled.Groups,
                modifier = Modifier.weight(1f)
            )
            KpiCard(
                label = "On / Present",
                value = state.presentTodayCount.toString(),
                accentColor = MaterialTheme.colorScheme.secondary,
                icon = Icons.Filled.CheckCircle,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            KpiCard(
                label = "Off Checked-Out",
                value = state.offTodayCount.toString(),
                accentColor = MaterialTheme.colorScheme.tertiary,
                icon = Icons.AutoMirrored.Filled.Logout,
                modifier = Modifier.weight(1f)
            )
            KpiCard(
                label = "Parent Alerts",
                value = state.parentAlertsCount.toString(),
                accentColor = MaterialTheme.colorScheme.primary,
                icon = Icons.Filled.Sms,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun KpiStripRow(state: SmartSchoolUiState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        KpiCard(
            label = "Total Students",
            value = state.students.size.toString(),
            accentColor = MaterialTheme.colorScheme.onSurface,
            icon = Icons.Filled.Groups,
            modifier = Modifier.weight(1f)
        )
        KpiCard(
            label = "On / Present",
            value = state.presentTodayCount.toString(),
            accentColor = MaterialTheme.colorScheme.secondary,
            icon = Icons.Filled.CheckCircle,
            modifier = Modifier.weight(1f)
        )
        KpiCard(
            label = "Off Checked-Out",
            value = state.offTodayCount.toString(),
            accentColor = MaterialTheme.colorScheme.tertiary,
            icon = Icons.AutoMirrored.Filled.Logout,
            modifier = Modifier.weight(1f)
        )
        KpiCard(
            label = "Parent Alerts",
            value = state.parentAlertsCount.toString(),
            accentColor = MaterialTheme.colorScheme.primary,
            icon = Icons.Filled.Sms,
            modifier = Modifier.weight(1f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RosterSimulatorCard(
    state: SmartSchoolUiState,
    onSetSimTime: (String) -> Unit,
    onSetUseLiveClock: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val effectiveTime = state.effectiveTime
    val evaluatedStatus = SmartSchoolRepository.evaluateStatus(
        effectiveTime,
        state.rosterConfig,
        state.selectedScanMode
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccessTime,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (state.uiPreferences.useLiveClock) {
                            "Live Clock • $effectiveTime"
                        } else {
                            "Sim Time • $effectiveTime"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                StatusPill(status = evaluatedStatus)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val presets = listOf(
                    "07:45" to "07:45 On",
                    "08:35" to "08:35 Late",
                    "13:30" to "13:30 Off"
                )
                presets.forEach { (time, label) ->
                    val selected = !state.uiPreferences.useLiveClock && state.uiPreferences.simTime == time
                    FilterChip(
                        selected = selected,
                        onClick = { onSetSimTime(time) },
                        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("sim_preset_$time")
                    )
                }

                FilterChip(
                    selected = state.uiPreferences.useLiveClock,
                    onClick = { onSetUseLiveClock(!state.uiPreferences.useLiveClock) },
                    label = { Text("Live Clock", style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.testTag("sim_live_clock_chip")
                )

                FilterChip(
                    selected = false,
                    onClick = {
                        val parts = effectiveTime.split(":")
                        val initHour = parts.getOrNull(0)?.toIntOrNull() ?: 7
                        val initMin = parts.getOrNull(1)?.toIntOrNull() ?: 45
                        TimePickerDialog(
                            context,
                            { _, hourOfDay, minute ->
                                val formatted = String.format(
                                    Locale.US,
                                    "%02d:%02d",
                                    hourOfDay,
                                    minute
                                )
                                onSetSimTime(formatted)
                            },
                            initHour,
                            initMin,
                            true
                        ).show()
                    },
                    label = { Text("Custom Time", style = MaterialTheme.typography.labelMedium) },
                    modifier = Modifier.testTag("sim_custom_time_chip")
                )
            }

            Text(
                text = "Roster: ${state.rosterConfig.onStart}–${state.rosterConfig.onEnd} On-Time • After ${state.rosterConfig.onEnd} Late • ${state.rosterConfig.offStart}+ Off",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ScannerControlCard(
    state: SmartSchoolUiState,
    onSelectMode: (ScanMode) -> Unit,
    onSetCameraActive: (Boolean) -> Unit,
    onProcessScan: (String, ScanMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var manualCode by remember { mutableStateOf("") }
    var permissionDeniedMsg by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedMsg = false
            onSetCameraActive(true)
        } else {
            permissionDeniedMsg = true
            onSetCameraActive(false)
        }
    }

    val availableModes = buildList {
        if (state.rosterConfig.qrEnabled) add(ScanMode.QR)
        if (state.rosterConfig.faceEnabled) add(ScanMode.FACE)
        if (state.rosterConfig.manualPEnabled) add(ScanMode.MANUAL_P)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    text = "Smart Gate Attendance",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Choose scan mode or tap a quick student chip below",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (availableModes.size > 1) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    availableModes.forEachIndexed { index, mode ->
                        val label = when (mode) {
                            ScanMode.QR -> "QR Scan"
                            ScanMode.FACE -> "Face Scan"
                            ScanMode.MANUAL_P -> "Quick P"
                        }
                        SegmentedButton(
                            selected = state.selectedScanMode == mode,
                            onClick = { onSelectMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = availableModes.size
                            ),
                            modifier = Modifier.testTag("scan_mode_${mode.name.lowercase()}")
                        ) {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            when (state.selectedScanMode) {
                ScanMode.QR -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    permissionDeniedMsg = false
                                    onSetCameraActive(true)
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("start_qr_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.QrCodeScanner,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start Camera QR")
                        }

                        OutlinedButton(
                            onClick = { onSetCameraActive(false) },
                            enabled = state.isCameraActive,
                            modifier = Modifier.testTag("stop_qr_camera_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VideocamOff,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Stop")
                        }
                    }

                    AnimatedVisibility(
                        visible = state.isCameraActive,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        QrCameraPreview(
                            onQrDetected = { code ->
                                onProcessScan(code, ScanMode.QR)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                        )
                    }

                    if (!state.isCameraActive) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = if (permissionDeniedMsg) {
                                        "Camera permission was denied. Grant Camera permission or use manual Student ID / quick chips below."
                                    } else {
                                        "Camera idle — tap \"Start Camera QR\" to scan student ID cards, or enter an ID below."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (permissionDeniedMsg) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = manualCode,
                            onValueChange = { manualCode = it },
                            label = { Text("Student ID / QR Code") },
                            placeholder = { Text("e.g. STU-101") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    onProcessScan(manualCode, ScanMode.QR)
                                    manualCode = ""
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_qr_input")
                        )
                        Button(
                            onClick = {
                                onProcessScan(manualCode, ScanMode.QR)
                                manualCode = ""
                            },
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("manual_qr_scan_button")
                        ) {
                            Text("Scan")
                        }
                    }
                }

                ScanMode.FACE -> {
                    StudentSelectorActionPanel(
                        students = state.students,
                        description = "Optional Face Recognition Mode: select a student profile to simulate face match and trigger the Roster + Parent Alert pipeline.",
                        buttonLabel = "Match Face",
                        icon = Icons.Filled.Face,
                        buttonTestTag = "face_scan_match_button",
                        onSubmit = { student ->
                            onProcessScan(student.id, ScanMode.FACE)
                        }
                    )
                }

                ScanMode.MANUAL_P -> {
                    StudentSelectorActionPanel(
                        students = state.students,
                        description = "Optional Quick \"P\" Mode: mark a student Present (P) directly and send/log the parent notification.",
                        buttonLabel = "Mark P",
                        icon = Icons.Filled.HowToReg,
                        buttonTestTag = "manual_p_mark_button",
                        onSubmit = { student ->
                            onProcessScan(student.id, ScanMode.MANUAL_P)
                        }
                    )
                }
            }

            if (state.students.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Quick Tap Student QR Test",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.students.forEach { student ->
                            Surface(
                                onClick = { onProcessScan(student.id, ScanMode.QR) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.testTag("quick_chip_${student.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Badge,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "${student.name.substringBefore(" ")} • ${student.id}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudentSelectorActionPanel(
    students: List<StudentEntity>,
    description: String,
    buttonLabel: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    buttonTestTag: String,
    onSubmit: (StudentEntity) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var selectedStudent by remember(students) {
        mutableStateOf(students.firstOrNull())
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (students.isEmpty()) {
            Text(
                text = "Add students in the Students tab first.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        } else {
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded }
            ) {
                OutlinedTextField(
                    value = selectedStudent?.let { "${it.name} (${it.id} • ${it.className})" } ?: "",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Select Student") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                )
                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    students.forEach { student ->
                        DropdownMenuItem(
                            text = { Text("${student.name} (${student.id} • ${student.className})") },
                            onClick = {
                                selectedStudent = student
                                expanded = false
                            }
                        )
                    }
                }
            }

            Button(
                onClick = { selectedStudent?.let(onSubmit) },
                enabled = selectedStudent != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(buttonTestTag)
            ) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(buttonLabel)
            }
        }
    }
}

@Composable
private fun LatestGateEventCard(latest: AttendanceLogEntity?) {
    val context = LocalContext.current

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (latest != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LATEST GATE EVENT",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (latest != null) {
                    StatusPill(status = latest.status)
                }
            }

            if (latest == null) {
                Text(
                    text = "No scan yet today. Scan a student QR or tap a student chip to test On / Late / Off and parent alert formatting.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = "${latest.studentName} (${latest.className})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "ID: ${latest.studentId} • Mode: ${latest.scanMode} • Time: ${latest.scanTime}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (latest.autoMessageSent) {
                                "Parent Alert Ready → ${latest.parentName} (${latest.parentPhone})"
                            } else {
                                "Auto Parent Alert Off • ${latest.parentName} (${latest.parentPhone})"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = latest.parentMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            QrUtils.sendSmsIntent(context, latest.parentPhone, latest.parentMessage)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("latest_send_sms_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Send SMS")
                    }
                    OutlinedButton(
                        onClick = {
                            QrUtils.shareTextIntent(
                                context,
                                "Parent Alert - ${latest.studentName}",
                                latest.parentMessage
                            )
                        },
                        modifier = Modifier.testTag("latest_share_alert_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Share alert",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceFeedHeader(
    logCount: Int,
    onClearClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Live Attendance & Parent Messages ($logCount)",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (logCount > 0) {
            TextButton(
                onClick = onClearClick,
                modifier = Modifier.testTag("clear_logs_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteSweep,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Clear", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun AttendanceLogRow(log: AttendanceLogEntity) {
    val context = LocalContext.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = log.studentName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${log.studentId} • ${log.className} • ${log.scanTime} (${log.scanMode})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(status = log.status)
            }

            Text(
                text = log.parentMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${log.parentName} • ${log.parentPhone}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row {
                    IconButton(
                        onClick = {
                            QrUtils.sendSmsIntent(context, log.parentPhone, log.parentMessage)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Sms,
                            contentDescription = "Send SMS to parent",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            QrUtils.shareTextIntent(
                                context,
                                "Attendance Alert - ${log.studentName}",
                                log.parentMessage
                            )
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Share parent alert",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
