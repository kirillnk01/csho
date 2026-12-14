package ru.csho.diary.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs

/**
 * Палитра эталона Material 3 Expressive.
 *
 * Взято с референсов: сиреневые поверхности, насыщенный фиолетовый акцент,
 * персиковый второй акцент и голубой третий. Цвета заданы явно, а не
 * вычисляются из одного сида: поэтому все поверхности остаются спокойными и
 * контрастными в любой теме.
 */
data class Palette(
    val id: String,
    val name: String,
    val swatch: Color,
    val primary: Color,
    val primaryContainer: Color,
    val secondary: Color,
    val tertiary: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onSurface: Color,
    val darkPrimary: Color,
)

object Palettes {
    val all: List<Palette> = listOf(
        Palette(
            id = "lavender", name = "Лаванда", swatch = Color(0xFFB57BFF),
            primary = Color(0xFF5E1FB8), primaryContainer = Color(0xFFD3B8FF),
            secondary = Color(0xFFFF9C8C), tertiary = Color(0xFF8FD3FF),
            background = Color(0xFFF1E8FF), surface = Color(0xFFFDFAFF),
            surfaceVariant = Color(0xFFE2D2FF), onSurface = Color(0xFF22103C),
            darkPrimary = Color(0xFFCDB4FF),
        ),
        Palette(
            id = "coral", name = "Коралл", swatch = Color(0xFFFF8C8C),
            primary = Color(0xFFB62A44), primaryContainer = Color(0xFFFFB4B4),
            secondary = Color(0xFF8C57E8), tertiary = Color(0xFF8FD3FF),
            background = Color(0xFFFFE7E5), surface = Color(0xFFFFF8F7),
            surfaceVariant = Color(0xFFFFD0CB), onSurface = Color(0xFF3A0A12),
            darkPrimary = Color(0xFFFFB0AB),
        ),
        Palette(
            id = "mint", name = "Мята", swatch = Color(0xFF6FE3C0),
            primary = Color(0xFF0B6B57), primaryContainer = Color(0xFFA8F0DA),
            secondary = Color(0xFF5B4BE0), tertiary = Color(0xFFFFC48A),
            background = Color(0xFFDFF7EF), surface = Color(0xFFF6FDFA),
            surfaceVariant = Color(0xFFC3EEDF), onSurface = Color(0xFF062A22),
            darkPrimary = Color(0xFF8FE8CB),
        ),
        Palette(
            id = "ocean", name = "Океан", swatch = Color(0xFF6AA8FF),
            primary = Color(0xFF1B4FC0), primaryContainer = Color(0xFFB8D5FF),
            secondary = Color(0xFF00A3B5), tertiary = Color(0xFFFFB199),
            background = Color(0xFFDFEBFF), surface = Color(0xFFF6F9FF),
            surfaceVariant = Color(0xFFC2D8FF), onSurface = Color(0xFF0A1F3A),
            darkPrimary = Color(0xFFA7C8FF),
        ),
        Palette(
            id = "sunset", name = "Закат", swatch = Color(0xFFFFB06B),
            primary = Color(0xFFA83F14), primaryContainer = Color(0xFFFFCFA8),
            secondary = Color(0xFFC74A8E), tertiary = Color(0xFF7FB8FF),
            background = Color(0xFFFFE9D6), surface = Color(0xFFFFF8F1),
            surfaceVariant = Color(0xFFFFD7B4), onSurface = Color(0xFF3A1A08),
            darkPrimary = Color(0xFFFFC08C),
        ),
        Palette(
            // Тёмно-синий акцент со светлыми поверхностями: раньше палитра
            // была тёмной, и в светлой теме весь экран становился чёрным.
            id = "midnight", name = "Тёмно-синий", swatch = Color(0xFF26438C),
            primary = Color(0xFF26438C), primaryContainer = Color(0xFFCFDCFF),
            secondary = Color(0xFF00668B), tertiary = Color(0xFFFFB199),
            background = Color(0xFFE8EEFB), surface = Color(0xFFF9FAFF),
            surfaceVariant = Color(0xFFCBD8F2), onSurface = Color(0xFF0B1633),
            darkPrimary = Color(0xFFAEC4FF),
        ),
        Palette(
            id = "rose", name = "Роза", swatch = Color(0xFFB3265A),
            primary = Color(0xFFA81E52), primaryContainer = Color(0xFFFFD9E2),
            secondary = Color(0xFF6F3FC8), tertiary = Color(0xFF8FD3FF),
            background = Color(0xFFFFEFF4), surface = Color(0xFFFFF9FA),
            surfaceVariant = Color(0xFFF4D4DE), onSurface = Color(0xFF3B0A1C),
            darkPrimary = Color(0xFFFFB1C8),
        ),
        Palette(
            id = "forest", name = "Лес", swatch = Color(0xFF3B6B35),
            primary = Color(0xFF2F5C2A), primaryContainer = Color(0xFFC2EDB4),
            // Второй акцент тоже зелёный: фиолетовый давал синие блоки
            // на зелёной палитре.
            secondary = Color(0xFF2E7D5B), tertiary = Color(0xFFFFC08A),
            background = Color(0xFFECF8E7), surface = Color(0xFFF8FCF5),
            surfaceVariant = Color(0xFFD3E8CC), onSurface = Color(0xFF0E2A0A),
            darkPrimary = Color(0xFFA6D894),
        ),
        Palette(
            id = "sand", name = "Песок", swatch = Color(0xFF7A5C1E),
            primary = Color(0xFF6E5115), primaryContainer = Color(0xFFFFDDB0),
            secondary = Color(0xFF8B4FB8), tertiary = Color(0xFF7FB8FF),
            background = Color(0xFFFFF5E6), surface = Color(0xFFFFFBF4),
            surfaceVariant = Color(0xFFEDDABD), onSurface = Color(0xFF2E1F05),
            darkPrimary = Color(0xFFEBC587),
        ),
        Palette(
            id = "aurora", name = "Аврора", swatch = Color(0xFF00897B),
            primary = Color(0xFF006E63), primaryContainer = Color(0xFFA7F3E6),
            secondary = Color(0xFF5C4BD0), tertiary = Color(0xFFFFB09A),
            background = Color(0xFFE5F6F3), surface = Color(0xFFF6FCFB),
            surfaceVariant = Color(0xFFC6EBE5), onSurface = Color(0xFF00302A),
            darkPrimary = Color(0xFF7FE3D2),
        ),
        Palette(
            id = "graphite", name = "Графит", swatch = Color(0xFF4A4F5C),
            primary = Color(0xFF3F4450), primaryContainer = Color(0xFFD9DEEA),
            secondary = Color(0xFF7A5BD0), tertiary = Color(0xFF8FD3FF),
            background = Color(0xFFEBEDF4), surface = Color(0xFFFAFAFD),
            surfaceVariant = Color(0xFFD3D8E3), onSurface = Color(0xFF171A22),
            darkPrimary = Color(0xFFC3CAD9),
        ),
    )

