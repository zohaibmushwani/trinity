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
    FHD_1080P(1080, 1920, "1080p"),
    UHD_2160P(2160, 3840, "4K");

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
    val gradientEndHex: String? = null,
    /** A picture of the user behind the video, instead of the colours. Used with [CanvasScaleMode.FIT]. */
    val backgroundImagePath: String? = null
)

enum class SpeedCurvePreset(
    val label: String,
    val subtitle: String,
    /** Normalized control points (t in 0..1, speed), within [SpeedLimits]. */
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
    val timeOffsetMs: Long = 0L,
    val scale: Float = 1.0f,          // 0.5f .. 2.5f
    val offsetX: Float = 0.0f,        // -0.5f .. +0.5f normalized
    val offsetY: Float = 0.0f,        // -0.5f .. +0.5f normalized
    val rotationDeg: Float = 0.0f,    // -180f .. +180f
    val opacity: Float = 1.0f,        // 0.0f .. 1.0f
    /** Multiplies the clip's own volume. */
    val volume: Float = 1.0f          // 0.0f .. 1.0f
)

/** Drawn on the whole frame for a while. The order is the same as in kEffectShader; projects save the name. */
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
    RED_BLUE_VERTIGO("redBlueVertigo", "Vertigo"),
    GRAIN("grain", "Grain"),
    OLD_FILM("oldFilm", "Old film"),
    LIGHT_LEAK("lightLeak", "Light leak"),
    RAINBOW_EDGES("rainbowEdges", "Rainbow edges"),
    PIXELS("pixels", "Pixels"),
    MIRROR("mirror", "Mirror"),
    KALEIDOSCOPE("kaleidoscope", "Kaleidoscope"),
    HEARTBEAT("heartbeat", "Heartbeat"),
    STROBE("strobe", "Strobe"),
    SNOW("snow", "Snow"),
    RAIN("rain", "Rain"),
    SPARKLE("sparkle", "Sparkle"),
    FISH_EYE("fishEye", "Fish eye"),
    NIGHT_VISION("nightVision", "Night vision"),
    COMIC("comic", "Comic");

    /** False if it is either there or not, like copies of the picture. */
    val hasStrength: Boolean
        get() = when (this) {
            NONE, SPLIT_2, SPLIT_3, SPLIT_4, SPLIT_6, SPLIT_9, MIRROR, KALEIDOSCOPE -> false
            else -> true
        }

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
    SPIN(600L),
    BLUR(700L),
    GLITCH(500L),
    /** Fast and smeared, like a camera that swings round. */
    WHIP_LEFT(400L),
    WHIP_RIGHT(400L),
    SLIDE_DOWN(500L),
    TWIRL(600L),
    PIXELS(700L),
    CLOCK(800L),
    DOORS(700L),
    BURN(1000L),
    HEART(800L),
    GLOW(800L)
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
    val sharpen: Float = 0f,        // 0.0f .. 1.0f
    val highlights: Float = 0f,     // -0.5f .. +0.5f
    val shadows: Float = 0f,        // -0.5f .. +0.5f
    /** Below 0 is greener, above 0 is pinker. */
    val tint: Float = 0f,           // -0.5f .. +0.5f
    /** Dark parts get lighter and softer, as in an old photo. */
    val fade: Float = 0f            // 0.0f .. 1.0f
) {
    val isDefault: Boolean get() = this == ColorAdjustments()
}

data class TextOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val style: TextStylePreset = TextStylePreset.PILL,
    val colorHex: String = "#FFFFFF",
    val positionX: Float = 0.5f,    // 0.1f .. 0.9f fraction
    val positionY: Float = 0.72f,   // 0.1f .. 0.9f fraction
    val scale: Float = 1.0f,        // 0.4f .. 4.0f
    val rotationDeg: Float = 0f,
    val startMs: Long = 0L,
    val endMs: Long = 5000L,
    /** Font, edge, background and the rest. Without it [style] decides, as in older projects. */
    val look: TextLook? = null,
    val motion: Motion = Motion()
)

data class CaptionItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val style: TextStylePreset = TextStylePreset.SUBTITLE,
    val colorHex: String = "#FFFFFF",
    val startMs: Long = 0L,
    val endMs: Long = 3000L
)

