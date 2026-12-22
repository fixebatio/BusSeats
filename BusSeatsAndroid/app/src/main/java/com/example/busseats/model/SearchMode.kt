package com.example.busseats.model

/// Режим поиска: по государственному номеру или по марке автобуса.
enum class SearchMode {
    Number,
    Marka;

    val title: String
        get() = when (this) {
            Number -> "По номеру"
            Marka -> "По марке"
        }

    val placeholder: String
        get() = when (this) {
            Number -> "Введите номер"
            Marka -> "Введите марку"
        }

    val emptyMessage: String
        get() = when (this) {
            Number -> "Введите номер автобуса"
            Marka -> "Введите марку автобуса"
        }

    val example: String
        get() = when (this) {
            Number -> "Например: А123ВС"
            Marka -> "Например: YUTONG"
        }
}
