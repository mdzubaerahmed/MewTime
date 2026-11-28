package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SemesterWithCourses
import com.example.ui.components.ConfirmDangerDialog
import com.example.ui.components.MewBackHeader
import com.example.ui.components.MewColorChip
import com.example.ui.components.MewGhostButton
import com.example.ui.components.MewItemRow
import com.example.ui.components.MewPanelCard
import com.example.ui.components.MewPrimaryButton
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.ExamBadgeAmber
import com.example.ui.theme.LocalMewPalette
import com.example.util.openExternalUrl
import com.example.util.printSemesterPlanPdf

@Composable
fun SemesterPlanScreen(
    profileName: String,
    semesters: List<SemesterWithCourses>,
    onBack: () -> Unit,
    onAddSemesterClick: () -> Unit,
    onAddCourseClick: (semesterId: String) -> Unit,
    onDeleteSemester: (semesterId: String) -> Unit,
    onDeleteCourse: (semesterId: String, courseId: String) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = LocalMewPalette.current
    var semesterToDelete by remember { mutableStateOf<SemesterWithCourses?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        MewBackHeader(title = stringResource(R.string.tile_semester_title), onBack = onBack)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MewPrimaryButton(
                text = "+ Semester",
                onClick = onAddSemesterClick,
                modifier = Modifier.testTag("add_semester_button"),
            )
            MewGhostButton(
                text = "🖨️ Export PDF",
                onClick = { printSemesterPlanPdf(context, profileName, semesters) },
                modifier = Modifier.testTag("export_pdf_button"),
            )
        }

        if (semesters.isEmpty()) {
            MewPanelCard {
                Text(
                    text = "No semesters yet. Add one to start your plan.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.muted,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        } else {
            semesters.forEach { swc ->
                MewPanelCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = swc.semester.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            modifier = Modifier.weight(1f),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            MewGhostButton(
                                text = "+ Course",
                                onClick = { onAddCourseClick(swc.semester.id) },
                            )
                            IconButton(
                                onClick = { semesterToDelete = swc },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_delete_item),
                                    tint = DangerCoral,
                                )
                            }
                        }
                    }

                    if (swc.courses.isEmpty()) {
                        Text(
                            text = "No courses yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.muted,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                        swc.courses.forEach { course ->
                            MewItemRow(
                                title = course.name,
                                onDelete = { onDeleteCourse(swc.semester.id, course.id) },
                                extraContent = {
                                    if (course.examDate.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        MewColorChip(
                                            text = "Exam: ${course.examDate}",
                                            backgroundColor = ExamBadgeAmber,
                                        )
                                    }
                                    if (course.syllabus.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = course.syllabus,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.muted,
                                        )
                                    }
                                    if (course.link.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "🔗 Reference",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = palette.accent2,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable {
                                                    if (!openExternalUrl(context, course.link)) {
                                                        onToast("Cannot open reference link")
                                                    }
                                                }
                                                .padding(vertical = 2.dp),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    if (semesterToDelete != null) {
        ConfirmDangerDialog(
            title = "Delete Semester",
            body = "Delete \"${semesterToDelete?.semester?.name}\" and all of its courses?",
            confirmLabel = "Delete",
            onDismiss = { semesterToDelete = null },
            onConfirm = {
                semesterToDelete?.let { onDeleteSemester(it.semester.id) }
            },
        )
    }
}
