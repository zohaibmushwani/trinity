package com.trinity.sample.engine

import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.trinity.sample.R
import com.trinity.sample.data.repository.ExportResult
import com.trinity.sample.data.repository.Gallery
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Saving on a real phone: files, the gallery, staying awake and the notification. */
class PhoneSaveTools(private val context: Context, private val exporter: ProjectExporter) : SaveTools {
    /** Holds the project and title while a save runs. If it is there when the app starts, the app was closed in the middle. */
    private val marker = File(context.filesDir, "saving.txt")
    private var wakeLock: PowerManager.WakeLock? = null

    override suspend fun leftover(): Pair<String, String>? = withContext(Dispatchers.IO) {
        exporter.cleanUp()
        val lines = runCatching { marker.readLines() }.getOrNull()
        marker.delete()
        lines?.takeIf { it.size >= 2 }?.let { it[0] to it[1] }
    }

    override suspend fun problem(request: SaveRequest): String? = exporter.spaceProblem(
        request.outputs.first().project,
        request.outputs.map { SizeEstimate.bytes(it.project, it.profile, request.part) },
        request.outputs.any { it.profile.saveCopyToGallery }
    )

    override suspend fun make(request: SaveRequest, output: SaveOutput, onProgress: (Float) -> Unit): Result<ExportResult> =
        exporter.export(output.project, output.title, request.filters, output.profile, request.part, onProgress)

    override suspend fun addCover(request: SaveRequest, output: SaveOutput, result: ExportResult): Boolean {
        val cover = output.project.cover ?: return false
        if (!output.profile.saveCopyToGallery) return false
        // A cover that fails must not spoil a video that is saved.
        return try {
            val picture = StillRenderer.cover(context, output.project, request.filters, cover, COVER_SIDE) ?: return false
            withContext(Dispatchers.IO) { Gallery.addPicture(context, picture, File(result.outputPath).nameWithoutExtension) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    override fun onStart(request: SaveRequest) {
        runCatching { marker.writeText("${request.projectId}\n${request.title.replace('\n', ' ')}") }
        // Keeps the processor going with the screen off. The limit is only for the case that something goes badly wrong.
        wakeLock = context.getSystemService(PowerManager::class.java)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "trinity:save")?.apply { acquire(LONGEST_MS) }
        // Without the service the save still runs, but Android may stop it once the app is in the background.
        runCatching { ContextCompat.startForegroundService(context, Intent(context, SaveService::class.java)) }
    }

    override fun onEnd() {
        marker.delete()
        wakeLock?.let { if (it.isHeld) runCatching { it.release() } }
        wakeLock = null
    }

    override fun unknownProblem(): String = context.getString(R.string.message_export_failed)
    override fun cutShort(title: String): String = context.getString(R.string.save_cut_short, title)
    override fun nowMs(): Long = SystemClock.elapsedRealtime()

    private companion object {
        const val COVER_SIDE = 1080
        const val LONGEST_MS = 6 * 60 * 60 * 1000L
    }
}
