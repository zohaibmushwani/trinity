package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.Framing
import com.trinity.sample.data.model.MediaClip

/** Where something is on the picture. [x] and [y] are its middle as shares of the canvas. */
data class PicturePose(val x: Float = 0.5f, val y: Float = 0.5f, val scale: Float = 1f, val rotationDeg: Float = 0f)

/** Changes to how pictures sit in the frame, and new pictures, as pure functions of the project. */
object FrameEdits {
    /** Puts a title, sticker, overlay or a clip without keyframes at [pose]. */
    fun place(p: EditorSnapshot, item: ItemRef, pose: PicturePose): EditorSnapshot {
        val x = pose.x.coerceIn(0.02f, 0.98f)
        val y = pose.y.coerceIn(0.02f, 0.98f)
        val size = pose.scale.coerceIn(0.4f, 4f)
        return when (item.kind) {
            ItemKind.CLIP -> p.copy(clips = p.clips.map {
                if (it.id == item.id) it.copy(
                    place = it.place.copy(
                        scale = pose.scale.coerceIn(0.1f, 5f), offsetX = pose.x - 0.5f, offsetY = pose.y - 0.5f, rotationDeg = pose.rotationDeg
                    )
                ) else it
            })
            ItemKind.TEXT -> p.copy(textOverlays = p.textOverlays.map {
                if (it.id == item.id) it.copy(positionX = x, positionY = y, scale = size, rotationDeg = pose.rotationDeg) else it
            })
            ItemKind.STICKER -> p.copy(stickers = p.stickers.map {
                if (it.id == item.id) it.copy(positionX = x, positionY = y, scale = size, rotationDeg = pose.rotationDeg) else it
            })
            ItemKind.VIDEO_OVERLAY -> p.copy(pipOverlays = p.pipOverlays.map {
                if (it.id == item.id) it.copy(positionX = x, positionY = y, scale = pose.scale.coerceIn(0.1f, 2f), rotationDeg = pose.rotationDeg) else it
            })
            else -> p
        }
    }

    /**
     * Cuts and turns a clip or an overlay. [width] and [height] are the real size of its picture,
     * which projects of older versions did not keep for overlays.
     */
    fun frame(p: EditorSnapshot, item: ItemRef, framing: Framing, width: Int, height: Int): EditorSnapshot = when (item.kind) {
        ItemKind.CLIP -> p.copy(clips = p.clips.map { if (it.id == item.id) it.copy(framing = framing) else it })
        ItemKind.VIDEO_OVERLAY -> p.copy(pipOverlays = p.pipOverlays.map {
            if (it.id != item.id) it
            else if (it.width > 0 && it.height > 0) it.copy(framing = framing)
            else it.copy(framing = framing, width = width, height = height)
        })
        else -> p
    }

    /** Adds [clips] at the end, in their order. */
    fun append(p: EditorSnapshot, clips: List<MediaClip>): EditorSnapshot =
        if (clips.isEmpty()) p else p.copy(clips = p.clips + clips, selectedClipIndex = p.clips.size)

    /**
     * Puts [clip] where the clip [id] is. What belongs to that place in the video stays: the
     * transition, the movement, the colours and, for a photo, the length. A video also keeps the
     * speed and the sound settings, which mean nothing for a photo.
     */
    fun replace(p: EditorSnapshot, id: String, clip: MediaClip): EditorSnapshot = p.copy(clips = p.clips.map { old ->
        if (old.id != id) return@map old
        val length = if (clip.isFreezeFrame) old.effectiveDurationMs.coerceIn(TimelineEditor.MIN_ITEM_MS, TimelineEditor.MAX_STILL_MS) else clip.durationMs
        val new = clip.copy(
            id = old.id, durationMs = length, trimEndMs = length, transitionAfter = old.transitionAfter, transitionMs = old.transitionMs,
            place = old.place, motion = old.motion, look = old.look
        )
        if (new.isFreezeFrame) return@map OwnMoves.fit(new, old.keyframes.map { it.copy(volume = 1f) })
        if (old.isFreezeFrame) return@map OwnMoves.fit(new, old.keyframes)
        val paced = new.copy(
            speed = old.speed, speedCurve = old.speedCurve, curvePoints = old.curvePoints, curveFrom = old.curveFrom, curveTo = old.curveTo,
            keepPitch = old.keepPitch
        ).takeIf { it.effectiveDurationMs >= TimelineEditor.MIN_ITEM_MS } ?: new
        val most = paced.effectiveDurationMs
        val heard = paced.copy(
            isMuted = old.isMuted || clip.isMuted, volume = old.volume, fadeInMs = old.fadeInMs.coerceAtMost(most), fadeOutMs = old.fadeOutMs.coerceAtMost(most)
        )
        OwnMoves.fit(heard, old.keyframes)
    })
}
