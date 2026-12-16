package ru.csho.diary.ui.screens

import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ru.csho.diary.ui.AppViewModel
import ru.csho.diary.ui.UnlockResult
import ru.csho.diary.ui.components.Avatar
import ru.csho.diary.ui.components.StickerBadge
import ru.csho.diary.ui.theme.Spacing

@Composable
fun LockScreen(vm: AppViewModel, onUnlocked: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val account by vm.activeAccount.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var resetDialog by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }

    fun submit(value: String) {
        scope.launch {
            when (vm.unlock(value)) {
                UnlockResult.MAIN, UnlockResult.DECOY -> onUnlocked()
                UnlockResult.WRONG -> {
                    error = "Неверный PIN"
                    pin = ""
                    shake.animateTo(1f, spring(stiffness = 1200f))
                    shake.animateTo(-1f, spring(stiffness = 1200f))
                    shake.animateTo(0f, spring(stiffness = 1200f))
                }
            }
        }
    }

    fun biometric() {
        // Защита от вызова, когда биометрия выключена: пустая клавиша
        // в нижнем ряду раньше всё равно запускала сканер.
        if (!settings.biometric) return
        val activity = context as? FragmentActivity ?: return
        runCatching {
            val prompt = BiometricPrompt(
                activity,
                androidx.core.content.ContextCompat.getMainExecutor(activity),
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        vm.unlockBiometric()
                        onUnlocked()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        error = errString.toString()
                    }
                },
            )
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Вход в Орбиту")
                .setSubtitle("Подтвердите личность")
                .setNegativeButtonText("Использовать PIN")
                .setAllowedAuthenticators(androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK)
                .build()
            prompt.authenticate(info)
        }.onFailure { error = "Биометрия недоступна" }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Стикер-бейдж и крупное имя: как блокировка на референсах.
            Box {
                StickerBadge(size = 104.dp, color = MaterialTheme.colorScheme.primaryContainer) {
                    Avatar(account?.initials ?: "Ц", size = 52, imagePath = settings.avatarPath)
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(Modifier.height(Spacing.l))
            Text(
                account?.shortName ?: "Орбита",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                "Введите PIN-код",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.xl))
            Row(
                modifier = Modifier.offset(x = (shake.value * 12).dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                repeat(4) { index ->
                    val filled = pin.length > index
                    Box(
                        modifier = Modifier
                            .size(width = 22.dp, height = 22.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (filled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                            )
                            .border(
                                1.dp,
                                if (filled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                                RoundedCornerShape(8.dp),
                            ),
                    )
                }
            }
            Spacer(Modifier.height(Spacing.m))
            Text(
                error ?: " ",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(Spacing.m))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        row.forEach { digit ->
                            KeypadButton(digit) {
                                if (pin.length < 4) {
                                    error = null
                                    pin += digit
                                    if (pin.length == 4) submit(pin)
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (settings.biometric) {
                        KeypadButton("bio") { biometric() }
                    } else {
                        // Не рисуем «пустую» кнопку: она всё равно
                        // вызывала биометрию и могла разблокировать.
                        Spacer(Modifier.size(72.dp))
                    }
                    KeypadButton("0") {
                        if (pin.length < 4) {
                            error = null
                            pin += "0"
                            if (pin.length == 4) submit(pin)
                        }
                    }
                    KeypadButton("del") {
                        if (pin.isNotEmpty()) pin = pin.dropLast(1)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            if (settings.biometric) {
                TextButton(onClick = ::biometric) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Войти по отпечатку")
                }
            }
            TextButton(onClick = { resetDialog = true }) {
                Text("Забыли PIN?", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    if (resetDialog) {
        AlertDialog(
            onDismissRequest = { resetDialog = false },
            icon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
            title = { Text("Сброс PIN-кода") },
            text = {
                Text(
                    "PIN хранится только на устройстве и не может быть восстановлен. " +
                        "Сброс удалит защиту и профили входа; кэш дневника останется. " +
                        "После сброса потребуется войти заново.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    resetDialog = false
                    vm.resetProtection()
                    onUnlocked()
                }) { Text("Сбросить и выйти") }
            },
            dismissButton = {
                TextButton(onClick = { resetDialog = false }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun KeypadButton(label: String, onClick: () -> Unit) {
    // Клавиши: крупные тональные круги без обводки и тени.
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (label.isBlank()) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.size(76.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            when (label) {
                "del" -> Icon(Icons.Rounded.Backspace, contentDescription = "Удалить")
                "bio" -> if (label.isNotBlank()) {
                    Icon(
                        Icons.Rounded.Fingerprint,
                        contentDescription = "Биометрия",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                else -> Text(
                    label,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}
