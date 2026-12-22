import Foundation
import SwiftUI

@main
struct BusSeatsApp: App {
    @StateObject private var store = BusStore()

    var body: some Scene {
        WindowGroup {
            rootView
        }
    }

    /// Корневой экран; в Debug-сборке поддерживает тёмную тему для скриншотов.
    @ViewBuilder
    private var rootView: some View {
        #if DEBUG
        AppRootView(store: store)
            .preferredColorScheme(screenshotColorScheme)
        #else
        AppRootView(store: store)
        #endif
    }

    #if DEBUG
    /// Тёмная тема для сценария скриншотов (переменная окружения BUSSEATS_SCREENSHOT_DARK=1).
    private var screenshotColorScheme: ColorScheme? {
        ProcessInfo.processInfo.environment["BUSSEATS_SCREENSHOT_DARK"] == "1" ? .dark : nil
    }
    #endif
}

/// Корневое представление: передаёт хранилище и актуальную палитру.
struct AppRootView: View {
    let store: BusStore

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        SearchView(store: store)
            .environment(\.appColors, AppColors(scheme: colorScheme))
    }
}
