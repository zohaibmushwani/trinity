package com.trinity.sample.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinity.sample.R
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.repository.BundledSounds
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.data.repository.PhoneSongs
import com.trinity.sample.data.repository.Song
import com.trinity.sample.data.repository.SoundSource
import com.trinity.sample.domain.engine.SoundPlace
import com.trinity.sample.domain.engine.SoundPlacing
import com.trinity.sample.engine.Waveform
import com.trinity.sample.ui.components.BigButton
import com.trinity.sample.ui.components.GlowBackdrop
import com.trinity.sample.ui.components.ScreenTitle
import com.trinity.sample.ui.components.Tabs
import com.trinity.sample.ui.components.bundledMood
import com.trinity.sample.ui.components.bundledName
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.components.rememberSoundListener
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.theme.VideoBlue
import com.trinity.sample.ui.viewmodel.StudioUiState
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.addSound
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val ON_PHONE = 0
private const val IN_TRINITY = 1
private const val ShortestPartMs = 500L

/** Whether the songs of the phone may be listed. */
enum class PhoneAccess { NOT_ASKED, REFUSED, ALLOWED }

/** What the page shows. [phone] is null while the phone is being searched. */
data class MusicPage(
    val tab: Int = IN_TRINITY,
    val access: PhoneAccess = PhoneAccess.NOT_ASKED,
    val phone: List<Song>? = null,
    val picked: Song? = null,
    val used: List<Song> = emptyList(),
    val ours: List<Song> = emptyList(),
    val openId: String? = null,
    val isPlaying: Boolean = false,
    val levels: List<Float> = emptyList(),
    val part: LongRange = 0L..0L,
    val place: SoundPlace = SoundPlace.AT_LINE,
    /** There is a video to put the song into. */
    val hasVideo: Boolean = true,
    val isAdding: Boolean = false
)

interface MusicActions {
    fun tab(next: Int)
    fun allow()
    fun openSettings()
    fun chooseFile()
    fun play(song: Song)
    fun part(next: LongRange)
    fun place(next: SoundPlace)
    fun add(song: Song)
}

/** Songs that are in any project already, without those that come with the app. */
private suspend fun usedSongs(state: StudioUiState): List<Song> = withContext(Dispatchers.IO) {
    (listOf(state.project) + state.drafts.map { it.snapshot }).flatMap { it.sounds }
        .filter { it.kind == SoundKind.MUSIC && it.sourceDurationMs > 0 && File(it.path).parentFile?.name != "sounds" }
        .distinctBy { it.path }.filter { File(it.path).exists() }
        .map { Song("used_${it.path}", it.title, "", it.sourceDurationMs, SoundSource.Stored(it.path)) }
}

