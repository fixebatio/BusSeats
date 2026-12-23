import Foundation
import SwiftUI

/// Ссылка на Telegram автора приложения (раздел «О приложении»).
private let telegramURL = URL(string: "https://t.me/fixebatuo")!
private let telegramUsername = "@fixebatuo"
private let aboutAppVersion = "1.0"

// MARK: - Маршруты настроек

/// Маршруты навигации внутри экрана настроек.
enum SettingsRoute: Hashable {
    case addBus
    case editor(SeatEditorRoute)
}

/// Данные для редактора схемы мест.
struct SeatEditorRoute: Hashable {
    /// id существующего автобуса; nil — создаётся новый автобус.
    let existingId: String?
    let marka: String
    let number: String
    let initialSeats: [[String]]
    let isNew: Bool

    /// Заголовок: «марка, номер» или только заполненная часть.
    var title: String {
        [marka.trimmingCharacters(in: .whitespacesAndNewlines), number.trimmingCharacters(in: .whitespacesAndNewlines)]
            .filter { !$0.isEmpty }
            .joined(separator: ", ")
    }
}

// MARK: - Экран настроек

/// Экран «Настройки»: выбор темы оформления, добавление и редактирование автобусов
/// («Мои автобусы») и раздел «О приложении» со ссылкой на Telegram.
struct SettingsView: View {
    @ObservedObject var store: BusStore
    @ObservedObject var prefs: AppPreferences

    @Environment(\.appColors) private var colors
    @Environment(\.dismiss) private var dismiss

    @State private var path: [SettingsRoute] = []
    @State private var pendingDelete: Bus?

    init(store: BusStore, prefs: AppPreferences) {
        _store = ObservedObject(wrappedValue: store)
        _prefs = ObservedObject(wrappedValue: prefs)

        #if DEBUG
        if let scenario = ScreenshotScenario.current {
            _path = State(initialValue: scenario.settingsPath(store: store))
        }
        #endif
    }

    /// Автобусы, созданные пользователем (встроенные редактируются, но не удаляются).
    private var myBuses: [Bus] {
        store.buses.filter { !store.isBuiltIn($0.id) }
    }

    private var deleteAlertBinding: Binding<Bool> {
        Binding(
            get: { pendingDelete != nil },
            set: { newValue in
                if !newValue { pendingDelete = nil }
            }
        )
    }

