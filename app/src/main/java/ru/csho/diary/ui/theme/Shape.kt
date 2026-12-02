package ru.csho.diary.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Единая система форм: большие карточки — extraLarge (16 / 28 / 40 dp из
 * «Оформления»), внутренние элементы — large (16 dp), чипы и кнопки —
 * пилюли, иконки — круги.
 */
fun appShapes(style: Int): Shapes {
    val large = cornerDp(style)
    return Shapes(
        extraSmall = RoundedCornerShape(12.dp),
        small = RoundedCornerShape(16.dp),
        medium = RoundedCornerShape(20.dp),
        // Внутренние элементы: 16 dp. Большие карточки: extraLarge.
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(large),
    )
}

/** Кнопки и чипы-«пилюли». */
val Shapes.pill: Shape get() = CircleShape

/** Круглые бейджи оценок и аватары. */
val Shapes.badge: Shape get() = CircleShape

/** Иконка внутри карточки: в эталоне это круг, а не квадрат. */
val Shapes.iconBox: Shape get() = CircleShape
