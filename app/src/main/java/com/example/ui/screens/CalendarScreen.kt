package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.MewTimeData
import com.example.ui.components.MewBackHeader
import com.example.ui.components.MewCircleIconButton
import com.example.ui.components.MewColorChip
import com.example.ui.components.MewGhostButton
import com.example.ui.components.MewItemRow
import com.example.ui.components.MewPanelCard
import com.example.ui.components.MewPrimaryButton
import com.example.ui.components.MewSectionLabel
import com.example.ui.components.MewSegmentedControl
import com.example.ui.theme.DayChipColors
import com.example.ui.theme.ExamBadgeAmber
import com.example.ui.theme.LocalMewPalette
import com.example.util.MewYearMonth
import com.example.util.copyTextToClipboard
import com.example.util.dayOfWeekOf
import com.example.util.formatFullDate
import com.example.util.formatMonthYear
import com.example.util.formatTime12h
import com.example.util.openExternalUrl
import com.example.util.resolveAttachmentFile
import com.example.util.sharePlainText
import com.example.util.todayDateKey
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(
    data: MewTimeData,
    calendarMonth: MewYearMonth,
    selectedDate: String,
    shareMode: Boolean,
    onBack: () -> Unit,
    onShiftMonth: (Long) -> Unit,
    onSelectDate: (String) -> Unit,
    onSetShareMode: (Boolean) -> Unit,
    onAddEventClick: () -> Unit,
    onDeleteEvent: (String) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = LocalMewPalette.current
    val todayKey = todayDateKey()

    val markedDates = buildSet {
        data.events.forEach { add(it.date) }
        data.lessons.forEach { add(it.date) }
        data.semesters.forEach { swc ->
            swc.courses.forEach { if (it.examDate.isNotBlank()) add(it.examDate) }
        }
    }

    val firstDayOfWeek = calendarMonth.firstDayOfWeekIndex() // Sunday = 0
    val daysInMonth = calendarMonth.lengthOfMonth()

    val dow = dayOfWeekOf(selectedDate)
    val dayClasses = data.routines.filter { it.dayOfWeek == dow.toLong() }
    val dayLessons = data.lessons.filter { it.date == selectedDate }
    val dayExams = data.semesters.flatMap { swc ->
        swc.courses.filter { it.examDate == selectedDate }.map { it.name }
    }
    val dayEvents = if (shareMode) emptyList() else data.events.filter { it.date == selectedDate }
    val dayPhotos = dayLessons.flatMap { lesson ->
        lesson.attachmentPaths.mapIndexedNotNull { idx, relPath ->
            if (!relPath.endsWith(".pdf", ignoreCase = true)) {
                val file = resolveAttachmentFile(context, relPath)
                if (file.exists()) {
                    lesson.attachmentNames.getOrElse(idx) { "Photo" } to file
                } else null
            } else null
        }
    }

    val summaryText = buildList {
        add("MewTime summary — ${formatFullDate(selectedDate)}")
        dayClasses.forEach { add("Class: ${it.subject} (${formatTime12h(it.startTime)} – ${formatTime12h(it.endTime)})") }
        dayLessons.forEach { add("Lesson: ${it.subject} — ${it.topic}") }
        dayExams.forEach { add("Exam: $it") }
        dayEvents.forEach { add("Event: ${it.title}") }
    }.joinToString("\n")

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        MewBackHeader(title = stringResource(R.string.tile_calendar_title), onBack = onBack)

        // Monthly Calendar Card
        MewPanelCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MewCircleIconButton(
                    onClick = { onShiftMonth(-1) },
                    contentDescription = stringResource(R.string.cd_prev_month),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = null, tint = Color.White)
                }
                Text(
                    text = formatMonthYear(calendarMonth),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                )
                MewCircleIconButton(
                    onClick = { onShiftMonth(1) },
                    contentDescription = stringResource(R.string.cd_next_month),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = Color.White)
                }
            }

            // Day of week header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf("S", "M", "T", "W", "T", "F", "S").forEach { d ->
                    Text(
                        text = d,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Calendar Grid Rows
            val totalCells = firstDayOfWeek + daysInMonth
            val rows = (totalCells + 6) / 7
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in 0 until rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        for (col in 0 until 7) {
                            val cellIdx = row * 7 + col
                            val dayNum = cellIdx - firstDayOfWeek + 1
                            if (dayNum < 1 || dayNum > daysInMonth) {
                                Spacer(modifier = Modifier.weight(1f))
                            } else {
                                val dateKey = String.format(
                                    Locale.US,
                                    "%04d-%02d-%02d",
                                    calendarMonth.year,
                                    calendarMonth.monthValue,
                                    dayNum,
                                )
                                val isSelected = dateKey == selectedDate
                                val isToday = dateKey == todayKey
                                val hasMark = dateKey in markedDates

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .then(
                                            if (isSelected) {
                                                Modifier
                                                    .shadow(8.dp, RoundedCornerShape(14.dp), ambientColor = palette.glow)
                                                    .border(2.dp, palette.accent, RoundedCornerShape(14.dp))
                                            } else Modifier
                                        )
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isSelected) palette.card2 else palette.card)
                                        .clickable { onSelectDate(dateKey) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = dayNum.toString(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isToday || isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = if (isToday) palette.accent2 else Color.White,
                                    )
                                    if (hasMark) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 5.dp)
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(palette.accent2),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Day Summary Card
        MewPanelCard {
            Text(
                text = formatFullDate(selectedDate),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
            )

            Spacer(modifier = Modifier.height(12.dp))
            MewSegmentedControl(
                options = listOf("private" to "🔒 Private", "share" to "🌐 Share"),
                selectedKey = if (shareMode) "share" else "private",
                onSelect = { onSetShareMode(it == "share") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("calendar_share_toggle"),
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (shareMode) {
                    "Share mode shows only academic items. Personal events and private notes are hidden."
                } else {
                    "Private mode shows everything, visible only to you."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
            )

            if (dayPhotos.isNotEmpty()) {
                MewSectionLabel(text = "Photos")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    dayPhotos.forEach { (name, file) ->
                        AsyncImage(
                            model = file,
                            contentDescription = name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(110.dp)
                                .clip(RoundedCornerShape(18.dp)),
                        )
                    }
                }
            }

            MewSectionLabel(text = "Classes")
            if (dayClasses.isEmpty()) {
                Text("No classes this day.", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
            } else {
                dayClasses.forEach { c ->
                    MewItemRow(
                        leading = {
                            MewColorChip(
                                text = formatTime12h(c.startTime),
                                backgroundColor = DayChipColors[dow],
                            )
                        },
                        title = c.subject,
                        subtitle = "until ${formatTime12h(c.endTime)}",
                    )
                }
            }

            MewSectionLabel(text = "Lessons")
            if (dayLessons.isEmpty()) {
                Text("No lessons logged.", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
            } else {
                dayLessons.forEach { lesson ->
                    MewItemRow(
                        title = lesson.subject,
                        subtitle = lesson.topic,
                        extraContent = {
                            if (!shareMode && lesson.notes.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = lesson.notes,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.muted,
                                )
                            }
                            if (lesson.links.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    lesson.links.forEach { url ->
                                        Text(
                                            text = "▶ Video",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = palette.accent2,
                                            modifier = Modifier.clickable {
                                                if (!openExternalUrl(context, url)) {
                                                    onToast("Cannot open video link")
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        },
                    )
                }
            }

            if (dayExams.isNotEmpty()) {
                MewSectionLabel(text = "Exams")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    dayExams.forEach { examName ->
                        MewColorChip(text = examName, backgroundColor = ExamBadgeAmber)
                    }
                }
            }

            if (!shareMode) {
                MewSectionLabel(text = "Personal")
                if (dayEvents.isEmpty()) {
                    Text("No personal events.", style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                } else {
                    dayEvents.forEach { ev ->
                        MewItemRow(
                            title = ev.title,
                            onDelete = { onDeleteEvent(ev.id) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MewPrimaryButton(
                    text = "✨ Copy Summary",
                    onClick = {
                        if (copyTextToClipboard(context, "MewTime Summary", summaryText)) {
                            onToast("Summary copied ✨")
                        } else {
                            onToast("Copy failed")
                        }
                    },
                    modifier = Modifier.testTag("copy_summary_button"),
                )
                MewGhostButton(
                    text = "Share Text",
                    onClick = { sharePlainText(context, "MewTime Summary", summaryText) },
                )
                if (!shareMode) {
                    MewGhostButton(
                        text = "+ Personal Event",
                        onClick = onAddEventClick,
                        modifier = Modifier.testTag("add_personal_event_button"),
                    )
                }
            }
        }
    }
}
