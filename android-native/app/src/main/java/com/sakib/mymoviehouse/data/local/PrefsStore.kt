package com.sakib.mymoviehouse.data.local

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.sakib.mymoviehouse.data.model.Meta
import com.sakib.mymoviehouse.data.model.PlatformPreset
import com.sakib.mymoviehouse.data.model.WatchProgress
import com.sakib.mymoviehouse.data.remote.TmdbClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persistent SharedPreferences store (backed up via Android Auto Backup):
 * - TMDB v3 API key
 * - Watchlist (Library)
 * - Continue Watching progress
 * - Home catalog section preferences & custom streaming platforms
 * - Playback defaults & recent searches
 */
object PrefsStore {

    private const val PREFS_NAME = "mmh_prefs"
    private const val KEY_TMDB_API_KEY = "tmdb_api_key"
    private const val KEY_WATCHLIST = "watchlist_json"
    private const val KEY_PROGRESS = "continue_watching_json"
    private const val KEY_HOME_SECTIONS = "home_catalog_sections_json"
    private const val KEY_RECENT_SEARCHES = "recent_searches_json"
    private const val KEY_PREF_QUALITY = "preferred_quality"
    private const val KEY_PREF_AUDIO = "preferred_audio_lang"
    private const val KEY_CUSTOM_PLATFORMS = "custom_streaming_platforms_json"

    private val gson = Gson()
    private var prefs: SharedPreferences? = null

    private val _tmdbApiKey = MutableStateFlow("")
    val tmdbApiKey: StateFlow<String> = _tmdbApiKey.asStateFlow()

    private val _watchlist = MutableStateFlow<List<Meta>>(emptyList())
    val watchlist: StateFlow<List<Meta>> = _watchlist.asStateFlow()

    private val _continueWatching = MutableStateFlow<List<WatchProgress>>(emptyList())
    val continueWatching: StateFlow<List<WatchProgress>> = _continueWatching.asStateFlow()

    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()

    private val _preferredQuality = MutableStateFlow("auto")
    val preferredQuality: StateFlow<String> = _preferredQuality.asStateFlow()

    private val _preferredAudio = MutableStateFlow("auto")
    val preferredAudio: StateFlow<String> = _preferredAudio.asStateFlow()

    private val _customPlatforms = MutableStateFlow<List<PlatformPreset>>(emptyList())
    val customPlatforms: StateFlow<List<PlatformPreset>> = _customPlatforms.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sp

        _tmdbApiKey.value = sp.getString(KEY_TMDB_API_KEY, "") ?: ""
        _watchlist.value = loadWatchlist(sp)
        _continueWatching.value = loadProgress(sp)
        _recentSearches.value = loadRecentSearches(sp)
        _preferredQuality.value = sp.getString(KEY_PREF_QUALITY, "auto") ?: "auto"
        _preferredAudio.value = sp.getString(KEY_PREF_AUDIO, "auto") ?: "auto"
        _customPlatforms.value = loadCustomPlatforms(sp)

