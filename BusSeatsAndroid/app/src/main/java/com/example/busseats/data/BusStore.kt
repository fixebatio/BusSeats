package com.example.busseats.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.busseats.model.Bus
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.UUID

/// Хранилище справочника автобусов: встроенные автобусы из assets, пользовательские
/// автобусы и изменённые схемы мест. Всё хранится на телефоне и работает офлайн.
class BusStore(private val context: Context) {

    /// Итоговый справочник: встроенные автобусы (с учётом изменённых схем) и пользовательские.
    var buses by mutableStateOf<List<Bus>>(emptyList())
        private set

    var loadError by mutableStateOf<String?>(null)
        private set

    /// Встроенные автобусы из buses.json (без пользовательских изменений).
    private var builtInBuses: List<Bus> = emptyList()

    /// Автобусы, созданные пользователем в разделе «Добавить автобус».
    private var customBuses: List<Bus> = emptyList()

    /// Изменённые схемы мест встроенных автобусов: id автобуса → места.
    private var seatOverrides: Map<String, List<List<String>>> = emptyMap()

    private val userFile: File
        get() = File(context.filesDir, USER_FILE_NAME)

    init {
        loadUserData()
        load()
    }

    /// Загружает и разбирает встроенный buses.json из ресурсов приложения.
    fun load() {
        loadError = null

        val json = try {
            context.assets.open(FILE_NAME).bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: IOException) {
            builtInBuses = emptyList()
            loadError = "Файл buses.json не найден в ресурсах приложения."
            rebuild()
            return
        }

        try {
            builtInBuses = parseBuses(json)
        } catch (e: Exception) {
            builtInBuses = emptyList()
            loadError = "Не удалось прочитать справочник автобусов."
        }
        rebuild()
    }

    /// Поиск по государственному номеру без учёта регистра.
    fun searchByNumber(query: String): List<Bus> = search(query) { it.number }

    /// Поиск по марке автобуса без учёта регистра.
    fun searchByMarka(query: String): List<Bus> = search(query) { it.marka }

    /// true, если автобус встроенный (из buses.json), а не создан пользователем.
    fun isBuiltIn(id: String): Boolean = builtInBuses.any { it.id == id }

    /**
     * Ищет автобусы, которые уже есть в справочнике, по введённым марке и/или номеру.
     * Сравнение точное, без учёта регистра и пробелов по краям. Пустые поля не учитываются:
     * если введена только марка — ищем по марке, только номер — по номеру, оба — по обоим сразу.
     */
    fun findExistingBuses(marka: String, number: String): List<Bus> {
        val cleanMarka = normalize(marka)
        val cleanNumber = normalize(number)
        if (cleanMarka.isEmpty() && cleanNumber.isEmpty()) return emptyList()

        return buses.filter { bus ->
            (cleanMarka.isEmpty() || normalize(bus.marka) == cleanMarka) &&
                (cleanNumber.isEmpty() || normalize(bus.number) == cleanNumber)
        }
    }

    /**
     * Сохраняет автобус и его схему мест на телефоне.
     * [existingId] == null — создаётся новый пользовательский автобус с уникальным id.
     * [existingId] задан — обновляется схема встроенного автобуса (переопределение)
     * или пользовательского автобуса.
     */
    fun saveBus(
        existingId: String?,
        marka: String,
        number: String,
        seats: List<List<String>>,
    ): Bus {
        val cleanMarka = normalize(marka)
        val cleanNumber = normalize(number)
        val cleanSeats = sanitizeSeats(seats)
        var saved: Bus? = null

        if (existingId != null && builtInBuses.any { it.id == existingId }) {
            // Схема встроенного автобуса хранится поверх исходной и не меняет assets.
            seatOverrides = seatOverrides + (existingId to cleanSeats)
            saved = builtInBuses.first { it.id == existingId }.copy(seats = cleanSeats)
        } else if (existingId != null && customBuses.any { it.id == existingId }) {
            val updated = customBuses.first { it.id == existingId }.copy(seats = cleanSeats)
            customBuses = customBuses.map { if (it.id == existingId) updated else it }
            saved = updated
        }

        if (saved == null) {
            saved = Bus(
                id = generateCustomId(),
                marka = cleanMarka,
                number = cleanNumber,
                seats = cleanSeats,
            )
            customBuses = customBuses + saved
        }

        persistUserData()
        rebuild()
        return saved
    }

