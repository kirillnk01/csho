package ru.csho.diary.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.csho.diary.R
import ru.csho.diary.data.repo.AppUpdater
import ru.csho.diary.data.repo.UpdateState
import ru.csho.diary.ui.components.ActionPill
import ru.csho.diary.ui.components.AppCard
import ru.csho.diary.ui.theme.Spacing

/** Экран проверки обновлений (открывается по chso://update и из настроек). */
@Composable
fun UpdateScreen(
    updater: AppUpdater,
    navigateBack: () -> Unit,
) {
    LaunchedEffect(updater.supported) {
        if (updater.supported && updater.state is UpdateState.Idle) {
            updater.check(auto = false)
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ScreenTopBar("Обновление", navigateBack)
        Column(
            modifier = Modifier.padding(horizontal = Spacing.screen),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                container = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.ic_app_logo),
                        contentDescription = "Иконка приложения Орбита",
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                    Spacer(Modifier.width(Spacing.m))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Орбита",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            "Установленная версия ${updater.currentVersion}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                }
            }

            when (val state = updater.state) {
                is UpdateState.Idle, is UpdateState.Checking -> {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (updater.supported) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.width(Spacing.m))
                                Text(
                                    "Проверяем последний релиз…",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            } else {
                                Text(
                                    "Обновления для этой сборки устанавливаются через RuStore.",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }

                is UpdateState.UpToDate -> {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(Modifier.width(Spacing.m))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "У вас последняя версия",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    "Новых обновлений нет.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    ActionPill(
                        text = "Проверить ещё раз",
                        icon = Icons.Rounded.SystemUpdate,
                        onClick = { updater.check(auto = false) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                is UpdateState.Available -> {
                    val info = state.info
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Доступна версия ${info.version}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        if (info.sizeLabel.isNotBlank()) {
                            Text(
                                "Размер: ${info.sizeLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (info.notes.isNotBlank()) {
                            Text(
                                "Что нового",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                info.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.height(220.dp).verticalScroll(rememberScrollState()),
                            )
                        }
                    }
                    ActionPill(
                        text = "Скачать и установить",
                        icon = Icons.Rounded.SystemUpdate,
                        onClick = { updater.download(info) },
                        modifier = Modifier.fillMaxWidth(),
                        accent = true,
                    )
                    ActionPill(
                        text = "Страница релиза",
                        icon = Icons.Rounded.OpenInNew,
                        onClick = { updater.openReleasePage() },
                        container = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                is UpdateState.Downloading -> {
                    val progress by animateFloatAsState(state.progress, label = "updateProgress")
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Скачиваем ${state.info.version}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(CircleShape),
                        )
                        Text(
                            "${(progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                is UpdateState.Ready -> {
                    AppCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Загрузка завершена",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "Версия ${state.info.version} готова к установке.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ActionPill(
                        text = "Установить",
                        icon = Icons.Rounded.SystemUpdate,
                        onClick = { updater.install(state.file) },
                        modifier = Modifier.fillMaxWidth(),
                        accent = true,
                    )
                }

                is UpdateState.Failed -> {
                    AppCard(
                        modifier = Modifier.fillMaxWidth(),
                        container = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f),
                    ) {
                        Text(
                            "Не удалось проверить обновления",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                    ActionPill(
                        text = "Повторить",
                        icon = Icons.Rounded.SystemUpdate,
                        onClick = { updater.check(auto = false) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(Spacing.xxl))
        }
    }
}
