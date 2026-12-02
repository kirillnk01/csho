package ru.csho.diary.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ru.csho.diary.ui.AppViewModel
import ru.csho.diary.ui.components.AppCard
import ru.csho.diary.ui.components.DemoChip
import ru.csho.diary.ui.components.InfoRow
import ru.csho.diary.ui.components.SectionHeader
import ru.csho.diary.ui.theme.Spacing

@Composable
fun DemoModeScreen(vm: AppViewModel, navigateBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var serverError by remember { mutableStateOf<String?>(null) }
    var resetConfirm by remember { mutableStateOf(false) }
    var serverLoading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ScreenTopBar(title = "Демо-режим", onBack = navigateBack)

        SectionHeader(title = "Локальный демо-режим")
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Демо-данные",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.padding(horizontal = Spacing.xs))
                        if (settings.demoMode) DemoChip()
                    }
                    Text(
                        "Три недели расписания, 10 предметов, оценки, пропуски и домашние задания. " +
                            "Работает полностью офлайн из assets/demo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.demoMode,
                    onCheckedChange = { enabled ->
                        if (enabled) vm.enterDemo() else vm.exitDemo()
                    },
                    modifier = Modifier.testTag("demo_switch"),
                )
            }
            Spacer(Modifier.height(Spacing.m))
            InfoRow("Источник", "Локальные фикстуры")
            InfoRow("Сеть", if (settings.demoMode) "Не используется" else "Как в обычном режиме")
            InfoRow("Реальный профиль", "Не изменяется")
        }

        SectionHeader(title = "Проверка сервера")
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen),
        ) {
            Text(
                "Демо-доступ: 000-000-001 12 / test. Если сервер недоступен, приложение предложит локальный демо-режим.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.m))
            OutlinedButton(
                onClick = {
                    if (serverLoading) return@OutlinedButton
                    serverLoading = true
                    scope.launch {
                        val outcome = vm.loginDemoServer()
                        serverLoading = false
                        if (outcome.account == null) {
                            serverError = outcome.error ?: "Сервер недоступен"
                        } else {
                            vm.toast("Вход выполнен. Демо-режим не включён.")
                        }
                    }
                },
                enabled = !serverLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("demo_server_login"),
            ) {
                Text(if (serverLoading) "Проверяем…" else "Реальный демо-вход (сервер)")
            }
        }

        SectionHeader(title = "Обслуживание")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            OutlinedButton(
                onClick = { resetConfirm = true },
                enabled = settings.demoMode,
                modifier = Modifier
                    .weight(1f)
                    .testTag("demo_reset"),
            ) { Text("Сбросить демо-данные") }
            Button(
                onClick = { vm.exitDemo() },
                enabled = settings.demoMode,
                modifier = Modifier
                    .weight(1f)
                    .testTag("demo_exit"),
            ) { Text("Выйти из демо") }
        }
        Spacer(Modifier.height(Spacing.m))
        Text(
            "Сброс удаляет только демо-записи: заметки, домашка и настройки реального профиля остаются на месте.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.screen),
        )
        Spacer(Modifier.height(Spacing.xxl))
    }

    if (resetConfirm) {
        AlertDialog(
            onDismissRequest = { resetConfirm = false },
            title = { Text("Сбросить демо-данные?") },
            text = { Text("Расписание, оценки и домашние задания демо-профиля вернутся к исходным.") },
            confirmButton = {
                TextButton(onClick = {
                    resetConfirm = false
                    vm.resetDemo()
                }) { Text("Сбросить") }
            },
            dismissButton = {
                TextButton(onClick = { resetConfirm = false }) { Text("Отмена") }
            },
        )
    }

    serverError?.let { message ->
        AlertDialog(
            onDismissRequest = { serverError = null },
            title = { Text("Сервер недоступен") },
            text = {
                Text(
                    "$message\n\nМожно продолжить в локальном демо-режиме — он работает без интернета " +
                        "и не затрагивает реальный аккаунт.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    serverError = null
                    vm.enterDemo()
                }) { Text("Открыть демо-режим") }
            },
            dismissButton = {
                TextButton(onClick = { serverError = null }) { Text("Отмена") }
            },
        )
    }
}
