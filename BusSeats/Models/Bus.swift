import Foundation

/// Автобус из локального справочника.
struct Bus: Codable, Identifiable, Hashable {
    let id: String
    let marka: String
    let number: String
    /// Ряды мест: внешний массив — ряды, внутренний — места.
    /// Пустая строка или пробел " " обозначает визуальный разделитель.
    let seats: [[String]]

    /// Заголовок для экрана схемы: «марка, номер» (или только заполненная часть).
    var title: String {
        [marka.trimmingCharacters(in: .whitespacesAndNewlines), number.trimmingCharacters(in: .whitespacesAndNewlines)]
            .filter { !$0.isEmpty }
            .joined(separator: ", ")
    }

    /// Количество реальных мест без учёта пустышек-разделителей.
    var seatCount: Int {
        seats.reduce(0) { total, row in
            total + row.filter { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }.count
        }
    }
}
