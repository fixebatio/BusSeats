package com.example.busseats.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.busseats.AccentColor
import com.example.busseats.AppMetrics
import com.example.busseats.AppPreferences
import com.example.busseats.AppTheme
import com.example.busseats.AppTypography
import com.example.busseats.BusIconBadge
import com.example.busseats.LocalAppColors
import com.example.busseats.R
import com.example.busseats.appColorsFor
import com.example.busseats.data.BusStore
import com.example.busseats.data.TransferCandidate
import com.example.busseats.data.TransferFormatException
import com.example.busseats.model.Bus
import com.example.busseats.toHexString
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<Bus?>(null) }
    var pendingImport by remember { mutableStateOf<List<TransferCandidate>?>(null) }
    var notice by remember { mutableStateOf<SettingsNotice?>(null) }

    // Выбор файла с автобусами: содержимое проверяем сами, поэтому подходит любой файл.
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = try {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            } catch (_: Exception) {
                null
            }
            if (text == null) {
                notice = SettingsNotice(
                    title = "Не удалось импортировать",
                    message = "Не получилось прочитать выбранный файл.",
                )
            } else {
                try {
                    pendingImport = store.analyzeTransfer(text)
                } catch (e: TransferFormatException) {
                    notice = SettingsNotice(
                        title = "Не удалось импортировать",
                        message = e.message ?: "Это не файл BusSeats или он повреждён.",
                    )
                }
            }
        }
    }

    val selectedTheme = prefs.theme
    val myBuses = store.buses.filter { bus -> !store.isBuiltIn(bus.id) }

    // Файл прочитан: показываем выбор автобусов вместо настроек.
    val importing = pendingImport
    if (importing != null) {
        ImportBusesScreen(
            candidates = importing,
            onCancel = { pendingImport = null },
            onApply = { buses ->
                val summary = store.applyTransfer(buses)
                pendingImport = null
                notice = SettingsNotice(title = "Импорт завершён", message = summary.message)
            },
            modifier = modifier,
        )
        return
    }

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

            accentSection(
                accentHue = prefs.accentHue,
                onAccentHueChange = { hue -> prefs.selectAccentHue(hue) },
            )

            catalogSection(
                myBuses = myBuses,
                onAddBus = onAddBus,
                onEditBus = onEditBus,
                onDeleteBus = { bus -> pendingDelete = bus },
            )

            transferSection(
                onShare = {
                    val data = store.exportTransferData()
                    if (data == null) {
                        notice = SettingsNotice(
                            title = "Передача данных",
                            message = "Пока нечего передать: добавьте свой автобус или измените схему существующего.",
                        )
                    } else {
                        shareTransferFile(context, data)?.let { notice = it }
                    }
                },
                onImport = { importLauncher.launch(arrayOf("*/*")) },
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

    val currentNotice = notice
    if (currentNotice != null) {
        AlertDialog(
            onDismissRequest = { notice = null },
            containerColor = colors.surface,
            titleContentColor = colors.onBackground,
            textContentColor = colors.onSurfaceVariant,
            title = {
                Text(text = currentNotice.title, style = AppTypography.titleLarge)
            },
            text = {
                Text(text = currentNotice.message, style = AppTypography.bodyMedium)
            },
            confirmButton = {
                TextButton(onClick = { notice = null }) {
                    Text(text = "Понятно", style = AppTypography.labelLarge, color = colors.primary)
                }
            },
        )
    }
}

/// Сообщение пользователю после экспорта или импорта.
private data class SettingsNotice(
    val title: String,
    val message: String,
)

