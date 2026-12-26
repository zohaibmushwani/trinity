package com.trinity.sample.data.repository

import android.content.Context
import androidx.compose.ui.graphics.Color
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.GlEffectType
import com.trinity.sample.data.model.MusicTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private data class RawEffectJson(
    val id: Int = 0,
    val name: String = "",
    val color: String = "#CC23BDB1",
    val effect: String? = null,
    val effectName: String? = null
)

private data class RawFilterConfig(
    val type: Int = 0,
    val intensity: Float = 1f,
    val lut: String? = null
)

class AssetCatalogRepository(private val context: Context) {
    private val gson = Gson()

    suspend fun loadEffects(): List<EffectPreset> = withContext(Dispatchers.IO) {
        val raw = runCatching {
            val json = context.assets.open("effect.json").bufferedReader().use { it.readText() }
            val type = object : TypeToken<List<RawEffectJson>>() {}.type
            gson.fromJson<List<RawEffectJson>>(json, type) ?: emptyList()
        }.getOrDefault(emptyList())

        val nameMap = mapOf(
            "闪白" to "Flash",
            "两屏" to "2-Split",
            "三屏" to "3-Split",
            "四屏" to "4-Split",
            "六屏" to "6-Split",
            "九屏" to "9-Split",
            "黑白分屏" to "Mono Split",
            "模糊分屏" to "Blur Split",
            "灵魂出窍" to "Soul",
            "抖动" to "Shake",
            "毛刺" to "Glitch",
            "缩放" to "Zoom",
            "70s" to "70s",
            "x-signal" to "X-Signal"
        )

        val splitMap = mapOf(
            "twoScreen" to 2,
            "threeScreen" to 3,
            "fourScreen" to 4,
            "sixScreen" to 6,
            "nineScreen" to 9
        )

        val presets = raw.filter { item ->
            item.effect != null && !item.effect.contains("countDown") && !item.effect.contains("loveSpot")
        }.mapIndexed { idx, item ->
            val folder = item.effect?.substringAfterLast("/") ?: ""
            val engName = nameMap[item.name] ?: item.effectName ?: item.name
            val accent = parseSafeColor(item.color)
            EffectPreset(
                id = idx + 1,
                name = engName,
                effectName = item.effectName ?: engName,
                assetFolder = item.effect.orEmpty(),
                colorHex = item.color,
                accentColor = accent,
                effectType = GlEffectType.fromFolder(folder),
                splitCount = splitMap[folder] ?: 1
            )
        }.toMutableList()

        // Also expose redBlueVertigo bundled shader if present
        if (assetExists("effect/redBlueVertigo/resource/fshader.fs") &&
            presets.none { it.effectType == GlEffectType.RED_BLUE_VERTIGO }
        ) {
            presets += EffectPreset(
                id = presets.size + 1,
                name = "Vertigo",
                effectName = "redBlueVertigo",
                assetFolder = "effect/redBlueVertigo",
                colorHex = "#CCA78BFA",
                accentColor = Color(0xFFA78BFA),
                effectType = GlEffectType.RED_BLUE_VERTIGO,
                splitCount = 1
            )
        }

        presets
    }

    suspend fun loadFilters(): List<FilterPreset> = withContext(Dispatchers.IO) {
        val labelMap = mapOf(
            "baixue" to ("Snow" to FilterGrade(1.06f, 0.82f, 0.04f, 0.96f, 1.0f, 1.08f)),
            "baizan" to ("Bright" to FilterGrade(1.08f, 1.12f, 0.05f, 1.02f, 1.02f, 1.02f)),
            "chahui" to ("Tea" to FilterGrade(1.05f, 0.78f, -0.02f, 1.08f, 0.98f, 0.86f)),
            "chengshi" to ("Urban" to FilterGrade(1.16f, 0.88f, -0.03f, 0.94f, 1.0f, 1.08f)),
            "chulian" to ("Bloom" to FilterGrade(1.04f, 1.14f, 0.03f, 1.08f, 0.96f, 1.02f)),
            "chunjing" to ("Pure" to FilterGrade(1.02f, 0.96f, 0.02f, 0.97f, 1.02f, 1.05f)),
            "chunzhen" to ("Natural" to FilterGrade(1.05f, 1.08f, 0.02f, 1.03f, 1.0f, 0.97f)),
            "chuxin" to ("Fresh" to FilterGrade(1.04f, 1.05f, 0.02f, 0.95f, 1.05f, 1.03f)),
            "danse" to ("Pale" to FilterGrade(0.95f, 0.65f, 0.04f, 1.0f, 0.98f, 0.96f)),
            "daoyu" to ("Island" to FilterGrade(1.10f, 1.18f, 0.01f, 0.92f, 1.04f, 1.10f)),
            "dongren" to ("Vivid" to FilterGrade(1.12f, 1.24f, 0.02f, 1.06f, 0.98f, 0.96f))
        )

        val original = FilterPreset(
            id = "original",
            name = "Original",
            folderName = "",
            thumbnailAssetPath = null,
            lutAssetPath = null,
            defaultIntensity = 1.0f
        )

        val folders = runCatching {
            context.assets.list("filter")?.sorted().orEmpty()
        }.getOrDefault(emptyList())

        val presets = folders.mapNotNull { folder ->
            val info = labelMap[folder] ?: return@mapNotNull null
            val config = runCatching {
                val json = context.assets.open("filter/$folder/config.json")
                    .bufferedReader().use { it.readText() }
                gson.fromJson(json, RawFilterConfig::class.java)
            }.getOrNull()
            val candidateLut = config?.lut?.takeIf { it.isNotBlank() }?.let { "filter/$folder/$it" }
            val verifiedLut = candidateLut?.takeIf { assetExists(it) }
            val g = info.second
            FilterPreset(
                id = folder,
                name = info.first,
                folderName = folder,
                thumbnailAssetPath = "file:///android_asset/filter/$folder/thumbnail.jpg",
                lutAssetPath = verifiedLut,
                defaultIntensity = config?.intensity ?: 1.0f,
                contrast = g.contrast,
                saturation = g.saturation,
                brightness = g.brightness,
                tintRed = g.r,
                tintGreen = g.g,
                tintBlue = g.b
            )
        }

        listOf(original) + presets
    }

    suspend fun ensureBundledMusicTrack(): MusicTrack = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "music").apply { mkdirs() }
        val target = File(dir, "douyin_quanjiwu.mp3")
        if (!target.exists() || target.length() == 0L) {
            context.assets.open("douyin_quanjiwu.mp3").use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }
        val duration = MediaUtils.getAudioDurationMs(target.absolutePath).coerceAtLeast(15_000L)
        MusicTrack(
            id = "bundled_quanjiwu",
            title = "Trinity Beat (Sample)",
            artist = "Bundled Audio Asset",
            path = target.absolutePath,
            durationMs = duration,
            isBundled = true,
            startMs = 0L,
            endMs = duration
        )
    }

    private fun assetExists(path: String): Boolean {
        return try {
            context.assets.open(path).close()
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun parseSafeColor(hex: String): Color {
        return try {
            Color(android.graphics.Color.parseColor(hex))
        } catch (_: Exception) {
            Color(0xFF23BDB1)
        }
    }

    private data class FilterGrade(
        val contrast: Float,
        val saturation: Float,
        val brightness: Float,
        val r: Float,
        val g: Float,
        val b: Float
    )
}
