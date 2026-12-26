package com.trinity.sample

import android.app.Application
import android.util.LruCache
import com.trinity.sample.data.repository.AssetCatalogRepository
import com.trinity.sample.data.repository.StudioPreferencesRepository
import com.trinity.sample.domain.engine.DraftRepository
import com.trinity.sample.domain.engine.JsonDraftRepository
import com.trinity.sample.engine.PcmCache
import com.trinity.sample.engine.ProjectExporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Objects that live as long as the app. */
class AppContainer(application: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val assetCatalogRepository = AssetCatalogRepository(application)
    val preferencesRepository = StudioPreferencesRepository(application)
    val draftRepository: DraftRepository = JsonDraftRepository(application)
    val pcmCache = PcmCache(application)
    val projectExporter = ProjectExporter(application, pcmCache)

    private val levels = LruCache<String, List<Float>>(24)

    suspend fun soundLevels(path: String): List<Float> =
        levels.get(path) ?: pcmCache.levels(path).also { if (it.isNotEmpty()) levels.put(path, it) }
}

class TrinityApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
