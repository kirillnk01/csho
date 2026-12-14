package ru.csho.diary.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ru.csho.diary.ui.theme.Spacing
import ru.csho.diary.ui.theme.WaveShape
import ru.csho.diary.ui.theme.pill

/**
 * Библиотека компонентов Material 3 Expressive с референсов:
 * тональные панели с мягким градиентом, пилюли-действия, стикер-бейджи,
 * волнистые разделители и крупные заголовки.
 * Здесь только UI: никакой логики, только отрисовка.
 */

/**
 * Плоская тональная заливка панели. Градиенты из Material You убраны:
 * остаётся одна ступень поверхности, поэтому свет и тень не «рисуют» фон.
 */
fun expressiveBrush(
    scheme: androidx.compose.material3.ColorScheme,
    strength: Float = 1f,
    dark: Boolean = false,
): Brush = androidx.compose.ui.graphics.SolidColor(scheme.surfaceContainerLow)

/** Большая панель-секция: ровная поверхность `surfaceContainerLow`, без обводки. */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    container: Color? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.extraLarge
    val base = modifier
        .clip(shape)
        .then(
            if (container != null) {
                Modifier.background(container)
            } else {
                Modifier.background(scheme.surfaceContainerLow)
            },
        )
    val inner = if (onClick != null) base.clickable(onClick = onClick) else base
    Column(
        modifier = inner.padding(Spacing.card),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
        content = content,
    )
}

/**
 * Пилюля-действие: как кнопки «Select», «Add photos», «Search» на референсе.
 * Мягкое нажатие с пружинкой, форма — капсула.
 */
@Composable
fun ActionPill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    accent: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 900f),
        label = "pillScale",
    )
    val bg by animateColorAsState(
        targetValue = if (pressed) container.copy(alpha = 0.85f) else container,
        label = "pillColor",
    )
    Row(
        modifier = modifier
            .scale(scale)
            .height(if (accent) 52.dp else 44.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = if (accent) 22.dp else 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Пилюля-«таблетка» выбора с активным состоянием. */
@Composable
fun ChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(if (selected) scheme.primary else scheme.surfaceContainerHigh.copy(alpha = 0.7f))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** Крупный заголовок экрана с подписью, как «Cardfolio» / «Your Mix». */
@Composable
fun ExpressiveTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
        }
        trailing?.invoke()
    }
}

/** Декоративный «стикер» эталона — фигурный бейдж. */
@Composable
fun StickerBadge(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    color: Color = MaterialTheme.colorScheme.primaryContainer,
    content: (@Composable () -> Unit)? = null,
) {
    // Октагон-«стикер» из референсов (логотип, плитки на главной).
    val shape = remember { WaveShape(petals = 8, amp = 0.10) }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        content?.invoke()
    }
}

/** Метка закрепления: маленькая пилюля с булавкой. */
@Composable
fun PinnedBadge(modifier: Modifier = Modifier, text: String = "Закреплено") {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.PushPin,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(12.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}

/** Волна-разделитель вместо прямой линии (мотив референсов). */
@Composable
fun SquiggleDivider(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.outlineVariant,
    amplitude: Float = 3f,
    segments: Int = 18,
) {
    Canvas(modifier = modifier.fillMaxWidth().height(12.dp)) {
        val step = size.width / segments
        val path = Path()
        path.moveTo(0f, size.height / 2f)
        var x = 0f
        var up = true
        while (x < size.width) {
            x += step
            path.quadraticTo(
                x - step / 2f,
                size.height / 2f + if (up) -amplitude * 2 else amplitude * 2,
                x,
                size.height / 2f,
            )
            up = !up
        }
        drawPath(path, color = color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** Подпись с точкой-статусом (онлайн/офлайн). */
@Composable
fun StatusDot(text: String, color: Color = MaterialTheme.colorScheme.primary) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

/** Круглая иконка-действие эталона (44 dp, тональная). */
@Composable
fun CircleAction(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    size: Dp = 44.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(container)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(size * 0.45f))
    }
}

/** Крупная цифра-метрика (средний балл, счётчики). */
@Composable
fun MetricValue(
    value: String,
    modifier: Modifier = Modifier,
    caption: String = "",
    accent: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    Column(modifier = modifier) {
        Text(
            value,
            style = MaterialTheme.typography.displaySmall,
            color = accent,
            maxLines = 1,
        )
        if (caption.isNotBlank()) {
            Text(
                caption,
                style = MaterialTheme.typography.labelMedium,
                color = accent.copy(alpha = 0.75f),
                maxLines = 1,
            )
        }
    }
}

/** Плашка-«таблетка» с двумя строками для списка достижений/статусов. */
@Composable
fun TintedRow(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.tertiaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onTertiaryContainer,
    icon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(container)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = contentColor, maxLines = 1)
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.8f),
                    maxLines = 2,
                )
            }
        }
        trailing?.invoke()
    }
}
