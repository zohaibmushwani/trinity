package com.trinity.sample.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoFilter
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import com.trinity.sample.R
import com.trinity.sample.data.model.CountdownOption
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.FlashOption
import com.trinity.sample.data.model.RecordSpeed
import com.trinity.sample.data.model.VideoResolutionPreset
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.ui.components.BigButton
import com.trinity.sample.ui.components.GlassButton
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.RecordRed
import com.trinity.sample.ui.theme.Smoke
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.StudioBackground
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.viewmodel.StudioUiState

interface RecordActions {
    fun back()
    fun music()
    fun flip()
    fun flash()
    fun timer()
    fun filters()
    fun mic()
    fun settings()
    fun speed(speed: RecordSpeed)
    fun import()
    fun deleteLast()
    fun edit()
    fun shutter()
}

/** Everything over the camera picture. While recording only the stop button and the time stay. */
@Composable
fun RecordControls(
    state: StudioUiState, isRecording: Boolean, isCountingDown: Boolean, activeRecordingMs: Long, canRecord: Boolean, actions: RecordActions
) {
    val isIdle = !isRecording && !isCountingDown
    Box(Modifier.fillMaxSize()) {
        if (canRecord) {
            Box(Modifier.fillMaxWidth().height(140.dp).background(Brush.verticalGradient(listOf(StudioBackground.copy(alpha = 0.7f), Color.Transparent))))
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(240.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, StudioBackground.copy(alpha = 0.85f))))
            )
        }
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CameraButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back), "record_back_button", actions::back)
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        WhenIdle(isIdle && canRecord) { SoundPill(state.selectedMusic?.title, actions::music) }
                    }
                    if (canRecord) Text(
                        MediaUtils.formatCompactDuration(state.totalDurationMs + activeRecordingMs) + " / " +
                            MediaUtils.formatCompactDuration(state.exportProfile.maxRecordDurationMs),
                        style = MaterialTheme.typography.labelLarge.copy(textDirection = TextDirection.Ltr), color = Color.White, maxLines = 1,
                        modifier = Modifier.background(if (isRecording) RecordRed else Smoke, CircleShape).padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
            if (canRecord) {
                WhenIdle(isIdle, Modifier.align(Alignment.CenterEnd)) { Rail(state, actions) }
            }
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (canRecord) {
                    WhenIdle(isIdle) { Speeds(state.recordSpeed, actions::speed) }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (isIdle && state.clips.isEmpty() && canRecord) {
                            CameraButton(Icons.Rounded.VideoLibrary, stringResource(R.string.cd_import_video), "import_video_button", actions::import)
                        } else if (isIdle && state.clips.isNotEmpty()) {
                            CameraButton(Icons.AutoMirrored.Rounded.Backspace, stringResource(R.string.cd_delete_segment), "delete_last_clip_button", actions::deleteLast)
                        }
                    }
                    if (canRecord) Shutter(state, isRecording, activeRecordingMs, actions::shutter)
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        if (isIdle && state.clips.isNotEmpty()) {
                            BigButton(stringResource(R.string.label_edit), actions::edit, Modifier.testTag("open_editor_button"), height = 52.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WhenIdle(isIdle: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    AnimatedVisibility(isIdle, modifier, enter = fadeIn(), exit = fadeOut()) { content() }

@Composable
private fun CameraButton(icon: ImageVector, label: String, tag: String, onClick: () -> Unit) =
    GlassButton(icon, label, onClick, Modifier.testTag(tag), fill = Smoke, side = 52.dp)

@Composable
private fun SoundPill(title: String?, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 48.dp).clip(CircleShape).background(Smoke).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp).testTag("music_pill_button"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Icons.Rounded.MusicNote, null, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(
            title ?: stringResource(R.string.sound_add_music), style = MaterialTheme.typography.labelLarge, color = Color.White,
            maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun Rail(state: StudioUiState, actions: RecordActions) {
    // It scrolls on a short phone or with large text, clear of the controls above and below.
    Column(
        Modifier.padding(top = 80.dp, bottom = 172.dp, end = 4.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val hasFlash = state.flashOption != FlashOption.OFF
        val hasTimer = state.countdownOption != CountdownOption.OFF
        RailTool(Icons.Rounded.Cameraswitch, stringResource(R.string.label_flip), "flip_camera_button", onClick = actions::flip)
        RailTool(if (hasFlash) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff, stringResource(R.string.label_light), "flash_button", hasFlash, actions::flash)
        RailTool(
            Icons.Rounded.Timer, if (hasTimer) stringResource(R.string.seconds_short, state.countdownOption.seconds) else stringResource(R.string.cd_timer),
            "timer_button", hasTimer, actions::timer
        )
        RailTool(Icons.Rounded.PhotoFilter, stringResource(R.string.label_filters), "filters_button", state.selectedFilterId != "original", actions::filters)
        RailTool(
            if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic, stringResource(if (state.isMuted) R.string.label_muted else R.string.label_mic),
            "mute_button", state.isMuted, actions::mic
        )
        RailTool(Icons.Rounded.Tune, stringResource(R.string.label_config), "config_button", onClick = actions::settings)
    }
}

@Composable
private fun RailTool(icon: ImageVector, label: String, tag: String, active: Boolean = false, onClick: () -> Unit) {
    Column(
        Modifier.widthIn(min = 60.dp).clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 3.dp).testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(40.dp).background(if (active) Color.White else Smoke, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (active) Ink else Color.White, modifier = Modifier.size(22.dp))
        }
        Text(
            label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1,
            modifier = Modifier.padding(top = 2.dp).background(Smoke, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp)
        )
    }
}

@Composable
private fun Speeds(selected: RecordSpeed, onSelect: (RecordSpeed) -> Unit) {
    Row(Modifier.clip(CircleShape).background(Smoke).horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp)) {
        RecordSpeed.entries.forEach { speed ->
            val isOn = speed == selected
            Box(
                Modifier.height(48.dp).widthIn(min = 52.dp).selectable(isOn, role = Role.RadioButton) { onSelect(speed) }.testTag("speed_${speed.label}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    speed.label.replace(".0", ""), style = MaterialTheme.typography.labelMedium, color = if (isOn) Ink else Color.White, maxLines = 1,
                    textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 52.dp).background(if (isOn) Color.White else Color.Transparent, CircleShape).padding(horizontal = 6.dp, vertical = 9.dp)
                )
            }
        }
    }
}

/** The ring fills as the clips add up to the longest video. The gaps are where one clip ends. */
@Composable
private fun Shutter(state: StudioUiState, isRecording: Boolean, activeRecordingMs: Long, onClick: () -> Unit) {
    val side by animateDpAsState(if (isRecording) 34.dp else 68.dp, label = "shutter")
    val corner by animateDpAsState(if (isRecording) 10.dp else 34.dp, label = "corner")
    val label = stringResource(if (isRecording) R.string.record_stop else R.string.record_start)
    val longest = state.exportProfile.maxRecordDurationMs.coerceAtLeast(1000L).toFloat()
    Box(
        Modifier.size(96.dp).press(onClick = onClick).drawBehind {
            val line = 6.dp.toPx()
            val box = Size(size.width - line, size.height - line)
            drawCircle(Color.White, size.width / 2 - line / 2, style = Stroke(line), alpha = if (state.clips.isEmpty() && !isRecording) 1f else 0.35f)
            var from = -90f
            fun part(ms: Long, color: Color) {
                val turn = (ms / longest * 360f).coerceAtMost(270f - from)
                if (turn > 0f) drawArc(color, from, (turn - 3f).coerceAtLeast(1f), false, Offset(line / 2, line / 2), box, style = Stroke(line))
                from += turn
            }
            state.clips.forEach { part(it.effectiveDurationMs, SoundAmber) }
            if (activeRecordingMs > 0) part(activeRecordingMs, RecordRed)
        }.semantics { contentDescription = label }.testTag("record_shutter_button"),
        contentAlignment = Alignment.Center
    ) { Box(Modifier.size(side).background(RecordRed, RoundedCornerShape(corner))) }
}

@Composable
fun BoxScope.Countdown(seconds: Int) {
    Box(Modifier.align(Alignment.Center).size(160.dp).background(Smoke, CircleShape), contentAlignment = Alignment.Center) {
        Text("$seconds", style = MaterialTheme.typography.displayLarge.copy(fontSize = MaterialTheme.typography.displayLarge.fontSize * 2), color = Color.White)
    }
}

/** Shown in place of the camera picture until the phone allows the camera, or when it has none. */
@Composable
fun BoxScope.CameraNeeded(isMissing: Boolean, onAllow: () -> Unit, onImport: () -> Unit) {
    Column(
        Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 32.dp, vertical = 96.dp).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(88.dp).background(RecordRed, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Videocam, null, tint = Color.White, modifier = Modifier.size(44.dp))
        }
        Text(
            stringResource(if (isMissing) R.string.label_camera_unavailable else R.string.label_camera_permission_title),
            style = MaterialTheme.typography.headlineMedium, color = Color.White, textAlign = TextAlign.Center
        )
        Text(
            stringResource(if (isMissing) R.string.label_camera_unavailable_body else R.string.label_camera_permission_body),
            style = MaterialTheme.typography.bodyLarge, color = TextSecondary, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        if (!isMissing) BigButton(stringResource(R.string.action_grant_camera), onAllow, Modifier.fillMaxWidth().testTag("grant_camera_button"))
        BigButton(
            stringResource(R.string.action_import_library), onImport, Modifier.fillMaxWidth().testTag("import_video_card_button"),
            Icons.Rounded.VideoLibrary, if (isMissing) Fill.Sun else Fill.Clear
        )
    }
}

@Composable
fun RecordSettings(
    state: StudioUiState, onGrid: () -> Unit, onZoom: (Float) -> Unit, onExposure: (Float) -> Unit, onProfile: ((ExportProfile) -> ExportProfile) -> Unit
) {
    val profile = state.exportProfile
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SheetTitle(stringResource(R.string.label_config_title))
        StudioLabeledSlider(
            stringResource(R.string.label_zoom), state.zoomFraction, 0f..1f, stringResource(R.string.percent, (state.zoomFraction * 100).toInt()), SoundAmber, onValueChange = onZoom
        )
        StudioLabeledSlider(
            stringResource(R.string.label_exposure), state.exposureFraction, 0f..1f, signed((state.exposureFraction - 0.5f) * 200), SoundAmber, 0.5f, onExposure
        )
        Row(
            Modifier.fillMaxWidth().toggleable(state.showGridGuide, role = Role.Switch, onValueChange = { onGrid() }).heightIn(min = 52.dp).padding(horizontal = 20.dp).testTag("grid_button"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.label_grid), style = MaterialTheme.typography.bodyLarge, color = TextPrimary, modifier = Modifier.weight(1f))
            Switch(state.showGridGuide, null)
        }
        Choices(stringResource(R.string.label_duration)) {
            listOf(15, 30, 60).forEach { s ->
                SelectablePill(stringResource(R.string.seconds_short, s), profile.maxRecordDurationMs == s * 1000L) { onProfile { it.copy(maxRecordDurationMs = s * 1000L) } }
            }
        }
        Choices(stringResource(R.string.label_export_settings)) {
            VideoResolutionPreset.entries.forEach { preset ->
                SelectablePill(preset.label, profile.resolution == preset) { onProfile { it.copy(resolution = preset) } }
            }
        }
    }
}

@Composable
fun SheetTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, color = TextPrimary, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
}

@Composable
private fun Choices(label: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}
