package com.trinity.sample.ui.components

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.trinity.sample.R
import java.io.File

/** Opens the phone's list of apps to send a saved video to. */
fun shareVideo(context: Context, path: String) = open(context, path) { uri ->
    val share = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    Intent.createChooser(share, context.getString(R.string.action_share_video))
}

/** Plays a saved video in the phone's own player. */
fun watchVideo(context: Context, path: String) = open(context, path) { uri ->
    Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/mp4").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}

private fun open(context: Context, path: String, intent: (Uri) -> Intent): Boolean = runCatching {
    context.startActivity(intent(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))))
}.isSuccess
