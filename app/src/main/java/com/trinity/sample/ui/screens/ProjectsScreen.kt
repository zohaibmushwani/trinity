package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.trinity.sample.R
import com.trinity.sample.data.model.AspectRatioPreset
import com.trinity.sample.data.model.ExportedVideoItem
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.data.repository.FilmstripCache
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.ui.theme.CoralRecord
import com.trinity.sample.ui.theme.CyanAccent
import com.trinity.sample.ui.theme.Obsidian
import com.trinity.sample.ui.theme.StudioDock
import com.trinity.sample.ui.theme.StudioOutline
import com.trinity.sample.ui.theme.StudioSurfaceBright
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.TextMuted
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VioletFx
import com.trinity.sample.ui.viewmodel.StudioUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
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
    var showRatioSheet by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = Obsidian,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Obsidian),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(listOf(CoralRecord, VioletFx))
                                )
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text(
                                text = "Trinity Studio",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = "OpenGL LUT & Multi-Track Editor",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 6.dp,
                bottom = padding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // Sleek CapCut-inspired Hero Creation Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(StudioSurfaceHigh)
                        .border(1.dp, StudioOutline.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
                ) {
                    AsyncImage(
                        model = R.drawable.img_camera_backdrop,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Obsidian.copy(alpha = 0.94f),
                                        Obsidian.copy(alpha = 0.76f),
                                        Color(0xFF1F1233).copy(alpha = 0.45f)
                                    )
                                )
                            )
                    )
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxSize().padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "PRO GPU EDITOR",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 1.4.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = CyanAccent
                            )
                            Text(
                                text = "Create New Project",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            Text(
                                text = "512×512 LUTs, Fill/Fit/Blur BG canvas, speed curves & baked MP4 export.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 2
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { showRatioSheet = true },
                                colors = ButtonDefaults.buttonColors(containerColor = CoralRecord, contentColor = Color.White),
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                                modifier = Modifier.testTag("hero_new_project_button")
                            ) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New Project", fontWeight = FontWeight.SemiBold)
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onImportGallery)
                                    .testTag("hero_import_video_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Icon(Icons.Outlined.VideoLibrary, null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                                    Text("Import", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                }
                            }
                        }
                    }
                }
            }

            // Quick Pro Feature Ribbon
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                ) {
                    val badges = listOf(
                        "Camera Record" to CoralRecord,
                        "GLSL Shaders" to VioletFx,
                        "3D LUT Grade" to CyanAccent,
                        "Speed Curves" to Color(0xFFFFB84D),
                        "Voiceover & Beat" to CoralRecord
                    )
                    badges.forEach { (label, color) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(StudioDock)
                                .border(1.dp, StudioOutline, RoundedCornerShape(999.dp))
                                .clickable {
                                    if (label == "Camera Record") onStartRecord(AspectRatioPreset.PORTRAIT_9_16)
                                    else onImportGallery()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Box(Modifier.size(7.dp).background(color, CircleShape))
                            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }
            }

            // Quick Two-Tile Action Row
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StudioQuickTile(
                        title = "Record Clip",
                        subtitle = "CameraX · Grid",
                        accent = CoralRecord,
                        icon = Icons.Rounded.Videocam,
                        onClick = { showRatioSheet = true },
                        modifier = Modifier.weight(1f).testTag("quick_shoot_tile")
                    )
                    StudioQuickTile(
                        title = "Edit Video",
                        subtitle = "LUTs & FX",
                        accent = CyanAccent,
                        icon = Icons.Outlined.AutoAwesome,
                        onClick = onImportGallery,
                        modifier = Modifier.weight(1f).testTag("quick_import_tile")
                    )
                }
            }

            // Saved Drafts Section
            item {
                SectionHeader(title = "Saved Projects", count = state.drafts.size)
            }
            if (state.drafts.isEmpty()) {
                item {
                    EmptyLibraryCard(
                        icon = Icons.Outlined.FolderOpen,
                        title = "No saved edits yet",
                        subtitle = "Import a video or shoot a clip — every draft auto-saves with thumbnails on your device."
                    )
                }
            } else {
                items(state.drafts, key = { it.id }) { draft ->
                    DraftCard(
                        draft = draft,
                        onOpen = { onOpenDraft(draft) },
                        onDuplicate = { onDuplicateDraft(draft.id) },
                        onDelete = { onDeleteDraft(draft.id) }
                    )
                }
            }

            // Recent Exports Section
            if (state.recentExports.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    SectionHeader(title = "Exported Videos", count = state.recentExports.size)
                }
                items(state.recentExports, key = { it.path }) { exported ->
                    ExportedVideoCard(exported = exported, onDelete = { onDeleteExport(exported.path) })
                }
            }
        }
    }

    if (showRatioSheet) {
        ModalBottomSheet(
            onDismissRequest = { showRatioSheet = false },
            containerColor = StudioDock
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    "Choose Canvas Ratio",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Text(
                    "You can switch between Fill, Fit, and Blur BG anytime inside the editor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AspectRatioPreset.entries.take(4).forEach { preset ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(StudioSurfaceHigh)
                                .border(1.dp, StudioOutline, RoundedCornerShape(14.dp))
                                .clickable {
                                    showRatioSheet = false
                                    onStartRecord(preset)
                                }
                                .padding(vertical = 14.dp)
                        ) {
                            Text(preset.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary, fontWeight = FontWeight.Bold)
                            Text(preset.subtitle.substringBefore(" /"), style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = TextMuted)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun StudioQuickTile(
    title: String,
    subtitle: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StudioDock,
        modifier = modifier
            .border(1.dp, StudioOutline.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.16f))
            ) {
                Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = TextPrimary)
        if (count > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(StudioSurfaceBright)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text("$count", style = MaterialTheme.typography.labelSmall, color = CyanAccent)
            }
        }
    }
}

