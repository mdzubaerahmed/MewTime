package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.MewTimeData
import com.example.data.RoutineItem
import com.example.ui.components.MewColorChip
import com.example.ui.components.MewItemRow
import com.example.ui.components.MewPanelCard
import com.example.ui.components.MewSectionLabel
import com.example.ui.components.MewSegmentedControl
import com.example.ui.theme.DayChipColors
import com.example.ui.theme.LocalMewPalette
import com.example.ui.theme.MewMode
import com.example.util.DAYS_OF_WEEK
import com.example.util.dayOfWeekOf
import com.example.util.formatTime12h
import com.example.util.todayDateKey
import com.example.util.tomorrowDateKey

@Composable
fun HomeScreen(
    data: MewTimeData,
    onModeSelect: (MewMode) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenSemester: () -> Unit,
    onOpenLessons: () -> Unit,
    onShareToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMewPalette.current
    val currentMode = MewMode.fromKey(data.profile.mewMode)
    val todayDow = dayOfWeekOf(todayDateKey()).toLong()
    val tomorrowDow = dayOfWeekOf(tomorrowDateKey()).toLong()

    val modeOptions = listOf(
        MewMode.FOCUS.key to "● Focus",
        MewMode.NIGHT.key to "🌙 Night",
        MewMode.SUNRISE.key to "🌅 Sunrise",
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Mew Mode Pill
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = palette.panel,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("mew_mode_bar"),
        ) {
            Row(
                modifier = Modifier.padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.mew_mode_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                )
                MewSegmentedControl(
                    options = modeOptions,
                    selectedKey = currentMode.key,
                    onSelect = { key -> onModeSelect(MewMode.fromKey(key)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Weekly Class Routine Card
        MewPanelCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.weekly_routine_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = onOpenCalendar,
                    modifier = Modifier.testTag("view_calendar_link"),
                ) {
                    Text(
                        text = "${stringResource(R.string.view_monthly_calendar)} →",
                        color = palette.accent2,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            if (data.routines.isEmpty()) {
                Text(
                    text = "${stringResource(R.string.empty_routine)} 🐾",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.muted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp),
                )
            } else {
                Spacer(modifier = Modifier.height(4.dp))
                data.routines.forEach { routine ->
                    val dowIdx = routine.dayOfWeek.toInt().coerceIn(0, 6)
                    MewItemRow(
                        leading = {
                            MewColorChip(
                                text = DAYS_OF_WEEK[dowIdx].take(3),
                                backgroundColor = DayChipColors[dowIdx],
                            )
                        },
                        title = routine.subject,
                        subtitle = "${formatTime12h(routine.startTime)} – ${formatTime12h(routine.endTime)} · alert ${data.profile.remindMinutes} min before",
                        onDelete = { onDeleteRoutine(routine.id) },
                    )
                }
            }
        }

        // Today & Tomorrow Preview Card
        MewPanelCard {
            DayClassesBlock(
                label = "Today",
                dayIndex = todayDow.toInt(),
                classes = data.routines.filter { it.dayOfWeek == todayDow },
            )
            Spacer(modifier = Modifier.height(6.dp))
            DayClassesBlock(
                label = "Tomorrow",
                dayIndex = tomorrowDow.toInt(),
                classes = data.routines.filter { it.dayOfWeek == tomorrowDow },
            )
        }

        // 2x2 Feature Tiles
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MewTileButton(
                    emoji = "📅",
                    title = stringResource(R.string.tile_calendar_title),
                    subtitle = stringResource(R.string.tile_calendar_desc),
                    bobDelayMs = 0,
                    onClick = onOpenCalendar,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tile_calendar"),
                )
                MewTileButton(
                    emoji = "🎓",
                    title = stringResource(R.string.tile_semester_title),
                    subtitle = stringResource(R.string.tile_semester_desc),
                    bobDelayMs = 350,
                    onClick = onOpenSemester,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tile_semester"),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MewTileButton(
                    emoji = "📚",
                    title = stringResource(R.string.tile_lessons_title),
                    subtitle = stringResource(R.string.tile_lessons_desc),
                    bobDelayMs = 700,
                    onClick = onOpenLessons,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tile_lessons"),
                )
                MewTileButton(
                    emoji = "✨",
                    title = stringResource(R.string.tile_share_title),
                    subtitle = stringResource(R.string.tile_share_desc),
                    bobDelayMs = 1050,
                    onClick = onShareToday,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tile_share_today"),
                )
            }
        }
    }
}

@Composable
private fun DayClassesBlock(
    label: String,
    dayIndex: Int,
    classes: List<RoutineItem>,
) {
    val palette = LocalMewPalette.current
    val safeDow = dayIndex.coerceIn(0, 6)
    MewSectionLabel(text = "$label · ${DAYS_OF_WEEK[safeDow]}")
    if (classes.isEmpty()) {
        Text(
            text = "No classes ${label.lowercase()} 🎉",
            style = MaterialTheme.typography.bodyMedium,
            color = palette.muted,
            modifier = Modifier.padding(vertical = 8.dp),
        )
    } else {
        classes.forEach { c ->
            MewItemRow(
                leading = {
                    MewColorChip(
                        text = formatTime12h(c.startTime),
                        backgroundColor = DayChipColors[safeDow],
                    )
                },
                title = c.subject,
                subtitle = "until ${formatTime12h(c.endTime)}",
            )
        }
    }
}

@Composable
private fun MewTileButton(
    emoji: String,
    title: String,
    subtitle: String,
    bobDelayMs: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalMewPalette.current
    val transition = rememberInfiniteTransition(label = "tile_bob_$bobDelayMs")
    val bobY by transition.animateFloat(
        initialValue = 0f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, delayMillis = bobDelayMs, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bobY",
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(26.dp),
        color = palette.panel,
        modifier = modifier
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(26.dp),
                ambientColor = palette.glow,
                spotColor = Color.Black.copy(alpha = 0.4f),
            ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
        ) {
            Text(
                text = emoji,
                fontSize = 36.sp,
                modifier = Modifier.offset(y = bobY.dp),
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
