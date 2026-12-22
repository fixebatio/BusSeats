import Foundation
import SwiftUI

// MARK: - Цвета

extension Color {
    /// Создаёт цвет из HEX-строки: "RRGGBB" или "RRGGBBAA".
    init(hex: String) {
        let cleaned = hex
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: "#", with: "")
        let isHex = (cleaned.count == 6 || cleaned.count == 8)
            && cleaned.allSatisfy { $0.isHexDigit }

        guard isHex else {
            self.init(.sRGB, red: 0, green: 0, blue: 0, opacity: 1)
            return
        }

        var value: UInt64 = 0
        _ = Scanner(string: cleaned).scanHexInt64(&value)

        let red, green, blue, alpha: Double
        if cleaned.count == 6 {
            red = Double((value >> 16) & 0xFF) / 255.0
            green = Double((value >> 8) & 0xFF) / 255.0
            blue = Double(value & 0xFF) / 255.0
            alpha = 1.0
        } else {
            red = Double((value >> 24) & 0xFF) / 255.0
            green = Double((value >> 16) & 0xFF) / 255.0
            blue = Double((value >> 8) & 0xFF) / 255.0
            alpha = Double(value & 0xFF) / 255.0
        }

        self.init(.sRGB, red: red, green: green, blue: blue, opacity: alpha)
    }

    /// Возвращает цвет из пары «светлая / тёмная тема» для текущей схемы.
    init(light: String, dark: String, scheme: ColorScheme) {
        self.init(hex: scheme == .dark ? dark : light)
    }
}

/// Палитра Material 3 для светлой, тёмной и AMOLED-темы.
struct AppColors {
    let scheme: ColorScheme
    /// Чёрная AMOLED-палитра: фон #000000 и приподнятые тёмные карточки.
    let isAmoled: Bool

    init(scheme: ColorScheme, isAmoled: Bool = false) {
        self.scheme = scheme
        self.isAmoled = isAmoled
    }

    /// Палитра по выбранной теме и системной схеме оформления.
    init(theme: AppTheme, systemScheme: ColorScheme) {
        switch theme {
        case .system:
            self.init(scheme: systemScheme)
        case .light:
            self.init(scheme: .light)
        case .dark:
            self.init(scheme: .dark)
        case .amoled:
            self.init(scheme: .dark, isAmoled: true)
        }
    }

    var background: Color { isAmoled ? Color(hex: "000000") : Color(light: "F8F9FA", dark: "121212", scheme: scheme) }
    var surface: Color { isAmoled ? Color(hex: "0E0E10") : Color(light: "FFFFFF", dark: "1E1E1E", scheme: scheme) }
    var surfaceContainer: Color { isAmoled ? Color(hex: "1C1C1F") : Color(light: "EEF0F3", dark: "2A2A2A", scheme: scheme) }
    var primary: Color { Color(light: "1A73E8", dark: "8AB4F8", scheme: scheme) }
    var onPrimary: Color { Color(light: "FFFFFF", dark: "0B2B57", scheme: scheme) }
    var onBackground: Color { Color(light: "1F1F1F", dark: "E8EAED", scheme: scheme) }
    var onSurfaceVariant: Color { Color(light: "5F6368", dark: "9AA0A6", scheme: scheme) }
    var success: Color { Color(light: "1E8E3E", dark: "81C995", scheme: scheme) }
    var error: Color { Color(light: "D93025", dark: "F28B82", scheme: scheme) }

    /// Мягкая тень только для карточек.
    var cardShadow: Color { Color.black.opacity(0.08) }
}

private struct AppColorsKey: EnvironmentKey {
    static var defaultValue: AppColors { AppColors(scheme: .light) }
}

extension EnvironmentValues {
    /// Текущая палитра приложения.
    var appColors: AppColors {
        get { self[AppColorsKey.self] }
        set { self[AppColorsKey.self] = newValue }
    }
}

// MARK: - Типографика

/// Шкала шрифтов Material 3 на базе системного SF Pro.
enum AppTypography {
    static var displaySmall: Font { .system(size: 36, weight: .regular) }
    static var headlineMedium: Font { .system(size: 28, weight: .regular) }
    static var titleLarge: Font { .system(size: 22, weight: .medium) }
    static var titleMedium: Font { .system(size: 16, weight: .medium) }
    static var bodyLarge: Font { .system(size: 16, weight: .regular) }
    static var bodyMedium: Font { .system(size: 14, weight: .regular) }
    static var labelLarge: Font { .system(size: 14, weight: .medium) }
}

// MARK: - Метрики

/// Единые отступы, радиусы и размеры элементов.
enum AppMetrics {
    static let screenPadding: CGFloat = 16
    static let sectionSpacing: CGFloat = 24
    static let itemSpacing: CGFloat = 12
    static let fieldCornerRadius: CGFloat = 16
    static let buttonCornerRadius: CGFloat = 16
    static let cardCornerRadius: CGFloat = 28
    static let seatCornerRadius: CGFloat = 12
    static let buttonHeight: CGFloat = 52
    static let fieldMinHeight: CGFloat = 56
    static let seatSize: CGFloat = 44
    static let seatSpacing: CGFloat = 8
}

// MARK: - Общие стили кнопок

/// Лёгкое сжатие и затемнение при нажатии для основных кнопок и карточек.
struct PressableButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.985 : 1)
            .opacity(configuration.isPressed ? 0.88 : 1)
            .animation(.easeOut(duration: 0.12), value: configuration.isPressed)
    }
}

/// Отклик кнопки места: только визуальное нажатие, без изменения состояния.
struct SeatButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.94 : 1)
            .opacity(configuration.isPressed ? 0.68 : 1)
            .animation(.easeOut(duration: 0.12), value: configuration.isPressed)
    }
}
