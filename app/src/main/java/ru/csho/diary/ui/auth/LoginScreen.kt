package ru.csho.diary.ui.auth

import ru.csho.diary.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import ru.csho.diary.ui.components.PillButton
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ru.csho.diary.domain.model.Account
import ru.csho.diary.ui.AppViewModel
import ru.csho.diary.ui.components.AppCard
import ru.csho.diary.ui.components.Avatar
import ru.csho.diary.ui.components.SmallPill
import ru.csho.diary.ui.components.StickerBadge
import ru.csho.diary.ui.screens.PrivacyPolicyDialog
import ru.csho.diary.ui.theme.Spacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var token by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }
    var showTokenInput by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var serverDemoLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var demoOffer by remember { mutableStateOf<String?>(null) }
    var consent by rememberSaveable { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }

    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val esiaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode != android.app.Activity.RESULT_OK) {
            error = "Вход через Госуслуги отменён"
        }
    }

    fun loginWithToken() {
        if (loading) return
        loading = true
        error = null
        scope.launch {
            val outcome = vm.loginManually(token, "", "")
            loading = false
            if (outcome.account == null) error = outcome.error ?: "Не удалось войти по токену"
        }
    }

    fun loginLocalDemo() {
        if (loading) return
        loading = true
        error = null
        vm.startLocalDemo { message ->
            loading = false
            error = message
        }
    }

    fun loginServerDemo() {
        if (serverDemoLoading) return
        serverDemoLoading = true
        error = null
        scope.launch {
            val outcome = vm.loginDemoServer()
            serverDemoLoading = false
            if (outcome.account == null) {
                demoOffer = outcome.error ?: "Сервер недоступен"
            } else {
                vm.toast("Демо-вход выполнен")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = Spacing.screen, vertical = Spacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(Spacing.xl))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(R.drawable.ic_app_logo),
                contentDescription = null,
                modifier = Modifier
                    .size(104.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp)),
            )
            Spacer(Modifier.height(Spacing.m))
            Text(
                "Орбита",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp,
            )
            Text(
                "Электронный дневник",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.height(Spacing.xl))
        Text(
            "С возвращением",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Black,
            letterSpacing = (-1).sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
        Spacer(Modifier.height(Spacing.xs))
        Text(
            "Вы перейдёте на официальный сайт Госуслуг. Приложение не видит ваш пароль",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        if (accounts.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.l))
            Text("Сохранённые профили", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(Spacing.s))
            accounts.forEach { account ->
                AccountRow(
                    account = account,
                    onOpen = { vm.switchAccount(account.guid) },
                    onDelete = { vm.deleteAccount(account.guid) },
                )
                Spacer(Modifier.height(Spacing.s))
            }
        }

        Spacer(Modifier.height(Spacing.l))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = consent,
                onCheckedChange = { consent = it },
            )
            Text(
                "Я принимаю Политику конфиденциальности и даю согласие на обработку данных",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .weight(1f)
                    .clickable { consent = !consent },
            )
            TextButton(onClick = { showPrivacy = true }) { Text("Открыть") }
        }
        Button(
            onClick = {
                error = null
                esiaLauncher.launch(Intent(context, EsiaActivity::class.java))
            },
            enabled = consent,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .testTag("esia_button"),
        ) {
            Icon(Icons.Rounded.AccountCircle, contentDescription = null)
            Spacer(Modifier.width(Spacing.s))
            Text("Войти через Госуслуги")
        }
        if (error != null) {
            Spacer(Modifier.height(Spacing.s))
            Text(
                error.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.height(Spacing.s))
        PillButton(
            onClick = ::loginLocalDemo,
            enabled = !loading,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("demo_button"),
        ) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Rounded.Key, contentDescription = null)
                Spacer(Modifier.width(Spacing.s))
                Text("Войти в демо-режиме")
            }
        }
        Text(
            "Демо-данные хранятся локально и не затрагивают реальный аккаунт.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.xs),
        )

        Spacer(Modifier.height(Spacing.m))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            TextButton(onClick = { showTokenInput = !showTokenInput }) {
                Text(if (showTokenInput) "Скрыть ввод токена" else "Ввести токен вручную")
            }
            TextButton(onClick = ::loginServerDemo, enabled = !serverDemoLoading) {
                Text(if (serverDemoLoading) "Проверяем…" else "Демо-доступ (сервер)")
            }
        }

        AnimatedVisibility(visible = showTokenInput) {
            Column {
                AppCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Ручной ввод токена", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(Spacing.xs))
                    Text(
                        "Поддерживаются sid=…, guid=…, guid|apikey и JSON с полем guid или sid.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Spacing.m))
                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        label = { Text("Токен, sid или JSON") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showToken = !showToken }) {
                                Icon(
                                    if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = null,
                                )
                            }
                        },
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            clipboard.getText()?.text?.let { token = it }
                        }) {
                            Icon(Icons.Rounded.ContentPaste, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(Spacing.xs))
                            Text("Вставить")
                        }
                        Spacer(Modifier.weight(1f))
                        Button(
                            onClick = ::loginWithToken,
                            enabled = !loading && token.isNotBlank() && consent,
                            modifier = Modifier.testTag("token_button"),
                        ) { Text("Войти по токену") }
                    }
                }
                Spacer(Modifier.height(Spacing.s))
            }
        }

        Spacer(Modifier.height(Spacing.l))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            SmallPill(
                "Без рекламы",
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
        Spacer(Modifier.height(Spacing.m))
        Text(
            "«Орбита» — неофициальный клиент для работы с электронным дневником ЦШО (edu.orb.ru). " +
                "Приложение не связано с оператором системы и не является официальным клиентом. " +
                "Все данные остаются на устройстве.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(Spacing.xl))
    }

    demoOffer?.let { message ->
        AlertDialog(
            onDismissRequest = { demoOffer = null },
            title = { Text("Сервер недоступен") },
            text = {
                Text(
                    "$message\n\nМожно открыть локальный демо-режим: он работает без интернета, " +
                        "показывает расписание, оценки и домашние задания и не затрагивает реальный аккаунт.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    demoOffer = null
                    loginLocalDemo()
                }) { Text("Открыть демо-режим") }
            },
            dismissButton = {
                TextButton(onClick = { demoOffer = null }) { Text("Отмена") }
            },
        )
    }

    if (showPrivacy) {
        PrivacyPolicyDialog(onDismiss = { showPrivacy = false })
    }
}

@Composable
private fun AccountRow(account: Account, onOpen: () -> Unit, onDelete: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onOpen)
            .padding(horizontal = Spacing.m, vertical = Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(account.initials, size = 44)
        Spacer(Modifier.width(Spacing.s))
        Column(modifier = Modifier.weight(1f)) {
            Text(account.name.ifBlank { "Ученик" }, style = MaterialTheme.typography.titleSmall)
            Text(
                listOfNotNull(
                    account.grade.takeIf { it.isNotBlank() },
                    account.school.takeIf { it.isNotBlank() },
                ).joinToString(" • ").ifBlank { "Профиль без класса" },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить профиль")
        }
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}
