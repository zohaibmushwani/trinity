package com.trinity.sample.data.repository

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.IOException

object Gallery {
    /** Copies a finished video to Movies/Trinity. Returns false if the phone refused. */
    fun addVideo(context: Context, file: File): Boolean {
        val resolver = context.contentResolver
        val isScoped = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (isScoped) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Trinity")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val uri = runCatching { resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) }.getOrNull() ?: return false
        return runCatching {
            val output = resolver.openOutputStream(uri) ?: throw IOException("No output")
            output.use { out -> file.inputStream().use { it.copyTo(out) } }
            if (isScoped) resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
            true
        }.getOrElse {
            // Do not leave an empty entry in the gallery.
            runCatching { resolver.delete(uri, null, null) }
            false
        }
    }
}
