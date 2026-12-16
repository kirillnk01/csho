package ru.csho.diary.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.csho.diary.core.AppConfig
import ru.csho.diary.ui.components.AppCard
import ru.csho.diary.ui.components.PillButton
import ru.csho.diary.ui.theme.Spacing

/** Открывает веб-версию политики во внешнем браузере. */
fun openPrivacyWeb(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(AppConfig.PRIVACY_URL))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

/**
 * Политика конфиденциальности приложения «Орбита».
 *
 * Текст намеренно хранится в приложении, а не только на сайте: RuStore
 * требует, чтобы политика была доступна изнутри приложения.
 */
@Composable
fun PrivacyPolicyScreen(navigateBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ScreenTopBar("Политика конфиденциальности", navigateBack)
        Column(modifier = Modifier.padding(horizontal = Spacing.screen)) {
            Text(
                "Орбита",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
            )
            Text(
                "Неофициальный клиент для работы с электронным дневником ЦШО (edu.orb.ru). " +
                    "Редакция от 16.12.2026.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.m))
            PrivacyPolicyText()
            Spacer(Modifier.height(Spacing.l))
            PillButton(onClick = { openPrivacyWeb(context) }) {
                Text("Открыть веб-версию")
            }
            Spacer(Modifier.height(Spacing.xxl))
        }
    }
}

/** Диалог с тем же текстом — для экрана входа и онбординга. */
@Composable
fun PrivacyPolicyDialog(onDismiss: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Политика конфиденциальности") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                PrivacyPolicyText()
            }
        },
        confirmButton = {
            TextButton(onClick = { openPrivacyWeb(context) }) { Text("Веб-версия") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        },
    )
}

@Composable
private fun PrivacyPolicyText() {
    PolicySection(
        "1. Кто обрабатывает данные",
        "Приложение «Орбита» — неофициальный клиент электронного дневника. " +
            "Оно не принадлежит оператору системы «Цифровая школа Оренбуржья» и не действует от его имени. " +
            "Обработку данных в приложении осуществляет разработчик приложения. " +
            "Вопросы можно задать по адресу: ${AppConfig.SUPPORT_URL}.",
    )
    PolicySection(
        "2. Какие данные обрабатываются",
        "• Фамилия, имя, отчество, класс и школа ученика.\n" +
            "• Оценки, расписание, домашние задания, комментарии учителей и итоговые ведомости.\n" +
            "• Локальные заметки, цели, статусы домашних заданий, архив и настройки.\n" +
            "• Изображение профиля (аватар), если вы его выбрали.\n" +
            "• Технические идентификаторы сессии (guid, sid, apikey) и служебные журналы запросов.",
    )
    PolicySection(
        "3. Зачем нужны данные",
        "Данные используются исключительно для работы дневника: показа оценок, расписания и домашних заданий, " +
            "расчёта среднего балла, формирования табеля, напоминаний и офлайн-доступа. " +
            "Мы не используем данные для рекламы, профилирования или продажи.",
    )
    PolicySection(
        "4. Правовые основания",
        "Обработка выполняется на основании согласия пользователя, которое он подтверждает при входе. " +
            "Если приложением пользуется ребёнок, согласие даёт его родитель или законный представитель. " +
            "Согласие можно отозвать, удалив профиль и все данные в приложении.",
    )
    PolicySection(
        "5. Где хранятся данные и как они защищены",
        "Основные данные хранятся локально на устройстве: в защищённом хранилище приложения (Room и DataStore). " +
            "Идентификаторы аккаунта (guid, apikey, sid, sessionId) шифруются алгоритмом AES-256-GCM " +
            "с ключом в Android Keystore. PIN-код хранится только в виде PBKDF2-хэша и не покидает устройство. " +
            "У приложения нет собственного сервера, который собирал бы ваши данные.",
    )
    PolicySection(
        "6. Передача данных третьим лицам",
        "Приложение обменивается данными только с официальными адресами электронного дневника " +
            "(edu.orb.ru, mp.edu.orb.ru) и порталом Госуслуг при входе. " +
            "Данные не передаются рекламным сетям, аналитическим сервисам и иным третьим лицам. " +
            "Загружаемые объявления читаются из публичного документа и не содержат ваших персональных данных.",
    )
    PolicySection(
        "7. Сроки хранения",
        "Данные хранятся на устройстве до удаления профиля, очистки данных приложения или удаления приложения. " +
            "Резервные копии, созданные по вашей команде, хранятся в выбранном вами месте и удаляются вами.",
    )
    PolicySection(
        "8. Как удалить данные",
        "Откройте «Настройки» → «Данные и кэш» → «Удалить профиль и все данные». " +
            "Профиль, оценки, расписание, заметки и служебные записи будут удалены с устройства. " +
            "Также можно удалить приложение — все локальные данные будут удалены вместе с ним.",
    )
    PolicySection(
        "9. Дети",
        "Приложение предназначено для школьников и их родителей. Мы не собираем данные детей " +
            "для целей, не связанных с работой дневника, и не передаём их третьим лицам. " +
            "Ответственность за согласие ребёнка несёт родитель или законный представитель.",
    )
    PolicySection(
        "10. Права пользователя",
        "Вы вправе получить информацию об обработке данных, исправить их, ограничить обработку, " +
            "отозвать согласие и удалить данные. Для этого используйте настройки приложения " +
            "или напишите в поддержку: ${AppConfig.SUPPORT_URL}.",
    )
    PolicySection(
        "11. Изменения политики",
        "Актуальная редакция всегда доступна в приложении и по адресу ${AppConfig.PRIVACY_URL}. " +
            "При существенных изменениях мы попросим подтвердить согласие повторно.",
    )
}

@Composable
private fun PolicySection(title: String, body: String) {
    AppCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