/// Сохраняет JSON во временный файл и открывает системное меню «Поделиться».
/// Возвращает сообщение об ошибке или null, если меню открылось.
private fun shareTransferFile(context: Context, json: String): SettingsNotice? {
    return try {
        val directory = File(context.cacheDir, "transfer").apply { mkdirs() }
        // Старые выгрузки не копим: в папке всегда только свежий файл.
        directory.listFiles()?.forEach { it.delete() }
        val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val file = File(directory, "BusSeats-автобусы-$stamp.json")
        file.writeText(json, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Автобусы BusSeats")
            putExtra(Intent.EXTRA_TEXT, "Файл с автобусами BusSeats")
            clipData = ClipData.newUri(context.contentResolver, "Автобусы BusSeats", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "Отправить файл автобусов").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
        null
    } catch (_: ActivityNotFoundException) {
        SettingsNotice(
            title = "Передача данных",
            message = "На телефоне не нашлось приложения, которому можно отправить файл.",
        )
    } catch (_: Exception) {
        SettingsNotice(
            title = "Передача данных",
            message = "Не удалось подготовить файл для отправки.",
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

/// Размеры цветового круга: кольцо, ширина кольца и маркер выбранного оттенка.
private val WheelSize = 236.dp
private val WheelRingWidth = 30.dp
private val WheelMarkerSize = 36.dp

/// Выбор акцента цветовым кругом: любой оттенок, палитра подстраивается сразу.
@Composable
private fun ColumnScope.accentSection(
    accentHue: Float,
    onAccentHueChange: (Float) -> Unit,
) {
    val colors = LocalAppColors.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppMetrics.itemSpacing),
    ) {
        SectionTitle("Цветовая схема")

        SettingsCard {
            AccentColorWheelCard(
                hue = accentHue,
                onHueChange = onAccentHueChange,
            )
        }

        Text(
            text = "Проведите пальцем по кругу и выберите любой акцент. Вместе с ним подстраиваются фон, карточки и цвет надписей. Выбор сохраняется на телефоне.",
            style = AppTypography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

/// Карточка выбора акцента: цветовое кольцо с маркером и живое превью палитры.
@Composable
private fun AccentColorWheelCard(
    hue: Float,
    onHueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val normalizedHue = AccentColor.normalized(hue)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AccentColorWheel(
            hue = normalizedHue,
            onHueChange = onHueChange,
            modifier = Modifier.size(WheelSize),
        )
        PalettePreview(hue = normalizedHue)
    }
}

/// Цветовое кольцо (красный сверху, дальше по часовой стрелке) с маркером оттенка.
/// Оттенок меняется и при касании, и при перетаскивании пальца по кольцу.
@Composable
private fun AccentColorWheel(
    hue: Float,
    onHueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnHueChange by rememberUpdatedState(onHueChange)
    val title = AccentColor.title(hue)
    val ringWidthPx = with(LocalDensity.current) { WheelRingWidth.toPx() }
    val markerRadiusPx = with(LocalDensity.current) { WheelMarkerSize.toPx() / 2f }
    val innerMarkerRadiusPx = with(LocalDensity.current) { (WheelMarkerSize - 12.dp).toPx() / 2f }

    Canvas(
        modifier = modifier
            .semantics {
                contentDescription = "Цветовой круг"
                stateDescription = "$title, оттенок ${hue.roundToInt()}°"
                customActions = listOf(
                    CustomAccessibilityAction("Следующий оттенок") {
                        currentOnHueChange(AccentColor.normalized(hue + 10f))
                        true
                    },
                    CustomAccessibilityAction("Предыдущий оттенок") {
                        currentOnHueChange(AccentColor.normalized(hue - 10f))
                        true
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val center = Offset(size.width / 2f, size.height / 2f)
                    updateHueFromPoint(down.position, center) { currentOnHueChange(it) }
                    down.consume()
                    drag(down.id) { change ->
                        updateHueFromPoint(change.position, center) { currentOnHueChange(it) }
                        change.consume()
                    }
                }
            },
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = (size.minDimension - ringWidthPx) / 2f

        // Кольцо из цветных сегментов: красный сверху, дальше по часовой стрелке.
        val segments = 180
        val step = 360f / segments
        for (index in 0 until segments) {
            val segmentHue = index * step
            drawArc(
                color = AccentColor.wheelColor(segmentHue),
                startAngle = segmentHue - 90f - 0.9f,
                sweepAngle = step + 1.8f,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = ringWidthPx + 1.5f, cap = StrokeCap.Butt),
            )
        }

        // Маркер выбранного оттенка: лёгкая тень, белый ободок и цветной центр.
        val angle = Math.toRadians((hue - 90f).toDouble())
        val marker = Offset(
            x = center.x + radius * cos(angle).toFloat(),
            y = center.y + radius * sin(angle).toFloat(),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.28f),
            radius = markerRadiusPx,
            center = marker + Offset(0f, 2f),
        )
        drawCircle(color = Color.White, radius = markerRadiusPx, center = marker)
        drawCircle(
            color = AccentColor.wheelColor(hue),
            radius = innerMarkerRadiusPx,
            center = marker,
        )
    }
}

/// Переводит точку касания в оттенок: 0° — сверху, дальше по часовой стрелке.
private fun updateHueFromPoint(
    point: Offset,
    center: Offset,
    onHueChange: (Float) -> Unit,
) {
    val dx = point.x - center.x
    val dy = point.y - center.y
    // Совсем рядом с центром направление не определить — не дёргаем оттенок.
    if (dx * dx + dy * dy < 25f) return
    val degrees = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
    onHueChange(AccentColor.normalized(degrees + 90f))
}

/// Живое превью палитры: мини-макет экрана, название оттенка и HEX основного цвета.
@Composable
private fun PalettePreview(hue: Float) {
    val colors = LocalAppColors.current
    val isDark = colors.background.luminance() < 0.5f
    val isAmoled = isDark && colors.background == Color.Black
    val sample = appColorsFor(hue = hue, darkTheme = isDark, amoled = isAmoled)
    val title = AccentColor.title(hue)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceContainer.copy(alpha = 0.7f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Мини-макет экрана: фон, карточка и кружок акцента.
        Box(
            modifier = Modifier
                .size(width = 56.dp, height = 44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(sample.background)
                .border(1.dp, colors.onSurfaceVariant.copy(alpha = 0.22f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(width = 36.dp, height = 28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(sample.surface),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(sample.primary),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "Акцент: $title",
                style = AppTypography.titleMedium,
                color = colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = String.format(
                    Locale.US,
                    "Оттенок %d° · %s",
                    hue.roundToInt(),
                    sample.primary.toHexString(),
                ),
                style = AppTypography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
        }

        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(sample.primary)
                .border(1.dp, colors.onSurfaceVariant.copy(alpha = 0.2f), CircleShape),
        )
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

// MARK: - Раздел «Передача данных»

@Composable
private fun ColumnScope.transferSection(
    onShare: () -> Unit,
    onImport: () -> Unit,
) {
    val colors = LocalAppColors.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppMetrics.itemSpacing),
    ) {
        SectionTitle("Передача данных")

        SettingsCard {
            TransferActionRow(
                iconRes = R.drawable.ic_share,
                title = "Поделиться файлом",
                subtitle = "Отправить свои автобусы другу",
                onClick = onShare,
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = colors.onSurfaceVariant.copy(alpha = 0.16f),
            )
            TransferActionRow(
                iconRes = R.drawable.ic_import,
                title = "Импортировать из файла",
                subtitle = "Выбрать нужные автобусы и подтвердить замену",
                onClick = onImport,
            )
        }

        Text(
            text = "Файл с вашими автобусами и изменёнными схемами можно передать через Telegram, WhatsApp или другим способом. Получатель откроет его в BusSeats и сам выберет, какие автобусы добавить.",
            style = AppTypography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

/// Строка действия в разделе «Передача данных»: иконка, название, подпись и стрелка.
@Composable
private fun TransferActionRow(
    iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = LocalAppColors.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = title, onClick = onClick)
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
                painter = painterResource(iconRes),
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
                text = title,
                style = AppTypography.titleMedium,
                color = colors.onBackground,
            )
            Text(
                text = subtitle,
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
