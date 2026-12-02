package ru.csho.diary.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Единая сетка отступов. Экраны не должны использовать произвольные значения:
 * 4 / 8 / 12 / 16 / 24 / 32 dp.
 */
object Spacing {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp

    /** Горизонтальный отступ контента экрана: «воздух» как на референсах. */
    val screen = 20.dp

    /** Внутренний отступ карточки. */
    val card = 20.dp

    /** Вертикальный отступ между секциями. */
    val section = xl
}

/** Размеры интерактивных элементов и иллюстраций. */
object Sizes {
    /** Минимальная область нажатия по гайдлайнам Material 3. */
    val minTouch = 48.dp
    val avatar = 44.dp
    val avatarLarge = 72.dp
    val iconSm = 16.dp
    val iconMd = 20.dp
    val iconLg = 24.dp
    val iconTile = 40.dp
    val iconTileLarge = 46.dp
    val buttonHeight = 52.dp
}
