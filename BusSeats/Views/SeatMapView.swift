import Foundation
import SwiftUI

// MARK: - Экран схемы мест

/// Выбранное место на схеме: ряд, колонка и подпись.
private struct SeatSelection: Equatable {
    let row: Int
    let column: Int
    let label: String
}

struct SeatMapView: View {
    let bus: Bus

    @Environment(\.appColors) private var colors
    @State private var selection: SeatSelection?
    @State private var feedbackTrigger = 0

    private var hasSeats: Bool {
        bus.seatCount > 0
    }

    var body: some View {
        Group {
            if hasSeats {
                populatedContent
            } else {
                emptyContent
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(colors.background.ignoresSafeArea())
        .navigationTitle("Схема мест")
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(colors.background, for: .navigationBar)
        .toolbarBackground(.visible, for: .navigationBar)
        .sensoryFeedback(.impact(weight: .light), trigger: feedbackTrigger)
    }

    // MARK: Заполненная схема

    private var populatedContent: some View {
        VStack(alignment: .leading, spacing: 16) {
            busHeader
            seatBoard
        }
        .padding(.top, 8)
    }

    /// Компактная шапка: иконка автобуса, «марка, номер» и количество мест.
    private var busHeader: some View {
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
                Text(bus.title)
                    .font(AppTypography.titleLarge)
                    .foregroundStyle(colors.onBackground)
                    .lineLimit(2)
                    .minimumScaleFactor(0.8)

                Text("Мест: \(bus.seatCount)")
                    .font(AppTypography.bodyMedium)
                    .foregroundStyle(colors.onSurfaceVariant)
            }

            Spacer(minLength: 0)
        }
        .padding(.horizontal, AppMetrics.screenPadding)
    }

    /// Большая карточка с прокручиваемой сеткой мест и плашкой выбранного места внизу.
    private var seatBoard: some View {
        GeometryReader { proxy in
            ZStack(alignment: .bottom) {
                ScrollView([.horizontal, .vertical], showsIndicators: false) {
                    VStack(spacing: 12) {
                        ForEach(Array(bus.seats.enumerated()), id: \.offset) { rowIndex, row in
                            seatRow(row, rowIndex: rowIndex)
                        }
                    }
                    .padding(.horizontal, 20)
                    .padding(.top, 24)
                    // Запас снизу, чтобы плашка выбранного места не перекрывала последние ряды.
                    .padding(.bottom, 96)
                    .frame(
                        minWidth: proxy.size.width,
                        minHeight: proxy.size.height,
                        alignment: .center
                    )
                }
                .scrollBounceBehavior(.basedOnSize, axes: [.horizontal, .vertical])

                if let selection {
                    seatPlate(selection.label)
                        .padding(.horizontal, 16)
                        .padding(.bottom, 16)
                        .transition(.move(edge: .bottom).combined(with: .opacity))
                }
            }
            .animation(.spring(response: 0.34, dampingFraction: 0.84), value: selection)
            .background(colors.surface)
        }
        .clipShape(RoundedRectangle(cornerRadius: AppMetrics.cardCornerRadius, style: .continuous))
        .background(
            RoundedRectangle(cornerRadius: AppMetrics.cardCornerRadius, style: .continuous)
                .fill(colors.surface)
        )
        .shadow(color: colors.cardShadow, radius: 8, x: 0, y: 2)
        .padding(.horizontal, AppMetrics.screenPadding)
        .padding(.bottom, 16)
    }

    /// Ряд мест с приглушённым номером ряда слева.
    private func seatRow(_ row: [String], rowIndex: Int) -> some View {
        HStack(spacing: AppMetrics.seatSpacing) {
            Text("\(rowIndex + 1)")
                .font(.system(size: 11, weight: .medium))
                .monospacedDigit()
                .foregroundStyle(colors.onSurfaceVariant.opacity(0.75))
                .frame(width: 20, alignment: .trailing)
                .accessibilityHidden(true)

            ForEach(Array(row.enumerated()), id: \.offset) { columnIndex, seat in
                seatCell(seat, row: rowIndex, column: columnIndex)
            }
        }
    }

    /// Одно место 44×44 pt или прозрачная пустышка-разделитель.
    @ViewBuilder
    private func seatCell(_ seat: String, row: Int, column: Int) -> some View {
        let label = seat.trimmingCharacters(in: .whitespacesAndNewlines)

        if label.isEmpty {
            Color.clear
                .frame(width: AppMetrics.seatSize, height: AppMetrics.seatSize)
                .accessibilityHidden(true)
        } else {
            let isSelected = selection?.row == row && selection?.column == column
            let shape = RoundedRectangle(cornerRadius: AppMetrics.seatCornerRadius, style: .continuous)

            Button {
                selection = SeatSelection(row: row, column: column, label: label)
                feedbackTrigger += 1
            } label: {
                Text(label)
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(isSelected ? colors.onPrimary : colors.onBackground)
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                    .frame(width: AppMetrics.seatSize, height: AppMetrics.seatSize)
                    .background(
                        shape.fill(isSelected ? colors.primary : colors.primary.opacity(0.09))
                    )
                    .overlay(
                        shape.strokeBorder(
                            isSelected ? colors.primary : colors.primary.opacity(0.32),
                            lineWidth: 1
                        )
                    )
                    .contentShape(shape)
            }
            .buttonStyle(SeatButtonStyle())
            .animation(.easeInOut(duration: 0.16), value: isSelected)
            .accessibilityLabel("Место \(label)")
            .accessibilityAddTraits(isSelected ? [.isButton, .isSelected] : .isButton)
        }
    }

    /// Крупная плашка выбранного места внизу карточки.
    private func seatPlate(_ label: String) -> some View {
        Text("Место \(label)")
            .font(.system(size: 18, weight: .semibold))
            .foregroundStyle(colors.onPrimary)
            .lineLimit(1)
            .minimumScaleFactor(0.8)
            .padding(.horizontal, 24)
            .frame(minHeight: 52)
            .background(
                Capsule(style: .continuous)
                    .fill(colors.primary)
            )
            .shadow(
                color: Color.black.opacity(colors.scheme == .dark ? 0.4 : 0.18),
                radius: 10,
                x: 0,
                y: 4
            )
            .accessibilityLabel("Выбрано место \(label)")
    }

    // MARK: Пустая схема

    private var emptyContent: some View {
        VStack(spacing: 16) {
            ZStack {
                Circle()
                    .fill(colors.surfaceContainer)
                    .frame(width: 104, height: 104)
                Image(systemName: "bus")
                    .font(.system(size: 40, weight: .regular))
                    .foregroundStyle(colors.onSurfaceVariant)
            }
            .accessibilityHidden(true)

            VStack(spacing: 8) {
                Text(bus.title)
                    .font(AppTypography.titleLarge)
                    .foregroundStyle(colors.onBackground)
                    .multilineTextAlignment(.center)

                Text("Схема мест пока не заполнена")
                    .font(AppTypography.bodyLarge)
                    .foregroundStyle(colors.onSurfaceVariant)
                    .multilineTextAlignment(.center)
            }
        }
        .padding(.horizontal, 32)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .center)
    }
}
