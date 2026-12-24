package com.example.busseats.data

import com.example.busseats.model.Bus

/** Автобус из файла передачи. Без id: получатель сам решает, добавить его или заменить схему. */
data class TransferBus(
    val marka: String,
    val number: String,
    val seats: List<List<String>>,
) {
    /** Заголовок: «марка, номер» или только заполненная часть. */
    val title: String
        get() = listOf(marka, number).filter { it.isNotEmpty() }.joinToString(", ")

    /** Количество реальных мест без учёта пустых клеток-разделителей. */
    val seatCount: Int
        get() = seats.sumOf { row -> row.count { it.isNotBlank() } }
}

/** Автобус из файла и его судьба в справочнике получателя. */
data class TransferCandidate(
    val id: Int,
    val bus: TransferBus,
    /** Автобус, который уже есть в справочнике; null — новый. */
    val existing: Bus?,
    /** true, если схема уже имеющегося автобуса совпадает с пришедшей. */
    val identical: Boolean,
) {
    val isNew: Boolean get() = existing == null
    val isConflict: Boolean get() = existing != null && !identical
}

/** Итог применения выбранных автобусов из файла. */
data class TransferSummary(
    val added: Int,
    val replaced: Int,
    val unchanged: Int,
) {
    /** Текст для сообщения пользователю после импорта. */
    val message: String
        get() {
            val lines = ArrayList<String>(3)
            if (added > 0) lines.add("Добавлено: $added")
            if (replaced > 0) lines.add("Заменено схем: $replaced")
            if (unchanged > 0) lines.add("Без изменений: $unchanged")
            return if (lines.isEmpty()) "Ничего не изменилось." else lines.joinToString("\n")
        }
}

/** Ошибка чтения файла с автобусами; [message] показывается пользователю. */
class TransferFormatException(message: String) : Exception(message)
