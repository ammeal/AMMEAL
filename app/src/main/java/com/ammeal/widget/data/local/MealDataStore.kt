package com.ammeal.widget.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ammeal.widget.data.model.AppSettings
import com.ammeal.widget.data.model.MealCache
import com.ammeal.widget.data.model.MealType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.ammealDataStore: DataStore<Preferences> by preferencesDataStore(name = "ammeal_prefs")

@Serializable
enum class WidgetDisplayMode {
    TODAY,
    WEEKLY
}

@Serializable
data class WidgetConfig(
    val mode: WidgetDisplayMode = WidgetDisplayMode.TODAY,
    val selectedDate: String? = null,
    val selectedDateSetOn: String? = null,
    val selectedMealTab: MealType? = null,
    val selectedMealTabDate: String? = null
)

class MealDataStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val mealCacheFlow: Flow<MealCache> = context.ammealDataStore.data.map { prefs ->
        decodeCache(prefs[KEY_MEAL_CACHE])
    }

    val appSettingsFlow: Flow<AppSettings> = context.ammealDataStore.data.map { prefs ->
        decodeSettings(prefs[KEY_APP_SETTINGS])
    }

    fun widgetConfigFlow(glanceIdKey: String): Flow<WidgetConfig> =
        context.ammealDataStore.data.map { prefs ->
            decodeConfig(prefs[widgetConfigKey(glanceIdKey)])
        }

    suspend fun getMealCache(): MealCache = mealCacheFlow.first()

    suspend fun saveMealCache(cache: MealCache) {
        context.ammealDataStore.edit { prefs ->
            prefs[KEY_MEAL_CACHE] = json.encodeToString(cache)
        }
    }

    suspend fun getAppSettings(): AppSettings = appSettingsFlow.first()

    suspend fun saveAppSettings(settings: AppSettings) {
        context.ammealDataStore.edit { prefs ->
            prefs[KEY_APP_SETTINGS] = json.encodeToString(settings)
        }
    }

    suspend fun getWidgetConfig(glanceIdKey: String): WidgetConfig {
        val prefs = context.ammealDataStore.data.first()
        return decodeConfig(prefs[widgetConfigKey(glanceIdKey)])
    }

    suspend fun saveWidgetConfig(glanceIdKey: String, config: WidgetConfig) {
        context.ammealDataStore.edit { prefs ->
            prefs[widgetConfigKey(glanceIdKey)] = json.encodeToString(config)
        }
    }

    suspend fun removeWidgetConfig(glanceIdKey: String) {
        context.ammealDataStore.edit { prefs ->
            prefs.remove(widgetConfigKey(glanceIdKey))
        }
    }

    private fun decodeCache(raw: String?): MealCache {
        if (raw.isNullOrBlank()) return MealCache()
        return runCatching { json.decodeFromString<MealCache>(raw) }
            .getOrDefault(MealCache())
    }

    private fun decodeConfig(raw: String?): WidgetConfig {
        if (raw.isNullOrBlank()) return WidgetConfig()
        return runCatching { json.decodeFromString<WidgetConfig>(raw) }
            .getOrDefault(WidgetConfig())
    }

    private fun decodeSettings(raw: String?): AppSettings {
        if (raw.isNullOrBlank()) return AppSettings()
        return runCatching { json.decodeFromString<AppSettings>(raw) }
            .getOrDefault(AppSettings())
    }

    companion object {
        private val KEY_MEAL_CACHE = stringPreferencesKey("meal_cache_json")
        private val KEY_APP_SETTINGS = stringPreferencesKey("app_settings_json")
        private fun widgetConfigKey(glanceIdKey: String) =
            stringPreferencesKey("widget_config_$glanceIdKey")
    }
}
