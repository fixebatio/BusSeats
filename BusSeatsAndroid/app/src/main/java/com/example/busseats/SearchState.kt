package com.example.busseats

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import com.example.busseats.data.BusStore
import com.example.busseats.model.Bus
import com.example.busseats.model.SearchMode

/// Состояние экрана поиска: режим, строка запроса, результаты и сообщение валидации.
@Stable
class SearchState(
    mode: SearchMode = SearchMode.Number,
    query: String = "",
    resultIds: List<String> = emptyList(),
    didSearch: Boolean = false,
    validationMessage: String? = null,
) {
    var mode by mutableStateOf(mode)
        private set
    var query by mutableStateOf(query)
        private set
    var resultIds by mutableStateOf(resultIds)
        private set
    var didSearch by mutableStateOf(didSearch)
        private set
    var validationMessage by mutableStateOf(validationMessage)
        private set

    /// Меняет текст запроса и сбрасывает результаты прошлого поиска.
    fun updateQuery(newQuery: String) {
        query = newQuery
        validationMessage = null
        if (didSearch) {
            didSearch = false
            resultIds = emptyList()
        }
    }

    /// Переключает режим поиска и очищает прошлый запрос.
    fun selectMode(newMode: SearchMode) {
        if (newMode == mode) return
        mode = newMode
        query = ""
        resultIds = emptyList()
        didSearch = false
        validationMessage = null
    }

    /// Подставляет недавний запрос: выбранный режим и текст, сбрасывая прошлые результаты.
    fun applyQuery(newMode: SearchMode, newQuery: String) {
        mode = newMode
        query = newQuery
        resultIds = emptyList()
        didSearch = false
        validationMessage = null
    }

    /// Сбрасывает сообщение валидации (например, при сворачивании формы поиска).
    fun clearValidation() {
        validationMessage = null
    }

    /// Очищает поле запроса и результаты поиска.
    fun clearQuery() {
        query = ""
        validationMessage = null
        resultIds = emptyList()
        didSearch = false
    }

    /**
     * Выполняет поиск по выбранному режиму.
     * При пустом запросе показывает сообщение валидации и возвращает null.
     * Если найден ровно один автобус, возвращает его, чтобы сразу открыть схему мест.
     */
    fun submit(store: BusStore): Bus? {
        val trimmedQuery = query.trim()

        if (trimmedQuery.isEmpty()) {
            resultIds = emptyList()
            didSearch = false
            validationMessage = mode.emptyMessage
            return null
        }

        validationMessage = null

        val matches = when (mode) {
            SearchMode.Number -> store.searchByNumber(trimmedQuery)
            SearchMode.Marka -> store.searchByMarka(trimmedQuery)
        }

        resultIds = matches.map { it.id }
        didSearch = true

        return matches.singleOrNull()
    }

    companion object {
        /// Сохраняет состояние поиска при повороте экрана и пересоздании Activity.
        val Saver: Saver<SearchState, Any> = listSaver(
            save = { state ->
                listOf(
                    state.mode.name,
                    state.query,
                    ArrayList(state.resultIds),
                    state.didSearch,
                    state.validationMessage,
                )
            },
            restore = { values ->
                @Suppress("UNCHECKED_CAST")
                SearchState(
                    mode = SearchMode.valueOf(values[0] as String),
                    query = values[1] as String,
                    resultIds = (values[2] as? List<String>) ?: emptyList(),
                    didSearch = values[3] as Boolean,
                    validationMessage = values[4] as String?,
                )
            },
        )
    }
}
