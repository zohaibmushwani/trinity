package com.trinity.sample.data.model

import androidx.compose.ui.graphics.Color
import java.util.UUID
import kotlin.math.roundToLong

enum class RecordSpeed(val multiplier: Float, val label: String) {
    ULTRA_SLOW(0.25f, "0.25x"),
    SLOW(0.5f, "0.5x"),
    NORMAL(1.0f, "1.0x"),
    FAST(1.5f, "1.5x"),
    DOUBLE(2.0f, "2.0x"),
    ULTRA_FAST(4.0f, "4.0x")
}

enum class FlashOption(val label: String) {
    OFF("Off"),
    ON("On")
}

enum class CountdownOption(val seconds: Int, val label: String) {
    OFF(0, "Off"),
    SHORT(3, "3s"),
    LONG(10, "10s")
}

enum class VideoResolutionPreset(val width: Int, val height: Int, val label: String) {
    SD_540P(540, 960, "540p"),
    HD_720P(720, 1280, "720p"),
    FHD_1080P(1080, 1920, "1080p");

    val shortSide: Int get() = minOf(width, height)
}

enum class AspectRatioPreset(val label: String, val ratio: Float?, val subtitle: String) {
    PORTRAIT_9_16("9:16", 9f / 16f, "Reels / TikTok"),
    FEED_4_5("4:5", 4f / 5f, "Portrait Feed"),
    SQUARE_1_1("1:1", 1f, "Square"),
    LANDSCAPE_16_9("16:9", 16f / 9f, "YouTube"),
    ORIGINAL("Original", null, "Match Source")
}

enum class CanvasScaleMode(val label: String, val description: String) {
    FILL("Fill", "Crop to edge"),
    FIT("Fit", "Letterbox"),
    BLUR_BG("Blur BG", "Blurred frame")
}

data class CanvasConfig(
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.PORTRAIT_9_16,
    val scaleMode: CanvasScaleMode = CanvasScaleMode.FILL,
    val blurIntensity: Float = 0.65f,           // 0.1f .. 1.0f
    val backgroundColorHex: String = "#08090C",
    val gradientEndHex: String? = null
)

enum class SpeedCurvePreset(
    val label: String,
    val subtitle: String,
    /** Normalized control points (t in 0..1, speed multiplier in 0.25..4.0). */
    val points: List<Pair<Float, Float>>
) {
    NONE("Custom", "Flat speed", listOf(0f to 1f, 1f to 1f)),
    MONTAGE("Montage", "Fast-slow-fast", listOf(0f to 1.8f, 0.35f to 0.5f, 0.65f to 0.5f, 1f to 2.2f)),
    HERO("Hero", "Slow climax", listOf(0f to 2.0f, 0.4f to 0.35f, 0.7f to 0.45f, 1f to 1.8f)),
    BULLET("Bullet", "Sharp freeze", listOf(0f to 1.2f, 0.25f to 0.3f, 0.75f to 0.3f, 1f to 1.5f)),
    JUMP_CUT("Jump Cut", "Punch ramp", listOf(0f to 2.8f, 0.2f to 0.6f, 0.5f to 2.6f, 0.8f to 0.6f, 1f to 2.2f)),
    FLASH_IN("Flash In", "Fast start", listOf(0f to 3.2f, 0.35f to 1.0f, 1f to 1.0f)),
    FLASH_OUT("Flash Out", "Fast exit", listOf(0f to 1.0f, 0.65f to 1.0f, 1f to 3.2f)),
    /** The user's own points, kept in [MediaClip.curvePoints]. */
    CUSTOM("Your own", "", listOf(0f to 1f, 1f to 1f))
}

/** A point of the user's own speed curve: [at] is the share of the clip, from 0 to 1. */
data class SpeedPoint(val at: Float, val speed: Float)

data class KeyframeItem(
    val id: String = UUID.randomUUID().toString(),
    val timeOffsetMs: Long,
    val scale: Float = 1.0f,          // 0.5f .. 2.5f
    val offsetX: Float = 0.0f,        // -0.5f .. +0.5f normalized
    val offsetY: Float = 0.0f,        // -0.5f .. +0.5f normalized
    val rotationDeg: Float = 0.0f,    // -180f .. +180f
    val opacity: Float = 1.0f         // 0.0f .. 1.0f
)

