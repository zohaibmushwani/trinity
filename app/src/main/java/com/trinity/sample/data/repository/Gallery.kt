package com.trinity.sample.data.repository

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** Videos and covers in the phone's gallery, under Movies/Trinity and Pictures/Trinity. */
object Gallery {
    private const val FOLDER = "Trinity"
    private const val UNFINISHED = ".part"

    /** Android 9 and older let an app add to the gallery only with this permission. */
    fun needsPermission(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
        context.checkCallingOrSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

    /**
     * Copies a finished video. Returns false if the phone refused. [onProgress] gets 0..1 and may throw to
     * stop; then nothing is left in the gallery.
     */
    fun addVideo(context: Context, file: File, onProgress: (Float) -> Unit): Boolean =
        add(context, file.name, isVideo = true) { out -> file.inputStream().use { it.copyTo(out, file.length(), onProgress) } }

    /** Puts a cover next to the video, with the same name. */
    fun addPicture(context: Context, picture: Bitmap, title: String): Boolean =
        add(context, "$title.jpg", isVideo = false) { picture.compress(Bitmap.CompressFormat.JPEG, 92, it) }

    private fun add(context: Context, name: String, isVideo: Boolean, write: (OutputStream) -> Unit): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) addToStore(context, name, isVideo, write) else addAsFile(context, name, isVideo, write)
        true
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun addToStore(context: Context, name: String, isVideo: Boolean, write: (OutputStream) -> Unit) {
        val resolver = context.contentResolver
        val folder = if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime(isVideo))
            put(MediaStore.MediaColumns.RELATIVE_PATH, "$folder/$FOLDER")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection(isVideo), values) ?: throw IOException("The gallery refused")
        try {
            (resolver.openOutputStream(uri) ?: throw IOException("No output")).use(write)
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            // Do not leave an empty entry in the gallery.
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }

    /** The file gets its real name only when it is whole, so a gallery never shows half of it. */
    @Suppress("DEPRECATION")
    private fun addAsFile(context: Context, name: String, isVideo: Boolean, write: (OutputStream) -> Unit) {
        val dir = folder(isVideo).apply { mkdirs() }
        val ending = ".${name.substringAfterLast('.')}"
        val target = freeFile(dir, name.removeSuffix(ending), ending)
        val part = File(dir, "${target.name}$UNFINISHED")
        try {
            part.outputStream().use(write)
            if (!part.renameTo(target)) throw IOException("Could not store the file")
        } finally {
            part.delete()
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, target.name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime(isVideo))
            put(MediaStore.MediaColumns.DATA, target.path)
        }
        context.contentResolver.insert(collection(isVideo), values)
    }

    /** Removes copies that were cut short when the app was closed. */
    fun deleteUnfinished(context: Context) {
        for (isVideo in listOf(true, false)) runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) unfinished(context, isVideo).forEach { context.contentResolver.delete(it, null, null) }
            else if (!needsPermission(context)) folder(isVideo).listFiles { f -> f.name.endsWith(UNFINISHED) }?.forEach { it.delete() }
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun unfinished(context: Context, isVideo: Boolean): List<Uri> {
        val columns = arrayOf(MediaStore.MediaColumns._ID)
        val where = "${MediaStore.MediaColumns.IS_PENDING} = 1 AND ${MediaStore.MediaColumns.OWNER_PACKAGE_NAME} = ?"
        val values = arrayOf(context.packageName)
        val store = collection(isVideo)
        val found = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val query = Bundle().apply {
                putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, where)
                putStringArray(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, values)
                putInt(MediaStore.QUERY_ARG_MATCH_PENDING, MediaStore.MATCH_INCLUDE)
            }
            context.contentResolver.query(store, columns, query, null)
        } else {
            @Suppress("DEPRECATION")
            context.contentResolver.query(MediaStore.setIncludePending(store), columns, where, values, null)
        }
        return found?.use { rows -> generateSequence { if (rows.moveToNext()) ContentUris.withAppendedId(store, rows.getLong(0)) else null }.toList() }.orEmpty()
    }

    private fun collection(isVideo: Boolean): Uri =
        if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI

    private fun mime(isVideo: Boolean) = if (isVideo) "video/mp4" else "image/jpeg"

    @Suppress("DEPRECATION")
    private fun folder(isVideo: Boolean) =
        File(Environment.getExternalStoragePublicDirectory(if (isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES), FOLDER)

    private fun InputStream.copyTo(out: OutputStream, length: Long, onProgress: (Float) -> Unit) {
        val block = ByteArray(1 shl 18)
        var done = 0L
        while (true) {
            val count = read(block)
            if (count < 0) return
            out.write(block, 0, count)
            done += count
            onProgress(done.toFloat() / length.coerceAtLeast(1))
        }
    }
}

/** A file in [dir] named after [title], with a number when that name is taken. */
fun freeFile(dir: File, title: String, ending: String = ".mp4"): File {
    val name = title.map { if (it.isISOControl() || it in "/\\:*?\"<>|") ' ' else it }.joinToString("")
        .replace(Regex("\\s+"), " ").trim(' ', '.').take(40).trim().ifEmpty { "Trinity" }
    return generateSequence(1) { it + 1 }.map { File(dir, if (it == 1) "$name$ending" else "$name $it$ending") }.first { !it.exists() }
}
