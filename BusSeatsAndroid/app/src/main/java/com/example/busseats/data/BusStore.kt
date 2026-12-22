package com.example.busseats.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.busseats.model.Bus
import org.json.JSONArray
import java.io.IOException
import java.util.Locale

/// Хранилище справочника автобусов: загрузка из assets и офлайн-поиск.
class BusStore(private val context: Context) {

    var buses by mutableStateOf<List<Bus>>(emptyList())
        private set

    var loadError by mutableStateOf<String?>(null)
        private set

    init {
        load()
    }

    /// Загружает и разбирает buses.json из ресурсов приложения.
    fun load() {
        loadError = null

        val json = try {
            context.assets.open(FILE_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: IOException) {
            buses = emptyList()
            loadError = "Файл buses.json не найден в ресурсах приложения."
            return
        }

        try {
            buses = parseBuses(json)
        } catch (e: Exception) {
            buses = emptyList()
            loadError = "Не удалось прочитать справочник автобусов."
        }
    }

    /// Поиск по государственному номеру без учёта регистра.
    fun searchByNumber(query: String): List<Bus> = search(query) { it.number }

    /// Поиск по марке автобуса без учёта регистра.
    fun searchByMarka(query: String): List<Bus> = search(query) { it.marka }

    private inline fun search(query: String, field: (Bus) -> String): List<Bus> {
        val normalized = normalize(query)
        if (normalized.isEmpty()) return emptyList()
        return buses.filter { normalize(field(it)).contains(normalized) }
    }

    /// Разбирает JSON-массив автобусов: id, marka, number и двумерный массив seats.
    private fun parseBuses(json: String): List<Bus> {
        val array = JSONArray(json)
        val result = ArrayList<Bus>(array.length())

        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            val seatsArray = item.getJSONArray("seats")
            val seats = ArrayList<List<String>>(seatsArray.length())

            for (rowIndex in 0 until seatsArray.length()) {
                val rowArray = seatsArray.getJSONArray(rowIndex)
                val row = ArrayList<String>(rowArray.length())
                for (cellIndex in 0 until rowArray.length()) {
                    row.add(rowArray.getString(cellIndex))
                }
                seats.add(row)
            }

            result.add(
                Bus(
                    id = item.getString("id"),
                    marka = item.getString("marka"),
                    number = item.getString("number"),
                    seats = seats,
                )
            )
        }

        return result
    }

    private companion object {
        const val FILE_NAME = "buses.json"

        /// Приводит строку к верхнему регистру и убирает пробелы по краям.
        fun normalize(value: String): String = value.trim().uppercase(Locale.ROOT)
    }
}
