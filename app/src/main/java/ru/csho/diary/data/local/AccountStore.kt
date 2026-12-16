package ru.csho.diary.data.local

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.csho.diary.domain.model.Account

/**
 * Единая точка чтения/записи профилей.
 *
 * Наружу отдаёт обычный [Account] с расшифрованными полями, а в Room
 * сохраняет `guid`, `apikey`, `sid`, `sessionId` зашифрованными.
 *
 * При первом обращении (в том числе после обновления с версии, где данные
 * лежали открыто) строки аккаунтов перешифровываются на месте: исходный
 * `guid` остаётся логическим идентификатором, поэтому пользователь не
 * разлогинивается, а данные уроков/оценок продолжают находиться по нему.
 */
class AccountStore(private val db: CshoDatabase) {
    private val dao = db.accountDao()
    private val migrationMutex = Mutex()

    @Volatile
    private var migrated = false

    suspend fun ensureMigrated() {
        if (migrated) return
        migrationMutex.withLock {
            if (migrated) return
            db.withTransaction {
                dao.all().forEach { raw ->
                    val plainGuid = AccountCrypto.decrypt(raw.guid)
                    val encrypted = raw.copy(
                        guid = AccountCrypto.encrypt(raw.guid),
                        guidHash = AccountCrypto.guidHash(plainGuid),
                        apikey = AccountCrypto.encrypt(raw.apikey),
                        sid = AccountCrypto.encrypt(raw.sid),
                        sessionId = AccountCrypto.encrypt(raw.sessionId),
                    )
                    if (encrypted != raw) {
                        if (encrypted.guid != raw.guid) dao.deleteRaw(raw.guid)
                        dao.upsert(encrypted)
                    }
                }
            }
            migrated = true
        }
    }

    fun observeAll(): Flow<List<Account>> = flow {
        ensureMigrated()
        emitAll(dao.observeAll().map { list -> list.map { it.toAccount() } })
    }

    fun observeActive(): Flow<Account?> = flow {
        ensureMigrated()
        emitAll(dao.observeActive().map { it?.toAccount() })
    }

    fun observeByGuid(guid: String): Flow<Account?> = flow {
        ensureMigrated()
        emitAll(dao.observeByGuidHash(AccountCrypto.guidHash(guid)).map { it?.toAccount() })
    }

    suspend fun active(): Account? {
        ensureMigrated()
        return dao.active()?.toAccount()
    }

    suspend fun byGuid(guid: String): Account? {
        ensureMigrated()
        return dao.byGuidHash(AccountCrypto.guidHash(guid))?.toAccount()
    }

    suspend fun all(): List<Account> {
        ensureMigrated()
        return dao.all().map { it.toAccount() }
    }

    suspend fun upsert(account: Account) {
        ensureMigrated()
        dao.upsert(account.toAccountEntity())
    }

    suspend fun makeActive(guid: String) {
        ensureMigrated()
        dao.makeActiveByHash(AccountCrypto.guidHash(guid))
    }

    suspend fun clearActive() {
        ensureMigrated()
        dao.clearActive()
    }

    suspend fun delete(guid: String) {
        ensureMigrated()
        dao.deleteByHash(AccountCrypto.guidHash(guid))
    }

    suspend fun updateSession(guid: String, sid: String, sessionId: String) {
        ensureMigrated()
        dao.updateSessionByHash(
            guidHash = AccountCrypto.guidHash(guid),
            sid = AccountCrypto.encrypt(sid),
            sessionId = AccountCrypto.encrypt(sessionId),
        )
    }

    suspend fun updateProfile(guid: String, name: String, grade: String, school: String) {
        ensureMigrated()
        dao.updateProfileByHash(AccountCrypto.guidHash(guid), name, grade, school)
    }
}

private fun AccountEntity.toAccount(): Account = Account(
    guid = AccountCrypto.decrypt(guid),
    apikey = AccountCrypto.decrypt(apikey),
    name = name,
    grade = grade,
    school = school,
    schoolGuid = schoolGuid,
    schoolId = schoolId,
    role = role.toRole(),
    sex = sex,
    sid = AccountCrypto.decrypt(sid),
    sessionId = AccountCrypto.decrypt(sessionId),
    active = active,
    addedAt = addedAt,
)

private fun Account.toAccountEntity(): AccountEntity = AccountEntity(
    guid = AccountCrypto.encrypt(guid),
    guidHash = AccountCrypto.guidHash(guid),
    apikey = AccountCrypto.encrypt(apikey),
    name = name,
    grade = grade,
    school = school,
    schoolGuid = schoolGuid,
    schoolId = schoolId,
    role = role.name,
    sex = sex,
    sid = AccountCrypto.encrypt(sid),
    sessionId = AccountCrypto.encrypt(sessionId),
    active = active,
    addedAt = addedAt,
)
