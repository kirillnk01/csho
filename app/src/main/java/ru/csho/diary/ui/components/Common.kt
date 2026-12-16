package ru.csho.diary.ui.components

import androidx.compose.ui.graphics.Shape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.foundation.layout.RowScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ru.csho.diary.core.DateTools
import ru.csho.diary.core.FormatTools
import ru.csho.diary.domain.model.AppSettings
import ru.csho.diary.domain.model.SyncState
import ru.csho.diary.ui.theme.GradeShapeMorph
import ru.csho.diary.ui.theme.LocalWallpaper
import ru.csho.diary.ui.theme.MorphPolygonShape
import ru.csho.diary.ui.theme.Spacing
import ru.csho.diary.ui.theme.pill

/**
 * Фон Material 3: строго один тон `colorScheme.background`.
 *
 * Здесь нет ни градиентов, ни свечений, ни размытия: поверхности читаются
 * только по тональным ступеням. Если пользователь выбрал обои, картинка
 * показывается под затемнением, но без blur.
 */
@Composable
fun AppBackground(settings: AppSettings) {
    val wallpaper = LocalWallpaper.current
    val scheme = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxSize().background(scheme.background)) {
        if (wallpaper.uri.isNotBlank()) {
            AsyncImage(
                model = wallpaper.uri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.22f,
                modifier = Modifier.fillMaxSize(),
            )
            // Затемнение из настроек: не даёт обоям перебивать текст.
            val dim = (wallpaper.dim / 100f).coerceIn(0.35f, 0.85f)
            Box(Modifier.fillMaxSize().background(scheme.background.copy(alpha = dim)))
        }
    }
}

@Composable
fun OfflineBanner(
    sync: SyncState,
    online: Boolean,
    modifier: Modifier = Modifier,
    onRefresh: () -> Unit,
) {
    val offline = !online || (!sync.syncing && sync.message.isNotBlank())
    val container by animateColorAsState(
        if (offline) MaterialTheme.colorScheme.tertiaryContainer
        else MaterialTheme.colorScheme.secondaryContainer,
        label = "banner",
    )
    AnimatedVisibility(visible = offline || sync.syncing, modifier = modifier) {
        if (sync.syncing) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Обновляем данные…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            Surface(
                color = container,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Filled.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Офлайн-режим • Данные от ${DateTools.humanDateTime(sync.lastSyncAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        if (sync.message.isNotBlank()) {
                            Text(
                                sync.message,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f),
                            )
                        }
                    }
                    TextButton(onClick = onRefresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Обновить")
                    }
                }
            }
        }
    }
}

@Composable
fun OnlinePill(sync: SyncState, online: Boolean) {
    val text = when {
        !online -> "офлайн"
        sync.syncing -> "синхронизация"
        else -> "онлайн"
    }
    val color = when {
        !online -> MaterialTheme.colorScheme.tertiary
        sync.syncing -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
            )
        }
        if (action != null && onAction != null) {
            TextButton(onClick = onAction) { Text(action) }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    container: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    onLongClick: (() -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    // Каноническая карточка M3: плоская тональная поверхность, радиус
    // extraLarge (24–28 dp), внутренний отступ 20 dp. Без градиентов,
    // обводок и теней — карточка выделяется только тоном поверхности.
    val shape = MaterialTheme.shapes.extraLarge
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val base = modifier
        .clip(shape)
        .background(container)
    val clickable = when {
        onClick != null && onLongClick != null -> base
            .pressScale(interaction, pressedScale = 0.96f)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            )
        onClick != null -> base.bounceClick(onClick = onClick)
        else -> base
    }
    Column(
        modifier = clickable
            .padding(20.dp)
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
fun StatTile(
    label: String,
    value: String,
    hint: String = "",
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val clickModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .then(clickModifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            style = MaterialTheme.typography.headlineSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
        )
        if (hint.isNotBlank()) {
            Text(
                hint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun GradePill(
    value: Int,
    modifier: Modifier = Modifier,
    isNew: Boolean = false,
    compact: Boolean = false,
    /**
     * Идентификатор конкретной оценки. `LazyRow` переиспользует слоты по
     * индексу, поэтому состояние нажатия/анимации должно сбрасываться,
     * когда в слоте оказывается другая отметка (или тот же слот после
     * обновления данных).
     */
    stateKey: Any? = null,
    strikethrough: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    // Оценки — фиксированные яркие плашки с тёмной цифрой. Цвета не берутся
    // из палитры темы: в тёмной схеме контейнеры тусклые, и «4» выглядела
    // ярче остальных.
    val (container, content) = when (value) {
        5 -> Color(0xFF35D07F) to Color(0xFF04240F)
        4 -> Color(0xFFFFC53D) to Color(0xFF2A1B00)
        3 -> Color(0xFFFF9A4D) to Color(0xFF2C1500)
        2, 1 -> Color(0xFFFF6259) to Color(0xFF2A0200)
        else -> scheme.surfaceVariant to scheme.onSurfaceVariant
    }
    // Новая оценка отмечена только точкой: без свечения и обводок.
    // Минимальный размер плашки оценки — 44.dp (Material 3 touch target).
    val size = if (compact) 44.dp else 52.dp
    val dot = if (compact) 13.dp else 14.dp

    // Нажатие морфит «печеньку» в «цветочек» и обратно. Жест не
    // потребляет событие, поэтому клик по карточке-родителю сохраняется.
    var pressed by remember(stateKey) { mutableStateOf(false) }
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.45f,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "gradePress",
    )
    // Форма из «Оформления»: печенька (по умолчанию), круг или квадрат.
    val shape = ru.csho.diary.ui.theme.LocalGradeShape.current
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            indication = null,
            onClick = {
                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                onClick()
            },
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .then(clickModifier)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    waitForUpOrCancellation()
                    pressed = false
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = 1f - 0.06f * press
                    scaleX = s
                    scaleY = s
                }
                .clip(shape)
                .background(container),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                value.toString(),
                color = content,
                style = if (compact) {
                    MaterialTheme.typography.labelLarge
                } else {
                    MaterialTheme.typography.titleLarge
                },
                fontWeight = FontWeight.Bold,
                textDecoration = if (strikethrough) {
                    androidx.compose.ui.text.style.TextDecoration.LineThrough
                } else {
                    null
                },
            )
        }
        if (isNew) {
            // Заметный индикатор новой оценки: точка с кольцом цвета поверхности.
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-3).dp)
                    .size(dot)
                    .clip(CircleShape)
                    .background(scheme.error)
                    .border(2.dp, scheme.surface, CircleShape),
            )
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.Inbox,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (action != null && onAction != null) {
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
fun Avatar(
    initials: String,
    modifier: Modifier = Modifier,
    size: Int = 44,
    imagePath: String = "",
) {
    val picture = remember(imagePath) {
        imagePath.takeIf { it.isNotBlank() }?.let { java.io.File(it) }?.takeIf { it.isFile }
    }
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        if (picture != null) {
            coil.compose.AsyncImage(
                model = picture,
                contentDescription = "Аватар",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val fontSize = with(LocalDensity.current) { (size.dp * 0.36f).toSp() }
            Text(
                initials.ifBlank { "Ц" },
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = fontSize),
            )
        }
    }
}

