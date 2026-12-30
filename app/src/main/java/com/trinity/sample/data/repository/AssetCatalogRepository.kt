package com.trinity.sample.data.repository

import android.content.Context
import androidx.annotation.StringRes
import com.google.gson.Gson
import com.trinity.sample.R
import com.trinity.sample.data.model.EffectPreset
import com.trinity.sample.data.model.FilterGroup
import com.trinity.sample.data.model.FilterPreset
import com.trinity.sample.data.model.GlEffectType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class RawFilterConfig(
    val type: Int = 0,
    val intensity: Float = 1f,
    val lut: String? = null
)

class AssetCatalogRepository(private val context: Context) {
    private val gson = Gson()

    /** The number of an effect stays the same for ever, because projects save it. */
    fun effects(): List<EffectPreset> = GlEffectType.entries.filter { it != GlEffectType.NONE }.map { type ->
        val name = context.getString(type.title)
        EffectPreset(id = type.ordinal, name = name, effectName = name, assetFolder = "effect/${type.folderKey}", colorHex = "#B98CFF", effectType = type)
    }

    /** Filters that come with the app, and then the user's own. */
    suspend fun loadFilters(): List<FilterPreset> = withContext(Dispatchers.IO) {
        val original = FilterPreset(id = FilterPreset.NONE, name = context.getString(R.string.filter_none), folderName = "")
        val bundled = BundledFilters.mapNotNull { filter ->
            val config = runCatching {
                val json = context.assets.open("filter/${filter.folder}/config.json").bufferedReader().use { it.readText() }
                gson.fromJson(json, RawFilterConfig::class.java)
            }.getOrNull() ?: return@mapNotNull null
            val table = "filter/${filter.folder}/${config.lut}".takeIf(::assetExists) ?: return@mapNotNull null
            FilterPreset(
                id = filter.folder, name = context.getString(filter.title), folderName = filter.folder, lutAssetPath = table,
                defaultIntensity = config.intensity, group = filter.group,
                tintRed = (filter.tint shr 16 and 255) / 255f, tintGreen = (filter.tint shr 8 and 255) / 255f, tintBlue = (filter.tint and 255) / 255f
            )
        }
        listOf(original) + bundled + ownFilters.list()
    }

    val ownFilters = OwnFilters(context)

    private fun assetExists(path: String): Boolean {
        return try {
            context.assets.open(path).close()
            true
        } catch (_: Exception) {
            false
        }
    }

    /** [tint] is about what the filter does to a grey picture, for when its table cannot be used. */
    private class BundledFilter(val folder: String, @StringRes val title: Int, val group: FilterGroup, val tint: Int)

