package com.example.busseats

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.busseats.data.BusStore
import com.example.busseats.model.Bus
import com.example.busseats.ui.AddBusScreen
import com.example.busseats.ui.SearchScreen
import com.example.busseats.ui.SeatEditorScreen
import com.example.busseats.ui.SeatEditorTarget
import com.example.busseats.ui.SeatMapScreen
import com.example.busseats.ui.SettingsScreen

/**
 * Корневой composable: хранит состояние поиска и переключает экраны
 * «Поиск» → «Настройки» → «Добавить автобус» → «Схема мест» (редактор) → «Схема мест».
 *
 * [scenario] используется только для автоматических скриншотов в debug-сборке.
 */
@Composable
fun BusSeatsApp(
    store: BusStore,
    prefs: AppPreferences,
    modifier: Modifier = Modifier,
    scenario: ScreenshotScenario? = null,
) {
    val searchState = rememberSaveable(saver = SearchState.Saver) {
        scenario?.initialState(store) ?: SearchState()
    }

    // Экран схемы мест, открытый из результатов поиска.
    var selectedBusId by rememberSaveable { mutableStateOf(scenario?.initialBus(store)?.id) }

    // Экран настроек и вложенные в него экраны.
    var settingsOpen by rememberSaveable {
        mutableStateOf(
            scenario == ScreenshotScenario.Settings ||
                scenario == ScreenshotScenario.AddBus ||
                scenario == ScreenshotScenario.SeatEditor
        )
    }
    var addBusOpen by rememberSaveable { mutableStateOf(scenario == ScreenshotScenario.AddBus) }

    // Редактор схемы мест: null — не открыт. Не сохраняется между процессами:
    // при пересоздании экрана внутри редактора сетка сохраняется отдельно.
    var editorTarget by remember {
        mutableStateOf(
            if (scenario == ScreenshotScenario.SeatEditor) {
                store.buses.firstOrNull()?.toEditorTarget()
            } else {
                null
            }
        )
    }

    val selectedBus = selectedBusId?.let { id -> store.buses.firstOrNull { it.id == id } }
    val editing = editorTarget

    when {
        editing != null -> {
            // Системная кнопка «Назад» в редакторе возвращает в настройки.
            BackHandler { editorTarget = null }

            key(editing) {
                SeatEditorScreen(
                    target = editing,
                    onBack = { editorTarget = null },
                    onSave = { seats ->
                        store.saveBus(
                            existingId = editing.existingId,
                            marka = editing.marka,
                            number = editing.number,
                            seats = seats,
                        )
                        editorTarget = null
                    },
                    modifier = modifier,
                )
            }
        }

        addBusOpen -> {
            BackHandler { addBusOpen = false }

            AddBusScreen(
                store = store,
                onBack = { addBusOpen = false },
                onEditExisting = { bus ->
                    addBusOpen = false
                    editorTarget = bus.toEditorTarget()
                },
                onCreateNew = { marka, number ->
                    addBusOpen = false
                    editorTarget = SeatEditorTarget(
                        existingId = null,
                        marka = marka,
                        number = number,
                        initialSeats = emptyList(),
                        isNew = true,
                    )
                },
                modifier = modifier,
            )
        }

        settingsOpen -> {
            BackHandler { settingsOpen = false }

            SettingsScreen(
                store = store,
                prefs = prefs,
                onBack = { settingsOpen = false },
                onAddBus = { addBusOpen = true },
                onEditBus = { bus -> editorTarget = bus.toEditorTarget() },
                modifier = modifier,
            )
        }

        selectedBus != null -> {
            // Системная кнопка «Назад» на схеме мест возвращает к поиску.
            BackHandler { selectedBusId = null }

            SeatMapScreen(
                bus = selectedBus,
                onBack = { selectedBusId = null },
                modifier = modifier,
            )
        }

        else -> {
            SearchScreen(
                store = store,
                prefs = prefs,
                state = searchState,
                showOnboarding = scenario == null && !prefs.hasSeenOnboarding,
                onOpenBus = { bus ->
                    prefs.addRecentBus(bus.id)
                    selectedBusId = bus.id
                },
                onOpenSettings = { settingsOpen = true },
                modifier = modifier,
            )
        }
    }
}

/// Готовит данные для редактора схемы существующего автобуса.
private fun Bus.toEditorTarget(): SeatEditorTarget = SeatEditorTarget(
    existingId = id,
    marka = marka,
    number = number,
    initialSeats = seats,
    isNew = false,
)
