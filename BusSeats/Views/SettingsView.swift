import Foundation
import SwiftUI
import CoreTransferable
import UniformTypeIdentifiers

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

/// Экран «Настройки»: выбор темы и акцента цветовым кругом, добавление и редактирование
/// автобусов («Мои автобусы») и раздел «О приложении» со ссылкой на Telegram.
struct SettingsView: View {
    @ObservedObject var store: BusStore
    @ObservedObject var prefs: AppPreferences

    @Environment(\.appColors) private var colors
    @Environment(\.dismiss) private var dismiss

    @State private var path: [SettingsRoute] = []
    @State private var pendingDelete: Bus?
    @State private var importSession: TransferImportSession?
    @State private var transferNotice: TransferNotice?
    @State private var isPickingTransferFile = false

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
                    transferSection
                    aboutSection
                }
                .padding(.horizontal, AppMetrics.screenPadding)
                .padding(.top, 8)
                .padding(.bottom, 32)
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .background(colors.background.ignoresSafeArea())
            .fileImporter(
                isPresented: $isPickingTransferFile,
                allowedContentTypes: [.json],
                allowsMultipleSelection: false
            ) { result in
                handleTransferFile(result)
            }
            .sheet(item: $importSession) { session in
                TransferImportView(
                    store: store,
                    candidates: session.candidates,
                    onClose: { importSession = nil }
                )
            }
            .alert(item: $transferNotice) { notice in
                Alert(
                    title: Text(notice.title),
                    message: Text(notice.message),
                    dismissButton: .default(Text("Понятно"))
                )
            }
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
                AccentColorWheelCard(hue: $prefs.accentHue)
            }

            Text("Проведите пальцем по кругу и выберите любой акцент. Вместе с ним подстраиваются фон, карточки и цвет надписей. Выбор сохраняется на телефоне.")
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

    // MARK: Передача данных

    /// Имя файла для отправки: BusSeats-автобусы-ГГГГ-ММ-ДД.json.
    private var transferFileName: String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM-dd"
        return "BusSeats-автобусы-\(formatter.string(from: Date())).json"
    }

    private var transferSection: some View {
        VStack(alignment: .leading, spacing: AppMetrics.itemSpacing) {
            sectionTitle("Передача данных")

            SettingsCard {
                VStack(spacing: 0) {
                    if let data = store.exportTransferData() {
                        ShareLink(
                            item: BusTransferDocument(data: data, fileName: transferFileName),
                            preview: SharePreview("Автобусы BusSeats", image: Image(systemName: "bus.fill"))
                        ) {
                            TransferActionRow(
                                systemImage: "square.and.arrow.up",
                                title: "Поделиться файлом",
                                subtitle: "Отправить свои автобусы другу"
                            )
                        }
                        .buttonStyle(PressableButtonStyle())
                        .accessibilityLabel("Поделиться файлом")
                        .accessibilityHint("Отправить свои автобусы другу")
                    } else {
                        Button {
                            transferNotice = TransferNotice(
                                title: "Передача данных",
                                message: "Пока нечего передать: добавьте свой автобус или измените схему существующего."
                            )
                        } label: {
                            TransferActionRow(
                                systemImage: "square.and.arrow.up",
                                title: "Поделиться файлом",
                                subtitle: "Отправить свои автобусы другу"
                            )
                        }
                        .buttonStyle(PressableButtonStyle())
                        .accessibilityLabel("Поделиться файлом")
                        .accessibilityHint("Отправить свои автобусы другу")
                    }

                    Divider()
                        .overlay(colors.onSurfaceVariant.opacity(0.16))
                        .padding(.horizontal, 16)

                    Button {
                        isPickingTransferFile = true
                    } label: {
                        TransferActionRow(
                            systemImage: "square.and.arrow.down",
                            title: "Импортировать из файла",
                            subtitle: "Выбрать нужные автобусы и подтвердить замену"
                        )
                    }
                    .buttonStyle(PressableButtonStyle())
                    .accessibilityLabel("Импортировать из файла")
                    .accessibilityHint("Выбрать нужные автобусы и подтвердить замену")
                }
            }

            Text("Файл с вашими автобусами и изменёнными схемами можно передать через Telegram, WhatsApp или другим способом. Получатель откроет его в BusSeats и сам выберет, какие автобусы добавить.")
                .font(AppTypography.bodyMedium)
                .foregroundStyle(colors.onSurfaceVariant)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, 4)
        }
    }

    /// Читает выбранный файл и открывает лист выбора автобусов; ошибки показывает в окне-сообщении.
    private func handleTransferFile(_ result: Result<[URL], Error>) {
        switch result {
        case .failure:
            // Пользователь закрыл выбор файла — ничего не показываем.
            break
        case .success(let urls):
            guard let url = urls.first else { return }
            let accessing = url.startAccessingSecurityScopedResource()
            defer {
                if accessing { url.stopAccessingSecurityScopedResource() }
            }
            do {
                let data = try Data(contentsOf: url)
                let candidates = try store.analyzeTransfer(data)
                importSession = TransferImportSession(candidates: candidates)
            } catch let error as TransferError {
                transferNotice = TransferNotice(
                    title: "Не удалось импортировать",
                    message: error.errorDescription ?? "Это не файл BusSeats или он повреждён."
                )
            } catch {
                transferNotice = TransferNotice(
                    title: "Не удалось импортировать",
                    message: "Не получилось прочитать выбранный файл."
                )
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

// MARK: - Выбор акцента цветовым кругом

/// Карточка выбора акцента: цветовое кольцо, по которому можно провести пальцем,
/// и живое превью получившейся палитры. Оттенок сохраняется сразу при движении.
private struct AccentColorWheelCard: View {
    @Binding var hue: Double

    @Environment(\.appColors) private var colors

    private let wheelSize: CGFloat = 236
    private let ringWidth: CGFloat = 30
    private let markerSize: CGFloat = 36

    var body: some View {
        let accent = AccentColor(hue: hue)

        VStack(spacing: 16) {
            colorWheel(accent: accent)
                .frame(width: wheelSize, height: wheelSize)
                .accessibilityElement()
                .accessibilityLabel("Цветовой круг")
                .accessibilityValue(accent.title)
                .accessibilityAdjustableAction { direction in
                    switch direction {
                    case .increment:
                        hue = AccentColor.normalized(hue + 10)
                    case .decrement:
                        hue = AccentColor.normalized(hue - 10)
                    @unknown default:
                        break
                    }
                }

            palettePreview(accent: accent)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 20)
        .frame(maxWidth: .infinity)
    }

    /// Кольцо из цветных сегментов (красный сверху, дальше по часовой стрелке) и маркер оттенка.
    private func colorWheel(accent: AccentColor) -> some View {
        GeometryReader { proxy in
            let size = min(proxy.size.width, proxy.size.height)
            let center = CGPoint(x: size / 2, y: size / 2)
            let radius = (size - ringWidth) / 2
            let markerAngle = Angle.degrees(accent.hue - 90).radians
            let markerPoint = CGPoint(
                x: center.x + radius * CGFloat(cos(markerAngle)),
                y: center.y + radius * CGFloat(sin(markerAngle))
            )

            ZStack {
                Canvas { context, _ in
                    let segments = 180
                    let step = 360.0 / Double(segments)
                    for index in 0..<segments {
                        let segmentHue = Double(index) * step
                        var path = Path()
                        path.addArc(
                            center: center,
                            radius: radius,
                            startAngle: .degrees(segmentHue - 90 - 0.8),
                            endAngle: .degrees(segmentHue - 90 + step + 0.8),
                            clockwise: false
                        )
                        context.stroke(
                            path,
                            with: .color(Color(hue: segmentHue / 360, saturation: 0.82, brightness: 0.95)),
                            style: StrokeStyle(lineWidth: ringWidth, lineCap: .butt)
                        )
                    }
                }
                .frame(width: size, height: size)

                ZStack {
                    Circle()
                        .fill(Color.white)
                        .frame(width: markerSize, height: markerSize)
                        .shadow(color: Color.black.opacity(0.28), radius: 4, x: 0, y: 2)
                    Circle()
                        .fill(accent.wheelColor)
                        .frame(width: markerSize - 12, height: markerSize - 12)
                }
                .position(markerPoint)
            }
            .frame(width: size, height: size)
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0)
                    .onChanged { value in
                        updateHue(at: value.location, center: center)
                    }
            )
        }
        .frame(width: wheelSize, height: wheelSize)
    }

    /// Переводит точку касания в оттенок: 0° — сверху, дальше по часовой стрелке.
    private func updateHue(at point: CGPoint, center: CGPoint) {
        let dx = point.x - center.x
        let dy = point.y - center.y
        guard dx * dx + dy * dy > 100 else { return }
        let degrees = atan2(dy, dx) * 180 / .pi
        hue = AccentColor.normalized(degrees + 90)
    }

    /// Живое превью палитры: мини-макет экрана, название оттенка и HEX основного цвета.
    private func palettePreview(accent: AccentColor) -> some View {
        let sample = AppColors(scheme: colors.scheme, isAmoled: colors.isAmoled, hue: accent.hue)

        return HStack(spacing: 12) {
            ZStack {
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .fill(sample.background)
                    .frame(width: 56, height: 44)
                RoundedRectangle(cornerRadius: 7, style: .continuous)
                    .fill(sample.surface)
                    .frame(width: 36, height: 28)
                Circle()
                    .fill(sample.primary)
                    .frame(width: 14, height: 14)
            }
            .overlay(
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .strokeBorder(colors.onSurfaceVariant.opacity(0.22), lineWidth: 1)
                    .frame(width: 56, height: 44)
            )
            .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 2) {
                Text("Акцент: \(accent.title)")
                    .font(AppTypography.titleMedium)
                    .foregroundStyle(colors.onBackground)
                Text("Оттенок \(Int(accent.hue.rounded()))° · \(sample.primaryHex)")
                    .font(AppTypography.bodyMedium)
                    .foregroundStyle(colors.onSurfaceVariant)
                    .monospacedDigit()
            }

            Spacer(minLength: 0)

            Circle()
                .fill(sample.primary)
                .frame(width: 28, height: 28)
                .overlay(
                    Circle()
                        .strokeBorder(colors.onSurfaceVariant.opacity(0.2), lineWidth: 1)
                )
                .accessibilityHidden(true)
        }
        .padding(12)
        .background(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .fill(colors.surfaceContainer.opacity(0.7))
        )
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

// MARK: - Передача данных

/// Сообщение пользователю после экспорта, импорта или ошибки чтения файла.
private struct TransferNotice: Identifiable {
    let id = UUID()
    let title: String
    let message: String
}

/// Прочитанный файл: список автобусов для листа выбора.
private struct TransferImportSession: Identifiable {
    let id = UUID()
    let candidates: [TransferCandidate]
}

/// Файл для системного меню «Поделиться»: JSON записывается во временную папку в момент отправки.
struct BusTransferDocument: Transferable {
    let data: Data
    let fileName: String

    static var transferRepresentation: some TransferRepresentation {
        FileRepresentation(exportedContentType: .json) { document in
            let url = FileManager.default.temporaryDirectory.appendingPathComponent(document.fileName)
            try document.data.write(to: url, options: .atomic)
            return SentTransferredFile(url)
        }
    }
}

/// Строка действия в разделе «Передача данных»: иконка, название, подпись и стрелка.
private struct TransferActionRow: View {
    let systemImage: String
    let title: String
    let subtitle: String

    @Environment(\.appColors) private var colors

    var body: some View {
        HStack(spacing: 16) {
            ZStack {
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(colors.primary.opacity(0.12))
                    .frame(width: 48, height: 48)
                Image(systemName: systemImage)
                    .font(.system(size: 20, weight: .semibold))
                    .foregroundStyle(colors.primary)
            }
            .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(AppTypography.titleMedium)
                    .foregroundStyle(colors.onBackground)
                Text(subtitle)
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
}

// MARK: - Лист импорта автобусов из файла

/// Лист выбора автобусов из файла: новые можно отметить, для совпадающих —
/// подтвердить замену схемы или оставить свою.
private struct TransferImportView: View {
    let store: BusStore
    let candidates: [TransferCandidate]
    let onClose: () -> Void

    @Environment(\.appColors) private var colors

    @State private var selectedNew: Set<Int>
    @State private var replaceConflicts: Set<Int> = []
    @State private var summaryMessage: String?

    init(store: BusStore, candidates: [TransferCandidate], onClose: @escaping () -> Void) {
        self.store = store
        self.candidates = candidates
        self.onClose = onClose
        _selectedNew = State(initialValue: Set(candidates.filter { $0.isNew }.map(\.id)))
    }

    /// Отмеченные автобусы: новые — выбранные, совпадающие — те, где выбрана замена.
    private var chosenBuses: [TransferBus] {
        candidates.compactMap { candidate in
            if candidate.isNew && selectedNew.contains(candidate.id) { return candidate.bus }
            if candidate.isConflict && replaceConflicts.contains(candidate.id) { return candidate.bus }
            return nil
        }
    }

    private var summaryAlertBinding: Binding<Bool> {
        Binding(
            get: { summaryMessage != nil },
            set: { newValue in
                if !newValue { summaryMessage = nil }
            }
        )
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: AppMetrics.itemSpacing) {
                    Text("В файле автобусов: \(candidates.count). Отметьте, какие добавить в справочник. Если автобус уже есть, схема не заменится без вашего подтверждения.")
                        .font(AppTypography.bodyMedium)
                        .foregroundStyle(colors.onSurfaceVariant)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.horizontal, 4)

                    ForEach(candidates) { candidate in
                        TransferCandidateCard(
                            candidate: candidate,
                            newSelected: selectedNew.contains(candidate.id),
                            replaceSelected: replaceConflicts.contains(candidate.id),
                            onToggleNew: { isOn in
                                if isOn {
                                    selectedNew.insert(candidate.id)
                                } else {
                                    selectedNew.remove(candidate.id)
                                }
                            },
                            onChooseReplace: { replaceConflicts.insert(candidate.id) },
                            onChooseKeep: { replaceConflicts.remove(candidate.id) }
                        )
                    }

                    Button(action: applySelection) {
                        Text(chosenBuses.isEmpty ? "Выберите автобусы" : "Импортировать: \(chosenBuses.count)")
                            .font(AppTypography.labelLarge)
                            .foregroundStyle(colors.onPrimary)
                            .frame(maxWidth: .infinity, minHeight: AppMetrics.buttonHeight, maxHeight: AppMetrics.buttonHeight)
                            .background(
                                RoundedRectangle(cornerRadius: AppMetrics.buttonCornerRadius, style: .continuous)
                                    .fill(colors.primary.opacity(chosenBuses.isEmpty ? 0.38 : 1))
                            )
                            .contentShape(RoundedRectangle(cornerRadius: AppMetrics.buttonCornerRadius, style: .continuous))
                    }
                    .buttonStyle(PressableButtonStyle())
                    .disabled(chosenBuses.isEmpty)
                    .padding(.top, 8)
                    .accessibilityLabel(chosenBuses.isEmpty ? "Выберите автобусы" : "Импортировать автобусы: \(chosenBuses.count)")
                }
                .padding(.horizontal, AppMetrics.screenPadding)
                .padding(.top, 8)
                .padding(.bottom, 32)
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .background(colors.background.ignoresSafeArea())
            .navigationTitle("Автобусы из файла")
            .navigationBarTitleDisplayMode(.inline)
            .toolbarBackground(colors.background, for: .navigationBar)
            .toolbarBackground(.visible, for: .navigationBar)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button("Отмена") {
                        onClose()
                    }
                    .font(AppTypography.labelLarge)
                    .foregroundStyle(colors.primary)
                }
            }
        }
        .tint(colors.primary)
        .alert("Импорт завершён", isPresented: summaryAlertBinding) {
            Button("Понятно") {
                summaryMessage = nil
                onClose()
            }
        } message: {
            Text(summaryMessage ?? "")
        }
    }

    /// Применяет выбранные автобусы и показывает итог; лист закроется по кнопке «Понятно».
    private func applySelection() {
        let buses = chosenBuses
        guard !buses.isEmpty else { return }
        let summary = store.applyTransfer(buses)
        summaryMessage = summary.message
    }
}

