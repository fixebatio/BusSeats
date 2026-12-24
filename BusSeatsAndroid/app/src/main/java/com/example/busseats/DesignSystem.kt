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
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

// MARK: - Цвета

/// Акцентный цвет приложения, заданный оттенком на цветовом круге (0…360°).
object AccentColor {
    /// Синий акцент по умолчанию (как в исходном оформлении).
    const val DEFAULT_HUE: Float = 217f

    /// Приводит оттенок к диапазону 0..<360.
    fun normalized(hue: Float): Float {
        val remainder = hue % 360f
        return if (remainder < 0f) remainder + 360f else remainder
    }

    /// Человеческое название оттенка для подписи в настройках и озвучивания.
    fun title(hue: Float): String {
        val value = normalized(hue)
        return when {
            value < 15f -> "Красный"
            value < 45f -> "Оранжевый"
            value < 70f -> "Жёлтый"
            value < 100f -> "Салатовый"
            value < 145f -> "Зелёный"
            value < 165f -> "Изумрудный"
            value < 195f -> "Бирюзовый"
            value < 225f -> "Голубой"
            value < 255f -> "Синий"
            value < 285f -> "Фиолетовый"
            value < 315f -> "Пурпурный"
            value < 345f -> "Розовый"
            else -> "Красный"
        }
    }

    /// Чистый цвет оттенка для кольца и маркера цветового круга (не зависит от темы).
    fun wheelColor(hue: Float): Color = Color.hsv(
        hue = normalized(hue),
        saturation = 0.82f,
        value = 0.95f,
    )
}

/// Цвет в модели HSL: из него собирается вся палитра для произвольного оттенка акцента.
private data class HSL(
    val hue: Float,
    val saturation: Float,
    val lightness: Float,
) {
    val rgb: Triple<Float, Float, Float>
        get() {
            val sector = AccentColor.normalized(hue) / 60f
            val chroma = (1f - abs(2f * lightness - 1f)) * saturation
            val second = chroma * (1f - abs(sector % 2f - 1f))
            val match = lightness - chroma / 2f
            val base: Triple<Float, Float, Float> = when {
                sector < 1f -> Triple(chroma, second, 0f)
                sector < 2f -> Triple(second, chroma, 0f)
                sector < 3f -> Triple(0f, chroma, second)
                sector < 4f -> Triple(0f, second, chroma)
                sector < 5f -> Triple(second, 0f, chroma)
                else -> Triple(chroma, 0f, second)
            }
            return Triple(
                min(1f, base.first + match),
                min(1f, base.second + match),
                min(1f, base.third + match),
            )
        }

    val color: Color
        get() {
            val (red, green, blue) = rgb
            return Color(red = red, green = green, blue = blue, alpha = 1f)
        }

    /// Относительная яркость по WCAG (0 — чёрный, 1 — белый).
    val luminance: Double
        get() {
            val (red, green, blue) = rgb
            fun linear(channel: Float): Double {
                val value = channel.toDouble()
                return if (value <= 0.03928) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
            }
            return 0.2126 * linear(red) + 0.7152 * linear(green) + 0.0722 * linear(blue)
        }

    companion object {
        /// Контраст между двумя цветами по WCAG (от 1 до 21).
        fun contrast(first: HSL, second: HSL): Double {
            val brighter = max(first.luminance, second.luminance)
            val darker = min(first.luminance, second.luminance)
            return (brighter + 0.05) / (darker + 0.05)
        }
    }
}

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
        /// Светлая палитра с синим акцентом по умолчанию.
        val Light = appColorsFor(AccentColor.DEFAULT_HUE, darkTheme = false)

        /// Тёмная палитра с синим акцентом по умолчанию.
        val Dark = appColorsFor(AccentColor.DEFAULT_HUE, darkTheme = true)

        /// Тёмная палитра для AMOLED-экранов: чистый чёрный фон (#000000) и приподнятые карточки.
        val Amoled = appColorsFor(AccentColor.DEFAULT_HUE, darkTheme = true, amoled = true)
    }
}

