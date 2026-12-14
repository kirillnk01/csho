package ru.csho.diary.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.Authenticator
import okhttp3.Interceptor
import retrofit2.Retrofit
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import ru.csho.diary.core.AppConfig
import ru.csho.diary.domain.model.Account
import java.io.IOException
import java.util.concurrent.TimeUnit

object AppJson {
    val instance = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
        encodeDefaults = true
    }
}

/** Активный аккаунт в памяти: нужен синхронным перехватчикам OkHttp. */
object AccountHolder {
    @Volatile
    var account: Account? = null
}

class NetworkFactory {
    /** Устанавливается AppGraph: пытается обновить сессию по сохранённому sid. */
    @Volatile
    var refreshHook: (() -> Boolean)? = null

    private val retryInterceptor = Interceptor { chain ->
        val request = chain.request()
        var attempt = 0
        var lastError: IOException? = null
        var response: Response? = null
        while (attempt <= AppConfig.MAX_RETRIES) {
            try {
                if (response != null) response.close()
                response = chain.proceed(request)
                if (response.code !in 500..599 || attempt == AppConfig.MAX_RETRIES) {
                    return@Interceptor response
                }
                Thread.sleep(250L * (attempt + 1))
            } catch (error: IOException) {
                lastError = error
                if (attempt == AppConfig.MAX_RETRIES) throw error
                Thread.sleep(250L * (attempt + 1))
            }
            attempt++
        }
        throw lastError ?: IOException("Не удалось выполнить запрос")
    }

    private val headersInterceptor = Interceptor { chain ->
        val account = AccountHolder.account
        val builder = chain.request().newBuilder()
            .header("User-Agent", AppConfig.USER_AGENT)
            .header("Accept", "application/json")
            .header("X-Client", "CshoDiary")
        account?.let { current ->
            if (current.apikey.isNotBlank()) {
                builder.header("X-Api-Key", current.apikey)
                builder.header("Authorization", "Bearer ${current.apikey}")
            }
            if (current.guid.isNotBlank()) builder.header("X-Participant", current.guid)
            if (current.sessionId.isNotBlank()) builder.header("X-Session-Id", current.sessionId)
        }
        chain.proceed(builder.build())
    }

    private val authenticator = Authenticator { _, response ->
        if (response.code != 401 && response.code != 403) return@Authenticator null
        if (responseCount(response) >= 2) return@Authenticator null
        val refreshed = refreshHook?.invoke() ?: false
        if (!refreshed) return@Authenticator null
        val account = AccountHolder.account ?: return@Authenticator null
        response.request.newBuilder()
            .header("X-Api-Key", account.apikey)
            .header("Authorization", "Bearer ${account.apikey}")
            .build()
    }

    private fun responseCount(response: Response): Int {
        var result = 1
        var prior = response.priorResponse
        while (prior != null) {
            result++
            prior = prior.priorResponse
        }
        return result
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(AppConfig.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(AppConfig.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(AppConfig.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(AppConfig.READ_TIMEOUT_SECONDS + 4, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor(headersInterceptor)
            .addInterceptor(retryInterceptor)
            .addInterceptor(NetworkLoggingInterceptor())
            .authenticator(authenticator)
            .build()
    }

    val api: DiaryApi by lazy {
        Retrofit.Builder()
            .baseUrl(AppConfig.BASE_URL)
            .client(client)
            .addConverterFactory(AppJson.instance.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(DiaryApi::class.java)
    }

    fun emptyBody(): JsonObject = JsonObject(emptyMap())

    fun body(vararg pairs: Pair<String, String>): JsonObject =
        JsonObject(pairs.associate { (key, value) -> key to kotlinx.serialization.json.JsonPrimitive(value) })
}
