package com.example.busseats.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.busseats.AppMetrics
import com.example.busseats.AppTypography
import com.example.busseats.BusIconBadge
import com.example.busseats.LocalAppColors
import com.example.busseats.PrimaryButton
import com.example.busseats.R
import com.example.busseats.model.Bus

// MARK: - Экран схемы мест

/// Экран «Схема мест»: заголовок автобуса и прокручиваемая схема или пустое состояние.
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
    // Номер места, для которого открыто крупное всплывающее окно.
    var selectedSeat by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier.padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Заголовок автобуса: «марка, номер» и количество мест.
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

        // Большая карточка с прокручиваемой схемой мест.
        SeatBoard(
            seats = bus.seats,
            onSeatClick = { seat ->
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                selectedSeat = seat
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = AppMetrics.screenPadding),
        )

        SeatLegend(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppMetrics.screenPadding)
                .padding(bottom = 16.dp),
        )
    }

    val shownSeat = selectedSeat
    if (shownSeat != null) {
        SeatPopup(
            seat = shownSeat,
            onDismiss = { selectedSeat = null },
        )
    }
}

/// Карточка схемы: стрелка «Перед автобуса», обозначения водителя и двери,
/// сетка мест. Схема прокручивается по горизонтали и вертикали, а если
/// помещается целиком — центрируется.
@Composable
private fun SeatBoard(
    seats: List<List<String>>,
    onSeatClick: (String) -> Unit,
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
        val columnCount = seats.maxOfOrNull { it.size } ?: 0
        val gridWidth = AppMetrics.seatSize * columnCount +
            AppMetrics.seatSpacing * maxOf(columnCount - 1, 0)
        val interiorWidth = maxOf(gridWidth, viewportWidth - 32.dp)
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
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            ) {
                FrontIndicator()

                Row(
                    modifier = Modifier.width(interiorWidth),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MarkerBadge(icon = R.drawable.ic_driver, title = "Водитель")
                    MarkerBadge(icon = R.drawable.ic_door, title = "Дверь")
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(AppMetrics.seatSpacing),
                ) {
                    seats.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(AppMetrics.seatSpacing)) {
                            row.forEach { seat ->
                                SeatCell(seat = seat, onClick = onSeatClick)
                            }
                        }
                    }
                }
            }
        }
    }
}

/// Стрелка «Перед автобуса» сверху схемы.
@Composable
private fun FrontIndicator() {
    val colors = LocalAppColors.current

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.primary.copy(alpha = 0.12f))
            .padding(horizontal = 14.dp, vertical = 7.dp)
            .semantics(mergeDescendants = true) { contentDescription = "Перед автобуса" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_arrow_up),
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = "Перед автобуса",
            style = AppTypography.labelLarge,
            color = colors.primary,
        )
    }
}

/// Обозначение водителя или двери на схеме.
@Composable
private fun MarkerBadge(
    icon: Int,
    title: String,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceContainer)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .semantics(mergeDescendants = true) { contentDescription = title },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(15.dp),
        )
        Text(
            text = title,
            style = AppTypography.labelLarge,
            color = colors.onSurfaceVariant,
        )
    }
}

/// Легенда схемы: залитая клетка — место, пунктирная — проход.
@Composable
private fun SeatLegend(modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current

    Row(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = "Обозначения: залитая клетка — место, пунктирная клетка — проход"
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colors.surfaceContainer),
            )
            Text(
                text = "Место",
                style = AppTypography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val outlineColor = colors.onSurfaceVariant.copy(alpha = 0.45f)
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .drawBehind {
                        drawRoundRect(
                            color = outlineColor,
                            cornerRadius = CornerRadius(6.dp.toPx()),
                            style = Stroke(
                                width = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 3f)),
                            ),
                        )
                    },
            )
            Text(
                text = "Проход",
                style = AppTypography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

/// Крупное всплывающее окно с номером места (открывается по нажатию на место).
@Composable
private fun SeatPopup(
    seat: String,
    onDismiss: () -> Unit,
) {
    val colors = LocalAppColors.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 28.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(colors.surface)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Место",
                style = AppTypography.bodyLarge,
                color = colors.onSurfaceVariant,
            )
            Text(
                text = seat,
                fontSize = 56.sp,
                lineHeight = 64.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            PrimaryButton(
                text = "Закрыть",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/// Одно место 44×44 dp или прозрачная пустышка-разделитель.
@Composable
private fun SeatCell(
    seat: String,
    onClick: (String) -> Unit,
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
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "seatScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (pressed) 0.68f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "seatAlpha",
    )
    val shape = RoundedCornerShape(AppMetrics.seatCornerRadius)

    Box(
        modifier = Modifier
            .size(AppMetrics.seatSize)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .clip(shape)
            .background(colors.surfaceContainer)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = "Показать номер места крупно",
                onClick = { onClick(label) },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = AppTypography.labelLarge,
            color = colors.onBackground,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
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
