package com.example.busseats.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.busseats.AppMetrics
import com.example.busseats.AppTypography
import com.example.busseats.LocalAppColors
import com.example.busseats.PrimaryButton
import com.example.busseats.R
import com.example.busseats.TonalButton
import com.example.busseats.data.BusStore
import com.example.busseats.model.Bus
import java.util.Locale

// MARK: - Экран «Добавить автобус»

/**
 * Экран добавления автобуса: ввод марки и/или номера.
 * Если такой автобус уже есть в справочнике — открывается его схема для изменения,
 * если нет — создаётся новый. Если подходят несколько автобусов, показывается выбор.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddBusScreen(
    store: BusStore,
    onBack: () -> Unit,
    onEditExisting: (Bus) -> Unit,
    onCreateNew: (marka: String, number: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    var marka by rememberSaveable { mutableStateOf("") }
    var number by rememberSaveable { mutableStateOf("") }
    var validationMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var matches by remember { mutableStateOf<List<Bus>>(emptyList()) }

    /// Проверяет ввод и либо открывает редактор, либо показывает список совпадений.
    fun submit() {
        val cleanMarka = marka.trim().uppercase(Locale.ROOT)
        val cleanNumber = number.trim().uppercase(Locale.ROOT)

        if (cleanMarka.isEmpty() && cleanNumber.isEmpty()) {
            validationMessage = "Введите марку или номер автобуса."
            return
        }

        validationMessage = null
        focusManager.clearFocus()
        keyboard?.hide()

        val found = store.findExistingBuses(cleanMarka, cleanNumber)
        when {
            found.isEmpty() -> onCreateNew(cleanMarka, cleanNumber)
            found.size == 1 -> onEditExisting(found.first())
            else -> matches = found
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        contentColor = colors.onBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (matches.isEmpty()) "Добавить автобус" else "Выберите автобус",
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
        if (matches.isNotEmpty()) {
            // Несколько подходящих автобусов: предлагаем уточнить запрос или выбрать нужный.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AppMetrics.screenPadding)
                    .padding(top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(AppMetrics.itemSpacing),
            ) {
                Text(
                    text = "Найдено несколько автобусов",
                    style = AppTypography.titleLarge,
                    color = colors.onBackground,
                )
                Text(
                    text = "Уточните запрос (например, добавьте номер) или выберите автобус из списка — откроется его схема мест.",
                    style = AppTypography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )

                matches.forEach { bus ->
                    key(bus.id) {
                        BusResultCard(bus = bus, onClick = { onEditExisting(bus) })
                    }
                }

                TonalButton(
                    text = "Изменить запрос",
                    onClick = { matches = emptyList() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = AppMetrics.screenPadding)
                    .padding(top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(AppMetrics.sectionSpacing),
            ) {
                Text(
                    text = "Введите марку и/или номер. Если такой автобус уже есть в справочнике, откроется его схема для изменения. Если нет — вы создадите новый автобус.",
                    style = AppTypography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )

                Column(verticalArrangement = Arrangement.spacedBy(AppMetrics.itemSpacing)) {
                    BusTextField(
                        label = "Марка",
                        placeholder = "Например: YUTONG",
                        value = marka,
                        onValueChange = { newValue ->
                            marka = newValue
                            validationMessage = null
                        },
                        imeAction = ImeAction.Next,
                        onImeAction = { focusManager.moveFocus(FocusDirection.Down) },
                        isError = validationMessage != null,
                    )

                    BusTextField(
                        label = "Номер",
                        placeholder = "Например: А123ВС",
                        value = number,
                        onValueChange = { newValue ->
                            number = newValue
                            validationMessage = null
                        },
                        imeAction = ImeAction.Done,
                        onImeAction = { submit() },
                        isError = validationMessage != null,
                    )

                    val message = validationMessage
                    if (message != null) {
                        ValidationErrorText(text = message)
                    }
                }

                PrimaryButton(
                    text = "Продолжить",
                    onClick = { submit() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

// MARK: - Общие элементы форм

/// Поле ввода с подписью над ним, рамкой фокуса и курсором основного цвета.
@Composable
fun BusTextField(
    label: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit,
    imeAction: ImeAction,
    onImeAction: () -> Unit,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(AppMetrics.fieldCornerRadius)
    var focused by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> colors.error
            focused -> colors.primary
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 150),
        label = "busFieldBorderColor",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (focused) 2.dp else 1.5.dp,
        animationSpec = tween(durationMillis = 150),
        label = "busFieldBorderWidth",
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = AppTypography.labelLarge,
            color = if (isError) colors.error else colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = AppMetrics.fieldMinHeight)
                .onFocusChanged { focused = it.isFocused },
            textStyle = AppTypography.bodyLarge.copy(color = colors.onBackground),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                imeAction = imeAction,
            ),
            keyboardActions = KeyboardActions(
                onNext = { onImeAction() },
                onDone = { onImeAction() },
                onGo = { onImeAction() },
                onSearch = { onImeAction() },
            ),
            singleLine = true,
            cursorBrush = SolidColor(colors.primary),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = AppMetrics.fieldMinHeight)
                        .clip(shape)
                        .background(colors.surfaceContainer)
                        .border(width = borderWidth, color = borderColor, shape = shape)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = AppTypography.bodyLarge,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    innerTextField()
                }
            },
        )
    }
}

/// Сообщение об ошибке под полем: иконка и текст цвета ошибки.
@Composable
fun ValidationErrorText(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current

    Row(
        modifier = modifier.padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_error),
            contentDescription = null,
            tint = colors.error,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = text,
            style = AppTypography.bodyMedium,
            color = colors.error,
        )
    }
}
