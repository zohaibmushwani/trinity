package com.trinity.sample.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import com.trinity.sample.data.model.FilterGroup
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.engine.CubeLut
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Filters the user added from .cube files. Each is kept as a colour table, like those of the app. */
class OwnFilters(private val context: Context) {
    private val dir get() = File(context.filesDir, "luts")

    fun list(): List<FilterPreset> = dir.listFiles { file -> file.extension == "png" }.orEmpty()
        .sortedBy { it.lastModified() }.map(::preset)

    /** Null if the file is not a colour table that can be read. */
    suspend fun add(uri: Uri): FilterPreset? = withContext(Dispatchers.IO) {
        runCatching {
            val table = context.contentResolver.openInputStream(uri)!!.bufferedReader().useLines(CubeLut::read) ?: return@runCatching null
            val name = fileName(uri).substringBeforeLast('.').replace(Regex("[^\\p{L}\\p{M}\\p{N} _-]"), " ").trim().take(40).ifBlank { "LUT" }
            dir.mkdirs()
            // The end keeps two files with one name apart.
            val file = File(dir, "$name$MARK${UUID.randomUUID().toString().take(8)}.png")
            val part = File(dir, "${file.name}.part")
            val bitmap = Bitmap.createBitmap(table, CubeLut.SIDE, CubeLut.SIDE, Bitmap.Config.ARGB_8888)
            part.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            if (part.renameTo(file)) preset(file) else null
        }.getOrNull()
    }

    suspend fun delete(filter: FilterPreset) = withContext(Dispatchers.IO) {
        if (filter.group == FilterGroup.OWN) filter.lutAssetPath?.let { File(it).delete() }
    }

    private fun preset(file: File) = FilterPreset(
        id = "own:${file.name}", name = file.nameWithoutExtension.substringBeforeLast(MARK), folderName = "",
        lutAssetPath = file.absolutePath, group = FilterGroup.OWN
    )

    private fun fileName(uri: Uri): String =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: uri.lastPathSegment.orEmpty()

    private companion object {
        const val MARK = "~"
    }
}
