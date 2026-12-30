package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.domain.engine.ItemKind
import com.trinity.sample.domain.engine.ItemRef
import com.trinity.sample.ui.components.Lane
import com.trinity.sample.ui.components.Timeline
import com.trinity.sample.ui.components.TimelineActions
import com.trinity.sample.ui.components.TimelineState
import com.trinity.sample.ui.theme.SoundAmber
import com.trinity.sample.ui.theme.TrinityTheme
import com.trinity.sample.ui.viewmodel.StudioUiState
import kotlin.math.abs
import kotlin.math.sin

internal val SampleProject = EditorSnapshot(
    clips = listOf(
        MediaClip(id = "c1", path = "", displayName = "Clip 1", durationMs = 5300L),
        MediaClip(id = "c2", path = "", displayName = "Clip 2", durationMs = 9000L),
        MediaClip(id = "c3", path = "", displayName = "Clip 3", durationMs = 20000L)
    ),
    textOverlays = listOf(
        TextOverlayItem(id = "t1", text = "Homemade chai", startMs = 1500L, endMs = 10500L),
        TextOverlayItem(id = "t2", text = "Pour slowly", startMs = 11500L, endMs = 19000L)
    ),
    sounds = listOf(
        SoundItem(
            id = "s1", kind = SoundKind.MUSIC, path = "", title = "Morning tabla",
            sourceDurationMs = 60000L, startMs = 0L, trimStartMs = 0L, trimEndMs = 34000L
        )
    )
)

private object NoActions : TimelineActions {
    override fun seekTo(ms: Long) = Unit
    override fun select(item: ItemRef?) = Unit
    override fun startDrag() = Unit
    override fun drag(change: (EditorSnapshot) -> EditorSnapshot) = Unit
    override fun endDrag() = Unit
    override fun onSnap() = Unit
    override fun add(lane: Lane) = Unit
    override fun openJoin(clipId: String) = Unit
}

/** The editor with a sample project and nothing playing. */
@Composable
internal fun SampleEditor(
    project: EditorSnapshot = SampleProject,
    selection: ItemRef? = null,
    panel: EditorPanel? = null,
    menu: ToolMenu = if (selection == null) ToolMenu.MAIN else ToolMenu.CLIP,
    frame: Bitmap? = null,
    isFull: Boolean = false,
    positionMs: Long = 8600L,
    state: TimelineState? = null,
    panelContent: @Composable (EditorPanel) -> Unit = {}
) {
    val position = remember { mutableLongStateOf(if (project.clips.isEmpty()) 0L else positionMs) }
    val timeline = remember { state ?: TimelineState(NoActions) }
    TrinityTheme {
        EditorLayout(
            state = StudioUiState(project = project, selection = selection, projectTitle = "Making chai", canUndo = true),
            position = position, isPlaying = false, picture = frame, isFull = isFull, panel = panel,
            onOpenPanel = {}, onBack = {}, onSave = {}, onRename = {}, onPlayPause = {}, onUndo = {}, onRedo = {}, menu = menu, onCloseMenu = {}, onTool = {},
            preview = {
                if (frame == null) Box(Modifier.fillMaxSize().background(SoundAmber))
                else Image(frame.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            },
            timeline = { modifier ->
                Timeline(
                    project, selection, { position.longValue }, timeline, timeline.actions,
                    { List(1200) { i -> 0.3f + 0.6f * abs(sin(i * 0.7f)) } }, modifier
                )
            },
            panelContent = panelContent
        )
    }
}

@Preview(name = "Small phone", widthDp = 360, heightDp = 640)
@Preview(name = "Right to left", widthDp = 360, heightDp = 640, locale = "ar")
@Preview(name = "Large text", widthDp = 360, heightDp = 640, fontScale = 1.6f)
@Composable
private fun EditorPreview() = SampleEditor()

@Preview(name = "Clip selected", widthDp = 360, heightDp = 640)
@Preview(name = "Clip selected, right to left", widthDp = 360, heightDp = 640, locale = "ar")
@Preview(name = "Clip selected, large text", widthDp = 360, heightDp = 640, fontScale = 1.6f)
@Composable
private fun ClipSelectedPreview() = SampleEditor(selection = ItemRef(ItemKind.CLIP, "c2"))
