package com.example.busseats

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import com.example.busseats.data.BusStore

/// Единственная Activity приложения: показывает Compose-интерфейс BusSeats.
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val store = BusStore(applicationContext)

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
            BusSeatsTheme(darkTheme = forcedDarkTheme ?: isSystemInDarkTheme()) {
                BusSeatsApp(store = store, scenario = scenario)
            }
        }
    }

    private companion object {
        const val EXTRA_SCREENSHOT_CASE = "screenshot_case"
        const val EXTRA_SCREENSHOT_DARK = "screenshot_dark"
    }
}
