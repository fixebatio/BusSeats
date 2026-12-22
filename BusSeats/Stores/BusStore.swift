import Foundation
import SwiftUI

/// Хранилище справочника автобусов: встроенные автобусы из бандла, пользовательские
/// автобусы и изменённые схемы мест. Всё хранится на телефоне и работает офлайн.
final class BusStore: ObservableObject {
    /// Итоговый справочник: встроенные автобусы (с учётом изменённых схем) и пользовательские.
    @Published private(set) var buses: [Bus] = []
    @Published private(set) var loadError: String?

    /// Встроенные автобусы из buses.json (без пользовательских изменений).
    private var builtInBuses: [Bus] = []
    /// Автобусы, созданные пользователем в разделе «Добавить автобус».
    private var customBuses: [Bus] = []
    /// Изменённые схемы мест встроенных автобусов: id автобуса → места.
    private var seatOverrides: [String: [[String]]] = [:]

    private let bundle: Bundle
    private let resourceName = "buses"
    private let resourceExtension = "json"

    init(bundle: Bundle = .main) {
        self.bundle = bundle
        loadUserData()
        load()
    }

    // MARK: Загрузка справочника

    /// Загружает и декодирует встроенный buses.json из ресурсов приложения.
    func load() {
        loadError = nil

        guard let url = resourceURL() else {
            builtInBuses = []
            loadError = "Файл buses.json не найден в бандле приложения."
            rebuild()
            return
        }

        do {
            let data = try Data(contentsOf: url)
            builtInBuses = try JSONDecoder().decode([Bus].self, from: data)
        } catch {
            builtInBuses = []
            loadError = "Не удалось прочитать справочник автобусов."
        }
        rebuild()
    }

    // MARK: Поиск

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

    /// true, если автобус встроенный (из buses.json), а не создан пользователем.
    func isBuiltIn(_ id: String) -> Bool {
        builtInBuses.contains { $0.id == id }
    }

    /// Ищет автобусы, которые уже есть в справочнике, по введённым марке и/или номеру.
    /// Сравнение точное, без учёта регистра и пробелов по краям. Пустые поля не учитываются:
    /// если введена только марка — ищем по марке, только номер — по номеру, оба — по обоим сразу.
    func findExistingBuses(marka: String, number: String) -> [Bus] {
        let cleanMarka = Self.normalize(marka)
        let cleanNumber = Self.normalize(number)
        guard !(cleanMarka.isEmpty && cleanNumber.isEmpty) else { return [] }

        return buses.filter { bus in
            (cleanMarka.isEmpty || Self.normalize(bus.marka) == cleanMarka) &&
                (cleanNumber.isEmpty || Self.normalize(bus.number) == cleanNumber)
        }
    }

    // MARK: Сохранение и удаление

    /// Сохраняет автобус и его схему мест на телефоне.
    /// - Parameter existingId: nil — создаётся новый пользовательский автобус с уникальным id;
    ///   задан — обновляется схема встроенного автобуса (переопределение) или пользовательского.
    @discardableResult
    func saveBus(existingId: String?, marka: String, number: String, seats: [[String]]) -> Bus {
        let cleanMarka = Self.normalize(marka)
        let cleanNumber = Self.normalize(number)
        let cleanSeats = Self.sanitizeSeats(seats)
        var saved: Bus?

        if let existingId {
            if let builtIn = builtInBuses.first(where: { $0.id == existingId }) {
                // Схема встроенного автобуса хранится поверх исходной и не меняет бандл.
                seatOverrides[existingId] = cleanSeats
                saved = Bus(id: builtIn.id, marka: builtIn.marka, number: builtIn.number, seats: cleanSeats)
            } else if let index = customBuses.firstIndex(where: { $0.id == existingId }) {
                let old = customBuses[index]
                let updated = Bus(id: old.id, marka: old.marka, number: old.number, seats: cleanSeats)
                customBuses[index] = updated
                saved = updated
            }
        }

        if saved == nil {
            let newBus = Bus(
                id: generateCustomId(),
                marka: cleanMarka,
                number: cleanNumber,
                seats: cleanSeats
            )
            customBuses.append(newBus)
            saved = newBus
        }

        persistUserData()
        rebuild()
        return saved ?? Bus(id: "", marka: cleanMarka, number: cleanNumber, seats: cleanSeats)
    }

    /// Удаляет пользовательский автобус. Встроенные автобусы удалить нельзя.
    func deleteCustomBus(id: String) {
        guard let index = customBuses.firstIndex(where: { $0.id == id }) else { return }
        customBuses.remove(at: index)
        persistUserData()
        rebuild()
    }

    // MARK: Внутреннее

    /// Собирает итоговый список: встроенные автобусы с изменёнными схемами, затем пользовательские.
    private func rebuild() {
        let merged = builtInBuses.map { bus -> Bus in
            guard let seats = seatOverrides[bus.id] else { return bus }
            return Bus(id: bus.id, marka: bus.marka, number: bus.number, seats: seats)
        }
        buses = merged + customBuses
    }

    /// Подбирает свободный идентификатор для нового пользовательского автобуса.
    private func generateCustomId() -> String {
        let existingIds = Set((builtInBuses + customBuses).map { $0.id })
        var id = "custom-\(UUID().uuidString)"
        while existingIds.contains(id) {
            id = "custom-\(UUID().uuidString)"
        }
        return id
    }

    /// Читает пользовательские автобусы и изменённые схемы из файла в Application Support.
    private func loadUserData() {
        guard let url = userFileURL(),
              let data = try? Data(contentsOf: url),
              let decoded = try? JSONDecoder().decode(UserData.self, from: data) else {
            return
        }
        customBuses = decoded.custom
        seatOverrides = decoded.overrides
    }

    /// Сохраняет пользовательские данные в файл на телефоне.
    private func persistUserData() {
        guard let url = userFileURL(),
              let data = try? JSONEncoder().encode(UserData(custom: customBuses, overrides: seatOverrides)) else {
            return
        }
        try? data.write(to: url, options: .atomic)
    }

    /// Файл пользовательских данных в Application Support/BusSeats/user_buses.json.
    private func userFileURL() -> URL? {
        guard let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first else {
            return nil
        }
        let directory = base.appendingPathComponent("BusSeats", isDirectory: true)
        try? FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        return directory.appendingPathComponent("user_buses.json")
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

    /// Приводит схему к единому виду: пустая клетка хранится как пробел " ".
    private static func sanitizeSeats(_ seats: [[String]]) -> [[String]] {
        seats.map { row in
            row.map { cell in
                let trimmed = cell.trimmingCharacters(in: .whitespacesAndNewlines)
                return trimmed.isEmpty ? " " : trimmed
            }
        }
    }

    /// Структура файла пользовательских данных.
    private struct UserData: Codable {
        var custom: [Bus]
        var overrides: [String: [[String]]]
    }
}
