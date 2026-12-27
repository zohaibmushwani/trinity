package com.trinity.sample.data.repository

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.IOException

object Gallery {
    /** Android 9 and older let an app add to the gallery only with this permission. */
    fun needsPermission(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
        context.checkCallingOrSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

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
            } else {
                @Suppress("DEPRECATION")
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "Trinity")
                dir.mkdirs()
                @Suppress("DEPRECATION")
                put(MediaStore.Video.Media.DATA, freeFile(dir, file.nameWithoutExtension).path)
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

/** A video file in [dir] named after [title], with a number when that name is taken. */
fun freeFile(dir: File, title: String): File {
    val name = title.map { if (it.isISOControl() || it in "/\\:*?\"<>|") ' ' else it }.joinToString("")
        .replace(Regex("\\s+"), " ").trim(' ', '.').take(40).trim().ifEmpty { "Trinity" }
    return generateSequence(1) { it + 1 }.map { File(dir, if (it == 1) "$name.mp4" else "$name $it.mp4") }.first { !it.exists() }
}
