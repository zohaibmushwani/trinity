package com.trinity.sample.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.trinity.sample.R
import com.trinity.sample.data.model.KeyframeItem
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.PipOverlayItem
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.TextStylePreset
import com.trinity.sample.domain.engine.EvaluatedKeyframe
import com.trinity.sample.domain.engine.InterpolationEngine
import com.trinity.sample.ui.components.BigButton
import com.trinity.sample.ui.components.Dial
import com.trinity.sample.ui.components.DialPanel
import com.trinity.sample.ui.components.GlassButton
import com.trinity.sample.ui.components.StudioIcons
import com.trinity.sample.ui.components.labelRes
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.InkOnSun
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VideoBlue
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

private val TitleColours = listOf(
    "#FFFFFF" to R.string.colour_white, "#FFB84D" to R.string.colour_amber, "#FF3B5C" to R.string.colour_red,
    "#23BDB1" to R.string.colour_teal, "#A78BFA" to R.string.colour_violet
)

/** Titles are typed right on the user's own picture, in the style and colour they will have. */
@Composable
fun TextAndCaptionsPanel(
    isCaption: Boolean,
    frame: Bitmap?,
    onAddText: (String, TextStylePreset, String) -> Unit,
    onAddCaption: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var input by rememberSaveable { mutableStateOf("") }
    var style by rememberSaveable { mutableStateOf(TextStylePreset.PILL) }
    var colorHex by rememberSaveable { mutableStateOf("#FFFFFF") }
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

    val add = {
        if (input.isNotBlank()) {
            if (isCaption) onAddCaption(input) else onAddText(input, style, colorHex)
            input = ""
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TypingStage(
                input, { input = it }, frame, if (isCaption) TextStylePreset.SUBTITLE else style, if (isCaption) "#FFFFFF" else colorHex,
                stringResource(if (isCaption) R.string.text_caption_hint else R.string.text_title_hint), add, Modifier.weight(1f)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (isCaption) GlassButton(
                    Icons.Rounded.Mic, stringResource(if (listening) R.string.text_listening else R.string.text_dictate),
                    { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }, active = listening
                )
                BigButton(stringResource(R.string.add), add, Modifier.testTag("add_text_or_caption_button"), enabled = input.isNotBlank(), height = 48.dp)
            }
        }
        if (!isCaption) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                TextStylePreset.entries.forEach { preset -> StyleSample(preset, style == preset, colorHex) { style = preset } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                TitleColours.forEach { (hex, name) -> ColourDot(List(2) { parseHexColor(hex) }, stringResource(name), colorHex == hex) { colorHex = hex } }
            }
        }
    }
}

@Composable
private fun TypingStage(
    text: String, onText: (String) -> Unit, frame: Bitmap?, style: TextStylePreset, colorHex: String, hint: String, onDone: () -> Unit, modifier: Modifier
) {
    Box(modifier.height(104.dp).clip(RoundedCornerShape(20.dp)).background(StudioSurfaceHigh), contentAlignment = Alignment.Center) {
        if (frame != null) {
            Image(frame.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
        }
        val look = TitleLook(style, parseHexColor(colorHex))
        val letters = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center)
        BasicTextField(
            text, onText, singleLine = true, textStyle = look.letters(letters), cursorBrush = SolidColor(Color.White),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier.fillMaxSize().semantics { contentDescription = hint }.testTag("overlay_text_input"),
            decorationBox = { field ->
                Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
                    if (text.isEmpty()) Text(hint, style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center)
                    Box(if (text.isEmpty()) Modifier else look.back(Modifier), contentAlignment = Alignment.Center) {
                        if (style == TextStylePreset.OUTLINE) Text(text, style = look.edge(letters), maxLines = 1, modifier = Modifier.clearAndSetSemantics { })
                        field()
                    }
                }
            }
        )
    }
}

