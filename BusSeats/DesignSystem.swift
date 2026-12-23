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
}

/// Акцентный цвет приложения, заданный оттенком на цветовом круге (0…360°).
struct AccentColor: Equatable {
    /// Оттенок: 0° — красный, 60° — жёлтый, 120° — зелёный, 180° — бирюзовый, 240° — синий, 300° — пурпурный.
    var hue: Double

    /// Синий акцент по умолчанию (как в исходном оформлении).
    static let defaultHue: Double = 217

    init(hue: Double) {
        self.hue = Self.normalized(hue)
    }

    /// Приводит оттенок к диапазону 0..<360.
    static func normalized(_ value: Double) -> Double {
        let remainder = value.truncatingRemainder(dividingBy: 360)
        return remainder < 0 ? remainder + 360 : remainder
    }

    /// Человеческое название оттенка для подписи в настройках и озвучивания.
    var title: String {
        let value = Self.normalized(hue)
        switch value {
        case ..<15: return "Красный"
        case ..<45: return "Оранжевый"
        case ..<70: return "Жёлтый"
        case ..<100: return "Салатовый"
        case ..<145: return "Зелёный"
        case ..<165: return "Изумрудный"
        case ..<195: return "Бирюзовый"
        case ..<225: return "Голубой"
        case ..<255: return "Синий"
        case ..<285: return "Фиолетовый"
        case ..<315: return "Пурпурный"
        case ..<345: return "Розовый"
        default: return "Красный"
        }
    }

    /// Чистый цвет оттенка для кольца и маркера цветового круга (не зависит от темы).
    var wheelColor: Color {
        Color(hue: hue / 360, saturation: 0.82, brightness: 0.95)
    }
}

/// Цвет в модели HSL: из него собирается вся палитра для произвольного оттенка акцента.
private struct HSL {
    let hue: Double
    let saturation: Double
    let lightness: Double

    var rgb: (red: Double, green: Double, blue: Double) {
        let sector = AccentColor.normalized(hue) / 60
        let chroma = (1 - abs(2 * lightness - 1)) * saturation
        let second = chroma * (1 - abs(sector.truncatingRemainder(dividingBy: 2) - 1))
        let match = lightness - chroma / 2
        let base: (Double, Double, Double)
        switch sector {
        case 0..<1: base = (chroma, second, 0)
        case 1..<2: base = (second, chroma, 0)
        case 2..<3: base = (0, chroma, second)
        case 3..<4: base = (0, second, chroma)
        case 4..<5: base = (second, 0, chroma)
        default: base = (chroma, 0, second)
        }
        return (
            min(1, base.0 + match),
            min(1, base.1 + match),
            min(1, base.2 + match)
        )
    }

    var color: Color {
        let value = rgb
        return Color(.sRGB, red: value.red, green: value.green, blue: value.blue, opacity: 1)
    }

