package ru.csho.diary.data.repo

import java.io.File

/** Описание доступного обновления приложения. */
data class UpdateInfo(
    val tag: String,
    val version: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val sizeBytes: Long,
    val publishedAt: String,
    val pageUrl: String,
) {
    val sizeLabel: String
        get() = when {
            sizeBytes <= 0L -> ""
            sizeBytes >= 1024L * 1024L -> "%.1f МБ".format(sizeBytes / (1024.0 * 1024.0))
            else -> "%d КБ".format(sizeBytes / 1024L)
        }
}

/** Состояние проверки обновлений — только UI-слой. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateState
    data class Ready(val info: UpdateInfo, val file: File) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/**
 * Контракт обновления приложения.
 *
 * В сборке `standard` реализация проверяет GitHub Releases, скачивает APK
 * и передаёт его системному установщику. В сборке `rustore` используется
 * пустая заглушка без сетевых запросов и установки APK.
 */
interface AppUpdater {
    val state: UpdateState
    val prompt: UpdateInfo?
    val currentVersion: String

    /** Поддерживает ли сборка самообновление. */
    val supported: Boolean

    fun check(auto: Boolean = false)
    fun autoCheckOnce(enabled: Boolean)
    fun dismissPrompt()
    fun download(info: UpdateInfo? = null)
    fun install(file: File?)
    fun openReleasePage()
    fun reset()
}
