package com.trinity.sample.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.gson.Gson
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.engine.StillRenderer
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The covers that users made, for the project cards. They are drawn once and kept in the cache folder. */
class CoverPictures(private val context: Context) {
    private val dir = File(context.cacheDir, "covers")
    private val lock = Mutex()

    /** Null if the project has no cover of its own or it cannot be drawn. */
    suspend fun of(project: EditorSnapshot, filters: List<FilterPreset>): Bitmap? = withContext(Dispatchers.IO) {
        val cover = project.cover ?: return@withContext null
        // A change of anything that can be seen gives a new name, and so a new picture.
        val seen = Gson().toJson(project.copy(sounds = emptyList(), voiceovers = emptyList(), beatMarkersMs = emptyList(), bgmPeaks = emptyList(), selectedClipIndex = 0))
        val file = File(dir, "${seen.hashCode().toUInt().toString(16)}_${seen.length}.jpg")
        // One at a time, because each needs a video decoder.
        lock.withLock {
            BitmapFactory.decodeFile(file.path)?.let { return@withContext it }
            val picture = StillRenderer.cover(context, project, filters, cover, SHORT_SIDE) ?: return@withContext null
            dir.mkdirs()
            dir.listFiles().orEmpty().sortedByDescending { it.lastModified() }.drop(MOST_FILES).forEach { it.delete() }
            runCatching { file.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 88, it) } }.onFailure { file.delete() }
            picture
        }
    }

    private companion object {
        const val SHORT_SIDE = 540
        const val MOST_FILES = 60
    }
}
