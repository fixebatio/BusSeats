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

/// Цветовая схема (акцент) приложения: меняет основной цвет, фон, карточки и надписи.
enum AccentPalette: String, CaseIterable, Identifiable {
    case blue
    case green
    case teal
    case violet
    case orange
    case rose

    var id: String { rawValue }

    var title: String {
        switch self {
        case .blue: return "Синий"
        case .green: return "Зелёный"
        case .teal: return "Бирюзовый"
        case .violet: return "Фиолетовый"
        case .orange: return "Оранжевый"
        case .rose: return "Розовый"
        }
    }

    var subtitle: String {
        switch self {
        case .blue: return "Классический синий акцент"
        case .green: return "Свежий зелёный акцент"
        case .teal: return "Спокойный бирюзовый акцент"
        case .violet: return "Выразительный фиолетовый акцент"
        case .orange: return "Тёплый оранжевый акцент"
        case .rose: return "Мягкий розовый акцент"
        }
    }

    /// Цвета миниатюры палитры для списка выбора: фон, акцент и цвет текста.
    func preview(for scheme: ColorScheme) -> (background: Color, accent: Color, text: Color) {
        let sample = AppColors(scheme: scheme, palette: self)
        return (sample.background, sample.primary, sample.onBackground)
    }
}

/// Набор цветов одной темы (светлой, тёмной или AMOLED) для выбранной палитры.
private struct PaletteColors {
    let background: String
    let surface: String
    let surfaceContainer: String
    let primary: String
    let onPrimary: String
    let onBackground: String
    let onSurfaceVariant: String
    let success: String
    let error: String
}

/// Палитра Material 3 для светлой, тёмной и AMOLED-темы и выбранной цветовой схемы.
struct AppColors {
    let scheme: ColorScheme
    /// Чёрная AMOLED-палитра: фон #000000 и приподнятые тёмные карточки.
    let isAmoled: Bool
    /// Выбранная пользователем цветовая схема (акцент).
    let palette: AccentPalette

    init(scheme: ColorScheme, isAmoled: Bool = false, palette: AccentPalette = .blue) {
        self.scheme = scheme
        self.isAmoled = isAmoled
        self.palette = palette
    }

    /// Палитра по выбранной теме, цветовой схеме и системной схеме оформления.
    init(theme: AppTheme, palette: AccentPalette = .blue, systemScheme: ColorScheme) {
        switch theme {
        case .system:
            self.init(scheme: systemScheme, palette: palette)
        case .light:
            self.init(scheme: .light, palette: palette)
        case .dark:
            self.init(scheme: .dark, palette: palette)
        case .amoled:
            self.init(scheme: .dark, isAmoled: true, palette: palette)
        }
    }

    private var values: PaletteColors {
        Self.values(palette: palette, scheme: scheme, isAmoled: isAmoled)
    }

    var background: Color { Color(hex: values.background) }
    var surface: Color { Color(hex: values.surface) }
    var surfaceContainer: Color { Color(hex: values.surfaceContainer) }
    var primary: Color { Color(hex: values.primary) }
    var onPrimary: Color { Color(hex: values.onPrimary) }
    var onBackground: Color { Color(hex: values.onBackground) }
    var onSurfaceVariant: Color { Color(hex: values.onSurfaceVariant) }
    var success: Color { Color(hex: values.success) }
    var error: Color { Color(hex: values.error) }

    /// Мягкая тень только для карточек.
    var cardShadow: Color { Color.black.opacity(0.08) }