data class StickerOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val glyph: String = "",
    val label: String = "",
    val positionX: Float = 0.5f,
    val positionY: Float = 0.35f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val startMs: Long = 0L,
    val endMs: Long = 5000L,
    /** Colour of a drawn shape. Emoji keep their own. */
    val colorHex: String = "#FFFFFF",
    val motion: Motion = Motion()
)

data class PipOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val path: String = "",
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
    val height: Int = 0,
    val rotationDeg: Float = 0f,
    val framing: Framing = Framing(),
    val motion: Motion = Motion()
)

/** ORIGINAL is the sound taken out of a video. */
enum class SoundKind { MUSIC, VOICE, EFFECT, ORIGINAL }

/** Loudness at a moment, measured from the start of the sound on the timeline. It may lie outside the sound. */
data class VolumePoint(val atMs: Long, val volume: Float)

/** One sound on the timeline. Sounds may overlap; overlapping ones play together. */
data class SoundItem(
    val id: String = UUID.randomUUID().toString(),
    val kind: SoundKind = SoundKind.MUSIC,
    val path: String = "",
    val title: String = "",
    val sourceDurationMs: Long = 0L,
    val startMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val volume: Float = 1.0f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    /**
     * Speed of a sound that was taken out of a clip, as shares of [speedFromMs]..[speedToMs] of the
     * source. It goes on unchanged outside. Empty means normal speed.
     */
    val speedPoints: List<SpeedPoint> = emptyList(),
    val speedFromMs: Long = 0L,
    val speedToMs: Long = 0L,
    val keepPitch: Boolean = true,
    val isMuted: Boolean = false,
    /** Loudness over time that came with it. Smooth between points, unchanged before and after them. */
    val envelope: List<VolumePoint> = emptyList()
) {
    /** Speed over the whole source as (source milliseconds, speed), linear in 1/speed between points. */
    val sourceSpeed: List<Pair<Double, Float>>
        get() = speedPoints.map { speedFromMs + it.at.toDouble() * (speedToMs - speedFromMs) to it.speed }

    /** Speed over the part that is heard, as [MediaClip.speedPoints]. */
    val partSpeed: List<Pair<Float, Float>>
        get() {
            val span = (trimEndMs - trimStartMs).toDouble()
            val all = sourceSpeed
            if (all.isEmpty() || span <= 0) return listOf(0f to 1f, 1f to 1f)
            fun speedAt(at: Double): Float {
                val i = all.indexOfFirst { it.first >= at }
                if (i < 0) return all.last().second
                if (i == 0) return all.first().second
                val (t0, v0) = all[i - 1]
                val (t1, v1) = all[i]
                val u = if (t1 > t0) ((at - t0) / (t1 - t0)).toFloat() else 1f
                return 1f / (1f / v0 + (1f / v1 - 1f / v0) * u)
            }
            val inside = all.filter { it.first > trimStartMs && it.first < trimEndMs }
                .map { ((it.first - trimStartMs) / span).toFloat() to it.second }
            return listOf(0f to speedAt(trimStartMs.toDouble())) + inside + (1f to speedAt(trimEndMs.toDouble()))
        }

    val lengthMs: Long
        get() {
            val raw = (trimEndMs - trimStartMs).coerceAtLeast(0L)
            if (speedPoints.isEmpty()) return raw
            var slowness = 0.0
            partSpeed.zipWithNext { (t0, v0), (t1, v1) -> slowness += (t1 - t0) * (1.0 / v0 + 1.0 / v1) / 2 }
            return (raw * slowness).roundToLong()
        }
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
    // Every field has a default, because only then a field missing in an older project gets it.
    val path: String = "",
    val displayName: String = "",
    val durationMs: Long = 0L,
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
    val fadeOutMs: Long = 0L,
    val framing: Framing = Framing(),
    /** Where the picture is while the clip has no [keyframes]. */
    val place: Place = Place(),
    val motion: Motion = Motion(),
    /** Colours of this clip only. Without it the clip has those of the whole video. */
    val look: ClipLook? = null,
    /** True keeps voices natural when the speed changes. False makes them higher or lower, like a tape. */
    val keepPitch: Boolean = true,
    /** The file this clip played before it was turned around, to be able to go back. */
    val reversedFrom: String? = null,
    /** Where the turned part started in [reversedFrom], and how long that whole file is. */
    val reversedAtMs: Long = 0L,
    val reversedOfMs: Long = 0L
) {
    /**
     * Speed over the clip as (share of the source, speed), linear in 1/speed between points. A clip
     * that would get shorter than [SpeedLimits.SHORTEST_CLIP_MS] plays only as fast as fits that.
     */
    val speedPoints: List<Pair<Float, Float>>
        get() {
            val points = wantedSpeedPoints
            if (isFreezeFrame || sourceSpanMs * slowness(points) >= SpeedLimits.SHORTEST_CLIP_MS) return points
            val most = sourceSpanMs.toFloat() / SpeedLimits.SHORTEST_CLIP_MS
            return points.map { (at, speed) -> at to minOf(speed, most) }
        }

    private val wantedSpeedPoints: List<Pair<Float, Float>>
        get() {
            if (isFreezeFrame) return listOf(0f to 1f, 1f to 1f)
            if (speedCurve == SpeedCurvePreset.NONE) return SpeedLimits.clip(speed).let { listOf(0f to it, 1f to it) }
            val points = if (speedCurve == SpeedCurvePreset.CUSTOM && curvePoints.size >= 2) {
                curvePoints.map { it.at to SpeedLimits.point(it.speed) }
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

    /** Average speed that was asked for, also while the clip is too short to reach it. */
    val averageSpeed: Double get() = 1 / slowness(wantedSpeedPoints)

    /** Length of the part of the file that plays. */
    val sourceSpanMs: Long get() = if (isFreezeFrame) durationMs else (safeTrimEndMs - safeTrimStartMs).coerceAtLeast(100L)

    private fun slowness(points: List<Pair<Float, Float>>): Double {
        var sum = 0.0
        points.zipWithNext { (t0, v0), (t1, v1) -> sum += (t1 - t0) * (1.0 / v0 + 1.0 / v1) / 2 }
        return sum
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
            return (sourceSpanMs * slowness(speedPoints)).roundToLong().coerceAtLeast(SpeedLimits.SHORTEST_CLIP_MS)
        }
}

enum class FilterGroup { BRIGHT, WARM, COOL, FILM, BOLD, OWN }

data class FilterPreset(
    val id: String,
    val name: String,
    val folderName: String,
    /** The colour table: a picture in the assets, or the full path of one the user added. */
    val lutAssetPath: String? = null,
    val defaultIntensity: Float = 1.0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val brightness: Float = 0f,
    val tintRed: Float = 1f,
    val tintGreen: Float = 1f,
    val tintBlue: Float = 1f,
    val group: FilterGroup? = null
) {
    companion object {
        /** The id of "no filter". */
        const val NONE = "original"
    }
}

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

/** Every field has a default, so that [strength] is 1 in projects saved before it existed. */
data class EffectSegment(
    val id: String = UUID.randomUUID().toString(),
    val preset: EffectPreset = EffectPreset(0, "", "", "", ""),
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    /** From 0 to 1. */
    val strength: Float = 1f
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

/** How the picture is packed. HEVC looks better at the same size, but older phones and sites cannot play it. */
enum class VideoCodec(val mime: String) { H264("video/avc"), HEVC("video/hevc") }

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
    val saveCopyToGallery: Boolean = true,
    val videoCodec: VideoCodec = VideoCodec.H264
)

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
    /** How loud the music still is under a voice, 0..1 of its own volume. */
    val duckLevel: Float = 0.25f,
    val voiceVolume: Float = 1.0f,
    val effectVolume: Float = 1.0f,
    val isVideoMuted: Boolean = false,
    val isMusicMuted: Boolean = false,
    val isVoiceMuted: Boolean = false,
    val isEffectsMuted: Boolean = false,
    /** How all captions look and where they are. */
    val captionStyle: CaptionStyle = CaptionStyle(),
    val cover: Cover? = null,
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
    val title: String = "",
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
