package com.trinity.sample.domain.engine

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.trinity.sample.data.model.ExportedVideoItem
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.repository.MediaUtils
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface DraftRepository {
    suspend fun listDrafts(): List<ProjectDraft>
    suspend fun saveDraft(draft: ProjectDraft): Result<ProjectDraft>
    suspend fun deleteDraft(draftId: String): Result<Unit>
    suspend fun duplicateDraft(draftId: String): Result<ProjectDraft>
    suspend fun listExports(): List<ExportedVideoItem>
    suspend fun deleteExport(path: String): Boolean
}

/**
 * Atomic JSON-file draft repository stored safely in app-private storage.
 * Survives corrupted draft files gracefully without crashing the studio hub.
 */
class JsonDraftRepository(
    private val draftsDir: File,
    private val exportsDir: File
) : DraftRepository {

    constructor(context: Context) : this(
        draftsDir = File(context.filesDir, "drafts"),
        exportsDir = File(context.filesDir, "exports")
    )

    private val gson: Gson = GsonBuilder().create()

    override suspend fun listDrafts(): List<ProjectDraft> = withContext(Dispatchers.IO) {
        if (!draftsDir.exists()) return@withContext emptyList()
        draftsDir.listFiles { f -> f.extension == "json" }
            ?.mapNotNull { file ->
                runCatching {
                    val json = file.readText()
                    val obj = com.google.gson.JsonParser.parseString(json).takeIf { it.isJsonObject }?.asJsonObject
                    val hasCanvasConfig = obj?.getAsJsonObject("snapshot")?.has("canvasConfig") == true
                    val draft = gson.fromJson(json, ProjectDraft::class.java)
                    if (draft != null && draft.id.isNotBlank()) sanitizeDraft(draft, hasCanvasConfig) else null
                }.getOrNull()
            }
            ?.sortedByDescending { it.updatedAtMs }
            ?: emptyList()
    }

    @Suppress("USELESS_ELVIS", "UNNECESSARY_SAFE_CALL")
    private fun sanitizeDraft(raw: ProjectDraft, hasCanvasConfig: Boolean): ProjectDraft {
        val snap = (raw.snapshot as com.trinity.sample.data.model.EditorSnapshot?)
            ?: com.trinity.sample.data.model.EditorSnapshot()
        val legacyAspect = (snap.aspectRatio as com.trinity.sample.data.model.AspectRatioPreset?)
            ?: com.trinity.sample.data.model.AspectRatioPreset.PORTRAIT_9_16
        val rawCanvas = snap.canvasConfig as com.trinity.sample.data.model.CanvasConfig?
        val safeCanvas = if (!hasCanvasConfig || rawCanvas == null) {
            com.trinity.sample.data.model.CanvasConfig(aspectRatio = legacyAspect)
        } else {
            rawCanvas.copy(
                aspectRatio = (rawCanvas.aspectRatio as com.trinity.sample.data.model.AspectRatioPreset?) ?: legacyAspect,
                scaleMode = (rawCanvas.scaleMode as com.trinity.sample.data.model.CanvasScaleMode?)
                    ?: com.trinity.sample.data.model.CanvasScaleMode.FILL,
                backgroundColorHex = (rawCanvas.backgroundColorHex as String?) ?: "#08090C",
                blurIntensity = if (rawCanvas.blurIntensity.isFinite() && rawCanvas.blurIntensity > 0f) {
                    rawCanvas.blurIntensity.coerceIn(0.1f, 1.0f)
                } else 0.65f
            )
        }
        val safeClips = ((snap.clips as List<com.trinity.sample.data.model.MediaClip>?) ?: emptyList()).map { clip ->
            clip.copy(
                id = (clip.id as String?)?.ifBlank { UUID.randomUUID().toString() } ?: UUID.randomUUID().toString(),
                path = (clip.path as String?) ?: "",
                displayName = (clip.displayName as String?) ?: "Clip",
                speed = if (clip.speed.isFinite() && clip.speed > 0f) clip.speed.coerceIn(0.25f, 4.0f) else 1.0f,
                speedCurve = (clip.speedCurve as com.trinity.sample.data.model.SpeedCurvePreset?)
                    ?: com.trinity.sample.data.model.SpeedCurvePreset.NONE,
                keyframes = (clip.keyframes as List<com.trinity.sample.data.model.KeyframeItem>?) ?: emptyList(),
                transitionAfter = (clip.transitionAfter as com.trinity.sample.data.model.TransitionPreset?)
                    ?: com.trinity.sample.data.model.TransitionPreset.NONE,
                curvePoints = (clip.curvePoints as List<com.trinity.sample.data.model.SpeedPoint>?).orEmpty()
                    .filter { it.at.isFinite() && it.speed.isFinite() }
                    .map { it.copy(at = it.at.coerceIn(0f, 1f), speed = it.speed.coerceIn(0.25f, 4f)) }.sortedBy { it.at },
                transitionMs = clip.transitionMs.coerceAtLeast(0L),
                curveFrom = if (clip.curveTo > clip.curveFrom) clip.curveFrom else 0f,
                curveTo = if (clip.curveTo > clip.curveFrom) clip.curveTo else 1f,
                volume = if (clip.volume.isFinite() && clip.volume >= 0f) clip.volume.coerceIn(0f, 2f) else 1.0f,
                fadeInMs = clip.fadeInMs.coerceAtLeast(0L),
                fadeOutMs = clip.fadeOutMs.coerceAtLeast(0L)
            )
        }
        val safeEffects = ((snap.appliedEffects as List<com.trinity.sample.data.model.EffectSegment>?) ?: emptyList()).mapNotNull { seg ->
            val preset = seg.preset as com.trinity.sample.data.model.EffectPreset? ?: return@mapNotNull null
            val folder = (preset.assetFolder as String?) ?: ""
            val safeType = (preset.effectType as com.trinity.sample.data.model.GlEffectType?)
                ?: com.trinity.sample.data.model.GlEffectType.fromFolder(folder)
            seg.copy(preset = preset.copy(effectType = safeType, assetFolder = folder))
        }
        val safeSounds = ((snap.sounds as List<SoundItem?>?) ?: emptyList()).filterNotNull()
            .filter { (it.path as String?) != null && (it.kind as SoundKind?) != null }
            .map { it.copy(title = (it.title as String?) ?: "") }
        val safeSnapshot = snap.copy(
            sounds = safeSounds,
            clips = safeClips,
            selectedClipIndex = snap.selectedClipIndex.coerceIn(0, (safeClips.size - 1).coerceAtLeast(0)),
            appliedEffects = safeEffects,
            textOverlays = (snap.textOverlays as List<com.trinity.sample.data.model.TextOverlayItem>?) ?: emptyList(),
            captions = (snap.captions as List<com.trinity.sample.data.model.CaptionItem>?) ?: emptyList(),
            stickers = (snap.stickers as List<com.trinity.sample.data.model.StickerOverlayItem>?) ?: emptyList(),
            pipOverlays = (snap.pipOverlays as List<com.trinity.sample.data.model.PipOverlayItem>?) ?: emptyList(),
            voiceovers = ((snap.voiceovers as List<com.trinity.sample.data.model.VoiceoverTrack>?) ?: emptyList())
                .map { it.copy(peaks = (it.peaks as List<Float>?) ?: emptyList()) },
            beatMarkersMs = (snap.beatMarkersMs as List<Long>?) ?: emptyList(),
            bgmPeaks = (snap.bgmPeaks as List<Float>?) ?: emptyList(),
            adjustments = (snap.adjustments as com.trinity.sample.data.model.ColorAdjustments?)
                ?: com.trinity.sample.data.model.ColorAdjustments(),
            aspectRatio = safeCanvas.aspectRatio,
            canvasConfig = safeCanvas,
            selectedFilterId = (snap.selectedFilterId as String?)?.ifBlank { "original" } ?: "original"
        )
        return raw.copy(
            title = (raw.title as String?)?.trim()?.ifBlank { "Untitled Edit" } ?: "Untitled Edit",
            snapshot = ProjectUpgrade.upgrade(safeSnapshot)
        )
    }

    override suspend fun saveDraft(draft: ProjectDraft): Result<ProjectDraft> = withContext(Dispatchers.IO) {
        runCatching {
            if (!draftsDir.exists()) draftsDir.mkdirs()
            val updated = draft.copy(
                id = draft.id.ifBlank { UUID.randomUUID().toString() },
                title = draft.title.trim().ifBlank { "Untitled Edit" },
                updatedAtMs = System.currentTimeMillis()
            )
            val safeFileName = updated.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val target = File(draftsDir, "$safeFileName.json")
            val temp = File(draftsDir, "$safeFileName.json.tmp")
            temp.writeText(gson.toJson(updated))
            if (!temp.renameTo(target)) {
                target.writeText(gson.toJson(updated))
                temp.delete()
            }
            updated
        }
    }

    override suspend fun deleteDraft(draftId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val safeFileName = draftId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
            val target = File(draftsDir, "$safeFileName.json")
            if (target.exists()) target.delete()
            Unit
        }
    }

    override suspend fun duplicateDraft(draftId: String): Result<ProjectDraft> = withContext(Dispatchers.IO) {
        val all = listDrafts()
        val original = all.find { it.id == draftId }
            ?: return@withContext Result.failure(NoSuchElementException("Draft not found."))
        val copy = original.copy(
            id = UUID.randomUUID().toString(),
            title = "${original.title} (Copy)",
            updatedAtMs = System.currentTimeMillis()
        )
        saveDraft(copy)
    }

    override suspend fun listExports(): List<ExportedVideoItem> = withContext(Dispatchers.IO) {
        if (!exportsDir.exists()) return@withContext emptyList()
        exportsDir.listFiles { f -> f.extension.equals("mp4", ignoreCase = true) && f.length() > 0L }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                val dur = MediaUtils.inspectVideoFile(file.absolutePath, file.nameWithoutExtension, isFromCamera = false)
                    ?.durationMs ?: 0L
                ExportedVideoItem(
                    path = file.absolutePath,
                    name = file.nameWithoutExtension,
                    fileSizeBytes = file.length(),
                    lastModifiedMs = file.lastModified(),
                    durationMs = dur
                )
            }
            ?: emptyList()
    }

    override suspend fun deleteExport(path: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            if (file.exists() && file.canonicalPath.startsWith(exportsDir.canonicalPath)) {
                file.delete()
            } else {
                false
            }
        }.getOrDefault(false)
    }
}