    var body: some View {
        NavigationStack(path: $path) {
            ScrollView {
                VStack(alignment: .leading, spacing: AppMetrics.sectionSpacing) {
                    themeSection
                    catalogSection
                    aboutSection
                }
                .padding(.horizontal, AppMetrics.screenPadding)
                .padding(.top, 8)
                .padding(.bottom, 32)
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .background(colors.background.ignoresSafeArea())
            .navigationTitle("Настройки")
            .navigationBarTitleDisplayMode(.large)
            .toolbarBackground(colors.background, for: .navigationBar)
            .toolbarBackground(.visible, for: .navigationBar)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Готово") {
                        dismiss()
                    }
                    .font(AppTypography.labelLarge)
                    .foregroundStyle(colors.primary)
                    .accessibilityLabel("Закрыть настройки")
                }
            }
            .navigationDestination(for: SettingsRoute.self) { route in
                destination(for: route)
            }
        }
        .tint(colors.primary)
        .alert("Удалить автобус?", isPresented: deleteAlertBinding, presenting: pendingDelete) { bus in
            Button("Удалить", role: .destructive) {
                store.deleteCustomBus(id: bus.id)
                prefs.removeRecentBus(id: bus.id)
                pendingDelete = nil
            }
            Button("Отмена", role: .cancel) {
                pendingDelete = nil
            }
        } message: { bus in
            Text("Автобус «\(bus.title)» и его схема мест будут удалены с телефона.")
        }
    }

    // MARK: Навигация

    @ViewBuilder
    private func destination(for route: SettingsRoute) -> some View {
        switch route {
        case .addBus:
            AddBusView(
                store: store,
                onEditExisting: { bus in
                    openEditor(routeFor(bus), replacingTop: true)
                },
                onCreateNew: { marka, number in
                    openEditor(
                        SeatEditorRoute(
                            existingId: nil,
                            marka: marka,
                            number: number,
                            initialSeats: [],
                            isNew: true
                        ),
                        replacingTop: true
                    )
                }
            )
        case .editor(let editorRoute):
            SeatEditorView(
                route: editorRoute,
                onSave: { seats in
                    store.saveBus(
                        existingId: editorRoute.existingId,
                        marka: editorRoute.marka,
                        number: editorRoute.number,
                        seats: seats
                    )
                    // После сохранения возвращаемся к корню настроек («Мои автобусы»).
                    path = []
                }
            )
        }
    }

    /// Открывает редактор схемы; при замене верхнего экрана «Добавить автобус» исчезает из стека.
    private func openEditor(_ route: SeatEditorRoute, replacingTop: Bool = false) {
        if replacingTop, !path.isEmpty {
            path[path.count - 1] = .editor(route)
        } else {
            path.append(.editor(route))
        }
    }

    private func routeFor(_ bus: Bus) -> SeatEditorRoute {
        SeatEditorRoute(
            existingId: bus.id,
            marka: bus.marka,
            number: bus.number,
            initialSeats: bus.seats,
            isNew: false
        )
    }

    // MARK: Оформление

    private var themeSection: some View {
        VStack(alignment: .leading, spacing: AppMetrics.itemSpacing) {
            sectionTitle("Оформление")

            SettingsCard {
                VStack(spacing: 0) {
                    ForEach(Array(AppTheme.allCases.enumerated()), id: \.element.id) { index, theme in
                        if index > 0 {
                            Divider()
                                .overlay(colors.onSurfaceVariant.opacity(0.16))
                                .padding(.horizontal, 16)
                        }
                        ThemeOptionRow(
                            theme: theme,
                            isSelected: prefs.theme == theme,
                            onSelect: { prefs.theme = theme }
                        )
                    }
                }
            }

            Text("Цветовая схема")
                .font(AppTypography.titleMedium)
                .foregroundStyle(colors.onBackground)
                .padding(.horizontal, 4)
                .padding(.top, 4)

            SettingsCard {
                LazyVGrid(
                    columns: [GridItem(.adaptive(minimum: 132), spacing: 10)],
                    alignment: .leading,
                    spacing: 10
                ) {
                    ForEach(AccentPalette.allCases) { palette in
                        PaletteOptionButton(
                            palette: palette,
                            isSelected: prefs.palette == palette,
                            onSelect: { prefs.palette = palette }
                        )
                    }
                }
                .padding(12)
            }

            Text("Меняет основной цвет, фон, карточки и цвет надписей. Выбор сохраняется на телефоне.")
                .font(AppTypography.bodyMedium)
                .foregroundStyle(colors.onSurfaceVariant)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, 4)
        }
    }

    // MARK: Справочник

    private var catalogSection: some View {
        VStack(alignment: .leading, spacing: AppMetrics.itemSpacing) {
            sectionTitle("Справочник")

            SettingsCard {
                NavigationLink(value: SettingsRoute.addBus) {
                    HStack(spacing: 16) {
                        ZStack {
                            RoundedRectangle(cornerRadius: 16, style: .continuous)
                                .fill(colors.primary.opacity(0.12))
                                .frame(width: 48, height: 48)
                            Image(systemName: "plus")
                                .font(.system(size: 20, weight: .semibold))
                                .foregroundStyle(colors.primary)
                        }
                        .accessibilityHidden(true)

                        VStack(alignment: .leading, spacing: 2) {
                            Text("Добавить автобус")
                                .font(AppTypography.titleMedium)
                                .foregroundStyle(colors.onBackground)
                            Text("Новый автобус или изменение схемы существующего")
                                .font(AppTypography.bodyMedium)
                                .foregroundStyle(colors.onSurfaceVariant)
                                .multilineTextAlignment(.leading)
                                .fixedSize(horizontal: false, vertical: true)
                        }

                        Spacer(minLength: 8)

                        Image(systemName: "chevron.right")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(colors.onSurfaceVariant)
                            .accessibilityHidden(true)
                    }
                    .padding(16)
                    .contentShape(Rectangle())
                }
                .buttonStyle(PressableButtonStyle())
                .accessibilityLabel("Добавить автобус")
                .accessibilityHint("Новый автобус или изменение схемы существующего")
            }

            HStack(alignment: .center, spacing: 8) {
                Text("Мои автобусы")
                    .font(AppTypography.titleMedium)
                    .foregroundStyle(colors.onBackground)

                Spacer(minLength: 8)

                if !myBuses.isEmpty {
                    Text("\(myBuses.count)")
                        .font(AppTypography.labelLarge)
                        .foregroundStyle(colors.primary)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 4)
                        .background(
                            Capsule(style: .continuous)
                                .fill(colors.primary.opacity(0.12))
                        )
                        .accessibilityLabel("Добавлено автобусов: \(myBuses.count)")
                }
            }
            .padding(.top, 4)

            if myBuses.isEmpty {
                Text("Вы ещё не добавляли свои автобусы. Нажмите «Добавить автобус», чтобы создать новый или изменить схему существующего.")
                    .font(AppTypography.bodyMedium)
                    .foregroundStyle(colors.onSurfaceVariant)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.horizontal, 4)
            } else {
                ForEach(myBuses) { bus in
                    MyBusCard(
                        bus: bus,
                        onEdit: { openEditor(routeFor(bus)) },
                        onDelete: { pendingDelete = bus }
                    )
                }
            }
        }
    }

    // MARK: О приложении

    private var aboutSection: some View {
        VStack(alignment: .leading, spacing: AppMetrics.itemSpacing) {
            sectionTitle("О приложении")

            SettingsCard {
                VStack(alignment: .leading, spacing: 16) {
                    HStack(spacing: 12) {
                        ZStack {
                            RoundedRectangle(cornerRadius: 16, style: .continuous)
                                .fill(colors.primary.opacity(0.12))
                                .frame(width: 48, height: 48)
                            Image(systemName: "bus.fill")
                                .font(.system(size: 20, weight: .medium))
                                .foregroundStyle(colors.primary)
                        }
                        .accessibilityHidden(true)

                        VStack(alignment: .leading, spacing: 2) {
                            Text("BusSeats")
                                .font(AppTypography.titleLarge)
                                .foregroundStyle(colors.onBackground)
                            Text("Версия \(aboutAppVersion) · офлайн-справочник")
                                .font(AppTypography.bodyMedium)
                                .foregroundStyle(colors.onSurfaceVariant)
                        }
                    }

                    Text("Схемы мест автобусов под рукой: найдите автобус по номеру или марке и посмотрите, где находятся места. Приложение работает без интернета, а свои автобусы можно добавлять и редактировать прямо на телефоне.")
                        .font(AppTypography.bodyMedium)
                        .foregroundStyle(colors.onSurfaceVariant)
                        .fixedSize(horizontal: false, vertical: true)

                    Divider()
                        .overlay(colors.onSurfaceVariant.opacity(0.16))

                    Link(destination: telegramURL) {
                        HStack(spacing: 12) {
                            ZStack {
                                RoundedRectangle(cornerRadius: 12, style: .continuous)
                                    .fill(colors.primary.opacity(0.12))
                                    .frame(width: 44, height: 44)
                                Image(systemName: "paperplane.fill")
                                    .font(.system(size: 18, weight: .medium))
                                    .foregroundStyle(colors.primary)
                            }
                            .accessibilityHidden(true)

                            VStack(alignment: .leading, spacing: 2) {
                                Text("Telegram")
                                    .font(AppTypography.titleMedium)
                                    .foregroundStyle(colors.onBackground)
                                Text("\(telegramUsername) · связь и новости")
                                    .font(AppTypography.bodyMedium)
                                    .foregroundStyle(colors.primary)
                            }

                            Spacer(minLength: 8)

                            Image(systemName: "chevron.right")
                                .font(.system(size: 14, weight: .semibold))
                                .foregroundStyle(colors.onSurfaceVariant)
                                .accessibilityHidden(true)
                        }
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Telegram \(telegramUsername)")
                    .accessibilityHint("Открыть чат в Telegram")
                }
                .padding(16)
            }
        }
    }

    // MARK: Общие элементы

    private func sectionTitle(_ text: String) -> some View {
        Text(text)
            .font(AppTypography.titleMedium)
            .foregroundStyle(colors.primary)
            .padding(.horizontal, 4)
    }
}

