package com.trinity.sample.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinity.sample.camera.FaceStatus
import com.trinity.sample.camera.LiveFaceStage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/** The effects on faces for the record screen. The camera makes a new stage when its drawing starts again; the panel follows the newest. */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun rememberFaceTools(): FaceTools {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        val newest = MutableStateFlow<LiveFaceStage?>(null)
        val status = newest.flatMapLatest { it?.status ?: flowOf(FaceStatus.OFF) }
        FaceTools({ LiveFaceStage(context).also { newest.value = it } }) { look, _, isSmall, onChange ->
            val seen by status.collectAsStateWithLifecycle(FaceStatus.OFF)
            FaceEffectsPanel(look, seen, onChange, isSmall = isSmall)
        }
    }
}
