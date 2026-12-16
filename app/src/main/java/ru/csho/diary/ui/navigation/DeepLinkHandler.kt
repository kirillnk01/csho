package ru.csho.diary.ui.navigation

import android.net.Uri

/**
 * Централизованный обработчик внутренних диплинков `chso://`.
 * Используется из MainActivity, объявлений и уведомлений.
 */
object DeepLinkHandler {
    const val SCHEME = "chso"

    /** Возвращает строковый маршрут для навигации или null, если ссылка неизвестна. */
    fun routeFor(uri: Uri?): String? {
        if (uri == null || !uri.scheme.equals(SCHEME, ignoreCase = true)) return null
        val host = uri.host?.lowercase() ?: return null
        UpdateDeepLink.routeFor(host)?.let { return it }
        return when (host) {
            "tabel" -> "tabel"
            "schedule" -> "schedule"
            "grades" -> "grades"
            "tools" -> when (uri.pathSegments.firstOrNull()) {
                "calculator" -> "calculator"
                else -> "tools"
            }
            "notes" -> "notes"
            "search" -> "search"
            "settings" -> "settings"
            "demo" -> "demo"
            "holiday" -> "holiday"
            "report_card" -> "report_card"
            else -> null
        }
    }

    fun routeFor(raw: String?): String? =
        raw?.takeIf { it.startsWith("$SCHEME://", ignoreCase = true) }
            ?.let { routeFor(Uri.parse(it)) }
}
