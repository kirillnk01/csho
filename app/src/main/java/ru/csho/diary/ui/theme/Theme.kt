package ru.csho.diary.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.csho.diary.domain.model.AppSettings

val LocalWallpaper = staticCompositionLocalOf { WallpaperStyle() }

/** Радиус карточек эталона: 16, 28 или 40 dp. */
val LocalCorner = compositionLocalOf { 28.dp }

/**
 * Форма плашек оценок. По умолчанию — «печенька», как в эталоне.
 * В «Оформлении» можно выбрать круг или скруглённый квадрат.
 */
val LocalGradeShape = staticCompositionLocalOf<Shape> { WaveShape(petals = 8, amp = 0.10) }

fun gradeShape(style: Int): Shape = when (style) {
    0 -> CircleShape
    1 -> RoundedCornerShape(16.dp)
    else -> WaveShape(petals = 8, amp = 0.10)
}

fun cornerDp(style: Int): Dp = when (style) {
    0 -> 16.dp
    2 -> 40.dp
    else -> 28.dp
}

data class WallpaperStyle(
    val uri: String = "",
    val blur: Int = 12,
    val dim: Int = 20,
)

/**
 * Собирает Material 3 тему по правилам эталона:
 * 1. динамическая палитра Android 12+ (если включена);
 * 2. одна из 11 явных палитр эталона;
 * 3. AMOLED-вариант тёмной схемы;
 * 4. формы 16/28/40 dp и базовая типографика M3.
 */
@Composable
fun CshoTheme(
    settings: AppSettings,
    content: @Composable () -> Unit,
) {
    val dark = when (settings.themeMode) {
        1 -> true
        2 -> false
        else -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val dynamic = settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val amoled = settings.amoled && dark
    val scheme = when {
        dynamic && dark -> dynamicDarkColorScheme(context)
        dynamic -> dynamicLightColorScheme(context)
        else -> appColorScheme(settings.accentSeed, dark, amoled)
    }

    val typography = appTypography(settings.fontStyle)

    CompositionLocalProvider(
        LocalWallpaper provides WallpaperStyle(
            uri = if (settings.wallpaperUri.isNotBlank()) settings.wallpaperUri else "",
            blur = settings.wallpaperBlur,
            dim = settings.wallpaperDim,
        ),
        LocalCorner provides cornerDp(settings.cornerStyle),
        LocalGradeShape provides gradeShape(settings.gradeShape),
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            shapes = appShapes(settings.cornerStyle),
        ) {
            // Корневой провайдер контентных цветов: экраны строятся на прозрачных
            // Scaffold/Box без Surface, поэтому без этого значения локальный
            // contentColor остаётся чёрным и ломает тёмную тему.
            CompositionLocalProvider(
                LocalContentColor provides scheme.onBackground,
                LocalTextStyle provides typography.bodyMedium,
            ) {
                content()
            }
        }
    }
}