/// Карточка автобуса из файла: новый, уже есть или совпадает по названию и номеру.
private struct TransferCandidateCard: View {
    let candidate: TransferCandidate
    let newSelected: Bool
    let replaceSelected: Bool
    let onToggleNew: (Bool) -> Void
    let onChooseReplace: () -> Void
    let onChooseKeep: () -> Void

    @Environment(\.appColors) private var colors

    private var cardShape: RoundedRectangle {
        RoundedRectangle(cornerRadius: AppMetrics.cardCornerRadius, style: .continuous)
    }

    var body: some View {
        Group {
            if candidate.isNew {
                newContent
            } else if candidate.isIdentical {
                identicalContent
            } else {
                conflictContent
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(cardShape.fill(colors.surface))
        .clipShape(cardShape)
        .shadow(color: colors.cardShadow, radius: 8, x: 0, y: 2)
    }

    // MARK: Новый автобус

    private var newContent: some View {
        Button {
            onToggleNew(!newSelected)
        } label: {
            HStack(spacing: 12) {
                CheckBoxMark(checked: newSelected)
                VStack(alignment: .leading, spacing: 2) {
                    Text(candidate.bus.title)
                        .font(AppTypography.titleMedium)
                        .foregroundStyle(colors.onBackground)
                        .lineLimit(1)
                    Text("Мест: \(candidate.bus.seatCount)")
                        .font(AppTypography.bodyMedium)
                        .foregroundStyle(colors.onSurfaceVariant)
                        .lineLimit(1)
                }
                Spacer(minLength: 8)
                StatusBadge(text: "Новый", color: colors.primary)
            }
            .padding(16)
            .contentShape(Rectangle())
        }
        .buttonStyle(PressableButtonStyle())
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(candidate.bus.title), мест: \(candidate.bus.seatCount), новый")
        .accessibilityValue(newSelected ? "Выбран" : "Не выбран")
        .accessibilityHint("Добавить в справочник")
        .accessibilityAddTraits(newSelected ? [.isButton, .isSelected] : [.isButton])
    }

    // MARK: Уже есть с такой же схемой

    private var identicalContent: some View {
        HStack(spacing: 12) {
            Image(systemName: "checkmark.circle.fill")
                .font(.system(size: 22, weight: .medium))
                .foregroundStyle(colors.onSurfaceVariant)
                .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 2) {
                Text(candidate.bus.title)
                    .font(AppTypography.titleMedium)
                    .foregroundStyle(colors.onBackground)
                    .lineLimit(1)
                Text("Мест: \(candidate.bus.seatCount) · схема совпадает с вашей")
                    .font(AppTypography.bodyMedium)
                    .foregroundStyle(colors.onSurfaceVariant)
                    .fixedSize(horizontal: false, vertical: true)
            }

            Spacer(minLength: 8)

            StatusBadge(text: "Уже есть", color: colors.onSurfaceVariant)
        }
        .padding(16)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(candidate.bus.title), мест: \(candidate.bus.seatCount), уже есть, схема совпадает")
    }

    // MARK: Совпадает по названию, но схема другая

    private var conflictContent: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .top, spacing: 8) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(candidate.bus.title)
                        .font(AppTypography.titleMedium)
                        .foregroundStyle(colors.onBackground)
                        .lineLimit(1)
                    Text("Мест: \(candidate.bus.seatCount) · у вас уже есть, но схема отличается")
                        .font(AppTypography.bodyMedium)
                        .foregroundStyle(colors.onSurfaceVariant)
                        .fixedSize(horizontal: false, vertical: true)
                }

                Spacer(minLength: 4)

                StatusBadge(text: "Совпадает", color: colors.error)
            }

            HStack(spacing: 8) {
                ChoiceChip(text: "Заменить мою", selected: replaceSelected, action: onChooseReplace)
                ChoiceChip(text: "Оставить мою", selected: !replaceSelected, action: onChooseKeep)
            }
        }
        .padding(16)
    }
}

