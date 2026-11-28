package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.data.LessonLog
import com.example.ui.components.MewBackHeader
import com.example.ui.components.MewPanelCard
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.LocalMewPalette
import com.example.util.openExternalUrl
import com.example.util.openLocalAttachment
import com.example.util.resolveAttachmentFile
import java.io.File

@Composable
fun DailyLogScreen(
    lessons: List<LessonLog>,
    onBack: () -> Unit,
    onDeleteLesson: (String) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = LocalMewPalette.current
    var previewPhotoFile by remember { mutableStateOf<File?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        MewBackHeader(title = stringResource(R.string.tile_lessons_title), onBack = onBack)

        if (lessons.isEmpty()) {
            MewPanelCard {
                Text(
                    text = "Nothing logged yet. Tap + to add today's lesson.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.muted,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        } else {
            lessons.forEach { lesson ->
                MewPanelCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = lesson.subject,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onDeleteLesson(lesson.id) },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_delete_item),
                                tint = DangerCoral,
                            )
                        }
                    }

                    Text(
                        text = "${lesson.date} · ${lesson.topic}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                    )

                    if (lesson.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = lesson.notes,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                        )
                    }

                    if (lesson.links.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        lesson.links.forEach { url ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        if (!openExternalUrl(context, url)) {
                                            onToast("Cannot open link")
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = palette.accent2,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "Video explanation",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.accent2,
                                )
                            }
                        }
                    }

                    if (lesson.attachmentPaths.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            lesson.attachmentPaths.forEachIndexed { idx, relPath ->
                                val name = lesson.attachmentNames.getOrElse(idx) { "Attachment" }
                                val file = resolveAttachmentFile(context, relPath)
                                val isPdf = relPath.endsWith(".pdf", ignoreCase = true) ||
                                    name.endsWith(".pdf", ignoreCase = true)

                                if (!isPdf && file.exists()) {
                                    AsyncImage(
                                        model = file,
                                        contentDescription = name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(112.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable { previewPhotoFile = file },
                                    )
                                } else {
                                    Surface(
                                        onClick = {
                                            if (!openLocalAttachment(context, relPath)) {
                                                onToast("File unavailable on this device")
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = palette.card,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AttachFile,
                                                contentDescription = null,
                                                tint = palette.accent2,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Text(
                                                text = name,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = palette.accent2,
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
    }

    if (previewPhotoFile != null) {
        Dialog(onDismissRequest = { previewPhotoFile = null }) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(palette.panel)
                    .padding(10.dp),
            ) {
                AsyncImage(
                    model = previewPhotoFile,
                    contentDescription = "Lesson photo preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { previewPhotoFile = null },
                )
            }
        }
    }
}
