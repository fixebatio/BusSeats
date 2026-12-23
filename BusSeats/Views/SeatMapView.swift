import Foundation
import SwiftUI

// MARK: - Экран схемы мест

struct SeatMapView: View {
    let bus: Bus

    @Environment(\.appColors) private var colors
    @State private var feedbackTrigger = 0
    /// Номер места, для которого открыто крупное всплывающее окно.
    @State private var selectedSeat: String?

    private var hasSeats: Bool {
        bus.seatCount > 0
    }

    /// Ширина сетки мест: количество мест в самом широком ряду.
    private var gridWidth: CGFloat {
        let columnCount = bus.seats.map { $0.count }.max() ?? 0
        return CGFloat(columnCount) * AppMetrics.seatSize
            + CGFloat(max(columnCount - 1, 0)) * AppMetrics.seatSpacing
    }

    var body: some View {
        ZStack {
            Group {
                if hasSeats {
                    populatedContent
                } else {
                    emptyContent
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(colors.background.ignoresSafeArea())

            if let seat = selectedSeat {
                Color.black.opacity(0.45)
                    .ignoresSafeArea()
                    .onTapGesture { selectedSeat = nil }
                    .transition(.opacity)
                    .accessibilityHidden(true)

                seatPopup(seat)
                    .transition(.scale(scale: 0.9).combined(with: .opacity))
                    .zIndex(1)
            }
        }
        .animation(.easeOut(duration: 0.18), value: selectedSeat)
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
                .padding(.horizontal, AppMetrics.screenPadding)

            legend
                .padding(.horizontal, AppMetrics.screenPadding)
                .padding(.bottom, 16)
        }
        .padding(.top, 8)
    }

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

    /// Большая карточка с прокручиваемой схемой: «перед автобуса», водитель и дверь,
    /// сетка мест. Если схема помещается — центрируется, иначе прокручивается.
    private var seatBoard: some View {
        GeometryReader { proxy in
            ScrollView([.horizontal, .vertical], showsIndicators: false) {
                VStack(spacing: 12) {
                    frontIndicator

                    HStack(spacing: 8) {
                        markerBadge(icon: "steeringwheel", title: "Водитель")
                        Spacer(minLength: 8)
                        markerBadge(icon: "door.left.hand.open", title: "Дверь")
                    }
                    .frame(width: max(gridWidth, max(proxy.size.width - 32, 0)))

                    VStack(spacing: AppMetrics.seatSpacing) {
                        ForEach(Array(bus.seats.enumerated()), id: \.offset) { _, row in
                            HStack(spacing: AppMetrics.seatSpacing) {
                                ForEach(Array(row.enumerated()), id: \.offset) { _, seat in
                                    seatCell(seat)
                                }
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
        .clipShape(RoundedRectangle(cornerRadius: AppMetrics.cardCornerRadius, style: .continuous))
        .background(
            RoundedRectangle(cornerRadius: AppMetrics.cardCornerRadius, style: .continuous)
                .fill(colors.surface)
        )
        .shadow(color: colors.cardShadow, radius: 8, x: 0, y: 2)
    }

    /// Стрелка «Перед автобуса» сверху схемы.
    private var frontIndicator: some View {
        HStack(spacing: 6) {
            Image(systemName: "arrow.up")
                .font(.system(size: 13, weight: .bold))
            Text("Перед автобуса")
                .font(AppTypography.labelLarge)
        }
        .foregroundStyle(colors.primary)
        .padding(.horizontal, 14)
        .padding(.vertical, 7)
        .background(
            Capsule(style: .continuous)
                .fill(colors.primary.opacity(0.12))
        )
        .accessibilityElement(children: .combine)
        .accessibilityLabel("Перед автобуса")
    }

    /// Обозначение водителя или двери на схеме.
    private func markerBadge(icon: String, title: String) -> some View {
        HStack(spacing: 6) {
            Image(systemName: icon)
                .font(.system(size: 13, weight: .semibold))
            Text(title)
                .font(AppTypography.labelLarge)
        }
        .foregroundStyle(colors.onSurfaceVariant)
        .padding(.horizontal, 12)
        .padding(.vertical, 7)
        .background(
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .fill(colors.surfaceContainer)
        )
        .accessibilityElement(children: .combine)
        .accessibilityLabel(title)
    }

    /// Легенда: залитая клетка — место, пунктирная — проход.
    private var legend: some View {
        HStack(spacing: 16) {
            legendItem(title: "Место") {
                RoundedRectangle(cornerRadius: 6, style: .continuous)
                    .fill(colors.surfaceContainer)
                    .frame(width: 20, height: 20)
            }
            legendItem(title: "Проход") {
                RoundedRectangle(cornerRadius: 6, style: .continuous)
                    .strokeBorder(
                        colors.onSurfaceVariant.opacity(0.45),
                        style: StrokeStyle(lineWidth: 1.5, dash: [3, 2])
                    )
                    .frame(width: 20, height: 20)
            }
            Spacer(minLength: 0)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Обозначения: залитая клетка — место, пунктирная клетка — проход")
    }

    private func legendItem<Symbol: View>(
        title: String,
        @ViewBuilder symbol: () -> Symbol
    ) -> some View {
        HStack(spacing: 8) {
            symbol()
            Text(title)
                .font(AppTypography.bodyMedium)
                .foregroundStyle(colors.onSurfaceVariant)
        }
    }

    /// Одно место 44×44 pt или прозрачная пустышка-разделитель.
    @ViewBuilder
    private func seatCell(_ seat: String) -> some View {
        let label = seat.trimmingCharacters(in: .whitespacesAndNewlines)

        if label.isEmpty {
            Button(action: {}) {
                Color.clear
                    .frame(width: AppMetrics.seatSize, height: AppMetrics.seatSize)
            }
            .buttonStyle(.plain)
            .allowsHitTesting(false)
            .accessibilityHidden(true)
        } else {
            Button {
                feedbackTrigger += 1
                selectedSeat = label
            } label: {
                Text(label)
                    .font(AppTypography.labelLarge)
                    .foregroundStyle(colors.onBackground)
                    .lineLimit(1)
                    .minimumScaleFactor(0.6)
                    .frame(width: AppMetrics.seatSize, height: AppMetrics.seatSize)
                    .background(
                        RoundedRectangle(cornerRadius: AppMetrics.seatCornerRadius, style: .continuous)
                            .fill(colors.surfaceContainer)
                    )
                    .contentShape(
                        RoundedRectangle(cornerRadius: AppMetrics.seatCornerRadius, style: .continuous)
                    )
            }
            .buttonStyle(SeatButtonStyle())
            .accessibilityLabel("Место \(label)")
            .accessibilityHint("Показать номер крупно")
        }
    }

    // MARK: Всплывающее окно места

    /// Крупное окно с номером места: открывается по нажатию на место на схеме.
    private func seatPopup(_ seat: String) -> some View {
        VStack(spacing: 12) {
            Text("Место")
                .font(AppTypography.bodyLarge)
                .foregroundStyle(colors.onSurfaceVariant)

            Text(seat)
                .font(.system(size: 56, weight: .semibold))
                .foregroundStyle(colors.onBackground)
                .lineLimit(1)
                .minimumScaleFactor(0.5)
                .padding(.horizontal, 8)

            Button {
                selectedSeat = nil
            } label: {
                Text("Закрыть")
                    .font(AppTypography.labelLarge)
                    .foregroundStyle(colors.onPrimary)
                    .frame(maxWidth: .infinity, minHeight: 48)
                    .background(
                        RoundedRectangle(cornerRadius: AppMetrics.buttonCornerRadius, style: .continuous)
                            .fill(colors.primary)
                    )
                    .contentShape(RoundedRectangle(cornerRadius: AppMetrics.buttonCornerRadius, style: .continuous))
            }
            .buttonStyle(PressableButtonStyle())
            .accessibilityLabel("Закрыть окно места")
        }
        .padding(24)
        .frame(maxWidth: 320)
        .background(
            RoundedRectangle(cornerRadius: 28, style: .continuous)
                .fill(colors.surface)
        )
        .shadow(color: colors.cardShadow, radius: 16, x: 0, y: 6)
        .padding(.horizontal, 24)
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
