package com.trinity.sample.data.repository

import android.content.Context
import android.content.res.AssetFileDescriptor
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Music or an effect that comes with the app. [wave] is its shape in a few bars, 0..1. */
data class BundledSound(
    val id: String = "", val group: String = "", val ms: Long = 0L, val repeats: Boolean = false, val wave: List<Float> = emptyList()
) {
    val isMusic: Boolean get() = group == "music"
}

/** The sounds made by tools/make_sounds.py. */
object BundledSounds {
    private const val FOLDER = "sounds"

    suspend fun list(context: Context): List<BundledSound> = withContext(Dispatchers.IO) {
        val type = object : TypeToken<List<BundledSound>>() {}.type
        runCatching { context.assets.open("$FOLDER/index.json").bufferedReader().use { Gson().fromJson<List<BundledSound>>(it, type) } }.getOrNull().orEmpty()
    }

    fun open(context: Context, id: String): AssetFileDescriptor = context.assets.openFd("$FOLDER/$id.ogg")

    /** The sound as a file that projects can point to, or null when there is no space for it. */
    suspend fun file(context: Context, id: String): String? = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, FOLDER).apply { mkdirs() }
        val target = File(dir, "$id.ogg")
        if (target.length() > 0) return@withContext target.path
        val part = File(dir, "$id.part")
        runCatching {
            context.assets.open("$FOLDER/$id.ogg").use { from -> part.outputStream().use { from.copyTo(it) } }
            check(part.renameTo(target))
            target.path
        }.onFailure { part.delete() }.getOrNull()
    }
}
