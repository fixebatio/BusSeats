import Foundation
import SwiftUI

/// Хранилище справочника автобусов: загрузка из бандла и офлайн-поиск.
final class BusStore: ObservableObject {
    @Published private(set) var buses: [Bus] = []
    @Published private(set) var loadError: String?

    private let bundle: Bundle
    private let resourceName = "buses"
    private let resourceExtension = "json"

    init(bundle: Bundle = .main) {
        self.bundle = bundle
        load()
    }

    /// Загружает и декодирует buses.json из ресурсов приложения.
    func load() {
        loadError = nil

        guard let url = resourceURL() else {
            buses = []
            loadError = "Файл buses.json не найден в бандле приложения."
            return
        }

        do {
            let data = try Data(contentsOf: url)
            buses = try JSONDecoder().decode([Bus].self, from: data)
        } catch {
            buses = []
            loadError = "Не удалось прочитать справочник автобусов."
        }
    }

    /// Поиск по государственному номеру без учёта регистра.
    func searchByNumber(_ query: String) -> [Bus] {
        let normalized = Self.normalize(query)
        guard !normalized.isEmpty else { return [] }
        return buses.filter { Self.normalize($0.number).contains(normalized) }
    }

    /// Поиск по марке автобуса без учёта регистра.
    func searchByMarka(_ query: String) -> [Bus] {
        let normalized = Self.normalize(query)
        guard !normalized.isEmpty else { return [] }
        return buses.filter { Self.normalize($0.marka).contains(normalized) }
    }

    /// Ищет файл в корне бандла, а затем в подпапке Resources.
    private func resourceURL() -> URL? {
        if let url = bundle.url(forResource: resourceName, withExtension: resourceExtension) {
            return url
        }
        return bundle.url(
            forResource: resourceName,
            withExtension: resourceExtension,
            subdirectory: "Resources"
        )
    }

    /// Приводит строку к верхнему регистру и убирает пробелы по краям.
    private static func normalize(_ value: String) -> String {
        value.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
    }
}
