import Foundation
import SwiftUI

// MARK: - Экран поиска

struct SearchView: View {
    @ObservedObject var store: BusStore
    @ObservedObject var prefs: AppPreferences

    @Environment(\.appColors) private var colors

    @State private var mode: SearchMode = .number
    @State private var query = ""
    @State private var results: [Bus] = []
    @State private var didSearch = false
    @State private var validationMessage: String?
    @State private var path: [Bus] = []
    @State private var showSettings = false
    /// Развёрнут ли нижний «островок» поиска в полную форму.
    @State private var isIslandExpanded = false
    @FocusState private var isSearchFieldFocused: Bool

    init(store: BusStore, prefs: AppPreferences) {
        _store = ObservedObject(wrappedValue: store)
        _prefs = ObservedObject(wrappedValue: prefs)

        #if DEBUG
        if let scenario = ScreenshotScenario.current {
            let initialState = scenario.initialState(store: store)
            _mode = State(initialValue: initialState.mode)
            _query = State(initialValue: initialState.query)
            _results = State(initialValue: initialState.results)
            _didSearch = State(initialValue: initialState.didSearch)
            _validationMessage = State(initialValue: initialState.validationMessage)
            _path = State(initialValue: initialState.path)
            _showSettings = State(initialValue: initialState.showsSettings)
        }
        #endif
    }

    /// Показывать ли подсказку-онбординг при первом запуске (в сценариях скриншотов — нет).
    private var showsOnboarding: Bool {
        #if DEBUG
        if ScreenshotScenario.current != nil { return false }
        #endif
        return !prefs.hasSeenOnboarding
    }

