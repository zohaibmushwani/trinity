package com.trinity.sample.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.trinity.sample.R
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.TextStylePreset
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.domain.engine.InterpolationEngine
import com.trinity.sample.ui.components.BigButton
import com.trinity.sample.ui.components.labelRes
import com.trinity.sample.ui.theme.DangerRed
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.SoundAmberText
import com.trinity.sample.ui.theme.StudioOutline
import com.trinity.sample.ui.theme.StudioStage
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.TextMuted
import com.trinity.sample.ui.theme.TextPlum
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.VideoBlue

@Composable
fun TextAndCaptionsPanel(
    onAddText: (String, TextStylePreset, String) -> Unit,
    onAddCaption: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    var captionMode by remember { mutableStateOf(false) }
    var style by remember { mutableStateOf(TextStylePreset.PILL) }
    var colorHex by remember { mutableStateOf("#FFFFFF") }
    var listening by remember { mutableStateOf(false) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    DisposableEffect(Unit) {
        onDispose { runCatching { recognizer?.destroy() } }
    }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            onShowMessage(context.getString(R.string.message_microphone_unavailable))
            return@rememberLauncherForActivityResult
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onShowMessage(context.getString(R.string.message_dictation_unavailable))
            return@rememberLauncherForActivityResult
        }
        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { listening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { listening = false }
            override fun onError(error: Int) {
                listening = false
                onShowMessage(context.getString(R.string.message_dictation_stopped))
            }
            override fun onResults(results: Bundle?) {
                listening = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!text.isNullOrBlank()) {
                    onAddCaption(text)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        recognizer = sr
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        }
        runCatching { sr.startListening(intent) }.onFailure {
            listening = false
            onShowMessage(context.getString(R.string.message_dictation_unavailable))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SelectablePill(stringResource(R.string.text_title), !captionMode, TextPlum) { captionMode = false }
            SelectablePill(stringResource(R.string.text_caption), captionMode, TextPlum) { captionMode = true }
            Spacer(Modifier.weight(1f))
            if (captionMode) {
                SelectablePill(
                    label = if (listening) stringResource(R.string.text_listening) else stringResource(R.string.text_dictate),
                    selected = listening,
                    accent = VideoBlue
                ) {
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(if (captionMode) stringResource(R.string.text_caption_hint) else stringResource(R.string.text_title_hint), fontSize = 13.sp, color = TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = TextPlum,
                    unfocusedBorderColor = StudioOutline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.weight(1f).testTag("overlay_text_input")
            )
            Button(
                onClick = {
                    if (captionMode) onAddCaption(input) else onAddText(input, style, colorHex)
                    input = ""
                },
                colors = ButtonDefaults.buttonColors(containerColor = TextPlum, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                enabled = input.isNotBlank(),
                modifier = Modifier.heightIn(min = 56.dp).testTag("add_text_or_caption_button")
            ) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.add), fontWeight = FontWeight.Bold)
            }
        }

        if (!captionMode) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.horizontalScroll(rememberScrollState())) {
                TextStylePreset.entries.forEach { preset -> StyleSample(preset, style == preset) { style = preset } }
                Spacer(Modifier.width(4.dp))
                listOf("#FFFFFF", "#FFB84D", "#FF3B5C", "#23BDB1", "#A78BFA").forEach { hex ->
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { colorHex = hex }
                            .padding(8.dp)
                            .border(if (colorHex == hex) 3.dp else 1.dp, if (colorHex == hex) TextPrimary else StudioOutline, CircleShape)
                            .padding(4.dp)
                            .background(parseHexColor(hex), CircleShape)
                    )
                }
            }
        }
    }
}

