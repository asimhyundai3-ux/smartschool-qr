package com.example.ui.screens

import android.app.TimePickerDialog
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.local.RosterConfig
import com.example.data.local.SchoolConfig
import com.example.ui.SmartSchoolUiState
import com.example.util.AppReleaseInfo
import com.example.util.QrUtils
import com.example.util.UpdateChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

enum class SetupSection(val label: String) {
    ROSTER("Roster & Modes"),
    SCHOOL("School Setup")
}

@Composable
fun SetupScreen(
    state: SmartSchoolUiState,
    initialSection: SetupSection = SetupSection.ROSTER,
    onSaveRosterConfig: (RosterConfig) -> Unit,
    onSaveSchoolConfig: (SchoolConfig) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onExportBackupJson: suspend () -> String,
    onImportBackupJson: (String) -> Unit,
    onResetSampleData: () -> Unit,
    onCheckForUpdates: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSection by remember(initialSection) { mutableStateOf(initialSection) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SetupSection.entries.forEachIndexed { index, section ->
                    SegmentedButton(
                        selected = activeSection == section,
                        onClick = { activeSection = section },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = SetupSection.entries.size
                        ),
                        modifier = Modifier.testTag("setup_section_${section.name.lowercase()}")
                    ) {
                        Text(section.label)
                    }
                }
            }
        }

        when (activeSection) {
            SetupSection.ROSTER -> {
                item {
                    RosterSettingsCard(
                        roster = state.rosterConfig,
                        onSave = onSaveRosterConfig
                    )
                }
            }

            SetupSection.SCHOOL -> {
                item {
                    SchoolSetupCard(
                        school = state.schoolConfig,
                        darkTheme = state.uiPreferences.darkTheme,
                        availableUpdate = state.availableUpdate,
                        isCheckingUpdate = state.isCheckingUpdate,
                        onSaveSchool = onSaveSchoolConfig,
                        onSetDarkTheme = onSetDarkTheme,
                        onExportBackupJson = onExportBackupJson,
                        onImportBackupJson = onImportBackupJson,
                        onResetSampleData = onResetSampleData,
                        onCheckForUpdates = onCheckForUpdates
                    )
                }
            }
        }
    }
}

