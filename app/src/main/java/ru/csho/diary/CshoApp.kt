package ru.csho.diary

import android.app.Application
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import ru.csho.diary.core.Notifications
import ru.csho.diary.data.demo.DemoManager
import ru.csho.diary.data.local.AccountStore
import ru.csho.diary.data.local.CshoDatabase
import ru.csho.diary.data.remote.NetworkFactory
import ru.csho.diary.data.repo.AnnouncementsRepository
import ru.csho.diary.data.repo.AuthRepository
import ru.csho.diary.data.repo.BackupRepository
import ru.csho.diary.data.repo.DiaryRepository
import ru.csho.diary.data.repo.NetworkMonitor
import ru.csho.diary.data.repo.NotesRepository
import ru.csho.diary.data.settings.SettingsRepository
import ru.csho.diary.work.WorkScheduler

/**
 * Единая точка сборки зависимостей (ручной DI без рефлексии).
 * Проект намеренно не использует Hilt: меньше кода, быстрее сборка и запуск.
 */
object AppGraph {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var appContext: Context
        private set
    lateinit var db: CshoDatabase
        private set
    lateinit var accountStore: AccountStore
        private set
    lateinit var network: NetworkMonitor
        private set
    lateinit var networkFactory: NetworkFactory
        private set
    lateinit var settings: SettingsRepository
        private set
    lateinit var auth: AuthRepository
        private set
    lateinit var diary: DiaryRepository
        private set
    lateinit var notes: NotesRepository
        private set
    lateinit var backup: BackupRepository
        private set
    lateinit var demo: DemoManager
        private set
    lateinit var announcements: AnnouncementsRepository
        private set

    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        appContext = context.applicationContext
        db = CshoDatabase.build(appContext)
        accountStore = AccountStore(db)
        network = NetworkMonitor(appContext)
        networkFactory = NetworkFactory()
        settings = SettingsRepository(appContext)
        auth = AuthRepository(accountStore, networkFactory.api, networkFactory)
        diary = DiaryRepository(db, networkFactory.api, auth, network)
        notes = NotesRepository(db, auth)
        backup = BackupRepository(appContext, db, auth, settings)
        demo = DemoManager(appContext, db, accountStore, auth, settings)
        announcements = AnnouncementsRepository()

        Notifications.createChannels(appContext)

        runBlocking(Dispatchers.IO) {
            // bootstrap() первым чтением запускает прозрачную миграцию
            // незашифрованных аккаунтов в Android Keystore.
            auth.bootstrap()
            settings.clearLegacyDemoTokens()
            demo.restoreOnStart()
            diary.loadSyncState()
        }

        scope.launch {
            auth.activeAccount.collect { account ->
                if (account != null) {
                    account.let { ru.csho.diary.data.remote.AccountHolder.account = it }
                }
            }
        }

        WorkScheduler.scheduleAll(appContext)
    }

    fun launch(block: suspend CoroutineScope.() -> Unit) {
        scope.launch(block = block)
    }

    fun isInitialized(): Boolean = initialized
}

class CshoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.init(this)
    }

    companion object {
        val graph: AppGraph? get() = AppGraph.takeIf { it.isInitialized() }
    }
}
