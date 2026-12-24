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

    // MARK: Передача данных (экспорт и импорт)

    /// Свои данные для передачи: пользовательские автобусы, затем изменённые схемы встроенных.
    func transferableBuses() -> [TransferBus] {
        var result = customBuses.map {
            TransferBus(marka: $0.marka, number: $0.number, seats: $0.seats)
        }
        for bus in builtInBuses {
            guard let seats = seatOverrides[bus.id] else { continue }
            result.append(TransferBus(marka: bus.marka, number: bus.number, seats: seats))
        }
        return result
    }

    /// Собирает JSON-файл для передачи; nil — если передавать нечего.
    func exportTransferData() -> Data? {
        let items = transferableBuses()
        guard !items.isEmpty else { return nil }

        let payload: [[String: Any]] = items.map { bus in
            [
                "marka": bus.marka,
                "number": bus.number,
                "seats": bus.seats
            ]
        }
        let root: [String: Any] = [
            "format": "busseats-transfer",
            "version": 1,
            "buses": payload
        ]
        return try? JSONSerialization.data(
            withJSONObject: root,
            options: [.prettyPrinted, .sortedKeys, .withoutEscapingSlashes]
        )
    }

    /// Читает файл, сопоставляет автобусы со справочником и возвращает список для выбора.
    func analyzeTransfer(_ data: Data) throws -> [TransferCandidate] {
        let buses = try Self.parseTransferBuses(data)
        var candidates: [TransferCandidate] = []
        var seenKeys = Set<String>()

        for bus in buses {
            // Повтор одного и того же автобуса внутри файла показываем один раз.
            let key = bus.marka + "\u{0}" + bus.number
            guard seenKeys.insert(key).inserted else { continue }

            let existing = findExistingBuses(marka: bus.marka, number: bus.number).first
            let identical = existing.map { Self.sanitizeSeats($0.seats) == bus.seats } ?? false
            candidates.append(
                TransferCandidate(
                    id: candidates.count,
                    bus: bus,
                    existing: existing,
                    isIdentical: identical
                )
            )
        }
        guard !candidates.isEmpty else { throw TransferError.empty }
        return candidates
    }

    /// Применяет выбранные автобусы: новые добавляет, совпавшие с уже имеющимися — заменяет схему.
    @discardableResult
    func applyTransfer(_ busesToApply: [TransferBus]) -> TransferSummary {
        var added = 0
        var replaced = 0
        var unchanged = 0

        for item in busesToApply {
            let cleanMarka = Self.normalize(item.marka)
            let cleanNumber = Self.normalize(item.number)
            guard !(cleanMarka.isEmpty && cleanNumber.isEmpty) else { continue }
            let cleanSeats = Self.sanitizeSeats(item.seats)

            if let existing = findExistingBuses(marka: cleanMarka, number: cleanNumber).first {
                if Self.sanitizeSeats(existing.seats) == cleanSeats {
                    unchanged += 1
                    continue
                }
                if let builtIn = builtInBuses.first(where: { $0.id == existing.id }) {
                    seatOverrides[builtIn.id] = cleanSeats
                } else if let index = customBuses.firstIndex(where: { $0.id == existing.id }) {
                    let old = customBuses[index]
                    customBuses[index] = Bus(id: old.id, marka: old.marka, number: old.number, seats: cleanSeats)
                }
                replaced += 1
            } else {
                customBuses.append(
                    Bus(
                        id: generateCustomId(),
                        marka: cleanMarka,
                        number: cleanNumber,
                        seats: cleanSeats
                    )
                )
                added += 1
            }
        }

        if added > 0 || replaced > 0 {
            persistUserData()
            rebuild()
        }
        return TransferSummary(added: added, replaced: replaced, unchanged: unchanged)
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

    /// Разбирает файл передачи: поддерживает объект с полем buses и просто массив автобусов.
    private static func parseTransferBuses(_ data: Data) throws -> [TransferBus] {
        guard data.count <= 2_000_000 else { throw TransferError.tooLarge }

        var payload = data
        if payload.prefix(3) == Data([0xEF, 0xBB, 0xBF]) {
            payload = Data(payload.dropFirst(3))
        }
        guard let root = try? JSONSerialization.jsonObject(with: payload, options: []) else {
            throw TransferError.unreadable
        }

        let rawBuses: [Any]
        if let object = root as? [String: Any] {
            guard let list = object["buses"] as? [Any] else { throw TransferError.unreadable }
            rawBuses = list
        } else if let list = root as? [Any] {
            rawBuses = list
        } else {
            throw TransferError.unreadable
        }

        guard rawBuses.count <= 1000 else { throw TransferError.tooLarge }
        var buses: [TransferBus] = []
        for raw in rawBuses {
            guard let dict = raw as? [String: Any] else { continue }
            let marka = normalize(textValue(dict["marka"]))
            let number = normalize(textValue(dict["number"]))
            guard !(marka.isEmpty && number.isEmpty) else { continue }
            let seats = sanitizeSeats(parseTransferSeats(dict["seats"]))
            buses.append(TransferBus(marka: marka, number: number, seats: seats))
        }
        guard !buses.isEmpty else { throw TransferError.empty }
        return buses
    }

    /// Строковое значение поля: строки и числа принимаются, остальное — пустая строка.
    private static func textValue(_ value: Any?) -> String {
        if let string = value as? String { return string }
        if let number = value as? NSNumber {
            if CFGetTypeID(number) == CFBooleanGetTypeID() { return "" }
            return number.stringValue
        }
        return ""
    }

    /// Двумерный массив мест из JSON: строки и числа превращаются в строки, лишнее отбрасывается.
    private static func parseTransferSeats(_ value: Any?) -> [[String]] {
        guard let rows = value as? [Any] else { return [] }
        return rows.prefix(100).compactMap { rowValue -> [String]? in
            guard let row = rowValue as? [Any] else { return nil }
            return row.prefix(50).map { cell in
                textValue(cell)
            }
        }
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

// MARK: - Передача данных между устройствами

/// Автобус из файла передачи. В отличие от `Bus`, у него нет id:
/// получатель сам решает, добавить автобус или заменить схему уже имеющегося.
struct TransferBus: Hashable {
    let marka: String
    let number: String
    let seats: [[String]]

    /// Заголовок: «марка, номер» или только заполненная часть.
    var title: String {
        [marka, number].filter { !$0.isEmpty }.joined(separator: ", ")
    }

    /// Количество реальных мест без учёта пустых клеток-разделителей.
    var seatCount: Int {
        seats.reduce(0) { total, row in
            total + row.filter { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }.count
        }
    }
}

/// Автобус из файла и его судьба в справочнике получателя.
struct TransferCandidate: Identifiable {
    let id: Int
    let bus: TransferBus
    /// Автобус, который уже есть в справочнике (с той же маркой и номером); nil — новый.
    let existing: Bus?
    /// true, если схема уже имеющегося автобуса совпадает с пришедшей.
    let isIdentical: Bool

    var isNew: Bool { existing == nil }
    var isConflict: Bool { existing != nil && !isIdentical }
}

/// Итог применения выбранных автобусов из файла.
struct TransferSummary {
    let added: Int
    let replaced: Int
    let unchanged: Int

    /// Текст для сообщения пользователю после импорта.
    var message: String {
        var lines: [String] = []
        if added > 0 { lines.append("Добавлено: \(added)") }
        if replaced > 0 { lines.append("Заменено схем: \(replaced)") }
        if unchanged > 0 { lines.append("Без изменений: \(unchanged)") }
        if lines.isEmpty { return "Ничего не изменилось." }
        return lines.joined(separator: "\n")
    }
}

/// Ошибка чтения файла с автобусами.
enum TransferError: LocalizedError {
    case unreadable
    case empty
    case tooLarge

    var errorDescription: String? {
        switch self {
        case .unreadable: return "Это не файл BusSeats или он повреждён."
        case .empty: return "В файле не найдено ни одного автобуса."
        case .tooLarge: return "Файл слишком большой для импорта."
        }
    }
}