enum class GlEffectType(val folderKey: String, val displayLabel: String) {
    NONE("", "None"),
    FLASH_WHITE("flashWhite", "Flash"),
    SPLIT_2("twoScreen", "2-Split"),
    SPLIT_3("threeScreen", "3-Split"),
    SPLIT_4("fourScreen", "4-Split"),
    SPLIT_6("sixScreen", "6-Split"),
    SPLIT_9("nineScreen", "9-Split"),
    MONO_SPLIT("blackWhiteScreen", "Mono Split"),
    BLUR_SPLIT("blurScreen", "Blur Split"),
    SOUL_SCALE("soulScale", "Soul"),
    SHAKE("shake", "Shake"),
    GLITCH("skinNeedling", "Glitch"),
    ZOOM_IN_OUT("zoomInOut", "Zoom"),
    VINTAGE_70S("70s", "70s VHS"),
    X_SIGNAL("x-signal", "X-Signal"),
    RED_BLUE_VERTIGO("redBlueVertigo", "Vertigo");

    companion object {
        fun fromFolder(folder: String): GlEffectType {
            val clean = folder.substringAfterLast('/')
            return entries.firstOrNull { it.folderKey.equals(clean, ignoreCase = true) } ?: NONE
        }
    }
}

/** How one clip turns into the next. The order is the same as in kTransitionShader; projects save the name. */
enum class TransitionPreset(val durationMs: Long) {
    NONE(0L),
    /** Down to black and up again. */
    FADE(800L),
    /** One picture melts into the other. */
    DISSOLVE(600L),
    SLIDE(500L),
    ZOOM(500L),
    FLASH(400L),
    SLIDE_UP(500L),
    WIPE(600L),
    CIRCLE(700L),
    SPIN(600L)
}

enum class TextStylePreset(val label: String) {
    PILL("Pill"),
    OUTLINE("Cinema"),
    NEON("Glow"),
    SUBTITLE("Subtitle")
}

data class ColorAdjustments(
    val brightness: Float = 0f,     // -0.5f .. +0.5f
    val contrast: Float = 1f,       // 0.6f .. 1.6f
    val saturation: Float = 1f,     // 0.0f .. 2.0f
    val warmth: Float = 0f,         // -0.5f .. +0.5f
    val vignette: Float = 0f,       // 0.0f .. 0.8f
    val sharpen: Float = 0f         // 0.0f .. 1.0f
) {
    val isDefault: Boolean
        get() = brightness == 0f && contrast == 1f && saturation == 1f &&
            warmth == 0f && vignette == 0f && sharpen == 0f
}

data class TextOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val style: TextStylePreset = TextStylePreset.PILL,
    val colorHex: String = "#FFFFFF",
    val positionX: Float = 0.5f,    // 0.1f .. 0.9f fraction
    val positionY: Float = 0.72f,   // 0.1f .. 0.9f fraction
    val scale: Float = 1.0f,        // 0.4f .. 4.0f
    val rotationDeg: Float = 0f,
    val startMs: Long = 0L,
    val endMs: Long = 5000L
)

data class CaptionItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val style: TextStylePreset = TextStylePreset.SUBTITLE,
    val colorHex: String = "#FFFFFF",
    val startMs: Long = 0L,
    val endMs: Long = 3000L
)

data class StickerOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val glyph: String,
    val label: String,
    val positionX: Float = 0.5f,
    val positionY: Float = 0.35f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val startMs: Long = 0L,
    val endMs: Long = 5000L
)

data class PipOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val path: String,
    val displayName: String = "Overlay",
    val isVideo: Boolean = false,
    val positionX: Float = 0.76f,
    val positionY: Float = 0.24f,
    val scale: Float = 0.34f,        // 0.18f .. 0.7f of canvas width
    val opacity: Float = 1.0f,
    val cornerRadiusDp: Float = 12f,
    val startMs: Long = 0L,
    val endMs: Long = 5000L,
    /** Length of the source video. 0 for a picture, which can be any length. */
    val sourceDurationMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val volume: Float = 1.0f,
    val width: Int = 0,
    val height: Int = 0
)

enum class SoundKind { MUSIC, VOICE }

