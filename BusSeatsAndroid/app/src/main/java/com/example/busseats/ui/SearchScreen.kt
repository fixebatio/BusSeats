package com.example.busseats.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.busseats.AppMetrics
import com.example.busseats.AppPreferences
import com.example.busseats.AppTypography
import com.example.busseats.BusIconBadge
import com.example.busseats.LocalAppColors
import com.example.busseats.PrimaryButton
import com.example.busseats.R
import com.example.busseats.RecentQuery
import com.example.busseats.SearchState
import com.example.busseats.TonalButton
import com.example.busseats.data.BusStore
import com.example.busseats.model.Bus
import com.example.busseats.model.SearchMode
import com.example.busseats.pressable

// MARK: - Экран поиска

/// Экран «Найти автобус»: сегменты режима, поле поиска, кнопка «Найти»,
/// подсказка-онбординг при первом запуске, недавние запросы/автобусы и результаты.
@OptIn(ExperimentalComposeUiApi::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    store: BusStore,
    prefs: AppPreferences,
    state: SearchState,
    showOnboarding: Boolean,
    onOpenBus: (Bus) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var focusRequestId by remember { mutableIntStateOf(0) }
    var isSearchFieldFocused by remember { mutableStateOf(false) }
    // Развёрнут ли нижний «островок» поиска в полную форму.
    var isIslandExpanded by rememberSaveable { mutableStateOf(false) }

    val validationMessage = state.validationMessage

    // Цвет и толщина рамки поля: ошибка → красная, фокус → основная, иначе прозрачная.
    val borderColor by animateColorAsState(
        targetValue = when {
            validationMessage != null -> colors.error
            isSearchFieldFocused -> colors.primary
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = 150),
        label = "fieldBorderColor",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSearchFieldFocused) 2.dp else 1.5.dp,
        animationSpec = tween(durationMillis = 150),
        label = "fieldBorderWidth",
    )

    // Фокус и клавиатура: при разворачивании островка и при попытке поиска с пустым полем.
    LaunchedEffect(focusRequestId) {
        if (focusRequestId > 0) {
            focusRequester.requestFocus()
            keyboard?.show()
        }
    }

    val results = remember(state.resultIds, store.buses) {
        state.resultIds.mapNotNull { id -> store.buses.firstOrNull { it.id == id } }
    }

    // Сворачивает островок в компактную капсулу, прячет клавиатуру и (по умолчанию) сообщение валидации.
    fun collapseIsland(clearValidation: Boolean = true) {
        if (clearValidation) state.clearValidation()
        focusManager.clearFocus()
        keyboard?.hide()
        isIslandExpanded = false
    }

    // Разворачивает островок в полную форму и ставит фокус в поле поиска.
    fun expandIsland() {
        isIslandExpanded = true
        focusRequestId += 1
    }

    // Выполняет поиск и открывает схему, если найден ровно один автобус.
    fun performSearch() {
        val singleMatch = state.submit(store)

        if (state.validationMessage != null) {
            // Пустой запрос: показываем сообщение валидации и разворачиваем форму.
            expandIsland()
            return
        }

        collapseIsland(clearValidation = false)

        if (state.resultIds.isNotEmpty()) {
            prefs.addRecentQuery(mode = state.mode, query = state.query.trim())
        }

        if (singleMatch != null) {
            onOpenBus(singleMatch)
        }
    }

    // Подставляет недавний запрос, переключает режим и сразу выполняет поиск.
    fun applyRecentQuery(item: RecentQuery) {
        collapseIsland(clearValidation = false)
        state.applyQuery(item.mode, item.query)
        performSearch()
    }

    // Системная кнопка «Назад» сначала сворачивает развёрнутый островок.
    BackHandler(enabled = isIslandExpanded) {
        collapseIsland()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppMetrics.screenPadding)
                // Запас снизу, чтобы нижний «островок» не перекрывал последние карточки.
                .padding(top = 8.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(AppMetrics.sectionSpacing),
        ) {
            // Заголовок экрана и иконка настроек в правом верхнем углу.
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Найти автобус",
                    style = AppTypography.headlineMedium,
                    color = colors.onBackground,
                    modifier = Modifier.weight(1f),
                )

                IconButton(
                    onClick = {
                        collapseIsland()
                        prefs.completeOnboarding()
                        onOpenSettings()
                    },
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings),
                        contentDescription = "Настройки",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            if (showOnboarding) {
                OnboardingCard(onDismiss = { prefs.completeOnboarding() })
            }

            ResultsArea(
                store = store,
                prefs = prefs,
                state = state,
                results = results,
                onOpenBus = onOpenBus,
                onApplyRecentQuery = { item -> applyRecentQuery(item) },
                onRetryLoad = { store.load() },
            )
        }

        // Плавающий «островок» поиска внизу экрана.
        SearchIsland(
            expanded = isIslandExpanded,
            mode = state.mode,
            query = state.query,
            validationMessage = validationMessage,
            isFieldFocused = isSearchFieldFocused,
            borderColor = borderColor,
            borderWidth = borderWidth,
            focusRequester = focusRequester,
            onExpand = { expandIsland() },
            onCollapse = { collapseIsland() },
            onSelectMode = { newMode -> state.selectMode(newMode) },
            onValueChange = { newValue -> state.updateQuery(newValue) },
            onClear = { state.clearQuery() },
            onSearch = { performSearch() },
            onFocusChanged = { focused ->
                val wasFocused = isSearchFieldFocused
                isSearchFieldFocused = focused
                // Фокус ушёл (например, клавиатура скрыта) — сворачиваем островок,
                // если нет сообщения валидации, которое нужно показать.
                if (wasFocused && !focused && isIslandExpanded && state.validationMessage == null) {
                    collapseIsland(clearValidation = false)
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp)
                .padding(top = 6.dp, bottom = 8.dp),
        )
    }
}