@Composable
fun BarChart(
    values: List<Pair<String, Double>>,
    modifier: Modifier = Modifier,
    maxValue: Double = 5.0,
    accent: Color = MaterialTheme.colorScheme.primary,
    labelColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    barHeight: androidx.compose.ui.unit.Dp = 14.dp,
) {
    if (values.isEmpty()) return
    val shown = values.take(12)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.bodySmall
    // Подписи измеряются тем же стилем и с тем же ограничением, что и
    // реальный Text. Колонка получает ровно измеренную ширину, поэтому
    // длинные предметы переносятся на вторую строку и не обрезаются.
    val maxLabelWidthPx = with(density) { 150.dp.roundToPx() }
    val widestLabelPx = remember(shown, labelStyle, maxLabelWidthPx, density) {
        shown.maxOfOrNull { (label, _) ->
            measurer.measure(
                text = AnnotatedString(label),
                style = labelStyle,
                maxLines = 2,
                overflow = TextOverflow.Clip,
                softWrap = true,
                constraints = Constraints(maxWidth = maxLabelWidthPx),
            ).size.width
        } ?: 0
    }
    val labelWidth = (with(density) { widestLabelPx.toDp() } + 2.dp).coerceIn(72.dp, 150.dp)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        shown.forEach { (label, value) ->
            val fraction = (value / maxValue).coerceIn(0.0, 1.0).toFloat()
            val animated by animateFloatAsState(fraction, label = "bar-$label")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label,
                    style = labelStyle,
                    color = labelColor,
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.width(labelWidth),
                )
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(barHeight)
                        .clip(MaterialTheme.shapes.pill)
                        .background(trackColor),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animated)
                            .fillMaxHeight()
                            .clip(MaterialTheme.shapes.pill)
                            .background(accent),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    if (value > 0) FormatTools.number(value, 1) else "—",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (value > 0) accent else labelColor.copy(alpha = 0.55f),
                    maxLines = 1,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(34.dp),
                )
            }
        }
    }
}

@Composable
fun DonutChart(
    segments: List<Pair<String, Pair<Int, Color>>>,
    centerTitle: String,
    centerValue: String,
    modifier: Modifier = Modifier,
) {
    val total = segments.sumOf { it.second.first }.coerceAtLeast(1)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(120.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 14.dp.toPx()
                var start = -90f
                segments.forEach { (_, data) ->
                    val sweep = data.first.toFloat() / total * 360f
                    drawArc(
                        color = data.second,
                        startAngle = start,
                        sweepAngle = sweep - 2f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    start += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(centerValue, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(centerTitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            segments.forEach { (label, data) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(data.second),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "$label • ${data.first}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    track: Color = MaterialTheme.colorScheme.surfaceVariant,
    strokeWidth: Int = 10,
    content: @Composable () -> Unit = {},
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = strokeWidth.dp.toPx()
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(stroke),
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        content()
    }
}

@Composable
fun KeyValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
fun SmallPill(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    Surface(
        color = color,
        shape = MaterialTheme.shapes.pill,
        modifier = modifier,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            color = contentColor,
        )
    }
}

@Composable
fun LoadingBlock(modifier: Modifier = Modifier, text: String = "Загружаем данные…") {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
        Spacer(Modifier.height(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Таблетка-кнопка на тональной заливке — как кнопки на референсах.
 * Заменяет обводку на заливку: на тёмных карточках контур почти не виден.
 */
@Composable
fun PillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MaterialTheme.shapes.pill,
    content: @Composable RowScope.() -> Unit,
) {
    val container = MaterialTheme.colorScheme.primaryContainer
    val label = MaterialTheme.colorScheme.onPrimaryContainer
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(shape)
            .background(container.copy(alpha = if (enabled) 1f else 0.45f))
            .bounceClick(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val rowScope = this
        CompositionLocalProvider(LocalContentColor provides label) {
            rowScope.content()
        }
    }
}
