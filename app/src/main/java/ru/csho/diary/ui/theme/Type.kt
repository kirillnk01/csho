package ru.csho.diary.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Типографика эталона — это стандартная шкала Material 3 без самодельных
 * размеров и весов. Роль задаёт экран: displaySmall Bold для заголовка,
 * titleMedium для карточки, bodySmall для подписи, labelMedium для чипа.
 *
 * Настройка шрифта сохранена совместимой: она меняет только семейство,
 * не ломая базовую шкалу M3.
 */
fun appTypography(style: Int): Typography {
    val base = Typography()
    val family = when (style) {
        1 -> FontFamily.Serif
        2 -> FontFamily.Monospace
        else -> null
    }
    val typed = if (family == null) {
        base
    } else {
        Typography(
            displayLarge = base.displayLarge.copy(fontFamily = family),
            displayMedium = base.displayMedium.copy(fontFamily = family),
            displaySmall = base.displaySmall.copy(fontFamily = family),
            headlineLarge = base.headlineLarge.copy(fontFamily = family),
            headlineMedium = base.headlineMedium.copy(fontFamily = family),
            headlineSmall = base.headlineSmall.copy(fontFamily = family),
            titleLarge = base.titleLarge.copy(fontFamily = family),
            titleMedium = base.titleMedium.copy(fontFamily = family),
            titleSmall = base.titleSmall.copy(fontFamily = family),
            bodyLarge = base.bodyLarge.copy(fontFamily = family),
            bodyMedium = base.bodyMedium.copy(fontFamily = family),
            bodySmall = base.bodySmall.copy(fontFamily = family),
            labelLarge = base.labelLarge.copy(fontFamily = family),
            labelMedium = base.labelMedium.copy(fontFamily = family),
            labelSmall = base.labelSmall.copy(fontFamily = family),
        )
    }
    return if (style == 3) typed.withComfortableSpacing() else typed
}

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
