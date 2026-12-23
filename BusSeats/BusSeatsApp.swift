import Foundation
import SwiftUI

@main
struct BusSeatsApp: App {
    @StateObject private var store = BusStore()
    @StateObject private var prefs = AppPreferences()

    var body: some Scene {
        WindowGroup {
            rootView
        }
    }

    /// Корневой экран; в Debug-сборке поддерживает принудительную тёмную тему для скриншотов.
    @ViewBuilder
    private var rootView: some View {
        #if DEBUG
        AppRootView(store: store, prefs: prefs, forcedScheme: screenshotColorScheme)
        #else
        AppRootView(store: store, prefs: prefs)
        #endif
    }

    #if DEBUG
    /// Тёмная тема для сценария скриншотов (переменная окружения BUSSEATS_SCREENSHOT_DARK=1).
    private var screenshotColorScheme: ColorScheme? {
        ProcessInfo.processInfo.environment["BUSSEATS_SCREENSHOT_DARK"] == "1" ? .dark : nil
    }
    #endif
}

/// Корневое представление: передаёт хранилище, настройки и актуальную палитру.
struct AppRootView: View {
    let store: BusStore
    @ObservedObject var prefs: AppPreferences
    /// Принудительная схема для скриншотов в DEBUG-сборке; nil — обычная работа.
    var forcedScheme: ColorScheme?

    @Environment(\.colorScheme) private var colorScheme

    init(store: BusStore, prefs: AppPreferences, forcedScheme: ColorScheme? = nil) {
        self.store = store
        _prefs = ObservedObject(wrappedValue: prefs)
        self.forcedScheme = forcedScheme
    }

    /// Итоговая схема: принудительная для скриншотов или выбранная в настройках.
    private var effectiveScheme: ColorScheme {
        if let forcedScheme { return forcedScheme }
        switch prefs.theme {
        case .system: return colorScheme
        case .light: return .light
        case .dark, .amoled: return .dark
        }
    }

    private var colors: AppColors {
        AppColors(
            scheme: effectiveScheme,
            isAmoled: forcedScheme == nil && prefs.theme == .amoled,
            palette: prefs.palette
        )
    }

    var body: some View {
        SearchView(store: store, prefs: prefs)
            .environment(\.appColors, colors)
            .tint(colors.primary)
            .preferredColorScheme(forcedScheme ?? prefs.theme.preferredColorScheme)
    }
}
