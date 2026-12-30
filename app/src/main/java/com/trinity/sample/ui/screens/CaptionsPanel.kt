package com.trinity.sample.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.trinity.sample.R
import com.trinity.sample.data.model.CaptionItem
import com.trinity.sample.data.model.CaptionStyle
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.domain.engine.CaptionEdits
import com.trinity.sample.domain.engine.CaptionFiles
import com.trinity.sample.domain.engine.TrimEdge
import com.trinity.sample.domain.engine.seenAt
import com.trinity.sample.ui.components.GlassButton
import com.trinity.sample.ui.components.Tabs
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.theme.Glass
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.addCaptionLine
import com.trinity.sample.ui.viewmodel.addTappedCaptions
import com.trinity.sample.ui.viewmodel.deleteCaption
import com.trinity.sample.ui.viewmodel.dragCaptionStyle
import com.trinity.sample.ui.viewmodel.endCaptionTyping
import com.trinity.sample.ui.viewmodel.finishCaption
import com.trinity.sample.ui.viewmodel.importCaptions
import com.trinity.sample.ui.viewmodel.joinCaption
import com.trinity.sample.ui.viewmodel.setCaptionEdge
import com.trinity.sample.ui.viewmodel.setCaptionLook
import com.trinity.sample.ui.viewmodel.splitCaption
import com.trinity.sample.ui.viewmodel.typeCaption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the captions panel asks of the editor. */
interface CaptionCalls {
    fun pause()
    fun seek(ms: Long)
    fun playFrom(ms: Long)
    /** Returns the id of the new line. */
    fun add(): String
    fun type(id: String, text: String)
    fun endTyping(id: String)
    /** The user leaves the line. One without words goes away. */
    fun finish(id: String)
    fun split(id: String, cursor: Int)
    fun join(id: String)
    fun delete(id: String)
    fun setEdge(id: String, edge: TrimEdge, toMs: Long)
    fun importFile()
    fun speak()
    fun save()
    fun addTapped(lines: List<CaptionItem>)
    fun setStyle(change: (CaptionStyle) -> CaptionStyle)
    fun dragStyle(key: String, change: (CaptionStyle) -> CaptionStyle)
}

/** The captions panel, joined to the editor, the phone's files and its ear. */
@Composable
internal fun CaptionsPanel(
    viewModel: StudioViewModel, project: EditorSnapshot, selectedId: String?, position: State<Long>, frame: Bitmap?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var waiting by remember { mutableStateOf<CaptionFiles.Result.Read?>(null) }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            viewModel.projectReady()
            when (val read = readCaptionFile(context, uri)) {
                null -> viewModel.say(R.string.captions_file_unreadable)
                CaptionFiles.Result.TooBig -> viewModel.say(R.string.captions_file_big)
                CaptionFiles.Result.NothingUsable -> viewModel.say(R.string.captions_file_empty)
                is CaptionFiles.Result.Read ->
                    if (viewModel.uiState.value.project.captions.isEmpty()) viewModel.importCaptions(read.lines, false, read.skipped)
                    else waiting = read
            }
        }
    }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/x-subrip")) { uri ->
        if (uri != null) {
            val lines = viewModel.uiState.value.project.captions.filter { it.text.isNotBlank() }.map { CaptionFiles.Line(it.startMs, it.endMs, it.text) }
            viewModel.viewModelScope.launch {
                val saved = writeText(context, uri, CaptionFiles.writeSrt(lines))
                viewModel.say(if (saved) R.string.captions_saved else R.string.captions_save_failed)
            }
        }
    }
    val speech = rememberSpeech({ viewModel.addCaptionLine(it) }, viewModel::showToast)
    val calls = remember(viewModel) {
        object : CaptionCalls {
            override fun pause() = viewModel.player.pause()
            override fun seek(ms: Long) = viewModel.player.seekTo(ms)
            override fun playFrom(ms: Long) {
                viewModel.player.seekTo(ms)
                viewModel.player.play()
            }
            override fun add() = viewModel.addCaptionLine()
            override fun type(id: String, text: String) = viewModel.typeCaption(id, text)
            override fun endTyping(id: String) = viewModel.endCaptionTyping(id)
            override fun finish(id: String) = viewModel.finishCaption(id)
            override fun split(id: String, cursor: Int) = viewModel.splitCaption(id, cursor)
            override fun join(id: String) = viewModel.joinCaption(id)
            override fun delete(id: String) = viewModel.deleteCaption(id)
            override fun setEdge(id: String, edge: TrimEdge, toMs: Long) = viewModel.setCaptionEdge(id, edge, toMs)
            override fun importFile() = open.launch(arrayOf("application/x-subrip", "text/*", "*/*"))
            override fun speak() = speech.start()
            override fun save() = create.launch(viewModel.uiState.value.projectTitle.ifBlank { "captions" } + ".srt")
            override fun addTapped(lines: List<CaptionItem>) = viewModel.addTappedCaptions(lines)
            override fun setStyle(change: (CaptionStyle) -> CaptionStyle) = viewModel.setCaptionLook(change)
            override fun dragStyle(key: String, change: (CaptionStyle) -> CaptionStyle) = viewModel.dragCaptionStyle(key, change)
        }
    }
    CaptionsLayout(project, position, frame, calls, selectedId, speech.listening)

    waiting?.let { read ->
        fun take(replace: Boolean) {
            viewModel.importCaptions(read.lines, replace, read.skipped)
            waiting = null
        }
        AlertDialog(
            onDismissRequest = { waiting = null },
            title = { Text(stringResource(R.string.captions_import_title)) },
            text = { Text(stringResource(R.string.captions_import_body)) },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = { take(true) }) { Text(stringResource(R.string.captions_replace)) }
                    TextButton(onClick = { take(false) }) { Text(stringResource(R.string.captions_keep)) }
                    TextButton(onClick = { waiting = null }) { Text(stringResource(R.string.cancel)) }
                }
            }
        )
    }
}

