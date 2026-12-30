package com.trinity.sample.camera

import com.trinity.sample.data.model.ClipLook
import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.EffectSegment
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.GlEffectType
import com.trinity.sample.data.model.MediaClip
import com.trinity.sample.domain.engine.ClipLooks
import com.trinity.sample.engine.Layer
import com.trinity.sample.engine.Scene
import com.trinity.sample.engine.UvMap

/** What is chosen on the camera. It is drawn into the recording and has nothing to do with the filter of the project. */
data class LiveLook(
    val filterId: String = FilterPreset.NONE,
    val filterStrength: Float = 1f,
    val effect: GlEffectType = GlEffectType.NONE,
    val effectStrength: Float = 1f,
    val faces: FaceLook = FaceLook(),
    val backdrop: BackdropLook = BackdropLook()
) {
    val hasFilter: Boolean get() = filterId != FilterPreset.NONE
    val isPlain: Boolean get() = !hasFilter && effect == GlEffectType.NONE && !faces.isOn && !backdrop.isOn
}

internal object LiveLooks {
    /** The filter [by] places after the chosen one. After the last comes "None" again. */
    fun next(look: LiveLook, filters: List<FilterPreset>, by: Int): LiveLook {
        if (filters.isEmpty()) return look
        val at = filters.indexOfFirst { it.id == look.filterId }.coerceAtLeast(0)
        return choose(look, filters[Math.floorMod(at + by, filters.size)])
    }

    /** A filter starts at its own usual strength. Choosing it again keeps what was set. */
    fun choose(look: LiveLook, filter: FilterPreset): LiveLook =
        if (filter.id == look.filterId) look else look.copy(filterId = filter.id, filterStrength = filter.defaultIntensity)

    fun choose(look: LiveLook, effect: GlEffectType): LiveLook =
        if (effect == look.effect) look else look.copy(effect = effect, effectStrength = 1f)

    /**
     * The look of a clip from the camera, whose picture is finished. Only a project with colours of its own needs one,
     * to keep them off this clip. A filter that is chosen later for the whole video still reaches it.
     */
    fun forClip(project: EditorSnapshot): ClipLook? = ClipLook().takeIf { it != ClipLooks.of(project, null) }

    /**
     * How the C++ engine draws a camera picture of this size. The editor's own [Scene] works it out, as for a clip with
     * this filter and effect. The picture is a texture whose first row is the lowest one.
     */
    fun layer(look: LiveLook, filter: FilterPreset?, width: Int, height: Int, isMirrored: Boolean): Layer {
        val effect = EffectSegment(
            preset = EffectPreset(look.effect.ordinal, "", "", "", "", effectType = look.effect), endMs = Long.MAX_VALUE, strength = look.effectStrength
        )
        val project = EditorSnapshot(
            clips = listOf(MediaClip(id = "live", path = "live", durationMs = 1_000L, width = width, height = height)),
            selectedFilterId = filter?.id ?: FilterPreset.NONE, filterIntensity = look.filterStrength,
            appliedEffects = if (look.effect == GlEffectType.NONE) emptyList() else listOf(effect)
        )
        val drawn = Scene(project, listOfNotNull(filter)).at(0.0).single().layer
        return drawn.copy(uv = UvMap(a = if (isMirrored) -1f else 1f, d = -1f, tx = if (isMirrored) 1f else 0f, ty = 1f))
    }

    /** Where [Layer.pack] puts the time of the effect. It is the only number that changes from picture to picture. */
    const val EFFECT_SECONDS = 54
}