/** One sound on the timeline. Sounds may overlap; overlapping ones play together. */
data class SoundItem(
    val id: String = UUID.randomUUID().toString(),
    val kind: SoundKind,
    val path: String,
    val title: String,
    val sourceDurationMs: Long,
    val startMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val volume: Float = 1.0f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L
) {
    val lengthMs: Long get() = (trimEndMs - trimStartMs).coerceAtLeast(0L)
    val endMs: Long get() = startMs + lengthMs
}

/** Voice-over as saved by projects made before several sound tracks existed. */
data class VoiceoverTrack(
    val id: String = UUID.randomUUID().toString(),
    val path: String,
    val label: String,
    val startOffsetMs: Long = 0L,
    val durationMs: Long = 1000L,
    val volume: Float = 1.0f,
    val peaks: List<Float> = emptyList()
)

data class MediaClip(
    val id: String = UUID.randomUUID().toString(),
    val path: String,
    val displayName: String,
    val durationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = durationMs,
    val width: Int = 720,
    val height: Int = 1280,
    val rotationDeg: Int = 0,
    val speed: Float = 1.0f,
    val speedCurve: SpeedCurvePreset = SpeedCurvePreset.NONE,
    val keyframes: List<KeyframeItem> = emptyList(),
    val isFreezeFrame: Boolean = false,
    val freezeImagePath: String? = null,
    val volume: Float = 1.0f,
    val isFromCamera: Boolean = false,
    val isMuted: Boolean = false,
    val transitionAfter: TransitionPreset = TransitionPreset.NONE,
    /** Wanted length of [transitionAfter]. 0 means its usual length. */
    val transitionMs: Long = 0L,
    /** Part of [speedCurve] this clip uses. Splitting a clip gives each half its own part. */
    val curveFrom: Float = 0f,
    val curveTo: Float = 1f,
    val curvePoints: List<SpeedPoint> = emptyList(),
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L
) {
    /** Speed over the clip as (share of the source, speed), linear in 1/speed between points. */
    val speedPoints: List<Pair<Float, Float>>
        get() {
            val flat = if (speed.isFinite() && speed > 0f && !isFreezeFrame) speed.coerceIn(0.25f, 4f) else 1f
            if (isFreezeFrame || speedCurve == SpeedCurvePreset.NONE) return listOf(0f to flat, 1f to flat)
            val points = if (speedCurve == SpeedCurvePreset.CUSTOM && curvePoints.size >= 2) {
                curvePoints.map { it.at to it.speed }
            } else speedCurve.points
            if (curveFrom <= 0f && curveTo >= 1f || curveTo <= curveFrom) return points
            fun speedAt(at: Float): Float {
                val i = points.indexOfFirst { it.first >= at }.coerceAtLeast(1)
                val (t0, v0) = points[i - 1]
                val (t1, v1) = points[i]
                val u = if (t1 > t0) ((at - t0) / (t1 - t0)).coerceIn(0f, 1f) else 1f
                return 1f / (1f / v0 + (1f / v1 - 1f / v0) * u)
            }
            val inside = points.filter { it.first > curveFrom && it.first < curveTo }
                .map { (it.first - curveFrom) / (curveTo - curveFrom) to it.second }
            return listOf(0f to speedAt(curveFrom)) + inside + (1f to speedAt(curveTo))
        }

    val displayWidth: Int
        get() = if (rotationDeg % 180 != 0) height else width

    val displayHeight: Int
        get() = if (rotationDeg % 180 != 0) width else height

    val safeTrimStartMs: Long
        get() = trimStartMs.coerceIn(0L, (durationMs - 100L).coerceAtLeast(0L))

    val safeTrimEndMs: Long
        get() = trimEndMs.coerceIn(
            (safeTrimStartMs + 100L).coerceAtMost(durationMs.coerceAtLeast(100L)),
            durationMs.coerceAtLeast(100L)
        )

    val effectiveDurationMs: Long
        get() {
            if (isFreezeFrame) return durationMs.coerceAtLeast(200L)
            val raw = (safeTrimEndMs - safeTrimStartMs).coerceAtLeast(100L)
            var slowness = 0.0
            speedPoints.zipWithNext { (t0, v0), (t1, v1) -> slowness += (t1 - t0) * (1.0 / v0 + 1.0 / v1) / 2 }
            return (raw * slowness).roundToLong().coerceAtLeast(100L)
        }
}

