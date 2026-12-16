package ru.csho.diary.ui.navigation

/** В сборке standard внутренняя ссылка `chso://update` ведёт на экран обновления. */
object UpdateDeepLink {
    fun routeFor(host: String): String? =
        if (host.equals("update", ignoreCase = true)) "update" else null
}
