package com.trinity.sample.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.trinity.sample.data.model.ExportProfile
import com.trinity.sample.data.model.VideoResolutionPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class StudioPreferencesRepository(context: Context) {
    private val dataStore: DataStore<Preferences> = getOrCreateDataStore(context.applicationContext)

    private object Keys {
        val RESOLUTION = stringPreferencesKey("resolution")
        val FRAME_RATE = intPreferencesKey("frame_rate")
        val VIDEO_BITRATE = intPreferencesKey("video_bitrate_kbps")
        val AUDIO_SAMPLE_RATE = intPreferencesKey("audio_sample_rate")
        val AUDIO_BITRATE = intPreferencesKey("audio_bitrate_kbps")
        val HW_DECODE = booleanPreferencesKey("hw_decode")
        val HW_ENCODE = booleanPreferencesKey("hw_encode")
        val MAX_DURATION_MS = longPreferencesKey("max_duration_ms")
        val SAVE_GALLERY = booleanPreferencesKey("save_gallery")
        val BAKE_SHADERS = booleanPreferencesKey("bake_shaders")
    }

    val exportProfileFlow: Flow<ExportProfile> = dataStore.data.map { prefs ->
        val resName = prefs[Keys.RESOLUTION] ?: VideoResolutionPreset.HD_720P.name
        val resolution = VideoResolutionPreset.entries.find { it.name == resName }
            ?: VideoResolutionPreset.HD_720P
        ExportProfile(
            resolution = resolution,
            frameRate = prefs[Keys.FRAME_RATE] ?: 30,
            videoBitRateKbps = prefs[Keys.VIDEO_BITRATE] ?: 4500,
            sampleRateHz = prefs[Keys.AUDIO_SAMPLE_RATE] ?: 44100,
            channelCount = 1,
            audioBitRateKbps = prefs[Keys.AUDIO_BITRATE] ?: 128,
            hardwareDecode = prefs[Keys.HW_DECODE] ?: true,
            hardwareEncode = prefs[Keys.HW_ENCODE] ?: true,
            maxRecordDurationMs = prefs[Keys.MAX_DURATION_MS] ?: 30_000L,
            saveCopyToGallery = prefs[Keys.SAVE_GALLERY] ?: true,
            bakeShaders = prefs[Keys.BAKE_SHADERS] ?: true
        )
    }

    suspend fun updateProfile(profile: ExportProfile) {
        dataStore.edit { prefs ->
            prefs[Keys.RESOLUTION] = profile.resolution.name
            prefs[Keys.FRAME_RATE] = profile.frameRate
            prefs[Keys.VIDEO_BITRATE] = profile.videoBitRateKbps
            prefs[Keys.AUDIO_SAMPLE_RATE] = profile.sampleRateHz
            prefs[Keys.AUDIO_BITRATE] = profile.audioBitRateKbps
            prefs[Keys.HW_DECODE] = profile.hardwareDecode
            prefs[Keys.HW_ENCODE] = profile.hardwareEncode
            prefs[Keys.MAX_DURATION_MS] = profile.maxRecordDurationMs
            prefs[Keys.SAVE_GALLERY] = profile.saveCopyToGallery
            prefs[Keys.BAKE_SHADERS] = profile.bakeShaders
        }
    }

    companion object {
        @Volatile
        private var instance: DataStore<Preferences>? = null

        private fun getOrCreateDataStore(appContext: Context): DataStore<Preferences> {
            return instance ?: synchronized(this) {
                instance ?: PreferenceDataStoreFactory.create(
                    produceFile = { appContext.preferencesDataStoreFile("trinity_studio_prefs") }
                ).also { instance = it }
            }
        }
    }
}
