package ru.csho.diary.data.repo

import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File

/**
 * Полноценное обновление для сборки `standard`: проверка GitHub Releases,
 * загрузка APK и передача файла системному установщику.
 *
 * Живёт в композиции через `rememberAppUpdater()`, поэтому не требует
 * изменений в навигации и ViewModel-слое приложения.
 */
class StandardAppUpdater(
    context: Context,
    private val scope: CoroutineScope,
) : AppUpdater {
    private val repository = UpdateRepository(context)
    private val appContext = context.applicationContext

    override var state by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    /** Доступное обновление, о котором нужно сообщить сразу после запуска. */
    override var prompt by mutableStateOf<UpdateInfo?>(null)
        private set

    override val currentVersion: String
        get() = repository.currentVersion()

    override val supported: Boolean = true

    private var autoChecked = false

    override fun check(auto: Boolean) {
        if (state is UpdateState.Checking || state is UpdateState.Downloading) return
        state = UpdateState.Checking
        scope.launch {
            val result = repository.latestRelease()
            val info = result.getOrNull()
            state = when {
                result.isFailure -> UpdateState.Failed(
                    result.exceptionOrNull()?.message ?: "Не удалось проверить обновления",
                )
                info == null -> UpdateState.UpToDate
                else -> {
                    if (auto) prompt = info
                    UpdateState.Available(info)
                }
            }
        }
    }

    /** Однократная автопроверка при запуске приложения. */
    override fun autoCheckOnce(enabled: Boolean) {
        if (!enabled || autoChecked) return
        autoChecked = true
        check(auto = true)
    }

    override fun dismissPrompt() {
        prompt = null
    }

    override fun download(info: UpdateInfo?) {
        val target = info ?: (state as? UpdateState.Available)?.info ?: return
        state = UpdateState.Downloading(target, 0f)
        scope.launch {
            val result = repository.download(target) { progress ->
                state = UpdateState.Downloading(target, progress)
            }
            state = result.fold(
                onSuccess = { file -> UpdateState.Ready(target, file) },
                onFailure = {
                    UpdateState.Failed(it.message ?: "Ошибка скачивания")
                },
            )
        }
    }

    override fun install(file: File?) {
        val apk = file ?: (state as? UpdateState.Ready)?.file ?: return
        val started = repository.install(apk)
        if (!started) {
            Toast.makeText(
                appContext,
                "Разрешите установку из этого источника в настройках Android",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    override fun openReleasePage() {
        repository.openReleasesPage()
    }

    override fun reset() {
        state = UpdateState.Idle
    }
}
