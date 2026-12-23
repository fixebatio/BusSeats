package com.example.busseats.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.busseats.AccentPalette
import com.example.busseats.AppMetrics
import com.example.busseats.AppPreferences
import com.example.busseats.AppTheme
import com.example.busseats.AppTypography
import com.example.busseats.BusIconBadge
import com.example.busseats.LocalAppColors
import com.example.busseats.R
import com.example.busseats.data.BusStore
import com.example.busseats.model.Bus

/// Ссылка на Telegram автора приложения (раздел «О приложении»).
private const val TELEGRAM_URL = "https://t.me/fixebatuo"
private const val TELEGRAM_USERNAME = "@fixebatuo"
private const val APP_VERSION = "1.0"

// MARK: - Экран настроек

/**
 * Экран «Настройки»: выбор темы оформления, добавление и редактирование автобусов
 * («Мои автобусы») и раздел «О приложении» со ссылкой на Telegram.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    store: BusStore,
    prefs: AppPreferences,
    onBack: () -> Unit,
    onAddBus: () -> Unit,
    onEditBus: (Bus) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val uriHandler = LocalUriHandler.current
    var pendingDelete by remember { mutableStateOf<Bus?>(null) }

    val selectedTheme = prefs.theme
    val myBuses = store.buses.filter { bus -> !store.isBuiltIn(bus.id) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        contentColor = colors.onBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Настройки",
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppMetrics.screenPadding)
                .padding(top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(AppMetrics.sectionSpacing),
        ) {
            themeSection(selectedTheme = selectedTheme, onSelectTheme = { prefs.selectTheme(it) })

            paletteSection(
                selectedPalette = prefs.palette,
                onSelectPalette = { prefs.selectPalette(it) },
            )

            catalogSection(
                myBuses = myBuses,
                onAddBus = onAddBus,
                onEditBus = onEditBus,
                onDeleteBus = { bus -> pendingDelete = bus },
            )

            aboutSection(onOpenTelegram = {
                try {
                    uriHandler.openUri(TELEGRAM_URL)
                } catch (_: IllegalArgumentException) {
                    // На устройстве нет приложения, открывающего ссылки.
                }
            })
        }
    }

    val deleting = pendingDelete
    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.surface,
            titleContentColor = colors.onBackground,
            textContentColor = colors.onSurfaceVariant,
            title = {
                Text(text = "Удалить автобус?", style = AppTypography.titleLarge)
            },
            text = {
                Text(
                    text = "Автобус «${deleting.title}» и его схема мест будут удалены с телефона.",
                    style = AppTypography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        store.deleteCustomBus(deleting.id)
                        prefs.removeRecentBus(deleting.id)
                        pendingDelete = null
                    },
                ) {
                    Text(text = "Удалить", style = AppTypography.labelLarge, color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(text = "Отмена", style = AppTypography.labelLarge, color = colors.primary)
                }
            },
        )
    }
}

// MARK: - Раздел «Оформление»

@Composable
private fun ColumnScope.themeSection(
    selectedTheme: AppTheme,
    onSelectTheme: (AppTheme) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppMetrics.itemSpacing),
    ) {
        SectionTitle("Оформление")

        SettingsCard {
            AppTheme.entries.forEachIndexed { index, theme ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = LocalAppColors.current.onSurfaceVariant.copy(alpha = 0.16f),
                    )
                }
                ThemeOptionRow(
                    theme = theme,
                    selected = theme == selectedTheme,
                    onClick = { onSelectTheme(theme) },
                )
            }
        }
    }
}

// MARK: - Раздел «Цветовая схема»

/// Выбор цветовой схемы (акцента): меняет основной цвет, фон, карточки и надписи.
@Composable
private fun ColumnScope.paletteSection(
    selectedPalette: AccentPalette,
    onSelectPalette: (AccentPalette) -> Unit,
) {
    val colors = LocalAppColors.current
    val darkPreview = colors.background.luminance() < 0.5f

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppMetrics.itemSpacing),
    ) {
        SectionTitle("Цветовая схема")

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentPalette.entries.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { palette ->
                        PaletteOption(
                            palette = palette,
                            selected = palette == selectedPalette,
                            darkPreview = darkPreview,
                            onClick = { onSelectPalette(palette) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        Text(
            text = "Меняет основной цвет, фон, карточки и цвет надписей. Выбор сохраняется на телефоне.",
            style = AppTypography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

/// Кнопка выбора цветовой схемы: миниатюра палитры, название и галочка у выбранной.
@Composable
private fun PaletteOption(
    palette: AccentPalette,
    selected: Boolean,
    darkPreview: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val (previewBackground, previewAccent, _) = palette.previewColors(darkPreview)
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) colors.primary.copy(alpha = 0.10f) else colors.surfaceContainer.copy(alpha = 0.7f)
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.14f),
                shape = shape,
            )
            .clickable(
                role = Role.RadioButton,
                onClickLabel = "Выбрать цветовую схему ${palette.title}",
                onClick = onClick,
            )
            .semantics { this.selected = selected }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(previewBackground)
                .border(1.dp, colors.onSurfaceVariant.copy(alpha = 0.2f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(previewAccent),
            )
        }

        Text(
            text = palette.title,
            style = AppTypography.labelLarge,
            color = if (selected) colors.primary else colors.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        if (selected) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = "Выбрано",
                tint = colors.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/// Строка выбора темы: название, описание и галочка у выбранной.
@Composable
private fun ThemeOptionRow(
    theme: AppTheme,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalAppColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .background(if (selected) colors.primary.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = theme.title,
                style = AppTypography.bodyLarge,
                color = if (selected) colors.primary else colors.onBackground,
            )
            Text(
                text = theme.description,
                style = AppTypography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }

        if (selected) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = "Выбрано",
                tint = colors.primary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

// MARK: - Раздел «Справочник»

@Composable
private fun ColumnScope.catalogSection(
    myBuses: List<Bus>,
    onAddBus: () -> Unit,
    onEditBus: (Bus) -> Unit,
    onDeleteBus: (Bus) -> Unit,
) {
    val colors = LocalAppColors.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppMetrics.itemSpacing),
    ) {
        SectionTitle("Справочник")

        SettingsCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = "Добавить автобус", onClick = onAddBus)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Добавить автобус",
                        style = AppTypography.titleMedium,
                        color = colors.onBackground,
                    )
                    Text(
                        text = "Новый автобус или изменение схемы существующего",
                        style = AppTypography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }

                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Мои автобусы",
                style = AppTypography.titleMedium,
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
            )

            if (myBuses.isNotEmpty()) {
                Text(
                    text = myBuses.size.toString(),
                    style = AppTypography.labelLarge,
                    color = colors.primary,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .clip(CircleShape)
                        .background(colors.primary.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        if (myBuses.isEmpty()) {
            Text(
                text = "Вы ещё не добавляли свои автобусы. Нажмите «Добавить автобус», чтобы создать новый или изменить схему существующего.",
                style = AppTypography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        } else {
            myBuses.forEach { bus ->
                key(bus.id) {
                    MyBusCard(
                        bus = bus,
                        onEdit = { onEditBus(bus) },
                        onDelete = { onDeleteBus(bus) },
                    )
                }
            }
        }
    }
}

/// Карточка пользовательского автобуса: нажатие — редактирование, корзина — удаление.
@Composable
private fun MyBusCard(
    bus: Bus,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(AppMetrics.cardCornerRadius)
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = AppMetrics.cardElevation,
                shape = shape,
                clip = false,
                ambientColor = colors.cardShadow,
                spotColor = colors.cardShadow,
            )
            .clip(shape)
            .background(colors.surface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = "Изменить схему мест",
                    onClick = onEdit,
                )
                .padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BusIconBadge(
                background = colors.primary.copy(alpha = 0.12f),
                tint = colors.primary,
                size = 44.dp,
                iconSize = 20.dp,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = bus.marka.ifBlank { bus.number },
                    style = AppTypography.titleMedium,
                    color = colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = busDetails(bus),
                    style = AppTypography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        IconButton(
            onClick = onDelete,
            modifier = Modifier.padding(end = 4.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_delete),
                contentDescription = "Удалить автобус",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

// MARK: - Раздел «О приложении»

@Composable
private fun ColumnScope.aboutSection(onOpenTelegram: () -> Unit) {
    val colors = LocalAppColors.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppMetrics.itemSpacing),
    ) {
        SectionTitle("О приложении")

        SettingsCard {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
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

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "BusSeats",
                            style = AppTypography.titleLarge,
                            color = colors.onBackground,
                        )
                        Text(
                            text = "Версия $APP_VERSION · офлайн-справочник",
                            style = AppTypography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }

                Text(
                    text = "Схемы мест автобусов под рукой: найдите автобус по номеру или марке и посмотрите, где находятся места. Приложение работает без интернета, а свои автобусы можно добавлять и редактировать прямо на телефоне.",
                    style = AppTypography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )

                HorizontalDivider(color = colors.onSurfaceVariant.copy(alpha = 0.16f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Открыть Telegram $TELEGRAM_USERNAME",
                            onClick = onOpenTelegram,
                        )
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_telegram),
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "Telegram",
                            style = AppTypography.titleMedium,
                            color = colors.onBackground,
                        )
                        Text(
                            text = "$TELEGRAM_USERNAME · связь и новости",
                            style = AppTypography.bodyMedium,
                            color = colors.primary,
                        )
                    }

                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

// MARK: - Общие элементы настроек

/// Заголовок раздела настроек.
@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = AppTypography.titleMedium,
        color = LocalAppColors.current.primary,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

/// Карточка настроек: поверхность `surface`, радиус 28 и мягкая тень.
@Composable
private fun SettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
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
            .background(colors.surface),
        content = content,
    )
}

/// Подпись автобуса в списке «Мои автобусы»: номер (если есть) и количество мест.
private fun busDetails(bus: Bus): String {
    val parts = ArrayList<String>(2)
    if (bus.marka.isNotBlank() && bus.number.isNotBlank()) parts.add(bus.number)
    parts.add("Мест: ${bus.seatCount}")
    return parts.joinToString(" · ")
}
