package ru.csho.diary.ui.screens

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ru.csho.diary.R
import ru.csho.diary.ui.AppViewModel
import ru.csho.diary.ui.auth.EsiaActivity
import ru.csho.diary.ui.components.AppCard
import ru.csho.diary.ui.components.PillButton
import ru.csho.diary.ui.components.bounceClick
import ru.csho.diary.ui.theme.Spacing
import ru.csho.diary.widget.GradesWidgetReceiver

private const val STEP_COUNT = 6

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    vm: AppViewModel,
    onDone: () -> Unit,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var step by rememberSaveable { mutableIntStateOf(0) }
    var direction by rememberSaveable { mutableIntStateOf(1) }

    // Шаг 2: авторизация.
    var token by rememberSaveable { mutableStateOf("") }
    var consent by rememberSaveable { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var authLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    val esiaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode != android.app.Activity.RESULT_OK) {
            authError = "Вход через Госуслуги отменён"
        }
    }

    // Шаг 5: безопасность.
    var pin by rememberSaveable { mutableStateOf("") }
    var confirmPin by rememberSaveable { mutableStateOf("") }
    var panicPin by rememberSaveable { mutableStateOf("") }
    var confirmPanic by rememberSaveable { mutableStateOf("") }
    var securityMessage by remember { mutableStateOf<String?>(null) }

    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            vm.toast("Уведомления можно включить позже в настройках")
        }
    }

    fun go(next: Int) {
        direction = if (next >= step) 1 else -1
        step = next.coerceIn(0, STEP_COUNT - 1)
    }

    fun finish() {
        if (settings.notificationsEnabled && Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        onDone()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = Spacing.screen, vertical = Spacing.m),
    ) {
        // Шапка и индикатор шагов.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Орбита",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    "Шаг ${step + 1} из $STEP_COUNT",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(STEP_COUNT) { index ->
                    Box(
                        modifier = Modifier
                            .size(width = if (index == step) 22.dp else 8.dp, height = 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (index <= step) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant,
                            ),
                    )
                }
            }
        }
        Spacer(Modifier.height(Spacing.l))

        AnimatedContent(
            targetState = step,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            transitionSpec = {
                val dir = direction
                (
                    slideInHorizontally(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    ) { width -> dir * width / 3 } + fadeIn()
                    ) togetherWith (
                    slideOutHorizontally { width -> -dir * width / 4 } + fadeOut()
                    )
            },
            label = "onboardingStep",
        ) { current ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                when (current) {
                    0 -> WelcomeStep()
                    1 -> AuthStep(
                        vm = vm,
                        accountsCount = accounts.size,
                        token = token,
                        onToken = { token = it },
                        consent = consent,
                        onConsent = { consent = it },
                        onShowPrivacy = { showPrivacy = true },
                        loading = authLoading,
                        error = authError,
                        onError = { authError = it },
                        onLoading = { authLoading = it },
                        onEsia = {
                            authError = null
                            esiaLauncher.launch(Intent(context, EsiaActivity::class.java))
                        },
                        scope = scope,
                    )
                    2 -> AppearanceStep(
                        settings = settings,
                        onUpdate = { block -> vm.update(block) },
                    )
                    3 -> NotificationsStep(
                        settings = settings,
                        onUpdate = { block -> vm.update(block) },
                        onPinWidget = {
                            val manager = AppWidgetManager.getInstance(context)
                            if (Build.VERSION.SDK_INT >= 26 && manager.isRequestPinAppWidgetSupported) {
                                manager.requestPinAppWidget(
                                    ComponentName(context, GradesWidgetReceiver::class.java),
                                    null,
                                    null,
                                )
                            } else {
                                Toast.makeText(
                                    context,
                                    "Добавьте виджет «Оценки» через меню рабочего стола",
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        },
                        onRequestPermission = {
                            if (Build.VERSION.SDK_INT >= 33) {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                Toast.makeText(context, "Разрешение уже доступно", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onEnableNotifications = { enabled ->
                            vm.update { it.setNotificationsEnabled(enabled) }
                            if (enabled && Build.VERSION.SDK_INT >= 33) {
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                    )
                    4 -> SecurityStep(
                        pin = pin,
                        onPin = { pin = it },
                        confirmPin = confirmPin,
                        onConfirmPin = { confirmPin = it },
                        panicPin = panicPin,
                        onPanicPin = { panicPin = it },
                        confirmPanic = confirmPanic,
                        onConfirmPanic = { confirmPanic = it },
                        biometric = settings.biometric,
                        onBiometric = { value -> vm.update { it.setBiometric(value) } },
                        message = securityMessage,
                    )
                    else -> FinishStep()
                }
            }
        }

        // Нижняя панель действий.
        Spacer(Modifier.height(Spacing.m))
        when (step) {
            0 -> PrimaryOnboardingButton(
                text = "Начать",
                onClick = { go(1) },
            )
            1 -> {
                PrimaryOnboardingButton(
                    text = if (accounts.isNotEmpty()) "Далее" else "Далее (войти позже)",
                    onClick = { go(2) },
                )
            }
            2, 3 -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    TextButton(onClick = { go(step - 1) }, modifier = Modifier.weight(1f)) {
                        Text("Назад")
                    }
                    PrimaryOnboardingButton(
                        text = "Далее",
                        onClick = { go(step + 1) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            4 -> {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    TextButton(
                        onClick = { go(5) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Пропустить этот шаг") }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                    ) {
                        TextButton(onClick = { go(3) }, modifier = Modifier.weight(1f)) {
                            Text("Назад")
                        }
                        PrimaryOnboardingButton(
                            text = "Сохранить и далее",
                            onClick = {
                                if (pin.isBlank() && panicPin.isBlank()) {
                                    go(5)
                                } else {
                                    securityMessage = null
                                    if (pin.length != 4 || pin != confirmPin) {
                                        securityMessage = "PIN должен состоять из 4 цифр и совпадать"
                                    } else if (panicPin.isNotBlank() && (panicPin.length != 4 || panicPin != confirmPanic)) {
                                        securityMessage = "Тревожный PIN должен совпадать"
                                    } else if (panicPin.isNotBlank() && panicPin == pin) {
                                        securityMessage = "Тревожный PIN не должен совпадать с основным"
                                    } else {
                                        scope.launch {
                                            val ok = vm.applyOnboardingSecurity(
                                                pin = pin,
                                                biometric = settings.biometric,
                                                panicPin = panicPin,
                                            )
                                            if (ok) go(5) else securityMessage = "Не удалось сохранить PIN"
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            else -> PrimaryOnboardingButton(
                text = "Открыть Орбиту",
                onClick = { finish() },
            )
        }
    }

    if (showPrivacy) {
        PrivacyPolicyDialog(onDismiss = { showPrivacy = false })
    }
}

@Composable
private fun PrimaryOnboardingButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .bounceClick(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

@Composable
private fun StepTitle(title: String, subtitle: String) {
    Text(
        title,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Black,
    )
    Text(
        subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun WelcomeStep() {
    Spacer(Modifier.height(Spacing.l))
    Image(
        painter = painterResource(R.drawable.ic_app_logo),
        contentDescription = "Иконка приложения Орбита",
        modifier = Modifier
            .size(104.dp)
            .clip(RoundedCornerShape(28.dp)),
    )
    StepTitle(
        "Привет, это Орбита",
        "Быстрый, локальный и приватный клиент электронного дневника.",
    )
    AppCard(modifier = Modifier.fillMaxWidth()) {
        listOf(
            "Без рекламы и трекеров",
            "Работает офлайн: оценки, расписание и домашка всегда под рукой",
            "Демо-режим для просмотра без аккаунта",
            "Тёмная тема, Dynamic Color и виджеты",
        ).forEach { line ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Spacer(Modifier.width(Spacing.s))
                Text(line, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    Text(
        "«Орбита» — неофициальный клиент для работы с электронным дневником ЦШО (edu.orb.ru). " +
            "Приложение не связано с оператором системы.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun AuthStep(
    vm: AppViewModel,
    accountsCount: Int,
    token: String,
    onToken: (String) -> Unit,
    consent: Boolean,
    onConsent: (Boolean) -> Unit,
    onShowPrivacy: () -> Unit,
    loading: Boolean,
    error: String?,
    onError: (String?) -> Unit,
    onLoading: (Boolean) -> Unit,
    onEsia: () -> Unit,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    StepTitle(
        "Вход в дневник",
        "Войдите через Госуслуги или введите токен. Для просмотра без аккаунта включите демо-режим.",
    )
    if (accountsCount > 0) {
        AppCard(
            modifier = Modifier.fillMaxWidth(),
            container = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Spacer(Modifier.width(Spacing.s))
                Text(
                    "Вход выполнен — можно продолжить настройку",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
    Button(
        onClick = onEsia,
        enabled = consent,
        shape = CircleShape,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp),
    ) {
        Icon(Icons.Rounded.AccountCircle, contentDescription = null)
        Spacer(Modifier.width(Spacing.s))
        Text("Войти через Госуслуги")
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = consent, onCheckedChange = onConsent)
        Text(
            "Я принимаю Политику конфиденциальности и даю согласие на обработку данных",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .weight(1f)
                .clickable { onConsent(!consent) },
        )
        TextButton(onClick = onShowPrivacy) { Text("Открыть") }
    }
    PillButton(
        onClick = {
            if (loading) return@PillButton
            onLoading(true)
            onError(null)
            scope.launch {
                val outcome = vm.loginManually(token, "", "")
                onLoading(false)
                if (outcome.account == null) onError(outcome.error ?: "Не удалось войти по токену")
            }
        },
        enabled = token.isNotBlank() && !loading && consent,
        shape = CircleShape,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(Spacing.s))
        Text("Войти по токену")
    }
    OutlinedTextField(
        value = token,
        onValueChange = onToken,
        label = { Text("Токен или sid") },
        singleLine = false,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth(),
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
    )
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        container = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Text(
            "Демо-режим",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        Text(
            "Реалистичные оценки, расписание и домашка без аккаунта. Реальные данные не затрагиваются.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
        )
        PillButton(
            onClick = {
                onError(null)
                vm.startLocalDemo { message -> onError(message) }
            },
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Демо-режим")
        }
    }
    if (!error.isNullOrBlank()) {
        Text(
            error,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    Text(
        "Вход можно выполнить позже — приложение откроет экран входа.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun AppearanceStep(
    settings: ru.csho.diary.domain.model.AppSettings,
    onUpdate: (suspend (ru.csho.diary.data.settings.SettingsRepository) -> Unit) -> Unit,
) {
    StepTitle(
        "Внешний вид",
        "Выберите тему, Dynamic Color и форму карточек.",
    )
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(Spacing.s))
            Column(modifier = Modifier.weight(1f)) {
                Text("Динамические цвета", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "Material You: палитра под обои (Android 12+)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = settings.dynamicColor,
                onCheckedChange = { value -> onUpdate { it.setDynamicColor(value) } },
            )
        }
    }
    Text("Тема", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        listOf(0 to "Системная", 1 to "Тёмная", 2 to "Светлая").forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = settings.themeMode == value,
                onClick = { onUpdate { it.setThemeMode(value) } },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = 3),
                label = { Text(label, maxLines = 1) },
            )
        }
    }
    Text("Скругление карточек", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        listOf(0 to "16", 1 to "28", 2 to "40").forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = settings.cornerStyle == value,
                onClick = { onUpdate { it.setCorners(value) } },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = 3),
                label = { Text("$label dp", maxLines = 1) },
            )
        }
    }
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Компактные списки", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "Меньше отступов в расписании",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = settings.compactSchedule,
                onCheckedChange = { value -> onUpdate { it.setCompactSchedule(value) } },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationsStep(
    settings: ru.csho.diary.domain.model.AppSettings,
    onUpdate: (suspend (ru.csho.diary.data.settings.SettingsRepository) -> Unit) -> Unit,
    onPinWidget: () -> Unit,
    onRequestPermission: () -> Unit,
    onEnableNotifications: (Boolean) -> Unit,
) {
    StepTitle(
        "Уведомления и виджеты",
        "Настройте, когда присылать уведомления об оценках, и добавьте виджет на главный экран.",
    )
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(Spacing.s))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Уведомления об оценках",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Новые, исправленные и убранные оценки",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = settings.notificationsEnabled,
                onCheckedChange = onEnableNotifications,
            )
        }
        TextButton(onClick = onRequestPermission) {
            Text("Разрешить системные уведомления")
        }
    }
    Text("Время показа", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        listOf(7, 8, 9, 10, 12, 14, 16, 18, 20).forEach { hour ->
            FilterChip(
                selected = settings.gradeNotifyHour == hour,
                onClick = { onUpdate { it.setGradeNotifyTime(hour, 0) } },
                label = { Text(String.format("%02d:00", hour)) },
            )
        }
    }
    AppCard(
        modifier = Modifier.fillMaxWidth(),
        container = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.Widgets,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Spacer(Modifier.width(Spacing.s))
            Text(
                "Виджет «Оценки» на главный экран",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Text(
            "Нажмите кнопку — Android предложит разместить виджет с оценками и средним баллом.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
        )
        PillButton(onClick = onPinWidget, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(Spacing.s))
            Text("Добавить виджет")
        }
    }
}

@Composable
private fun SecurityStep(
    pin: String,
    onPin: (String) -> Unit,
    confirmPin: String,
    onConfirmPin: (String) -> Unit,
    panicPin: String,
    onPanicPin: (String) -> Unit,
    confirmPanic: String,
    onConfirmPanic: (String) -> Unit,
    biometric: Boolean,
    onBiometric: (Boolean) -> Unit,
    message: String?,
) {
    StepTitle(
        "Безопасность",
        "PIN-код и биометрия защитят дневник. Этот шаг можно пропустить.",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(Spacing.s))
        Text("PIN-код (4 цифры)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = pin,
            onValueChange = { onPin(it.filter(Char::isDigit).take(4)) },
            label = { Text("PIN") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = confirmPin,
            onValueChange = { onConfirmPin(it.filter(Char::isDigit).take(4)) },
            label = { Text("Повторите") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.weight(1f),
        )
    }
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Биометрия", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "Отпечаток пальца или лицо вместо PIN",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = biometric, onCheckedChange = onBiometric)
        }
    }
    Text(
        "Тревожный PIN (Panic PIN)",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
    )
    Text(
        "Дополнительный PIN. При вводе на экране блокировки откроется безопасный режим без плохих оценок — реальные данные скрыты до входа по основному PIN.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        OutlinedTextField(
            value = panicPin,
            onValueChange = { onPanicPin(it.filter(Char::isDigit).take(4)) },
            label = { Text("Тревожный PIN") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
            value = confirmPanic,
            onValueChange = { onConfirmPanic(it.filter(Char::isDigit).take(4)) },
            label = { Text("Повторите") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.weight(1f),
        )
    }
    if (!message.isNullOrBlank()) {
        Text(
            message,
            style = MaterialTheme.typography.bodySmall,
            color = if (message.contains("включена")) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.error,
        )
    }
    Text(
        "PIN хранится только как хэш на устройстве.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun FinishStep() {
    val scale = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) {
        scale.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }
    Spacer(Modifier.height(Spacing.xxl))
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(132.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                }
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(80.dp),
            )
        }
    }
    Spacer(Modifier.height(Spacing.l))
    Text(
        "Всё готово!",
        style = MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.Black,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        "Приятного пользования",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        "Главный экран загрузится автоматически. Настройки всегда можно изменить в разделе «Ещё».",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}