// MARK: - Плавающий «островок» поиска

/**
 * Плавающая панель поиска внизу экрана: в свёрнутом виде — компактная капсула
 * с режимом, запросом и круглой кнопкой «Найти», при нажатии разворачивается
 * в полную форму (переключатель режима, поле с валидацией и кнопка «Найти»).
 */
@Composable
private fun SearchIsland(
    expanded: Boolean,
    mode: SearchMode,
    query: String,
    validationMessage: String?,
    isFieldFocused: Boolean,
    borderColor: Color,
    borderWidth: Dp,
    focusRequester: FocusRequester,
    onExpand: () -> Unit,
    onCollapse: () -> Unit,
    onSelectMode: (SearchMode) -> Unit,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val isDark = colors.background.luminance() < 0.5f
    val shape = RoundedCornerShape(if (expanded) AppMetrics.cardCornerRadius else 30.dp)
    val shadowColor = Color.Black.copy(alpha = if (isDark) 0.45f else 0.16f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize()
            .shadow(
                elevation = 18.dp,
                shape = shape,
                clip = false,
                ambientColor = shadowColor,
                spotColor = shadowColor,
            )
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.onSurfaceVariant.copy(alpha = 0.12f), shape)
            .padding(if (expanded) 16.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (expanded) {
            ExpandedIslandContent(
                mode = mode,
                query = query,
                validationMessage = validationMessage,
                isFieldFocused = isFieldFocused,
                borderColor = borderColor,
                borderWidth = borderWidth,
                focusRequester = focusRequester,
                onCollapse = onCollapse,
                onSelectMode = onSelectMode,
                onValueChange = onValueChange,
                onClear = onClear,
                onSearch = onSearch,
                onFocusChanged = onFocusChanged,
            )
        } else {
            CollapsedIslandContent(
                mode = mode,
                query = query,
                onExpand = onExpand,
                onSearch = onSearch,
            )
        }
    }
}

