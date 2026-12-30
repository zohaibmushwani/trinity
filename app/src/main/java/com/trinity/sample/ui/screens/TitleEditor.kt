package com.trinity.sample.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.data.model.TitleStyle
import com.trinity.sample.engine.ProjectPlayer
import com.trinity.sample.ui.viewmodel.StudioViewModel
import com.trinity.sample.ui.viewmodel.addFont
import com.trinity.sample.ui.viewmodel.changeTitle
import com.trinity.sample.ui.viewmodel.endTitleGesture
import com.trinity.sample.ui.viewmodel.finishTitle
import com.trinity.sample.ui.viewmodel.removeTitleStyle
import com.trinity.sample.ui.viewmodel.saveTitleStyle
import com.trinity.sample.ui.viewmodel.typeTitle

/** The title panel for a title of the project. */
@Composable
fun TitleEditor(item: TextOverlayItem, frame: Bitmap?, viewModel: StudioViewModel, onDone: () -> Unit) {
    val styles = viewModel.container.ownStyles
    val own by styles.all.collectAsState()
    LaunchedEffect(Unit) { styles.load() }
    val leave by rememberUpdatedState(onDone)
    val id = item.id
    val actions = remember(viewModel, id) {
        object : TitleActions {
            override fun textNow() = viewModel.uiState.value.project.textOverlays.find { it.id == id }?.text
            override fun type(text: String) = viewModel.typeTitle(id, text)
            override fun change(isDragging: Boolean, change: (TextOverlayItem) -> TextOverlayItem) = viewModel.changeTitle(id, isDragging, change)
            override fun endGesture() = viewModel.endTitleGesture(id)
            override fun saveStyle(style: TitleStyle) = viewModel.saveTitleStyle(style)
            override fun removeStyle(id: String) = viewModel.removeTitleStyle(id)
            override fun addFont(file: Uri) = viewModel.addFont(file, id)
            override fun done() = leave()
        }
    }
    // However the panel is left: Done, back, or another item.
    DisposableEffect(viewModel, id) { onDispose { viewModel.finishTitle(id) } }
    TitlePanel(item, frame, own, actions)
}

/** The title that is edited stays on screen: a paused video goes to it, a playing one plays that part again and again. */
@Composable
fun KeepTitleInView(item: TextOverlayItem, player: ProjectPlayer) {
    val start by rememberUpdatedState(item.startMs)
    val end by rememberUpdatedState(item.endMs)
    LaunchedEffect(item.id, player) {
        player.positionMs.collect { at ->
            val isPlaying = player.isPlaying.value
            if (at < start || at >= end - if (isPlaying) END_MS else 0L) {
                // The first moments can be part of a movement in which little is seen.
                val wanted = if (isPlaying) start else start + ((end - start) / 2).coerceAtMost(1000L)
                if (end - start > END_MS * 4 && wanted != at) player.seekTo(wanted)
            }
        }
    }
}

/** How long before its end a playing title starts again, so that the video does not stop at its own end. */
private const val END_MS = 80L