    var body: some View {
        NavigationStack(path: $path) {
            ScrollView {
                VStack(alignment: .leading, spacing: AppMetrics.sectionSpacing) {
                    if showsOnboarding {
                        onboardingCard
                            .transition(.opacity.combined(with: .move(edge: .top)))
                    }
                    resultsArea
                }
                .animation(.easeInOut(duration: 0.22), value: showsOnboarding)
                .padding(.horizontal, AppMetrics.screenPadding)
                .padding(.top, 8)
                .padding(.bottom, 24)
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .scrollDismissesKeyboard(.interactively)
            .safeAreaInset(edge: .bottom, spacing: 0) {
                searchIsland
            }
            .background(colors.background.ignoresSafeArea())
            .navigationTitle("Найти автобус")
            .navigationBarTitleDisplayMode(.large)
            .toolbarBackground(colors.background, for: .navigationBar)
            .toolbarBackground(.visible, for: .navigationBar)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        collapseIsland()
                        prefs.completeOnboarding()
                        showSettings = true
                    } label: {
                        Image(systemName: "gearshape")
                            .font(.system(size: 18, weight: .semibold))
                            .foregroundStyle(colors.onSurfaceVariant)
                            .frame(width: 44, height: 44)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Настройки")
                }
            }
            .navigationDestination(for: Bus.self) { bus in
                SeatMapView(bus: bus)
            }
            .onChange(of: isSearchFieldFocused) { _, focused in
                // Клавиатура скрыта (например, прокруткой) — сворачиваем островок,
                // если нет сообщения валидации, которое нужно показать.
                if !focused && isIslandExpanded && validationMessage == nil {
                    collapseIsland(clearValidation: false)
                }
            }
        }
        .tint(colors.primary)
        .background(colors.background.ignoresSafeArea())
        .sheet(isPresented: $showSettings) {
            SettingsView(store: store, prefs: prefs)
        }
    }

    // MARK: Подсказка при первом запуске

    /// Карточка-онбординг: объясняет, как добавить свой автобус через шестерёнку.
    private var onboardingCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(alignment: .top, spacing: 12) {
                ZStack {
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .fill(colors.primary.opacity(0.12))
                        .frame(width: 44, height: 44)
                    Image(systemName: "gearshape.fill")
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundStyle(colors.primary)
                }
                .accessibilityHidden(true)

                VStack(alignment: .leading, spacing: 4) {
                    Text("Как добавить свой автобус?")
                        .font(AppTypography.titleMedium)
                        .foregroundStyle(colors.onBackground)

                    Text("1. Нажмите на шестерёнку в правом верхнем углу.\n2. Выберите «Добавить автобус».\n3. Введите марку и/или номер — откроется схема мест, где можно ввести номера мест.")
                        .font(AppTypography.bodyMedium)
                        .foregroundStyle(colors.onSurfaceVariant)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }

            Button {
                collapseIsland()
                prefs.completeOnboarding()
            } label: {
                Text("Понятно")
                    .font(AppTypography.labelLarge)
                    .foregroundStyle(colors.primary)
                    .frame(maxWidth: .infinity, minHeight: 44)
                    .background(
                        RoundedRectangle(cornerRadius: AppMetrics.buttonCornerRadius, style: .continuous)
                            .fill(colors.primary.opacity(0.12))
                    )
                    .contentShape(RoundedRectangle(cornerRadius: AppMetrics.buttonCornerRadius, style: .continuous))
            }
            .buttonStyle(PressableButtonStyle())
            .accessibilityLabel("Скрыть подсказку")
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            RoundedRectangle(cornerRadius: AppMetrics.cardCornerRadius, style: .continuous)
                .fill(colors.surface)
        )
        .shadow(color: colors.cardShadow, radius: 8, x: 0, y: 2)
    }

    // MARK: Плавающий «островок» поиска

    /// Плавающая панель поиска внизу экрана: в свёрнутом виде — компактная капсула
    /// с режимом, запросом и круглой кнопкой «Найти», при нажатии разворачивается
    /// в полную форму (переключатель режима, поле с валидацией и кнопка «Найти»).
    private var searchIsland: some View {
        let shape = RoundedRectangle(
            cornerRadius: isIslandExpanded ? AppMetrics.cardCornerRadius : 30,
            style: .continuous
        )

        return VStack(alignment: .leading, spacing: 12) {
            if isIslandExpanded {
                expandedIslandContent
                    .transition(.opacity.combined(with: .move(edge: .bottom)))
            } else {
                collapsedIslandContent
                    .transition(.opacity)
            }
        }
        .padding(isIslandExpanded ? 16 : 8)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(shape.fill(colors.surface))
        .clipShape(shape)
        .overlay(shape.strokeBorder(colors.onSurfaceVariant.opacity(0.12), lineWidth: 1))
        .shadow(color: Color.black.opacity(colors.scheme == .dark ? 0.45 : 0.16), radius: 18, x: 0, y: 8)
        .animation(.spring(response: 0.34, dampingFraction: 0.86), value: isIslandExpanded)
        .padding(.horizontal, 12)
        .padding(.top, 6)
        .padding(.bottom, 8)
    }

    /// Свёрнутый островок: иконка, режим и запрос, круглая кнопка «Найти».
    private var collapsedIslandContent: some View {
        HStack(spacing: 10) {
            ZStack {
                Circle()
                    .fill(colors.primary.opacity(0.12))
                    .frame(width: 44, height: 44)
                Image(systemName: "magnifyingglass")
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundStyle(colors.primary)
            }
            .accessibilityHidden(true)

            Button {
                expandIsland()
            } label: {
                VStack(alignment: .leading, spacing: 1) {
                    Text(mode.title)
                        .font(.system(size: 11, weight: .medium))
                        .foregroundStyle(colors.onSurfaceVariant)
                    Text(query.isEmpty ? mode.placeholder : query)
                        .font(AppTypography.bodyLarge)
                        .foregroundStyle(query.isEmpty ? colors.onSurfaceVariant : colors.onBackground)
                        .lineLimit(1)
                        .truncationMode(.tail)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Поиск")
            .accessibilityValue(query.isEmpty ? mode.placeholder : query)
            .accessibilityHint("Развернуть форму поиска")

            Button {
                performSearch()
            } label: {
                ZStack {
                    Circle()
                        .fill(colors.primary)
                        .frame(width: 44, height: 44)
                    Image(systemName: "magnifyingglass")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundStyle(colors.onPrimary)
                }
                .contentShape(Circle())
            }
            .buttonStyle(PressableButtonStyle())
            .accessibilityLabel("Найти")
        }
    }

    /// Развёрнутый островок: переключатель режима, поле с валидацией и кнопка «Найти».
    private var expandedIslandContent: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 8) {
                modePicker
                    .frame(maxWidth: .infinity)

                Button {
                    collapseIsland()
                } label: {
                    Image(systemName: "chevron.down")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(colors.onSurfaceVariant)
                        .frame(width: 44, height: 44)
                        .background(
                            RoundedRectangle(cornerRadius: 12, style: .continuous)
                                .fill(colors.surfaceContainer)
                        )
                        .contentShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                }
                .buttonStyle(PressableButtonStyle())
                .accessibilityLabel("Свернуть поиск")
            }
            searchFieldWithValidation
            findButton
        }
    }

    /// Разворачивает островок и ставит фокус в поле поиска.
    private func expandIsland() {
        guard !isIslandExpanded else {
            isSearchFieldFocused = true
            return
        }
        withAnimation(.spring(response: 0.34, dampingFraction: 0.86)) {
            isIslandExpanded = true
        }
        // Поле появляется в иерархии только после разворачивания — фокус ставим следующим тиком.
        DispatchQueue.main.async {
            isSearchFieldFocused = true
        }
    }

    /// Сворачивает островок обратно в компактную капсулу и прячет клавиатуру.
    private func collapseIsland(clearValidation: Bool = true) {
        isSearchFieldFocused = false
        if clearValidation {
            validationMessage = nil
        }
        guard isIslandExpanded else { return }
        withAnimation(.spring(response: 0.34, dampingFraction: 0.86)) {
            isIslandExpanded = false
        }
    }

    // MARK: Форма поиска

    /// Сегментированный переключатель в стиле Material 3.
    private var modePicker: some View {
        HStack(spacing: 4) {
            ForEach(SearchMode.allCases) { item in
                Button {
                    selectMode(item)
                } label: {
                    Text(item.title)
                        .font(AppTypography.labelLarge)
                        .foregroundStyle(mode == item ? colors.onPrimary : colors.onSurfaceVariant)
                        .frame(maxWidth: .infinity, minHeight: 44)
                        .background {
                            if mode == item {
                                RoundedRectangle(cornerRadius: 12, style: .continuous)
                                    .fill(colors.primary)
                            }
                        }
                        .contentShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(mode == item ? [.isSelected] : [])
            }
        }
        .padding(4)
        .background(
            RoundedRectangle(cornerRadius: AppMetrics.fieldCornerRadius, style: .continuous)
                .fill(colors.surfaceContainer)
        )
        .animation(.easeInOut(duration: 0.2), value: mode)
    }

    private var searchFieldWithValidation: some View {
        VStack(alignment: .leading, spacing: 6) {
            searchField

            if let validationMessage {
                Label(validationMessage, systemImage: "exclamationmark.circle.fill")
                    .font(AppTypography.bodyMedium)
                    .foregroundStyle(colors.error)
                    .padding(.horizontal, 4)
                    .transition(.opacity.combined(with: .move(edge: .top)))
            }
        }
        .animation(.easeInOut(duration: 0.18), value: validationMessage)
    }

    private var searchField: some View {
        HStack(spacing: 12) {
            Image(systemName: "magnifyingglass")
                .font(.system(size: 20, weight: .medium))
                .foregroundStyle(isSearchFieldFocused ? colors.primary : colors.onSurfaceVariant)
                .accessibilityHidden(true)

            TextField(
                mode.placeholder,
                text: queryBinding,
                prompt: Text(mode.placeholder).foregroundStyle(colors.onSurfaceVariant)
            )
            .font(AppTypography.bodyLarge)
            .foregroundStyle(colors.onBackground)
            .tint(colors.primary)
            .textInputAutocapitalization(.characters)
            .autocorrectionDisabled(true)
            .submitLabel(.search)
            .focused($isSearchFieldFocused)
            .onSubmit { performSearch() }
            .accessibilityLabel(mode.placeholder)

            if !query.isEmpty {
                Button {
                    clearQuery()
                } label: {
                    Image(systemName: "xmark.circle.fill")
                        .font(.system(size: 18, weight: .medium))
                        .foregroundStyle(colors.onSurfaceVariant)
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Очистить поле")
                .transition(.opacity)
            }
        }
        .padding(.leading, 16)
        .padding(.trailing, query.isEmpty ? 16 : 4)
        .frame(minHeight: AppMetrics.fieldMinHeight)
        .background(
            RoundedRectangle(cornerRadius: AppMetrics.fieldCornerRadius, style: .continuous)
                .fill(colors.surfaceContainer)
        )
        .overlay(
            RoundedRectangle(cornerRadius: AppMetrics.fieldCornerRadius, style: .continuous)
                .strokeBorder(fieldBorderColor, lineWidth: isSearchFieldFocused ? 2 : 1.5)
        )
        .animation(.easeInOut(duration: 0.15), value: isSearchFieldFocused)
        .animation(.easeInOut(duration: 0.15), value: validationMessage)
    }

    private var fieldBorderColor: Color {
        if validationMessage != nil { return colors.error }
        if isSearchFieldFocused { return colors.primary }
        return .clear
    }

    /// Привязка текста поиска: ручной ввод сразу сбрасывает прошлые результаты,
    /// а программная подстановка недавнего запроса — нет.
    private var queryBinding: Binding<String> {
        Binding(
            get: { query },
            set: { newValue in
                query = newValue
                resetSearchState()
            }
        )
    }

    private var findButton: some View {
        Button {
            performSearch()
        } label: {
            Text("Найти")
                .font(AppTypography.labelLarge)
                .foregroundStyle(colors.onPrimary)
                .frame(maxWidth: .infinity, minHeight: AppMetrics.buttonHeight, maxHeight: AppMetrics.buttonHeight)
                .background(
                    RoundedRectangle(cornerRadius: AppMetrics.buttonCornerRadius, style: .continuous)
                        .fill(colors.primary)
                )
                .contentShape(RoundedRectangle(cornerRadius: AppMetrics.buttonCornerRadius, style: .continuous))
        }
        .buttonStyle(PressableButtonStyle())
    }

    // MARK: Область результатов

    @ViewBuilder
    private var resultsArea: some View {
        if let loadError = store.loadError {
            loadErrorState(message: loadError)
        } else if !didSearch {
            recentOrWelcomeState
        } else if results.isEmpty {
            notFoundState
        } else {
            resultsList
        }
    }

    /// Под полем поиска: недавние запросы и недавние автобусы, либо приветственный экран.
    @ViewBuilder
    private var recentOrWelcomeState: some View {
        let recentBuses = prefs.recentBusIds.compactMap { id in
            store.buses.first { $0.id == id }
        }

        if prefs.recentQueries.isEmpty && recentBuses.isEmpty {
            initialState
        } else {
            VStack(alignment: .leading, spacing: AppMetrics.sectionSpacing) {
                if !prefs.recentQueries.isEmpty {
                    recentQueriesSection
                }
                if !recentBuses.isEmpty {
                    recentBusesSection(buses: recentBuses)
                }
            }
        }
    }

    /// Недавние запросы: чипсы, нажатие повторяет поиск в нужном режиме.
    private var recentQueriesSection: some View {
        VStack(alignment: .leading, spacing: AppMetrics.itemSpacing) {
            HStack(alignment: .center, spacing: 8) {
                Text("Недавние запросы")
                    .font(AppTypography.titleMedium)
                    .foregroundStyle(colors.onBackground)

                Spacer(minLength: 8)

                clearHistoryButton(title: "Очистить", label: "Очистить историю поиска") {
                    prefs.clearRecentQueries()
                }
            }

            LazyVGrid(
                columns: [GridItem(.adaptive(minimum: 120), spacing: 8, alignment: .leading)],
                alignment: .leading,
                spacing: 8
            ) {
                ForEach(prefs.recentQueries) { item in
                    Button {
                        applyRecent(item)
                    } label: {
                        HStack(spacing: 6) {
                            Image(systemName: item.mode == .number ? "number" : "textformat")
                                .font(.system(size: 12, weight: .semibold))
                            Text(item.query)
                                .font(AppTypography.labelLarge)
                                .lineLimit(1)
                                .minimumScaleFactor(0.8)
                        }
                        .foregroundStyle(colors.primary)
                        .padding(.horizontal, 12)
                        .frame(maxWidth: .infinity, minHeight: 40)
                        .background(
                            Capsule(style: .continuous)
                                .fill(colors.primary.opacity(0.10))
                        )
                        .contentShape(Capsule(style: .continuous))
                    }
                    .buttonStyle(PressableButtonStyle())
                    .accessibilityLabel("\(item.mode.title): \(item.query)")
                    .accessibilityHint("Повторить поиск")
                }
            }
        }
    }

    /// Недавние автобусы: карточки, нажатие сразу открывает схему мест.
    private func recentBusesSection(buses: [Bus]) -> some View {
        VStack(alignment: .leading, spacing: AppMetrics.itemSpacing) {
            HStack(alignment: .center, spacing: 8) {
                Text("Недавние автобусы")
                    .font(AppTypography.titleMedium)
                    .foregroundStyle(colors.onBackground)

                Spacer(minLength: 8)

                clearHistoryButton(title: "Очистить", label: "Очистить недавние автобусы") {
                    prefs.clearRecentBuses()
                }
            }

            LazyVStack(spacing: AppMetrics.itemSpacing) {
                ForEach(buses) { bus in
                    Button {
                        open(bus)
                    } label: {
                        BusResultCard(bus: bus)
                    }
                    .buttonStyle(PressableButtonStyle())
                    .accessibilityLabel(bus.title)
                    .accessibilityHint("Открыть схему мест")
                }
            }
        }
    }

    private func clearHistoryButton(
        title: String,
        label: String,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            Text(title)
                .font(AppTypography.labelLarge)
                .foregroundStyle(colors.primary)
                .padding(.horizontal, 8)
                .frame(minHeight: 36)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }

    private var initialState: some View {
        VStack(spacing: 12) {
            ZStack {
                Circle()
                    .fill(colors.surfaceContainer)
                    .frame(width: 96, height: 96)
                Image(systemName: "bus")
                    .font(.system(size: 38, weight: .regular))
                    .foregroundStyle(colors.primary)
            }
            .accessibilityHidden(true)

            Text("Схемы мест под рукой")
                .font(AppTypography.titleMedium)
                .foregroundStyle(colors.onBackground)

            Text("Введите госномер или марку автобуса — справочник работает без интернета.")
                .font(AppTypography.bodyMedium)
                .foregroundStyle(colors.onSurfaceVariant)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)

            Text(mode.example)
                .font(AppTypography.labelLarge)
                .foregroundStyle(colors.primary)
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(
                    Capsule(style: .continuous)
                        .fill(colors.primary.opacity(0.10))
                )
                .padding(.top, 4)
        }
        .frame(maxWidth: .infinity, minHeight: 280)
        .padding(.horizontal, 16)
    }

    private var notFoundState: some View {
        VStack(spacing: 12) {
            ZStack {
                Circle()
                    .fill(colors.surfaceContainer)
                    .frame(width: 96, height: 96)
                Image(systemName: "bus")
                    .font(.system(size: 36, weight: .regular))
                    .foregroundStyle(colors.onSurfaceVariant)
            }
            .accessibilityHidden(true)

            Text("Автобус не найден")
                .font(AppTypography.titleLarge)
                .foregroundStyle(colors.onBackground)

            Text("Проверьте номер или марку и попробуйте ещё раз.")
                .font(AppTypography.bodyMedium)
                .foregroundStyle(colors.onSurfaceVariant)
                .multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity, minHeight: 300)
        .padding(.horizontal, 16)
    }

    private func loadErrorState(message: String) -> some View {
        VStack(spacing: 12) {
            ZStack {
                Circle()
                    .fill(colors.surfaceContainer)
                    .frame(width: 96, height: 96)
                Image(systemName: "exclamationmark.triangle")
                    .font(.system(size: 34, weight: .regular))
                    .foregroundStyle(colors.error)
            }
            .accessibilityHidden(true)

            Text("Не удалось загрузить справочник")
                .font(AppTypography.titleLarge)
                .foregroundStyle(colors.onBackground)
                .multilineTextAlignment(.center)

            Text(message)
                .font(AppTypography.bodyMedium)
                .foregroundStyle(colors.onSurfaceVariant)
                .multilineTextAlignment(.center)

            Button {
                store.load()
            } label: {
                Text("Повторить")
                    .font(AppTypography.labelLarge)
                    .foregroundStyle(colors.primary)
                    .padding(.horizontal, 24)
                    .frame(minHeight: 44)
                    .background(
                        RoundedRectangle(cornerRadius: AppMetrics.buttonCornerRadius, style: .continuous)
                            .fill(colors.primary.opacity(0.12))
                    )
            }
            .buttonStyle(PressableButtonStyle())
            .padding(.top, 4)
        }
        .frame(maxWidth: .infinity, minHeight: 300)
        .padding(.horizontal, 16)
    }

    private var resultsList: some View {
        VStack(alignment: .leading, spacing: AppMetrics.itemSpacing) {
            HStack(alignment: .center, spacing: 8) {
                Text("Результаты поиска")
                    .font(AppTypography.titleMedium)
                    .foregroundStyle(colors.onBackground)

                Spacer(minLength: 8)

                Text("\(results.count)")
                    .font(AppTypography.labelLarge)
                    .foregroundStyle(colors.primary)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(
                        Capsule(style: .continuous)
                            .fill(colors.primary.opacity(0.12))
                    )
                    .accessibilityLabel("Найдено: \(results.count)")
            }

            LazyVStack(spacing: AppMetrics.itemSpacing) {
                ForEach(results) { bus in
                    Button {
                        open(bus)
                    } label: {
                        BusResultCard(bus: bus)
                    }
                    .buttonStyle(PressableButtonStyle())
                    .accessibilityLabel(bus.title)
                    .accessibilityHint("Открыть схему мест")
                }
            }
        }
    }

    // MARK: Действия

    /// Выполняет поиск по выбранному режиму и открывает единственный результат.
    private func performSearch() {
        let trimmedQuery = query.trimmingCharacters(in: .whitespacesAndNewlines)

        guard !trimmedQuery.isEmpty else {
            results = []
            didSearch = false
            validationMessage = mode.emptyMessage
            expandIsland()
            return
        }

        validationMessage = nil

        let matches: [Bus]
        switch mode {
        case .number:
            matches = store.searchByNumber(trimmedQuery)
        case .marka:
            matches = store.searchByMarka(trimmedQuery)
        }

        results = matches
        didSearch = true
        collapseIsland(clearValidation: false)

        if !matches.isEmpty {
            prefs.addRecentQuery(mode: mode, query: trimmedQuery)
        }

        if matches.count == 1, let bus = matches.first {
            open(bus)
        }
    }

    private func open(_ bus: Bus) {
        collapseIsland()
        prefs.addRecentBus(id: bus.id)
        path.append(bus)
    }

    /// Подставляет недавний запрос, переключает режим и сразу выполняет поиск.
    private func applyRecent(_ item: RecentQuery) {
        collapseIsland(clearValidation: false)
        mode = item.mode
        query = item.query
        results = []
        didSearch = false
        validationMessage = nil
        performSearch()
    }

    private func selectMode(_ newMode: SearchMode) {
        guard newMode != mode else { return }
        mode = newMode
        query = ""
        results = []
        didSearch = false
        validationMessage = nil
    }

    private func clearQuery() {
        query = ""
        validationMessage = nil
        results = []
        didSearch = false
    }

    /// Сбрасывает прежние результаты при изменении текста запроса.
    private func resetSearchState() {
        validationMessage = nil
        if didSearch {
            didSearch = false
            results = []
        }
    }
}

