package com.example.ui.components

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.UserProfile
import com.example.ui.theme.ChipDarkText
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.DayChipColors
import com.example.ui.theme.LocalMewPalette
import com.example.util.DAYS_OF_WEEK
import com.example.util.dayOfWeekOf
import com.example.util.formatTime12h
import com.example.util.parseDateTriple
import com.example.util.saveAttachmentLocally
import com.example.util.todayDateKey
import com.example.util.todayYearMonthDay
import java.util.Locale

sealed interface ActiveSheet {
    data object AddRoutine : ActiveSheet
    data object AddLesson : ActiveSheet
    data object AddSemester : ActiveSheet
    data class AddCourse(val semesterId: String) : ActiveSheet
    data class AddEvent(val defaultDate: String) : ActiveSheet
    data object EditProfile : ActiveSheet
    data object Settings : ActiveSheet
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MewModalSheetHost(
    activeSheet: ActiveSheet?,
    profile: UserProfile,
    onDismiss: () -> Unit,
    onAddRoutine: (subject: String, day: Long, start: String, end: String) -> Unit,
    onAddLesson: (date: String, subject: String, topic: String, notes: String, links: List<String>, names: List<String>, paths: List<String>) -> Unit,
    onAddSemester: (name: String) -> Unit,
    onAddCourse: (semesterId: String, name: String, examDate: String, syllabus: String, link: String) -> Unit,
    onAddEvent: (date: String, title: String) -> Unit,
    onSaveProfile: (name: String, birth: String, institute: String, session: String, dept: String) -> Unit,
    onSaveSettings: (remindMinutes: Long, soundEnabled: Boolean) -> Unit,
    onToast: (String) -> Unit,
) {
    if (activeSheet == null) return
    val palette = LocalMewPalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.panel,
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (activeSheet) {
                ActiveSheet.AddRoutine -> AddRoutineSheetContent(
                    onDismiss = onDismiss,
                    onSave = { s, d, st, en ->
                        onAddRoutine(s, d, st, en)
                        onDismiss()
                    },
                )
                ActiveSheet.AddLesson -> AddLessonSheetContent(
                    onDismiss = onDismiss,
                    onToast = onToast,
                    onSave = { dt, sub, top, notes, links, names, paths ->
                        onAddLesson(dt, sub, top, notes, links, names, paths)
                        onDismiss()
                    },
                )
                ActiveSheet.AddSemester -> AddSemesterSheetContent(
                    onDismiss = onDismiss,
                    onSave = { name ->
                        onAddSemester(name)
                        onDismiss()
                    },
                )
                is ActiveSheet.AddCourse -> AddCourseSheetContent(
                    onDismiss = onDismiss,
                    onSave = { name, exam, syl, link ->
                        onAddCourse(activeSheet.semesterId, name, exam, syl, link)
                        onDismiss()
                    },
                )
                is ActiveSheet.AddEvent -> AddEventSheetContent(
                    defaultDate = activeSheet.defaultDate,
                    onDismiss = onDismiss,
                    onSave = { dt, title ->
                        onAddEvent(dt, title)
                        onDismiss()
                    },
                )
                ActiveSheet.EditProfile -> EditProfileSheetContent(
                    profile = profile,
                    onDismiss = onDismiss,
                    onSave = { n, b, i, s, d ->
                        onSaveProfile(n, b, i, s, d)
                        onDismiss()
                    },
                )
                ActiveSheet.Settings -> SettingsSheetContent(
                    profile = profile,
                    onDismiss = onDismiss,
                    onSave = { rem, snd ->
                        onSaveSettings(rem, snd)
                        onDismiss()
                    },
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SheetActionsRow(
    onCancel: () -> Unit,
    onSave: () -> Unit,
    saveEnabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MewGhostButton(
            text = "Cancel",
            onClick = onCancel,
            modifier = Modifier.testTag("sheet_cancel_button"),
        )
        Spacer(modifier = Modifier.padding(horizontal = 6.dp))
        MewPrimaryButton(
            text = "Save",
            onClick = onSave,
            enabled = saveEnabled,
            modifier = Modifier.testTag("sheet_save_button"),
        )
    }
}

@Composable
private fun AddRoutineSheetContent(
    onDismiss: () -> Unit,
    onSave: (String, Long, String, String) -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalMewPalette.current
    var subject by remember { mutableStateOf("") }
    var selectedDay by remember { mutableLongStateOf(dayOfWeekOf(todayDateKey()).toLong()) }
    var startTime by remember { mutableStateOf("09:00") }
    var endTime by remember { mutableStateOf("10:00") }

    Text("Add Class", style = MaterialTheme.typography.headlineSmall)

    MewTextField(
        value = subject,
        onValueChange = { subject = it },
        label = "Subject",
        placeholder = "e.g. Nuclear Physics II",
        modifier = Modifier.testTag("routine_subject_input"),
    )

    Text("Day", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DAYS_OF_WEEK.forEachIndexed { idx, dayName ->
            val selected = selectedDay == idx.toLong()
            FilterChip(
                selected = selected,
                onClick = { selectedDay = idx.toLong() },
                label = { Text(dayName.take(3)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = DayChipColors[idx],
                    selectedLabelColor = ChipDarkText,
                    containerColor = palette.card,
                    labelColor = Color.White,
                ),
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TimePickerField(
            label = "Start time",
            time24 = startTime,
            onPick = { startTime = it },
            modifier = Modifier.weight(1f),
        )
        TimePickerField(
            label = "End time",
            time24 = endTime,
            onPick = { endTime = it },
            modifier = Modifier.weight(1f),
        )
    }

    SheetActionsRow(
        onCancel = onDismiss,
        onSave = { onSave(subject.trim(), selectedDay, startTime, endTime) },
        saveEnabled = subject.isNotBlank(),
    )
}

@Composable
private fun AddLessonSheetContent(
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
    onSave: (String, String, String, String, List<String>, List<String>, List<String>) -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalMewPalette.current
    var date by remember { mutableStateOf(todayDateKey()) }
    var subject by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var linksRaw by remember { mutableStateOf("") }
    val attachedNames = remember { mutableStateListOf<String>() }
    val attachedPaths = remember { mutableStateListOf<String>() }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5)
    ) { uris: List<Uri> ->
        uris.forEach { uri ->
            val saved = saveAttachmentLocally(context, uri, "photo")
            if (saved == null) {
                onToast("A selected photo was over 3 MB or unreadable")
            } else if (attachedNames.size < 10) {
                attachedNames.add(saved.first)
                attachedPaths.add(saved.second)
            }
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        uris.forEach { uri ->
            val saved = saveAttachmentLocally(context, uri, "doc")
            if (saved == null) {
                onToast("A selected file was over 3 MB or unreadable")
            } else if (attachedNames.size < 10) {
                attachedNames.add(saved.first)
                attachedPaths.add(saved.second)
            }
        }
    }

    Text("Log a Lesson", style = MaterialTheme.typography.headlineSmall)

    DatePickerField(
        label = "Date",
        dateKey = date,
        onPick = { date = it },
    )
    MewTextField(
        value = subject,
        onValueChange = { subject = it },
        label = "Subject",
        placeholder = "e.g. Organic Chemistry",
        modifier = Modifier.testTag("lesson_subject_input"),
    )
    MewTextField(
        value = topic,
        onValueChange = { topic = it },
        label = "Topic taught",
        placeholder = "e.g. Stereochemistry",
        modifier = Modifier.testTag("lesson_topic_input"),
    )
    MewTextField(
        value = notes,
        onValueChange = { notes = it },
        label = "Notes / summary",
        singleLine = false,
        minLines = 3,
    )
    MewTextField(
        value = linksRaw,
        onValueChange = { linksRaw = it },
        label = "Video links (comma separated)",
        placeholder = "https://...",
    )

    Text("Photos or PDFs (max 3 MB each)", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MewGhostButton(
            text = "Pick Photos",
            onClick = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
        )
        MewGhostButton(
            text = "Pick PDF",
            onClick = {
                pdfPicker.launch(arrayOf("application/pdf"))
            },
        )
    }

    if (attachedNames.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            attachedNames.forEachIndexed { idx, name ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.card)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = if (attachedPaths[idx].endsWith(".pdf", true)) {
                                Icons.Rounded.AttachFile
                            } else {
                                Icons.Rounded.PhotoLibrary
                            },
                            contentDescription = null,
                            tint = palette.accent2,
                        )
                        Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                    }
                    IconButton(
                        onClick = {
                            attachedNames.removeAt(idx)
                            attachedPaths.removeAt(idx)
                        }
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove attachment", tint = DangerCoral)
                    }
                }
            }
        }
    }