/// Свёрнутый островок: иконка лупы, режим и запрос, круглая кнопка «Найти».
@Composable
private fun CollapsedIslandContent(
    mode: SearchMode,
    query: String,
    onExpand: () -> Unit,
    onSearch: () -> Unit,
) {
    val colors = LocalAppColors.current
    val openInteraction = remember { MutableInteractionSource() }
    val searchInteraction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp),
            )
        }

        // Режим и текущий запрос: нажатие разворачивает форму поиска.
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .clickable(
                    interactionSource = openInteraction,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = "Развернуть форму поиска",
                    onClick = onExpand,
                )
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = mode.title,
                style = AppTypography.bodyMedium.copy(
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = colors.onSurfaceVariant,
            )
            Text(
                text = query.ifEmpty { mode.placeholder },
                style = AppTypography.bodyLarge,
                color = if (query.isEmpty()) colors.onSurfaceVariant else colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Круглая кнопка «Найти».
        Box(
            modifier = Modifier
                .size(44.dp)
                .pressable(
                    interactionSource = searchInteraction,
                    onClick = onSearch,
                    onClickLabel = "Найти",
                )
                .clip(CircleShape)
                .background(colors.primary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = "Найти",
                tint = colors.onPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/// Развёрнутый островок: переключатель режима, кнопка сворачивания, поле с валидацией и «Найти».
@Composable
private fun ExpandedIslandContent(
    mode: SearchMode,
    query: String,
    validationMessage: String?,
    isFieldFocused: Boolean,
    borderColor: Color,
    borderWidth: Dp,
    focusRequester: FocusRequester,
    onCollapse: () -> Unit,
    onSelectMode: (SearchMode) -> Unit,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearch: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
) {
    val colors = LocalAppColors.current
    val collapseInteraction = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ModePicker(
                selectedMode = mode,
                onSelectMode = onSelectMode,
                modifier = Modifier.weight(1f),
            )

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .pressable(
                        interactionSource = collapseInteraction,
                        onClick = onCollapse,
                        onClickLabel = "Свернуть поиск",
                    )
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_down),
                    contentDescription = "Свернуть поиск",
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        SearchFieldWithValidation(
            value = query,
            placeholder = mode.placeholder,
            validationMessage = validationMessage,
            isFocused = isFieldFocused,
            onFocusChanged = onFocusChanged,
            onValueChange = onValueChange,
            onClear = onClear,
            onSubmit = onSearch,
            borderColor = borderColor,
            borderWidth = borderWidth,
            focusRequester = focusRequester,
        )

        PrimaryButton(
            text = "Найти",
            onClick = onSearch,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// MARK: - Подсказка при первом запуске

/**
 * Карточка-онбординг первого запуска: объясняет, как добавить свой автобус
 * через шестерёнку в правом верхнем углу. Скрывается по кнопке «Понятно»
 * или после нажатия на шестерёнку и больше не показывается.
 */
@Composable
private fun OnboardingCard(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(AppMetrics.cardCornerRadius)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = AppMetrics.cardElevation,
                shape = shape,
                clip = false,
                ambientColor = colors.cardShadow,
                spotColor = colors.cardShadow,
            )
            .clip(shape)
            .background(colors.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Как добавить свой автобус?",
                    style = AppTypography.titleMedium,
                    color = colors.onBackground,
                )
                Text(
                    text = "1. Нажмите на шестерёнку в правом верхнем углу.\n" +
                        "2. Выберите «Добавить автобус».\n" +
                        "3. Введите марку и/или номер — откроется схема мест, где можно ввести номера мест.",
                    style = AppTypography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }

        TonalButton(
            text = "Понятно",
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// MARK: - Переключатель режима

/// Сегментированный переключатель «По номеру» / «По марке» в стиле Material 3.
@Composable
private fun ModePicker(
    selectedMode: SearchMode,
    onSelectMode: (SearchMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppMetrics.fieldCornerRadius))
            .background(colors.surfaceContainer)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SearchMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val background by animateColorAsState(
                targetValue = if (selected) colors.primary else colors.primary.copy(alpha = 0f),
                animationSpec = tween(durationMillis = 200),
                label = "modeBackground",
            )
            val contentColor by animateColorAsState(
                targetValue = if (selected) colors.onPrimary else colors.onSurfaceVariant,
                animationSpec = tween(durationMillis = 200),
                label = "modeContentColor",
            )
            val interactionSource = remember { MutableInteractionSource() }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(background)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Tab,
                    ) { onSelectMode(mode) }
                    .semantics { this.selected = selected },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = mode.title,
                    style = AppTypography.labelLarge,
                    color = contentColor,
                )
            }
        }
    }
}

// MARK: - Поле поиска

