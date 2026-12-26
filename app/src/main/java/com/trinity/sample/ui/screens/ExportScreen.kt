package com.trinity.sample.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinity.sample.R
import com.trinity.sample.data.model.ExportUiState
import com.trinity.sample.data.model.VideoResolutionPreset
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.ui.theme.AmberAudio
import com.trinity.sample.ui.theme.CoralRecord
import com.trinity.sample.ui.theme.CyanAccent
import com.trinity.sample.ui.theme.Obsidian
import com.trinity.sample.ui.theme.StudioDock
import com.trinity.sample.ui.theme.StudioOutline
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.SuccessGreen
import com.trinity.sample.ui.theme.TextMuted
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VioletFx
import com.trinity.sample.ui.viewmodel.StudioViewModel
import java.io.File

@Composable
fun ExportScreen(
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    onNewProject: () -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val profile = state.exportProfile
    val estBytes = profile.estimateFileSizeBytes(state.totalDurationMs)

    BackHandler {
        if (state.exportState is ExportUiState.Exporting) viewModel.cancelExport()
        onBack()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Obsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (state.exportState is ExportUiState.Exporting) viewModel.cancelExport()
                    onBack()
                },
                modifier = Modifier.testTag("export_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), tint = TextPrimary)
            }
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.title_export), style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Project Summary Card
            Surface(
                color = StudioDock,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, StudioOutline, RoundedCornerShape(20.dp))
            ) {
                Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(CoralRecord.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Movie, null, tint = CoralRecord, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(state.projectTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "${state.clips.size} clips · ${MediaUtils.formatTimeMs(state.totalDurationMs)} · Est. ${MediaUtils.formatFileSize(estBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanAccent
                        )
                        Text(
                            text = "${state.canvasConfig.aspectRatio.label} (${state.canvasConfig.scaleMode.label}) · ${state.appliedEffects.size} FX · ${state.textOverlays.size + state.captions.size} Text",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }
            }

            when (val exportState = state.exportState) {
                is ExportUiState.Idle -> {
                    // Prominent Baked Shader MP4 toggle card
                    Surface(
                        color = StudioDock,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().border(
                            1.dp,
                            if (profile.bakeShaders) CyanAccent.copy(alpha = 0.7f) else StudioOutline,
                            RoundedCornerShape(20.dp)
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(
                                    if (profile.bakeShaders) CyanAccent.copy(alpha = 0.18f) else StudioSurfaceHigh
                                )
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = if (profile.bakeShaders) CyanAccent else TextMuted, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (profile.bakeShaders) "Baked Shader MP4 (H.264)" else "Fast Lossless Remux",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (profile.bakeShaders) "Bakes LUTs, FX shaders, Fill/Fit/Blur BG & keyframes via OpenGL ES."
                                    else "Copies original video tracks rapidly with zero shader re-encoding.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            Switch(
                                checked = profile.bakeShaders,
                                onCheckedChange = { enabled -> viewModel.updateExportProfile { it.copy(bakeShaders = enabled) } },
                                colors = SwitchDefaults.colors(checkedTrackColor = CyanAccent, checkedThumbColor = Color.Black),
                                modifier = Modifier.testTag("export_bake_shaders_switch")
                            )
                        }
                    }

                    // Encoding Settings Card
                    Surface(
                        color = StudioDock,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth().border(1.dp, StudioOutline, RoundedCornerShape(20.dp))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(stringResource(R.string.label_export_settings), style = MaterialTheme.typography.titleSmall, color = TextPrimary)

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(stringResource(R.string.label_resolution), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    VideoResolutionPreset.entries.forEach { preset ->
                                        val selected = profile.resolution == preset
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (selected) CoralRecord.copy(alpha = 0.18f) else StudioSurfaceHigh)
                                                .border(1.dp, if (selected) CoralRecord else StudioOutline, RoundedCornerShape(12.dp))
                                                .clickable { viewModel.updateExportProfile { it.copy(resolution = preset) } }
                                                .padding(vertical = 10.dp)
                                                .testTag("export_res_${preset.label}")
                                        ) {
                                            Text(preset.label, style = MaterialTheme.typography.labelLarge, color = if (selected) CoralRecord else TextPrimary)
                                        }
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(stringResource(R.string.label_framerate), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(25, 30, 60).forEach { fps ->
                                        SelectablePill("$fps fps", profile.frameRate == fps, CyanAccent) {
                                            viewModel.updateExportProfile { it.copy(frameRate = fps) }
                                        }
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${stringResource(R.string.label_bitrate)} · ${profile.videoBitRateKbps / 1000f} Mbps", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(2000, 4500, 6500, 8500).forEach { kbps ->
                                        SelectablePill("${kbps / 1000f}M", profile.videoBitRateKbps == kbps, VioletFx) {
                                            viewModel.updateExportProfile { it.copy(videoBitRateKbps = kbps) }
                                        }
                                    }
                                }
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.label_save_gallery), style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                Switch(
                                    checked = profile.saveCopyToGallery,
                                    onCheckedChange = { c -> viewModel.updateExportProfile { it.copy(saveCopyToGallery = c) } },
                                    colors = SwitchDefaults.colors(checkedTrackColor = CyanAccent, checkedThumbColor = Color.Black)
                                )
                            }
                        }
                    }

                    if (state.selectedMusic != null) {
                        Surface(
                            color = AmberAudio.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().border(1.dp, AmberAudio.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        ) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Rounded.Info, null, tint = AmberAudio, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Visual shaders, LUTs, and canvas scaling are baked directly into the MP4. Mixed BGM tracks remain preview-only in this release.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { viewModel.startExport() },
                        colors = ButtonDefaults.buttonColors(containerColor = CoralRecord, contentColor = Color.White),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("start_export_button")
                    ) {
                        Text(
                            text = if (profile.bakeShaders) "Bake & Export MP4" else "Fast Export MP4",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                is ExportUiState.Exporting -> {
                    Surface(color = StudioDock, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().border(1.dp, StudioOutline, RoundedCornerShape(24.dp))) {
                        Column(modifier = Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(progress = { exportState.progress }, color = CyanAccent, trackColor = StudioSurfaceHigh, strokeWidth = 6.dp, modifier = Modifier.size(84.dp))
                            Spacer(Modifier.height(16.dp))
                            Text("${(exportState.progress * 100).toInt()}%", style = MaterialTheme.typography.displayMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(exportState.statusMessage, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Spacer(Modifier.height(16.dp))
                            LinearProgressIndicator(
                                progress = { exportState.progress },
                                color = CoralRecord,
                                trackColor = StudioSurfaceHigh,
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                            )
                            Spacer(Modifier.height(20.dp))
                            OutlinedButton(onClick = { viewModel.cancelExport() }, modifier = Modifier.testTag("cancel_export_button")) {
                                Text(stringResource(R.string.action_cancel_export), color = TextPrimary)
                            }
                        }
                    }
                }

                is ExportUiState.Success -> {
                    Surface(color = StudioDock, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().border(1.dp, SuccessGreen.copy(alpha = 0.5f), RoundedCornerShape(24.dp))) {
                        Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(56.dp).clip(CircleShape).background(SuccessGreen.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = SuccessGreen, modifier = Modifier.size(34.dp))
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(stringResource(R.string.label_export_complete), style = MaterialTheme.typography.titleLarge, color = TextPrimary, fontWeight = FontWeight.Bold)
                            if (exportState.bakedShaders) {
                                Spacer(Modifier.height(4.dp))
                                Text("OpenGL ES LUT & FX Baked", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = CyanAccent)
                            }
                            Spacer(Modifier.height(14.dp))

                            val outFile = File(exportState.outputPath)
                            if (outFile.exists()) {
                                Box(Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(16.dp)).background(Color.Black)) {
                                    AndroidView(
                                        factory = { ctx ->
                                            VideoView(ctx).apply {
                                                setOnPreparedListener { mp -> mp.isLooping = true; start() }
                                                setVideoURI(Uri.fromFile(outFile))
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stringResource(R.string.label_file_size), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                Text(MediaUtils.formatFileSize(exportState.fileSizeBytes), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Duration", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                Text(MediaUtils.formatTimeMs(exportState.durationMs), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                            }
                            if (exportState.savedToGallery) {
                                Spacer(Modifier.height(6.dp))
                                Text("Saved to Movies/Trinity in Gallery", style = MaterialTheme.typography.labelSmall, color = SuccessGreen)
                            }
                            exportState.warnings.forEach { warn ->
                                Spacer(Modifier.height(4.dp))
                                Text("Note: $warn", style = MaterialTheme.typography.labelSmall, color = AmberAudio)
                            }

                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        runCatching {
                                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(exportState.outputPath))
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "video/mp4"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(shareIntent, "Share Video"))
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyanAccent, contentColor = Color.Black),
                                    modifier = Modifier.weight(1f).testTag("share_video_button")
                                ) {
                                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { viewModel.resetProject(); onNewProject() },
                                    modifier = Modifier.weight(1f).testTag("new_project_button")
                                ) {
                                    Icon(Icons.Rounded.Videocam, null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("New", color = TextPrimary)
                                }
                            }
                        }
                    }
                }

                is ExportUiState.Error -> {
                    Surface(color = StudioDock, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth().border(1.dp, CoralRecord.copy(alpha = 0.5f), RoundedCornerShape(24.dp))) {
                        Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.ErrorOutline, null, tint = CoralRecord, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(stringResource(R.string.label_export_failed), style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            Spacer(Modifier.height(6.dp))
                            Text(exportState.message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = { viewModel.resetExportState() },
                                colors = ButtonDefaults.buttonColors(containerColor = CoralRecord),
                                modifier = Modifier.testTag("retry_export_button")
                            ) {
                                Text("Try Again")
                            }
                        }
                    }
                }
            }
        }
    }
}
