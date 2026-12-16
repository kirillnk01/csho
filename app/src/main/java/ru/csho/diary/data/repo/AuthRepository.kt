package ru.csho.diary.data.repo

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import ru.csho.diary.core.AppConfig
import ru.csho.diary.core.DateTools
import ru.csho.diary.core.DemoConfig
import ru.csho.diary.data.local.AccountStore
import ru.csho.diary.data.remote.AccountHolder
import ru.csho.diary.data.remote.AppJson
import ru.csho.diary.data.remote.DiaryApi
import ru.csho.diary.data.remote.NetworkFactory
import ru.csho.diary.domain.model.Account
import ru.csho.diary.domain.model.LoginOutcome
import ru.csho.diary.domain.model.Role

class AuthRepository(
    private val accountStore: AccountStore,
    private val api: DiaryApi,
    private val network: NetworkFactory,
) {
    private val refreshMutex = Mutex()
    private var lastRefreshAt = 0L

    val accounts: Flow<List<Account>> = accountStore.observeAll()

    val activeAccount: Flow<Account?> = accountStore.observeActive()
        .onEach { AccountHolder.account = it }

    suspend fun bootstrap() {
        val active = accountStore.active()
        AccountHolder.account = active
        network.refreshHook = { refreshSession() }
    }

    suspend fun current(): Account? = accountStore.active()

    /** Синхронный доступ к активному профилю для сетевых перехватчиков и репозиториев. */
    fun currentBlocking(): Account? = AccountHolder.account

    suspend fun loginWithSid(sid: String): LoginOutcome {
        if (sid.isBlank()) return LoginOutcome(null, "Пустой идентификатор сессии")
        return try {
            val response = api.login(
                buildJsonObject {
                    put("apikey", JsonPrimitive(AppConfig.PUBLIC_API_KEY))
                    put("sid", JsonPrimitive(sid.trim()))
                },
            )
            if (!response.success || response.data == null) {
                LoginOutcome(null, response.message.ifBlank { "Сервер отклонил сессию Госуслуг" })
            } else {
                val accounts = accountsFromLogin(response.data!!, sid)
                if (accounts.isEmpty()) {
                    LoginOutcome(null, response.message.ifBlank { "В профиле нет привязанных участников" })
                } else {
                    persist(accounts, activeGuid = accounts.first().guid)
                    LoginOutcome(accounts.first())
                }
            }
        } catch (error: Exception) {
            LoginOutcome(null, error.friendlyMessage())
        }
    }

    suspend fun loginWithPassword(login: String, password: String, apikey: String = AppConfig.PUBLIC_API_KEY): LoginOutcome {
        if (login.isBlank() || password.isBlank()) return LoginOutcome(null, "Введите логин и пароль")
        return try {
            val response = api.login(
                buildJsonObject {
                    put("apikey", JsonPrimitive(apikey.trim().ifBlank { AppConfig.PUBLIC_API_KEY }))
                    put("login", JsonPrimitive(login.trim()))
                    put("password", JsonPrimitive(password))
                },
            )
            if (!response.success || response.data == null) {
                LoginOutcome(null, response.message.ifBlank { "Неверный логин или пароль" })
            } else {
                val accounts = accountsFromLogin(response.data!!, sid = "")
                if (accounts.isEmpty()) {
                    LoginOutcome(null, response.message.ifBlank { "В профиле нет привязанных участников" })
                } else {
                    persist(accounts, activeGuid = accounts.first().guid)
                    LoginOutcome(accounts.first())
                }
            }
        } catch (error: Exception) {
            LoginOutcome(null, error.friendlyMessage())
        }
    }

    /**
     * Ручной ввод. Поддерживаются форматы:
     * `guid`, `guid|apikey`, `guid apikey`, `sid=...`, `guid=...;apikey=...`, JSON.
     */
    suspend fun loginManually(input: String, login: String = "", password: String = ""): LoginOutcome {
        val raw = input.trim()
        if (raw.isBlank()) {
            if (login.isNotBlank() && password.isNotBlank()) return loginWithPassword(login, password)
            return LoginOutcome(null, "Вставьте токен, guid или JSON")
        }
        if (raw.startsWith("{")) {
            val parsed = runCatching { AppJson.instance.parseToJsonElement(raw).jsonObject }.getOrNull()
                ?: return LoginOutcome(null, "Некорректный JSON")
            val sid = parsed["sid"]?.jsonPrimitive?.contentOrNull()
            if (!sid.isNullOrBlank()) return loginWithSid(sid)
            val guid = parsed["guid"]?.jsonPrimitive?.contentOrNull()
                ?: parsed["SYS_GUID"]?.jsonPrimitive?.contentOrNull()
                ?: parsed["user_sys_guid"]?.jsonPrimitive?.contentOrNull()
                ?: return LoginOutcome(null, "В JSON нет поля guid")
            val apikey = parsed["apikey"]?.jsonPrimitive?.contentOrNull()
                ?: parsed["api_key"]?.jsonPrimitive?.contentOrNull()
                ?: AppConfig.PUBLIC_API_KEY
            val name = parsed["name"]?.jsonPrimitive?.contentOrNull()
                ?: parsed["user_name"]?.jsonPrimitive?.contentOrNull()
                ?: "Ученик"
            return saveManual(guid, apikey, name)
        }

        val sid = Regex("""sid\s*[=:]\s*([^\s;,]+)""", RegexOption.IGNORE_CASE).find(raw)
        if (sid != null) return loginWithSid(sid.groupValues[1])

        val guidAssign = Regex("""guid\s*[=:]\s*([^\s;,]+)""", RegexOption.IGNORE_CASE).find(raw)
        val apikeyAssign = Regex("""api_?key\s*[=:]\s*([^\s;,]+)""", RegexOption.IGNORE_CASE).find(raw)
        if (guidAssign != null) {
            return saveManual(
                guid = guidAssign.groupValues[1],
                apikey = apikeyAssign?.groupValues?.getOrNull(1) ?: AppConfig.PUBLIC_API_KEY,
                name = "Ученик",
            )
        }

        val tokens = raw.split('|', ' ', '\n', '\t', ';').map { it.trim() }.filter { it.isNotBlank() }
        val guid = tokens.firstOrNull() ?: return LoginOutcome(null, "Не удалось распознать guid")
        if (guid.length < 6) return LoginOutcome(null, "guid слишком короткий")
        val apikey = tokens.getOrNull(1) ?: AppConfig.PUBLIC_API_KEY
        return saveManual(guid, apikey, "Ученик")
    }

    private suspend fun saveManual(guid: String, apikey: String, name: String): LoginOutcome {
        val warning = try {
            val response = api.diaryDay(
                buildJsonObject {
                    put("apikey", JsonPrimitive(apikey))
                    put("guid", JsonPrimitive(guid))
                    put("date", JsonPrimitive(DateTools.todayString()))
                },
            )
            if (!response.success) "Сервер ответил: ${response.message.ifBlank { "нет данных" }}. Токен сохранён."
            else null
        } catch (_: Exception) {
            "Сервер недоступен. Токен сохранён, данные подтянутся позже."
        }
        val account = Account(
            guid = guid,
            apikey = apikey,
            name = name,
            role = Role.STUDENT,
            active = true,
            addedAt = System.currentTimeMillis(),
        )
        persist(listOf(account), account.guid)
        return LoginOutcome(account, warning)
    }

    private suspend fun accountsFromLogin(data: ru.csho.diary.data.remote.dto.LoginDto, sid: String): List<Account> {
        val result = mutableListOf<Account>()
        val seen = mutableSetOf<String>()
        data.schools.forEach { school ->
            val schoolInfo = school.school
            school.participant?.let { participant ->
                if (participant.sysGuid.isNotBlank() && seen.add(participant.sysGuid)) {
                    result += Account(
                        guid = participant.sysGuid,
                        apikey = AppConfig.PUBLIC_API_KEY,
                        name = participant.fullName.ifBlank { data.fullName },
                        grade = participant.grade?.name.orEmpty(),
                        school = schoolInfo?.shortName?.ifBlank { schoolInfo.name }
                            ?: participant.grade?.school?.shortName?.ifBlank { participant.grade?.school?.name.orEmpty() }
                            ?: "",
                        schoolGuid = schoolInfo?.sysGuid
                            ?: participant.grade?.school?.sysGuid.orEmpty(),
                        schoolId = schoolInfo?.id?.toString()
                            ?: participant.grade?.school?.id?.toString().orEmpty(),
                        role = Role.STUDENT,
                        sex = participant.sex,
                        sid = sid,
                        sessionId = data.sessionId,
                        active = result.isEmpty(),
                        addedAt = System.currentTimeMillis(),
                    )
                }
            }
            school.teacher?.let { teacher ->
                if (teacher.sysGuid.isNotBlank() && seen.add(teacher.sysGuid)) {
                    val full = listOf(teacher.surname, teacher.name, teacher.secondName)
                        .filter { it.isNotBlank() && it != "null" }.joinToString(" ")
                    result += Account(
                        guid = teacher.sysGuid,
                        apikey = AppConfig.PUBLIC_API_KEY,
                        name = full.ifBlank { data.fullName },
                        school = schoolInfo?.shortName?.ifBlank { schoolInfo.name }.orEmpty(),
                        schoolGuid = schoolInfo?.sysGuid.orEmpty(),
                        schoolId = schoolInfo?.id?.toString().orEmpty(),
                        role = Role.TEACHER,
                        sex = teacher.sex,
                        sid = sid,
                        sessionId = data.sessionId,
                        active = result.isEmpty(),
                        addedAt = System.currentTimeMillis(),
                    )
                }
            }
            school.userParticipants.forEach { participant ->
                if (participant.sysGuid.isNotBlank() && seen.add(participant.sysGuid)) {
                    // USER_PARTICIPANTS — это дети/ученики, привязанные к
                    // аккаунту родителя. Каждый из них становится отдельным
                    // профилем дневника, чтобы переключаться без повторного
                    // входа через Госуслуги.
                    result += Account(
                        guid = participant.sysGuid,
                        apikey = AppConfig.PUBLIC_API_KEY,
                        name = participant.fullName.ifBlank { data.fullName },
                        grade = participant.grade?.name.orEmpty(),
                        school = schoolInfo?.shortName?.ifBlank { schoolInfo.name }
                            ?: participant.grade?.school?.shortName?.ifBlank { participant.grade?.school?.name.orEmpty() }
                            ?: "",
                        schoolGuid = schoolInfo?.sysGuid
                            ?: participant.grade?.school?.sysGuid.orEmpty(),
                        schoolId = schoolInfo?.id?.toString()
                            ?: participant.grade?.school?.id?.toString().orEmpty(),
                        role = Role.STUDENT,
                        sex = participant.sex,
                        sid = sid,
                        sessionId = data.sessionId,
                        active = result.isEmpty(),
                        addedAt = System.currentTimeMillis(),
                    )
                }
            }
        }
        return result
    }

    private suspend fun persist(accounts: List<Account>, activeGuid: String) {
        accounts.forEach { accountStore.upsert(it) }
        accountStore.makeActive(activeGuid)
        val active = accountStore.byGuid(activeGuid)
        AccountHolder.account = active
    }

    suspend fun switchTo(guid: String) {
        accountStore.makeActive(guid)
        AccountHolder.account = accountStore.byGuid(guid)
    }

    suspend fun updateProfile(guid: String, name: String, grade: String, school: String) {
        accountStore.updateProfile(guid, name, grade, school)
        AccountHolder.account = accountStore.byGuid(guid)
    }

    suspend fun delete(guid: String) {
        val wasActive = accountStore.byGuid(guid)?.active == true
        accountStore.delete(guid)
        if (wasActive) {
            val next = accountStore.all().firstOrNull()
            if (next != null) {
                accountStore.makeActive(next.guid)
                AccountHolder.account = accountStore.byGuid(next.guid)
            } else {
                AccountHolder.account = null
            }
        }
    }

    suspend fun logoutEverywhere() {
        accountStore.clearActive()
        AccountHolder.account = null
    }

    /** Реальное обновление сессии для OkHttp Authenticator. */
    fun refreshSession(): Boolean = runBlocking {
        val account = AccountHolder.account ?: return@runBlocking false
        if (account.guid == DemoConfig.GUID) return@runBlocking false
        if (account.sid.isBlank()) return@runBlocking false
        if (System.currentTimeMillis() - lastRefreshAt < 15_000L) return@runBlocking false
        refreshMutex.withLock {
            if (System.currentTimeMillis() - lastRefreshAt < 15_000L) return@withLock false
            lastRefreshAt = System.currentTimeMillis()
            runCatching {
                val response = api.login(
                    buildJsonObject {
                        put("apikey", JsonPrimitive(account.apikey))
                        put("sid", JsonPrimitive(account.sid))
                    },
                )
                if (response.success) {
                    val sessionId = response.data?.sessionId.orEmpty()
                    // Один вход родителя создаёт несколько детских профилей
                    // с общим sid. Обновляем сессию у всех, иначе после
                    // переключения ребёнка запросы уйдут с протухшим токеном.
                    val siblings = accountStore.all()
                        .filter { it.sid.isNotBlank() && it.sid == account.sid }
                    val targets = siblings.ifEmpty { listOf(account) }
                    targets.forEach { sibling ->
                        accountStore.updateSession(
                            sibling.guid,
                            sibling.sid,
                            sessionId.ifBlank { sibling.sessionId },
                        )
                    }
                    AccountHolder.account = accountStore.byGuid(account.guid)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
        }
    }

    fun applySessionToHolder(account: Account) {
        AccountHolder.account = account
    }
}

private fun JsonPrimitive.contentOrNull(): String? = content.takeIf { it.isNotBlank() }

fun Throwable.friendlyMessage(): String = when (this) {
    is java.net.SocketTimeoutException -> "Сервер не отвечает (таймаут)"
    is java.net.UnknownHostException -> "Нет соединения с интернетом"
    is java.net.ConnectException -> "Сервер недоступен"
    is javax.net.ssl.SSLException -> "Ошибка защищённого соединения"
    else -> message?.takeIf { it.isNotBlank() } ?: "Неизвестная ошибка сети"
}
