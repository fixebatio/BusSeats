package com.example.busseats

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.busseats.data.BusStore
import com.example.busseats.ui.SearchScreen
import com.example.busseats.ui.SeatMapScreen

/**
 * Корневой composable: хранит состояние поиска и переключает экраны
 * «Поиск» ↔ «Схема мест» (аналог NavigationStack из iOS-версии).
 *
 * [scenario] используется только для автоматических скриншотов в debug-сборке.
 */
@Composable
fun BusSeatsApp(
    store: BusStore,
    modifier: Modifier = Modifier,
    scenario: ScreenshotScenario? = null,
) {
    val searchState = rememberSaveable(saver = SearchState.Saver) {
        scenario?.initialState(store) ?: SearchState()
    }
    var selectedBusId by rememberSaveable { mutableStateOf(scenario?.initialBus(store)?.id) }

    val selectedBus = selectedBusId?.let { id -> store.buses.firstOrNull { it.id == id } }

    if (selectedBus != null) {
        // Системная кнопка «Назад» на схеме мест возвращает к поиску.
        BackHandler { selectedBusId = null }

        SeatMapScreen(
            bus = selectedBus,
            onBack = { selectedBusId = null },
            modifier = modifier,
        )
    } else {
        SearchScreen(
            store = store,
            state = searchState,
            onOpenBus = { bus -> selectedBusId = bus.id },
            modifier = modifier,
        )
    }
}
