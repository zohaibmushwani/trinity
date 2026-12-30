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
import com.trinity.sample.data.model.Platform
import com.trinity.sample.data.model.VideoCodec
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
        val VIDEO_CODEC = stringPreferencesKey("video_codec")
        val SAVE_PLACE = stringPreferencesKey("save_place")
        val PREMIUM = booleanPreferencesKey("premium")
        val ASKED_NOTIFICATIONS = booleanPreferencesKey("asked_notifications")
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
            videoCodec = VideoCodec.entries.find { it.name == prefs[Keys.VIDEO_CODEC] } ?: VideoCodec.H264
        )
    }

    /** Premium is a switch in the app for now. Nothing can be bought. */
    val premiumFlow: Flow<Boolean> = dataStore.data.map { it[Keys.PREMIUM] ?: false }

    suspend fun setPremium(isOn: Boolean) {
        dataStore.edit { it[Keys.PREMIUM] = isOn }
    }

    /** Where the last video went. */
    val placeFlow: Flow<Platform> = dataStore.data.map { prefs -> Platform.entries.find { it.name == prefs[Keys.SAVE_PLACE] } ?: Platform.GALLERY }

    suspend fun setPlace(place: Platform) {
        dataStore.edit { it[Keys.SAVE_PLACE] = place.name }
    }

    /** True the first time only, because the user is asked about notifications once. */
    suspend fun mayAskForNotifications(): Boolean {
        var isFirst = false
        dataStore.edit {
            isFirst = it[Keys.ASKED_NOTIFICATIONS] != true
            it[Keys.ASKED_NOTIFICATIONS] = true
        }
        return isFirst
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
            prefs[Keys.VIDEO_CODEC] = profile.videoCodec.name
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