    SheetActionsRow(
        onCancel = onDismiss,
        onSave = {
            val links = linksRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            onSave(date, subject.trim(), topic.trim(), notes, links, attachedNames.toList(), attachedPaths.toList())
        },
        saveEnabled = subject.isNotBlank() && topic.isNotBlank(),
    )
}

@Composable
private fun AddSemesterSheetContent(
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    Text("New Semester", style = MaterialTheme.typography.headlineSmall)
    MewTextField(
        value = name,
        onValueChange = { name = it },
        label = "Semester name",
        placeholder = "e.g. Fall 2026",
        modifier = Modifier.testTag("semester_name_input"),
    )
    SheetActionsRow(
        onCancel = onDismiss,
        onSave = { onSave(name.trim()) },
        saveEnabled = name.isNotBlank(),
    )
}

@Composable
private fun AddCourseSheetContent(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var examDate by remember { mutableStateOf("") }
    var syllabus by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }

    Text("Add Course", style = MaterialTheme.typography.headlineSmall)
    MewTextField(
        value = name,
        onValueChange = { name = it },
        label = "Course name",
        placeholder = "e.g. Quantum Mechanics",
        modifier = Modifier.testTag("course_name_input"),
    )
    DatePickerField(
        label = "Exam date (optional)",
        dateKey = examDate,
        allowClear = true,
        onPick = { examDate = it },
    )
    MewTextField(
        value = syllabus,
        onValueChange = { syllabus = it },
        label = "Syllabus / topics",
        singleLine = false,
        minLines = 3,
    )
    MewTextField(
        value = link,
        onValueChange = { link = it },
        label = "Reference link (optional)",
        placeholder = "https://...",
    )
    SheetActionsRow(
        onCancel = onDismiss,
        onSave = { onSave(name.trim(), examDate.trim(), syllabus, link.trim()) },
        saveEnabled = name.isNotBlank(),
    )
}