/** The name of a title style, written in that style. */
@Composable
private fun StyleSample(preset: TextStylePreset, selected: Boolean, onClick: () -> Unit) {
    val base = MaterialTheme.typography.titleSmall
    Box(
        Modifier.heightIn(min = 56.dp).clip(RoundedCornerShape(14.dp)).background(StudioStage)
            .border(3.dp, if (selected) VideoBlue else Color.Transparent, RoundedCornerShape(14.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        val label = stringResource(preset.labelRes)
        when (preset) {
            TextStylePreset.PILL -> Text(
                label, style = base, color = TextPrimary,
                modifier = Modifier.background(Color.White, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 3.dp)
            )
            TextStylePreset.OUTLINE -> Box {
                val line = with(LocalDensity.current) { 3.dp.toPx() }
                Text(label, style = base.copy(drawStyle = Stroke(width = line, join = StrokeJoin.Round)), color = Color.White)
                Text(label, style = base, color = TextPrimary, modifier = Modifier.clearAndSetSemantics { })
            }
            TextStylePreset.NEON -> Text(label, style = base.copy(shadow = Shadow(Color(0xFFFF6BE6), blurRadius = 18f)), color = Color(0xFFFFD9F8))
            TextStylePreset.SUBTITLE -> Text(label, style = base.copy(shadow = Shadow(Color.Black, Offset(0f, 2f), 6f)), color = Color.White)
        }
    }
}

@Composable
fun StickersAndPipPanel(onAddSticker: (String, String) -> Unit, onImportPip: (android.net.Uri) -> Unit) {
    val pipPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onImportPip(uri)
    }
    val palette = listOf(
        "🔥" to "Fire",
        "✨" to "Sparkle",
        "🎬" to "Cinema",
        "⚡" to "Flash",
        "🎵" to "Beat",
        "💯" to "100",
        "❤️" to "Love",
        "🚀" to "Launch",
        "🌟" to "Star",
        "😎" to "Cool"
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        BigButton(
            stringResource(R.string.add_picture_or_video),
            { pipPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
            Modifier.fillMaxWidth().testTag("action_add_pip"), Icons.Outlined.AddPhotoAlternate
        )
        palette.chunked(5).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (glyph, label) ->
                    Box(
                        Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(14.dp)).background(StudioSurfaceHigh)
                            .clickable(role = Role.Button) { onAddSticker(glyph, label) }.semantics { contentDescription = label },
                        contentAlignment = Alignment.Center
                    ) { Text(glyph, fontSize = 28.sp, modifier = Modifier.clearAndSetSemantics { }) }
                }
            }
        }
    }
}

/** Size and look of a picture or video that lies over the main video. */
@Composable
fun OverlayLookPanel(item: PipOverlayItem, onUpdate: ((PipOverlayItem) -> PipOverlayItem) -> Unit) {
    @Composable
    fun percent(value: Float) = stringResource(R.string.percent, (value * 100).toInt())
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        StudioLabeledSlider(stringResource(R.string.look_size), item.scale, 0.1f..1f, percent(item.scale), VideoBlue) { v -> onUpdate { it.copy(scale = v) } }
        StudioLabeledSlider(stringResource(R.string.look_opacity), item.opacity, 0.1f..1f, percent(item.opacity), VideoBlue) { v -> onUpdate { it.copy(opacity = v) } }
        StudioLabeledSlider(stringResource(R.string.look_corners), item.cornerRadiusDp / 48f, 0f..1f, percent(item.cornerRadiusDp / 48f), VideoBlue) { v -> onUpdate { it.copy(cornerRadiusDp = v * 48f) } }
        if (item.isVideo) {
            StudioLabeledSlider(stringResource(R.string.volume), item.volume, 0f..1f, percent(item.volume), VideoBlue) { v -> onUpdate { it.copy(volume = v) } }
        }
    }
}

@Composable
fun KeyframesPanel(
    clip: MediaClip?,
    localTimeOffsetMs: Long,
    onAddOrUpdateKeyframe: (Float, Float, Float, Float, Float) -> Unit,
    onRemoveKeyframe: (String) -> Unit
) {
    if (clip == null) return
    val current = InterpolationEngine.evaluateKeyframes(clip.keyframes, localTimeOffsetMs)
    var scale by remember(clip.id, localTimeOffsetMs / 150) { mutableFloatStateOf(current.scale) }
    var offsetX by remember(clip.id, localTimeOffsetMs / 150) { mutableFloatStateOf(current.offsetX) }
    var offsetY by remember(clip.id, localTimeOffsetMs / 150) { mutableFloatStateOf(current.offsetY) }
    var rotation by remember(clip.id, localTimeOffsetMs / 150) { mutableFloatStateOf(current.rotationDeg) }
    var opacity by remember(clip.id, localTimeOffsetMs / 150) { mutableFloatStateOf(current.opacity) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)
        ) {
            Text(stringResource(R.string.animate_hint), style = MaterialTheme.typography.labelMedium, color = TextPrimary, modifier = Modifier.weight(1f))
            SelectablePill(stringResource(R.string.animate_pin), true, VideoBlue) {
                onAddOrUpdateKeyframe(scale, offsetX, offsetY, rotation, opacity)
            }
        }
        StudioLabeledSlider(stringResource(R.string.look_size), scale, 0.5f..2.4f, stringResource(R.string.percent, (scale * 100).toInt()), VideoBlue, neutral = 1f) { scale = it }
        StudioLabeledSlider(stringResource(R.string.animate_sideways), offsetX, -0.45f..0.45f, signed(offsetX * 100, "%"), VideoBlue) { offsetX = it }
        StudioLabeledSlider(stringResource(R.string.animate_up_down), offsetY, -0.45f..0.45f, signed(offsetY * 100, "%"), VideoBlue) { offsetY = it }
        StudioLabeledSlider(stringResource(R.string.animate_turn), rotation, -180f..180f, "${rotation.toInt()}°", VideoBlue) { rotation = it }
        StudioLabeledSlider(stringResource(R.string.look_opacity), opacity, 0f..1f, "${(opacity * 100).toInt()}%", VideoBlue) { opacity = it }

        if (clip.keyframes.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
                clip.keyframes.forEach { kf ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioSurfaceHigh)
                            .border(1.dp, SoundAmberText.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(start = 12.dp)
                    ) {
                        Text(MediaUtils.formatTimeMs(kf.timeOffsetMs), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        IconButton(onClick = { onRemoveKeyframe(kf.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.tool_delete), tint = DangerRed)
                        }
                    }
                }
            }
        }
    }
}

