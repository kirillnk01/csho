package ru.csho.diary.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs

/**
 * Палитра эталона. Цвета заданы явно, а не вычисляются из одного сида:
 * именно поэтому в эталоне все поверхности остаются спокойными и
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
            primary = Color(0xFF5B2BB8), primaryContainer = Color(0xFFC9ABFF),
            secondary = Color(0xFFFF8C8C), tertiary = Color(0xFFFFB3C7),
            background = Color(0xFFE9DEFF), surface = Color(0xFFF7F1FF),
            surfaceVariant = Color(0xFFD8C6FF), onSurface = Color(0xFF2A0A4A),
            darkPrimary = Color(0xFFCDB4FF),
        ),
        Palette(
            id = "coral", name = "Коралл", swatch = Color(0xFFFF8C8C),
            primary = Color(0xFFC7364C), primaryContainer = Color(0xFFFFB3B3),
            secondary = Color(0xFF8E4FE0), tertiary = Color(0xFFFFD0D0),
            background = Color(0xFFFFE6E4), surface = Color(0xFFFFF5F4),
            surfaceVariant = Color(0xFFFFD0CC), onSurface = Color(0xFF3A0A10),
            darkPrimary = Color(0xFFFFB0AB),
        ),
        Palette(
            id = "mint", name = "Мята", swatch = Color(0xFF6FE3C0),
            primary = Color(0xFF0F7A62), primaryContainer = Color(0xFFA8F0DA),
            secondary = Color(0xFF3F7CE0), tertiary = Color(0xFFBDF5E4),
            background = Color(0xFFE1F8F0), surface = Color(0xFFF4FCF9),
            surfaceVariant = Color(0xFFC6EFE0), onSurface = Color(0xFF062A22),
            darkPrimary = Color(0xFF8FE8CB),
        ),
        Palette(
            id = "ocean", name = "Океан", swatch = Color(0xFF6AA8FF),
            primary = Color(0xFF1F5FC9), primaryContainer = Color(0xFFB8D5FF),
            secondary = Color(0xFF00A3B5), tertiary = Color(0xFFC6E2FF),
            background = Color(0xFFE0ECFF), surface = Color(0xFFF5F9FF),
            surfaceVariant = Color(0xFFC4D9FF), onSurface = Color(0xFF0A1F3A),
            darkPrimary = Color(0xFFA7C8FF),
        ),
        Palette(
            id = "sunset", name = "Закат", swatch = Color(0xFFFFB06B),
            primary = Color(0xFFB3461E), primaryContainer = Color(0xFFFFCFA8),
            secondary = Color(0xFFE0609A), tertiary = Color(0xFFFFE0C2),
            background = Color(0xFFFFEBD9), surface = Color(0xFFFFF7F0),
            surfaceVariant = Color(0xFFFFD9B8), onSurface = Color(0xFF3A1A08),
            darkPrimary = Color(0xFFFFC08C),
        ),
        Palette(
            id = "midnight", name = "Полночь", swatch = Color(0xFF2B1B6B),
            primary = Color(0xFF9C8CFF), primaryContainer = Color(0xFF33255E),
            secondary = Color(0xFF00E5FF), tertiary = Color(0xFFFF4FD8),
            background = Color(0xFF120C24), surface = Color(0xFF241A45),
            surfaceVariant = Color(0xFF33255E), onSurface = Color(0xFFEDE6FF),
            darkPrimary = Color(0xFF9C8CFF),
        ),
        Palette(
            id = "rose", name = "Роза", swatch = Color(0xFFB3265A),
            primary = Color(0xFFB3265A), primaryContainer = Color(0xFFFFD9E2),
            secondary = Color(0xFF7D5260), tertiary = Color(0xFFEFB8C8),
            background = Color(0xFFFFF0F4), surface = Color(0xFFFFF8FA),
            surfaceVariant = Color(0xFFF2D5DE), onSurface = Color(0xFF3B0A1C),
            darkPrimary = Color(0xFFFFB1C8),
        ),
        Palette(
            id = "forest", name = "Лес", swatch = Color(0xFF3B6B35),
            primary = Color(0xFF3B6B35), primaryContainer = Color(0xFFC2EDB4),
            secondary = Color(0xFF52634F), tertiary = Color(0xFFA8D6A0),
            background = Color(0xFFEEF8EA), surface = Color(0xFFF7FCF4),
            surfaceVariant = Color(0xFFD5E8CF), onSurface = Color(0xFF0E2A0A),
            darkPrimary = Color(0xFFA6D894),
        ),
        Palette(
            id = "sand", name = "Песок", swatch = Color(0xFF7A5C1E),
            primary = Color(0xFF7A5C1E), primaryContainer = Color(0xFFFFDDB0),
            secondary = Color(0xFF6B5E47), tertiary = Color(0xFFD9C4A0),
            background = Color(0xFFFFF6E8), surface = Color(0xFFFFFBF4),
            surfaceVariant = Color(0xFFEEDCC0), onSurface = Color(0xFF2E1F05),
            darkPrimary = Color(0xFFEBC587),
        ),
        Palette(
            id = "aurora", name = "Аврора", swatch = Color(0xFF00897B),
            primary = Color(0xFF00897B), primaryContainer = Color(0xFFA7F3E6),
            secondary = Color(0xFF5C6BC0), tertiary = Color(0xFFB39DDB),
            background = Color(0xFFE8F6F4), surface = Color(0xFFF5FCFB),
            surfaceVariant = Color(0xFFC9EBE6), onSurface = Color(0xFF00302A),
            darkPrimary = Color(0xFF7FE3D2),
        ),
        Palette(
            id = "graphite", name = "Графит", swatch = Color(0xFF4A4F5C),
            primary = Color(0xFF4A4F5C), primaryContainer = Color(0xFFD9DEEA),
            secondary = Color(0xFF5E6472), tertiary = Color(0xFFB9C0CF),
            background = Color(0xFFEDEFF4), surface = Color(0xFFF8F9FC),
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
        val surfaceTone = if (amoled) Color(0xFF0C0C0C) else Color(0xFF1E1530)
        darkColorScheme(
            primary = p.darkPrimary,
            onPrimary = Color(0xFF2A0A4A),
            primaryContainer = p.darkPrimary.copy(alpha = 0.26f),
            onPrimaryContainer = Color(0xFFF2E9FF),
            secondary = p.secondary,
            onSecondary = Color(0xFF2A0A10),
            secondaryContainer = lerp(surfaceTone, p.secondary, 0.30f),
            onSecondaryContainer = Color(0xFFF2E9FF),
            tertiary = p.tertiary,
            onTertiary = Color(0xFF2A0A10),
            tertiaryContainer = lerp(surfaceTone, p.tertiary, 0.30f),
            onTertiaryContainer = Color(0xFFF2E9FF),
            background = if (amoled) Color.Black else Color(0xFF120C1C),
            onBackground = Color(0xFFEDE6FF),
            surface = surfaceTone,
            onSurface = Color(0xFFEDE6FF),
            surfaceVariant = if (amoled) Color(0xFF181818) else Color(0xFF2C2146),
            onSurfaceVariant = Color(0xFFB9AFD6),
            surfaceContainerLowest = if (amoled) Color.Black else Color(0xFF120C1C),
            surfaceContainerLow = if (amoled) Color(0xFF0C0C0C) else Color(0xFF1A1228),
            surfaceContainer = surfaceTone,
            surfaceContainerHigh = if (amoled) Color(0xFF181818) else Color(0xFF2C2146),
            surfaceContainerHighest = if (amoled) Color(0xFF202020) else Color(0xFF382B57),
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
            secondaryContainer = lerp(p.surface, p.secondary, 0.24f),
            onSecondaryContainer = p.onSurface,
            tertiary = p.tertiary,
            onTertiary = Color.White,
            tertiaryContainer = lerp(p.surface, p.tertiary, 0.55f),
            onTertiaryContainer = p.onSurface,
            background = p.background,
            onBackground = p.onSurface,
            surface = p.surface,
            onSurface = p.onSurface,
            surfaceVariant = p.surfaceVariant,
            onSurfaceVariant = p.onSurface.copy(alpha = 0.72f),
            surfaceContainerLowest = p.surface,
            surfaceContainerLow = p.surface,
            surfaceContainer = p.surface,
            surfaceContainerHigh = p.surfaceVariant,
            surfaceContainerHighest = p.surfaceVariant,
            error = Color(0xFFB3261E),
            errorContainer = Color(0xFFF9DEDC),
            onErrorContainer = Color(0xFF410E0B),
        )
    }
}

/** Проверка, что палитра действительно изменилась: используется в диагностике. */
fun ColorScheme.signature(): Int = abs(primary.toArgb() xor background.toArgb())
