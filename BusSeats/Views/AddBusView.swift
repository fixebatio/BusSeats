import Foundation
import SwiftUI

// MARK: - Экран «Добавить автобус»

/// Экран добавления автобуса: ввод марки и/или номера. Если такой автобус уже есть
/// в справочнике — открывается его схема для изменения, если нет — создаётся новый.
/// Если подходят несколько автобусов, показывается выбор.
struct AddBusView: View {
    @ObservedObject var store: BusStore
    let onEditExisting: (Bus) -> Void
    let onCreateNew: (_ marka: String, _ number: String) -> Void

    @Environment(\.appColors) private var colors

    @State private var marka = ""
    @State private var number = ""
    @State private var validationMessage: String?
    @State private var matches: [Bus] = []
    @FocusState private var focusedField: Field?

    private enum Field: Hashable {
        case marka
        case number
    }

    init(
        store: BusStore,
        onEditExisting: @escaping (Bus) -> Void,
        onCreateNew: @escaping (_ marka: String, _ number: String) -> Void
    ) {
        _store = ObservedObject(wrappedValue: store)
        self.onEditExisting = onEditExisting
        self.onCreateNew = onCreateNew
    }

    var body: some View {
        ScrollView {
            Group {
                if matches.isEmpty {
                    formContent
                } else {
                    matchesContent
                }
            }
            .padding(.horizontal, AppMetrics.screenPadding)
            .padding(.top, 8)
            .padding(.bottom, 32)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(colors.background.ignoresSafeArea())
        .navigationTitle(matches.isEmpty ? "Добавить автобус" : "Выберите автобус")
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(colors.background, for: .navigationBar)
        .toolbarBackground(.visible, for: .navigationBar)
    }

    // MARK: Форма

    private var formContent: some View {
        VStack(alignment: .leading, spacing: AppMetrics.sectionSpacing) {
            Text("Введите марку и/или номер. Если такой автобус уже есть в справочнике, откроется его схема для изменения. Если нет — вы создадите новый автобус.")
                .font(AppTypography.bodyMedium)
                .foregroundStyle(colors.onSurfaceVariant)
                .fixedSize(horizontal: false, vertical: true)

            VStack(alignment: .leading, spacing: AppMetrics.itemSpacing) {
                BusTextField(
                    label: "Марка",
                    placeholder: "Например: YUTONG",
                    text: $marka,
                    submitLabel: .next,
                    onSubmit: { focusedField = .number },
                    isFocused: focusedField == .marka
                )
                .focused($focusedField, equals: .marka)
                .onChange(of: marka) { _, _ in
                    validationMessage = nil
                }

                BusTextField(
                    label: "Номер",
                    placeholder: "Например: А123ВС",
                    text: $number,
                    submitLabel: .done,
                    onSubmit: { submit() },
                    isFocused: focusedField == .number
                )
                .focused($focusedField, equals: .number)
                .onChange(of: number) { _, _ in
                    validationMessage = nil
                }

                if let validationMessage {
                    Label(validationMessage, systemImage: "exclamationmark.circle.fill")
                        .font(AppTypography.bodyMedium)
                        .foregroundStyle(colors.error)
                        .padding(.horizontal, 4)
                }
            }

            Button(action: submit) {
                Text("Продолжить")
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
    }

    // MARK: Выбор из нескольких найденных

    private var matchesContent: some View {
        VStack(alignment: .leading, spacing: AppMetrics.itemSpacing) {
            Text("Найдено несколько автобусов")
                .font(AppTypography.titleLarge)
                .foregroundStyle(colors.onBackground)

            Text("Уточните запрос (например, добавьте номер) или выберите автобус из списка — откроется его схема мест.")
                .font(AppTypography.bodyMedium)
                .foregroundStyle(colors.onSurfaceVariant)
                .fixedSize(horizontal: false, vertical: true)

            ForEach(matches) { bus in
                Button {
                    focusedField = nil
                    onEditExisting(bus)
                } label: {
                    BusResultCard(bus: bus)
                }
                .buttonStyle(PressableButtonStyle())
                .accessibilityLabel(bus.title)
                .accessibilityHint("Открыть схему мест")
            }

            Button {
                matches = []
            } label: {
                Text("Изменить запрос")
                    .font(AppTypography.labelLarge)
                    .foregroundStyle(colors.primary)
                    .padding(.horizontal, 24)
                    .frame(maxWidth: .infinity, minHeight: 44)
                    .background(
                        RoundedRectangle(cornerRadius: AppMetrics.buttonCornerRadius, style: .continuous)
                            .fill(colors.primary.opacity(0.12))
                    )
                    .contentShape(RoundedRectangle(cornerRadius: AppMetrics.buttonCornerRadius, style: .continuous))
            }
            .buttonStyle(PressableButtonStyle())
            .padding(.top, 4)
        }
    }

    // MARK: Действия

    /// Проверяет ввод и либо открывает редактор, либо показывает список совпадений.
    private func submit() {
        let cleanMarka = marka.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        let cleanNumber = number.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()

        guard !(cleanMarka.isEmpty && cleanNumber.isEmpty) else {
            validationMessage = "Введите марку или номер автобуса."
            return
        }

        validationMessage = nil
        focusedField = nil

        let found = store.findExistingBuses(marka: cleanMarka, number: cleanNumber)
        switch found.count {
        case 0:
            onCreateNew(cleanMarka, cleanNumber)
        case 1:
            if let bus = found.first {
                onEditExisting(bus)
            }
        default:
            matches = found
        }
    }
}

// MARK: - Поле ввода формы

/// Поле ввода с подписью над ним, рамкой фокуса и курсором основного цвета.
struct BusTextField: View {
    let label: String
    let placeholder: String
    @Binding var text: String
    let submitLabel: SubmitLabel
    let onSubmit: () -> Void
    let isFocused: Bool

    @Environment(\.appColors) private var colors

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(label)
                .font(AppTypography.labelLarge)
                .foregroundStyle(colors.onSurfaceVariant)
                .padding(.horizontal, 4)

            TextField(
                placeholder,
                text: $text,
                prompt: Text(placeholder).foregroundStyle(colors.onSurfaceVariant)
            )
            .font(AppTypography.bodyLarge)
            .foregroundStyle(colors.onBackground)
            .tint(colors.primary)
            .textInputAutocapitalization(.characters)
            .autocorrectionDisabled(true)
            .submitLabel(submitLabel)
            .onSubmit { onSubmit() }
            .padding(.horizontal, 16)
            .frame(minHeight: AppMetrics.fieldMinHeight)
            .background(
                RoundedRectangle(cornerRadius: AppMetrics.fieldCornerRadius, style: .continuous)
                    .fill(colors.surfaceContainer)
            )
            .overlay(
                RoundedRectangle(cornerRadius: AppMetrics.fieldCornerRadius, style: .continuous)
                    .strokeBorder(isFocused ? colors.primary : Color.clear, lineWidth: isFocused ? 2 : 1.5)
            )
            .animation(.easeInOut(duration: 0.15), value: isFocused)
            .accessibilityLabel(label)
        }
    }
}
