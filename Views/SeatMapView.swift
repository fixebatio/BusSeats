import Foundation
import SwiftUI

// MARK: - Экран схемы мест

struct SeatMapView: View {
    let bus: Bus

    @Environment(\.appColors) private var colors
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

    /// Большая карточка с прокручиваемой сеткой мест.
    private var seatBoard: some View {
        GeometryReader { proxy in
            ScrollView([.horizontal, .vertical], showsIndicators: false) {
                VStack(spacing: 12) {
                    ForEach(Array(bus.seats.enumerated()), id: \.offset) { _, row in
                        HStack(spacing: AppMetrics.seatSpacing) {
                            ForEach(Array(row.enumerated()), id: \.offset) { _, seat in
                                seatCell(seat)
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
        .padding(.horizontal, AppMetrics.screenPadding)
        .padding(.bottom, 16)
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
        }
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
