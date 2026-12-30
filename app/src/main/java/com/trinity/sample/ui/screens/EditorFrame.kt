package com.trinity.sample.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.trinity.sample.R
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.repository.MediaUtils
import com.trinity.sample.domain.engine.Joins
import com.trinity.sample.ui.components.GlassButton
import com.trinity.sample.ui.components.MiniTimeline
import com.trinity.sample.ui.components.press
import com.trinity.sample.ui.components.spotlight
import com.trinity.sample.ui.theme.GlassEdge
import com.trinity.sample.ui.theme.Ink
import com.trinity.sample.ui.theme.Smoke
import com.trinity.sample.ui.theme.StudioDock
import com.trinity.sample.ui.theme.TextPrimary
import com.trinity.sample.ui.theme.TextSecondary
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How the editor uses the window. */
internal enum class FrameMode {
    /** One thing under the other, for phones held upright. */
    TALL,
    /** The video beside the tools, for wide windows. */
    SIDE,
    /** Only the video. */
    FULL
}

/**
 * Places the four parts of the editor. The parts stay the same when [mode] changes, so turning the
 * phone or filling the screen only resizes the player and never starts it again.
 */
@Composable
internal fun StudioFrame(
    mode: FrameMode, videoAspect: Float, modifier: Modifier = Modifier,
    top: @Composable () -> Unit, preview: @Composable () -> Unit, controls: @Composable () -> Unit, lower: @Composable () -> Unit
) {
    Layout(listOf(top, preview, controls, lower), modifier) { (tops, previews, controlParts, lowers), limits ->
        val width = limits.maxWidth
        val height = limits.maxHeight
        if (mode == FrameMode.FULL) {
            val video = previews.map { it.measure(Constraints.fixed(width, height)) }
            return@Layout layout(width, height) { video.forEach { it.place(0, 0) } }
        }
        // A tall video needs little width, so the tools get the rest.
        val videoWidth = if (mode == FrameMode.TALL) width
        else ((height * videoAspect).roundToInt() + 32.dp.roundToPx()).coerceIn((width * 0.3f).roundToInt(), (width * 0.48f).roundToInt())
        val toolWidth = if (mode == FrameMode.TALL) width else width - videoWidth
        val part = Constraints(minWidth = toolWidth, maxWidth = toolWidth, maxHeight = height)
        val topPart = tops.map { it.measure(part) }
        val controlPart = controlParts.map { it.measure(part) }
        val topHeight = topPart.maxOfOrNull { it.height } ?: 0
        val controlHeight = controlPart.maxOfOrNull { it.height } ?: 0
        val room = (height - topHeight - controlHeight).coerceAtLeast(0)
        val lowerPart = lowers.map { it.measure(part.copy(maxHeight = room)) }
        val lowerHeight = lowerPart.maxOfOrNull { it.height } ?: 0
        val videoHeight = if (mode == FrameMode.TALL) (room - lowerHeight).coerceAtLeast(0) else height
        val video = previews.map { it.measure(Constraints.fixed(videoWidth, videoHeight)) }
        layout(width, height) {
            val x = if (mode == FrameMode.TALL) 0 else videoWidth
            topPart.forEach { it.placeRelative(x, 0) }
            video.forEach { it.placeRelative(0, if (mode == FrameMode.TALL) topHeight else 0) }
            controlPart.forEach { it.placeRelative(x, height - lowerHeight - controlHeight) }
            lowerPart.forEach { it.placeRelative(x, height - lowerHeight) }
        }
    }
}

/**
 * The sheet of a tool. It closes with the tick, with back, or by pulling it down. With [isLow] it is
 * only as high as what is in it, which leaves the most for the video while the keyboard is open.
 */