/** A title style as the video will show it. It follows OverlayPainter, which draws the real one. */
private class TitleLook(val style: TextStylePreset, val color: Color) {
    fun letters(base: TextStyle): TextStyle {
        val bold = base.copy(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold)
        return if (style == TextStylePreset.NEON) bold.copy(color = Color.White, shadow = Shadow(color, blurRadius = 24f)) else bold.copy(color = color)
    }

    @Composable
    fun edge(base: TextStyle): TextStyle {
        val line = with(LocalDensity.current) { base.fontSize.toPx() * 0.12f }
        return letters(base).copy(color = Color.Black, drawStyle = Stroke(line * 2, join = StrokeJoin.Round))
    }

    fun back(modifier: Modifier): Modifier = when (style) {
        TextStylePreset.PILL -> modifier.background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 6.dp)
        TextStylePreset.SUBTITLE -> modifier.background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(4.dp)).padding(horizontal = 12.dp, vertical = 6.dp)
        else -> modifier
    }
}

/** The name of a title style, written in that style. */
@Composable
private fun StyleSample(preset: TextStylePreset, selected: Boolean, colorHex: String, onClick: () -> Unit) {
    val look = TitleLook(preset, parseHexColor(colorHex))
    val base = MaterialTheme.typography.titleSmall
    Box(
        Modifier.heightIn(min = 60.dp).clip(RoundedCornerShape(18.dp)).background(Fill.Slate)
            .border(3.dp, if (selected) Color.White else Color.Transparent, RoundedCornerShape(18.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        val label = stringResource(preset.labelRes)
        Box(look.back(Modifier)) {
            if (preset == TextStylePreset.OUTLINE) Text(label, style = look.edge(base), modifier = Modifier.clearAndSetSemantics { })
            Text(label, style = look.letters(base))
        }
    }
}

private val Stickers = listOf(
    "🔥" to "Fire", "✨" to "Sparkle", "🎬" to "Cinema", "⚡" to "Flash", "🎵" to "Beat",
    "💯" to "100", "❤️" to "Love", "🚀" to "Launch", "🌟" to "Star", "😎" to "Cool"
)

@Composable
fun StickersAndPipPanel(onAddSticker: (String, String) -> Unit, onImportPip: (android.net.Uri) -> Unit) {
    val pipPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onImportPip(uri)
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        BigButton(
            stringResource(R.string.add_picture_or_video),
            { pipPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
            Modifier.fillMaxWidth().testTag("action_add_pip"), Icons.Rounded.AddPhotoAlternate, Fill.Violet
        )
        Stickers.chunked(5).forEach { row ->
            Row {
                row.forEach { (glyph, label) ->
                    Box(
                        Modifier.weight(1f).height(60.dp).press { onAddSticker(glyph, label) }.semantics { contentDescription = label },
                        contentAlignment = Alignment.Center
                    ) { Text(glyph, fontSize = 36.sp, modifier = Modifier.clearAndSetSemantics { }) }
                }
            }
        }
    }
}

/** Size and look of a picture or video that lies over the main video. */
@Composable
fun OverlayLookPanel(item: PipOverlayItem, onUpdate: ((PipOverlayItem) -> PipOverlayItem) -> Unit) {
    val dials = listOf(
        Dial(stringResource(R.string.look_size), Icons.Rounded.OpenInFull, item.scale, 0.1f..1f, percent(item.scale), 0.1f) { v -> onUpdate { it.copy(scale = v) } },
        Dial(stringResource(R.string.look_opacity), Icons.Rounded.Opacity, item.opacity, 0.1f..1f, percent(item.opacity), 0.1f) { v -> onUpdate { it.copy(opacity = v) } },
        Dial(stringResource(R.string.look_corners), Icons.Rounded.RoundedCorner, item.cornerRadiusDp / 48f, 0f..1f, percent(item.cornerRadiusDp / 48f)) { v -> onUpdate { it.copy(cornerRadiusDp = v * 48f) } }
    )
    val sound = Dial(stringResource(R.string.volume), Icons.AutoMirrored.Rounded.VolumeUp, item.volume, 0f..1f, percent(item.volume)) { v -> onUpdate { it.copy(volume = v) } }
    DialPanel(if (item.isVideo) dials + sound else dials, VideoBlue, LocalEndGesture.current, Modifier.padding(bottom = 16.dp))
}

/**
 * Movement of a clip. Every change is kept at the moment under the playhead, and the video moves
 * smoothly from one kept moment to the next.
 */
@Composable
fun KeyframesPanel(
    clip: MediaClip,
    atMs: Long,
    onChange: (EvaluatedKeyframe) -> Unit,
    onSeek: (Long) -> Unit,
    onRemove: (String) -> Unit
) {
    val now = InterpolationEngine.evaluateKeyframes(clip.keyframes, atMs)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        if (clip.keyframes.isEmpty()) {
            Text(
                stringResource(R.string.animate_hint), style = MaterialTheme.typography.labelMedium, color = TextSecondary,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        } else {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                clip.keyframes.forEach { pin -> PinChip(pin, abs(pin.timeOffsetMs - atMs) < 120L, { onSeek(pin.timeOffsetMs) }) { onRemove(pin.id) } }
            }
        }
        DialPanel(
            listOf(
                Dial(stringResource(R.string.look_size), Icons.Rounded.OpenInFull, now.scale, 0.5f..2.4f, percent(now.scale), 1f) { onChange(now.copy(scale = it)) },
                Dial(stringResource(R.string.animate_sideways), Icons.Rounded.SwapHoriz, now.offsetX, -0.45f..0.45f, signed(now.offsetX * 100, "%")) { onChange(now.copy(offsetX = it)) },
                Dial(stringResource(R.string.animate_up_down), Icons.Rounded.SwapVert, now.offsetY, -0.45f..0.45f, signed(now.offsetY * 100, "%")) { onChange(now.copy(offsetY = it)) },
                Dial(stringResource(R.string.animate_turn), Icons.AutoMirrored.Rounded.RotateRight, now.rotationDeg, -180f..180f, "${now.rotationDeg.roundToInt()}°") { onChange(now.copy(rotationDeg = it)) },
                Dial(stringResource(R.string.look_opacity), Icons.Rounded.Opacity, now.opacity, 0f..1f, percent(now.opacity), 1f) { onChange(now.copy(opacity = it)) }
            ),
            Color(0xFFB98CFF), LocalEndGesture.current
        )
    }
}

/** A kept moment. A tap goes there. */
@Composable
private fun PinChip(pin: KeyframeItem, isHere: Boolean, onSeek: () -> Unit, onRemove: () -> Unit) {
    val ink = if (isHere) Ink else TextPrimary
    Row(
        Modifier.clip(CircleShape).background(if (isHere) Color.White else Glass).clickable(role = Role.Button, onClick = onSeek).padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(Icons.Rounded.Diamond, null, tint = if (isHere) Color(0xFF7446F5) else Color(0xFFB98CFF), modifier = Modifier.size(16.dp))
        Text(stringResource(R.string.seconds, "%.1f".format(pin.timeOffsetMs / 1000f)), style = MaterialTheme.typography.labelLarge, color = ink)
        IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, stringResource(R.string.tool_delete), tint = ink, modifier = Modifier.size(20.dp)) }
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
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 16.dp)) {
            SoundCard(Icons.Rounded.MusicNote, stringResource(R.string.sound_add_music), Fill.Amber, InkOnSun, onOpenMusicPicker, Modifier.weight(1f).testTag("audio_open_music"))
            if (isRecordingVoice) SoundCard(
                Icons.Rounded.Stop, stringResource(R.string.sound_stop_voice), Fill.Coral, Color.White, onStopVoice, Modifier.weight(1f).testTag("audio_stop_voiceover")
            ) else SoundCard(
                Icons.Rounded.Mic, stringResource(R.string.sound_record_voice), Fill.Rose, Color.White, {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    if (granted) onStartVoice() else permission.launch(Manifest.permission.RECORD_AUDIO)
                }, Modifier.weight(1f).testTag("audio_start_voiceover")
            )
        }
        val video = Dial(stringResource(R.string.volume_video), StudioIcons.Clip, originalVolume, 0f..1f, percent(originalVolume), onChange = onOriginalVolumeChange)
        val music = Dial(stringResource(R.string.volume_music), Icons.Rounded.MusicNote, musicVolume, 0f..1f, percent(musicVolume), onChange = onMusicVolumeChange)
        DialPanel(if (hasMusic) listOf(video, music) else listOf(video), SoundAmber, LocalEndGesture.current)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp)
        ) {
            if (hasMusic) ToolActionChip(Icons.Rounded.GraphicEq, stringResource(R.string.beats_find), onFindBeats)
            ToolActionChip(Icons.Rounded.Diamond, stringResource(R.string.beats_mark), onMarkBeat, Modifier.testTag("audio_pin_beat"))
            if (hasBeats) ToolActionChip(Icons.Rounded.DeleteOutline, stringResource(R.string.beats_clear), onClearBeats)
        }
    }
}

