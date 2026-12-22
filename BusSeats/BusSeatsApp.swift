import SwiftUI

@main
struct BusSeatsApp: App {
    @StateObject private var store = BusStore()

    var body: some Scene {
        WindowGroup {
            AppRootView(store: store)
        }
    }
}

/// Корневое представление: передаёт хранилище и актуальную палитру.
struct AppRootView: View {
    let store: BusStore

    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        SearchView(store: store)
            .environment(\.appColors, AppColors(scheme: colorScheme))
    }
}