// MARK: - Режим поиска

enum SearchMode: String, CaseIterable, Identifiable, Codable {
    case number
    case marka

    var id: String { rawValue }

    var title: String {
        switch self {
        case .number: return "По номеру"
        case .marka: return "По марке"
        }
    }

    var placeholder: String {
        switch self {
        case .number: return "Введите номер"
        case .marka: return "Введите марку"
        }
    }

    var emptyMessage: String {
        switch self {
        case .number: return "Введите номер автобуса"
        case .marka: return "Введите марку автобуса"
        }
    }

    var example: String {
        switch self {
        case .number: return "Например: А123ВС"
        case .marka: return "Например: YUTONG"
        }
    }
}

// MARK: - Карточка результата

/// Карточка автобуса в списке результатов поиска.
struct BusResultCard: View {
    let bus: Bus

    @Environment(\.appColors) private var colors

    var body: some View {
        HStack(spacing: 16) {
            ZStack {
                Circle()
                    .fill(colors.primary.opacity(0.12))
                    .frame(width: 48, height: 48)
                Image(systemName: "bus.fill")
                    .font(.system(size: 20, weight: .medium))
                    .foregroundStyle(colors.primary)
            }
            .accessibilityHidden(true)

            VStack(alignment: .leading, spacing: 4) {
                Text(bus.marka.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? bus.number : bus.marka)
                    .font(AppTypography.titleMedium)
                    .foregroundStyle(colors.onBackground)
                    .lineLimit(1)

                if !bus.marka.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                    && !bus.number.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                    Text(bus.number)
                        .font(AppTypography.bodyMedium)
                        .foregroundStyle(colors.onSurfaceVariant)
                        .lineLimit(1)
                }
            }

            Spacer(minLength: 8)

            Image(systemName: "chevron.right")
                .font(.system(size: 14, weight: .semibold))
                .foregroundStyle(colors.onSurfaceVariant)
                .accessibilityHidden(true)
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            RoundedRectangle(cornerRadius: AppMetrics.cardCornerRadius, style: .continuous)
                .fill(colors.surface)
        )
        .shadow(color: colors.cardShadow, radius: 8, x: 0, y: 2)
        .contentShape(RoundedRectangle(cornerRadius: AppMetrics.cardCornerRadius, style: .continuous))
    }
}

