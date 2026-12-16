package ru.csho.diary.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.csho.diary.core.DateTools
import ru.csho.diary.domain.model.NoteItem
import ru.csho.diary.ui.NotesViewModel
import ru.csho.diary.ui.components.AppCard
import ru.csho.diary.ui.components.ChoicePill
import ru.csho.diary.ui.components.CircleAction
import ru.csho.diary.ui.components.EmptyState
import ru.csho.diary.ui.components.SmallPill
import ru.csho.diary.ui.components.StickerBadge
import ru.csho.diary.ui.theme.pill

@Composable
fun NotesScreen(
    vm: NotesViewModel,
    navigateBack: () -> Unit,
    decoy: Boolean,
    initialKind: Int = 0,
    initialNoteId: String? = null,
) {
    val notes by vm.notes.collectAsStateWithLifecycle()
    val allNotes by vm.allNotes.collectAsStateWithLifecycle()
    val kind by vm.currentKind.collectAsStateWithLifecycle()
    var viewer by remember { mutableStateOf<NoteItem?>(null) }
    var editor by remember { mutableStateOf<NoteItem?>(null) }
    var create by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<NoteItem?>(null) }
    var query by remember { mutableStateOf("") }

    androidx.compose.runtime.LaunchedEffect(initialKind) {
        vm.setKind(initialKind)
    }

    // Переход из поиска по конкретной заметке: открываем именно её,
    // а не просто список — иначе кнопка «Заметка» ведёт «не туда».
    androidx.compose.runtime.LaunchedEffect(initialNoteId, allNotes) {
        val id = initialNoteId ?: return@LaunchedEffect
        val target = allNotes.firstOrNull { it.id == id } ?: return@LaunchedEffect
        viewer = target
    }

    if (decoy) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = navigateBack) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад")
                }
                Text("Заметки", style = MaterialTheme.typography.titleLarge)
            }
            EmptyState(
                title = "Заметки скрыты",
                message = "В безопасном режиме личные записи недоступны.",
            )
        }
        return
    }

    // Заметка открывается на весь экран: чтение, затем редактор по карандашу.
    // Список в этих состояниях не рисуем, иначе экраны накладываются друг на друга.
    val editing = editor
    if (create) {
        NoteEditorScreen(
            note = null,
            kind = kind,
            onBack = { create = false },
            onSave = { title, body ->
                vm.save(null, title, body, kind)
                create = false
            },
        )
        return
    }
    if (editing != null) {
        NoteEditorScreen(
            note = editing,
            kind = editing.kind,
            onBack = { editor = null },
            onSave = { title, body ->
                vm.save(editing.id, title, body, editing.kind, editing.subjectGuid, editing.subjectName)
                editor = null
                viewer = null
            },
        )
        return
    }
    val opened = viewer
    if (opened != null) {
        NoteViewerScreen(
            note = opened,
            onBack = { viewer = null },
            onEdit = { editor = opened },
        )
        return
    }

    val visible = notes.filter {
        query.isBlank() || it.title.lowercase().contains(query.lowercase()) ||
            it.body.lowercase().contains(query.lowercase())
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircleAction(
                    icon = Icons.Rounded.ArrowBack,
                    contentDescription = "Назад",
                    onClick = navigateBack,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Заметки",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-1).sp,
                    )
                    Text(
                        "${visible.size} ${if (kind == 1) pluralRu(visible.size, "задача", "задачи", "задач") else pluralRu(visible.size, "запись", "записи", "записей")}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChoicePill(
                    label = "Заметки",
                    selected = kind == 0,
                    onClick = { vm.setKind(0) },
                    icon = Icons.Rounded.EditNote,
                )
                ChoicePill(
                    label = "Дела",
                    selected = kind == 1,
                    onClick = { vm.setKind(1) },
                    icon = Icons.Rounded.Checklist,
                )
                ChoicePill(
                    label = "Идеи",
                    selected = kind == 2,
                    onClick = { vm.setKind(2) },
                    icon = Icons.Rounded.Lightbulb,
                )
            }

            // Залитая таблетка поиска, как поле ввода на референсе: без обводки.
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Поиск по записям") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                shape = MaterialTheme.shapes.pill,
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )

            if (visible.isEmpty()) {
                EmptyState(
                    title = if (kind == 1) "Задач нет" else "Пока пусто",
                    message = if (kind == 1) "Добавьте задачу — она сохранится на устройстве."
                    else "Создайте первую заметку: мысли, шпаргалки, идеи.",
                    action = "Создать",
                    onAction = { create = true },
                )
            } else {
                LazyColumn(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = 100.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(visible, key = { it.id }) { note ->
                        NoteCard(
                            note = note,
                            onClick = { viewer = note },
                            onPin = { vm.togglePin(note) },
                            onDelete = { deleteTarget = note },
                        )
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { create = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = CircleShape,
            elevation = androidx.compose.material3.FloatingActionButtonDefaults.elevation(
                defaultElevation = 0.dp,
                pressedElevation = 0.dp,
                focusedElevation = 0.dp,
                hoveredElevation = 0.dp,
            ),
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = {
                Text(
                    if (kind == 1) "Новое дело" else "Новая запись",
                    style = MaterialTheme.typography.labelLarge,
                )
            },
        )
    }

    deleteTarget?.let { note ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Удалить запись?") },
            text = { Text("«${note.title}» будет удалена с этого устройства.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.delete(note.id)
                    deleteTarget = null
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun NoteCard(note: NoteItem, onClick: () -> Unit, onPin: () -> Unit, onDelete: () -> Unit) {
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            StickerBadge(
                size = 44.dp,
                color = when (note.kind) {
                    1 -> MaterialTheme.colorScheme.primaryContainer
                    2 -> MaterialTheme.colorScheme.tertiaryContainer
                    else -> MaterialTheme.colorScheme.secondaryContainer
                },
            ) {
                Icon(
                    when (note.kind) {
                        1 -> Icons.Rounded.Checklist
                        2 -> Icons.Rounded.Lightbulb
                        else -> Icons.Rounded.EditNote
                    },
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = when (note.kind) {
                        1 -> MaterialTheme.colorScheme.onPrimaryContainer
                        2 -> MaterialTheme.colorScheme.onTertiaryContainer
                        else -> MaterialTheme.colorScheme.onSecondaryContainer
                    },
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    note.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (note.body.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = linkified(note.body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (note.subjectName.isNotBlank()) {
                        SmallPill(note.subjectName)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        DateTools.humanDateTime(note.updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onPin) {
                Icon(
                    Icons.Rounded.PushPin,
                    contentDescription = "Закрепить",
                    tint = if (note.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Удалить",
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

private fun pluralRu(n: Int, one: String, few: String, many: String): String {
    val mod100 = n % 100
    val mod10 = n % 10
    return when {
        mod100 in 11..14 -> many
        mod10 == 1 -> one
        mod10 in 2..4 -> few
        else -> many
    }
}

private val URL_REGEX = Regex("""https?://[^\s<>"]+""")

/**
 * Делает `http://` и `https://` в тексте заметки кликабельными.
 * Нажатие обрабатывает сама Compose-текстовая ссылка, поэтому открывается
 * системный браузер или WebView, выбранный пользователем.
 */
@Composable
private fun linkified(text: String): AnnotatedString {
    val linkColor = MaterialTheme.colorScheme.primary
    return remember(text, linkColor) {
        buildAnnotatedString {
            var cursor = 0
            URL_REGEX.findAll(text).forEach { match ->
                append(text.substring(cursor, match.range.first))
                val raw = match.value
                val url = raw.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}')
                if (url.isNotEmpty()) {
                    withLink(LinkAnnotation.Url(url)) {
                        withStyle(
                            SpanStyle(
                                color = linkColor,
                                textDecoration = TextDecoration.Underline,
                            ),
                        ) {
                            append(url)
                        }
                    }
                }
                append(raw.substring(url.length))
                cursor = match.range.last + 1
            }
            append(text.substring(cursor))
        }
    }
}

@Composable
private fun NoteViewerScreen(
    note: NoteItem,
    onBack: () -> Unit,
    onEdit: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleAction(
                icon = Icons.Rounded.ArrowBack,
                contentDescription = "Назад",
                onClick = onBack,
            )
            Spacer(Modifier.weight(1f))
            CircleAction(
                icon = Icons.Rounded.Edit,
                contentDescription = "Редактировать",
                onClick = onEdit,
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            Text(
                note.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.5).sp,
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (note.subjectName.isNotBlank()) {
                    SmallPill(note.subjectName)
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    DateTools.humanDateTime(note.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(16.dp))
            if (note.body.isNotBlank()) {
                SelectionContainer {
                    Text(
                        text = linkified(note.body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            } else {
                Text(
                    "Текста нет",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun NoteEditorScreen(
    note: NoteItem?,
    kind: Int,
    onBack: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var title by remember(note?.id) { mutableStateOf(note?.title.orEmpty()) }
    var body by remember(note?.id) { mutableStateOf(note?.body.orEmpty()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleAction(
                icon = Icons.Rounded.ArrowBack,
                contentDescription = "Назад",
                onClick = onBack,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                if (note == null) "Новая запись" else "Редактирование",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = { onSave(title.trim().ifBlank { "Без названия" }, body) },
            ) { Text("Готово") }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Заголовок") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text(if (kind == 1) "Что сделать" else "Текст") },
                minLines = 10,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