/// Квадратный флажок выбора автобуса.
private struct CheckBoxMark: View {
    let checked: Bool

    @Environment(\.appColors) private var colors

    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 7, style: .continuous)
                .fill(checked ? colors.primary : Color.clear)
                .frame(width: 24, height: 24)
            RoundedRectangle(cornerRadius: 7, style: .continuous)
                .strokeBorder(checked ? colors.primary : colors.onSurfaceVariant, lineWidth: 2)
                .frame(width: 24, height: 24)
            if checked {
                Image(systemName: "checkmark")
                    .font(.system(size: 13, weight: .bold))
                    .foregroundStyle(colors.onPrimary)
            }
        }
        .accessibilityHidden(true)
    }
}

/// Маленькая плашка статуса автобуса: «Новый», «Уже есть», «Совпадает».
private struct StatusBadge: View {
    let text: String
    let color: Color

    var body: some View {
        Text(text)
            .font(AppTypography.labelLarge)
            .foregroundStyle(color)
            .padding(.horizontal, 10)
            .padding(.vertical, 4)
            .background(
                Capsule(style: .continuous)
                    .fill(color.opacity(0.12))
            )
    }
}

/// Переключатель из двух вариантов для совпадающего автобуса.
private struct ChoiceChip: View {
    let text: String
    let selected: Bool
    let action: () -> Void

    @Environment(\.appColors) private var colors

    var body: some View {
        Button(action: action) {
            Text(text)
                .font(AppTypography.labelLarge)
                .foregroundStyle(selected ? colors.onPrimary : colors.onBackground)
                .lineLimit(1)
                .frame(maxWidth: .infinity, minHeight: 42)
                .background(
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .fill(selected ? colors.primary : colors.surfaceContainer)
                )
                .contentShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
        }
        .buttonStyle(PressableButtonStyle())
        .accessibilityAddTraits(selected ? [.isSelected] : [])
    }
}
