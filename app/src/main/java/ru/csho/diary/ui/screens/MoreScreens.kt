package ru.csho.diary.ui.screens

import ru.csho.diary.ui.components.PillButton
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import ru.csho.diary.core.Notifications
import ru.csho.diary.domain.model.Grade
import ru.csho.diary.ui.components.ActionPill
import ru.csho.diary.data.repo.AppUpdater
import ru.csho.diary.ui.components.UpdateCard
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.csho.diary.BuildConfig
import ru.csho.diary.core.DateTools
import ru.csho.diary.core.FormatTools
import ru.csho.diary.data.settings.SettingsRepository
import ru.csho.diary.domain.HolidayCalculator
import ru.csho.diary.domain.model.AppSettings
import ru.csho.diary.domain.model.Role
import ru.csho.diary.ui.AppViewModel
import ru.csho.diary.ui.MoreViewModel
import ru.csho.diary.ui.components.AppCard
import ru.csho.diary.ui.components.Avatar
import ru.csho.diary.ui.components.KeyValueRow
import ru.csho.diary.ui.components.SectionHeader
import ru.csho.diary.ui.components.SmallPill
import ru.csho.diary.ui.dashboard.DashboardCardType
import ru.csho.diary.ui.theme.AccentPreset
import ru.csho.diary.ui.theme.OnAccent
import ru.csho.diary.ui.theme.Palettes
import ru.csho.diary.ui.theme.Sizes
import ru.csho.diary.ui.theme.Spacing
import ru.csho.diary.ui.theme.accentPresets
import ru.csho.diary.ui.theme.pill

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MoreScreen(
    vm: AppViewModel,
    more: MoreViewModel,
    navigate: (String) -> Unit,
    decoy: Boolean,
    onExitDecoy: () -> Unit,
    onProfiles: () -> Unit,
    updater: AppUpdater,
) {
    val account by vm.activeAccount.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val counts by more.counts.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { more.loadCounts() }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            androidx.compose.material3.LargeTopAppBar(
                title = {
                    Column {
                        Text(
                            "Профиль",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                        Text(
                            "Аккаунт, оформление и сервисы",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            ProfileHeaderCard(
                account = account,
                settings = settings,
                decoy = decoy,
                onProfiles = onProfiles,
                onPickAvatar = { vm.setAvatar(it) },
            )

            if (decoy) {
                AppCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.screen, vertical = Spacing.s),
                    container = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                        Spacer(Modifier.width(Spacing.m))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Безопасный режим",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Text(
                                "Показаны только хорошие оценки и общее расписание.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                            )
                        }
                        TextButton(onClick = onExitDecoy) { Text("Выйти") }
                    }
                }
            }

            SectionHeader(title = "Учёба")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.screen),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                MiniAction("Заметки", Icons.Rounded.EditNote, Modifier.weight(1f)) { navigate("notes") }
                MiniAction("Учителя", Icons.Rounded.Groups, Modifier.weight(1f)) { navigate("teachers") }
                MiniAction("Архив", Icons.Rounded.Inventory2, Modifier.weight(1f)) { navigate("archive") }
            }
            Spacer(Modifier.height(Spacing.s))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.screen),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                MiniAction("Поиск", Icons.Rounded.Search, Modifier.weight(1f)) { navigate("search") }
                MiniAction("Аналитика", Icons.Rounded.AutoGraph, Modifier.weight(1f)) { navigate("analytics") }
                MiniAction("Виджеты", Icons.Rounded.Widgets, Modifier.weight(1f)) { navigate("widgets") }
            }
            Spacer(Modifier.height(Spacing.s))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.screen),
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                MiniAction("Калькулятор", Icons.Rounded.Calculate, Modifier.weight(1f)) { navigate("calculator") }
                MiniAction(
                    text = "Каникулы",
                    icon = Icons.Rounded.CalendarMonth,
                    modifier = Modifier.weight(1f),
                ) { navigate("holiday") }
            }

            SectionHeader(title = "Настройки")
            AppCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.screen),
            ) {
                SettingsRow(
                    icon = Icons.Rounded.Palette,
                    title = "Оформление",
                    subtitle = "Material You, тема, шрифт, обои",
                    onClick = { navigate("appearance") },
                    grouped = true,
                )
                SettingDivider()
                SettingsRow(
                    icon = Icons.Rounded.Insights,
                    title = "Итоги четверти, года, триместра",
                    subtitle = "Сводка, посещаемость и табель",
                    onClick = { navigate("tabel") },
                    grouped = true,
                )
                SettingDivider()
                SettingsRow(
                    icon = Icons.Rounded.Widgets,
                    title = "Главный экран",
                    subtitle = "Виджеты, порядок и видимость",
                    onClick = { navigate("dashboard_settings") },
                    grouped = true,
                )
                SettingDivider()
                SettingsRow(
                    icon = Icons.Rounded.Lock,
                    title = "Приватность и защита",
                    subtitle = if (settings.hasPin) "PIN, биометрия, ложный PIN, паника" else "Добавьте PIN-код",
                    onClick = { navigate("security") },
                    grouped = true,
                )
                SettingDivider()
                SettingsRow(
                    icon = Icons.Rounded.Notifications,
                    title = "Уведомления",
                    subtitle = if (settings.remindHomework) {
                        "Домашка в ${"%02d:%02d".format(settings.remindHour, settings.remindMinute)}"
                    } else {
                        "Напоминания выключены"
                    },
                    onClick = { navigate("notifications") },
                    grouped = true,
                )
                SettingDivider()
                SettingsRow(
                    icon = Icons.Rounded.Storage,
                    title = "Данные и кэш",
                    subtitle = "Резервные копии, очистка, диагностика",
                    onClick = { navigate("data") },
                    grouped = true,
                )
                SettingDivider()
                SettingsRow(
                    icon = Icons.Rounded.Backup,
                    title = "Резервная копия",
                    subtitle = "Экспорт и импорт JSON",
                    onClick = { navigate("backup") },
                    grouped = true,
                )
                SettingDivider()
                SettingsRow(
                    icon = Icons.Rounded.Build,
                    title = "Диагностика",
                    subtitle = "Сеть, сервер и последние запросы",
                    onClick = { navigate("diagnostics") },
                    grouped = true,
                )
                SettingDivider()
                SettingsRow(
                    icon = Icons.Rounded.Science,
                    title = "Демо-режим",
                    subtitle = if (settings.demoMode) "Включён • локальные данные" else "Проверка без реального аккаунта",
                    onClick = { navigate("demo") },
                    grouped = true,
                )
                SettingDivider()
                SettingsRow(
                    icon = Icons.Rounded.Info,
                    title = "Политика конфиденциальности",
                    subtitle = "Как хранятся и защищаются данные",
                    onClick = { navigate("privacy") },
                    grouped = true,
                )
            }

            Spacer(Modifier.height(Spacing.s))
            if (BuildConfig.SHOW_UPDATE_CARD) {
                UpdateCard(
                    controller = updater,
                    autoCheck = settings.autoUpdateCheck,
                    onAutoCheckChange = { value ->
                        vm.update { it.setAutoUpdateCheck(value) }
                        if (value) updater.check(auto = false)
                    },
                    modifier = Modifier.padding(horizontal = Spacing.screen),
                )
            }

            if (counts.isNotEmpty()) {
                SectionHeader(title = "В памяти устройства")
                AppCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.screen),
                ) {
                    counts.forEach { (label, value) ->
                        KeyValueRow(label, value.toString())
                    }
                    Text(
                        "Все данные хранятся локально в Room и DataStore.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(Spacing.xl))
            Text(
                "Орбита • дневник • ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.screen),
            )
            Spacer(Modifier.height(Spacing.xs))
            Text(
                "Неофициальный клиент для работы с электронным дневником ЦШО (edu.orb.ru). " +
                    "Не связан с оператором системы.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.screen),
            )
            // Нижняя плавающая панель не должна закрывать последнюю карточку.
            Spacer(Modifier.height(120.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileHeaderCard(
    account: ru.csho.diary.domain.model.Account?,
    settings: AppSettings,
    decoy: Boolean,
    onProfiles: () -> Unit,
    onPickAvatar: (Uri) -> Unit,
) {
    val pickAvatar = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) onPickAvatar(uri) }

    AppCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screen, vertical = Spacing.s),
        container = MaterialTheme.colorScheme.primaryContainer,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable {
                        pickAvatar.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
            ) {
                Avatar(
                    initials = account?.initials ?: "Ц",
                    size = 88,
                    imagePath = settings.avatarPath,
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .border(2.dp, MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.PhotoCamera,
                        contentDescription = "Сменить аватар",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(Modifier.height(Spacing.m))
            Text(
                account?.name?.ifBlank { "Ученик" } ?: "Профиль",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(
                    account?.grade?.takeIf { it.isNotBlank() },
                    account?.school?.takeIf { it.isNotBlank() },
                ).joinToString(" • ").ifBlank { "Войдите, чтобы загрузить дневник" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(Spacing.s))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                SmallPill(
                    when (account?.role) {
                        Role.TEACHER -> "Учитель"
                        Role.PARENT -> "Родитель"
                        else -> "Ученик"
                    },
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                SmallPill(
                    if (settings.hasPin) "PIN включён" else "PIN выключен",
                    color = if (settings.hasPin) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = if (settings.hasPin) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (settings.demoMode) {
                    SmallPill(
                        "ДЕМО",
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
                if (decoy) {
                    SmallPill(
                        "безопасный режим",
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                }
            }
            Spacer(Modifier.height(Spacing.m))
            PillButton(
                onClick = onProfiles,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Sizes.minTouch),
            ) {
                Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(Sizes.iconSm))
                Spacer(Modifier.width(Spacing.s))
                Text("Профили и вход", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun SettingDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 56.dp, end = Spacing.m),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
    )
}

@Composable
private fun MiniAction(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    // Плитка-«стикер» эталона: тональная поверхность без обводки.
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ru.csho.diary.ui.components.StickerBadge(
                size = 42.dp,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    grouped: Boolean = false,
    onClick: () -> Unit,
) {
    val content: @Composable () -> Unit = {
        ListItem(
            headlineContent = {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            supportingContent = if (subtitle.isNotBlank()) {
                {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                null
            },
            leadingContent = {
                Box(
                    modifier = Modifier
                        .size(Sizes.iconTile)
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(Sizes.iconMd),
                    )
                }
            },
            trailingContent = {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(Sizes.iconMd),
                )
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onClick),
        )
    }
    if (grouped) {
        content()
    } else {
        Surface(
            onClick = onClick,
            shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen, vertical = 2.dp),
        ) {
            ListItem(
                headlineContent = {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                supportingContent = if (subtitle.isNotBlank()) {
                    {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    null
                },
                leadingContent = {
                    Box(
                        modifier = Modifier
                            .size(Sizes.iconTile)
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(Sizes.iconMd),
                        )
                    }
                },
                trailingContent = {
                    Icon(
                        Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(Sizes.iconMd),
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
    }
}

@Composable
private fun SettingsHeader(title: String, subtitle: String) {
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector? = null,
    inCard: Boolean = false,
) {
    val base = if (inCard) {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.s, vertical = Spacing.xs)
    } else {
        Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screen, vertical = 2.dp)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.8f))
    }
    Row(
        modifier = base.padding(horizontal = if (inCard) Spacing.xs else 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(end = Spacing.m)
                    .size(Sizes.iconMd),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(Spacing.s))
        ru.csho.diary.ui.components.BouncySwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun SettingsScreen(
    vm: AppViewModel,
    navigate: (String) -> Unit,
    navigateBack: () -> Unit,
    updater: AppUpdater,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ScreenTopBar("Настройки", navigateBack)
        SettingsHeader("Всё под контролем", "Настройте внешний вид, приватность и напоминания.")
        if (settings.demoMode) {
            AppCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                container = MaterialTheme.colorScheme.tertiaryContainer,
            ) {
                Text(
                    "Демо-режим",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                )
                Text(
                    "Показаны демонстрационные данные. Реальный аккаунт не затронут.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                )
            }
        }
        SettingsRow(Icons.Rounded.Palette, "Оформление", "Тема, цвет, шрифт, обои") { navigate("appearance") }
        SettingsRow(
            Icons.Rounded.Insights,
            "Итоги четверти, года, триместра",
            "Сводка, посещаемость и табель",
        ) { navigate("tabel") }
        SettingsRow(Icons.Rounded.Widgets, "Главный экран", "Виджеты, порядок и видимость") {
            navigate("dashboard_settings")
        }
        SettingsRow(
            Icons.Rounded.Lock,
            "Приватность",
            if (settings.hasPin) "PIN-код и биометрия включены" else "PIN-код не установлен",
        ) { navigate("security") }
        SettingsRow(Icons.Rounded.Notifications, "Уведомления", "Домашка, оценки, первый урок") {
            navigate("notifications")
        }
        SettingsRow(Icons.Rounded.CalendarMonth, "Каникулы", "Обратный отсчёт до отдыха") {
            navigate("holiday")
        }
        SettingsRow(Icons.Rounded.Storage, "Данные и кэш", "Очистка, бэкапы, диагностика") {
            navigate("data")
        }
        SettingsRow(
            Icons.Rounded.Info,
            "Политика конфиденциальности",
            "Как хранятся и защищаются данные",
        ) { navigate("privacy") }
        Spacer(Modifier.height(8.dp))
        if (BuildConfig.SHOW_UPDATE_CARD) {
            UpdateCard(
                controller = updater,
                autoCheck = settings.autoUpdateCheck,
                onAutoCheckChange = { value ->
                    vm.update { it.setAutoUpdateCheck(value) }
                    if (value) updater.check(auto = false)
                },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        ) {
            Text(
                "Офлайн-first",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Приложение сначала показывает сохранённые данные, а затем обновляет их из школы. " +
                    "Без интернета всё продолжает работать.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            )
        }
        Spacer(Modifier.height(Spacing.s))
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Text(
                "О приложении",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "«Орбита» — неофициальный клиент для работы с электронным дневником ЦШО (edu.orb.ru). " +
                    "Приложение не связано с оператором системы и не является официальным клиентом. " +
                    "Данные хранятся локально; идентификаторы аккаунта шифруются через Android Keystore.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(28.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppearanceScreen(vm: AppViewModel, navigateBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            vm.update { it.setWallpaper(uri.toString()) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ScreenTopBar("Оформление", navigateBack)
        SettingsHeader("Material You", "Цвета подстраиваются под обои и системную тему.")

        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen),
        ) {
            ToggleRow(
                "Динамические цвета",
                "Использовать палитру Android 12+",
                settings.dynamicColor,
                { value -> vm.update { it.setDynamicColor(value) } },
                Icons.Rounded.DarkMode,
                inCard = true,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            ToggleRow(
                "AMOLED-чёрный",
                "Чистый чёрный фон в тёмной теме",
                settings.amoled,
                { value -> vm.update { it.setAmoled(value) } },
                Icons.Rounded.DarkMode,
                inCard = true,
            )
        }

        SectionHeader(title = "Тема")
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen),
        ) {
            listOf(0 to "Системная", 1 to "Тёмная", 2 to "Светлая").forEachIndexed { index, (value, label) ->
                SegmentedButton(
                    selected = settings.themeMode == value,
                    onClick = { vm.update { it.setThemeMode(value) } },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = 3),
                    label = {
                        Text(
                            label,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }
        }

        SectionHeader(title = "Акцентный цвет")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                accentPresets.forEach { preset ->
                    AccentSwatch(
                        preset = preset,
                        selected = Palettes.forSeed(settings.accentSeed).id ==
                            Palettes.forSeed(preset.seed.toArgb()).id,
                        onClick = {
                            vm.update {
                                it.setAccent(preset.seed.toArgb())
                                // Ручной пресет имеет смысл только без системной палитры.
                                it.setDynamicColor(false)
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.height(Spacing.s))
            Text(
                if (settings.dynamicColor) {
                    "Сейчас активна динамическая палитра Android 12+. Выбор пресета отключит её и применит выбранные цвета."
                } else {
                    "Палитра применяется ко всем экранам и сохраняется на устройстве."
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionHeader(title = "Шрифт")
        ChoiceChips(
            options = listOf(0 to "Обычный", 1 to "Serif", 2 to "Моно", 3 to "Комфорт"),
            selected = settings.fontStyle,
            onSelect = { value -> vm.update { it.setFont(value) } },
        )

        SectionHeader(title = "Форма элементов")
        ChoiceChips(
            options = listOf(0 to "Строгая", 1 to "Мягкая", 2 to "Круглая", 3 to "Пузырь"),
            selected = settings.cornerStyle,
            onSelect = { value -> vm.update { it.setCorners(value) } },
        )

        SectionHeader(title = "Форма оценок")
        ChoiceChips(
            options = listOf(0 to "Круглые", 1 to "Скруглённые", 2 to "Печеньки"),
            selected = settings.gradeShape,
            onSelect = { value -> vm.update { it.setGradeShape(value) } },
        )

        SectionHeader(title = "Средние по периодам")
        ToggleRow(
            "Средние по четвертям",
            "Показывать средний балл по четвертям и полугодиям",
            settings.showPeriodAverages,
            { value -> vm.update { it.setShowPeriodAverages(value) } },
            Icons.Rounded.Insights,
        )

        SectionHeader(title = "Обои")
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen),
            container = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Text(
                if (settings.wallpaperUri.isBlank()) "Сейчас используется чистый цвет темы."
                else "Выбраны свои обои. Размытие и затемнение можно настроить ниже.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.m))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Button(
                    onClick = { wallpaperPicker.launch(arrayOf("image/*")) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Sizes.minTouch),
                ) {
                    Icon(Icons.Rounded.Wallpaper, contentDescription = null, modifier = Modifier.size(Sizes.iconSm))
                    Spacer(Modifier.width(Spacing.xs))
                    Text("Выбрать", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                PillButton(
                    onClick = { vm.update { it.setWallpaper("") } },
                    enabled = settings.wallpaperUri.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = Sizes.minTouch),
                ) {
                    Text("Сбросить", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(Spacing.m))
            Text("Размытие: ${settings.wallpaperBlur}", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = settings.wallpaperBlur.toFloat(),
                onValueChange = { value -> vm.update { it.setWallpaperBlur(value.toInt()) } },
                valueRange = 0f..30f,
                steps = 29,
            )
            Text("Затемнение: ${settings.wallpaperDim}", style = MaterialTheme.typography.labelMedium)
            Slider(
                value = settings.wallpaperDim.toFloat(),
                onValueChange = { value -> vm.update { it.setWallpaperDim(value.toInt()) } },
                valueRange = 0f..90f,
                steps = 17,
            )
        }

        SectionHeader(title = "Нижняя панель")
        ChoiceChips(
            options = listOf(0 to "С подписями", 2 to "Без подписей"),
            selected = settings.navStyle,
            onSelect = { value -> vm.update { it.setNavStyle(value) } },
        )
        Spacer(Modifier.height(Spacing.xxl))
    }
}

/** Кружок палитры с подписью: выбранный обводится акцентным кольцом. */
@Composable
private fun AccentSwatch(
    preset: AccentPreset,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .width(76.dp)
            .clip(MaterialTheme.shapes.large)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = androidx.compose.ui.semantics.Role.RadioButton,
            )
            .semantics { contentDescription = "Акцент: ${preset.name}" }
            .padding(vertical = Spacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Кольцо выбора не сжимает сам кружок: внешний контейнер фиксирован,
        // внутренний цветной круг одного размера у всех палитр.
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(if (selected) scheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                .then(
                    if (selected) {
                        Modifier.border(2.dp, scheme.primary, CircleShape)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(preset.seed),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        tint = OnAccent,
                        modifier = Modifier.size(Sizes.iconSm),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            preset.name,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Набор фильтр-чипов с переносом на следующую строку при крупном шрифте. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceChips(
    options: List<Pair<Int, String>>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screen),
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = selected == value,
                border = null,
                onClick = { onSelect(value) },
                shape = MaterialTheme.shapes.pill,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
                label = {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                },
            )
        }
    }
}

@Composable
fun SecurityScreen(vm: AppViewModel, navigateBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var pinDialog by remember { mutableStateOf(false) }
    var decoyDialog by remember { mutableStateOf(false) }
    var removeDialog by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ScreenTopBar("Приватность", navigateBack)
        SettingsHeader("Защита дневника", "PIN хранится только как PBKDF2-хэш и не покидает устройство.")

        ToggleRow(
            "Биометрия",
            if (settings.hasPin) "Вход по отпечатку или лицу" else "Сначала установите PIN",
            settings.biometric && settings.hasPin,
            { value ->
                if (settings.hasPin) vm.update { it.setBiometric(value) }
                else message = "Сначала установите PIN-код"
            },
            Icons.Rounded.Fingerprint,
        )
        ToggleRow(
            "Режим паники",
            "Быстрое скрытие плохих оценок и личных записей",
            settings.panicEnabled,
            { value -> vm.update { it.setPanicEnabled(value) } },
            Icons.Rounded.Warning,
        )
        ToggleRow(
            "Паника по встряхиванию",
            "Резкое встряхивание включает безопасный режим",
            settings.shakePanic && settings.panicEnabled,
            { value -> vm.update { it.setShakePanic(value) } },
        )
        ToggleRow(
            "Скрывать плохие оценки",
            "В статистике и списках останутся только 4 и 5",
            settings.hideBadGrades,
            { value -> vm.update { it.setHideBadGrades(value) } },
        )

        SectionHeader(title = "PIN-код")
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (settings.hasPin) "PIN установлен" else "PIN не установлен",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (settings.hasPin) "Приложение блокируется при сворачивании."
                        else "Рекомендуем установить 4-значный PIN.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { pinDialog = true },
                    modifier = Modifier.weight(1f),
                ) { Text(if (settings.hasPin) "Изменить PIN" else "Установить PIN") }
                if (settings.hasPin) {
                    PillButton(onClick = { removeDialog = true }) { Text("Удалить") }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            container = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
        ) {
            Text(
                "Ложный PIN",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Введите другой PIN — откроется безопасный профиль без плохих оценок и личных заметок. " +
                    "Человек рядом не поймёт, что это не настоящий дневник.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { decoyDialog = true },
                    enabled = settings.hasPin,
                    modifier = Modifier.weight(1f),
                ) { Text(if (settings.hasDecoyPin) "Изменить ложный PIN" else "Задать ложный PIN") }
                if (settings.hasDecoyPin) {
                    PillButton(onClick = {
                        vm.update { it.clearDecoyPin() }
                        message = "Ложный PIN удалён"
                    }) { Text("Удалить") }
                }
            }
            if (!settings.hasPin) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Сначала установите основной PIN.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (message != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                message.orEmpty(),
                modifier = Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Spacer(Modifier.height(28.dp))
    }

    if (pinDialog) {
        PinDialog(
            title = if (settings.hasPin) "Новый PIN-код" else "PIN-код",
            onDismiss = { pinDialog = false },
            onSave = { pin ->
                vm.update { repository ->
                    if (repository.setPin(pin)) {
                        message = "PIN сохранён"
                    } else {
                        message = "PIN должен состоять из 4 цифр"
                    }
                }
                // Только что установленный PIN не должен сразу запирать
                // приложение — блокировка включится при следующем сворачивании.
                vm.markUnlocked()
                pinDialog = false
            },
        )
    }
    if (decoyDialog) {
        PinDialog(
            title = "Ложный PIN-код",
            onDismiss = { decoyDialog = false },
            onSave = { pin ->
                vm.update { repository ->
                    if (repository.setDecoyPin(pin)) {
                        message = "Ложный PIN сохранён"
                    } else {
                        message = "PIN должен состоять из 4 цифр"
                    }
                }
                decoyDialog = false
            },
        )
    }
    if (removeDialog) {
        AlertDialog(
            onDismissRequest = { removeDialog = false },
            icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
            title = { Text("Удалить PIN?") },
            text = { Text("Приложение перестанет блокироваться при сворачивании. Ложный PIN тоже будет удалён.") },
            confirmButton = {
                TextButton(onClick = {
                    removeDialog = false
                    vm.update { repository ->
                        repository.clearPin()
                        repository.clearDecoyPin()
                    }
                    vm.markUnlocked()
                    message = "PIN удалён"
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { removeDialog = false }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun PinDialog(title: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val valid = pin.length == 4 && pin == confirm

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "4 цифры. Запомните их: восстановить PIN невозможно.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(4) },
                    label = { Text("PIN") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it.filter(Char::isDigit).take(4) },
                    label = { Text("Повторите PIN") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(pin) }, enabled = valid) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

/** Варианты времени жизни уведомления об оценке: секунды -> подпись. */
private val GradeTimeoutOptions: List<Pair<Int, String>> = listOf(
    10 to "10 сек",
    30 to "30 сек",
    60 to "1 мин",
    300 to "5 мин",
    0 to "Не скрывать",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationsSettingsScreen(vm: AppViewModel, navigateBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        ScreenTopBar("Уведомления", navigateBack)
        SettingsHeader("Напоминания", "Всё работает локально, без серверных пушей.")

        ToggleRow(
            "Уведомления об оценках",
            "Новые, исправленные и убранные оценки",
            settings.notificationsEnabled,
            { value -> vm.update { it.setNotificationsEnabled(value) } },
            Icons.Rounded.Notifications,
        )
        SectionHeader(title = "Время показа оценок")
        Text(
            "С какого часа показывать уведомления об оценках.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(7, 8, 9, 10, 12, 14, 16, 18, 20).forEach { hour ->
                FilterChip(
                    selected = settings.gradeNotifyHour == hour,
                    onClick = { vm.update { it.setGradeNotifyTime(hour, 0) } },
                    label = { Text(String.format("%02d:00", hour)) },
                )
            }
        }
        SectionHeader(title = "Время жизни")
        Text(
            "Сколько держать уведомление об оценке в шторке.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GradeTimeoutOptions.forEach { (seconds, label) ->
                FilterChip(
                    selected = settings.gradeNotificationTimeoutSec == seconds,
                    onClick = { vm.update { it.setGradeNotificationTimeout(seconds) } },
                    label = { Text(label) },
                    leadingIcon = if (settings.gradeNotificationTimeoutSec == seconds) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else {
                        null
                    },
                )
            }
        }
        Text(
            "Каждая новая оценка приходит отдельным уведомлением и не затирает предыдущую.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
        )
        ActionPill(
            text = "Показать пример: две оценки",
            icon = Icons.Rounded.Notifications,
            onClick = {
                val today = ru.csho.diary.core.DateTools.todayString()
                Notifications.notifyGrades(
                    context,
                    listOf(
                        Grade(
                            id = "notify-demo-1",
                            subject = "Алгебра",
                            subjectGuid = "",
                            journalGuid = "",
                            teacher = "",
                            date = today,
                            value = 5,
                            weight = 1.0,
                            typeName = "Урок",
                            comment = "",
                            isNew = true,
                        ),
                        Grade(
                            id = "notify-demo-2",
                            subject = "История",
                            subjectGuid = "",
                            journalGuid = "",
                            teacher = "",
                            date = today,
                            value = 4,
                            weight = 1.0,
                            typeName = "Урок",
                            comment = "",
                            isNew = true,
                        ),
                    ),
                    settings.gradeNotificationTimeoutSec,
                )
                message = "Отправлены два уведомления"
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
        )
        Spacer(Modifier.height(8.dp))

        ToggleRow(
            "Домашнее задание",
            "Вечером напомним о несделанных заданиях",
            settings.remindHomework,
            { value ->
                vm.update { it.setHomeworkReminder(value, settings.remindHour, settings.remindMinute) }
            },
            Icons.Rounded.Notifications,
        )
        if (settings.remindHomework) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(17, 18, 19, 20, 21).forEach { hour ->
                    FilterChip(
                        selected = settings.remindHour == hour,
                        onClick = {
                            vm.update { it.setHomeworkReminder(true, hour, 0) }
                        },
                        label = { Text("%02d:00".format(hour)) },
                    )
                }
            }
        }

        ToggleRow(
            "Первый урок",
            "Напомним до начала первого урока",
            settings.firstLessonReminder,
            { value ->
                vm.update { it.setFirstLessonReminder(value, settings.firstLessonMinutes) }
            },
            Icons.Rounded.CalendarMonth,
        )
        if (settings.firstLessonReminder) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(20, 30, 40, 60).forEach { minutes ->
                    FilterChip(
                        selected = settings.firstLessonMinutes == minutes,
                        onClick = {
                            vm.update { it.setFirstLessonReminder(true, minutes) }
                        },
                        label = { Text("$minutes мин") },
                    )
                }
            }
        }

        ToggleRow(
            "Не беспокоить на уроках",
            "Отключать напоминания во время занятий",
            settings.dndDuringLessons,
            { value -> vm.update { it.setDnd(value) } },
        )
        ToggleRow(
            "Вибрация",
            "Тактильный отклик на действия",
            settings.haptics,
            { value -> vm.update { it.setHaptics(value) } },
        )
        ToggleRow(
            "Экономия трафика",
            "Обновлять только оценки и ближайшие дни",
            settings.smartTraffic,
            { value -> vm.update { it.setSmartTraffic(value) } },
        )

        if (BuildConfig.SHOW_NOTIFICATION_BANNER) {
            Spacer(Modifier.height(12.dp))
            AppCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                container = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
            ) {
                Text(
                    "Системные разрешения",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Если уведомления не приходят, проверьте разрешение и отключение оптимизации батареи.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
                Spacer(Modifier.height(8.dp))
                PillButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }.onFailure { message = "Не удалось открыть настройки" }
                    },
                ) { Text("Открыть настройки уведомлений") }
                if (message != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(message.orEmpty(), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
fun DataScreen(vm: AppViewModel, more: MoreViewModel, navigate: (String) -> Unit, navigateBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val counts by more.counts.collectAsStateWithLifecycle()
    val sync by vm.syncState.collectAsStateWithLifecycle()
    val account by vm.activeAccount.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { more.loadCounts() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ScreenTopBar("Данные и кэш", navigateBack)
        SettingsHeader("Локальное хранилище", "Данные от ${DateTools.humanDateTime(sync.lastSyncAt)}")

        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        ) {
            counts.forEach { (label, value) -> KeyValueRow(label, value.toString()) }
            Spacer(Modifier.height(4.dp))
            Text(
                "Room + DataStore. Сервер не хранит ваши заметки, цели и статусы домашки.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(8.dp))
        SettingsRow(Icons.Rounded.Backup, "Резервная копия", "Экспорт и импорт JSON") {
            navigate("backup")
        }
        SettingsRow(Icons.Rounded.Build, "Диагностика", "Сеть, сервер, журнал запросов") {
            navigate("diagnostics")
        }

        Spacer(Modifier.height(8.dp))
        ToggleRow(
            "Автоматическая копия",
            "Раз в неделю в приватную папку приложения",
            settings.autoBackup,
            { value -> vm.update { it.setAutoBackup(value) } },
            Icons.Rounded.Backup,
        )

        SectionHeader(title = "Очистка")
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            container = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
        ) {
            Text(
                "Очистить загруженный кэш",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Удалятся уроки, оценки, предметы и звонки. Заметки, учителя, цели и настройки сохранятся.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
            )
            Spacer(Modifier.height(10.dp))
            PillButton(onClick = { confirmClear = true }) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Очистить кэш")
            }
            if (message != null) {
                Spacer(Modifier.height(6.dp))
                Text(message.orEmpty(), style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(Modifier.height(8.dp))
        TextButton(
            onClick = { vm.refresh() },
            modifier = Modifier.padding(horizontal = 16.dp),
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Обновить данные сейчас")
        }

        if (account != null) {
            SectionHeader(title = "Аккаунт")
            AppCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                container = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
            ) {
                Text(
                    "Удалить профиль и все данные",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Будут удалены профиль, оценки, расписание, заметки, архив и служебные записи " +
                        "этого аккаунта на устройстве. Действие нельзя отменить.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f),
                )
                Spacer(Modifier.height(10.dp))
                PillButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Удалить профиль и все данные")
                }
            }
        }

        SectionHeader(title = "Служебное")
        ToggleRow(
            "Скрывать предметы в статистике",
            "Виджеты и аналитика будут считать только видимые",
            settings.hideSubjectsInStats,
            { value -> vm.update { it.setHideSubjectsInStats(value) } },
        )
        Spacer(Modifier.height(28.dp))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Очистить кэш?") },
            text = { Text("При следующем обновлении данные загрузятся заново.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    more.clearCache { message = it }
                }) { Text("Очистить") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Отмена") } },
        )
    }

    if (confirmDelete && account != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
            title = { Text("Удалить профиль?") },
            text = {
                Text(
                    "Профиль «${account?.name.orEmpty()}» и все связанные данные будут удалены " +
                        "с этого устройства без возможности восстановления.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    account?.let { vm.deleteAccount(it.guid) }
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } },
        )
    }
}

@Composable
fun HolidayScreen(vm: AppViewModel, navigateBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val periods by vm.periods.collectAsStateWithLifecycle()
    var name by remember(settings.holidayName) { mutableStateOf(settings.holidayName) }
    var date by remember(settings.holidayDate) { mutableStateOf(settings.holidayDate) }
    var message by remember { mutableStateOf<String?>(null) }

    val today = DateTools.today()
    val ranges = HolidayCalculator.ranges(
        periods = periods,
        today = today,
        customStart = DateTools.parseDate(settings.holidayDate),
        customName = settings.holidayName,
    )
    val current = HolidayCalculator.currentOrNext(today, ranges)
    val active = current?.active == true
    val brand = if (active) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val muted = if (active) {
        MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ScreenTopBar("Каникулы", navigateBack)
        SettingsHeader(
            "Автоматический расчёт",
            "Даты берутся из разрывов между четвертями, стандартный календарь — запасной вариант.",
        )

        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen),
            container = if (active) {
                MaterialTheme.colorScheme.tertiaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ) {
            Text(
                current?.range?.name ?: settings.holidayName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = brand,
            )
            Spacer(Modifier.height(Spacing.xs))
            Text(
                when {
                    current == null -> "Даты пока не определены"
                    current.active -> "Ура, каникулы! Ещё ${current.days} " +
                        FormatTools.plural(current.days.toInt(), "день", "дня", "дней") + " отдыха"
                    current.days == 0L -> "Каникулы начинаются сегодня!"
                    else -> "До каникул осталось ${current.days} " +
                        FormatTools.plural(current.days.toInt(), "день", "дня", "дней")
                },
                style = MaterialTheme.typography.bodyMedium,
                color = brand,
            )
            current?.let { info ->
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    "${DateTools.format(info.range.start)} — ${DateTools.format(info.range.end)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = muted,
                )
            }
            if (settings.holidayDate.isNotBlank()) {
                Spacer(Modifier.height(Spacing.s))
                SmallPill("Ручная дата")
            }
        }

        SettingsHeader("Свои даты", "Если школа объявила другие каникулы, укажите дату начала.")
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Название каникул") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Spacing.s))
            OutlinedTextField(
                value = date,
                onValueChange = { date = it.take(10) },
                label = { Text("Дата начала (дд.мм.гггг)") },
                placeholder = { Text("27.10.2026") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(Spacing.m))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = {
                        if (date.isNotBlank() && DateTools.parseDate(date) == null) {
                            message = "Дата должна быть в формате дд.мм.гггг"
                        } else {
                            vm.update { it.setHoliday(name.ifBlank { "Каникулы" }, date) }
                            message = "Сохранено"
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Сохранить") }
                if (settings.holidayDate.isNotBlank()) {
                    Spacer(Modifier.width(Spacing.s))
                    PillButton(
                        onClick = {
                            vm.update { it.setHoliday(settings.holidayName.ifBlank { "Каникулы" }, "") }
                            date = ""
                            message = "Ручная дата убрана"
                        },
                    ) { Text("Авто") }
                }
            }
            if (message != null) {
                Spacer(Modifier.height(Spacing.xs))
                Text(
                    message.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        SettingsHeader("Учебный год", "Каникулы, которые видит приложение.")
        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen),
        ) {
            if (ranges.isEmpty()) {
                Text(
                    "Нет данных о периодах обучения",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ranges.forEachIndexed { index, range ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = Spacing.xs),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            range.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "${DateTools.format(range.start)} — ${DateTools.format(range.end)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (range.contains(today)) {
                        SmallPill("сейчас")
                    } else if (range.start.isAfter(today)) {
                        SmallPill(
                            "далее",
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(Spacing.xxl))
    }
}

@Composable
fun DashboardSettingsScreen(vm: AppViewModel, navigateBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val hidden = DashboardCardType.hidden(settings)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ScreenTopBar("Главный экран", navigateBack)
        SettingsHeader("Виджеты", "Включите нужные карточки — главная перестроится сразу.")

        AppCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.screen),
        ) {
            DashboardCardType.entries.forEachIndexed { index, type ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
                ListItem(
                    headlineContent = {
                        Text(
                            type.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                    },
                    supportingContent = {
                        Text(
                            type.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    leadingContent = {
                        Icon(
                            type.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    trailingContent = {
                        ru.csho.diary.ui.components.BouncySwitch(
                            checked = type.id !in hidden,
                            onCheckedChange = { vm.setDashboardCardVisible(type, it) },
                        )
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }
        }

        Spacer(Modifier.height(Spacing.s))
        TextButton(
            onClick = { vm.resetDashboard() },
            modifier = Modifier.padding(horizontal = Spacing.screen),
        ) {
            Icon(
                Icons.Rounded.Refresh,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconSm),
            )
            Spacer(Modifier.width(Spacing.xs))
            Text("Вернуть виджет по умолчанию")
        }
        Text(
            "По умолчанию на главной показываются только новые оценки.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.screen),
        )
        Spacer(Modifier.height(Spacing.xxl))
    }
}