/// Поле ввода с иконкой лупы, кнопкой очистки и сообщением валидации под ним.
@Composable
private fun SearchFieldWithValidation(
    value: String,
    placeholder: String,
    validationMessage: String?,
    isFocused: Boolean,
    onFocusChanged: (Boolean) -> Unit,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit,
    borderColor: Color,
    borderWidth: Dp,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(AppMetrics.fieldCornerRadius)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = AppMetrics.fieldMinHeight)
                .clip(shape)
                .background(colors.surfaceContainer)
                .border(width = borderWidth, color = borderColor, shape = shape)
                .padding(start = 16.dp, end = if (value.isEmpty()) 16.dp else 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = null,
                tint = if (isFocused) colors.primary else colors.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )

            Spacer(Modifier.width(12.dp))

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = AppTypography.bodyLarge,
                        color = colors.onSurfaceVariant,
                    )
                }

                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { onFocusChanged(it.isFocused) },
                    textStyle = AppTypography.bodyLarge.copy(color = colors.onBackground),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Search,
                    ),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    singleLine = true,
                    cursorBrush = SolidColor(colors.primary),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = AppMetrics.fieldMinHeight),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            innerTextField()
                        }
                    },
                )
            }

            if (value.isNotEmpty()) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = "Очистить поле",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        if (validationMessage != null) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp),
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
                    text = validationMessage,
                    style = AppTypography.bodyMedium,
                    color = colors.error,
                )
            }
        }
    }
}

// MARK: - Область результатов

@Composable
private fun ResultsArea(
    store: BusStore,
    prefs: AppPreferences,
    state: SearchState,
    results: List<Bus>,
    onOpenBus: (Bus) -> Unit,
    onApplyRecentQuery: (RecentQuery) -> Unit,
    onRetryLoad: () -> Unit,
) {
    val loadError = store.loadError

    when {
        loadError != null -> LoadErrorState(message = loadError, onRetry = onRetryLoad)
        !state.didSearch -> RecentOrWelcome(
            store = store,
            prefs = prefs,
            mode = state.mode,
            onOpenBus = onOpenBus,
            onApplyRecentQuery = onApplyRecentQuery,
        )
        results.isEmpty() -> NotFoundState()
        else -> ResultsList(results = results, onOpenBus = onOpenBus)
    }
}

/// Под полем поиска до первого поиска: недавние запросы и недавние автобусы,
/// а если истории ещё нет — приветственный экран.
@Composable
private fun RecentOrWelcome(
    store: BusStore,
    prefs: AppPreferences,
    mode: SearchMode,
    onOpenBus: (Bus) -> Unit,
    onApplyRecentQuery: (RecentQuery) -> Unit,
    modifier: Modifier = Modifier,
) {
    val recentBuses = remember(prefs.recentBusIds, store.buses) {
        prefs.recentBusIds.mapNotNull { id -> store.buses.firstOrNull { it.id == id } }
    }

    if (prefs.recentQueries.isEmpty() && recentBuses.isEmpty()) {
        InitialState(mode = mode, modifier = modifier)
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppMetrics.sectionSpacing),
    ) {
        if (prefs.recentQueries.isNotEmpty()) {
            RecentQueriesSection(
                queries = prefs.recentQueries,
                onApply = onApplyRecentQuery,
                onClear = { prefs.clearRecentQueries() },
            )
        }
        if (recentBuses.isNotEmpty()) {
            RecentBusesSection(
                buses = recentBuses,
                onOpenBus = onOpenBus,
                onClear = { prefs.clearRecentBuses() },
            )
        }
    }
}

/// Недавние запросы: чипсы, нажатие повторяет поиск в нужном режиме.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentQueriesSection(
    queries: List<RecentQuery>,
    onApply: (RecentQuery) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppMetrics.itemSpacing),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Недавние запросы",
                style = AppTypography.titleMedium,
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
            )
            ClearHistoryButton(
                text = "Очистить",
                contentDescription = "Очистить историю поиска",
                onClick = onClear,
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            queries.forEach { item ->
                key(item.mode.name + "|" + item.query) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.primary.copy(alpha = 0.10f))
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Повторить поиск ${item.query}",
                                onClick = { onApply(item) },
                            )
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            painter = painterResource(
                                if (item.mode == SearchMode.Number) {
                                    R.drawable.ic_search
                                } else {
                                    R.drawable.ic_bus
                                }
                            ),
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = item.query,
                            style = AppTypography.labelLarge,
                            color = colors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/// Недавние автобусы: карточки, нажатие сразу открывает схему мест.