@Composable
private fun SoundCard(icon: ImageVector, label: String, fill: Brush, ink: Color, onClick: () -> Unit, modifier: Modifier) {
    Box(modifier.fillMaxHeight().press(onClick = onClick).clip(RoundedCornerShape(22.dp)).background(fill).heightIn(min = 64.dp), contentAlignment = Alignment.CenterStart) {
        SoundPattern(ink.copy(alpha = 0.16f), Modifier.matchParentSize())
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, tint = ink, modifier = Modifier.size(28.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, color = ink)
        }
    }
}

/** Sound bars as a quiet pattern on cards and covers. */
@Composable
internal fun SoundPattern(color: Color, modifier: Modifier = Modifier, seed: Int = 1) {
    Canvas(modifier) {
        val step = 9.dp.toPx()
        val wide = 5.dp.toPx()
        for (i in 0..(size.width / step).toInt()) {
            val tall = size.height * (0.15f + 0.6f * abs(sin(i * 0.55f + seed) * sin(i * 0.21f + seed * 2)))
            drawRoundRect(color, Offset(i * step, size.height - tall), Size(wide, tall + wide), CornerRadius(wide / 2))
        }
    }
}

/** Volume and fades of one sound. */
@Composable
fun VolumePanel(sound: SoundItem, onUpdate: ((SoundItem) -> SoundItem) -> Unit) {
    val longest = (sound.lengthMs / 2).coerceIn(1L, 5000L).toFloat()
    @Composable
    fun seconds(ms: Long) = stringResource(R.string.seconds, "%.1f".format(ms / 1000f))
    DialPanel(
        listOf(
            Dial(stringResource(R.string.volume), Icons.AutoMirrored.Rounded.VolumeUp, sound.volume, 0f..1f, percent(sound.volume)) { v -> onUpdate { it.copy(volume = v) } },
            Dial(stringResource(R.string.fade_in), Icons.AutoMirrored.Rounded.TrendingUp, sound.fadeInMs.toFloat(), 0f..longest, seconds(sound.fadeInMs)) { v -> onUpdate { it.copy(fadeInMs = v.toLong()) } },
            Dial(stringResource(R.string.fade_out), Icons.AutoMirrored.Rounded.TrendingDown, sound.fadeOutMs.toFloat(), 0f..longest, seconds(sound.fadeOutMs)) { v -> onUpdate { it.copy(fadeOutMs = v.toLong()) } }
        ),
        SoundAmber, LocalEndGesture.current, Modifier.padding(bottom = 16.dp)
    )
}
