package ru.csho.diary.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Единая система форм эталона: большие карточки — extraLarge (16 / 28 / 40 dp
 * из «Оформления»), внутренние элементы — large, чипы и кнопки — пилюли,
 * иконки — круги.
 */
fun appShapes(style: Int): Shapes {
    val large = cornerDp(style)
    return Shapes(
        extraSmall = RoundedCornerShape(12.dp),
        small = RoundedCornerShape(18.dp),
        medium = RoundedCornerShape(24.dp),
        // Внутренние элементы: 18 dp. Большие карточки: extraLarge.
        large = RoundedCornerShape(18.dp),
        extraLarge = RoundedCornerShape(large),
    )
}

/** Кнопки и чипы-«пилюли». */
val Shapes.pill: Shape get() = CircleShape

/** Круглые бейджи оценок и аватары. */
val Shapes.badge: Shape get() = CircleShape

/** Иконка внутри карточки: скруглённый квадрат M3. */
val Shapes.iconBox: Shape get() = RoundedCornerShape(14.dp)

/** Форма «пузыря» для плавающих панелей и шторок эталона. */
val BubbleShape: Shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp, bottomEnd = 32.dp, bottomStart = 8.dp)
