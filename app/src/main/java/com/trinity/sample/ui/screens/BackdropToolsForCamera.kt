package com.trinity.sample.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trinity.sample.R
import com.trinity.sample.camera.BackdropStage
import com.trinity.sample.camera.BackdropStatus
import com.trinity.sample.camera.LiveBackdropStage
import com.trinity.sample.camera.MediaPipePersonFinder
import com.trinity.sample.camera.PersonCut
import com.trinity.sample.engine.MediaImages
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext

/** What can be done with the room behind the person. */
class BackdropTools(
    val newStage: () -> BackdropStage,
    val status: Flow<BackdropStatus>,
    /** The person in a picture of the camera with nothing around, for the choices. Null if there is nobody. */
    val cutOut: suspend (Bitmap) -> Bitmap?,
    /** Keeps a copy of a photo for as long as it is the backdrop. Null if it cannot be read. */
    val keepPhoto: suspend (Uri) -> String?
)

/** For the record screen. The camera makes a new stage when its drawing starts again; the panel follows the newest. */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun rememberBackdropTools(): BackdropTools {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        val newest = MutableStateFlow<LiveBackdropStage?>(null)
        BackdropTools(
            { LiveBackdropStage(context).also { newest.value = it } }, newest.flatMapLatest { it?.status ?: flowOf(BackdropStatus.OFF) },
            { picture -> withContext(Dispatchers.Default) { runCatching { PersonCut.of(picture) { MediaPipePersonFinder(context) } }.getOrNull() } },
            { uri -> withContext(Dispatchers.IO) { keepBackdropPhoto(context, uri) } }
        )
    }
}

/** The person counts on the room being hidden, so they are told when it is not, also while the choices are closed. */
@Composable
internal fun TellAboutBackdrop(tools: BackdropTools, say: (String) -> Unit) {
    val status by tools.status.collectAsStateWithLifecycle(BackdropStatus.OFF)
    val words = stringResource(R.string.backdrop_not_here)
    LaunchedEffect(status) { if (status == BackdropStatus.NOT_ON_THIS_PHONE) say(words) }
}

/** The photo itself may be deleted or taken back from the app at any time, so a copy is used. Only the newest is kept. */
internal fun keepBackdropPhoto(context: Context, uri: Uri): String? {
    val folder = File(context.filesDir, "backdrop").apply { mkdirs() }
    val file = File(folder, "${UUID.randomUUID()}.jpg")
    val isRead = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } }
        MediaImages.size(file.path) != null
    }.getOrDefault(false)
    if (!isRead) {
        file.delete()
        return null
    }
    folder.listFiles().orEmpty().filter { it != file }.forEach { it.delete() }
    return file.path
}