@Composable
fun MusicScreen(viewModel: StudioViewModel, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var access by rememberSaveable { mutableStateOf(if (PhoneSongs.isAllowed(context)) PhoneAccess.ALLOWED else PhoneAccess.NOT_ASKED) }
    var tab by rememberSaveable { mutableIntStateOf(if (access == PhoneAccess.ALLOWED) ON_PHONE else IN_TRINITY) }
    var phone by remember { mutableStateOf<List<Song>?>(null) }
    var picked by remember { mutableStateOf<Song?>(null) }
    var used by remember { mutableStateOf(emptyList<Song>()) }
    var ours by remember { mutableStateOf(emptyList<Song>()) }
    var open by remember { mutableStateOf<Song?>(null) }
    var levels by remember { mutableStateOf(emptyList<Float>()) }
    var part by remember { mutableStateOf(0L..0L) }
    var isPartChosen by remember { mutableStateOf(false) }
    var place by rememberSaveable { mutableStateOf(SoundPlace.AT_LINE) }
    var isAdding by remember { mutableStateOf(false) }
    var isDone by remember { mutableStateOf(false) }
    val listener = rememberSoundListener { viewModel.say(R.string.music_cannot_play) }
    // While recording the length of the video is still open.
    val totalMs = if (viewModel.isSongForCamera) 0L else state.totalDurationMs

    LaunchedEffect(Unit) {
        viewModel.player.pause()
        ours = BundledSounds.list(context).filter { it.isMusic }.map { sound ->
            Song(
                sound.id, bundledName(sound.id)?.let(context::getString).orEmpty(), bundledMood(sound.id)?.let(context::getString).orEmpty(),
                sound.ms, SoundSource.Bundled(sound.id), sound.wave
            )
        }
    }
    LaunchedEffect(state.drafts) { used = usedSongs(state) }
    LaunchedEffect(access) { if (access == PhoneAccess.ALLOWED) phone = PhoneSongs.list(context) }
    // The user may come back from the settings.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (PhoneSongs.isAllowed(context)) access = PhoneAccess.ALLOWED }
    LaunchedEffect(open?.id) {
        levels = emptyList()
        val song = open ?: return@LaunchedEffect
        levels = viewModel.container.pcmCache.levels(song.source) { part -> scope.launch { if (open?.id == song.id) levels = part } }
    }

    /** As much of the song as there is room for in the video, from where the user already moved it. */
    fun fit(song: Song, from: Long, place: SoundPlace): LongRange {
        val room = if (totalMs > 0) totalMs - SoundPlacing.startOf(place, totalMs, viewModel.playheadMs) else song.durationMs
        return from..minOf(song.durationMs, from + maxOf(room, ShortestPartMs))
    }

    fun play(song: Song) {
        if (open?.id != song.id) {
            open = song
            isPartChosen = false
            part = fit(song, 0L, place)
            listener.play(song.source, part)
        } else listener.toggle(song.source, part)
    }

    fun usePart(next: LongRange) {
        part = next
        listener.changePart(next)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        // Only opened here. It is copied once, when the user adds it.
        if (uri != null) scope.launch {
            val song = PhoneSongs.picked(context, uri) ?: return@launch viewModel.say(R.string.message_sound_import_failed)
            picked = song
            tab = ON_PHONE
            play(song)
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        access = if (granted) PhoneAccess.ALLOWED else PhoneAccess.REFUSED
    }
    val actions = object : MusicActions {
        override fun tab(next: Int) {
            tab = next
        }
        override fun allow() = permission.launch(PhoneSongs.permission)
        override fun openSettings() {
            runCatching {
                (context as? Activity)?.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
            }
        }
        override fun chooseFile() {
            listener.pause()
            picker.launch(arrayOf("audio/*", "application/ogg"))
        }
        override fun play(song: Song) = play(song)
        override fun part(next: LongRange) {
            isPartChosen = true
            usePart(next)
        }
        override fun place(next: SoundPlace) {
            place = next
            open?.let { if (!isPartChosen) usePart(fit(it, part.first, next)) }
        }
        override fun add(song: Song) {
            if (isAdding || isDone) return
            isAdding = true
            listener.pause()
            scope.launch {
                if (viewModel.addSound(song.source, song.title, song.durationMs, part, place, SoundKind.MUSIC)) {
                    isDone = true
                    onBack()
                } else isAdding = false
            }
        }
    }
    MusicLayout(
        MusicPage(tab, access, phone, picked, used, ours, open?.id, listener.isPlaying, levels, part, place, totalMs > 0, isAdding),
        { listener.positionMs }, onBack, actions
    )
}

@Composable
fun MusicLayout(page: MusicPage, positionMs: () -> Long, onBack: () -> Unit, actions: MusicActions) {
    var search by rememberSaveable { mutableStateOf("") }
    fun found(songs: List<Song>) = search.trim().let { words -> songs.filter { it.title.contains(words, ignoreCase = true) || it.artist.contains(words, ignoreCase = true) } }
    GlowBackdrop(null, fadeFrom = 0.4f)
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        ScreenTitle(stringResource(R.string.music_title), onBack, "music_back_button")
        Tabs(
            listOf(stringResource(R.string.music_tab_phone), stringResource(R.string.music_tab_trinity)), page.tab, actions::tab,
            Modifier.padding(horizontal = 16.dp).testTag("music_tabs")
        )
        val all = if (page.tab == ON_PHONE) page.phone.orEmpty() else page.used + page.ours
        LazyColumn(
            Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // A short list is quicker to read than to search.
            if (all.size > 6) item(key = "search") { SearchField(search) { search = it } }
            if (page.tab == ON_PHONE) {
                item(key = "file") { ChooseFile(actions::chooseFile) }
                page.picked?.let { song -> item(key = song.id) { SongRow(song, page, positionMs, actions) } }
                when {
                    page.access != PhoneAccess.ALLOWED -> item(key = "access") { AccessCard(page.access, actions) }
                    page.phone == null -> item(key = "wait") {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = SoundAmber) }
                    }
                    page.phone.isEmpty() -> item(key = "none") { Note(stringResource(R.string.music_none_on_phone)) }
                    else -> songs(found(page.phone), page, positionMs, actions)
                }
            } else {
                val used = found(page.used)
                val ours = found(page.ours)
                if (used.isNotEmpty()) {
                    item(key = "used") { Heading(stringResource(R.string.music_used)) }
                    songs(used, page, positionMs, actions)
                }
                if (ours.isNotEmpty()) {
                    if (used.isNotEmpty()) item(key = "ours") { Heading(stringResource(R.string.music_ours)) }
                    songs(ours, page, positionMs, actions)
                }
            }
            if (search.isNotBlank() && all.isNotEmpty() && found(all).isEmpty()) item(key = "no match") { Note(stringResource(R.string.music_no_match)) }
        }
    }
}