data class FilterPreset(
    val id: String,
    val name: String,
    val folderName: String,
    val lutAssetPath: String? = null,
    val defaultIntensity: Float = 1.0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val brightness: Float = 0f,
    val tintRed: Float = 1f,
    val tintGreen: Float = 1f,
    val tintBlue: Float = 1f
)

data class EffectPreset(
    val id: Int,
    val name: String,
    val effectName: String,
    val assetFolder: String,
    val colorHex: String,
    val accentColor: Color = Color(0xFF23BDB1),
    val effectType: GlEffectType = GlEffectType.NONE,
    val splitCount: Int = 1,
    val isUndoAction: Boolean = false
)

data class EffectSegment(
    val id: String = UUID.randomUUID().toString(),
    val preset: EffectPreset,
    val startMs: Long,
    val endMs: Long
)

data class MusicTrack(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val artist: String,
    val path: String,
    val durationMs: Long,
    val isBundled: Boolean = false,
    val startMs: Long = 0L,
    val endMs: Long = durationMs
) {
    val trimmedDurationMs: Long
        get() = (endMs - startMs).coerceAtLeast(500L)
}

data class ExportProfile(
    val resolution: VideoResolutionPreset = VideoResolutionPreset.HD_720P,
    val frameRate: Int = 30,
    val videoBitRateKbps: Int = 4500,
    val sampleRateHz: Int = 44100,
    val channelCount: Int = 1,
    val audioBitRateKbps: Int = 128,
    val hardwareDecode: Boolean = true,
    val hardwareEncode: Boolean = true,
    val maxRecordDurationMs: Long = 30_000L,
    val saveCopyToGallery: Boolean = true
) {
    fun estimateFileSizeBytes(totalDurationMs: Long): Long {
        if (totalDurationMs <= 0L) return 0L
        val totalSeconds = totalDurationMs / 1000.0
        val totalBitsPerSecond = (videoBitRateKbps + audioBitRateKbps) * 1000.0
        return ((totalBitsPerSecond * totalSeconds) / 8.0).toLong()
    }
}

data class EditorSnapshot(
    val clips: List<MediaClip> = emptyList(),
    val selectedClipIndex: Int = 0,
    val appliedEffects: List<EffectSegment> = emptyList(),
    val textOverlays: List<TextOverlayItem> = emptyList(),
    val captions: List<CaptionItem> = emptyList(),
    val stickers: List<StickerOverlayItem> = emptyList(),
    val pipOverlays: List<PipOverlayItem> = emptyList(),
    val voiceovers: List<VoiceoverTrack> = emptyList(),
    val beatMarkersMs: List<Long> = emptyList(),
    val bgmPeaks: List<Float> = emptyList(),
    val adjustments: ColorAdjustments = ColorAdjustments(),
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.PORTRAIT_9_16,
    val canvasConfig: CanvasConfig = CanvasConfig(),
    val selectedFilterId: String = "original",
    val filterIntensity: Float = 1.0f,
    val selectedMusic: MusicTrack? = null,
    val originalVolume: Float = 1.0f,
    val musicVolume: Float = 0.7f,
    val musicFadeIn: Boolean = false,
    val musicFadeOut: Boolean = true,
    val sounds: List<SoundItem> = emptyList(),
    /** Music gets quieter while a voice recording plays. */
    val duckMusic: Boolean = true,
    /** 1 for projects that kept one music track in [selectedMusic]. See ProjectUpgrade. */
    val formatVersion: Int = 1
) {
    val totalDurationMs: Long
        get() = clips.sumOf { it.effectiveDurationMs }

    companion object {
        const val CURRENT_FORMAT = 2
    }
}

data class ProjectDraft(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Untitled Edit",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val snapshot: EditorSnapshot = EditorSnapshot()
)

data class ExportedVideoItem(
    val path: String,
    val name: String,
    val fileSizeBytes: Long,
    val lastModifiedMs: Long,
    val durationMs: Long
)

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Exporting(val progress: Float, val statusMessage: String) : ExportUiState
    data class Success(
        val outputPath: String,
        val fileSizeBytes: Long,
        val durationMs: Long,
        val savedToGallery: Boolean,
        val warnings: List<String> = emptyList()
    ) : ExportUiState
    data class Error(val message: String, val recoverable: Boolean = true) : ExportUiState
}
