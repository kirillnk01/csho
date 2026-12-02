package ru.csho.diary.ui.theme

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * Фигура в полярных координатах: радиус меняется по косинусу, получаются
 * выступы. `petals` — число выступов, `amp` — глубина (0 даёт круг).
 *
 * Перенесено из эталонного приложения: этой формой там рисуются
 * декоративные элементы фона и большие акцентные кнопки.
 */
class WaveShape(private val petals: Int, private val amp: Double) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rx = size.width / 2f
        val ry = size.height / 2f
        val path = Path()
        val steps = 240
        for (i in 0..steps) {
            val t = i.toDouble() / steps * 2 * PI
            val r = 1.0 - amp * (0.5 + 0.5 * cos(petals * t))
            val x = cx + (rx * r * cos(t)).toFloat()
            val y = cy + (ry * r * sin(t)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

/** Скруглённый квадрат-суперэллипс: |x|^p + |y|^p = 1. */
class SuperEllipseShape(private val p: Double) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rx = size.width / 2f
        val ry = size.height / 2f
        val path = Path()
        val steps = 240
        for (i in 0..steps) {
            val t = i.toDouble() / steps * 2 * PI
            val c = cos(t)
            val s = sin(t)
            val x = sign(c) * abs(c).pow(2.0 / p)
            val y = sign(s) * abs(s).pow(2.0 / p)
            val px = cx + (rx * x).toFloat()
            val py = cy + (ry * y).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        return Outline.Generic(path)
    }
}

/**
 * Compose-форма из `graphics-shapes`: нормализованный `RoundedPolygon`
 * (радиус 1, центр 0,0) масштабируется под размер компонента.
 * `percentage`=0 — печенька, 1 — цветок.
 */
class MorphPolygonShape(
    private val morph: Morph,
    private val percentage: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val matrix = Matrix().apply {
            scale(size.width / 2f, size.height / 2f)
            translate(1f, 1f)
        }
        val path = morph.toPath(percentage).asComposePath()
        path.transform(matrix)
        return Outline.Generic(path)
    }
}

/**
 * Пара фигур оценок Material 3 Expressive: «печенька» и «цветочек».
 *
 * Обе — шестилучевые звёзды с одинаковыми параметрами скругления, поэтому
 * у них совпадает число кубических сегментов (25) и `Morph` корректно
 * интерполирует контуры. `smoothing` намеренно равен 0: сглаживание
 * порождает разное количество сегментов у фигур, и Morph начинает
 * «съезжать» вместо честного перехода.
 */
object GradeShapeMorph {
    private const val ROUNDING = 0.12f
    private fun star(innerRadius: Float): RoundedPolygon = RoundedPolygon.star(
        numVerticesPerRadius = 6,
        innerRadius = innerRadius,
        rounding = CornerRounding(radius = ROUNDING, smoothing = 0f),
        innerRounding = CornerRounding(radius = ROUNDING, smoothing = 0f),
    )
    private val cookie: RoundedPolygon = star(innerRadius = 0.92f)
    private val flower: RoundedPolygon = star(innerRadius = 0.56f)
    val morph: Morph by lazy { Morph(start = cookie, end = flower) }
}

/**
 * Набор выразительных фигур эталона. Идентификаторы совпадают с эталоном,
 * поэтому настройка формы в «Оформлении» работает теми же значениями.
 */
object ExpressiveShapes {
    private val cookie = WaveShape(petals = 9, amp = 0.12)
    private val circle = WaveShape(petals = 1, amp = 0.0)
    private val squircle = SuperEllipseShape(p = 4.0)
    private val flower = WaveShape(petals = 6, amp = 0.22)

    fun byId(id: String): Shape = when (id) {
        "circle" -> circle
        "squircle" -> squircle
        "flower" -> flower
        "none" -> circle
        else -> cookie
    }

    val options = listOf(
        "cookie" to "Печенье",
        "flower" to "Цветок",
        "squircle" to "Квадрат",
        "circle" to "Круг",
        "none" to "Нет",
    )
}