    fun byId(id: String): Palette = all.firstOrNull { it.id == id } ?: all.first()

    /**
     * Находит палитру по сохранённому сиду. Старые сиды предыдущей версии
     * явно перенаправляются на ближайшую палитру эталона, чтобы у
     * пользователей не сбрасывались настройки после обновления.
     */
    fun forSeed(seed: Int): Palette {
        all.firstOrNull { it.swatch.toArgb() == seed }?.let { return it }
        return when (seed) {
            0xFF6D4AFF.toInt() -> byId("lavender")
            0xFF00796B.toInt() -> byId("mint")
            0xFF0B57D0.toInt() -> byId("ocean")
            0xFFC2410C.toInt() -> byId("sunset")
            0xFF8D4A3A.toInt() -> byId("coral")
            0xFF44474E.toInt() -> byId("graphite")
            else -> all.first()
        }
    }
}

/** Лавандовая палитра эталона используется по умолчанию. */
val DefaultSeed: Color = Palettes.all.first().swatch

/** Цвет галочки на произвольном акцентном кружке. */
val OnAccent = Color.White

/** Пресеты для экрана «Оформление», порядок и названия как в эталоне. */
data class AccentPreset(
    val name: String,
    val seed: Color,
)

val accentPresets: List<AccentPreset> = Palettes.all.map { AccentPreset(it.name, it.swatch) }

