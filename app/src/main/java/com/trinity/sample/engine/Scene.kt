package com.trinity.sample.engine

import com.trinity.sample.data.model.CanvasConfig
import com.trinity.sample.data.model.CanvasScaleMode
import com.trinity.sample.data.model.CaptionItem
import com.trinity.sample.data.model.CaptionStyle
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.Framing
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.data.model.Motion
import com.trinity.sample.data.model.StickerOverlayItem
import com.trinity.sample.data.model.TextLook
import com.trinity.sample.data.model.TextOverlayItem
import com.trinity.sample.data.model.TextStylePreset
import com.trinity.sample.data.model.TransitionPreset
import com.trinity.sample.domain.engine.ClipTimeMap
import com.trinity.sample.domain.engine.InterpolationEngine
import com.trinity.sample.domain.engine.Joins
import com.trinity.sample.domain.engine.MotionMath
import com.trinity.sample.domain.engine.MotionPose

/** Where a layer's pixels come from. */
sealed interface Picture {
    /**
     * A moment in a video file. Requests with the same [decoder] are served by one decoder, so
     * two parts of one take that follow each other play on without a seek.
     */
    data class Video(val decoder: String, val path: String, val timeUs: Long) : Picture
    data class Image(val path: String) : Picture
    data class Text(
        val text: String, val style: TextStylePreset, val color: String,
        /** Letter height as a share of the shorter canvas side. */
        val size: Float,
        /** Font, edge and background. Null draws [style] as older projects did. */
        val look: TextLook? = null,
        /** Letters that can be seen, for a title that is being typed. The rest keeps its room. */
        val letters: Int = Int.MAX_VALUE,
        /** Which word has [wordColor], counted from 0, or -1. */
        val word: Int = -1,
        val wordColor: String? = null
    ) : Picture
}

/** [framing] is used for pictures whose size is only known once they are loaded; others have it in their layer. */
data class SceneItem(val picture: Picture, val layer: Layer, val framing: Framing = Framing())

/**
 * Works out what is on screen at any moment. The preview and the saved video both ask this
 * class, so they always show the same thing.
 */
class Scene(private val project: EditorSnapshot, private val filters: List<FilterPreset>) {
    private class Placed(val clip: MediaClip, val startMs: Long, val decoder: String) {
        val endMs = startMs + clip.effectiveDurationMs
        /** How long before [startMs] and after [endMs] the clip is on screen, during a transition. */
        var earlyMs = 0L
        var lateMs = 0L
        val firstMs get() = startMs - earlyMs
        val times = ClipTimeMap.of(clip)
    }

    private val clips: List<Placed>
    val durationMs: Long

    init {
        var at = 0L
        var run = 0
        var previous: MediaClip? = null
        clips = project.clips.map { clip ->
            val continues = previous?.let {
                it.transitionAfter == TransitionPreset.NONE && !it.isFreezeFrame && !clip.isFreezeFrame && it.path == clip.path && it.safeTrimEndMs == clip.safeTrimStartMs
            } ?: false
            if (!continues) run++
            previous = clip
            // Neighbouring takes use different decoders, so the next can get ready in time.
            Placed(clip, at, "main${run % 2}:${clip.path}").also { at = it.endMs }
        }
        durationMs = at
        Joins.of(project.clips).forEachIndexed { i, join ->
            clips[i].lateMs = join.halfMs
            clips[i + 1].earlyMs = join.halfMs
        }
    }