    /// Возвращает цвета выбранной палитры для светлой, тёмной или AMOLED-темы.
    private static func values(
        palette: AccentPalette,
        scheme: ColorScheme,
        isAmoled: Bool
    ) -> PaletteColors {
        let isDark = scheme == .dark

        if palette == .blue {
            if isAmoled {
                return PaletteColors(
                    background: "000000",
                    surface: "0E0E10",
                    surfaceContainer: "1C1C1F",
                    primary: "8AB4F8",
                    onPrimary: "0B2B57",
                    onBackground: "E8EAED",
                    onSurfaceVariant: "9AA0A6",
                    success: "81C995",
                    error: "F28B82"
                )
            }
            if isDark {
                return PaletteColors(
                    background: "121212",
                    surface: "1E1E1E",
                    surfaceContainer: "2A2A2A",
                    primary: "8AB4F8",
                    onPrimary: "0B2B57",
                    onBackground: "E8EAED",
                    onSurfaceVariant: "9AA0A6",
                    success: "81C995",
                    error: "F28B82"
                )
            }
            return PaletteColors(
                background: "F8F9FA",
                surface: "FFFFFF",
                surfaceContainer: "EEF0F3",
                primary: "1A73E8",
                onPrimary: "FFFFFF",
                onBackground: "1F1F1F",
                onSurfaceVariant: "5F6368",
                success: "1E8E3E",
                error: "D93025"
            )
        }

        switch palette {
        case .green:
            if isAmoled {
                return PaletteColors(
                    background: "000000", surface: "0A110B", surfaceContainer: "142018",
                    primary: "7DD68C", onPrimary: "0B2B12", onBackground: "E4EFE5",
                    onSurfaceVariant: "9BB09D", success: "81C995", error: "F28B82"
                )
            }
            if isDark {
                return PaletteColors(
                    background: "0F1511", surface: "18211A", surfaceContainer: "243128",
                    primary: "7DD68C", onPrimary: "0B2B12", onBackground: "E4EFE5",
                    onSurfaceVariant: "9BB09D", success: "81C995", error: "F28B82"
                )
            }
            return PaletteColors(
                background: "F3F8F3", surface: "FFFFFF", surfaceContainer: "E4F0E6",
                primary: "1E7E34", onPrimary: "FFFFFF", onBackground: "1B2A1D",
                onSurfaceVariant: "566B59", success: "1E8E3E", error: "D93025"
            )
        case .teal:
            if isAmoled {
                return PaletteColors(
                    background: "000000", surface: "081111", surfaceContainer: "122020",
                    primary: "5FD6C6", onPrimary: "003731", onBackground: "DFF1EF",
                    onSurfaceVariant: "94B2AF", success: "81C995", error: "F28B82"
                )
            }
            if isDark {
                return PaletteColors(
                    background: "0D1515", surface: "162121", surfaceContainer: "213030",
                    primary: "5FD6C6", onPrimary: "003731", onBackground: "DFF1EF",
                    onSurfaceVariant: "94B2AF", success: "81C995", error: "F28B82"
                )
            }
            return PaletteColors(
                background: "F2F8F8", surface: "FFFFFF", surfaceContainer: "E1F0F0",
                primary: "00796B", onPrimary: "FFFFFF", onBackground: "182A2A",
                onSurfaceVariant: "516869", success: "1E8E3E", error: "D93025"
            )
        case .violet:
            if isAmoled {
                return PaletteColors(
                    background: "000000", surface: "0C0914", surfaceContainer: "181322",
                    primary: "B79CFF", onPrimary: "2A1660", onBackground: "EAE4F5",
                    onSurfaceVariant: "A79FB8", success: "81C995", error: "F28B82"
                )
            }
            if isDark {
                return PaletteColors(
                    background: "121019", surface: "1B1726", surfaceContainer: "282236",
                    primary: "B79CFF", onPrimary: "2A1660", onBackground: "EAE4F5",
                    onSurfaceVariant: "A79FB8", success: "81C995", error: "F28B82"
                )
            }
            return PaletteColors(
                background: "F6F4FB", surface: "FFFFFF", surfaceContainer: "EAE5F5",
                primary: "6741D9", onPrimary: "FFFFFF", onBackground: "211B2E",
                onSurfaceVariant: "635B75", success: "1E8E3E", error: "D93025"
            )
        case .orange:
            if isAmoled {
                return PaletteColors(
                    background: "000000", surface: "120C07", surfaceContainer: "20170F",
                    primary: "FFB870", onPrimary: "4A2800", onBackground: "F3E7DA",
                    onSurfaceVariant: "BFAE9D", success: "81C995", error: "F28B82"
                )
            }
            if isDark {
                return PaletteColors(
                    background: "17120D", surface: "221A13", surfaceContainer: "32271D",
                    primary: "FFB870", onPrimary: "4A2800", onBackground: "F3E7DA",
                    onSurfaceVariant: "BFAE9D", success: "81C995", error: "F28B82"
                )
            }
            return PaletteColors(
                background: "FBF6F1", surface: "FFFFFF", surfaceContainer: "F3E8DC",
                primary: "B45309", onPrimary: "FFFFFF", onBackground: "2C2016",
                onSurfaceVariant: "6E5D4F", success: "1E8E3E", error: "D93025"
            )
        case .rose:
            if isAmoled {
                return PaletteColors(
                    background: "000000", surface: "120A0E", surfaceContainer: "20141A",
                    primary: "FF9CB8", onPrimary: "5A1130", onBackground: "F3E3E8",
                    onSurfaceVariant: "BFA6AF", success: "81C995", error: "F28B82"
                )
            }
            if isDark {
                return PaletteColors(
                    background: "171013", surface: "22171B", surfaceContainer: "32232A",
                    primary: "FF9CB8", onPrimary: "5A1130", onBackground: "F3E3E8",
                    onSurfaceVariant: "BFA6AF", success: "81C995", error: "F28B82"
                )
            }
            return PaletteColors(
                background: "FBF4F6", surface: "FFFFFF", surfaceContainer: "F4E4E9",
                primary: "B8285C", onPrimary: "FFFFFF", onBackground: "2C1B21",
                onSurfaceVariant: "6E5760", success: "1E8E3E", error: "D93025"
            )
        case .blue:
            // Обработан выше.
            return PaletteColors(
                background: "F8F9FA", surface: "FFFFFF", surfaceContainer: "EEF0F3",
                primary: "1A73E8", onPrimary: "FFFFFF", onBackground: "1F1F1F",
                onSurfaceVariant: "5F6368", success: "1E8E3E", error: "D93025"
            )
        }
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

/// Отклик кнопки места: только визуальное нажатие, без изменения состояния.
struct SeatButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.94 : 1)
            .opacity(configuration.isPressed ? 0.68 : 1)
            .animation(.easeOut(duration: 0.12), value: configuration.isPressed)
    }
}