/** Схема эталона: плоские тональные поверхности и один сильный primary. */
fun appColorScheme(seed: Int, dark: Boolean, amoled: Boolean = false): ColorScheme {
    val p = Palettes.forSeed(seed)
    return if (dark) {
        // Тёмная схема строится ОТ ПАЛИТРЫ: фон — затемнённый primary,
        // карточки — почти чёрные с тем же оттенком. Раньше фон был жёстко
        // фиолетовым, и на «Лесе» или «Тёмно-синем» экран оставался
        // фиолетовым.
        val canvas = if (amoled) Color.Black else lerp(Color(0xFF120A18), p.primary, 0.30f)
        val card = if (amoled) Color(0xFF0C0C0C) else lerp(Color(0xFF050208), p.primary, 0.10f)
        val onBg = lerp(Color.White, p.darkPrimary, 0.08f)
        darkColorScheme(
            primary = p.darkPrimary,
            onPrimary = lerp(Color.Black, p.primary, 0.20f),
            // Контейнеры в тёмной теме — насыщенные, но тёмные: текст на
            // них светлый. Светлые таблетки берут primary.
            primaryContainer = lerp(card, p.darkPrimary, 0.30f),
            onPrimaryContainer = lerp(Color.White, p.darkPrimary, 0.10f),
            secondary = p.secondary,
            onSecondary = lerp(Color.Black, p.secondary, 0.18f),
            // Контейнер «3» в тёмной теме: тёмный фон и светлая цифра.
            // Раньше контейнер был на 72% из акцента, а текст почти чёрным —
            // на «Лесе» тройка сливалась с плашкой.
            secondaryContainer = lerp(card, p.secondary, 0.42f),
            onSecondaryContainer = lerp(Color.White, p.secondary, 0.12f),
            tertiary = p.tertiary,
            onTertiary = lerp(Color.Black, p.tertiary, 0.18f),
            // «4» в тёмной теме: светлая плашка и тёмная цифра. Раньше
            // плашка была бурой, а цифра белой — оценка читалась плохо.
            tertiaryContainer = lerp(card, p.tertiary, 0.72f),
            onTertiaryContainer = lerp(Color.Black, p.tertiary, 0.25f),
            background = canvas,
            onBackground = onBg,
            surface = card,
            onSurface = onBg,
            surfaceVariant = if (amoled) Color(0xFF181818) else lerp(canvas, p.darkPrimary, 0.16f),
            onSurfaceVariant = lerp(Color(0xFFC0B3D4), p.darkPrimary, 0.25f),
            surfaceContainerLowest = if (amoled) Color.Black else lerp(Color.Black, p.primary, 0.06f),
            surfaceContainerLow = card,
            surfaceContainer = if (amoled) Color(0xFF101010) else lerp(canvas, p.primary, 0.12f),
            surfaceContainerHigh = if (amoled) Color(0xFF181818) else lerp(canvas, p.primary, 0.20f),
            surfaceContainerHighest = if (amoled) Color(0xFF202020) else lerp(canvas, p.primary, 0.28f),
            outline = lerp(Color(0xFF9C8FC0), p.darkPrimary, 0.35f),
            outlineVariant = lerp(canvas, p.darkPrimary, 0.30f),
            inverseSurface = lerp(Color.White, p.darkPrimary, 0.06f),
            inverseOnSurface = canvas,
            inversePrimary = p.primary,
            error = Color(0xFFFF8A80),
            errorContainer = Color(0xFF4A1F1C),
            onErrorContainer = Color(0xFFFFDAD6),
        )
    } else {
        lightColorScheme(
            primary = p.primary,
            onPrimary = Color.White,
            primaryContainer = p.primaryContainer,
            onPrimaryContainer = p.onSurface,
            secondary = p.secondary,
            onSecondary = Color.White,
            secondaryContainer = lerp(p.surface, p.secondary, 0.45f),
            onSecondaryContainer = p.onSurface,
            tertiary = p.tertiary,
            onTertiary = Color(0xFF06202E),
            tertiaryContainer = lerp(p.surface, p.tertiary, 0.55f),
            onTertiaryContainer = p.onSurface,
            background = p.background,
            onBackground = p.onSurface,
            surface = p.surface,
            onSurface = p.onSurface,
            surfaceVariant = p.surfaceVariant,
            onSurfaceVariant = p.onSurface.copy(alpha = 0.68f),
            // Как на светлом референсе: цветной фон и почти белые
            // карточки в оттенке палитры. Контраст держат только тона
            // поверхностей.
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = p.surface,
            surfaceContainer = lerp(p.surface, p.surfaceVariant, 0.45f),
            surfaceContainerHigh = lerp(p.surface, p.surfaceVariant, 0.80f),
            surfaceContainerHighest = p.surfaceVariant,
            outline = p.onSurface.copy(alpha = 0.26f),
            outlineVariant = p.onSurface.copy(alpha = 0.12f),
            inverseSurface = p.onSurface,
            inverseOnSurface = p.surface,
            inversePrimary = p.darkPrimary,
            error = Color(0xFFB3261E),
            errorContainer = Color(0xFFFFDAD6),
            onErrorContainer = Color(0xFF410E0B),
        )
    }
}

/** Проверка, что палитра действительно изменилась: используется в диагностике. */
fun ColorScheme.signature(): Int = abs(primary.toArgb() xor background.toArgb())
