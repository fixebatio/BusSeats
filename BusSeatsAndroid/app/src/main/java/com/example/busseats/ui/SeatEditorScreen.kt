package com.example.busseats.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.busseats.AppMetrics
import com.example.busseats.AppTypography
import com.example.busseats.BusIconBadge
import com.example.busseats.LocalAppColors
import com.example.busseats.PrimaryButton
import com.example.busseats.R
import com.example.busseats.TonalButton

/// Что редактируется на экране схемы: существующий автобус или только что создаваемый.
data class SeatEditorTarget(
    /// id существующего автобуса; null — создаётся новый автобус.
    val existingId: String?,
    val marka: String,
    val number: String,
    val initialSeats: List<List<String>>,
    val isNew: Boolean,
)

/// Максимальные размеры сетки мест в редакторе.
private const val MAX_ROWS = 20
private const val MAX_COLUMNS = 10

/// Размер новой сетки по умолчанию (4 ряда × 4 места).
private const val DEFAULT_ROWS = 4
private const val DEFAULT_COLUMNS = 4

/// Разделитель ячеек при сохранении сетки редактора в Bundle.
private const val GRID_SEPARATOR = "\u001F"

/// Максимальная длина номера/подписи места в редакторе.
private const val MAX_SEAT_LABEL_LENGTH = 6

// MARK: - Экран редактора схемы мест

/**
 * Редактор схемы мест: сетка с кнопками «+ ряд» / «− ряд» и «+ место» / «− место».
 * Нажатие на клетку открывает диалог ввода номера/подписи места (можно ввести любое
 * значение, например 50); «Убрать место» делает клетку проходом. «Сохранить» записывает
 * схему в [BusStore] на телефоне.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeatEditorScreen(
    target: SeatEditorTarget,
    onBack: () -> Unit,
    onSave: (seats: List<List<String>>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val view = LocalView.current

    var grid by rememberSaveable(stateSaver = GridSaver) {
        mutableStateOf(target.initialSeats.toEditorGrid())
    }
    var validationMessage by remember { mutableStateOf<String?>(null) }

    val rowCount = grid.size
    val columnCount = grid.firstOrNull()?.size ?: 0
    val seatCount = grid.sumOf { row -> row.count { it != null } }
    val title = listOf(target.marka.trim(), target.number.trim())
        .filter { it.isNotEmpty() }
        .joinToString(", ")

    // Клетка, для которой открыт диалог ввода номера места: (ряд, место).
    var dialogCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    /// Записывает в клетку новое значение (номер места или null — проход).
    /// При изменении места даёт лёгкий виброотклик.
    fun setCell(rowIndex: Int, columnIndex: Int, value: String?) {
        val previous = grid.getOrNull(rowIndex)?.getOrNull(columnIndex)
        if (previous == value) {
            validationMessage = null
            return
        }
        grid = grid.withCell(rowIndex, columnIndex, value)
        validationMessage = null
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        contentColor = colors.onBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Схема мест",
                        style = AppTypography.titleMedium,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = "Назад",
                            tint = colors.onBackground,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.background,
                    scrolledContainerColor = colors.background,
                    navigationIconContentColor = colors.onBackground,
                    titleContentColor = colors.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = AppMetrics.screenPadding)
                .padding(top = 8.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Заголовок: марка и номер, количество мест.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BusIconBadge(
                    background = colors.primary.copy(alpha = 0.12f),
                    tint = colors.primary,
                    shape = RoundedCornerShape(16.dp),
                    size = 48.dp,
                    iconSize = 22.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = AppTypography.titleLarge,
                        color = colors.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (target.isNew) "Новый автобус · Мест: $seatCount" else "Мест: $seatCount",
                        style = AppTypography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            }

            // Управление размером сетки: ряды и места (столбцы).
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TonalButton(
                        text = "− ряд",
                        onClick = {
                            grid = grid.dropLast(1)
                            validationMessage = null
                        },
                        enabled = rowCount > 1,
                        modifier = Modifier.weight(1f),
                    )
                    TonalButton(
                        text = "+ ряд",
                        onClick = {
                            val rows = ArrayList<List<String?>>(grid.size + 1)
                            rows.addAll(grid)
                            rows.add(List(columnCount) { null })
                            grid = rows
                        },
                        enabled = rowCount < MAX_ROWS,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TonalButton(
                        text = "− место",
                        onClick = {
                            grid = grid.map { row -> row.dropLast(1) }
                            validationMessage = null
                        },
                        enabled = columnCount > 1,
                        modifier = Modifier.weight(1f),
                    )
                    TonalButton(
                        text = "+ место",
                        onClick = {
                            val rows = ArrayList<List<String?>>(grid.size)
                            grid.forEach { row ->
                                val cells = ArrayList<String?>(row.size + 1)
                                cells.addAll(row)
                                cells.add(null)
                                rows.add(cells)
                            }
                            grid = rows
                        },
                        enabled = columnCount < MAX_COLUMNS,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Text(
                text = "Нажимайте на клетки, чтобы ввести или изменить номер места (например, 50 или M1). Пустые клетки — проходы. Следующим пустым клеткам предлагается число на 1 больше уже введённого.",
                style = AppTypography.bodyMedium,
                color = colors.onSurfaceVariant,
            )

            EditorBoard(
                grid = grid,
                onOpenCell = { row, column -> dialogCell = row to column },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )

            val message = validationMessage
            if (message != null) {
                ValidationErrorText(text = message)
            }

            PrimaryButton(
                text = "Сохранить",
                onClick = {
                    if (target.isNew && seatCount == 0) {
                        validationMessage = "Отметьте хотя бы одно место на схеме."
                    } else {
                        onSave(grid.map { row -> row.map { cell -> cell ?: " " } })
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    // Диалог ввода номера места для выбранной клетки.
    val cell = dialogCell
    if (cell != null) {
        val (rowIndex, columnIndex) = cell
        val current = grid.getOrNull(rowIndex)?.getOrNull(columnIndex)
        SeatNumberDialog(
            initialValue = current ?: nextSeatLabel(grid),
            isExistingSeat = current != null,
            onDismiss = { dialogCell = null },
            onRemove = {
                setCell(rowIndex, columnIndex, null)
                dialogCell = null
            },
            onConfirm = { value ->
                setCell(rowIndex, columnIndex, value)
                dialogCell = null
            },
        )
    }
}

// MARK: - Диалог ввода номера места

/**
 * Диалог ручного ввода номера/подписи места: можно ввести любое значение
 * (например, 50 вместо предложенного 1). Для уже заполненной клетки доступна кнопка «Убрать».
 */
