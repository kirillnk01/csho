package ru.csho.diary.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import ru.csho.diary.data.repo.AppUpdater
import ru.csho.diary.data.repo.NoOpAppUpdater

/** Сборка rustore: обновления через магазин, локальный установщик отключён. */
@Composable
fun rememberAppUpdater(): AppUpdater = remember { NoOpAppUpdater() }