#if DEBUG
// MARK: - Сценарии для скриншотов

/// Начальное состояние экрана для автоматических скриншотов в симуляторе.
/// В обычном запуске не используется: переменная окружения не задана.
enum ScreenshotScenario: String {
    case search
    case results
    case notFound
    case seatMap
    case fullSeatMap
    case emptySeatMap
    case settings
    case addBus
    case seatEditor

    struct State {
        var mode: SearchMode = .number
        var query = ""
        var results: [Bus] = []
        var didSearch = false
        var validationMessage: String?
        var path: [Bus] = []
        var showsSettings = false
    }

    /// Сценарий из переменной окружения BUSSEATS_SCREENSHOT_CASE.
    static var current: ScreenshotScenario? {
        guard let rawValue = ProcessInfo.processInfo.environment["BUSSEATS_SCREENSHOT_CASE"] else {
            return nil
        }
        return ScreenshotScenario(rawValue: rawValue)
    }

    /// Готовит состояние поиска для выбранного сценария.
    func initialState(store: BusStore) -> State {
        var state = State()

        switch self {
        case .search:
            break
        case .results:
            state.query = "А"
            state.results = store.searchByNumber("А")
            state.didSearch = true
        case .notFound:
            state.query = "Х000ХХ"
            state.results = []
            state.didSearch = true
        case .seatMap:
            state.path = Self.bus(withNumber: "А123ВС", in: store).map { [$0] } ?? []
        case .fullSeatMap:
            state.path = Self.bus(withNumber: "Е789КХ", in: store).map { [$0] } ?? []
        case .emptySeatMap:
            state.path = Self.bus(withNumber: "В456ЕК", in: store).map { [$0] } ?? []
        case .settings:
            state.showsSettings = true
        case .addBus, .seatEditor:
            state.showsSettings = true
        }

        return state
    }

    /// Вложенный маршрут внутри настроек для сценариев скриншотов.
    func settingsPath(store: BusStore) -> [SettingsRoute] {
        switch self {
        case .addBus:
            return [.addBus]
        case .seatEditor:
            guard let bus = store.buses.first else { return [.addBus] }
            return [
                .editor(
                    SeatEditorRoute(
                        existingId: bus.id,
                        marka: bus.marka,
                        number: bus.number,
                        initialSeats: bus.seats,
                        isNew: false
                    )
                )
            ]
        default:
            return []
        }
    }

    private static func bus(withNumber number: String, in store: BusStore) -> Bus? {
        store.searchByNumber(number).first
    }
}
#endif
