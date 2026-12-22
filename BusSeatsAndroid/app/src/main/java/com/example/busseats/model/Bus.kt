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
    /// Заголовок для экрана схемы: «марка, номер» (или только заполненная часть).
    val title: String
        get() = listOf(marka.trim(), number.trim()).filter { it.isNotEmpty() }.joinToString(", ")

    /// Количество реальных мест без учёта пустышек-разделителей.
    val seatCount: Int
        get() = seats.sumOf { row -> row.count { it.isNotBlank() } }
}