@Composable
private fun SeatNumberDialog(
    initialValue: String,
    isExistingSeat: Boolean,
    onDismiss: () -> Unit,
    onRemove: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val colors = LocalAppColors.current
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var draft by remember { mutableStateOf(initialValue) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    fun confirm() {
        val value = draft.trim()
        if (value.isEmpty()) {
            error = "Введите номер места или нажмите «Убрать»."
            return
        }
        focusManager.clearFocus()
        onConfirm(value.take(MAX_SEAT_LABEL_LENGTH))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.onBackground,
        textContentColor = colors.onSurfaceVariant,
        title = {
            Text(
                text = if (isExistingSeat) "Изменить место" else "Новое место",
                style = AppTypography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Введите номер или подпись места — например, 50 или M1. Следующим пустым клеткам будет предлагаться число на 1 больше.",
                    style = AppTypography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )

                BusTextField(
                    label = "Номер места",
                    placeholder = "Например: 50",
                    value = draft,
                    onValueChange = { newValue ->
                        draft = newValue.take(MAX_SEAT_LABEL_LENGTH)
                        error = null
                    },
                    imeAction = ImeAction.Done,
                    onImeAction = { confirm() },
                    isError = error != null,
                    modifier = Modifier.focusRequester(focusRequester),
                )

                val message = error
                if (message != null) {
                    ValidationErrorText(text = message)
                }

                if (isExistingSeat) {
                    TextButton(
                        onClick = {
                            focusManager.clearFocus()
                            onRemove()
                        },
                    ) {
                        Text(
                            text = "Убрать место (сделать проходом)",
                            style = AppTypography.labelLarge,
                            color = colors.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { confirm() }) {
                Text(
                    text = "Сохранить",
                    style = AppTypography.labelLarge,
                    color = colors.primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Отмена",
                    style = AppTypography.labelLarge,
                    color = colors.primary,
                )
            }
        },
    )
}

// MARK: - Сетка редактора

/// Карточка с прокручиваемой сеткой мест: помещается — центрируется, не помещается — прокручивается.
@Composable
private fun EditorBoard(
    grid: List<List<String?>>,
    onOpenCell: (row: Int, column: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(AppMetrics.cardCornerRadius)

    BoxWithConstraints(
        modifier = modifier
            .shadow(
                elevation = AppMetrics.cardElevation,
                shape = shape,
                clip = false,
                ambientColor = colors.cardShadow,
                spotColor = colors.cardShadow,
            )
            .clip(shape)
            .background(colors.surface),
    ) {
        val viewportWidth = maxWidth
        val viewportHeight = maxHeight
        val horizontalScrollState = rememberScrollState()
        val verticalScrollState = rememberScrollState()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(horizontalScrollState)
                .verticalScroll(verticalScrollState),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .defaultMinSize(minWidth = viewportWidth, minHeight = viewportHeight)
                    .padding(horizontal = 16.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(AppMetrics.seatSpacing, Alignment.CenterVertically),
            ) {
                grid.forEachIndexed { rowIndex, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(AppMetrics.seatSpacing)) {
                        row.forEachIndexed { columnIndex, seat ->
                            EditorCell(
                                seat = seat,
                                onClick = { onOpenCell(rowIndex, columnIndex) },
                            )
                        }
                    }
                }
            }
        }
    }
}

/// Клетка редактора 44×44 dp: место с номером или пустая клетка-проход с пунктирной рамкой.
@Composable
private fun EditorCell(
    seat: String?,
    onClick: () -> Unit,
) {
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(AppMetrics.seatCornerRadius)
    val filled = seat != null

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "editorCellScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (pressed) 0.68f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "editorCellAlpha",
    )

    Box(
        modifier = Modifier
            .size(AppMetrics.seatSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .clip(shape)
            .background(if (filled) colors.surfaceContainer else Color.Transparent)
            .then(
                if (filled) {
                    Modifier
                } else {
                    Modifier.border(
                        width = 1.5.dp,
                        color = colors.onSurfaceVariant.copy(alpha = 0.4f),
                        shape = shape,
                    )
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = if (filled) "Изменить номер места" else "Добавить место",
                role = Role.Button,
                onClick = onClick,
            )
            .semantics {
                contentDescription = if (filled) "Место $seat" else "Пустая клетка"
            },
        contentAlignment = Alignment.Center,
    ) {
        if (seat != null) {
            Text(
                text = seat,
                style = AppTypography.labelLarge,
                color = colors.onBackground,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = null,
                tint = colors.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

// MARK: - Преобразования сетки

/// Возвращает новую сетку, в которой клетка [rowIndex] × [columnIndex] заменена на [value]
/// (null — пустая клетка-проход).
private fun List<List<String?>>.withCell(
    rowIndex: Int,
    columnIndex: Int,
    value: String?,
): List<List<String?>> {
    val rows = ArrayList<List<String?>>(size)
    forEachIndexed { r, row ->
        if (r != rowIndex) {
            rows.add(row)
        } else {
            val cells = ArrayList<String?>(row.size)
            row.forEachIndexed { c, cell ->
                cells.add(if (c == columnIndex) value else cell)
            }
            rows.add(cells)
        }
    }
    return rows
}

/// Следующий свободный номер места: максимальный числовой номер + 1
/// (если числовых мест ещё нет — количество занятых мест + 1).
private fun nextSeatLabel(grid: List<List<String?>>): String {
    val maxNumber = grid.flatten().mapNotNull { it?.toIntOrNull() }.maxOrNull()
    if (maxNumber != null) return (maxNumber + 1).toString()
    val filledCount = grid.sumOf { row -> row.count { it != null } }
    return (filledCount + 1).toString()
}

/**
 * Превращает схему из справочника в сетку редактора: пустая схема — новая сетка 4×4,
 * пробелы и пустые строки становятся пустыми клетками (null), остальные подписи сохраняются.
 */
private fun List<List<String>>.toEditorGrid(): List<List<String?>> {
    if (isEmpty()) {
        return List(DEFAULT_ROWS) { List(DEFAULT_COLUMNS) { null } }
    }

    val width = (maxOfOrNull { row -> row.size } ?: 1).coerceIn(1, MAX_COLUMNS)
    return take(MAX_ROWS).map { row ->
        (0 until width).map { column ->
            row.getOrNull(column)?.trim()?.takeIf { it.isNotEmpty() }
        }
    }
}

/// Сохраняет сетку редактора между пересозданиями экрана.
private val GridSaver: Saver<List<List<String?>>, Any> = listSaver(
    save = { grid ->
        grid.map { row -> row.joinToString(GRID_SEPARATOR) { cell -> cell ?: "" } }
    },
    restore = { rows ->
        rows.map { row ->
            row.split(GRID_SEPARATOR).map { cell -> cell.ifEmpty { null } }
        }
    },
)