private fun LazyListScope.songs(songs: List<Song>, page: MusicPage, positionMs: () -> Long, actions: MusicActions) =
    items(songs, key = { it.id }) { SongRow(it, page, positionMs, actions) }

@Composable
private fun Heading(text: String) = Text(text, style = MaterialTheme.typography.titleMedium, color = TextSecondary, modifier = Modifier.padding(start = 4.dp, top = 6.dp))

@Composable
private fun Note(text: String) = Text(
    text, style = MaterialTheme.typography.bodyLarge, color = TextSecondary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 12.dp)
)

@Composable
private fun SearchField(text: String, onText: (String) -> Unit) = OutlinedTextField(
    text, onText, placeholder = { Text(stringResource(R.string.music_search)) }, leadingIcon = { Icon(Icons.Rounded.Search, null) },
    trailingIcon = { if (text.isNotEmpty()) IconButton({ onText("") }) { Icon(Icons.Rounded.Close, stringResource(R.string.cancel)) } },
    singleLine = true, shape = CircleShape, modifier = Modifier.fillMaxWidth().testTag("music_search_input")
)

@Composable
private fun ChooseFile(onChoose: () -> Unit) = Row(
    Modifier.fillMaxWidth().press(onClick = onChoose).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.12f)).padding(10.dp).testTag("import_audio_button"),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
) {
    Box(Modifier.size(52.dp).background(Fill.Sky, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.FolderOpen, null, tint = Color.White, modifier = Modifier.size(28.dp))
    }
    Text(stringResource(R.string.music_choose_file), style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.weight(1f))
}

/** Says why the list needs permission before Android asks, and what to do without it. */
@Composable
private fun AccessCard(access: PhoneAccess, actions: MusicActions) {
    val isRefused = access == PhoneAccess.REFUSED
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Color.White.copy(alpha = 0.06f)).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(72.dp).clip(RoundedCornerShape(22.dp)).background(Fill.Amber), contentAlignment = Alignment.Center) {
            SoundPattern(Color.White.copy(alpha = 0.25f), Modifier.matchParentSize(), 3)
            Icon(Icons.Rounded.LibraryMusic, null, tint = Color.White, modifier = Modifier.size(38.dp))
        }
        Text(
            stringResource(if (isRefused) R.string.music_refused_title else R.string.music_allow_title), style = MaterialTheme.typography.titleLarge,
            color = TextPrimary, textAlign = TextAlign.Center
        )
        Text(
            stringResource(if (isRefused) R.string.music_refused_text else R.string.music_allow_text), style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary, textAlign = TextAlign.Center
        )
        if (isRefused) BigButton(stringResource(R.string.music_open_settings), actions::openSettings, fill = Fill.Clear, height = 48.dp)
        else BigButton(stringResource(R.string.music_allow), actions::allow, Modifier.testTag("music_allow"))
    }
}

