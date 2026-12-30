package com.trinity.sample.domain.engine

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.EffectSegment

/** Which effect is on at a moment. Only one is seen at a time: the last one added. */
object Effects {
    /** An effect that would be shorter than this is not cut to make room for the next one. */
    private const val SHORTEST_MS = 300L

    fun at(project: EditorSnapshot, timeMs: Long): EffectSegment? =
        project.seenAt(timeMs).let { at -> project.appliedEffects.lastOrNull { at >= it.startMs && at < it.endMs } }

    /** The effect with [selectedId], or else the one that is on at [timeMs]. */
    fun chosen(project: EditorSnapshot, selectedId: String?, timeMs: Long): EffectSegment? =
        project.appliedEffects.find { it.id == selectedId } ?: at(project, timeMs)

    /** The effect that is [chosen] becomes [preset]. Without one, a new effect fills [room]. */
    fun choose(project: EditorSnapshot, timeMs: Long, preset: EffectPreset, room: Pair<Long, Long>, selectedId: String? = null): EditorSnapshot {
        val here = chosen(project, selectedId, timeMs) ?: run {
            val (start, end) = room
            val next = project.appliedEffects.map { it.startMs }.filter { it >= start + SHORTEST_MS }.minOrNull()
            return project.copy(appliedEffects = project.appliedEffects + EffectSegment(preset = preset, startMs = start, endMs = minOf(end, next ?: end)))
        }
        return project.copy(appliedEffects = project.appliedEffects.map { if (it.id == here.id) it.copy(preset = preset) else it })
    }
}