    /// Удаляет пользовательский автобус. Встроенные автобусы удалить нельзя.
    fun deleteCustomBus(id: String) {
        if (customBuses.none { it.id == id }) return
        customBuses = customBuses.filterNot { it.id == id }
        persistUserData()
        rebuild()
    }

    // MARK: Передача данных (экспорт и импорт)

    /// Свои данные для передачи: пользовательские автобусы, затем изменённые схемы встроенных.
    fun transferableBuses(): List<TransferBus> {
        val result = ArrayList<TransferBus>()
        customBuses.forEach { bus ->
            result.add(TransferBus(marka = bus.marka, number = bus.number, seats = bus.seats))
        }
        builtInBuses.forEach { bus ->
            val seats = seatOverrides[bus.id] ?: return@forEach
            result.add(TransferBus(marka = bus.marka, number = bus.number, seats = seats))
        }
        return result
    }

    /// Собирает JSON-файл для передачи; null — если передавать нечего.
    fun exportTransferData(): String? {
        val items = transferableBuses()
        if (items.isEmpty()) return null

        return try {
            val payload = JSONArray()
            items.forEach { bus ->
                payload.put(
                    JSONObject()
                        .put("marka", bus.marka)
                        .put("number", bus.number)
                        .put("seats", seatsToJson(bus.seats))
                )
            }
            JSONObject()
                .put("format", TRANSFER_FORMAT)
                .put("version", TRANSFER_VERSION)
                .put("buses", payload)
                .toString(2)
        } catch (e: Exception) {
            null
        }
    }

    /// Читает файл, сопоставляет автобусы со справочником и возвращает список для выбора.
    @Throws(TransferFormatException::class)
    fun analyzeTransfer(text: String): List<TransferCandidate> {
        val buses = parseTransferBuses(text)
        val result = ArrayList<TransferCandidate>(buses.size)
        val seen = HashSet<String>()

        for (bus in buses) {
            // Повтор одного и того же автобуса внутри файла показываем один раз.
            val key = bus.marka + "\u0000" + bus.number
            if (!seen.add(key)) continue

            val existing = findExistingBuses(bus.marka, bus.number).firstOrNull()
            val identical = existing != null && sanitizeSeats(existing.seats) == bus.seats
            result.add(
                TransferCandidate(
                    id = result.size,
                    bus = bus,
                    existing = existing,
                    identical = identical,
                )
            )
        }
        return result
    }

    /// Применяет выбранные автобусы: новые добавляет, совпавшие с уже имеющимися — заменяет схему.
    fun applyTransfer(busesToApply: List<TransferBus>): TransferSummary {
        var added = 0
        var replaced = 0
        var unchanged = 0

        for (item in busesToApply) {
            val cleanMarka = normalize(item.marka)
            val cleanNumber = normalize(item.number)
            if (cleanMarka.isEmpty() && cleanNumber.isEmpty()) continue
            val cleanSeats = sanitizeSeats(item.seats)

            val existing = findExistingBuses(cleanMarka, cleanNumber).firstOrNull()
            if (existing != null) {
                if (sanitizeSeats(existing.seats) == cleanSeats) {
                    unchanged++
                    continue
                }
                if (builtInBuses.any { it.id == existing.id }) {
                    seatOverrides = seatOverrides + (existing.id to cleanSeats)
                } else if (customBuses.any { it.id == existing.id }) {
                    customBuses = customBuses.map { bus ->
                        if (bus.id == existing.id) bus.copy(seats = cleanSeats) else bus
                    }
                }
                replaced++
            } else {
                customBuses = customBuses + Bus(
                    id = generateCustomId(),
                    marka = cleanMarka,
                    number = cleanNumber,
                    seats = cleanSeats,
                )
                added++
            }
        }

        if (added > 0 || replaced > 0) {
            persistUserData()
            rebuild()
        }
        return TransferSummary(added = added, replaced = replaced, unchanged = unchanged)
    }

