package com.example.busseats

import com.example.busseats.data.BusStore
import com.example.busseats.model.Bus

/**
 * Сценарии запуска для автоматических скриншотов в эмуляторе Android.
 *
 * Доступны только в debug-сборке и только если Activity запущена с extras
 * `screenshot_case` (search, results, notFound, seatMap, fullSeatMap, emptySeatMap)
 * и, при необходимости, `screenshot_dark` (true/false).
 * В обычном запуске приложения не используются.
 */
enum class ScreenshotScenario(val id: String) {
    Search("search"),
    Results("results"),
    NotFound("notFound"),
    SeatMap("seatMap"),
    FullSeatMap("fullSeatMap"),
    EmptySeatMap("emptySeatMap");

    /// Начальное состояние поиска для сценария.
    fun initialState(store: BusStore): SearchState = when (this) {
        Search -> SearchState()
        Results -> {
            val matches = store.searchByNumber("А")
            SearchState(
                query = "А",
                resultIds = matches.map { it.id },
                didSearch = true,
            )
        }
        NotFound -> SearchState(query = "Х000ХХ", didSearch = true)
        SeatMap, FullSeatMap, EmptySeatMap -> SearchState()
    }

    /// Автобус, схему которого нужно открыть сразу (для сценариев экрана схемы).
    fun initialBus(store: BusStore): Bus? {
        val number = when (this) {
            SeatMap -> "А123ВС"
            FullSeatMap -> "Е789КХ"
            EmptySeatMap -> "В456ЕК"
            Search, Results, NotFound -> return null
        }
        return store.searchByNumber(number).firstOrNull()
    }

    companion object {
        /// Находит сценарий по значению extra `screenshot_case`.
        fun fromId(value: String): ScreenshotScenario? = entries.firstOrNull { it.id == value }
    }
}