/** Tap a song to hear it. The open song shows its sound, the part that is used, and where it goes. */
@Composable
private fun SongRow(song: Song, page: MusicPage, positionMs: () -> Long, actions: MusicActions) {
    val isOpen = song.id == page.openId
    val isPlaying = isOpen && page.isPlaying
    // Every song keeps its own colour, worked out from its name.
    val seed = abs(song.title.hashCode())
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Color.White.copy(alpha = if (isOpen) 0.13f else 0.06f))
            .animateContentSize().testTag("music_track_${song.id}")
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { actions.play(song) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(60.dp).clip(RoundedCornerShape(18.dp)).background(Fill.Covers[seed % Fill.Covers.size]), contentAlignment = Alignment.Center) {
                SoundPattern(Color.White.copy(alpha = 0.25f), Modifier.matchParentSize(), seed % 9 + 1)
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (isPlaying) R.string.pause else R.string.play),
                    tint = Color.White, modifier = Modifier.size(34.dp)
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(song.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (song.artist.isNotBlank()) Text(song.artist, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(MediaUtils.formatCompactDuration(song.durationMs), style = MaterialTheme.typography.labelLarge, color = TextSecondary, modifier = Modifier.padding(end = 6.dp))
        }
        if (isOpen) Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PartChooser(page.levels, song, positionMs, page.part, actions::part)
            if (page.hasVideo) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlaceChoice(SoundPlace.AT_LINE, R.string.music_place_line, page.place, actions::place, Modifier.weight(1f))
                PlaceChoice(SoundPlace.FROM_START, R.string.music_place_start, page.place, actions::place, Modifier.weight(1f))
                PlaceChoice(SoundPlace.WHOLE_VIDEO, R.string.music_place_whole, page.place, actions::place, Modifier.weight(1f))
            }
            BigButton(
                stringResource(if (page.isAdding) R.string.music_adding else R.string.music_add_to_video), { actions.add(song) },
                Modifier.fillMaxWidth().testTag("use_track_${song.id}"), enabled = !page.isAdding
            )
        }
    }
}

/** Where the song goes, drawn as the video with its sound below it. */
@Composable
private fun PlaceChoice(place: SoundPlace, label: Int, chosen: SoundPlace, onChoose: (SoundPlace) -> Unit, modifier: Modifier) {
    val isOn = place == chosen
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.fillMaxHeight().clip(shape).background(Color.White.copy(alpha = if (isOn) 0.16f else 0.06f)).border(2.dp, if (isOn) Color.White else Color.Transparent, shape)
            .selectable(isOn, role = Role.RadioButton) { onChoose(place) }.padding(horizontal = 8.dp, vertical = 10.dp).testTag("place_${place.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(Modifier.fillMaxWidth().height(26.dp)) {
            val round = CornerRadius(4.dp.toPx())
            fun bar(color: Color, from: Float, to: Float, top: Float, tall: Float) {
                val wide = (to - from) * size.width
                drawRoundRect(color, Offset(if (isRtl) size.width * (1 - to) else size.width * from, top), Size(wide, tall), round)
            }
            bar(VideoBlue, 0f, 1f, 2.dp.toPx(), 10.dp.toPx())
            val top = 15.dp.toPx()
            val tall = 9.dp.toPx()
            when (place) {
                SoundPlace.AT_LINE -> {
                    bar(SoundAmber, 0.42f, 1f, top, tall)
                    val x = if (isRtl) size.width * 0.58f else size.width * 0.42f
                    drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
                }
                SoundPlace.FROM_START -> bar(SoundAmber, 0f, 0.6f, top, tall)
                SoundPlace.WHOLE_VIDEO -> for (i in 0..2) bar(SoundAmber, i / 3f + 0.01f, (i + 1) / 3f - 0.01f, top, tall)
            }
        }
        Text(stringResource(label), style = MaterialTheme.typography.labelMedium, color = TextPrimary, textAlign = TextAlign.Center)
    }
}

/**
 * The sound of the whole song. The bright part goes into the video: drag it to move it, or drag one of its
 * ends to make it longer or shorter.
 */