/** Null if the file cannot be opened. */
private suspend fun readCaptionFile(context: Context, uri: Uri): CaptionFiles.Result? = withContext(Dispatchers.IO) {
    runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            // One byte more than allowed is enough to know that it is too large.
            val bytes = ByteArray(CaptionFiles.MAX_BYTES + 1)
            var size = 0
            while (size < bytes.size) {
                val read = input.read(bytes, size, bytes.size - size)
                if (read < 0) break
                size += read
            }
            CaptionFiles.read(bytes.copyOf(size))
        }
    }.getOrNull()
}

private suspend fun writeText(context: Context, uri: Uri, text: String): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
    }.isSuccess
}

private class Speech(val listening: Boolean, val start: () -> Unit)

/** Speech typing: one sentence that is heard becomes one caption. */
@Composable
private fun rememberSpeech(onHeard: (String) -> Unit, onMessage: (String) -> Unit): Speech {
    val context = LocalContext.current
    var listening by remember { mutableStateOf(false) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    DisposableEffect(Unit) {
        onDispose { runCatching { recognizer?.destroy() } }
    }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            onMessage(context.getString(R.string.message_microphone_unavailable))
            return@rememberLauncherForActivityResult
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onMessage(context.getString(R.string.message_dictation_unavailable))
            return@rememberLauncherForActivityResult
        }
        runCatching { recognizer?.destroy() }
        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { listening = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { listening = false }
            override fun onError(error: Int) {
                listening = false
                onMessage(context.getString(R.string.message_dictation_stopped))
            }
            override fun onResults(results: Bundle?) {
                listening = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!text.isNullOrBlank()) onHeard(text)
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
            onMessage(context.getString(R.string.message_dictation_unavailable))
        }
    }
    return Speech(listening) { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
}

/** The panel without the phone behind it, so that it can be drawn in tests. */
@Composable
internal fun CaptionsLayout(
    project: EditorSnapshot, position: State<Long>, frame: Bitmap?, calls: CaptionCalls,
    selectedId: String? = null, listening: Boolean = false, firstTab: Int = 0
) {
    var tab by rememberSaveable { mutableIntStateOf(firstTab) }
    // At its end the video still shows the last line.
    val seen = remember(project) { derivedStateOf { project.seenAt(position.value) } }
    var tapping by rememberSaveable { mutableStateOf(false) }
    if (tapping) {
        TapAlong(position, project.totalDurationMs, calls) { tapping = false }
        return
    }
    // With the keyboard up there is only room for the words.
    val isTyping = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!isTyping) Tabs(
            listOf(stringResource(R.string.captions_tab_lines), stringResource(R.string.captions_tab_look)), tab, { tab = it },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        if (tab == 1) CaptionLookTab(project.captionStyle, frame, calls)
        else CaptionLines(project.captions, position, seen, calls, selectedId, listening, isTyping) { tapping = true }
    }
}

