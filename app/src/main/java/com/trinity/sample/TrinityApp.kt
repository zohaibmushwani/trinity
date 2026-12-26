package com.trinity.sample

import android.app.Application
import com.trinity.sample.data.repository.AssetCatalogRepository
import com.trinity.sample.data.repository.GlBakedExportStrategy
import com.trinity.sample.data.repository.StudioPreferencesRepository
import com.trinity.sample.data.repository.VideoExportEngine
import com.trinity.sample.domain.engine.BuiltInToolExtension
import com.trinity.sample.domain.engine.DefaultMediaImportValidator
import com.trinity.sample.domain.engine.DefaultTimelineMathEngine
import com.trinity.sample.domain.engine.DraftRepository
import com.trinity.sample.domain.engine.EditorToolExtension
import com.trinity.sample.domain.engine.ExportStrategy
import com.trinity.sample.domain.engine.JsonDraftRepository
import com.trinity.sample.domain.engine.MediaImportValidator
import com.trinity.sample.domain.engine.TimelineMathEngine
import com.trinity.sample.domain.engine.ToolCategory

/**
 * Manual Dependency Injection container following SOLID principles.
 * Replace or extend any implementation here without modifying UI or ViewModel code.
 */
class AppContainer(application: Application) {
    val assetCatalogRepository = AssetCatalogRepository(application)
    val preferencesRepository = StudioPreferencesRepository(application)
    val timelineMathEngine: TimelineMathEngine = DefaultTimelineMathEngine()
    val mediaImportValidator: MediaImportValidator = DefaultMediaImportValidator()
    val draftRepository: DraftRepository = JsonDraftRepository(application)

    val bakedExportStrategy = GlBakedExportStrategy(application, mediaImportValidator)
    val fastRemuxStrategy = VideoExportEngine(application, mediaImportValidator)
    val exportStrategy: ExportStrategy = bakedExportStrategy

    /** Extensible registry of editor modules (OCP: add new tools in one line). */
    val registeredExtensions: List<EditorToolExtension> = listOf(
        BuiltInToolExtension("ext_canvas", "Smart Canvas", "Fill, Fit & GPU Blur BG across every ratio", ToolCategory.TIMELINE),
        BuiltInToolExtension("ext_lut", "512×512 LUTs", "Real OpenGL ES 3D-LUT color grading", ToolCategory.COLOR),
        BuiltInToolExtension("ext_fx", "GLSL Shaders", "15 animated FX shaders baked on export", ToolCategory.COLOR),
        BuiltInToolExtension("ext_curve", "Speed Curves", "Montage, Hero, Bullet & Jump Cut ramps", ToolCategory.TIMELINE),
        BuiltInToolExtension("ext_keyframe", "Keyframes", "Scale, pan, rotate & opacity pins", ToolCategory.TIMELINE),
        BuiltInToolExtension("ext_pip", "Stickers & PIP", "Draggable overlays & picture-in-picture", ToolCategory.OVERLAY),
        BuiltInToolExtension("ext_voice", "Voiceover & Beat", "Waveform peaks, beat pins & mic recorder", ToolCategory.AUDIO)
    )
}

class TrinityApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
