package com.trinity.sample.domain.engine

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.trinity.sample.R
import com.trinity.sample.data.model.CaptionStyle
import com.trinity.sample.data.model.ColorAdjustments
import com.trinity.sample.data.model.CropArea
import com.trinity.sample.data.model.EnterPreset
import com.trinity.sample.data.model.ExportedVideoItem
import com.trinity.sample.data.model.Framing
import com.trinity.sample.data.model.LoopPreset
import com.trinity.sample.data.model.Motion
import com.trinity.sample.data.model.Place
import com.trinity.sample.data.model.ProjectDraft
import com.trinity.sample.data.model.SoundItem
import com.trinity.sample.data.model.SoundKind
import com.trinity.sample.data.model.SpeedLimits
import com.trinity.sample.data.model.SpeedPoint
import com.trinity.sample.data.model.TextLook
import com.trinity.sample.data.model.TextStylePreset
import com.trinity.sample.data.model.VolumePoint
import com.trinity.sample.data.repository.MediaUtils
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface DraftRepository {
    suspend fun listDrafts(): List<ProjectDraft>
    suspend fun saveDraft(draft: ProjectDraft): Result<ProjectDraft>
    suspend fun deleteDraft(draftId: String): Result<Unit>
    suspend fun listExports(): List<ExportedVideoItem>
    suspend fun deleteExport(path: String): Boolean
}

/**
 * Atomic JSON-file draft repository stored safely in app-private storage.
 * Survives corrupted draft files gracefully without crashing the studio hub.
 */