/// Текущая палитра приложения для светлой или тёмной темы.
val LocalAppColors = staticCompositionLocalOf { AppColors.Light }

/// Собирает палитру из оттенка акцента для светлой, тёмной или AMOLED-темы.
fun appColorsFor(
    hue: Float,
    darkTheme: Boolean,
    amoled: Boolean = false,
): AppColors {
    val baseHue = AccentColor.normalized(hue)

    if (!darkTheme && !amoled) {
        // Светлая тема: основной цвет затемняется, пока белый текст на нём не станет читаемым.
        val primary = readableLightPrimary(baseHue)
        return AppColors(
            background = HSL(baseHue, 0.45f, 0.965f).color,
            surface = Color(0xFFFFFFFF),
            surfaceContainer = HSL(baseHue, 0.38f, 0.92f).color,
            primary = primary.color,
            onPrimary = Color(0xFFFFFFFF),
            onBackground = HSL(baseHue, 0.25f, 0.12f).color,
            onSurfaceVariant = HSL(baseHue, 0.14f, 0.40f).color,
            success = Color(0xFF1E8E3E),
            error = Color(0xFFD93025),
            cardShadow = Color(0x14000000),
        )
    }

    // Тёмная и AMOLED-тема: светлый пастельный акцент и тёмный текст на нём.
    val primary = HSL(baseHue, 0.78f, 0.72f)
    var onPrimary = HSL(baseHue, 0.65f, 0.18f)
    if (HSL.contrast(primary, onPrimary) < 4.5) {
        onPrimary = HSL(baseHue, 0.65f, 0.10f)
    }
    return AppColors(
        background = if (amoled) Color(0xFF000000) else HSL(baseHue, 0.25f, 0.07f).color,
        surface = HSL(baseHue, 0.25f, if (amoled) 0.055f else 0.115f).color,
        surfaceContainer = HSL(baseHue, 0.22f, if (amoled) 0.105f else 0.18f).color,
        primary = primary.color,
        onPrimary = onPrimary.color,
        onBackground = HSL(baseHue, 0.35f, 0.92f).color,
        onSurfaceVariant = HSL(baseHue, 0.16f, 0.68f).color,
        success = Color(0xFF81C995),
        error = Color(0xFFF28B82),
        cardShadow = Color(0x14000000),
    )
}

/// Подбирает основной цвет для светлой темы с контрастом не ниже 4.6 к белому тексту.
private fun readableLightPrimary(hue: Float): HSL {
    val white = HSL(hue, 0f, 1f)
    var lightness = 0.42f
    var candidate = HSL(hue, 0.72f, lightness)
    while (HSL.contrast(candidate, white) < 4.6 && lightness > 0.16f) {
        lightness -= 0.01f
        candidate = HSL(hue, 0.72f, lightness)
    }
    return candidate
}

/// HEX-строка цвета в формате #RRGGBB (для подписи в настройках).
fun Color.toHexString(): String {
    val r = (red * 255f).roundToInt().coerceIn(0, 255)
    val g = (green * 255f).roundToInt().coerceIn(0, 255)
    val b = (blue * 255f).roundToInt().coerceIn(0, 255)
    return String.format(Locale.US, "#%02X%02X%02X", r, g, b)
}

/// Тема BusSeats: передаёт палитру и базовую схему Material 3.
/// [amoled] включает чёрную AMOLED-палитру (всегда тёмная, фон #000000).
/// [accentHue] задаёт оттенок акцента на цветовом круге (0…360°).
@Composable
fun BusSeatsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoled: Boolean = false,
    accentHue: Float = AccentColor.DEFAULT_HUE,
    content: @Composable () -> Unit,
) {
    val isDark = amoled || darkTheme
    val colors = appColorsFor(hue = accentHue, darkTheme = darkTheme, amoled = amoled)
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
    enabled: Boolean = true,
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
                enabled = enabled,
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