@Composable
private fun RosterSettingsCard(
    roster: RosterConfig,
    onSave: (RosterConfig) -> Unit
) {
    val context = LocalContext.current
    var onStart by remember(roster) { mutableStateOf(roster.onStart) }
    var onEnd by remember(roster) { mutableStateOf(roster.onEnd) }
    var offStart by remember(roster) { mutableStateOf(roster.offStart) }
    var qrEnabled by remember(roster) { mutableStateOf(roster.qrEnabled) }
    var faceEnabled by remember(roster) { mutableStateOf(roster.faceEnabled) }
    var manualPEnabled by remember(roster) { mutableStateOf(roster.manualPEnabled) }
    var autoMsg by remember(roster) { mutableStateOf(roster.autoMsg) }
    var tplIn by remember(roster) { mutableStateOf(roster.tplIn) }
    var tplOff by remember(roster) { mutableStateOf(roster.tplOff) }

    fun pickTime(current: String, onPicked: (String) -> Unit) {
        val parts = current.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 7
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        TimePickerDialog(
            context,
            { _, hourOfDay, minute ->
                onPicked(String.format(Locale.US, "%02d:%02d", hourOfDay, minute))
            },
            h,
            m,
            true
        ).show()
    }

    Surface(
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
                    text = "Roster Timings & Attendance Modes",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Set when a scan counts as On-Time, Late, or Off, and toggle optional gate modes.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimeSlotButton(
                    label = "On Start",
                    value = onStart,
                    onClick = { pickTime(onStart) { onStart = it } },
                    modifier = Modifier.weight(1f)
                )
                TimeSlotButton(
                    label = "Late Cutoff",
                    value = onEnd,
                    onClick = { pickTime(onEnd) { onEnd = it } },
                    modifier = Modifier.weight(1f)
                )
                TimeSlotButton(
                    label = "Off Start",
                    value = offStart,
                    onClick = { pickTime(offStart) { offStart = it } },
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            ModeToggleRow(
                label = "QR Code Gate Scan (Primary)",
                checked = qrEnabled,
                onCheckedChange = { qrEnabled = it },
                testTag = "toggle_qr_mode"
            )
            ModeToggleRow(
                label = "Optional Face Scan Mode",
                checked = faceEnabled,
                onCheckedChange = { faceEnabled = it },
                testTag = "toggle_face_mode"
            )
            ModeToggleRow(
                label = "Optional Manual \"P\" (Present) Button",
                checked = manualPEnabled,
                onCheckedChange = { manualPEnabled = it },
                testTag = "toggle_manual_p_mode"
            )
            ModeToggleRow(
                label = "Auto Parent Message on IN / OFF Scan",
                checked = autoMsg,
                onCheckedChange = { autoMsg = it },
                testTag = "toggle_auto_msg"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text(
                text = "Placeholders: {school}, {student}, {time}, {status}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            OutlinedTextField(
                value = tplIn,
                onValueChange = { tplIn = it },
                label = { Text("In / On Message Template") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tpl_in_input")
            )

            OutlinedTextField(
                value = tplOff,
                onValueChange = { tplOff = it },
                label = { Text("Off / Departure Message Template") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tpl_off_input")
            )

            Button(
                onClick = {
                    onSave(
                        RosterConfig(
                            onStart = onStart,
                            onEnd = onEnd,
                            offStart = offStart,
                            qrEnabled = qrEnabled,
                            faceEnabled = faceEnabled,
                            manualPEnabled = manualPEnabled,
                            autoMsg = autoMsg,
                            tplIn = tplIn,
                            tplOff = tplOff
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_roster_button")
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Roster & Rules")
            }
        }
    }
}

@Composable
private fun TimeSlotButton(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AccessTime,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ModeToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun SchoolSetupCard(
    school: SchoolConfig,
    darkTheme: Boolean,
    availableUpdate: AppReleaseInfo?,
    isCheckingUpdate: Boolean,
    onSaveSchool: (SchoolConfig) -> Unit,
    onSetDarkTheme: (Boolean) -> Unit,
    onExportBackupJson: suspend () -> String,
    onImportBackupJson: (String) -> Unit,
    onResetSampleData: () -> Unit,
    onCheckForUpdates: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var schoolName by remember { mutableStateOf(school.name) }
    var schoolCode by remember { mutableStateOf(school.code) }
    var schoolPhone by remember { mutableStateOf(school.phone) }
    var githubRepo by remember { mutableStateOf(school.githubRepo) }
    var confirmReset by remember { mutableStateOf(false) }

    LaunchedEffect(school) {
        schoolName = school.name
        schoolCode = school.code
        schoolPhone = school.phone
        githubRepo = school.githubRepo
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val json = onExportBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                }
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val content = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                        it.readText()
                    }
                }
                if (!content.isNullOrBlank()) {
                    onImportBackupJson(content)
                }
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset Sample Data?") },
            text = { Text("This restores the default sample students, teachers, and school settings, clearing current attendance logs.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmReset = false
                        onResetSampleData()
                    }
                ) {
                    Text("Reset", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // School Identity Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(20.dp))
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_school_banner_1797011637212),
                contentDescription = "School Campus Banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.25f),
                                Color(0xFF090E1A).copy(alpha = 0.88f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = school.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Text(
                    text = "${school.code} • Offline Local Auto-Save (Zero Cloud Setup)",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFFCD34D)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "School Self-Setup",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Any school can customize its name, code, and alert contact right here—everything saves locally on device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = schoolName,
                    onValueChange = { schoolName = it },
                    label = { Text("School Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("school_name_input")
                )

                OutlinedTextField(
                    value = schoolCode,
                    onValueChange = { schoolCode = it },
                    label = { Text("School Code") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("school_code_input")
                )

                OutlinedTextField(
                    value = schoolPhone,
                    onValueChange = { schoolPhone = it },
                    label = { Text("School Phone / Alert Sender Label") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("school_phone_input")
                )

                OutlinedTextField(
                    value = githubRepo,
                    onValueChange = { githubRepo = it },
                    label = { Text("GitHub Repo for Auto-Updates (owner/repo)") },
                    placeholder = { Text("e.g. username/smartschool-qr") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("github_repo_input")
                )

                Button(
                    onClick = {
                        onSaveSchool(
                            SchoolConfig(
                                name = schoolName,
                                code = schoolCode,
                                phone = schoolPhone,
                                githubRepo = githubRepo
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_school_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save School Profile")
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = "App Updates (GitHub Releases)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Installed: v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • ${BuildConfig.APPLICATION_ID}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onSaveSchool(
                                SchoolConfig(
                                    name = schoolName,
                                    code = schoolCode,
                                    phone = schoolPhone,
                                    githubRepo = githubRepo
                                )
                            )
                            onCheckForUpdates(githubRepo)
                        },
                        enabled = !isCheckingUpdate,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("check_updates_button")
                    ) {
                        if (isCheckingUpdate) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.SystemUpdate,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isCheckingUpdate) "Checking..." else "Check Updates")
                    }

                    if (availableUpdate != null) {
                        Button(
                            onClick = {
                                UpdateChecker.openUpdateUrl(context, availableUpdate.downloadUrl)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("setup_download_update_button")
                        ) {
                            Text("Install ${availableUpdate.tagName}")
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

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
                            imageVector = Icons.Filled.DarkMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Midnight Slate Dark Theme",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Switch(
                        checked = darkTheme,
                        onCheckedChange = onSetDarkTheme,
                        modifier = Modifier.testTag("dark_theme_switch")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Text(
                    text = "Backup & Data Management",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            createBackupLauncher.launch("smartschool_backup_${school.code}.json")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_backup_button")
                    ) {
                        Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save JSON")
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val json = onExportBackupJson()
                                QrUtils.shareTextIntent(
                                    context,
                                    "${school.name} Backup JSON",
                                    json
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_backup_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share JSON")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            openBackupLauncher.launch(arrayOf("application/json", "text/plain"))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_backup_button")
                    ) {
                        Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Restore JSON")
                    }
                    OutlinedButton(
                        onClick = { confirmReset = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reset_sample_data_button")
                    ) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset Demo")
                    }
                }
            }
        }
    }
}
