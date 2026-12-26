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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.trinity.sample.data.model.CaptionItem
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.MusicTrack
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.StickerOverlayItem
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.data.model.TextStylePreset
import com.trinity.sample.data.model.VoiceoverTrack
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.domain.engine.InterpolationEngine
import com.trinity.sample.ui.theme.AmberAudio
import com.trinity.sample.ui.theme.CoralRecord
import com.trinity.sample.ui.theme.CyanAccent
import com.trinity.sample.ui.theme.StudioOutline
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.TextMuted
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VioletFx

@Composable
fun TextAndCaptionsPanel(
    textOverlays: List<TextOverlayItem>,
    captions: List<CaptionItem>,
    selectedTextId: String?,
    onAddText: (String, TextStylePreset, String) -> Unit,
    onSelectText: (String?) -> Unit,
    onRemoveText: (String) -> Unit,
    onAddCaption: (String) -> Unit,
    onRemoveCaption: (String) -> Unit,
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
            onShowMessage("Microphone permission denied.")
            return@rememberLauncherForActivityResult
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onShowMessage("Voice dictation unavailable on this device. Type captions manually.")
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
                onShowMessage("Dictation stopped. Try typing or speaking again.")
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
            onShowMessage("Speech recognition unavailable.")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SelectablePill("Title Overlay", !captionMode, AmberAudio) { captionMode = false }
            SelectablePill("Timed Caption", captionMode, CyanAccent) { captionMode = true }
            Spacer(Modifier.weight(1f))
            if (captionMode) {
                SelectablePill(
                    label = if (listening) "Listening..." else "Dictate",
                    selected = listening,
                    accent = CoralRecord
                ) {
                    val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (hasPerm) micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(if (captionMode) "Type subtitle line..." else "Enter title text...", fontSize = 13.sp, color = TextMuted) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = if (captionMode) CyanAccent else AmberAudio,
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
                colors = ButtonDefaults.buttonColors(containerColor = if (captionMode) CyanAccent else AmberAudio, contentColor = Color.Black),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("add_text_or_caption_button")
            ) {
                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                Text("Add", fontWeight = FontWeight.Bold)
            }
        }

        if (!captionMode) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.horizontalScroll(rememberScrollState())) {
                TextStylePreset.entries.forEach { preset ->
                    SelectablePill(preset.label, style == preset, AmberAudio) { style = preset }
                }
                listOf("#FFFFFF", "#FFB84D", "#FF3B5C", "#23BDB1", "#A78BFA").forEach { hex ->
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(parseHexColor(hex))
                            .border(2.dp, if (colorHex == hex) Color.White else StudioOutline, CircleShape)
                            .clickable { colorHex = hex }
                    )
                }
            }
            if (textOverlays.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    textOverlays.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selectedTextId == item.id) AmberAudio.copy(alpha = 0.22f) else StudioSurfaceHigh)
                                .border(1.dp, if (selectedTextId == item.id) AmberAudio else StudioOutline, RoundedCornerShape(10.dp))
                                .clickable { onSelectText(item.id) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(item.text.take(14), style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Outlined.DeleteOutline, "Remove", tint = CoralRecord, modifier = Modifier.size(14.dp).clickable { onRemoveText(item.id) })
                        }
                    }
                }
            }
        } else if (captions.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                captions.forEach { cap ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioSurfaceHigh)
                            .border(1.dp, CyanAccent.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("${MediaUtils.formatCompactDuration(cap.startMs)} ${cap.text.take(14)}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Outlined.DeleteOutline, "Remove", tint = CoralRecord, modifier = Modifier.size(14.dp).clickable { onRemoveCaption(cap.id) })
                    }
                }
            }
        }
    }
}

