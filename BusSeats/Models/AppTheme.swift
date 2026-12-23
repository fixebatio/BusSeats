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

/// Недавний поисковый запрос: режим поиска и текст запроса.
struct RecentQuery: Codable, Equatable, Identifiable {
    let mode: SearchMode
    let query: String

    var id: String { "\(mode.rawValue)|\(query.uppercased())" }
}

/// Настройки приложения: выбранная тема и цветовая схема, история поиска,
/// недавние автобусы и показ подсказки-онбординга. Хранятся на телефоне.
final class AppPreferences: ObservableObject {
    @Published var theme: AppTheme {
        didSet {
            guard theme != oldValue else { return }
            defaults.set(theme.rawValue, forKey: Self.themeKey)
        }
    }

    /// Оттенок акцентного цвета на цветовом круге (0…360°).
    @Published var accentHue: Double {
        didSet {
            guard accentHue != oldValue else { return }
            defaults.set(accentHue, forKey: Self.accentHueKey)
        }
    }

    /// Последние успешные поисковые запросы (сверху — самые свежие).
    @Published private(set) var recentQueries: [RecentQuery]
    /// id недавно открытых автобусов (сверху — самые свежие).
    @Published private(set) var recentBusIds: [String]
    /// Показывалась ли уже подсказка о добавлении автобуса.
    @Published private(set) var hasSeenOnboarding: Bool

    private let defaults: UserDefaults

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        let rawTheme = defaults.string(forKey: Self.themeKey)
        self.theme = rawTheme.flatMap { AppTheme(rawValue: $0) } ?? .system
        if defaults.object(forKey: Self.accentHueKey) != nil {
            self.accentHue = AccentColor.normalized(defaults.double(forKey: Self.accentHueKey))
        } else if let legacyPalette = defaults.string(forKey: Self.legacyPaletteKey) {
            // Перенос выбора из прежних 6 цветовых схем в оттенок на цветовом круге.
            self.accentHue = Self.legacyHue(for: legacyPalette)
            defaults.removeObject(forKey: Self.legacyPaletteKey)
        } else {
            self.accentHue = AccentColor.defaultHue
        }

        if let data = defaults.data(forKey: Self.recentQueriesKey),
           let decoded = try? JSONDecoder().decode([RecentQuery].self, from: data) {
            self.recentQueries = decoded
        } else {
            self.recentQueries = []
        }
        self.recentBusIds = defaults.stringArray(forKey: Self.recentBusesKey) ?? []
        self.hasSeenOnboarding = defaults.bool(forKey: Self.onboardingKey)
    }

    /// Запоминает успешный поисковый запрос (без повторов, последние сверху).
    func addRecentQuery(mode: SearchMode, query: String) {
        let trimmed = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }

        let item = RecentQuery(mode: mode, query: trimmed)
        var updated = recentQueries.filter { existing in
            !(existing.mode == item.mode && existing.query.caseInsensitiveCompare(item.query) == .orderedSame)
        }
        updated.insert(item, at: 0)
        recentQueries = Array(updated.prefix(Self.maxRecentQueries))
        persistRecentQueries()
    }

    /// Очищает историю поисковых запросов.
    func clearRecentQueries() {
        recentQueries = []
        persistRecentQueries()
    }

    /// Запоминает открытый автобус (последние сверху).
    func addRecentBus(id: String) {
        guard !id.isEmpty else { return }
        let updated = [id] + recentBusIds.filter { $0 != id }
        recentBusIds = Array(updated.prefix(Self.maxRecentBuses))
        defaults.set(recentBusIds, forKey: Self.recentBusesKey)
    }

    /// Убирает автобус из недавних (например, после удаления пользовательского).
    func removeRecentBus(id: String) {
        guard recentBusIds.contains(id) else { return }
        recentBusIds.removeAll { $0 == id }
        defaults.set(recentBusIds, forKey: Self.recentBusesKey)
    }

    /// Очищает список недавно открытых автобусов.
    func clearRecentBuses() {
        recentBusIds = []
        defaults.set(recentBusIds, forKey: Self.recentBusesKey)
    }

    /// Отмечает, что подсказка первого запуска больше не нужна.
    func completeOnboarding() {
        guard !hasSeenOnboarding else { return }
        hasSeenOnboarding = true
        defaults.set(true, forKey: Self.onboardingKey)
    }

    private func persistRecentQueries() {
        guard let data = try? JSONEncoder().encode(recentQueries) else { return }
        defaults.set(data, forKey: Self.recentQueriesKey)
    }

    /// Оттенок для прежних именованных схем: blue, green, teal, violet, orange, rose.
    private static func legacyHue(for id: String) -> Double {
        switch id {
        case "green": return 133
        case "teal": return 173
        case "violet": return 255
        case "orange": return 28
        case "rose": return 340
        default: return AccentColor.defaultHue
        }
    }

    private static let themeKey = "busseats.theme"
    private static let accentHueKey = "busseats.accentHue"
    private static let legacyPaletteKey = "busseats.palette"
    private static let recentQueriesKey = "busseats.recentQueries"
    private static let recentBusesKey = "busseats.recentBuses"
    private static let onboardingKey = "busseats.onboardingSeen"
    private static let maxRecentQueries = 8
    private static let maxRecentBuses = 8
}
