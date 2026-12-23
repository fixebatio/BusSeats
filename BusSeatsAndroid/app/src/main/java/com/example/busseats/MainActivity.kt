package com.example.busseats

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.busseats.data.BusStore

/// Единственная Activity приложения: показывает Compose-интерфейс BusSeats.
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val store = BusStore(applicationContext)
        val prefs = AppPreferences(applicationContext)

        // Сценарии для скриншотов доступны только в debug-сборке:
        // adb shell am start -n com.example.busseats/.MainActivity --es screenshot_case seatMap --ez screenshot_dark true
        val debuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val scenario = if (debuggable) {
            intent.getStringExtra(EXTRA_SCREENSHOT_CASE)?.let(ScreenshotScenario::fromId)
        } else {
            null
        }
        val forcedDarkTheme = if (debuggable && intent.hasExtra(EXTRA_SCREENSHOT_DARK)) {
            intent.getBooleanExtra(EXTRA_SCREENSHOT_DARK, false)
        } else {
            null
        }

        setContent {
            // Тема берётся из настроек («Системная», «Светлая», «Тёмная», «AMOLED»).
            val selectedTheme = prefs.theme
            val selectedPalette = prefs.palette
            val darkTheme = forcedDarkTheme ?: selectedTheme.isDark(isSystemInDarkTheme())
            val amoled = forcedDarkTheme == null && selectedTheme == AppTheme.Amoled

            // Иконки системных панелей: светлые на тёмной теме и тёмные на светлой.
            val view = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }

            BusSeatsTheme(darkTheme = darkTheme, amoled = amoled, palette = selectedPalette) {
                BusSeatsApp(store = store, prefs = prefs, scenario = scenario)
            }
        }
    }

    private companion object {
        const val EXTRA_SCREENSHOT_CASE = "screenshot_case"
        const val EXTRA_SCREENSHOT_DARK = "screenshot_dark"
    }
}
