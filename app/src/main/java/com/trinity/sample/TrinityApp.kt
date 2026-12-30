package com.trinity.sample

import android.app.Application
import android.util.LruCache
import com.trinity.sample.camera.LiveLook
import com.trinity.sample.data.repository.AssetCatalogRepository
import com.trinity.sample.data.repository.CoverPictures
import com.trinity.sample.data.repository.OwnTitleStyles
import com.trinity.sample.data.repository.StudioPreferencesRepository
import com.trinity.sample.domain.engine.DraftRepository
import com.trinity.sample.domain.engine.JsonDraftRepository
import com.trinity.sample.engine.ClipReverser
import com.trinity.sample.engine.PcmCache
import com.trinity.sample.engine.PhoneSaveTools
import com.trinity.sample.engine.ProjectExporter
import com.trinity.sample.engine.SaveCenter
import com.trinity.sample.engine.SaveService
import com.trinity.sample.engine.TextFonts
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow

/** Objects that live as long as the app. */
class AppContainer(application: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val assetCatalogRepository = AssetCatalogRepository(application)
    val preferencesRepository = StudioPreferencesRepository(application)
    val draftRepository: DraftRepository = JsonDraftRepository(application)
    val ownStyles = OwnTitleStyles(File(application.filesDir, "title_styles.json"))
    val pcmCache = PcmCache(application)
    val projectExporter = ProjectExporter(application, pcmCache)
    val clipReverser = ClipReverser(application, pcmCache)

    val saveCenter = SaveCenter(scope, PhoneSaveTools(application, projectExporter))
    val coverPictures = CoverPictures(application)

    /** What is chosen on the camera. Not part of any project. */
    val liveLook = MutableStateFlow(LiveLook())

    private val levels = LruCache<String, List<Float>>(24)

    suspend fun soundLevels(path: String): List<Float> =
        levels.get(path) ?: pcmCache.levels(path).also { if (it.isNotEmpty()) levels.put(path, it) }
}

class TrinityApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        TextFonts.init(this)
        container = AppContainer(this)
        SaveService.makeChannels(this)
    }
}
