package ru.csho.diary.ui.screens

import androidx.compose.runtime.Composable
import ru.csho.diary.ui.AppViewModel
import ru.csho.diary.ui.dashboard.DashboardScreen

/**
 * Точка входа вкладки «Главная». Сам экран живёт в `ui.dashboard`:
 * это модульный дашборд с настройкой карточек.
 */
@Composable
fun HomeScreen(
    vm: AppViewModel,
    navigate: (String) -> Unit,
    decoy: Boolean,
) {
    DashboardScreen(vm = vm, navigate = navigate, decoy = decoy)
}