@Composable
private fun DraftCard(
    draft: ProjectDraft,
    onOpen: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val firstClip = draft.snapshot.clips.firstOrNull()
    var thumb by remember(firstClip?.path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(firstClip?.path, firstClip?.isFreezeFrame, firstClip?.freezeImagePath) {
        thumb = FilmstripCache.getRepresentativeThumbnail(
            path = if (firstClip?.isFreezeFrame == true) firstClip.freezeImagePath else firstClip?.path,
            isImage = firstClip?.isFreezeFrame == true
        )
    }

    val totalMs = draft.snapshot.clips.sumOf { it.effectiveDurationMs }
    val dateLabel = remember(draft.updatedAtMs) {
        SimpleDateFormat("MMM d · HH:mm", Locale.getDefault()).format(Date(draft.updatedAtMs))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudioDock,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioOutline.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .testTag("draft_card_${draft.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioSurfaceBright)
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb!!.asImageBitmap(),
                        contentDescription = draft.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Outlined.Movie, null, tint = TextMuted, modifier = Modifier.size(24.dp))
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        MediaUtils.formatCompactDuration(totalMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = Color.White
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    draft.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val clipCount = draft.snapshot.clips.size
                Text(
                    "$clipCount ${if (clipCount == 1) "clip" else "clips"} · ${draft.snapshot.canvasConfig.aspectRatio.label} · ${draft.snapshot.canvasConfig.scaleMode.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(dateLabel, style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
            IconButton(onClick = onDuplicate) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate draft", tint = TextSecondary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete draft", tint = CoralRecord, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ExportedVideoCard(exported: ExportedVideoItem, onDelete: () -> Unit) {
    var thumb by remember(exported.path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(exported.path) {
        thumb = FilmstripCache.getRepresentativeThumbnail(exported.path)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = StudioDock,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioOutline.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioSurfaceBright)
            ) {
                if (thumb != null) {
                    Image(
                        bitmap = thumb!!.asImageBitmap(),
                        contentDescription = exported.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Outlined.Movie, null, tint = CyanAccent, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(exported.name, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${MediaUtils.formatCompactDuration(exported.durationMs)} · ${MediaUtils.formatFileSize(exported.fileSizeBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete export", tint = TextMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = StudioDock,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StudioOutline.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(18.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioSurfaceHigh)
            ) {
                Icon(icon, null, tint = TextMuted, modifier = Modifier.size(22.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
        }
    }
}
