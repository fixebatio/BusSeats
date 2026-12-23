package com.example.busseats

import android.content.Context
import androidx.compose.runtime.getValue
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

/// Настройки приложения: тема, цветовая схема, история поиска, недавние автобусы
/// и показ подсказки-онбординга. Сохраняются в SharedPreferences на телефоне.
class AppPreferences(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    /// Выбранная тема; при изменении экраны перерисовываются автоматически.
    var theme by mutableStateOf(AppTheme.fromId(prefs.getString(KEY_THEME, null)))
        private set

    /// Выбранная цветовая схема (акцент, фон и надписи).
    var palette by mutableStateOf(AccentPalette.fromId(prefs.getString(KEY_PALETTE, null)))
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

    /// Меняет цветовую схему и сразу сохраняет выбор на телефоне.
    fun selectPalette(newPalette: AccentPalette) {
        if (palette == newPalette) return
        palette = newPalette
        prefs.edit().putString(KEY_PALETTE, newPalette.id).apply()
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
        const val KEY_PALETTE = "palette"
        const val KEY_RECENT_QUERIES = "recent_queries"
        const val KEY_RECENT_BUSES = "recent_buses"
        const val KEY_ONBOARDING_SEEN = "onboarding_seen"
        const val KEY_MODE = "mode"
        const val KEY_QUERY = "query"
        const val MAX_RECENT_QUERIES = 8
        const val MAX_RECENT_BUSES = 8
    }
}
