package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.data.repository.FilmstripCache
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.ui.theme.DangerRed
import com.trinity.sample.ui.theme.StudioBackground
import com.trinity.sample.ui.theme.StudioSurfaceBright
import com.trinity.sample.ui.theme.TextMuted
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.viewmodel.StudioUiState

@Composable
fun ProjectsScreen(
    state: StudioUiState,
    onStartRecord: (AspectRatioPreset) -> Unit,
    onImportGallery: () -> Unit,
    onOpenDraft: (ProjectDraft) -> Unit,
    onDuplicateDraft: (String) -> Unit,
    onDeleteDraft: (String) -> Unit,
    onDeleteExport: (String) -> Unit
) {
    // Deleting a project or a saved video cannot be undone, so it asks first.
    var deleting by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize().background(StudioBackground).safeDrawingPadding()
    ) {
        item {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(
                stringResource(R.string.home_title), style = MaterialTheme.typography.headlineMedium, color = TextPrimary,
                modifier = Modifier.padding(top = 20.dp, bottom = 20.dp)
            )
            Button(
                onClick = onImportGallery,
                enabled = !state.isImporting,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp).testTag("hero_new_project_button")
            ) {
                if (state.isImporting) {
                    CircularProgressIndicator()
                } else {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.home_new_video), style = MaterialTheme.typography.titleLarge)
                }
            }
            TextButton(
                onClick = { onStartRecord(AspectRatioPreset.PORTRAIT_9_16) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).heightIn(min = 48.dp).testTag("quick_shoot_tile")
            ) {
                Icon(Icons.Outlined.Videocam, null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.home_record), style = MaterialTheme.typography.labelLarge)
            }
        }
        if (state.drafts.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.home_projects)) }
            items(state.drafts, key = { "project_${it.id}" }) { draft ->
                val first = draft.snapshot.clips.firstOrNull()
                LibraryRow(
                    title = draft.title,
                    detail = stringResource(
                        R.string.project_detail,
                        MediaUtils.formatCompactDuration(draft.snapshot.totalDurationMs),
                        DateUtils.getRelativeTimeSpanString(
                            draft.updatedAtMs, System.currentTimeMillis(), DateUtils.DAY_IN_MILLIS
                        ).toString().replaceFirstChar { it.lowercase() }
                    ),
                    picturePath = if (first?.isFreezeFrame == true) first.freezeImagePath else first?.path,
                    isImage = first?.isFreezeFrame == true,
                    onClick = { onOpenDraft(draft) },
                    onDuplicate = { onDuplicateDraft(draft.id) },
                    onDelete = { deleting = draft.title to { onDeleteDraft(draft.id) } },
                    modifier = Modifier.testTag("draft_card_${draft.id}")
                )
            }
        }
        if (state.recentExports.isNotEmpty()) {
            item { SectionTitle(stringResource(R.string.home_saved_videos)) }
            items(state.recentExports, key = { "video_${it.path}" }) { video ->
                LibraryRow(
                    title = video.name,
                    detail = stringResource(
                        R.string.video_detail,
                        MediaUtils.formatCompactDuration(video.durationMs),
                        MediaUtils.formatFileSize(video.fileSizeBytes)
                    ),
                    picturePath = video.path,
                    isImage = false,
                    onClick = null,
                    onDuplicate = null,
                    onDelete = { deleting = video.name to { onDeleteExport(video.path) } }
                )
            }
        }
    }

    deleting?.let { (name, delete) ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.delete_question, name)) },
            text = { Text(stringResource(R.string.delete_warning)) },
            confirmButton = {
                TextButton(onClick = {
                    delete()
                    deleting = null
                }) { Text(stringResource(R.string.tool_delete), color = DangerRed) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
}

@Composable
private fun LibraryRow(
    title: String,
    detail: String,
    picturePath: String?,
    isImage: Boolean,
    onClick: (() -> Unit)?,
    onDuplicate: (() -> Unit)?,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var picture by remember(picturePath) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(picturePath, isImage) {
        picture = FilmstripCache.getRepresentativeThumbnail(path = picturePath, isImage = isImage)
    }
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
            .clickable(enabled = onClick != null) { onClick?.invoke() }.padding(vertical = 4.dp)
    ) {
        Box(
            Modifier.size(width = 48.dp, height = 72.dp).clip(RoundedCornerShape(8.dp)).background(StudioSurfaceBright),
            contentAlignment = Alignment.Center
        ) {
            picture?.let {
                Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } ?: Icon(Icons.Outlined.Movie, null, tint = TextMuted)
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Rounded.MoreVert, stringResource(R.string.cd_more_for, title), tint = TextSecondary)
            }
            DropdownMenu(menuOpen, { menuOpen = false }, modifier = Modifier.background(Color.White)) {
                if (onDuplicate != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.tool_duplicate)) },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                        onClick = {
                            menuOpen = false
                            onDuplicate()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.tool_delete), color = DangerRed) },
                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = DangerRed) },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    }
                )
            }
        }
    }
}