@Composable
internal fun PanelSheet(panel: EditorPanel, modifier: Modifier, onOpenPanel: (EditorPanel?) -> Unit, isLow: Boolean = false, content: @Composable (EditorPanel) -> Unit) {
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val scope = rememberCoroutineScope()
    val pulled = remember { Animatable(0f) }
    val enough = with(LocalDensity.current) { 72.dp.toPx() }
    val close by rememberUpdatedState { onOpenPanel(null) }
    suspend fun letGo(speed: Float) {
        if (pulled.value > enough || pulled.value > 0f && speed > enough * 12) close()
        else pulled.animateTo(0f)
    }
    val pull = rememberDraggableState { by -> scope.launch { pulled.snapTo((pulled.value + by).coerceAtLeast(0f)) } }
    // Pulling on the content works too, once it is scrolled to its top.
    val nested = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (pulled.value <= 0f || available.y >= 0f) return Offset.Zero
                val used = maxOf(available.y, -pulled.value)
                scope.launch { pulled.snapTo(pulled.value + used) }
                return Offset(0f, used)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y <= 0f || source != NestedScrollSource.UserInput) return Offset.Zero
                scope.launch { pulled.snapTo(pulled.value + available.y) }
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pulled.value <= 0f) return Velocity.Zero
                letGo(available.y)
                return available
            }
        }
    }
    Box(modifier.spotlight("panel_${panel.name.lowercase()}"), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.offset { IntOffset(0, pulled.value.roundToInt()) }.widthIn(max = 720.dp)
                .then(if (isLow) Modifier.fillMaxWidth() else Modifier.fillMaxSize()).padding(horizontal = 8.dp)
                .background(StudioDock.copy(alpha = 0.94f), shape)
                .border(1.dp, Brush.verticalGradient(listOf(GlassEdge, Color.Transparent)), shape).nestedScroll(nested)
        ) {
            // The title panel has its words where others have their name.
            if (panel == EditorPanel.TEXT) return@Column content(panel)
            Box(Modifier.fillMaxWidth().draggable(pull, Orientation.Vertical, onDragStopped = { letGo(it) }).testTag("panel_handle")) {
                Box(Modifier.align(Alignment.TopCenter).padding(top = 7.dp).size(36.dp, 4.dp).background(Color.White.copy(alpha = 0.35f), CircleShape))
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(panel.title), style = MaterialTheme.typography.titleLarge, color = TextPrimary, modifier = Modifier.weight(1f))
                    Box(Modifier.size(48.dp).press { onOpenPanel(null) }.testTag("panel_done"), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(40.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Check, stringResource(R.string.action_done), tint = Ink, modifier = Modifier.size(24.dp))
                        }
                    }
                }
            }
            // Stickers and captions have a list of their own, which scrolls by itself.
            if (panel == EditorPanel.STICKERS || panel == EditorPanel.CAPTION) Box(Modifier.weight(1f)) { content(panel) }
            else Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { content(panel) }
        }
    }
}

/** Hides the bars of the phone, and turns it for a wide video. Leaving puts everything back. */
@Composable
internal fun FullScreenWindow(videoAspect: Float) {
    val view = LocalView.current
    DisposableEffect(videoAspect > WIDE_VIDEO) {
        val activity = view.context.activity()
        val before = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val bars = activity?.let { WindowCompat.getInsetsController(it.window, view) }
        bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars?.hide(WindowInsetsCompat.Type.systemBars())
        if (videoAspect > WIDE_VIDEO) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            bars?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = before
        }
    }
}

private const val WIDE_VIDEO = 1.2f
private const val CONTROLS_MS = 2600L

private tailrec fun Context.activity(): Activity? = this as? Activity ?: (this as? ContextWrapper)?.baseContext?.activity()

