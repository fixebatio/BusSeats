package com.example.busseats

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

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

/// Настройки приложения (выбранная тема). Сохраняются в SharedPreferences на телефоне.
class AppPreferences(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    /// Выбранная тема; при изменении экраны перерисовываются автоматически.
    var theme by mutableStateOf(AppTheme.fromId(prefs.getString(KEY_THEME, null)))
        private set

    /// Меняет тему и сразу сохраняет выбор на телефоне.
    fun selectTheme(newTheme: AppTheme) {
        if (theme == newTheme) return
        theme = newTheme
        prefs.edit().putString(KEY_THEME, newTheme.id).apply()
    }

    private companion object {
        const val FILE_NAME = "busseats_settings"
        const val KEY_THEME = "theme"
    }
}
