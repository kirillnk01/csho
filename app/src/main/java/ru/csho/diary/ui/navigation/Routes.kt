package ru.csho.diary.ui.navigation

import kotlinx.serialization.Serializable

/**
 * Типизированные маршруты Navigation Compose.
 * Строковые маршруты остаются только адаптером для существующих экранов.
 */
@Serializable
sealed interface Route {
    @Serializable data object Home : Route
    @Serializable data object Schedule : Route
    @Serializable data object Grades : Route
    @Serializable data object Tools : Route
    @Serializable data object More : Route

    @Serializable data object Search : Route
    @Serializable data object Notes : Route
    @Serializable data class Note(val id: String) : Route
    @Serializable data object Teachers : Route
    @Serializable data object Archive : Route
    @Serializable data object Backup : Route
    @Serializable data object Diagnostics : Route
    @Serializable data object Debug : Route
    @Serializable data object Widgets : Route
    @Serializable data object Analytics : Route
    @Serializable data object Calculator : Route
    @Serializable data object ReportCard : Route
    @Serializable data object Tabel : Route
    @Serializable data object Update : Route

    @Serializable data object Settings : Route
    @Serializable data object Privacy : Route
    @Serializable data object Appearance : Route
    @Serializable data object Security : Route
    @Serializable data object Notifications : Route
    @Serializable data object Data : Route
    @Serializable data object Holiday : Route
    @Serializable data object DashboardSettings : Route
    @Serializable data object Demo : Route

    @Serializable data class Subject(
        val guid: String,
        /** Начало выбранного периода (dd.MM.yyyy); пусто — «весь год». */
        val from: String = "",
        /** Конец выбранного периода (dd.MM.yyyy); пусто — «весь год». */
        val to: String = "",
    ) : Route
}

fun String.asRoute(): Route = when {
    this == "home" || isBlank() -> Route.Home
    this == "schedule" -> Route.Schedule
    this == "grades" -> Route.Grades
    this == "tools" -> Route.Tools
    this == "more" -> Route.More
    this == "search" -> Route.Search
    this == "notes" -> Route.Notes
    startsWith("note/") -> Route.Note(removePrefix("note/"))
    this == "teachers" -> Route.Teachers
    this == "archive" -> Route.Archive
    this == "backup" -> Route.Backup
    this == "diagnostics" -> Route.Diagnostics
    this == "debug" -> Route.Debug
    this == "widgets" -> Route.Widgets
    this == "analytics" -> Route.Analytics
    this == "calculator" -> Route.Calculator
    this == "report_card" -> Route.ReportCard
    this == "tabel" -> Route.Tabel
    this == "update" -> Route.Update
    this == "settings" -> Route.Settings
    this == "privacy" -> Route.Privacy
    this == "appearance" -> Route.Appearance
    this == "security" -> Route.Security
    this == "notifications" -> Route.Notifications
    this == "data" -> Route.Data
    this == "holiday" -> Route.Holiday
    this == "dashboard_settings" -> Route.DashboardSettings
    this == "demo" -> Route.Demo
    startsWith("subject/") -> {
        val raw = removePrefix("subject/")
        val guid = raw.substringBefore('?')
        val query = raw.substringAfter('?', "")
        val params = query
            .split('&')
            .filter { it.contains('=') }
            .associate { part ->
                android.net.Uri.decode(part.substringBefore('=')) to
                    android.net.Uri.decode(part.substringAfter('='))
            }
        Route.Subject(
            guid = guid,
            from = params["from"].orEmpty(),
            to = params["to"].orEmpty(),
        )
    }
    else -> Route.Home
}