// MARK: - Строка выбора темы

/// Строка выбора темы: название, описание и галочка у выбранной.
private struct ThemeOptionRow: View {
    let theme: AppTheme
    let isSelected: Bool
    let onSelect: () -> Void

    @Environment(\.appColors) private var colors

    var body: some View {
        Button(action: onSelect) {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(theme.title)
                        .font(AppTypography.bodyLarge)
                        .foregroundStyle(isSelected ? colors.primary : colors.onBackground)
                    Text(theme.subtitle)
                        .font(AppTypography.bodyMedium)
                        .foregroundStyle(colors.onSurfaceVariant)
                }

                Spacer(minLength: 8)

                if isSelected {
                    Image(systemName: "checkmark")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundStyle(colors.primary)
                        .accessibilityHidden(true)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .frame(maxWidth: .infinity, minHeight: 60, alignment: .leading)
            .background(isSelected ? colors.primary.opacity(0.08) : Color.clear)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .ignore)
        .accessibilityAddTraits(isSelected ? [.isButton, .isSelected] : [.isButton])
        .accessibilityLabel("\(theme.title), \(theme.subtitle)")
        .accessibilityHint(isSelected ? "Тема уже выбрана" : "Выбрать тему")
    }
}

// MARK: - Кнопка выбора цветовой схемы