    /// Относительная яркость по WCAG (0 — чёрный, 1 — белый).
    var luminance: Double {
        let value = rgb
        func linear(_ channel: Double) -> Double {
            channel <= 0.03928 ? channel / 12.92 : pow((channel + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * linear(value.red)
            + 0.7152 * linear(value.green)
            + 0.0722 * linear(value.blue)
    }

    /// Контраст между двумя цветами по WCAG (от 1 до 21).
    static func contrast(_ first: HSL, _ second: HSL) -> Double {
        let brighter = max(first.luminance, second.luminance)
        let darker = min(first.luminance, second.luminance)
        return (brighter + 0.05) / (darker + 0.05)
    }

    /// HEX-строка цвета в формате #RRGGBB.
    var hex: String {
        let value = rgb
        return String(
            format: "#%02X%02X%02X",
            Int((value.red * 255).rounded()),
            Int((value.green * 255).rounded()),
            Int((value.blue * 255).rounded())
        )
    }
}

/// Набор цветов одной темы, вычисленный из оттенка акцента.
private struct PaletteValues {
    let background: Color
    let surface: Color
    let surfaceContainer: Color
    let primary: Color
    let onPrimary: Color
    let onBackground: Color
    let onSurfaceVariant: Color
    let success: Color
    let error: Color
    let primaryHex: String
}

/// Палитра Material 3 для светлой, тёмной и AMOLED-темы и выбранного оттенка акцента.
struct AppColors {
    let scheme: ColorScheme
    /// Чёрная AMOLED-палитра: фон #000000 и приподнятые тёмные карточки.
    let isAmoled: Bool
    /// Оттенок акцента на цветовом круге (0…360°).
    let hue: Double

    private let values: PaletteValues

    init(scheme: ColorScheme, isAmoled: Bool = false, hue: Double = AccentColor.defaultHue) {
        let normalized = AccentColor.normalized(hue)
        self.scheme = scheme
        self.isAmoled = isAmoled
        self.hue = normalized
        self.values = Self.makeValues(hue: normalized, isDark: scheme == .dark, isAmoled: isAmoled)
    }

    /// Палитра по выбранной теме, оттенку акцента и системной схеме оформления.
    init(theme: AppTheme, hue: Double = AccentColor.defaultHue, systemScheme: ColorScheme) {
        switch theme {
        case .system:
            self.init(scheme: systemScheme, hue: hue)
        case .light:
            self.init(scheme: .light, hue: hue)
        case .dark:
            self.init(scheme: .dark, hue: hue)
        case .amoled:
            self.init(scheme: .dark, isAmoled: true, hue: hue)
        }
    }

    var background: Color { values.background }
    var surface: Color { values.surface }
    var surfaceContainer: Color { values.surfaceContainer }
    var primary: Color { values.primary }
    var onPrimary: Color { values.onPrimary }
    var onBackground: Color { values.onBackground }
    var onSurfaceVariant: Color { values.onSurfaceVariant }
    var success: Color { values.success }
    var error: Color { values.error }

    /// HEX-строка основного цвета (для подписи в настройках).
    var primaryHex: String { values.primaryHex }

    /// Мягкая тень только для карточек.
    var cardShadow: Color { Color.black.opacity(0.08) }

    /// Собирает палитру из оттенка акцента для светлой, тёмной или AMOLED-темы.
    private static func makeValues(hue: Double, isDark: Bool, isAmoled: Bool) -> PaletteValues {
        let baseHue = AccentColor.normalized(hue)

        guard isDark else {
            // Светлая тема: основной цвет затемняется, пока белый текст на нём не станет читаемым.
            let primary = readableLightPrimary(hue: baseHue)
            return PaletteValues(
                background: HSL(hue: baseHue, saturation: 0.45, lightness: 0.965).color,
                surface: Color(.sRGB, red: 1, green: 1, blue: 1, opacity: 1),
                surfaceContainer: HSL(hue: baseHue, saturation: 0.38, lightness: 0.92).color,
                primary: primary.color,
                onPrimary: Color.white,
                onBackground: HSL(hue: baseHue, saturation: 0.25, lightness: 0.12).color,
                onSurfaceVariant: HSL(hue: baseHue, saturation: 0.14, lightness: 0.40).color,
                success: Color(hex: "1E8E3E"),
                error: Color(hex: "D93025"),
                primaryHex: primary.hex
            )
        }

        // Тёмная и AMOLED-тема: светлый пастельный акцент и тёмный текст на нём.
        let primary = HSL(hue: baseHue, saturation: 0.78, lightness: 0.72)
        var onPrimary = HSL(hue: baseHue, saturation: 0.65, lightness: 0.18)
        if HSL.contrast(primary, onPrimary) < 4.5 {
            onPrimary = HSL(hue: baseHue, saturation: 0.65, lightness: 0.10)
        }
        return PaletteValues(
            background: isAmoled ? Color.black : HSL(hue: baseHue, saturation: 0.25, lightness: 0.07).color,
            surface: HSL(hue: baseHue, saturation: 0.25, lightness: isAmoled ? 0.055 : 0.115).color,
            surfaceContainer: HSL(hue: baseHue, saturation: 0.22, lightness: isAmoled ? 0.105 : 0.18).color,
            primary: primary.color,
            onPrimary: onPrimary.color,
            onBackground: HSL(hue: baseHue, saturation: 0.35, lightness: 0.92).color,
            onSurfaceVariant: HSL(hue: baseHue, saturation: 0.16, lightness: 0.68).color,
            success: Color(hex: "81C995"),
            error: Color(hex: "F28B82"),
            primaryHex: primary.hex
        )
    }

    /// Подбирает основной цвет для светлой темы с контрастом не ниже 4.6 к белому тексту.
    private static func readableLightPrimary(hue: Double) -> HSL {
        let white = HSL(hue: hue, saturation: 0, lightness: 1)
        var lightness = 0.42
        var candidate = HSL(hue: hue, saturation: 0.72, lightness: lightness)
        while HSL.contrast(candidate, white) < 4.6 && lightness > 0.16 {
            lightness -= 0.01
            candidate = HSL(hue: hue, saturation: 0.72, lightness: lightness)
        }
        return candidate
    }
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

/// Отклик плитки места: лёгкое сжатие при нажатии (схема мест и редактор).
struct SeatButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.93 : 1)
            .opacity(configuration.isPressed ? 0.9 : 1)
            .animation(.easeOut(duration: 0.12), value: configuration.isPressed)
    }
}
