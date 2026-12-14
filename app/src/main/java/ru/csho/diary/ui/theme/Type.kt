package ru.csho.diary.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Типографика эталона Material 3 Expressive: крупные тяжёлые заголовки с
 * плотным трекингом (как «10:30 AM» и «Your Mix» на референсах), спокойный
 * основной текст и подписи в label.
 *
 * Настройка шрифта сохранена совместимой: она меняет только семейство,
 * не ломая базовую шкалу M3.
 */
fun appTypography(style: Int): Typography {
    val base = baseTypography()
    val family = when (style) {
        1 -> FontFamily.Serif
        2 -> FontFamily.Monospace
        else -> null
    }
    val typed = if (family == null) base else base.withFamily(family)
    return if (style == 3) typed.withComfortableSpacing() else typed
}

private fun baseTypography(): Typography {
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.copy(
            fontSize = 56.sp,
            lineHeight = 60.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-1.5).sp,
        ),
        displayMedium = base.displayMedium.copy(
            fontSize = 45.sp,
            lineHeight = 50.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-1.2).sp,
        ),
        displaySmall = base.displaySmall.copy(
            fontSize = 36.sp,
            lineHeight = 42.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.8).sp,
        ),
        headlineLarge = base.headlineLarge.copy(
            fontSize = 32.sp,
            lineHeight = 38.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.6).sp,
        ),
        headlineMedium = base.headlineMedium.copy(
            fontSize = 28.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
        ),
        headlineSmall = base.headlineSmall.copy(
            fontSize = 24.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
        ),
        titleLarge = base.titleLarge.copy(
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.1).sp,
        ),
        titleMedium = base.titleMedium.copy(
            fontSize = 17.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        titleSmall = base.titleSmall.copy(
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        bodyLarge = base.bodyLarge.copy(fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = base.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = base.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
        labelLarge = base.labelLarge.copy(
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.sp,
        ),
        labelMedium = base.labelMedium.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
        labelSmall = base.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
    )
}

private fun Typography.withFamily(family: FontFamily): Typography = Typography(
    displayLarge = displayLarge.copy(fontFamily = family),
    displayMedium = displayMedium.copy(fontFamily = family),
    displaySmall = displaySmall.copy(fontFamily = family),
    headlineLarge = headlineLarge.copy(fontFamily = family),
    headlineMedium = headlineMedium.copy(fontFamily = family),
    headlineSmall = headlineSmall.copy(fontFamily = family),
    titleLarge = titleLarge.copy(fontFamily = family),
    titleMedium = titleMedium.copy(fontFamily = family),
    titleSmall = titleSmall.copy(fontFamily = family),
    bodyLarge = bodyLarge.copy(fontFamily = family),
    bodyMedium = bodyMedium.copy(fontFamily = family),
    bodySmall = bodySmall.copy(fontFamily = family),
    labelLarge = labelLarge.copy(fontFamily = family),
    labelMedium = labelMedium.copy(fontFamily = family),
    labelSmall = labelSmall.copy(fontFamily = family),
)

private fun Typography.withComfortableSpacing(): Typography = copy(
    bodyLarge = bodyLarge.copy(lineHeight = 26.sp, letterSpacing = 0.3.sp),
    bodyMedium = bodyMedium.copy(lineHeight = 23.sp, letterSpacing = 0.2.sp),
    bodySmall = bodySmall.copy(lineHeight = 19.sp, letterSpacing = 0.2.sp),
    titleLarge = titleLarge.copy(letterSpacing = 0.2.sp),
    titleMedium = titleMedium.copy(letterSpacing = 0.15.sp),
)

val MonoText = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Medium,
    letterSpacing = 0.sp,
)

/**
 * Крупные цифры с референсов (таймеры, время урока, средний балл).
 * Нарочито тяжёлые и плотные, чтобы читались как «10:30» и «36.50».
 */
val NumeralsDisplay = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.Black,
    fontSize = 40.sp,
    lineHeight = 42.sp,
    letterSpacing = (-1.4).sp,
)

val NumeralsMedium = TextStyle(
    fontFamily = FontFamily.SansSerif,
    fontWeight = FontWeight.ExtraBold,
    fontSize = 26.sp,
    lineHeight = 28.sp,
    letterSpacing = (-0.8).sp,
)
