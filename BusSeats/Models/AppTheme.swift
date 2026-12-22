import Foundation
import SwiftUI

/// Варианты темы оформления в настройках приложения.
enum AppTheme: String, CaseIterable, Identifiable {
    case system
    case light
    case dark
    case amoled

    var id: String { rawValue }

    var title: String {
        switch self {
        case .system: return "Системная"
        case .light: return "Светлая"
        case .dark: return "Тёмная"
        case .amoled: return "AMOLED"
        }
    }

    var subtitle: String {
        switch self {
        case .system: return "Как на телефоне"
        case .light: return "Светлый фон"
        case .dark: return "Тёмно-серый фон"
        case .amoled: return "Чёрный фон (#000000)"
        }
    }

    /// Схема оформления для SwiftUI; nil — следовать системной теме.
    var preferredColorScheme: ColorScheme? {
        switch self {
        case .system: return nil
        case .light: return .light
        case .dark, .amoled: return .dark
        }
    }
}

/// Настройки приложения: выбранная тема. Хранятся в UserDefaults на телефоне.
final class AppPreferences: ObservableObject {
    @Published var theme: AppTheme {
        didSet {
            guard theme != oldValue else { return }
            defaults.set(theme.rawValue, forKey: Self.themeKey)
        }
    }

    private let defaults: UserDefaults

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        let raw = defaults.string(forKey: Self.themeKey)
        self.theme = raw.flatMap { AppTheme(rawValue: $0) } ?? .system
    }

    private static let themeKey = "busseats.theme"
}