/** Adding sound, and how loud everything is. */
@Composable
fun SoundPanel(
    originalVolume: Float,
    musicVolume: Float,
    isRecordingVoice: Boolean,
    hasMusic: Boolean,
    hasBeats: Boolean,
    onOpenMusicPicker: () -> Unit,
    onStartVoice: () -> Unit,
    onStopVoice: () -> Unit,
    onOriginalVolumeChange: (Float) -> Unit,
    onMusicVolumeChange: (Float) -> Unit,
    onMarkBeat: () -> Unit,
    onFindBeats: () -> Unit,
    onClearBeats: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onStartVoice() else onShowMessage(context.getString(R.string.message_microphone_unavailable))
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            BigButton(
                stringResource(R.string.sound_add_music), onOpenMusicPicker, Modifier.weight(1f).testTag("audio_open_music"),
                Icons.Outlined.MusicNote, SoundAmber, TextPrimary
            )
            if (isRecordingVoice) {
                BigButton(
                    stringResource(R.string.sound_stop_voice), onStopVoice, Modifier.weight(1f).testTag("audio_stop_voiceover"),
                    Icons.Rounded.Stop, DangerRed
                )
            } else {
                BigButton(
                    stringResource(R.string.sound_record_voice), {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (granted) onStartVoice() else permission.launch(Manifest.permission.RECORD_AUDIO)
                    }, Modifier.weight(1f).testTag("audio_start_voiceover"), Icons.Rounded.Mic, TextPlum
                )
            }
        }
        StudioLabeledSlider(stringResource(R.string.volume_video), originalVolume, 0f..1f, stringResource(R.string.percent, (originalVolume * 100).toInt()), VideoBlue, onValueChange = onOriginalVolumeChange)
        StudioLabeledSlider(stringResource(R.string.volume_music), musicVolume, 0f..1f, stringResource(R.string.percent, (musicVolume * 100).toInt()), SoundAmber, onValueChange = onMusicVolumeChange)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)
        ) {
            if (hasMusic) ToolActionChip(Icons.Rounded.GraphicEq, stringResource(R.string.beats_find), onFindBeats)
            ToolActionChip(Icons.Rounded.Diamond, stringResource(R.string.beats_mark), onMarkBeat, testTag = "audio_pin_beat")
            if (hasBeats) ToolActionChip(Icons.Outlined.DeleteOutline, stringResource(R.string.beats_clear), onClearBeats, tint = DangerRed)
        }
    }
}

/** Volume and fades of one sound. */
@Composable
fun VolumePanel(sound: SoundItem, onUpdate: ((SoundItem) -> SoundItem) -> Unit) {
    val longest = (sound.lengthMs / 2).coerceIn(1L, 5000L).toFloat()
    @Composable
    fun seconds(ms: Long) = stringResource(R.string.seconds, "%.1f".format(ms / 1000f))
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        StudioLabeledSlider(stringResource(R.string.volume), sound.volume, 0f..1f, stringResource(R.string.percent, (sound.volume * 100).toInt()), SoundAmber) { v -> onUpdate { it.copy(volume = v) } }
        StudioLabeledSlider(stringResource(R.string.fade_in), sound.fadeInMs.toFloat(), 0f..longest, seconds(sound.fadeInMs), SoundAmber) { v -> onUpdate { it.copy(fadeInMs = v.toLong()) } }
        StudioLabeledSlider(stringResource(R.string.fade_out), sound.fadeOutMs.toFloat(), 0f..longest, seconds(sound.fadeOutMs), SoundAmber) { v -> onUpdate { it.copy(fadeOutMs = v.toLong()) } }
    }
}
