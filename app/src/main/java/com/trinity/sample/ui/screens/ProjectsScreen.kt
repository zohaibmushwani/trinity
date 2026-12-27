package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.ExportedVideoItem
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.data.repository.FilmstripCache
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.ui.components.BigButton
import com.trinity.sample.ui.components.BrandMark
import com.trinity.sample.ui.components.StudioIcons
import com.trinity.sample.ui.theme.DangerRed
import com.trinity.sample.ui.theme.LaneBlueOnDark
import com.trinity.sample.ui.theme.LanePlumOnDark
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.StudioBackground
import com.trinity.sample.ui.theme.StudioStage
import com.trinity.sample.ui.theme.StudioSurfaceBright
import com.trinity.sample.ui.theme.StudioSurfaceHigh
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
        item(key = "start") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BrandMark(Modifier.size(26.dp))
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            }
            Spacer(Modifier.height(20.dp))
            NewVideoCard(state.isImporting, onImportGallery)
            Spacer(Modifier.height(8.dp))
            BigButton(
                stringResource(R.string.home_record), { onStartRecord(AspectRatioPreset.PORTRAIT_9_16) },
                Modifier.fillMaxWidth().testTag("quick_shoot_tile"), Icons.Outlined.Videocam, StudioSurfaceHigh, TextPrimary
            )
            if (state.drafts.isEmpty() && state.recentExports.isEmpty()) {
                Text(
                    stringResource(R.string.home_empty), style = MaterialTheme.typography.bodyLarge, color = TextSecondary,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 40.dp)
                )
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
                val name = video.shownName()
                LibraryRow(
                    title = name,
                    detail = stringResource(
                        R.string.video_detail,
                        MediaUtils.formatCompactDuration(video.durationMs),
                        MediaUtils.formatFileSize(video.fileSizeBytes)
                    ),
                    picturePath = video.path,
                    isImage = false,
                    onClick = null,
                    onDuplicate = null,
                    onDelete = { deleting = name to { onDeleteExport(video.path) } }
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

/** Videos saved by the first versions were named after the time in milliseconds. */
@Composable
private fun ExportedVideoItem.shownName(): String =
    if (name.matches(Regex("trinity_\\d+"))) stringResource(R.string.video_unnamed) else name

/** The main action. The bars are the three lanes that the user is about to fill. */
@Composable
private fun NewVideoCard(isBusy: Boolean, onClick: () -> Unit) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(StudioStage)
            .clickable(enabled = !isBusy, role = Role.Button, onClick = onClick).testTag("hero_new_project_button")
    ) {
        Canvas(Modifier.fillMaxWidth().height(116.dp).scale(if (isRtl) -1f else 1f, 1f)) {
            val lane = 26.dp.toPx()
            val gap = 7.dp.toPx()
            val round = CornerRadius(7.dp.toPx())
            fun bar(row: Int, from: Float, to: Float, color: Color) = drawRoundRect(
                color, Offset(size.width * from, gap * 2 + row * (lane + gap)), Size(size.width * (to - from), lane), round
            )
            bar(0, -0.05f, 0.34f, LaneBlueOnDark); bar(0, 0.355f, 0.72f, LaneBlueOnDark); bar(0, 0.735f, 1.05f, LaneBlueOnDark)
            bar(1, 0.12f, 0.5f, LanePlumOnDark); bar(1, 0.66f, 0.92f, LanePlumOnDark)
            bar(2, -0.05f, 0.84f, SoundAmber)
            val x = size.width * 0.58f
            drawLine(Color.White, Offset(x, gap), Offset(x, size.height), 2.dp.toPx())
            drawCircle(Color.White, 6.dp.toPx(), Offset(x, gap))
        }
        Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.home_new_video), style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text(stringResource(R.string.home_title), style = MaterialTheme.typography.bodyMedium, color = StudioSurfaceBright)
            }
            Spacer(Modifier.width(16.dp))
            Box(Modifier.size(56.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                if (isBusy) CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                else Icon(Icons.Rounded.Add, null, tint = TextPrimary, modifier = Modifier.size(32.dp))
            }
        }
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
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .clickable(enabled = onClick != null) { onClick?.invoke() }.padding(vertical = 4.dp)
    ) {
        Box(
            Modifier.size(width = 64.dp, height = 80.dp).clip(RoundedCornerShape(12.dp)).background(StudioSurfaceBright),
            contentAlignment = Alignment.Center
        ) {
            picture?.let {
                Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } ?: Icon(StudioIcons.Clip, null, tint = TextMuted)
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
