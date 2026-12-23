package com.example.busseats.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.busseats.AppMetrics
import com.example.busseats.AppTypography
import com.example.busseats.BusIconBadge
import com.example.busseats.LocalAppColors
import com.example.busseats.R
import com.example.busseats.model.Bus

// MARK: - Экран схемы мест

/// Экран «Схема мест»: компактная шапка автобуса и большая карточка со схемой
/// или пустое состояние, если места ещё не заполнены.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeatMapScreen(
    bus: Bus,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val hasSeats = bus.seatCount > 0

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
        if (hasSeats) {
            PopulatedSeatMap(
                bus = bus,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
        } else {
            EmptySeatMap(
                bus = bus,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
        }
    }
}

// MARK: - Заполненная схема

@Composable
private fun PopulatedSeatMap(
    bus: Bus,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val view = LocalView.current

    // Ключ выбранного места «ряд:колонка» — переживает поворот экрана.
    var selectedKey by rememberSaveable(bus.id) { mutableStateOf<String?>(null) }
    val selectedLabel = seatLabelAt(bus.seats, selectedKey)

    Column(
        modifier = modifier.padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Компактная шапка: иконка автобуса, «марка, номер» и количество мест.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppMetrics.screenPadding),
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
                    text = bus.title,
                    style = AppTypography.titleLarge,
                    color = colors.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Мест: ${bus.seatCount}",
                    style = AppTypography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }

        // Большая карточка с прокручиваемой сеткой мест и плашкой выбранного места.
        SeatBoard(
            seats = bus.seats,
            selectedKey = selectedKey,
            selectedLabel = selectedLabel,
            onSeatClick = { row, column, _ ->
                selectedKey = "$row:$column"
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = AppMetrics.screenPadding)
                .padding(bottom = 16.dp),
        )
    }
}

/// Подпись места по ключу «ряд:колонка» или null, если место пустое/не найдено.
private fun seatLabelAt(seats: List<List<String>>, key: String?): String? {
    val parts = key?.split(":") ?: return null
    if (parts.size != 2) return null
    val row = parts[0].toIntOrNull() ?: return null
    val column = parts[1].toIntOrNull() ?: return null
    return seats.getOrNull(row)?.getOrNull(column)?.trim()?.takeIf { it.isNotEmpty() }
}

/// Карточка схемы: сетка мест прокручивается по горизонтали и вертикали,
/// а если помещается целиком — центрируется. Внизу плавно появляется плашка места.
@Composable
private fun SeatBoard(
    seats: List<List<String>>,
    selectedKey: String?,
    selectedLabel: String?,
    onSeatClick: (row: Int, column: Int, label: String) -> Unit,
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
                    .padding(horizontal = 20.dp)
                    .padding(top = 24.dp, bottom = 96.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                seats.forEachIndexed { rowIndex, row ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppMetrics.seatSpacing),
                    ) {
                        // Приглушённый номер ряда слева от мест.
                        Text(
                            text = (rowIndex + 1).toString(),
                            style = AppTypography.labelLarge.copy(
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(22.dp),
                        )

                        row.forEachIndexed { columnIndex, seat ->
                            SeatCell(
                                seat = seat,
                                selected = selectedKey == "$rowIndex:$columnIndex",
                                onClick = { onSeatClick(rowIndex, columnIndex, seat.trim()) },
                            )
                        }
                    }
                }
            }
        }

        // Крупная плашка выбранного места внизу карточки.
        AnimatedContent(
            targetState = selectedLabel,
            transitionSpec = {
                (slideInVertically { it / 2 } + fadeIn()) togetherWith
                    (slideOutVertically { it / 2 } + fadeOut())
            },
            label = "seatPlate",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) { label ->
            if (label != null) {
                SeatPlate(label = label)
            }
        }
    }
}

/// Одно место 44×44 dp или прозрачная пустышка-разделитель.
@Composable
private fun SeatCell(
    seat: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val label = seat.trim()

    if (label.isEmpty()) {
        // Прозрачная пустышка-разделитель: не нажимается и не озвучивается.
        Spacer(Modifier.size(AppMetrics.seatSize))
        return
    }

    val colors = LocalAppColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "seatScale",
    )
    val background by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.primary.copy(alpha = 0.09f),
        animationSpec = tween(durationMillis = 160),
        label = "seatBackground",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) colors.onPrimary else colors.onBackground,
        animationSpec = tween(durationMillis = 160),
        label = "seatContent",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.primary.copy(alpha = 0.32f),
        animationSpec = tween(durationMillis = 160),
        label = "seatBorder",
    )
    val shape = RoundedCornerShape(AppMetrics.seatCornerRadius)

    Box(
        modifier = Modifier
            .size(AppMetrics.seatSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(background)
            .border(width = 1.dp, color = borderColor, shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = "Выбрать место $label",
                onClick = onClick,
            )
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = AppTypography.labelLarge.copy(
                // Длинные подписи (до 6 символов, например «12АВС») чуть уменьшаем, чтобы не обрезались.
                fontSize = if (label.length > 3) 11.sp else 14.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}

/// Крупная плашка выбранного места: акцентная капсула с контрастной надписью.
@Composable
private fun SeatPlate(
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val shape = CircleShape

    Box(
        modifier = modifier
            .shadow(
                elevation = 10.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.28f),
                spotColor = Color.Black.copy(alpha = 0.28f),
            )
            .clip(shape)
            .background(colors.primary)
            .heightIn(min = 52.dp)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "Место $label",
            style = AppTypography.titleMedium.copy(
                fontSize = 18.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = colors.onPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// MARK: - Пустая схема

/// Заглушка, когда для автобуса ещё нет ни одного места.
@Composable
private fun EmptySeatMap(
    bus: Bus,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current

    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        BusIconBadge(
            background = colors.surfaceContainer,
            tint = colors.onSurfaceVariant,
            shape = CircleShape,
            size = 104.dp,
            iconSize = 44.dp,
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = bus.title,
                style = AppTypography.titleLarge,
                color = colors.onBackground,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Схема мест пока не заполнена",
                style = AppTypography.bodyLarge,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}