@Composable
fun StickersAndPipPanel(
    stickers: List<StickerOverlayItem>,
    pipOverlays: List<PipOverlayItem>,
    selectedPipId: String?,
    onAddSticker: (String, String) -> Unit,
    onRemoveSticker: (String) -> Unit,
    onImportPip: (android.net.Uri) -> Unit,
    onSelectPip: (String?) -> Unit,
    onUpdatePip: (String, (PipOverlayItem) -> PipOverlayItem) -> Unit,
    onRemovePip: (String) -> Unit
) {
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
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)
        ) {
            ToolActionChip(Icons.Outlined.AddPhotoAlternate, "Add PIP", {
                pipPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            }, tint = VioletFx, testTag = "action_add_pip")
            palette.forEach { (glyph, label) ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioSurfaceHigh)
                        .border(1.dp, StudioOutline, RoundedCornerShape(12.dp))
                        .clickable { onAddSticker(glyph, label) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(glyph, fontSize = 20.sp)
                    Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = TextMuted)
                }
            }
        }

        val activePip = pipOverlays.find { it.id == selectedPipId } ?: pipOverlays.firstOrNull()
        if (activePip != null) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp)) {
                Text("PIP: ${activePip.displayName}", style = MaterialTheme.typography.labelSmall, color = VioletFx, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Outlined.DeleteOutline, "Delete PIP", tint = CoralRecord, modifier = Modifier.size(18.dp).clickable { onRemovePip(activePip.id) })
            }
            StudioLabeledSlider("Size", activePip.scale, 0.18f..0.72f, "${(activePip.scale * 100).toInt()}%", VioletFx) { v ->
                onUpdatePip(activePip.id) { it.copy(scale = v) }
            }
            StudioLabeledSlider("Opacity", activePip.opacity, 0.2f..1.0f, "${(activePip.opacity * 100).toInt()}%", CyanAccent) { v ->
                onUpdatePip(activePip.id) { it.copy(opacity = v) }
            }
            StudioLabeledSlider("Corners", activePip.cornerRadiusDp, 0f..32f, "${activePip.cornerRadiusDp.toInt()}dp", AmberAudio) { v ->
                onUpdatePip(activePip.id) { it.copy(cornerRadiusDp = v) }
            }
        } else if (stickers.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                stickers.forEach { st ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioSurfaceHigh)
                            .border(1.dp, CoralRecord.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("${st.glyph} ${st.label}", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Outlined.DeleteOutline, "Remove", tint = CoralRecord, modifier = Modifier.size(14.dp).clickable { onRemoveSticker(st.id) })
                    }
                }
            }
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
            Icon(Icons.Rounded.Diamond, null, tint = AmberAudio, modifier = Modifier.size(16.dp))
            Text("Keyframes (${clip.keyframes.size}) @ ${MediaUtils.formatTimeMs(localTimeOffsetMs)}", style = MaterialTheme.typography.labelMedium, color = TextPrimary, modifier = Modifier.weight(1f))
            SelectablePill("Pin Frame", true, AmberAudio) {
                onAddOrUpdateKeyframe(scale, offsetX, offsetY, rotation, opacity)
            }
        }
        StudioLabeledSlider("Scale", scale, 0.5f..2.4f, "%.2fx".format(scale), AmberAudio) { scale = it }
        StudioLabeledSlider("Pan X", offsetX, -0.45f..0.45f, "%+.0f%%".format(offsetX * 100), CyanAccent) { offsetX = it }
        StudioLabeledSlider("Pan Y", offsetY, -0.45f..0.45f, "%+.0f%%".format(offsetY * 100), CyanAccent) { offsetY = it }
        StudioLabeledSlider("Rotate", rotation, -180f..180f, "${rotation.toInt()}°", VioletFx) { rotation = it }
        StudioLabeledSlider("Opacity", opacity, 0f..1f, "${(opacity * 100).toInt()}%", CoralRecord) { opacity = it }

        if (clip.keyframes.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
                clip.keyframes.forEach { kf ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioSurfaceHigh)
                            .border(1.dp, AmberAudio.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(MediaUtils.formatTimeMs(kf.timeOffsetMs), style = MaterialTheme.typography.labelSmall, color = AmberAudio)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.Outlined.DeleteOutline, "Remove", tint = CoralRecord, modifier = Modifier.size(14.dp).clickable { onRemoveKeyframe(kf.id) })
                    }
                }
            }
        }
    }
}

@Composable
fun AudioProPanel(
    selectedMusic: MusicTrack?,
    originalVolume: Float,
    musicVolume: Float,
    musicFadeIn: Boolean,
    musicFadeOut: Boolean,
    isRecordingVoiceover: Boolean,
    voiceovers: List<VoiceoverTrack>,
    beatCount: Int,
    onOpenMusicPicker: () -> Unit,
    onRemoveMusic: () -> Unit,
    onOriginalVolumeChange: (Float) -> Unit,
    onMusicVolumeChange: (Float) -> Unit,
    onFadeInChange: (Boolean) -> Unit,
    onFadeOutChange: (Boolean) -> Unit,
    onStartVoiceover: () -> Unit,
    onStopVoiceover: () -> Unit,
    onRemoveVoiceover: (String) -> Unit,
    onPinBeat: () -> Unit,
    onAutoBeats: () -> Unit,
    onClearBeats: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val voPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onStartVoiceover() else onShowMessage("Microphone permission needed for voiceover.")
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp)
        ) {
            ToolActionChip(Icons.Outlined.MusicNote, if (selectedMusic == null) "Add Music" else "Change", onOpenMusicPicker, tint = CyanAccent, testTag = "audio_open_music")
            if (isRecordingVoiceover) {
                ToolActionChip(Icons.Rounded.Stop, "Stop Rec", onStopVoiceover, tint = CoralRecord, testTag = "audio_stop_voiceover")
            } else {
                ToolActionChip(Icons.Rounded.Mic, "Voiceover", {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (granted) onStartVoiceover() else voPermission.launch(Manifest.permission.RECORD_AUDIO)
                }, tint = CoralRecord, testTag = "audio_start_voiceover")
            }
            ToolActionChip(Icons.Rounded.GraphicEq, "Pin Beat", onPinBeat, tint = AmberAudio, testTag = "audio_pin_beat")
            ToolActionChip(Icons.Rounded.Diamond, "Auto Beats", onAutoBeats, tint = VioletFx)
            if (beatCount > 0) ToolActionChip(Icons.Outlined.DeleteOutline, "Clear ($beatCount)", onClearBeats, tint = CoralRecord)
            if (selectedMusic != null) ToolActionChip(Icons.Outlined.DeleteOutline, "Remove BGM", onRemoveMusic, tint = TextMuted)
        }

        StudioLabeledSlider("Clip Vol", originalVolume, 0f..1f, "${(originalVolume * 100).toInt()}%", TextPrimary, onOriginalVolumeChange)
        StudioLabeledSlider("BGM Vol", musicVolume, 0f..1f, "${(musicVolume * 100).toInt()}%", CyanAccent, onMusicVolumeChange)

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(horizontal = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Fade In", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Switch(checked = musicFadeIn, onCheckedChange = onFadeInChange)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Fade Out", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Switch(checked = musicFadeOut, onCheckedChange = onFadeOutChange)
            }
        }

        if (voiceovers.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
                voiceovers.forEach { vo ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioSurfaceHigh)
                            .border(1.dp, CoralRecord.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("${vo.label} (${MediaUtils.formatCompactDuration(vo.durationMs)})", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        IconButton(onClick = { onRemoveVoiceover(vo.id) }, modifier = Modifier.size(20.dp)) {
                            Icon(Icons.Outlined.DeleteOutline, "Delete voiceover", tint = CoralRecord, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }
    }
}
