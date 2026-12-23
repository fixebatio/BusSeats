package com.example.busseats

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.busseats.model.SearchMode
import org.json.JSONArray
import org.json.JSONObject

/// Варианты темы оформления в настройках приложения.
enum class AppTheme(val id: String, val title: String, val description: String) {
    System("system", "Системная", "Как на телефоне"),
    Light("light", "Светлая", "Светлый фон"),
    Dark("dark", "Тёмная", "Тёмно-серый фон"),
    Amoled("amoled", "AMOLED", "Чёрный фон (#000000)");

    /// Тёмная ли итоговая палитра (AMOLED тоже относится к тёмным).
    fun isDark(systemDark: Boolean): Boolean = when (this) {
        System -> systemDark
        Light -> false
        Dark, Amoled -> true
    }

    companion object {
        /// Восстанавливает тему по строковому ключу из настроек; неизвестное значение — системная.
        fun fromId(id: String?): AppTheme = entries.firstOrNull { it.id == id } ?: System
    }
}

/// Недавний поисковый запрос: режим поиска и текст запроса.
data class RecentQuery(
    val mode: SearchMode,
    val query: String,
)

/// Настройки приложения: тема, акцент, история поиска, недавние автобусы
/// и показ подсказки-онбординга. Сохраняются в SharedPreferences на телефоне.
class AppPreferences(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    /// Выбранная тема; при изменении экраны перерисовываются автоматически.
    var theme by mutableStateOf(AppTheme.fromId(prefs.getString(KEY_THEME, null)))
        private set

    /// Оттенок акцентного цвета на цветовом круге (0…360°).
    var accentHue by mutableFloatStateOf(loadAccentHue())
        private set

    /// Последние успешные поисковые запросы (сверху — самые свежие).
    var recentQueries by mutableStateOf(loadRecentQueries())
        private set

    /// id недавно открытых автобусов (сверху — самые свежие).
    var recentBusIds by mutableStateOf(loadRecentBusIds())
        private set

    /// Показывалась ли уже подсказка о добавлении автобуса.
    var hasSeenOnboarding by mutableStateOf(prefs.getBoolean(KEY_ONBOARDING_SEEN, false))
        private set

    /// Меняет тему и сразу сохраняет выбор на телефоне.
    fun selectTheme(newTheme: AppTheme) {
        if (theme == newTheme) return
        theme = newTheme
        prefs.edit().putString(KEY_THEME, newTheme.id).apply()
    }

    /// Меняет оттенок акцента и сразу сохраняет выбор на телефоне.
    fun selectAccentHue(hue: Float) {
        val normalized = AccentColor.normalized(hue)
        if (accentHue == normalized) return
        accentHue = normalized
        prefs.edit().putFloat(KEY_ACCENT_HUE, normalized).apply()
    }

    /// Загружает оттенок акцента; прежние 6 цветовых схем переносятся в ближайший оттенок.
    private fun loadAccentHue(): Float {
        if (prefs.contains(KEY_ACCENT_HUE)) {
            return AccentColor.normalized(prefs.getFloat(KEY_ACCENT_HUE, AccentColor.DEFAULT_HUE))
        }
        val legacyId = prefs.getString(KEY_LEGACY_PALETTE, null)
        if (legacyId != null) {
            val hue = legacyHue(legacyId)
            prefs.edit()
                .remove(KEY_LEGACY_PALETTE)
                .putFloat(KEY_ACCENT_HUE, hue)
                .apply()
            return hue
        }
        return AccentColor.DEFAULT_HUE
    }

    /// Оттенок для прежних именованных схем: blue, green, teal, violet, orange, rose.
    private fun legacyHue(id: String): Float = when (id) {
        "green" -> 133f
        "teal" -> 173f
        "violet" -> 255f
        "orange" -> 28f
        "rose" -> 340f
        else -> AccentColor.DEFAULT_HUE
    }

    /// Запоминает успешный поисковый запрос (без повторов, последние сверху).
    fun addRecentQuery(mode: SearchMode, query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return

        val updated = buildList {
            add(RecentQuery(mode, trimmed))
            recentQueries.forEach { existing ->
                val duplicate = existing.mode == mode && existing.query.equals(trimmed, ignoreCase = true)
                if (!duplicate) add(existing)
            }
        }.take(MAX_RECENT_QUERIES)

        recentQueries = updated
        persistRecentQueries()
    }

    /// Очищает историю поисковых запросов.
    fun clearRecentQueries() {
        recentQueries = emptyList()
        prefs.edit().remove(KEY_RECENT_QUERIES).apply()
    }

    /// Запоминает открытый автобус (последние сверху).
    fun addRecentBus(id: String) {
        if (id.isEmpty()) return
        recentBusIds = (listOf(id) + recentBusIds.filter { it != id }).take(MAX_RECENT_BUSES)
        persistRecentBuses()
    }

    /// Убирает автобус из недавних (например, после удаления пользовательского).
    fun removeRecentBus(id: String) {
        if (id !in recentBusIds) return
        recentBusIds = recentBusIds.filter { it != id }
        persistRecentBuses()
    }

    /// Очищает список недавно открытых автобусов.
    fun clearRecentBuses() {
        recentBusIds = emptyList()
        prefs.edit().remove(KEY_RECENT_BUSES).apply()
    }

    /// Отмечает, что подсказка первого запуска больше не нужна.
    fun completeOnboarding() {
        if (hasSeenOnboarding) return
        hasSeenOnboarding = true
        prefs.edit().putBoolean(KEY_ONBOARDING_SEEN, true).apply()
    }

    private fun loadRecentQueries(): List<RecentQuery> {
        val raw = prefs.getString(KEY_RECENT_QUERIES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val result = ArrayList<RecentQuery>(array.length())
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val modeName = item.optString(KEY_MODE)
                val mode = SearchMode.entries.firstOrNull { it.name == modeName } ?: SearchMode.Number
                val query = item.optString(KEY_QUERY).trim()
                if (query.isNotEmpty()) result.add(RecentQuery(mode, query))
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistRecentQueries() {
        val array = JSONArray()
        recentQueries.forEach { item ->
            array.put(
                JSONObject()
                    .put(KEY_MODE, item.mode.name)
                    .put(KEY_QUERY, item.query)
            )
        }
        prefs.edit().putString(KEY_RECENT_QUERIES, array.toString()).apply()
    }

    private fun loadRecentBusIds(): List<String> {
        val raw = prefs.getString(KEY_RECENT_BUSES, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            val result = ArrayList<String>(array.length())
            for (index in 0 until array.length()) {
                val id = array.optString(index)
                if (id.isNotEmpty()) result.add(id)
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistRecentBuses() {
        val array = JSONArray()
        recentBusIds.forEach { id -> array.put(id) }
        prefs.edit().putString(KEY_RECENT_BUSES, array.toString()).apply()
    }

    private companion object {
        const val FILE_NAME = "busseats_settings"
        const val KEY_THEME = "theme"
        const val KEY_ACCENT_HUE = "accent_hue"
        const val KEY_LEGACY_PALETTE = "palette"
        const val KEY_RECENT_QUERIES = "recent_queries"
        const val KEY_RECENT_BUSES = "recent_buses"
        const val KEY_ONBOARDING_SEEN = "onboarding_seen"
        const val KEY_MODE = "mode"
        const val KEY_QUERY = "query"
        const val MAX_RECENT_QUERIES = 8
        const val MAX_RECENT_BUSES = 8
    }
}
