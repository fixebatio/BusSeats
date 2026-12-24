package com.example.busseats.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.busseats.AppMetrics
import com.example.busseats.AppTypography
import com.example.busseats.LocalAppColors
import com.example.busseats.PrimaryButton
import com.example.busseats.R
import com.example.busseats.data.TransferBus
import com.example.busseats.data.TransferCandidate

/**
 * Экран выбора автобусов из файла: новые можно отметить для добавления,
 * для совпадающих с уже имеющимися — выбрать «Заменить мою» или «Оставить мою».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportBusesScreen(
    candidates: List<TransferCandidate>,
    onCancel: () -> Unit,
    onApply: (List<TransferBus>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    var selectedNew by remember(candidates) {
        mutableStateOf(candidates.filter { it.isNew }.map { it.id }.toSet())
    }
    var replaceConflicts by remember(candidates) { mutableStateOf(emptySet<Int>()) }

    val chosen = candidates.filter { candidate ->
        (candidate.isNew && candidate.id in selectedNew) ||
            (candidate.isConflict && candidate.id in replaceConflicts)
    }

    BackHandler(onBack = onCancel)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = colors.background,
        contentColor = colors.onBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Автобусы из файла",
                        style = AppTypography.titleMedium,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onCancel) {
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
            verticalArrangement = Arrangement.spacedBy(AppMetrics.itemSpacing),
        ) {
            Text(
                text = "В файле автобусов: ${candidates.size}. Отметьте, какие добавить в справочник. Если автобус уже есть, схема не заменится без вашего подтверждения.",
                style = AppTypography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            candidates.forEach { candidate ->
                key(candidate.id) {
                    TransferCandidateCard(
                        candidate = candidate,
                        newSelected = candidate.id in selectedNew,
                        replaceSelected = candidate.id in replaceConflicts,
                        onToggleNew = { checked ->
                            selectedNew = if (checked) selectedNew + candidate.id else selectedNew - candidate.id
                        },
                        onChooseReplace = { replaceConflicts = replaceConflicts + candidate.id },
                        onChooseKeep = { replaceConflicts = replaceConflicts - candidate.id },
                    )
                }
            }

            PrimaryButton(
                text = if (chosen.isEmpty()) "Выберите автобусы" else "Импортировать: ${chosen.size}",
                onClick = {
                    if (chosen.isNotEmpty()) onApply(chosen.map { it.bus })
                },
                enabled = chosen.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            )
        }
    }
}

/// Карточка автобуса из файла: новый, уже есть или совпадает с другим по названию и номеру.
@Composable
private fun TransferCandidateCard(
    candidate: TransferCandidate,
    newSelected: Boolean,
    replaceSelected: Boolean,
    onToggleNew: (Boolean) -> Unit,
    onChooseReplace: () -> Unit,
    onChooseKeep: () -> Unit,
) {
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(AppMetrics.cardCornerRadius)
    val bus = candidate.bus

    when {
        candidate.isNew -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface)
                .toggleable(value = newSelected, role = Role.Checkbox, onValueChange = onToggleNew)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CheckBoxMark(checked = newSelected)
            BusSummary(bus = bus, modifier = Modifier.weight(1f))
            StatusBadge(text = "Новый", color = colors.primary)
        }

        candidate.identical -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = bus.title,
                    style = AppTypography.titleMedium,
                    color = colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Мест: ${bus.seatCount} · схема совпадает с вашей",
                    style = AppTypography.bodyMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            StatusBadge(text = "Уже есть", color = colors.onSurfaceVariant)
        }

        else -> Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = bus.title,
                        style = AppTypography.titleMedium,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Мест: ${bus.seatCount} · у вас уже есть, но схема отличается",
                        style = AppTypography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                StatusBadge(text = "Совпадает", color = colors.error)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoiceChip(
                    text = "Заменить мою",
                    selected = replaceSelected,
                    onClick = onChooseReplace,
                    modifier = Modifier.weight(1f),
                )
                ChoiceChip(
                    text = "Оставить мою",
                    selected = !replaceSelected,
                    onClick = onChooseKeep,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

/// Название автобуса и число мест.
@Composable
private fun BusSummary(bus: TransferBus, modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = bus.title,
            style = AppTypography.titleMedium,
            color = colors.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "Мест: ${bus.seatCount}",
            style = AppTypography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
    }
}

/// Квадратный флажок выбора автобуса.
@Composable
private fun CheckBoxMark(checked: Boolean) {
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(7.dp)

    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(shape)
            .background(if (checked) colors.primary else Color.Transparent)
            .border(2.dp, if (checked) colors.primary else colors.onSurfaceVariant, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = colors.onPrimary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/// Маленькая плашка статуса автобуса: «Новый», «Уже есть», «Совпадает».
@Composable
private fun StatusBadge(text: String, color: Color) {
    Text(
        text = text,
        style = AppTypography.labelLarge,
        color = color,
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/// Переключатель из двух вариантов для совпадающего автобуса.
@Composable
private fun ChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colors.primary else colors.surfaceContainer)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = AppTypography.labelLarge,
            color = if (selected) colors.onPrimary else colors.onBackground,
            maxLines = 1,
        )
    }
}
