package com.example.busseats

import com.example.busseats.data.BusStore
import com.example.busseats.model.Bus

/**
 * Сценарии запуска для автоматических скриншотов в эмуляторе Android.
 *
 * Доступны только в debug-сборке и только если Activity запущена с extras
 * `screenshot_case` (search, results, notFound, seatMap, fullSeatMap, emptySeatMap,
 * settings, addBus, seatEditor) и, при необходимости, `screenshot_dark` (true/false).
 * В обычном запуске приложения не используются.
 */
enum class ScreenshotScenario(val id: String) {
    Search("search"),
    Results("results"),
    NotFound("notFound"),
    SeatMap("seatMap"),
    FullSeatMap("fullSeatMap"),
    EmptySeatMap("emptySeatMap"),
    Settings("settings"),
    AddBus("addBus"),
    SeatEditor("seatEditor");

    /// Начальное состояние поиска для сценария.
    fun initialState(store: BusStore): SearchState = when (this) {
        Search, Settings, AddBus, SeatEditor -> SearchState()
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
        return when (this) {
            SeatMap -> busByNumber(store, "А123ВС")
            FullSeatMap -> busByNumber(store, "Е789КХ")
            EmptySeatMap -> busByNumber(store, "В456ЕК")
            SeatEditor -> store.buses.firstOrNull { it.id == "1" }
            Search, Results, NotFound, Settings, AddBus -> null
        }
    }

    private fun busByNumber(store: BusStore, number: String): Bus? =
        store.searchByNumber(number).firstOrNull()

    companion object {
        /// Находит сценарий по значению extra `screenshot_case`.
        fun fromId(value: String): ScreenshotScenario? = entries.firstOrNull { it.id == value }
    }
}