    /** Layers at [timeMs], back to front. */
    fun at(timeMs: Double): List<SceneItem> = buildList {
        val time = timeMs.coerceIn(0.0, maxOf(0.0, durationMs - 1.0))
        val index = clips.indexOfLast { it.firstMs <= time }
        val placed = clips.getOrNull(index) ?: return@buildList
        val leaving = clips.getOrNull(index - 1)?.takeIf { time < it.endMs + it.lateMs }
        if (leaving == null) add(main(placed, time)) else {
            add(main(leaving, time))
            val arriving = main(placed, time)
            val progress = (time - placed.firstMs) / (2 * placed.earlyMs)
            add(arriving.copy(layer = arriving.layer.copy(transition = leaving.clip.transitionAfter.ordinal, progress = progress.toFloat())))
        }
        project.pipOverlays.filter { isOn(it.startMs, it.endMs, time) }.forEach { item ->
            val picture = if (item.isVideo) {
                Picture.Video("overlay:${item.id}", item.path, usAt(item.trimStartMs + time - item.startMs))
            } else {
                Picture.Image(item.path)
            }
            val framed = FramingMath.frame(item.width.toFloat(), item.height.toFloat(), item.framing)
            val layer = Layer(
                isMain = false, width = framed.width, height = framed.height, uv = framed.uv,
                x = item.positionX, y = item.positionY, scale = item.scale, rotation = item.rotationDeg, opacity = item.opacity,
                cornerRadius = item.cornerRadiusDp / REFERENCE_WIDTH_DP
            )
            add(SceneItem(picture, layer, item.framing).moved(pose(item.motion, item.startMs, item.endMs, time)))
        }
        project.stickers.filter { isOn(it.startMs, it.endMs, time) }
            .forEach { add(sticker(it).moved(pose(it.motion, it.startMs, it.endMs, time))) }
        project.textOverlays.filter { isOn(it.startMs, it.endMs, time) }
            .forEach { add(text(it).moved(pose(it.motion, it.startMs, it.endMs, time))) }
        project.captions.filter { it.text.isNotBlank() && isOn(it.startMs, it.endMs, time) }.forEach { add(caption(it, project.captionStyle, time)) }
    }

    /** Videos that start within [aheadMs], so that their decoders can be made ready. */
    fun upcoming(timeMs: Double, aheadMs: Long): List<Picture.Video> {
        fun soon(startMs: Long) = startMs > timeMs && startMs <= timeMs + aheadMs
        return clips.filter { soon(it.firstMs) && !it.clip.isFreezeFrame }.map { videoAt(it, it.firstMs.toDouble()) } +
            project.pipOverlays.filter { it.isVideo && soon(it.startMs) }
                .map { Picture.Video("overlay:${it.id}", it.path, usAt(it.trimStartMs.toDouble())) }
    }

    private fun main(placed: Placed, time: Double): SceneItem {
        val clip = placed.clip
        val image = clip.freezeImagePath
        val pose = InterpolationEngine.poseOf(clip, (time - placed.startMs).toLong())
        val motion = MotionMath.at(clip.motion, time - placed.startMs, (placed.endMs - placed.startMs).toDouble())
        val framed = FramingMath.frame(clip.displayWidth.toFloat(), clip.displayHeight.toFloat(), clip.framing)
        val canvas = project.canvasConfig
        val effect = project.appliedEffects.lastOrNull { isOn(it.startMs, it.endMs, time) }
        val colors = clip.look?.adjustments ?: project.adjustments
        val filterId = clip.look?.filterId ?: project.selectedFilterId
        val filter = filters.find { it.id == filterId && it.id != FilterPreset.NONE }
        val intensity = clip.look?.filterIntensity ?: project.filterIntensity
        val top = parseColor(canvas.backgroundColorHex)
        return SceneItem(
            if (clip.isFreezeFrame && image != null) Picture.Image(image) else videoAt(placed, time),
            Layer(
                isMain = true, width = framed.width, height = framed.height, uv = framed.uv,
                x = 0.5f + pose.offsetX + motion.offsetX, y = 0.5f + pose.offsetY + motion.offsetY, scale = pose.scale * motion.scale,
                rotation = pose.rotationDeg + motion.rotationDeg, opacity = pose.opacity * motion.opacity,
                look = Layer.Look(
                    scaleMode = canvas.scaleMode.ordinal, blur = canvas.blurIntensity,
                    backgroundTop = top, backgroundBottom = canvas.gradientEndHex?.let(::parseColor) ?: top,
                    lutAsset = filter?.lutAssetPath, filterIntensity = if (filter == null) 0f else intensity,
                    brightness = colors.brightness, contrast = colors.contrast, saturation = colors.saturation,
                    warmth = colors.warmth, vignette = colors.vignette, sharpen = colors.sharpen,
                    highlights = colors.highlights, shadows = colors.shadows, greenPink = colors.tint, fade = colors.fade,
                    tint = filter?.let { listOf(it.tintRed, it.tintGreen, it.tintBlue) } ?: listOf(1f, 1f, 1f),
                    filterContrast = filter?.contrast ?: 1f, filterSaturation = filter?.saturation ?: 1f,
                    filterBrightness = filter?.brightness ?: 0f,
                    effect = effect?.preset?.effectType?.ordinal ?: 0, effectSeconds = (time / 1000).toFloat(),
                    effectStrength = effect?.strength ?: 1f,
                    backgroundImage = canvas.backgroundImagePath.takeIf { showsBackground(canvas) }
                )
            ),
            clip.framing
        )
    }