@Composable
private fun AddEventSheetContent(
    defaultDate: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var date by remember { mutableStateOf(defaultDate.ifBlank { todayDateKey() }) }
    var title by remember { mutableStateOf("") }

    Text("Personal Event", style = MaterialTheme.typography.headlineSmall)
    DatePickerField(
        label = "Date",
        dateKey = date,
        onPick = { date = it },
    )
    MewTextField(
        value = title,
        onValueChange = { title = it },
        label = "Title",
        placeholder = "e.g. Dentist",
        modifier = Modifier.testTag("event_title_input"),
    )
    SheetActionsRow(
        onCancel = onDismiss,
        onSave = { onSave(date, title.trim()) },
        saveEnabled = title.isNotBlank(),
    )
}

@Composable
private fun EditProfileSheetContent(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit,
) {
    var name by remember(profile.name) { mutableStateOf(profile.name) }
    var birth by remember(profile.birth) { mutableStateOf(profile.birth) }
    var institute by remember(profile.institute) { mutableStateOf(profile.institute) }
    var session by remember(profile.session) { mutableStateOf(profile.session) }
    var dept by remember(profile.dept) { mutableStateOf(profile.dept) }

    Text("Profile", style = MaterialTheme.typography.headlineSmall)
    MewTextField(value = name, onValueChange = { name = it }, label = "Name")
    DatePickerField(
        label = "Birth date",
        dateKey = birth,
        allowClear = true,
        onPick = { birth = it },
    )
    MewTextField(value = institute, onValueChange = { institute = it }, label = "Institute")
    MewTextField(value = session, onValueChange = { session = it }, label = "Session")
    MewTextField(value = dept, onValueChange = { dept = it }, label = "Department / Group")

    SheetActionsRow(
        onCancel = onDismiss,
        onSave = { onSave(name.trim(), birth.trim(), institute, session, dept) },
        saveEnabled = name.isNotBlank(),
    )
}