/// Кнопка выбора цветовой схемы: миниатюра палитры, название и галочка у выбранной.
private struct PaletteOptionButton: View {
    let palette: AccentPalette
    let isSelected: Bool
    let onSelect: () -> Void

    @Environment(\.appColors) private var colors

    var body: some View {
        let preview = palette.preview(for: colors.scheme)

        Button(action: onSelect) {
            HStack(spacing: 10) {
                ZStack {
                    RoundedRectangle(cornerRadius: 8, style: .continuous)
                        .fill(preview.background)
                        .frame(width: 34, height: 34)
                    Circle()
                        .fill(preview.accent)
                        .frame(width: 18, height: 18)
                    Circle()
                        .fill(preview.text)
                        .frame(width: 6, height: 6)
                        .offset(x: 9, y: -9)
                }
                .overlay(
                    RoundedRectangle(cornerRadius: 8, style: .continuous)
                        .strokeBorder(colors.onSurfaceVariant.opacity(0.2), lineWidth: 1)
                )

                Text(palette.title)
                    .font(AppTypography.labelLarge)
                    .foregroundStyle(isSelected ? colors.primary : colors.onBackground)
                    .lineLimit(1)
                    .minimumScaleFactor(0.85)

                Spacer(minLength: 0)

                if isSelected {
                    Image(systemName: "checkmark.circle.fill")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(colors.primary)
                        .accessibilityHidden(true)
                }
            }
            .padding(.horizontal, 10)
            .frame(maxWidth: .infinity, minHeight: 52, alignment: .leading)
            .background(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(isSelected ? colors.primary.opacity(0.10) : colors.surfaceContainer.opacity(0.7))
            )
            .overlay(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .strokeBorder(isSelected ? colors.primary : Color.clear, lineWidth: 1.5)
            )
            .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        }
        .buttonStyle(PressableButtonStyle())
        .accessibilityElement(children: .ignore)
        .accessibilityAddTraits(isSelected ? [.isButton, .isSelected] : [.isButton])
        .accessibilityLabel("Цветовая схема \(palette.title)")
        .accessibilityHint(isSelected ? "Схема уже выбрана" : palette.subtitle)
    }
}