        LocalSourcesStore.init(context.applicationContext)
    }

    // ─── TMDB API Key ───
    fun getTmdbApiKey(): String = _tmdbApiKey.value

    fun setTmdbApiKey(key: String): String {
        val clean = key.trim()
        _tmdbApiKey.value = clean
        prefs?.edit()?.putString(KEY_TMDB_API_KEY, clean)?.apply()
        return clean
    }

    // ─── Custom Streaming Platforms ───
    fun getCustomPlatforms(): List<PlatformPreset> = _customPlatforms.value

    fun addCustomPlatform(
        name: String,
        category: String,
        badge: String,
        accentHex: Long = 0xFF2563EB,
    ): PlatformPreset? {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return null
        val created = PlatformPreset(
            id = "custom-${System.currentTimeMillis()}",
            name = cleanName,
            category = category.ifBlank { "global" },
            accentHex = accentHex,
            badge = badge.trim().ifBlank { "Custom" },
            isCustom = true,
        )
        val updated = listOf(created) + _customPlatforms.value
        _customPlatforms.value = updated
        prefs?.edit()?.putString(KEY_CUSTOM_PLATFORMS, gson.toJson(updated))?.apply()
        return created
    }

    fun removeCustomPlatform(id: String) {
        val updated = _customPlatforms.value.filterNot { it.id == id }
        _customPlatforms.value = updated
        prefs?.edit()?.putString(KEY_CUSTOM_PLATFORMS, gson.toJson(updated))?.apply()
    }

    // ─── Watchlist (Library) ───
    fun isInWatchlist(id: String): Boolean = _watchlist.value.any { it.id == id }

    fun toggleWatchlist(meta: Meta): Boolean {
        val current = _watchlist.value.toMutableList()
        val exists = current.any { it.id == meta.id }
        if (exists) {
            current.removeAll { it.id == meta.id }
        } else {
            current.add(0, meta)
        }
        _watchlist.value = current
        prefs?.edit()?.putString(KEY_WATCHLIST, gson.toJson(current))?.apply()
        return !exists
    }

    fun clearWatchlist() {
        _watchlist.value = emptyList()
        prefs?.edit()?.remove(KEY_WATCHLIST)?.apply()
    }

    // ─── Continue Watching (Progress) ───
    fun saveWatchProgress(entry: WatchProgress) {
        if (entry.id.isBlank()) return
        val current = _continueWatching.value.toMutableList()
        current.removeAll { it.id == entry.id }
        current.add(0, entry.copy(updatedAt = System.currentTimeMillis()))
        val trimmed = current.take(25)
        _continueWatching.value = trimmed
        prefs?.edit()?.putString(KEY_PROGRESS, gson.toJson(trimmed))?.apply()
    }

    fun getWatchProgress(id: String): WatchProgress? =
        _continueWatching.value.firstOrNull { it.id == id }

    fun removeWatchProgress(id: String) {
        val updated = _continueWatching.value.filterNot { it.id == id }
        _continueWatching.value = updated
        prefs?.edit()?.putString(KEY_PROGRESS, gson.toJson(updated))?.apply()
    }

    fun clearWatchProgress() {
        _continueWatching.value = emptyList()
        prefs?.edit()?.remove(KEY_PROGRESS)?.apply()
    }

    // ─── Recent Searches ───
    fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        val updated = (listOf(clean) + _recentSearches.value.filterNot {
            it.equals(clean, ignoreCase = true)
        }).take(10)
        _recentSearches.value = updated
        prefs?.edit()?.putString(KEY_RECENT_SEARCHES, gson.toJson(updated))?.apply()
    }

    fun clearRecentSearches() {
        _recentSearches.value = emptyList()
        prefs?.edit()?.remove(KEY_RECENT_SEARCHES)?.apply()
    }

    // ─── Home Catalog Section Keys ───
    fun hasSavedHomeSections(): Boolean = prefs?.contains(KEY_HOME_SECTIONS) == true

    fun getEnabledHomeSections(): List<String> {
        val raw = prefs?.getString(KEY_HOME_SECTIONS, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<String>>() {}.type
            gson.fromJson(raw, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun setEnabledHomeSections(keys: List<String>) {
        prefs?.edit()?.putString(KEY_HOME_SECTIONS, gson.toJson(keys))?.apply()
    }

    fun clearEnabledHomeSections() {
        prefs?.edit()?.remove(KEY_HOME_SECTIONS)?.apply()
    }

    // ─── Playback Defaults & PotPlayer EQ / Subtitle Preferences ───
    fun setPreferredQuality(quality: String) {
        _preferredQuality.value = quality
        prefs?.edit()?.putString(KEY_PREF_QUALITY, quality)?.apply()
    }

    fun setPreferredAudio(lang: String) {
        _preferredAudio.value = lang
        prefs?.edit()?.putString(KEY_PREF_AUDIO, lang)?.apply()
    }

    fun getEqPreset(): String = prefs?.getString("mmh_eq_preset", "normal") ?: "normal"
    fun getEqIntensity(): Int = prefs?.getInt("mmh_eq_intensity", 100) ?: 100
    fun getEqBrightness(): Int = prefs?.getInt("mmh_eq_brightness", 100) ?: 100
    fun getEqContrast(): Int = prefs?.getInt("mmh_eq_contrast", 100) ?: 100
    fun getEqSaturation(): Int = prefs?.getInt("mmh_eq_saturation", 100) ?: 100
    fun getEqGamma(): Int = prefs?.getInt("mmh_eq_gamma", 100) ?: 100
    fun getEqHue(): Int = prefs?.getInt("mmh_eq_hue", 0) ?: 0
    fun getEqSharpness(): Int = prefs?.getInt("mmh_eq_sharpness", 0) ?: 0

    fun saveEqSettings(
        preset: String,
        intensity: Int,
        brightness: Int,
        contrast: Int,
        saturation: Int,
        sharpness: Int,
        gamma: Int = 100,
        hue: Int = 0,
    ) {
        prefs?.edit()
            ?.putString("mmh_eq_preset", preset)
            ?.putInt("mmh_eq_intensity", intensity)
            ?.putInt("mmh_eq_brightness", brightness)
            ?.putInt("mmh_eq_contrast", contrast)
            ?.putInt("mmh_eq_saturation", saturation)
            ?.putInt("mmh_eq_sharpness", sharpness)
            ?.putInt("mmh_eq_gamma", gamma)
            ?.putInt("mmh_eq_hue", hue)
            ?.apply()
    }

    fun getSubtitleSize(): String = prefs?.getString("mmh_sub_size", "normal") ?: "normal"
    fun setSubtitleSize(size: String) {
        prefs?.edit()?.putString("mmh_sub_size", size)?.apply()
    }

    fun getAudioMode(): String = prefs?.getString("mmh_audio_mode", "normal") ?: "normal"
    fun setAudioMode(mode: String) {
        prefs?.edit()?.putString("mmh_audio_mode", mode)?.apply()
    }

    // ─── Collapsible Accordion Sections State ───
    fun isSectionExpanded(sectionId: String, default: Boolean = false): Boolean {
        return prefs?.getBoolean("sec_exp_$sectionId", default) ?: default
    }

    fun setSectionExpanded(sectionId: String, expanded: Boolean) {
        prefs?.edit()?.putBoolean("sec_exp_$sectionId", expanded)?.apply()
    }

    // ─── Trailer Autoplay & Sound Settings ───
    fun isAutoplayTrailers(): Boolean = prefs?.getBoolean("trailer_autoplay", true) ?: true
    fun setAutoplayTrailers(enabled: Boolean) {
        prefs?.edit()?.putBoolean("trailer_autoplay", enabled)?.apply()
    }

    fun isTrailerSoundMuted(): Boolean = prefs?.getBoolean("trailer_sound_muted", true) ?: true
    fun setTrailerSoundMuted(muted: Boolean) {
        prefs?.edit()?.putBoolean("trailer_sound_muted", muted)?.apply()
    }

    // ─── 24h Trailer Cache (TTL 24 hours) ───
    fun getTrailerCache(cacheKey: String): String? {
        val sp = prefs ?: return null
        val timeKey = "trailer_ts_$cacheKey"
        val valKey = "trailer_val_$cacheKey"
        val timestamp = sp.getLong(timeKey, 0L)
        if (timestamp == 0L || System.currentTimeMillis() - timestamp > 24 * 60 * 60 * 1000L) {
            return null
        }
        return sp.getString(valKey, null)
    }

    fun setTrailerCache(cacheKey: String, trailerData: String) {
        val sp = prefs ?: return
        val timeKey = "trailer_ts_$cacheKey"
        val valKey = "trailer_val_$cacheKey"
        sp.edit()
            .putLong(timeKey, System.currentTimeMillis())
            .putString(valKey, trailerData)
            .apply()
    }

    private fun loadWatchlist(sp: SharedPreferences): List<Meta> {
        val raw = sp.getString(KEY_WATCHLIST, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<Meta>>() {}.type
            gson.fromJson(raw, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadProgress(sp: SharedPreferences): List<WatchProgress> {
        val raw = sp.getString(KEY_PROGRESS, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<WatchProgress>>() {}.type
            gson.fromJson(raw, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadRecentSearches(sp: SharedPreferences): List<String> {
        val raw = sp.getString(KEY_RECENT_SEARCHES, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<String>>() {}.type
            gson.fromJson(raw, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun loadCustomPlatforms(sp: SharedPreferences): List<PlatformPreset> {
        val raw = sp.getString(KEY_CUSTOM_PLATFORMS, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<PlatformPreset>>() {}.type
            gson.fromJson(raw, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }
}
