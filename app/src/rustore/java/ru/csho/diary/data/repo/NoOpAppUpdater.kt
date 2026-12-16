package ru.csho.diary.data.repo

import ru.csho.diary.BuildConfig
import java.io.File

/**
 * Заглушка обновления для сборки `rustore`.
 *
 * Никаких сетевых запросов, GitHub URL, FileProvider и вызовов установщика:
 * обновления распространяются через RuStore.
 */
class NoOpAppUpdater : AppUpdater {
    override val state: UpdateState = UpdateState.Idle
    override val prompt: UpdateInfo? = null
    override val currentVersion: String = BuildConfig.VERSION_NAME
    override val supported: Boolean = false

    override fun check(auto: Boolean) = Unit
    override fun autoCheckOnce(enabled: Boolean) = Unit
    override fun dismissPrompt() = Unit
    override fun download(info: UpdateInfo?) = Unit
    override fun install(file: File?) = Unit
    override fun openReleasePage() = Unit
    override fun reset() = Unit
}
