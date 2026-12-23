import Foundation
import SwiftUI

// MARK: - Редактор схемы мест

/// Редактор схемы мест: сетка с кнопками «+ ряд» / «− ряд» и «+ место» / «− место».
/// Нажатие на клетку открывает ввод номера/подписи места (можно ввести любое значение,
/// например 50), «Убрать место» делает клетку проходом, «Сохранить» записывает схему в BusStore.
struct SeatEditorView: View {
    let route: SeatEditorRoute
    let onSave: (_ seats: [[String]]) -> Void

    @Environment(\.appColors) private var colors
    @State private var grid: [[String?]]
    @State private var validationMessage: String?
    @State private var dialogCell: SeatEditorCell?
    @State private var seatDraft = ""
    @State private var feedbackTrigger = 0

    /// Максимальные размеры сетки мест в редакторе.
    private static let maxRows = 20
    private static let maxColumns = 10
    /// Размер новой сетки по умолчанию (4 ряда × 4 места).
    private static let defaultSize = 4
    /// Максимальная длина номера/подписи места.
    private static let maxSeatLabelLength = 6

    init(route: SeatEditorRoute, onSave: @escaping (_ seats: [[String]]) -> Void) {
        self.route = route
        self.onSave = onSave
        _grid = State(initialValue: Self.makeGrid(from: route.initialSeats))
    }

    private var rowCount: Int { grid.count }

    private var columnCount: Int { grid.first?.count ?? 0 }

    /// Количество отмеченных мест без пустых клеток.
    private var seatCount: Int {
        grid.reduce(0) { total, row in
            total + row.compactMap { $0 }.count
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            header
            sizeControls

            Text("Нажимайте на клетки, чтобы ввести или изменить номер места (например, 50 или M1). Пустые клетки — проходы. Следующим пустым клеткам предлагается число на 1 больше уже введённого.")
                .font(AppTypography.bodyMedium)
                .foregroundStyle(colors.onSurfaceVariant)
                .fixedSize(horizontal: false, vertical: true)

            board

            if let validationMessage {
                Label(validationMessage, systemImage: "exclamationmark.circle.fill")
                    .font(AppTypography.bodyMedium)
                    .foregroundStyle(colors.error)
                    .padding(.horizontal, 4)
            }

            saveButton
        }
        .padding(.horizontal, AppMetrics.screenPadding)
        .padding(.top, 8)
        .padding(.bottom, 16)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .background(colors.background.ignoresSafeArea())
        .navigationTitle("Схема мест")
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(colors.background, for: .navigationBar)
        .toolbarBackground(.visible, for: .navigationBar)
        .sensoryFeedback(.impact(weight: .light), trigger: feedbackTrigger)
        .alert("Номер места", isPresented: dialogBinding, presenting: dialogCell) { cell in
            TextField("Например: 50", text: $seatDraft)
                .textInputAutocapitalization(.characters)
                .autocorrectionDisabled()

            Button("Сохранить") {
                confirmDialog(for: cell)
            }

            if cell.isExistingSeat {
                Button("Убрать место", role: .destructive) {
                    setCell(row: cell.row, column: cell.column, value: nil)
                    dialogCell = nil
                }
            }

            Button("Отмена", role: .cancel) {
                dialogCell = nil
            }
        } message: { cell in
            Text(
                cell.isExistingSeat
                    ? "Измените номер или подпись места (например, 50 или M1) либо уберите место — клетка станет проходом."
                    : "Введите номер или подпись места — например, 50 или M1. Следующим пустым клеткам будет предлагаться число на 1 больше."
            )
        }
    }

    /// Привязка показа диалога ввода номера места.
    private var dialogBinding: Binding<Bool> {
        Binding(
            get: { dialogCell != nil },
            set: { isPresented in
                if !isPresented { dialogCell = nil }
            }
        )
    }

    // MARK: Заголовок

    private var header: some View {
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
                Text(route.title)
                    .font(AppTypography.titleLarge)
                    .foregroundStyle(colors.onBackground)
                    .lineLimit(2)
                    .minimumScaleFactor(0.8)

                Text((route.isNew ? "Новый автобус · " : "") + "Мест: \(seatCount)")
                    .font(AppTypography.bodyMedium)
                    .foregroundStyle(colors.onSurfaceVariant)
            }