@Composable
private fun RecentBusesSection(
    buses: List<Bus>,
    onOpenBus: (Bus) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppMetrics.itemSpacing),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Недавние автобусы",
                style = AppTypography.titleMedium,
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
            )
            ClearHistoryButton(
                text = "Очистить",
                contentDescription = "Очистить недавние автобусы",
                onClick = onClear,
            )
        }

        buses.forEach { bus ->
            key(bus.id) {
                BusResultCard(bus = bus, onClick = { onOpenBus(bus) })
            }
        }
    }
}

/// Текстовая кнопка «Очистить» для заголовков истории.
@Composable
private fun ClearHistoryButton(
    text: String,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val colors = LocalAppColors.current

    Text(
        text = text,
        style = AppTypography.labelLarge,
        color = colors.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    )
}

/// Стартовое состояние до первого поиска.
@Composable
private fun InitialState(mode: SearchMode, modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 280.dp)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        BusIconBadge(
            background = colors.surfaceContainer,
            tint = colors.primary,
            size = 96.dp,
            iconSize = 40.dp,
        )

        Text(
            text = "Схемы мест под рукой",
            style = AppTypography.titleMedium,
            color = colors.onBackground,
            textAlign = TextAlign.Center,
        )

        Text(
            text = "Введите госномер или марку автобуса — справочник работает без интернета.",
            style = AppTypography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Text(
            text = mode.example,
            style = AppTypography.labelLarge,
            color = colors.primary,
            modifier = Modifier
                .padding(top = 4.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.10f))
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

/// Состояние «Автобус не найден».
@Composable
private fun NotFoundState(modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 300.dp)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        BusIconBadge(
            background = colors.surfaceContainer,
            tint = colors.onSurfaceVariant,
            size = 96.dp,
            iconSize = 40.dp,
        )

        Text(
            text = "Автобус не найден",
            style = AppTypography.titleLarge,
            color = colors.onBackground,
            textAlign = TextAlign.Center,
        )

        Text(
            text = "Проверьте номер или марку и попробуйте ещё раз.",
            style = AppTypography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/// Состояние ошибки загрузки справочника с кнопкой «Повторить».
@Composable
private fun LoadErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 300.dp)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        BusIconBadge(
            background = colors.surfaceContainer,
            tint = colors.error,
            size = 96.dp,
            iconSize = 38.dp,
        )

        Text(
            text = "Не удалось загрузить справочник",
            style = AppTypography.titleLarge,
            color = colors.onBackground,
            textAlign = TextAlign.Center,
        )

        Text(
            text = message,
            style = AppTypography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        TonalButton(
            text = "Повторить",
            onClick = onRetry,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/// Список найденных автобусов с заголовком и счётчиком.
@Composable
private fun ResultsList(
    results: List<Bus>,
    onOpenBus: (Bus) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppMetrics.itemSpacing),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Результаты поиска",
                style = AppTypography.titleMedium,
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
            )

            Text(
                text = results.size.toString(),
                style = AppTypography.labelLarge,
                color = colors.primary,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clip(CircleShape)
                    .background(colors.primary.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .clearAndSetSemantics { contentDescription = "Найдено: ${results.size}" },
            )
        }

        results.forEach { bus ->
            key(bus.id) {
                BusResultCard(bus = bus, onClick = { onOpenBus(bus) })
            }
        }
    }
}

// MARK: - Карточка результата

/// Карточка автобуса в списке результатов поиска.
@Composable
fun BusResultCard(
    bus: Bus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(AppMetrics.cardCornerRadius)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .pressable(
                interactionSource = interactionSource,
                onClick = onClick,
                onClickLabel = "Открыть схему мест",
            )
            .shadow(
                elevation = AppMetrics.cardElevation,
                shape = shape,
                clip = false,
                ambientColor = colors.cardShadow,
                spotColor = colors.cardShadow,
            )
            .clip(shape)
            .background(colors.surface)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BusIconBadge(
            background = colors.primary.copy(alpha = 0.12f),
            tint = colors.primary,
            size = 48.dp,
            iconSize = 22.dp,
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = bus.marka.ifBlank { bus.number },
                style = AppTypography.titleMedium,
                color = colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (bus.marka.isNotBlank() && bus.number.isNotBlank()) {
                Text(
                    text = bus.number,
                    style = AppTypography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}
