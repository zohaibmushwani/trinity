package com.trinity.sample.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trinity.sample.R
import com.trinity.sample.domain.engine.CaptionEdits
import com.trinity.sample.ui.components.BigButton
import com.trinity.sample.ui.theme.Fill
import com.trinity.sample.ui.theme.StudioSurfaceHigh
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary

/** After undoing a tap the video goes back this far, so that the moment can be heard again. */
private const val BackMs = 2000L

/**
 * Timing by ear: the words are pasted, one line each, and then the screen is tapped once as each
 * line is said. All of them are added together, as one undo step.
 */
@Composable
internal fun TapAlong(
    position: State<Long>, totalMs: Long, calls: CaptionCalls, firstText: String = "", firstTaps: List<Long>? = null, onClose: () -> Unit
) {
    var text by rememberSaveable { mutableStateOf(firstText) }
    /** Null while the words are still being written. */
    var taps by remember { mutableStateOf(firstTaps) }
    val lines = remember(text) { CaptionEdits.pastedLines(text) }
    var added by remember { mutableStateOf(false) }
    val finish by rememberUpdatedState {
        if (!added) {
            added = true
            calls.addTapped(CaptionEdits.tapped(lines, taps.orEmpty(), totalMs))
        }
    }
    // Closing the panel half way keeps what was tapped.
    DisposableEffect(Unit) { onDispose { finish() } }
    val done = {
        calls.pause()
        finish()
        onClose()
    }

    val now = taps
    if (now == null) {
        Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val hint = stringResource(R.string.captions_paste_hint)
            val words = MaterialTheme.typography.bodyLarge.copy(color = TextPrimary, textDirection = TextDirection.Content)
            BasicTextField(
                text, { text = it }, textStyle = words, cursorBrush = SolidColor(TextPrimary),
                modifier = Modifier.fillMaxWidth().weight(1f).background(StudioSurfaceHigh, RoundedCornerShape(16.dp))
                    .testTag("tap_along_words").semantics { contentDescription = hint },
                decorationBox = { field ->
                    Box(Modifier.fillMaxSize().padding(14.dp)) {
                        if (text.isEmpty()) Text(hint, style = words.copy(color = TextSecondary))
                        field()
                    }
                }
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ToolActionChip(Icons.Rounded.Close, stringResource(R.string.captions_cancel), onClose)
                BigButton(
                    stringResource(R.string.captions_start_tapping), {
                        taps = emptyList()
                        // From the start again when the video is already at its end.
                        calls.playFrom(if (position.value >= totalMs - BackMs) 0L else position.value)
                    }, Modifier.weight(1f).testTag("tap_along_start"), icon = Icons.Rounded.PlayArrow,
                    enabled = lines.isNotEmpty() && totalMs > 0, height = 48.dp
                )
            }
        }
        return
    }

    val count = now.size
    val current = lines.getOrNull(count - 1)
    val next = lines.getOrNull(count)
    val tap = {
        val at = position.value
        // Read afresh: two quick taps can come before the screen is drawn again.
        val before = taps.orEmpty()
        if (before.size <= lines.size && (before.isEmpty() || at >= before.last() + CaptionEdits.TAP_GAP_MS)) {
            taps = before + at
            // One tap more than there are lines: the last line has ended.
            if (before.size == lines.size) done()
        }
    }
    Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(
                current ?: next.orEmpty(), style = MaterialTheme.typography.titleLarge.copy(textDirection = TextDirection.Content),
                color = TextPrimary, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            // Before the first tap the large line is already the next one.
            val number = maxOf(count, 1).coerceAtMost(lines.size)
            Text(
                if (current != null && next != null) stringResource(R.string.captions_tap_then, number, lines.size, next)
                else stringResource(R.string.captions_tap_count, number, lines.size),
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                color = TextSecondary, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        val label = stringResource(
            when {
                current == null -> R.string.captions_tap_first
                next == null -> R.string.captions_tap_end
                else -> R.string.captions_tap_next
            }
        )
        val press by rememberUpdatedState(tap)
        // Answers as the finger lands, not as it leaves: the timing is the point.
        Box(
            Modifier.fillMaxWidth().heightIn(min = 76.dp).background(Fill.Rose, RoundedCornerShape(24.dp)).testTag("tap_along_tap")
                .pointerInput(Unit) { detectTapGestures(onPress = { press() }) }
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    onClick { press(); true }
                }.padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) { Text(label, style = MaterialTheme.typography.titleLarge, color = TextPrimary, textAlign = TextAlign.Center) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            if (count > 0) ToolActionChip(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.captions_tap_undo), {
                val removed = now.last()
                taps = now.dropLast(1)
                calls.playFrom((removed - BackMs).coerceAtLeast(now.getOrNull(count - 2) ?: 0L))
            }, Modifier.testTag("tap_along_undo")) else ToolActionChip(Icons.Rounded.Close, stringResource(R.string.captions_cancel), {
                calls.pause()
                onClose()
            })
            ToolActionChip(Icons.Rounded.Check, stringResource(R.string.captions_tap_done), done, Modifier.testTag("tap_along_done"))
        }
    }
}