            Spacer(minLength: 0)
        }
    }

    // MARK: Управление размером сетки

    private var sizeControls: some View {
        VStack(spacing: 8) {
            HStack(spacing: 8) {
                tonalButton("− ряд", enabled: rowCount > 1) {
                    grid.removeLast()
                    validationMessage = nil
                }
                tonalButton("+ ряд", enabled: rowCount < Self.maxRows) {
                    grid.append([String?](repeating: nil, count: columnCount))
                }
            }

            HStack(spacing: 8) {
                tonalButton("− место", enabled: columnCount > 1) {
                    grid = grid.map { row in Array(row.dropLast()) }
                    validationMessage = nil
                }
                tonalButton("+ место", enabled: columnCount < Self.maxColumns) {
                    grid = grid.map { row in
                        var extended = row
                        extended.append(nil)
                        return extended
                    }
                }
            }
        }
    }

    private func tonalButton(_ title: String, enabled: Bool = true, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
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
        .disabled(!enabled)
        .opacity(enabled ? 1 : 0.38)
    }

    // MARK: Сетка

    /// Карточка с прокручиваемой сеткой: помещается — центрируется, не помещается — прокручивается.
    private var board: some View {
        GeometryReader { proxy in
            ScrollView([.horizontal, .vertical], showsIndicators: false) {
                VStack(spacing: AppMetrics.seatSpacing) {
                    ForEach(Array(grid.enumerated()), id: \.offset) { rowIndex, row in
                        HStack(spacing: AppMetrics.seatSpacing) {
                            ForEach(Array(row.enumerated()), id: \.offset) { columnIndex, seat in
                                editorCell(seat: seat, row: rowIndex, column: columnIndex)
                            }
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 24)
                .frame(
                    minWidth: proxy.size.width,
                    minHeight: proxy.size.height,
                    alignment: .center
                )
            }
            .scrollBounceBehavior(.basedOnSize, axes: [.horizontal, .vertical])
            .background(colors.surface)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .clipShape(RoundedRectangle(cornerRadius: AppMetrics.cardCornerRadius, style: .continuous))
        .background(
            RoundedRectangle(cornerRadius: AppMetrics.cardCornerRadius, style: .continuous)
                .fill(colors.surface)
        )
        .shadow(color: colors.cardShadow, radius: 8, x: 0, y: 2)
    }

    /// Клетка 44×44 pt: место с номером или пустая клетка-проход с пунктирной рамкой.
    private func editorCell(seat: String?, row: Int, column: Int) -> some View {
        let filled = seat != nil

        return Button {
            openDialog(row: row, column: column)
        } label: {
            ZStack {
                if let seat {
                    RoundedRectangle(cornerRadius: AppMetrics.seatCornerRadius, style: .continuous)
                        .fill(colors.surfaceContainer)
                    Text(seat)
                        .font(AppTypography.labelLarge)
                        .foregroundStyle(colors.onBackground)
                        .lineLimit(1)
                        .minimumScaleFactor(0.6)
                } else {
                    RoundedRectangle(cornerRadius: AppMetrics.seatCornerRadius, style: .continuous)
                        .strokeBorder(
                            colors.onSurfaceVariant.opacity(0.4),
                            style: StrokeStyle(lineWidth: 1.5, dash: [4, 3])
                        )
                    Image(systemName: "plus")
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(colors.onSurfaceVariant.opacity(0.45))
                }
            }
            .frame(width: AppMetrics.seatSize, height: AppMetrics.seatSize)
            .contentShape(RoundedRectangle(cornerRadius: AppMetrics.seatCornerRadius, style: .continuous))
        }
        .buttonStyle(SeatButtonStyle())
        .accessibilityLabel(filled ? "Место \(seat ?? "")" : "Пустая клетка")
        .accessibilityHint(filled ? "Изменить номер места" : "Добавить место")
    }

    // MARK: Сохранение

    private var saveButton: some View {
        Button {
            if route.isNew && seatCount == 0 {
                validationMessage = "Отметьте хотя бы одно место на схеме."
            } else {
                onSave(grid.map { row in row.map { $0 ?? " " } })
            }
        } label: {
            Text("Сохранить")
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

    // MARK: Действия с клетками

    /// Открывает диалог ввода номера для клетки: для пустой предлагается следующий номер,
    /// для заполненной — её текущий номер для изменения.
    private func openDialog(row: Int, column: Int) {
        guard grid.indices.contains(row), grid[row].indices.contains(column) else { return }
        let current = grid[row][column]
        seatDraft = current ?? nextSeatLabel()
        dialogCell = SeatEditorCell(row: row, column: column, isExistingSeat: current != nil)
    }

    /// Сохраняет введённый в диалоге номер места (не длиннее 6 символов).
    private func confirmDialog(for cell: SeatEditorCell) {
        let value = String(
            seatDraft.trimmingCharacters(in: .whitespacesAndNewlines).prefix(Self.maxSeatLabelLength)
        )
        dialogCell = nil
        guard !value.isEmpty else { return }
        setCell(row: cell.row, column: cell.column, value: value)
    }

    /// Записывает в клетку новое значение: номер места или nil — проход.
    /// При изменении места даёт лёгкий виброотклик.
    private func setCell(row: Int, column: Int, value: String?) {
        guard grid.indices.contains(row), grid[row].indices.contains(column) else { return }
        guard grid[row][column] != value else {
            validationMessage = nil
            return
        }
        grid[row][column] = value
        validationMessage = nil
        feedbackTrigger += 1
    }

    /// Следующий свободный номер: максимальный числовой номер + 1
    /// (если числовых мест ещё нет — количество занятых мест + 1).
    private func nextSeatLabel() -> String {
        let numbers = grid.flatMap { $0 }.compactMap { $0 }.compactMap { Int($0) }
        if let maxNumber = numbers.max() {
            return String(maxNumber + 1)
        }
        return String(seatCount + 1)
    }

    /// Превращает схему из справочника в сетку редактора: пустая схема — новая сетка 4×4,
    /// пробелы и пустые строки становятся пустыми клетками, остальные подписи сохраняются.
    private static func makeGrid(from seats: [[String]]) -> [[String?]] {
        guard !seats.isEmpty else {
            return Array(
                repeating: [String?](repeating: nil, count: defaultSize),
                count: defaultSize
            )
        }

        let width = min(max(seats.map { $0.count }.max() ?? 1, 1), maxColumns)
        return seats.prefix(maxRows).map { row in
            (0..<width).map { column in
                guard column < row.count else { return nil }
                let trimmed = row[column].trimmingCharacters(in: .whitespacesAndNewlines)
                return trimmed.isEmpty ? nil : trimmed
            }
        }
    }
}

// MARK: - Клетка для диалога ввода

/// Клетка редактора, для которой открыт диалог ввода номера/подписи места.
private struct SeatEditorCell: Identifiable {
    let row: Int
    let column: Int
    let isExistingSeat: Bool
    let id = UUID()
}