@Composable
private fun CaptionLines(
    captions: List<CaptionItem>, position: State<Long>, seen: State<Long>, calls: CaptionCalls, selectedId: String?, listening: Boolean, isTyping: Boolean,
    onTapAlong: () -> Unit
) {
    val lines = remember(captions) { captions.sortedBy { it.startMs } }
    var chosen by rememberSaveable { mutableStateOf(selectedId) }
    /** A new line, which gets the keyboard at once. */
    var fresh by remember { mutableStateOf<String?>(null) }
    val litId by remember(lines) { derivedStateOf { CaptionEdits.at(lines, seen.value)?.id } }
    // However the line is left: another one, the other tab, or the panel closes.
    DisposableEffect(chosen) {
        val left = chosen
        onDispose { left?.let(calls::finish) }
    }
    val list = rememberLazyListState()
    fun indexOf(id: String?) = lines.indexOfFirst { it.id == id }
    /** Brings a line to the top if not all of it can be seen. The choices are the first item of the list. */
    suspend fun show(id: String?, always: Boolean) {
        val item = indexOf(id) + 1
        if (item == 0) return
        withFrameNanos { }
        val view = list.layoutInfo
        val inView = view.visibleItemsInfo.any { it.index == item && it.offset >= 0 && it.offset + it.size <= view.viewportEndOffset }
        if (always || !inView) list.animateScrollToItem(item)
    }
    // The list follows the video, but never moves under the fingers of someone who is typing.
    LaunchedEffect(litId) { if (!isTyping) show(litId, always = false) }
    // The chosen line goes to the top, so that all of its buttons can be seen.
    LaunchedEffect(chosen, isTyping, lines.size) { show(chosen, always = true) }

    LazyColumn(
        state = list, verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 8.dp),
        modifier = Modifier.fillMaxSize().testTag("caption_list")
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolActionChip(Icons.Rounded.Add, stringResource(R.string.captions_type), {
                    chosen?.let(calls::finish)
                    val id = calls.add()
                    chosen = id
                    fresh = id
                }, Modifier.testTag("caption_add"))
                ToolActionChip(Icons.Rounded.FileOpen, stringResource(R.string.captions_import), calls::importFile, Modifier.testTag("caption_import"))
                ToolActionChip(Icons.Rounded.Mic, stringResource(if (listening) R.string.text_listening else R.string.text_dictate), calls::speak)
                ToolActionChip(Icons.Rounded.TouchApp, stringResource(R.string.captions_tap_along), {
                    calls.pause()
                    onTapAlong()
                }, Modifier.testTag("caption_tap_along"))
                if (lines.isNotEmpty()) ToolActionChip(
                    Icons.Rounded.SaveAlt, stringResource(R.string.captions_save), calls::save, Modifier.testTag("caption_save")
                )
            }
        }
        if (lines.isEmpty()) item {
            Text(
                stringResource(R.string.captions_empty), style = MaterialTheme.typography.bodyLarge, color = TextSecondary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
        itemsIndexed(lines, key = { _, line -> line.id }) { index, line ->
            Box(Modifier.padding(horizontal = 12.dp)) {
                CaptionRow(
                    line, isLit = line.id == litId, isChosen = line.id == chosen, isLast = index == lines.lastIndex,
                    wantsKeyboard = line.id == fresh, onKeyboardGiven = { fresh = null },
                    position = position, calls = calls
                ) {
                    chosen = line.id
                    calls.pause()
                    calls.seek(line.startMs)
                }
            }
        }
    }
}

/** "1:05.3": minutes, seconds and tenths. */
internal fun captionTime(ms: Long): String = "%d:%02d.%d".format(ms / 60_000, ms / 1000 % 60, ms / 100 % 10)