    private companion object {
        val BundledFilters = listOf(
            BundledFilter("chulian", R.string.filter_blush, FilterGroup.BRIGHT, 0xEFEBFF),
            BundledFilter("baizan", R.string.filter_clear_day, FilterGroup.BRIGHT, 0xE2ECFF),
            BundledFilter("chunzhen", R.string.filter_crisp, FilterGroup.BRIGHT, 0xEAF3FF),
            BundledFilter("chuxin", R.string.filter_fresh, FilterGroup.BRIGHT, 0xD2E6FF),
            BundledFilter("qingchun", R.string.filter_youth, FilterGroup.BRIGHT, 0xBFDDFF),
            BundledFilter("mifentao", R.string.filter_peach, FilterGroup.BRIGHT, 0xE1E4FF),
            BundledFilter("musi", R.string.filter_mousse, FilterGroup.BRIGHT, 0xD9E9FF),
            BundledFilter("rixi", R.string.filter_airy, FilterGroup.BRIGHT, 0xC0E7FF),
            BundledFilter("xiyou", R.string.filter_grapefruit, FilterGroup.BRIGHT, 0xF4E6FF),
            BundledFilter("kekou", R.string.filter_tasty, FilterGroup.WARM, 0xFFFDF7),
            BundledFilter("meiwei", R.string.filter_honey, FilterGroup.WARM, 0xFCFCFF),
            BundledFilter("zhishi", R.string.filter_golden, FilterGroup.WARM, 0xEFF9FF),
            BundledFilter("dongren", R.string.filter_rich, FilterGroup.WARM, 0xDFF5FF),
            BundledFilter("qiangwei", R.string.filter_rose, FilterGroup.WARM, 0xE5F1FF),
            BundledFilter("naicha", R.string.filter_milk_tea, FilterGroup.WARM, 0xF3F4FF),
            BundledFilter("quqi", R.string.filter_biscuit, FilterGroup.WARM, 0xF6EFFF),
            BundledFilter("fanchase", R.string.filter_cocoa, FilterGroup.WARM, 0xE8EEFF),
            BundledFilter("shuguang", R.string.filter_dawn, FilterGroup.WARM, 0xEDF8FF),
            BundledFilter("baixue", R.string.filter_cream, FilterGroup.WARM, 0xDEF3FF),
            BundledFilter("xiannei", R.string.filter_evening, FilterGroup.WARM, 0xFFF0F8),
            BundledFilter("qingxin", R.string.filter_breeze, FilterGroup.COOL, 0xEBF4FF),
            BundledFilter("qingliang", R.string.filter_mint, FilterGroup.COOL, 0xD9EFFF),
            BundledFilter("weilan", R.string.filter_lagoon, FilterGroup.COOL, 0xE9E6FF),
            BundledFilter("sujing", R.string.filter_calm, FilterGroup.COOL, 0xCFE5FF),
            BundledFilter("chengshi", R.string.filter_city, FilterGroup.COOL, 0xDDEEFF),
            BundledFilter("peilan", R.string.filter_denim, FilterGroup.COOL, 0xD3E3FF),
            BundledFilter("haitang", R.string.filter_indigo, FilterGroup.COOL, 0xC1DBFF),
            BundledFilter("nianhua", R.string.filter_night_sky, FilterGroup.COOL, 0xB0D6FF),
            BundledFilter("riza", R.string.filter_deep_sea, FilterGroup.COOL, 0xC5DDFF),
            BundledFilter("zhongxia", R.string.filter_haze, FilterGroup.COOL, 0xD0E4FF),
            BundledFilter("jiaotang", R.string.filter_cinema, FilterGroup.FILM, 0xDAF8FF),
            BundledFilter("pailide", R.string.filter_instant, FilterGroup.FILM, 0xEDF4FF),
            BundledFilter("moka", R.string.filter_mocha, FilterGroup.FILM, 0xFFF8F9),
            BundledFilter("luomio", R.string.filter_moss, FilterGroup.FILM, 0xF2FFFB),
            BundledFilter("daoyu", R.string.filter_island, FilterGroup.FILM, 0xB4CFFF),
            BundledFilter("hupo", R.string.filter_dusty, FilterGroup.FILM, 0xFFF8FC),
            BundledFilter("chunjing", R.string.filter_soft, FilterGroup.FILM, 0xE2F5FF),
            BundledFilter("suannai", R.string.filter_faded, FilterGroup.FILM, 0xD6E7FF),
            BundledFilter("wubangtuo", R.string.filter_postcard, FilterGroup.FILM, 0xE1FFF8),
            BundledFilter("feifan", R.string.filter_velvet, FilterGroup.FILM, 0xDBDDFF),
            BundledFilter("guowang", R.string.filter_silver, FilterGroup.BOLD, 0xD7EAFF),
            BundledFilter("shenhei", R.string.filter_ink, FilterGroup.BOLD, 0xDDEEFF),
            BundledFilter("chahui", R.string.filter_smoke, FilterGroup.BOLD, 0xC4CCFF),
            BundledFilter("shankuju", R.string.filter_sunset, FilterGroup.BOLD, 0xFFCAAE),
            BundledFilter("danse", R.string.filter_pop_art, FilterGroup.BOLD, 0xCBA7FF),
            BundledFilter("dujiaoshou", R.string.filter_candy, FilterGroup.BOLD, 0xFFC2EB),
            BundledFilter("hongse", R.string.filter_red, FilterGroup.BOLD, 0xFF8996)
        )
    }
}

@get:StringRes
private val GlEffectType.title: Int
    get() = when (this) {
        GlEffectType.NONE -> R.string.effect_none
        GlEffectType.FLASH_WHITE -> R.string.effect_flash
        GlEffectType.SPLIT_2 -> R.string.effect_two
        GlEffectType.SPLIT_3 -> R.string.effect_three
        GlEffectType.SPLIT_4 -> R.string.effect_four
        GlEffectType.SPLIT_6 -> R.string.effect_six
        GlEffectType.SPLIT_9 -> R.string.effect_nine
        GlEffectType.MONO_SPLIT -> R.string.effect_grey_bands
        GlEffectType.BLUR_SPLIT -> R.string.effect_blur_bands
        GlEffectType.SOUL_SCALE -> R.string.effect_soul
        GlEffectType.SHAKE -> R.string.effect_shake
        GlEffectType.GLITCH -> R.string.effect_glitch
        GlEffectType.ZOOM_IN_OUT -> R.string.effect_zoom
        GlEffectType.VINTAGE_70S -> R.string.effect_seventies
        GlEffectType.X_SIGNAL -> R.string.effect_bad_signal
        GlEffectType.RED_BLUE_VERTIGO -> R.string.effect_dizzy
        GlEffectType.GRAIN -> R.string.effect_grain
        GlEffectType.OLD_FILM -> R.string.effect_old_film
        GlEffectType.LIGHT_LEAK -> R.string.effect_light_leak
        GlEffectType.RAINBOW_EDGES -> R.string.effect_rainbow_edges
        GlEffectType.PIXELS -> R.string.effect_pixels
        GlEffectType.MIRROR -> R.string.effect_mirror
        GlEffectType.KALEIDOSCOPE -> R.string.effect_kaleidoscope
        GlEffectType.HEARTBEAT -> R.string.effect_heartbeat
        GlEffectType.STROBE -> R.string.effect_strobe
        GlEffectType.SNOW -> R.string.effect_snow
        GlEffectType.RAIN -> R.string.effect_rain
        GlEffectType.SPARKLE -> R.string.effect_sparkle
        GlEffectType.FISH_EYE -> R.string.effect_fish_eye
        GlEffectType.NIGHT_VISION -> R.string.effect_night_vision
        GlEffectType.COMIC -> R.string.effect_comic
    }
