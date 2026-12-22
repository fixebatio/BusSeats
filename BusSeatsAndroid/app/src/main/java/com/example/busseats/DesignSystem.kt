package com.example.busseats

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// MARK: - Цвета

/// Палитра Material 3 для светлой и тёмной темы.
data class AppColors(
    val background: Color,
    val surface: Color,
    val surfaceContainer: Color,
    val primary: Color,
    val onPrimary: Color,
    val onBackground: Color,
    val onSurfaceVariant: Color,
    val success: Color,
    val error: Color,
    /// Мягкая тень только для карточек.
    val cardShadow: Color,
) {
    companion object {
        val Light = AppColors(
            background = Color(0xFFF8F9FA),
            surface = Color(0xFFFFFFFF),
            surfaceContainer = Color(0xFFEEF0F3),
            primary = Color(0xFF1A73E8),
            onPrimary = Color(0xFFFFFFFF),
            onBackground = Color(0xFF1F1F1F),
            onSurfaceVariant = Color(0xFF5F6368),
            success = Color(0xFF1E8E3E),
            error = Color(0xFFD93025),
            cardShadow = Color(0x14000000),
        )

        val Dark = AppColors(
            background = Color(0xFF121212),
            surface = Color(0xFF1E1E1E),
            surfaceContainer = Color(0xFF2A2A2A),
            primary = Color(0xFF8AB4F8),
            onPrimary = Color(0xFF0B2B57),
            onBackground = Color(0xFFE8EAED),
            onSurfaceVariant = Color(0xFF9AA0A6),
            success = Color(0xFF81C995),
            error = Color(0xFFF28B82),
            cardShadow = Color(0x14000000),
        )

        /// Тёмная палитра для AMOLED-экранов: чистый чёрный фон (#000000) и приподнятые карточки.
        val Amoled = AppColors(
            background = Color(0xFF000000),
            surface = Color(0xFF0E0E10),
            surfaceContainer = Color(0xFF1C1C1F),
            primary = Color(0xFF8AB4F8),
            onPrimary = Color(0xFF0B2B57),
            onBackground = Color(0xFFE8EAED),
            onSurfaceVariant = Color(0xFF9AA0A6),
            success = Color(0xFF81C995),
            error = Color(0xFFF28B82),
            cardShadow = Color(0x14000000),
        )
    }
}

/// Текущая палитра приложения для светлой или тёмной темы.
val LocalAppColors = staticCompositionLocalOf { AppColors.Light }

/// Тема BusSeats: передаёт палитру и базовую схему Material 3.
/// [amoled] включает чёрную AMOLED-палитру (всегда тёмная, фон #000000).
@Composable
fun BusSeatsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoled: Boolean = false,
    content: @Composable () -> Unit,
) {
    val isDark = amoled || darkTheme
    val colors = when {
        amoled -> AppColors.Amoled
        darkTheme -> AppColors.Dark
        else -> AppColors.Light
    }
    val materialColors = if (isDark) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            background = colors.background,
            onBackground = colors.onBackground,
            surface = colors.surface,
            onSurface = colors.onBackground,
            surfaceVariant = colors.surfaceContainer,
            onSurfaceVariant = colors.onSurfaceVariant,
            error = colors.error,
        )
    } else {
        lightColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            background = colors.background,
            onBackground = colors.onBackground,
            surface = colors.surface,
            onSurface = colors.onBackground,
            surfaceVariant = colors.surfaceContainer,
            onSurfaceVariant = colors.onSurfaceVariant,
            error = colors.error,
        )
    }

    CompositionLocalProvider(LocalAppColors provides colors) {
        MaterialTheme(colorScheme = materialColors, content = content)
    }
}

// MARK: - Типографика

/// Шкала шрифтов Material 3 на базе системного шрифта.
object AppTypography {
    val displaySmall = TextStyle(fontSize = 36.sp, lineHeight = 44.sp, fontWeight = FontWeight.Normal)
    val headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 36.sp, fontWeight = FontWeight.Normal)
    val titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Medium)
    val titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium)
    val bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal)
    val bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal)
    val labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
}

// MARK: - Метрики

/// Единые отступы, радиусы и размеры элементов.
object AppMetrics {
    val screenPadding = 16.dp
    val sectionSpacing = 24.dp
    val itemSpacing = 12.dp
    val fieldCornerRadius = 16.dp
    val buttonCornerRadius = 16.dp
    val cardCornerRadius = 28.dp
    val seatCornerRadius = 12.dp
    val buttonHeight = 52.dp
    val fieldMinHeight = 56.dp
    val seatSize = 44.dp
    val seatSpacing = 8.dp

    /// Высота мягкой тени карточек.
    val cardElevation = 6.dp
}

// MARK: - Общие элементы и стили нажатий

/// Лёгкое сжатие и затемнение при нажатии для основных кнопок и карточек.
@Composable
fun Modifier.pressable(
    interactionSource: MutableInteractionSource,
    onClick: () -> Unit,
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClickLabel: String? = null,
    pressScale: Float = 0.985f,
    pressAlpha: Float = 0.88f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressScale else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "pressScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (pressed) pressAlpha else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "pressAlpha",
    )

    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = if (enabled) alpha else 0.38f
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role,
            onClick = onClick,
        )
}

/// Основная кнопка («Найти»): заливка основным цветом, высота 52 и радиус 16.
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalAppColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(AppMetrics.buttonCornerRadius)

    Box(
        modifier = modifier
            .height(AppMetrics.buttonHeight)
            .pressable(
                interactionSource = interactionSource,
                onClick = onClick,
                onClickLabel = text,
            )
            .clip(shape)
            .background(colors.primary),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = AppTypography.labelLarge, color = colors.onPrimary)
    }
}

/// Тональная кнопка («Повторить», управление сеткой): мягкая подложка основного цвета.
@Composable
fun TonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = LocalAppColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(AppMetrics.buttonCornerRadius)

    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .pressable(
                interactionSource = interactionSource,
                onClick = onClick,
                enabled = enabled,
                onClickLabel = text,
            )
            .clip(shape)
            .background(colors.primary.copy(alpha = 0.12f))
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, style = AppTypography.labelLarge, color = colors.primary)
    }
}

/// Круглая или скруглённая подложка с иконкой автобуса.
@Composable
fun BusIconBadge(
    modifier: Modifier = Modifier,
    background: Color,
    tint: Color,
    shape: Shape = CircleShape,
    size: Dp = 48.dp,
    iconSize: Dp = 24.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_bus),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}