    private fun videoAt(placed: Placed, time: Double) = Picture.Video(
        placed.decoder, placed.clip.path,
        // During a transition the clip shows what was trimmed off. Without any, its first or last picture stays.
        usAt((placed.clip.safeTrimStartMs + placed.times.toSourceMsBeyond(time - placed.startMs)).coerceIn(0.0, placed.clip.durationMs.toDouble()))
    )

    private fun pose(motion: Motion, startMs: Long, endMs: Long, time: Double) = MotionMath.at(motion, time - startMs, (endMs - startMs).toDouble())

    private fun SceneItem.moved(by: MotionPose): SceneItem {
        val shown = if (picture is Picture.Text && by.reveal < 1f) picture.copy(letters = (picture.text.length * by.reveal).toInt()) else picture
        return copy(
            picture = shown,
            layer = layer.copy(
                x = layer.x + by.offsetX, y = layer.y + by.offsetY, scale = layer.scale * by.scale,
                rotation = layer.rotation + by.rotationDeg, opacity = layer.opacity * by.opacity
            )
        )
    }

    private fun isOn(startMs: Long, endMs: Long, time: Double) = time >= startMs && time < endMs
    private fun usAt(ms: Double) = (ms * 1000).toLong()

    companion object {
        /** Corner radius was set in dp on a preview about this wide. */
        private const val REFERENCE_WIDTH_DP = 260f

        /** Not behind the video itself when that is blurred and fills the canvas. */
        fun showsBackground(canvas: CanvasConfig) = canvas.scaleMode != CanvasScaleMode.BLUR_BG

        fun text(item: TextOverlayItem) = SceneItem(
            Picture.Text(item.text, item.style, item.colorHex, 0.075f * item.scale, item.look),
            Layer(isMain = false, x = item.positionX, y = item.positionY, rotation = item.rotationDeg)
        )

        fun sticker(item: StickerOverlayItem) = SceneItem(
            Picture.Text(item.glyph, TextStylePreset.OUTLINE, item.colorHex, 0.18f * item.scale),
            Layer(isMain = false, x = item.positionX, y = item.positionY, rotation = item.rotationDeg)
        )

        fun caption(item: CaptionItem, style: CaptionStyle = CaptionStyle(), timeMs: Double = item.startMs.toDouble()): SceneItem {
            val words = item.text.split(Regex("\\s+")).count { it.isNotEmpty() }
            val word = if (style.wordHex == null || words == 0) -1 else {
                ((timeMs - item.startMs) / (item.endMs - item.startMs).coerceAtLeast(1L) * words).toInt().coerceIn(0, words - 1)
            }
            return SceneItem(
                Picture.Text(
                    item.text, item.style, if (style.look == null) item.colorHex else style.colorHex, 0.05f * style.size, style.look,
                    word = word, wordColor = style.wordHex
                ),
                Layer(isMain = false, y = style.positionY)
            )
        }

        /** Reads "#RRGGBB" or "#AARRGGBB"; anything else is black. */
        fun parseColor(hex: String): Int {
            val value = hex.removePrefix("#").toLongOrNull(16) ?: return 0xFF000000.toInt()
            return if (hex.length > 7) value.toInt() else (value or 0xFF000000).toInt()
        }
    }
}
