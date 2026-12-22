package com.example.busseats.model

/**
 * Автобус из локального справочника.
 *
 * Ряды мест: внешний список — ряды, внутренний — места.
 * Пустая строка или пробел " " обозначает визуальный разделитель.
 */
data class Bus(
    val id: String,
    val marka: String,
    val number: String,
    val seats: List<List<String>>,
) {
    /// Заголовок для экрана схемы: «марка, номер».
    val title: String
        get() = "$marka, $number"

    /// Количество реальных мест без учёта пустышек-разделителей.
    val seatCount: Int
        get() = seats.sumOf { row -> row.count { it.isNotBlank() } }
}
