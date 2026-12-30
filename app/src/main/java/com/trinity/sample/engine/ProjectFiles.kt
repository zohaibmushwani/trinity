package com.trinity.sample.engine

import com.trinity.sample.data.model.EditorSnapshot
import com.trinity.sample.data.model.FilterPreset
import java.io.File

/** The files that a project is drawn and heard from, by the names that the user knows. */
internal class ProjectFiles(private val project: EditorSnapshot, filters: List<FilterPreset>, private val backgroundName: String) {
    private val background = project.canvasConfig.let { config -> config.backgroundImagePath.takeIf { Scene.showsBackground(config) } }
    // Those of the app itself are not files, and cannot get lost.
    private val ownFilters = (project.clips.map { it.look?.filterId ?: project.selectedFilterId }).toSet()
        .mapNotNull { id -> filters.find { it.id == id && it.id != FilterPreset.NONE } }.filter { it.lutAssetPath?.startsWith("/") == true }

    /** The name of the first one that is gone, or null. */
    fun missing(): String? = (
        project.clips.map { (if (it.isFreezeFrame) it.freezeImagePath else null) ?: it.path } +
            project.pipOverlays.map { it.path } + project.sounds.map { it.path } +
            listOfNotNull(background) + ownFilters.mapNotNull { it.lutAssetPath }
        ).firstOrNull { !File(it).exists() }?.let(::name)

    /** What the user calls the file at [path]. Words of a title are their own name. */
    fun name(path: String): String {
        val name = project.clips.find { it.path == path || it.freezeImagePath == path }?.displayName
            ?: project.pipOverlays.find { it.path == path }?.displayName
            ?: project.sounds.find { it.path == path }?.title
            ?: ownFilters.find { it.lutAssetPath == path }?.name
            ?: backgroundName.takeIf { path == background }
        return name?.takeIf { it.isNotBlank() } ?: (if (path.startsWith("/")) File(path).name else path).replace('\n', ' ').take(LONGEST_NAME)
    }

    private companion object {
        const val LONGEST_NAME = 40
    }
}
