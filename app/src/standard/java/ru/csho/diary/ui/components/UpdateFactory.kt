package ru.csho.diary.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import ru.csho.diary.data.repo.AppUpdater
import ru.csho.diary.data.repo.StandardAppUpdater

/** Сборка standard: реальная проверка обновлений GitHub Releases. */
@Composable
fun rememberAppUpdater(): AppUpdater {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember(context) { StandardAppUpdater(context, scope) }
}