private const val NudgeMs = 100L

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CaptionRow(
    line: CaptionItem, isLit: Boolean, isChosen: Boolean, isLast: Boolean, wantsKeyboard: Boolean, onKeyboardGiven: () -> Unit,
    position: State<Long>, calls: CaptionCalls, onChoose: () -> Unit
) {
    var field by remember { mutableStateOf(TextFieldValue(line.text, TextRange(line.text.length))) }
    // What was typed comes back from the project a moment later; anything else that comes is an undo or a cut.
    val sent = remember { ArrayDeque<String>() }
    var seen by remember { mutableStateOf(line.text) }
    if (seen != line.text) {
        seen = line.text
        val echo = sent.indexOf(line.text)
        if (echo >= 0) repeat(echo + 1) { sent.removeFirst() }
        else {
            sent.clear()
            field = TextFieldValue(line.text, TextRange(line.text.length))
        }
    }
    val shape = RoundedCornerShape(16.dp)
    val ink = if (isLit) Ink else TextPrimary
    val words = MaterialTheme.typography.bodyLarge.copy(color = ink, textDirection = TextDirection.Content)
    val description = stringResource(R.string.captions_line, captionTime(line.startMs))
    Column(
        Modifier.fillMaxWidth().clip(shape).background(StudioSurfaceHigh)
            .border(2.dp, if (isChosen) Color.White else Color.Transparent, shape)
    ) {
        Row(
            Modifier.fillMaxWidth().background(if (isLit) Color.White else Color.Transparent).clickable(onClick = onChoose)
                .heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("caption_row_${line.id}").semantics { selected = isLit },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                captionTime(line.startMs), style = MaterialTheme.typography.labelMedium.copy(textDirection = TextDirection.Ltr),
                color = if (isLit) Ink.copy(alpha = 0.7f) else TextSecondary, modifier = Modifier.widthIn(min = 52.dp)
            )
            if (isChosen) {
                val focus = remember { FocusRequester() }
                var hadFocus by remember { mutableStateOf(false) }
                LaunchedEffect(wantsKeyboard) {
                    if (wantsKeyboard) {
                        focus.requestFocus()
                        onKeyboardGiven()
                    }
                }
                BasicTextField(
                    field, {
                        val changed = it.text != field.text
                        field = it
                        if (changed) {
                            sent.addLast(it.text)
                            calls.type(line.id, it.text)
                        }
                    },
                    textStyle = words, cursorBrush = SolidColor(ink),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.weight(1f).focusRequester(focus).onFocusChanged {
                        if (it.isFocused) calls.pause() else if (hadFocus) calls.endTyping(line.id)
                        hadFocus = it.isFocused
                    }.semantics { contentDescription = description }.testTag("caption_words"),
                    decorationBox = { inner ->
                        if (field.text.isEmpty()) Text(stringResource(R.string.text_caption_hint), style = words.copy(color = ink.copy(alpha = 0.6f)))
                        inner()
                    }
                )
            } else {
                Text(
                    line.text.ifBlank { stringResource(R.string.text_caption_hint) }, style = words,
                    color = if (line.text.isBlank()) ink.copy(alpha = 0.6f) else ink, modifier = Modifier.weight(1f)
                )
            }
        }
        if (isChosen) Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            EdgeControls(line, TrimEdge.START, position, calls)
            EdgeControls(line, TrimEdge.END, position, calls)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolActionChip(Icons.Rounded.ContentCut, stringResource(R.string.captions_split), {
                    calls.split(line.id, field.selection.start)
                }, Modifier.testTag("caption_split"))
                if (!isLast) ToolActionChip(
                    Icons.Rounded.VerticalAlignBottom, stringResource(R.string.captions_join), { calls.join(line.id) }, Modifier.testTag("caption_join")
                )
                GlassButton(
                    Icons.Rounded.DeleteOutline, stringResource(R.string.captions_delete), { calls.delete(line.id) }, Modifier.testTag("caption_delete")
                )
            }
        }
    }
}

/** Where the line starts or ends: a little earlier or later, or right where the video is. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EdgeControls(line: CaptionItem, edge: TrimEdge, position: State<Long>, calls: CaptionCalls) {
    val isStart = edge == TrimEdge.START
    val at = if (isStart) line.startMs else line.endMs
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(if (isStart) R.string.captions_start else R.string.captions_end),
                style = MaterialTheme.typography.labelLarge, color = TextSecondary, modifier = Modifier.widthIn(min = 40.dp)
            )
            GlassButton(
                Icons.Rounded.Remove, stringResource(if (isStart) R.string.captions_start_earlier else R.string.captions_end_earlier),
                { calls.setEdge(line.id, edge, at - NudgeMs) }, Modifier.testTag("caption_${edge.name.lowercase()}_earlier")
            )
            Text(
                captionTime(at), style = MaterialTheme.typography.titleSmall.copy(textDirection = TextDirection.Ltr), color = TextPrimary,
                modifier = Modifier.widthIn(min = 52.dp)
            )
            GlassButton(
                Icons.Rounded.Add, stringResource(if (isStart) R.string.captions_start_later else R.string.captions_end_later),
                { calls.setEdge(line.id, edge, at + NudgeMs) }, Modifier.testTag("caption_${edge.name.lowercase()}_later")
            )
        }
        val here = stringResource(if (isStart) R.string.captions_start_here else R.string.captions_end_here)
        Box(
            Modifier.press { calls.setEdge(line.id, edge, position.value) }.background(Glass, CircleShape)
                .heightIn(min = 48.dp).widthIn(min = 48.dp).padding(horizontal = 14.dp)
                .testTag("caption_${edge.name.lowercase()}_here").semantics { contentDescription = here },
            contentAlignment = Alignment.Center
        ) { Text(stringResource(R.string.captions_here), style = MaterialTheme.typography.labelLarge, color = TextPrimary) }
    }
}