    /// Разбирает файл передачи: поддерживает объект с полем buses и просто массив автобусов.
    @Throws(TransferFormatException::class)
    private fun parseTransferBuses(text: String): List<TransferBus> {
        val trimmed = text.removePrefix("\uFEFF").trim()
        if (trimmed.isEmpty()) throw TransferFormatException("В файле нет данных.")
        if (trimmed.length > MAX_TRANSFER_CHARS) {
            throw TransferFormatException("Файл слишком большой для импорта.")
        }

        val root: Any? = try {
            JSONTokener(trimmed).nextValue()
        } catch (e: Exception) {
            throw TransferFormatException("Это не файл BusSeats или он повреждён.")
        }
        val array = when (root) {
            is JSONObject -> root.optJSONArray(KEY_BUSES)
            is JSONArray -> root
            else -> null
        } ?: throw TransferFormatException("Это не файл BusSeats или он повреждён.")

        if (array.length() > MAX_TRANSFER_BUSES) {
            throw TransferFormatException("Файл слишком большой для импорта.")
        }

        val result = ArrayList<TransferBus>(array.length())
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val marka = normalize(item.opt("marka").transferText())
            val number = normalize(item.opt("number").transferText())
            if (marka.isEmpty() && number.isEmpty()) continue
            val seats = sanitizeSeats(parseTransferSeats(item.optJSONArray("seats")))
            result.add(TransferBus(marka = marka, number = number, seats = seats))
        }
        if (result.isEmpty()) throw TransferFormatException("В файле не найдено ни одного автобуса.")
        return result
    }

    /// Строковое значение поля из JSON: строки и числа принимаются, остальное — пустая строка.
    private fun Any?.transferText(): String = when (this) {
        null, JSONObject.NULL -> ""
        is String -> this
        is Number -> toString()
        else -> ""
    }

    /// Двумерный массив мест из JSON: лишние строки и клетки отбрасываются.
    private fun parseTransferSeats(array: JSONArray?): List<List<String>> {
        if (array == null) return emptyList()
        val rows = ArrayList<List<String>>(minOf(array.length(), MAX_TRANSFER_ROWS))
        for (rowIndex in 0 until minOf(array.length(), MAX_TRANSFER_ROWS)) {
            val rowArray = array.optJSONArray(rowIndex) ?: continue
            val row = ArrayList<String>(minOf(rowArray.length(), MAX_TRANSFER_COLUMNS))
            for (cellIndex in 0 until minOf(rowArray.length(), MAX_TRANSFER_COLUMNS)) {
                row.add(rowArray.opt(cellIndex).transferText())
            }
            rows.add(row)
        }
        return rows
    }

    private inline fun search(query: String, field: (Bus) -> String): List<Bus> {
        val normalized = normalize(query)
        if (normalized.isEmpty()) return emptyList()
        return buses.filter { normalize(field(it)).contains(normalized) }
    }

    /// Собирает итоговый список: встроенные автобусы с изменёнными схемами, затем пользовательские.
    private fun rebuild() {
        val merged = builtInBuses.map { bus ->
            seatOverrides[bus.id]?.let { seats -> bus.copy(seats = seats) } ?: bus
        }
        buses = merged + customBuses
    }

    /// Подбирает свободный идентификатор для нового пользовательского автобуса.
    private fun generateCustomId(): String {
        val existingIds = (builtInBuses + customBuses).mapTo(HashSet()) { it.id }
        var id: String
        do {
            id = "custom-" + UUID.randomUUID().toString()
        } while (id in existingIds)
        return id
    }

    /// Читает пользовательские автобусы и изменённые схемы из файла в filesDir.
    private fun loadUserData() {
        val file = userFile
        if (!file.exists()) return

        try {
            val root = JSONObject(file.readText(Charsets.UTF_8))

            val customArray = root.optJSONArray(KEY_CUSTOM)
            customBuses = if (customArray != null) parseBuses(customArray) else emptyList()

            val overridesObject = root.optJSONObject(KEY_OVERRIDES)
            val overrides = HashMap<String, List<List<String>>>()
            if (overridesObject != null) {
                val keys = overridesObject.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val seatsArray = overridesObject.optJSONArray(key) ?: continue
                    overrides[key] = parseSeats(seatsArray)
                }
            }
            seatOverrides = overrides
        } catch (e: Exception) {
            // Повреждённый файл не должен блокировать справочник: начинаем с чистых данных.
            customBuses = emptyList()
            seatOverrides = emptyMap()
        }
    }

    /// Сохраняет пользовательские данные в файл на телефоне.
    private fun persistUserData() {
        try {
            val root = JSONObject()

            val customArray = JSONArray()
            customBuses.forEach { bus -> customArray.put(busToJson(bus)) }
            root.put(KEY_CUSTOM, customArray)

            val overridesObject = JSONObject()
            seatOverrides.forEach { (id, seats) ->
                overridesObject.put(id, seatsToJson(seats))
            }
            root.put(KEY_OVERRIDES, overridesObject)

            userFile.writeText(root.toString(), Charsets.UTF_8)
        } catch (e: Exception) {
            // Если запись не удалась, изменения остаются в памяти до перезапуска.
        }
    }

    /// Разбирает JSON-массив автобусов: id, marka, number и двумерный массив seats.
    private fun parseBuses(json: String): List<Bus> = parseBuses(JSONArray(json))

    private fun parseBuses(array: JSONArray): List<Bus> {
        val result = ArrayList<Bus>(array.length())
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            result.add(
                Bus(
                    id = item.getString("id"),
                    marka = item.getString("marka"),
                    number = item.getString("number"),
                    seats = parseSeats(item.getJSONArray("seats")),
                )
            )
        }
        return result
    }

    private fun parseSeats(seatsArray: JSONArray): List<List<String>> {
        val seats = ArrayList<List<String>>(seatsArray.length())
        for (rowIndex in 0 until seatsArray.length()) {
            val rowArray = seatsArray.getJSONArray(rowIndex)
            val row = ArrayList<String>(rowArray.length())
            for (cellIndex in 0 until rowArray.length()) {
                row.add(rowArray.getString(cellIndex))
            }
            seats.add(row)
        }
        return seats
    }

    private fun busToJson(bus: Bus): JSONObject = JSONObject()
        .put("id", bus.id)
        .put("marka", bus.marka)
        .put("number", bus.number)
        .put("seats", seatsToJson(bus.seats))

    private fun seatsToJson(seats: List<List<String>>): JSONArray {
        val rows = JSONArray()
        seats.forEach { row ->
            val rowArray = JSONArray()
            row.forEach { cell -> rowArray.put(cell) }
            rows.put(rowArray)
        }
        return rows
    }

    /// Приводит схему к единому виду: пустая клетка хранится как пробел " ".
    private fun sanitizeSeats(seats: List<List<String>>): List<List<String>> =
        seats.map { row -> row.map { cell -> cell.trim().ifEmpty { EMPTY_SEAT } } }

    private companion object {
        const val FILE_NAME = "buses.json"
        const val USER_FILE_NAME = "busseats_user.json"
        const val KEY_CUSTOM = "custom"
        const val KEY_OVERRIDES = "overrides"
        const val KEY_BUSES = "buses"
        const val EMPTY_SEAT = " "
        const val TRANSFER_FORMAT = "busseats-transfer"
        const val TRANSFER_VERSION = 1
        const val MAX_TRANSFER_CHARS = 2_000_000
        const val MAX_TRANSFER_BUSES = 1000
        const val MAX_TRANSFER_ROWS = 100
        const val MAX_TRANSFER_COLUMNS = 50

        /// Приводит строку к верхнему регистру и убирает пробелы по краям.
        fun normalize(value: String): String = value.trim().uppercase(Locale.ROOT)
    }
}
