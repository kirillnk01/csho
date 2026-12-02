package ru.csho.diary.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.csho.diary.data.remote.DebugLogEntry
import ru.csho.diary.data.remote.DebugLogManager
import ru.csho.diary.data.remote.NetworkLog
import ru.csho.diary.data.remote.NetworkLogStore
import ru.csho.diary.ui.components.AppCard
import ru.csho.diary.ui.components.EmptyState
import ru.csho.diary.ui.theme.pill
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Скрытый экран отладки сети. Открывается пятью быстрыми тапами по версии
 * приложения в разделе «О приложении».
 *
 * В журнал попадают только замаскированные данные: `apikey`, `guid`, `sid`,
 * `password` и токены заменяются на `***` ещё в перехватчике.
 */
@Composable
fun DebugScreen(navigateBack: () -> Unit) {
    val logs by NetworkLogStore.logs.collectAsStateWithLifecycle()
    val localLogs by DebugLogManager.events.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    val copyAll = {
        val text = buildString {
            if (localLogs.isNotEmpty()) {
                appendLine("=== ЛОКАЛЬНАЯ ДИАГНОСТИКА ===")
                appendLine(DebugLogManager.asText())
                appendLine()
            }
            if (logs.isNotEmpty()) {
                appendLine("=== СЕТЕВЫЕ ЗАПРОСЫ ===")
                appendLine(NetworkLogStore.asText())
            }
        }
        clipboard.setText(AnnotatedString(text))
        copied = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ScreenTopBar("Сетевой журнал", navigateBack)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = copyAll,
                enabled = logs.isNotEmpty() || localLogs.isNotEmpty(),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(if (copied) "Скопировано" else "Скопировать всё")
            }
            OutlinedButton(
                onClick = { confirmClear = true },
                enabled = logs.isNotEmpty() || localLogs.isNotEmpty(),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Очистить")
            }
        }

        Text(
            "Локальных записей: ${localLogs.size}, сетевых: ${logs.size}. " +
                "Чувствительные поля замаскированы: apikey, guid, sid, password, токены.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

        if (logs.isEmpty() && localLogs.isEmpty()) {
            EmptyState(
                title = "Журнал пуст",
                message = "Откройте «Оценки» или потяните экран вниз для обновления — " +
                    "здесь появятся границы периода, количество оценок и результат фильтрации.",
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (localLogs.isNotEmpty()) {
                    item(key = "local_header") {
                        LogSectionHeader(
                            title = "ЛОКАЛЬНАЯ ДИАГНОСТИКА",
                            subtitle = "Даты запроса, количество оценок, что отсеялось",
                        )
                    }
                    items(localLogs, key = { "debug-${it.id}" }) { entry ->
                        DebugLogCard(entry)
                    }
                }
                if (logs.isNotEmpty()) {
                    item(key = "network_header") {
                        LogSectionHeader(
                            title = "СЕТЕВЫЕ ЗАПРОСЫ",
                            subtitle = "Запрос и ответ, поля замаскированы",
                        )
                    }
                    items(logs, key = { "network-${it.id}" }) { log ->
                        NetworkLogCard(log)
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Очистить журнал?") },
            text = { Text("Все сохранённые в памяти записи будут удалены.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        NetworkLogStore.clear()
                        DebugLogManager.clear()
                        copied = false
                        confirmClear = false
                    },
                ) { Text("Очистить") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun LogSectionHeader(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DebugLogCard(entry: DebugLogEntry) {
    val time = remember(entry.timestamp) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(entry.timestamp))
    }
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                time,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                entry.tag,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
        SelectionContainer {
            Text(
                entry.message,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerLow,
                        MaterialTheme.shapes.small,
                    )
                    .padding(10.dp),
            )
        }
    }
}

@Composable
private fun NetworkLogCard(log: NetworkLog) {
    val time = remember(log.timestamp) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(log.timestamp))
    }
    val statusColor = when {
        log.responseCode == 0 || !log.ok -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }

    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = statusColor.copy(alpha = 0.14f),
                shape = MaterialTheme.shapes.pill,
            ) {
                Text(
                    if (log.responseCode == 0) "ERR" else log.responseCode.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = statusColor,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                time,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            Text(
                "${log.durationMs} мс",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SelectionContainer {
            Text(
                "${log.method} ${log.url}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        BodyBlock("ЗАПРОС", log.requestBody)
        BodyBlock("ОТВЕТ", log.responseBody)
    }
}

@Composable
private fun BodyBlock(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SelectionContainer {
            Text(
                body.ifBlank { "<пусто>" },
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerLow,
                        MaterialTheme.shapes.small,
                    )
                    .padding(10.dp),
            )
        }
    }
}