// MARK: - Карточка пользовательского автобуса

/// Карточка автобуса в списке «Мои автобусы»: нажатие — редактирование, корзина — удаление.
private struct MyBusCard: View {
    let bus: Bus
    let onEdit: () -> Void
    let onDelete: () -> Void

    @Environment(\.appColors) private var colors

    private var displayTitle: String {
        bus.marka.isEmpty ? bus.number : bus.marka
    }

    /// Подпись: номер (если есть марка и номер) и количество мест.
    private var details: String {
        var parts: [String] = []
        if !bus.marka.isEmpty && !bus.number.isEmpty {
            parts.append(bus.number)
        }
        parts.append("Мест: \(bus.seatCount)")
        return parts.joined(separator: " · ")
    }

    var body: some View {
        HStack(spacing: 0) {
            Button(action: onEdit) {
                HStack(spacing: 12) {
                    ZStack {
                        Circle()
                            .fill(colors.primary.opacity(0.12))
                            .frame(width: 44, height: 44)
                        Image(systemName: "bus.fill")
                            .font(.system(size: 18, weight: .medium))
                            .foregroundStyle(colors.primary)
                    }
                    .accessibilityHidden(true)

                    VStack(alignment: .leading, spacing: 2) {
                        Text(displayTitle)
                            .font(AppTypography.titleMedium)
                            .foregroundStyle(colors.onBackground)
                            .lineLimit(1)
                        Text(details)
                            .font(AppTypography.bodyMedium)
                            .foregroundStyle(colors.onSurfaceVariant)
                            .lineLimit(1)
                    }

                    Spacer(minLength: 4)
                }
                .padding(.leading, 16)
                .padding(.vertical, 14)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel("\(bus.title), \(details)")
            .accessibilityHint("Изменить схему мест")

            Button(action: onDelete) {
                Image(systemName: "trash")
                    .font(.system(size: 16, weight: .medium))
                    .foregroundStyle(colors.onSurfaceVariant)
                    .frame(width: 44, height: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Удалить автобус \(bus.title)")
            .padding(.trailing, 4)
        }
        .background(
            RoundedRectangle(cornerRadius: AppMetrics.cardCornerRadius, style: .continuous)
                .fill(colors.surface)
        )
        .clipShape(RoundedRectangle(cornerRadius: AppMetrics.cardCornerRadius, style: .continuous))
        .shadow(color: colors.cardShadow, radius: 8, x: 0, y: 2)
    }
}

// MARK: - Карточка раздела настроек

/// Карточка раздела настроек: поверхность `surface`, радиус 28 и мягкая тень.
private struct SettingsCard<Content: View>: View {
    @Environment(\.appColors) private var colors
    private let content: Content

    init(@ViewBuilder content: () -> Content) {
        self.content = content()
    }

    var body: some View {
        content
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(
                RoundedRectangle(cornerRadius: AppMetrics.cardCornerRadius, style: .continuous)
                    .fill(colors.surface)
            )
            .clipShape(RoundedRectangle(cornerRadius: AppMetrics.cardCornerRadius, style: .continuous))
            .shadow(color: colors.cardShadow, radius: 8, x: 0, y: 2)
    }
}