/** Over the video that fills the screen. A tap shows the controls or puts them away; they leave by themselves while it plays. */
@Composable
internal fun BoxScope.FullScreenControls(
    project: EditorSnapshot, position: State<Long>, isPlaying: Boolean, onPlayPause: () -> Unit, onSeek: (Long) -> Unit, onClose: () -> Unit
) {
    var isShown by remember { mutableStateOf(true) }
    var touches by remember { mutableStateOf(0) }
    LaunchedEffect(isShown, isPlaying, touches) {
        if (isShown && isPlaying) {
            delay(CONTROLS_MS)
            isShown = false
        }
    }
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { isShown = !isShown } }.testTag("full_screen"))
    AnimatedVisibility(isShown, Modifier.fillMaxSize(), enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            GlassButton(
                Icons.Rounded.FullscreenExit, stringResource(R.string.full_screen_leave), onClose,
                Modifier.align(Alignment.TopEnd).padding(12.dp).testTag("full_screen_close"), fill = Smoke
            )
            Column(
                Modifier.align(Alignment.BottomCenter).widthIn(max = 640.dp).fillMaxWidth().padding(12.dp)
                    .background(Smoke, RoundedCornerShape(28.dp)).padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val total = project.totalDurationMs
                fun go(ms: Long) {
                    touches++
                    onSeek(ms.coerceIn(0L, total))
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (LocalDensity.current.fontScale > 1.15f) 6.dp else 14.dp)) {
                    val cuts = remember(project.clips) { listOf(0L) + Joins.of(project.clips).map { it.atMs } + total }
                    Text(MediaUtils.formatCompactDuration(position.value), style = MaterialTheme.typography.labelLarge, color = TextPrimary, softWrap = false, modifier = Modifier.weight(1f))
                    // Android does not turn these two around by itself.
                    val turn = Modifier.scale(if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f, 1f)
                    GlassButton(Icons.Rounded.SkipPrevious, stringResource(R.string.cut_previous), { go(cuts.last { it < maxOf(position.value - 400, 1L) }) }, turn)
                    Box(
                        Modifier.size(60.dp).press {
                            touches++
                            onPlayPause()
                        }.background(Color.White, CircleShape).testTag("full_screen_play"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, stringResource(if (isPlaying) R.string.pause else R.string.play),
                            tint = Ink, modifier = Modifier.size(36.dp)
                        )
                    }
                    GlassButton(Icons.Rounded.SkipNext, stringResource(R.string.cut_next), { go(cuts.firstOrNull { it > position.value } ?: total) }, turn)
                    Text(
                        MediaUtils.formatCompactDuration(total), style = MaterialTheme.typography.labelLarge, color = TextSecondary, textAlign = TextAlign.End,
                        softWrap = false, modifier = Modifier.weight(1f)
                    )
                }
                ScrubBar(project, position, ::go)
            }
        }
    }
}

/** The whole project drawn small, with the playhead on it. */
@Composable
private fun ScrubBar(project: EditorSnapshot, position: State<Long>, onSeek: (Long) -> Unit) {
    val total = project.totalDurationMs.coerceAtLeast(1L)
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val seek by rememberUpdatedState(onSeek)
    val label = stringResource(R.string.full_screen_position)
    Box(
        Modifier.fillMaxWidth().height(52.dp)
            .pointerInput(total, isRtl) {
                fun at(x: Float) = seek(((if (isRtl) size.width - x else x) / size.width * total).toLong())
                detectTapGestures { at(it.x) }
            }
            .pointerInput(total, isRtl) {
                fun at(x: Float) = seek(((if (isRtl) size.width - x else x) / size.width * total).toLong())
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    at(change.position.x)
                }
            }
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(position.value.toFloat() / total, 0f..1f)
                setProgress { seek((it * total).toLong()); true }
            }.testTag("full_screen_scrub"),
        contentAlignment = Alignment.Center
    ) {
        MiniTimeline(project)
        Canvas(Modifier.fillMaxSize()) {
            val x = (position.value.toFloat() / total).coerceIn(0f, 1f).let { if (isRtl) 1f - it else it } * size.width
            drawLine(Color.White, Offset(x, 6.dp.toPx()), Offset(x, size.height - 6.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
            drawCircle(Color.White, 7.dp.toPx(), Offset(x, 8.dp.toPx()))
        }
    }
}
