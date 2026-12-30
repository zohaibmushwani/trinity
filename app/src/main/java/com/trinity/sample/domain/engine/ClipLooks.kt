package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.ClipLook
import com.trinity.sample.data.model.ColorAdjustments
import com.trinity.sample.data.model.EditorSnapshot

/**
 * Filter and colours, of the whole video or of one clip. The functions take the id of that clip,
 * or null for the whole video. A change for the whole video also reaches clips with a look of
 * their own, because the user asked for all of it.
 */
object ClipLooks {
    fun of(p: EditorSnapshot, clipId: String?): ClipLook =
        p.clips.find { it.id == clipId }?.look ?: ClipLook(p.selectedFilterId, p.filterIntensity, p.adjustments)

    fun setFilter(p: EditorSnapshot, clipId: String?, filterId: String, intensity: Float) =
        change(p, clipId) { it.copy(filterId = filterId, filterIntensity = intensity) }

    fun setIntensity(p: EditorSnapshot, clipId: String?, intensity: Float): EditorSnapshot {
        val filter = of(p, clipId).filterId
        // The strength of another filter, on a clip with its own, stays.
        return change(p, clipId) { if (it.filterId == filter) it.copy(filterIntensity = intensity.coerceIn(0f, 1f)) else it }
    }

    fun adjust(p: EditorSnapshot, clipId: String?, turn: (ColorAdjustments) -> ColorAdjustments) =
        change(p, clipId) { it.copy(adjustments = turn(it.adjustments)) }

    /** The clip goes along with the whole video again. */
    fun follow(p: EditorSnapshot, clipId: String) = p.copy(clips = p.clips.map { if (it.id == clipId) it.copy(look = null) else it })

    private fun change(p: EditorSnapshot, clipId: String?, change: (ClipLook) -> ClipLook): EditorSnapshot {
        if (clipId != null) {
            val look = change(of(p, clipId))
            return p.copy(clips = p.clips.map { if (it.id == clipId) it.copy(look = look) else it })
        }
        val all = change(of(p, null))
        return p.copy(
            selectedFilterId = all.filterId, filterIntensity = all.filterIntensity, adjustments = all.adjustments,
            clips = p.clips.map { clip -> clip.copy(look = clip.look?.let(change)?.takeIf { it != all }) }
        )
    }
}