class JsonDraftRepository(
    private val draftsDir: File,
    private val exportsDir: File,
    /** The name of a project that has none. */
    private val untitled: String = ""
) : DraftRepository {

    constructor(context: Context) : this(
        draftsDir = File(context.filesDir, "drafts"),
        exportsDir = File(context.filesDir, "exports"),
        untitled = context.getString(R.string.untitled_project)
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
                speed = SpeedLimits.clip(clip.speed),
                speedCurve = (clip.speedCurve as com.trinity.sample.data.model.SpeedCurvePreset?)
                    ?: com.trinity.sample.data.model.SpeedCurvePreset.NONE,
                keyframes = (clip.keyframes as List<com.trinity.sample.data.model.KeyframeItem>?) ?: emptyList(),
                transitionAfter = (clip.transitionAfter as com.trinity.sample.data.model.TransitionPreset?)
                    ?: com.trinity.sample.data.model.TransitionPreset.NONE,
                curvePoints = (clip.curvePoints as List<com.trinity.sample.data.model.SpeedPoint>?).orEmpty()
                    .filter { it.at.isFinite() && it.speed.isFinite() }
                    .map { it.copy(at = it.at.coerceIn(0f, 1f), speed = SpeedLimits.point(it.speed)) }.sortedBy { it.at },
                transitionMs = clip.transitionMs.coerceAtLeast(0L),
                curveFrom = if (clip.curveTo > clip.curveFrom) clip.curveFrom else 0f,
                curveTo = if (clip.curveTo > clip.curveFrom) clip.curveTo else 1f,
                volume = if (clip.volume.isFinite() && clip.volume >= 0f) clip.volume.coerceIn(0f, MixLimits.ITEM) else 1.0f,
                fadeInMs = clip.fadeInMs.coerceAtLeast(0L),
                fadeOutMs = clip.fadeOutMs.coerceAtLeast(0L),
                framing = safeFraming(clip.framing),
                place = (clip.place as Place?) ?: Place(),
                motion = safeMotion(clip.motion),
                look = clip.look?.let {
                    it.copy(filterId = (it.filterId as String?) ?: "original", adjustments = (it.adjustments as ColorAdjustments?) ?: ColorAdjustments())
                }
            )
        }
        val safeEffects = ((snap.appliedEffects as List<com.trinity.sample.data.model.EffectSegment>?) ?: emptyList()).mapNotNull { seg ->
            val preset = seg.preset as com.trinity.sample.data.model.EffectPreset? ?: return@mapNotNull null
            val folder = (preset.assetFolder as String?) ?: ""
            val safeType = (preset.effectType as com.trinity.sample.data.model.GlEffectType?)
                ?: com.trinity.sample.data.model.GlEffectType.fromFolder(folder)
            seg.copy(
                preset = preset.copy(effectType = safeType, assetFolder = folder),
                strength = if (seg.strength.isFinite()) seg.strength.coerceIn(0f, 1f) else 1f
            )
        }
        val safeSounds = ((snap.sounds as List<SoundItem?>?) ?: emptyList()).filterNotNull()
            .filter { (it.path as String?) != null && (it.kind as SoundKind?) != null }
            .map { it.copy(
                title = (it.title as String?) ?: "", volume = it.volume.orUsual(1f, MixLimits.ITEM),
                speedPoints = (it.speedPoints as List<SpeedPoint?>?).orEmpty().filterNotNull()
                    .filter { p -> p.at.isFinite() && p.speed.isFinite() && p.speed > 0f }.sortedBy { p -> p.at },
                envelope = (it.envelope as List<VolumePoint?>?).orEmpty().filterNotNull().filter { p -> p.volume.isFinite() }.sortedBy { p -> p.atMs }
            ) }
        val safeSnapshot = snap.copy(
            sounds = safeSounds,
            originalVolume = snap.originalVolume.orUsual(1f, MixLimits.TRACK),
            musicVolume = snap.musicVolume.orUsual(0.7f, MixLimits.TRACK),
            voiceVolume = snap.voiceVolume.orUsual(1f, MixLimits.TRACK),
            effectVolume = snap.effectVolume.orUsual(1f, MixLimits.TRACK),
            duckLevel = snap.duckLevel.orUsual(0.25f, 1f),
            clips = safeClips,
            selectedClipIndex = snap.selectedClipIndex.coerceIn(0, (safeClips.size - 1).coerceAtLeast(0)),
            appliedEffects = safeEffects,
            textOverlays = ((snap.textOverlays as List<com.trinity.sample.data.model.TextOverlayItem?>?) ?: emptyList()).filterNotNull()
                // The app can be closed while an empty title is waiting for its first letter.
                .filter { !(it.text as String?).isNullOrBlank() }.map {
                it.copy(text = (it.text as String?) ?: "", style = (it.style as TextStylePreset?) ?: TextStylePreset.PILL, look = it.look?.checked(), motion = safeMotion(it.motion))
            },
            captions = ((snap.captions as List<com.trinity.sample.data.model.CaptionItem?>?) ?: emptyList()).filterNotNull()
                .filter { !(it.text as String?).isNullOrBlank() }.map {
                it.copy(style = (it.style as TextStylePreset?) ?: TextStylePreset.SUBTITLE)
            },
            stickers = ((snap.stickers as List<com.trinity.sample.data.model.StickerOverlayItem?>?) ?: emptyList()).filterNotNull().map {
                it.copy(glyph = (it.glyph as String?) ?: "", label = (it.label as String?) ?: "", colorHex = (it.colorHex as String?) ?: "#FFFFFF", motion = safeMotion(it.motion))
            },
            pipOverlays = ((snap.pipOverlays as List<com.trinity.sample.data.model.PipOverlayItem?>?) ?: emptyList()).filterNotNull()
                .filter { (it.path as String?) != null }.map { it.copy(framing = safeFraming(it.framing), motion = safeMotion(it.motion)) },
            captionStyle = (snap.captionStyle as CaptionStyle?)?.let { it.copy(look = it.look?.checked()) } ?: CaptionStyle(),
            cover = snap.cover?.let { it.copy(text = (it.text as String?) ?: "", look = ((it.look as TextLook?) ?: TextLook()).checked()) },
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
            title = (raw.title as String?)?.trim()?.ifBlank { untitled } ?: untitled,
            snapshot = ProjectUpgrade.upgrade(safeSnapshot)
        )
    }

    private fun Float.orUsual(usual: Float, most: Float) = if (isFinite()) coerceIn(0f, most) else usual

    // A name that this version does not know reads as null, whatever the type says.
    @Suppress("USELESS_CAST")
    private fun safeMotion(motion: Motion?): Motion = motion?.copy(
        enter = (motion.enter as EnterPreset?) ?: EnterPreset.NONE, leave = (motion.leave as EnterPreset?) ?: EnterPreset.NONE,
        loop = (motion.loop as LoopPreset?) ?: LoopPreset.NONE,
        enterMs = motion.enterMs.coerceIn(Motions.SHORTEST_MS, Motions.LONGEST_MS), leaveMs = motion.leaveMs.coerceIn(Motions.SHORTEST_MS, Motions.LONGEST_MS)
    ) ?: Motion()

    @Suppress("USELESS_CAST")
    private fun safeFraming(framing: Framing?): Framing = framing?.copy(crop = (framing.crop as CropArea?) ?: CropArea()) ?: Framing()

    override suspend fun saveDraft(draft: ProjectDraft): Result<ProjectDraft> = withContext(Dispatchers.IO) {
        runCatching {
            if (!draftsDir.exists()) draftsDir.mkdirs()
            val updated = draft.copy(
                id = draft.id.ifBlank { UUID.randomUUID().toString() },
                title = draft.title.trim().ifBlank { untitled },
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