@Composable
private fun SettingsSheetContent(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (Long, Boolean) -> Unit,
) {
    val palette = LocalMewPalette.current
    var remindMinutes by remember(profile.remindMinutes) { mutableLongStateOf(profile.remindMinutes) }
    var soundEnabled by remember(profile.soundEnabled) { mutableStateOf(profile.soundEnabled) }
    val options = listOf(5L to "5 min", 10L to "10 min", 15L to "15 min", 30L to "30 min", 60L to "1 hour")

    Text("Reminder Settings", style = MaterialTheme.typography.headlineSmall)

    Text("Remind me before class", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (mins, label) ->
            FilterChip(
                selected = remindMinutes == mins,
                onClick = { remindMinutes = mins },
                label = { Text(label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.accent,
                    selectedLabelColor = Color.White,
                    containerColor = palette.card,
                    labelColor = palette.muted,
                ),
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.card)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Text("Meow sound", style = MaterialTheme.typography.titleMedium)
            Text("Playful purr & chirp on pokes and alerts", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
        }
        Switch(
            checked = soundEnabled,
            onCheckedChange = { soundEnabled = it },
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = palette.accent),
        )
    }

    SheetActionsRow(
        onCancel = onDismiss,
        onSave = { onSave(remindMinutes, soundEnabled) },
    )
}

@Composable
fun DatePickerField(
    label: String,
    dateKey: String,
    allowClear: Boolean = false,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val (initYear, initMonth, initDay) = parseDateTriple(dateKey) ?: todayYearMonthDay()

    Box(modifier = modifier.fillMaxWidth()) {
        MewTextField(
            value = dateKey,
            onValueChange = {},
            label = label,
            placeholder = "YYYY-MM-DD",
            readOnly = true,
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (allowClear && dateKey.isNotEmpty()) {
                        IconButton(onClick = { onPick("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear date", tint = DangerCoral)
                        }
                    }
                    IconButton(onClick = {
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                onPick(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d))
                            },
                            initYear,
                            initMonth - 1,
                            initDay,
                        ).show()
                    }) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = "Pick date", tint = LocalMewPalette.current.accent2)
                    }
                }
            },
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = 24.dp, end = if (allowClear && dateKey.isNotEmpty()) 96.dp else 48.dp)
                .clickable {
                    DatePickerDialog(
                        context,
                        { _, y, m, d ->
                            onPick(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d))
                        },
                        initYear,
                        initMonth - 1,
                        initDay,
                    ).show()
                }
        )
    }
}

@Composable
fun TimePickerField(
    label: String,
    time24: String,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val parts = time24.split(":")
    val initH = parts.getOrNull(0)?.toIntOrNull() ?: 9
    val initM = parts.getOrNull(1)?.toIntOrNull() ?: 0

    Box(modifier = modifier) {
        MewTextField(
            value = formatTime12h(time24),
            onValueChange = {},
            label = label,
            readOnly = true,
            trailingIcon = {
                IconButton(onClick = {
                    TimePickerDialog(
                        context,
                        { _, h, m ->
                            onPick(String.format(Locale.US, "%02d:%02d", h, m))
                        },
                        initH,
                        initM,
                        false,
                    ).show()
                }) {
                    Icon(Icons.Rounded.Schedule, contentDescription = "Pick time", tint = LocalMewPalette.current.accent2)
                }
            },
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = 24.dp)
                .clickable {
                    TimePickerDialog(
                        context,
                        { _, h, m ->
                            onPick(String.format(Locale.US, "%02d:%02d", h, m))
                        },
                        initH,
                        initM,
                        false,
                    ).show()
                }
        )
    }
}

@Composable
fun ConfirmDangerDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val palette = LocalMewPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.panel,
        titleContentColor = Color.White,
        textContentColor = palette.muted,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = {
                onConfirm()
                onDismiss()
            }) {
                Text(confirmLabel, color = DangerCoral)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color.White)
            }
        },
    )
}
