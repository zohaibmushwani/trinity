package com.trinity.sample.ui.components

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.trinity.sample.R
import com.trinity.sample.data.model.Platform
import java.io.File

/** Opens the phone's list of apps to send a saved video to. */
fun shareVideo(context: Context, path: String) = open(context, path) { uri ->
    Intent.createChooser(send(uri), context.getString(R.string.action_share_video))
}

/** The installed app of [place] that takes videos, or null. Every app asked for is listed in the manifest. */
fun appFor(context: Context, place: Platform): String? = place.packages.firstOrNull { name ->
    send(null).setPackage(name).resolveActivity(context.packageManager) != null
}

/** Opens a saved video in the app of [place]. Returns false if that app is not there. */
fun sendTo(context: Context, path: String, place: Platform): Boolean {
    val app = appFor(context, place) ?: return false
    return open(context, path) { uri -> send(uri).setPackage(app) }
}

private fun send(uri: Uri?) = Intent(Intent.ACTION_SEND).apply {
    type = "video/mp4"
    if (uri != null) {
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}

/** Plays a saved video in the phone's own player. */
fun watchVideo(context: Context, path: String) = open(context, path) { uri ->
    Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}

private fun open(context: Context, path: String, intent: (Uri) -> Intent): Boolean = runCatching {
    context.startActivity(intent(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))))
}.isSuccess