@Composable
private fun PartChooser(levels: List<Float>, song: Song, positionMs: () -> Long, part: LongRange, onPart: (LongRange) -> Unit) {
    val total = song.durationMs.coerceAtLeast(ShortestPartMs)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val now by rememberUpdatedState(part)
    val change by rememberUpdatedState(onPart)
    fun start(ms: Long) = change(ms.coerceIn(0L, maxOf(0L, now.last - ShortestPartMs))..now.last)
    fun end(ms: Long) = change(now.first..ms.coerceIn(minOf(now.first + ShortestPartMs, total), total))
    val startName = stringResource(R.string.music_part_start)
    val endName = stringResource(R.string.music_part_end)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.fillMaxWidth().height(72.dp)) {
            Canvas(
                Modifier.fillMaxSize().pointerInput(total, isRtl) {
                    val reach = 28.dp.toPx()
                    var held = 0
                    var from = now
                    var moved = 0f
                    detectHorizontalDragGestures(onDragStart = { touch ->
                        val x = if (isRtl) size.width - touch.x else touch.x
                        val a = x - size.width * now.first / total
                        val b = x - size.width * now.last / total
                        held = if (minOf(abs(a), abs(b)) > reach) (if (a > 0 && b < 0) 0 else 2) else if (abs(a) < abs(b)) -1 else 1
                        from = now
                        moved = 0f
                    }) { pointer, amount ->
                        pointer.consume()
                        moved += if (isRtl) -amount else amount
                        val by = (moved / size.width * total).roundToLong()
                        when (held) {
                            -1 -> start(from.first + by)
                            1 -> end(from.last + by)
                            0 -> (from.first + by).coerceIn(0L, maxOf(0L, total - (from.last - from.first))).let { change(it..it + from.last - from.first) }
                        }
                    }
                }.testTag("music_part")
            ) {
                fun x(ms: Long) = (size.width * ms / total).let { if (isRtl) size.width - it else it }
                val step = 5.dp.toPx()
                val count = (size.width / step).toInt()
                val played = positionMs()
                val known = total * Waveform.PER_SECOND / 1000f
                for (i in 0 until count) {
                    val share = (i + 0.5f) / count
                    // The song's own few bars, until the whole of it has been read.
                    val rough = song.wave.getOrNull((share * song.wave.size).toInt()) ?: 0f
                    val level = (levels.getOrNull((share * known).toInt()) ?: (rough * 0.6f)).coerceIn(0.06f, 1f)
                    val at = (share * total).toLong()
                    val color = if (at !in part) Color.White.copy(alpha = 0.22f) else if (at <= played) Color.White else SoundAmber
                    val tall = (size.height - 16.dp.toPx()) * level
                    drawRoundRect(color, Offset(x(at) - step * 0.3f, (size.height - tall) / 2), Size(step * 0.6f, tall), CornerRadius(step / 3))
                }
                val a = x(part.first)
                val b = x(part.last)
                val line = 2.dp.toPx()
                drawRoundRect(SoundAmber.copy(alpha = 0.16f), Offset(minOf(a, b), 0f), Size(abs(b - a), size.height), CornerRadius(12.dp.toPx()))
                val wide = 14.dp.toPx()
                for (edge in listOf(a, b)) {
                    val left = (edge - wide / 2).coerceIn(0f, size.width - wide)
                    drawRoundRect(Color.White, Offset(left, 0f), Size(wide, size.height), CornerRadius(wide / 2))
                    drawRoundRect(Ink.copy(alpha = 0.4f), Offset(left + wide / 2 - line / 2, size.height * 0.36f), Size(line, size.height * 0.28f), CornerRadius(line))
                }
            }
            // The two ends for a screen reader.
            Row(Modifier.fillMaxSize()) {
                for ((name, value, set) in listOf(Triple(startName, part.first, ::start), Triple(endName, part.last, ::end))) Box(
                    Modifier.weight(1f).fillMaxHeight().semantics {
                        contentDescription = name
                        progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), 0f..total.toFloat())
                        setProgress { set(it.toLong()); true }
                    }
                )
            }
        }
        Text(
            stringResource(R.string.music_part, MediaUtils.formatCompactDuration(part.first), MediaUtils.formatCompactDuration(part.last)),
            style = MaterialTheme.typography.labelLarge, color = SoundAmber
        )
    }
}
