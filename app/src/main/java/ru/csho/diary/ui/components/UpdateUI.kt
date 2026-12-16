package ru.csho.diary.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import ru.csho.diary.data.repo.AppUpdater
import ru.csho.diary.data.repo.UpdateState

/** Карточка «Обновления» для экрана настроек. */
@Composable
fun UpdateCard(
    controller: AppUpdater,
    modifier: Modifier = Modifier,
    autoCheck: Boolean,
    onAutoCheckChange: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    GlassPanel(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StickerBadge(color = scheme.primaryContainer) {
                Icon(
                    Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Обновления", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Версия ${controller.currentVersion} · GitHub Releases",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Switch(checked = autoCheck, onCheckedChange = onAutoCheckChange)
        }

        AnimatedVisibility(visible = true) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (val state = controller.state) {
                    is UpdateState.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Проверяем релизы…",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }

                    is UpdateState.UpToDate -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Установлена последняя версия",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }

                    is UpdateState.Available -> {
                        Text(
                            "Доступна версия ${state.info.version}",
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.primary,
                        )
                        if (state.info.notes.isNotBlank()) {
                            Text(
                                state.info.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (state.info.apkUrl.isNotBlank()) {
                            ActionPill(
                                text = "Скачать ${state.info.sizeLabel}".trim(),
                                icon = Icons.Rounded.SystemUpdate,
                                onClick = { controller.download(state.info) },
                                modifier = Modifier.fillMaxWidth(),
                                accent = true,
                            )
                        } else {
                            ActionPill(
                                text = "Открыть релиз на GitHub",
                                onClick = { controller.openReleasePage() },
                                modifier = Modifier.fillMaxWidth(),
                                accent = true,
                            )
                        }
                    }

                    is UpdateState.Downloading -> {
                        val animated by animateFloatAsState(state.progress, label = "apkProgress")
                        Text(
                            "Скачиваем ${(animated * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                        )
                        LinearProgressIndicator(
                            progress = { animated },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                        )
                    }

                    is UpdateState.Ready -> {
                        Text(
                            "Файл ${state.info.apkName} готов",
                            style = MaterialTheme.typography.titleSmall,
                            color = scheme.primary,
                        )
                        ActionPill(
                            text = "Установить",
                            icon = Icons.Rounded.SystemUpdate,
                            onClick = { controller.install(state.file) },
                            modifier = Modifier.fillMaxWidth(),
                            accent = true,
                        )
                    }

                    is UpdateState.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = scheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.error,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    UpdateState.Idle -> Text(
                        "Проверка новых сборок вручную или при запуске приложения.",
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ActionPill(
                        text = if (controller.state is UpdateState.Checking) "Проверяем…" else "Проверить",
                        onClick = { controller.check() },
                        modifier = Modifier.weight(1f),
                    )
                    ActionPill(
                        text = "Релизы",
                        onClick = { controller.openReleasePage() },
                        container = scheme.surfaceContainerHigh,
                        contentColor = scheme.onSurface,
                    )
                }
            }
        }
    }
}

/** Диалог авто-проверки после запуска: предлагает скачать и показывает прогресс. */
@Composable
fun UpdatePromptDialog(controller: AppUpdater) {
    val state = controller.state
    val info = when (state) {
        is UpdateState.Downloading -> state.info
        is UpdateState.Ready -> state.info
        else -> controller.prompt
    } ?: return
    val downloading = state as? UpdateState.Downloading
    val ready = state as? UpdateState.Ready
    Dialog(
        onDismissRequest = {
            if (ready == null) controller.dismissPrompt()
        },
    ) {
        Column(
            modifier = Modifier
                .clip(MaterialTheme.shapes.extraLarge)
                .background(MaterialTheme.colorScheme.surface)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Text(
                "Доступно обновление",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
            )
            Text(
                "Версия ${info.version} · ${info.sizeLabel}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (downloading != null) {
                val progress by animateFloatAsState(downloading.progress, label = "promptProgress")
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(CircleShape),
                )
                Text(
                    "Скачиваем ${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                )
            } else if (ready != null) {
                ActionPill(
                    text = "Установить",
                    icon = Icons.Rounded.SystemUpdate,
                    onClick = { controller.install(ready.file) },
                    modifier = Modifier.fillMaxWidth(),
                    accent = true,
                )
            } else {
                if (info.notes.isNotBlank()) {
                    Text(
                        info.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .heightIn(max = 160.dp)
                            .verticalScroll(rememberScrollState()),
                    )
                }
                ActionPill(
                    text = "Скачать и установить",
                    icon = Icons.Rounded.SystemUpdate,
                    onClick = { controller.download(info) },
                    modifier = Modifier.fillMaxWidth(),
                    accent = true,
                )
                ActionPill(
                    text = "Позже",
                    onClick = {
                        controller.dismissPrompt()
                        controller.reset()
                    },
                    container = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
