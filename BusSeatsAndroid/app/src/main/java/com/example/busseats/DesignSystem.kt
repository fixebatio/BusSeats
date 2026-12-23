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

/// Цветовая схема (акцент): меняет основной цвет, фон, карточки и надписи.
enum class AccentPalette(val id: String, val title: String, val description: String) {
    Blue("blue", "Синий", "Классический синий акцент"),
    Green("green", "Зелёный", "Свежий зелёный акцент"),
    Teal("teal", "Бирюзовый", "Спокойный бирюзовый акцент"),
    Violet("violet", "Фиолетовый", "Выразительный фиолетовый акцент"),
    Orange("orange", "Оранжевый", "Тёплый оранжевый акцент"),
    Rose("rose", "Розовый", "Мягкий розовый акцент");

    /// Палитра для выбранной темы и схемы (светлая, тёмная, AMOLED).
    fun colors(darkTheme: Boolean, amoled: Boolean = false): AppColors {
        if (this == Blue) {
            return when {
                amoled -> AppColors.Amoled
                darkTheme -> AppColors.Dark
                else -> AppColors.Light
            }
        }
        return if (darkTheme) darkColors(amoled) else lightColors()
    }

    /// Цвета миниатюры палитры для списка выбора: фон, акцент и цвет текста.
    fun previewColors(darkTheme: Boolean): Triple<Color, Color, Color> {
        val sample = colors(darkTheme = darkTheme, amoled = false)
        return Triple(sample.background, sample.primary, sample.onBackground)
    }

    private fun lightColors(): AppColors = when (this) {
        Green -> lightPalette(
            0xFFF3F8F3, 0xFFFFFFFF, 0xFFE4F0E6, 0xFF1E7E34, 0xFFFFFFFF, 0xFF1B2A1D, 0xFF566B59,
        )
        Teal -> lightPalette(
            0xFFF2F8F8, 0xFFFFFFFF, 0xFFE1F0F0, 0xFF00796B, 0xFFFFFFFF, 0xFF182A2A, 0xFF516869,
        )
        Violet -> lightPalette(
            0xFFF6F4FB, 0xFFFFFFFF, 0xFFEAE5F5, 0xFF6741D9, 0xFFFFFFFF, 0xFF211B2E, 0xFF635B75,
        )
        Orange -> lightPalette(
            0xFFFBF6F1, 0xFFFFFFFF, 0xFFF3E8DC, 0xFFB45309, 0xFFFFFFFF, 0xFF2C2016, 0xFF6E5D4F,
        )
        Rose -> lightPalette(
            0xFFFBF4F6, 0xFFFFFFFF, 0xFFF4E4E9, 0xFFB8285C, 0xFFFFFFFF, 0xFF2C1B21, 0xFF6E5760,
        )
        else -> AppColors.Light
    }

    private fun darkColors(amoled: Boolean): AppColors = when (this) {
        Green -> darkPalette(
            amoled, 0xFF0F1511, 0xFF18211A, 0xFF243128, 0xFF7DD68C, 0xFF0B2B12, 0xFFE4EFE5,
            0xFF9BB09D, 0xFF0A110B, 0xFF142018,
        )
        Teal -> darkPalette(
            amoled, 0xFF0D1515, 0xFF162121, 0xFF213030, 0xFF5FD6C6, 0xFF003731, 0xFFDFF1EF,
            0xFF94B2AF, 0xFF081111, 0xFF122020,
        )
        Violet -> darkPalette(
            amoled, 0xFF121019, 0xFF1B1726, 0xFF282236, 0xFFB79CFF, 0xFF2A1660, 0xFFEAE4F5,
            0xFFA79FB8, 0xFF0C0914, 0xFF181322,
        )
        Orange -> darkPalette(
            amoled, 0xFF17120D, 0xFF221A13, 0xFF32271D, 0xFFFFB870, 0xFF4A2800, 0xFFF3E7DA,
            0xFFBFAE9D, 0xFF120C07, 0xFF20170F,
        )
        Rose -> darkPalette(
            amoled, 0xFF171013, 0xFF22171B, 0xFF32232A, 0xFFFF9CB8, 0xFF5A1130, 0xFFF3E3E8,
            0xFFBFA6AF, 0xFF120A0E, 0xFF20141A,
        )
        else -> AppColors.Dark
    }

    private fun lightPalette(
        background: Long,
        surface: Long,
        surfaceContainer: Long,
        primary: Long,
        onPrimary: Long,
        onBackground: Long,
        onSurfaceVariant: Long,
    ): AppColors = AppColors(
        background = Color(background),
        surface = Color(surface),
        surfaceContainer = Color(surfaceContainer),
        primary = Color(primary),
        onPrimary = Color(onPrimary),
        onBackground = Color(onBackground),
        onSurfaceVariant = Color(onSurfaceVariant),
        success = Color(0xFF1E8E3E),
        error = Color(0xFFD93025),
        cardShadow = Color(0x14000000),
    )

    private fun darkPalette(
        amoled: Boolean,
        darkBackground: Long,
        darkSurface: Long,
        darkContainer: Long,
        primary: Long,
        onPrimary: Long,
        onBackground: Long,
        onSurfaceVariant: Long,
        amoledSurface: Long,
        amoledContainer: Long,
    ): AppColors = AppColors(
        background = Color(if (amoled) 0xFF000000 else darkBackground),
        surface = Color(if (amoled) amoledSurface else darkSurface),
        surfaceContainer = Color(if (amoled) amoledContainer else darkContainer),
        primary = Color(primary),
        onPrimary = Color(onPrimary),
        onBackground = Color(onBackground),
        onSurfaceVariant = Color(onSurfaceVariant),
        success = Color(0xFF81C995),
        error = Color(0xFFF28B82),
        cardShadow = Color(0x14000000),
    )

    companion object {
        /// Восстанавливает цветовую схему по строковому ключу из настроек; неизвестное значение — синяя.
        fun fromId(id: String?): AccentPalette = entries.firstOrNull { it.id == id } ?: Blue
    }
}

/// Тема BusSeats: передаёт палитру и базовую схему Material 3.
/// [amoled] включает чёрную AMOLED-палитру (всегда тёмная, фон #000000).
/// [palette] выбирает цветовую схему (акцент, фон, надписи).
@Composable
fun BusSeatsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoled: Boolean = false,
    palette: AccentPalette = AccentPalette.Blue,
    content: @Composable () -> Unit,
) {
    val isDark = amoled || darkTheme
    val colors = palette.colors(darkTheme = darkTheme, amoled = amoled)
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
