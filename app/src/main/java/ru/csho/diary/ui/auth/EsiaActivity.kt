package ru.csho.diary.ui.auth

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import ru.csho.diary.AppGraph
import ru.csho.diary.core.AppConfig
import ru.csho.diary.data.remote.AppJson
import ru.csho.diary.domain.model.AppSettings
import ru.csho.diary.ui.theme.CshoTheme

/**
 * Вход через Госуслуги (ЕСИА) во встроенном WebView.
 *
 * Схема:
 * 1. Перед стартом очищаем cookies и включаем JS/DOM storage/third-party cookies —
 *    иначе WebView приносит устаревшую сессию и ЕСИА отвечает «некорректный state».
 * 2. Каждый переход главного фрейма проверяется в [shouldOverrideUrlLoading]:
 *    из URL достаются `code`/`state`/`sid`, а из cookie — `X1_SSO`.
 * 3. На страницах портала ЦШО (`edu.orb.ru`/`mp.edu.orb.ru`) параметры
 *    скрытых полей формы читаются через `evaluateJavascript` с callback —
 *    без JavascriptInterface; на страницах ввода пароля ЕСИА скрипты не
 *    выполняются.
 * 4. `X1_SSO` обменивается на профиль через `journals/login`; сохраняется `guid`.
 * 5. Если портал сообщает об ошибке state, один раз пробуем резервный URL,
 *    затем показываем Snackbar с кнопкой «Попробовать снова».
 *
 * В логи попадают только длины значений и хосты — без токенов, cookie и паролей.
 */
class EsiaActivity : ComponentActivity() {

    private var webView: WebView? = null
    private var handled = false
    private var startUrlIndex = 0
    private var lastCode: String? = null
    private var lastState: String? = null

    private var ui by mutableStateOf(EsiaUiState())
    private val errors = MutableSharedFlow<String>(extraBufferCapacity = 1)
    private val snackbarHostState = SnackbarHostState()

    private val startUrls = listOf(
        AppConfig.ESIA_START_URL,
        AppConfig.ESIA_FALLBACK_URL,
    )

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val view = webView
                    if (view != null && view.canGoBack()) view.goBack() else finish()
                }
            },
        )

        setContent {
            val settings by AppGraph.settings.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings(),
            )
            CshoTheme(settings = settings) {
                EsiaContent(
                    status = ui.status,
                    loading = ui.loading,
                    snackbarHostState = snackbarHostState,
                    onBack = { finish() },
                    onRetry = ::retry,
                    onCreateWebView = ::createWebView,
                )
            }

            LaunchedEffect(Unit) {
                errors.collect { message ->
                    val result = snackbarHostState.showSnackbar(
                        message = message,
                        actionLabel = "Попробовать снова",
                        withDismissAction = true,
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) retry()
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(context: Context): WebView {
        val manager = CookieManager.getInstance()
        manager.setAcceptCookie(true)

        val view = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = false
                loadsImagesAutomatically = true
                javaScriptCanOpenWindowsAutomatically = false
                setSupportMultipleWindows(false)
                allowFileAccess = false
                allowContentAccess = false
                allowFileAccessFromFileURLs = false
                allowUniversalAccessFromFileURLs = false
                useWideViewPort = true
                loadWithOverviewMode = true
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            }
            webViewClient = PortalClient()
        }
        manager.setAcceptThirdPartyCookies(view, true)
        webView = view
        beginAuth(view)
        return view
    }

    /**
     * Полностью сбрасывает сессию WebView и загружает страницу входа.
     * Очистка cookies до старта — ключевое исправление ошибки «некорректный state»:
     * старый `state`/сессия не должны переживать повторный вход.
     */
    private fun beginAuth(view: WebView) {
        handled = false
        lastCode = null
        lastState = null
        ui = EsiaUiState(status = "Загрузка Госуслуг…", loading = true)

        runCatching {
            view.stopLoading()
            view.clearCache(true)
            view.clearHistory()
            view.clearFormData()
            // localStorage/sessionStorage тоже хранят state ЕСИА, поэтому их
            // обязательно чистим: иначе повторный вход снова даёт «некорректный state».
            WebStorage.getInstance().deleteAllData()
        }

        val manager = CookieManager.getInstance()
        manager.setAcceptCookie(true)
        manager.setAcceptThirdPartyCookies(view, true)
        manager.removeAllCookies {
            manager.flush()
            view.post {
                val url = startUrls.getOrElse(startUrlIndex) { AppConfig.ESIA_START_URL }
                Log.i(TAG, "ESIA start: ${url.substringBefore('?')}")
                view.loadUrl(url)
            }
        }
    }

    private fun retry() {
        startUrlIndex = 0
        val view = webView ?: return
        beginAuth(view)
    }

    private inner class PortalClient : WebViewClient() {

        override fun shouldOverrideUrlLoading(
            view: WebView,
            request: WebResourceRequest,
        ): Boolean {
            if (!request.isForMainFrame) return false
            val url = request.url

            if (isTrustedUrl(url)) {
                return inspectUrl(url)
            }

            // Сторонние https-ссылки (помощь, политика и т.п.) открываем в браузере,
            // а http://, file://, javascript: и остальные схемы блокируем.
            return handleExternalUrl(url)
        }

        private fun handleExternalUrl(uri: Uri): Boolean {
            val scheme = uri.scheme?.lowercase()
            // Во внешний браузер — только сторонние HTTPS-ссылки.
            // http://, file://, javascript: и остальные схемы блокируем.
            if (scheme != "https") return true
            return runCatching {
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
                true
            }.getOrDefault(true)
        }

        override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
            super.onPageStarted(view, url, favicon)
            if (url.isNullOrBlank()) return
            ui = ui.copy(status = "Проверяем вход…", loading = true)
            checkCookie(url)
        }

        override fun onPageCommitVisible(view: WebView, url: String?) {
            super.onPageCommitVisible(view, url)
            probePage(view, url)
        }

        override fun onPageFinished(view: WebView, url: String?) {
            super.onPageFinished(view, url)
            if (url.isNullOrBlank()) return
            ui = ui.copy(loading = false)
            // Редиректы разбираются в shouldOverrideUrlLoading; здесь только
            // проверяем cookie и скрытые поля формы на уже загруженной странице.
            checkCookie(url)
            probePage(view, url)
        }

        override fun onReceivedError(
            view: WebView,
            request: WebResourceRequest,
            error: android.webkit.WebResourceError,
        ) {
            if (!request.isForMainFrame) return
            ui = ui.copy(
                status = "Не удалось открыть страницу Госуслуг. Проверьте интернет.",
                loading = false,
            )
            errors.tryEmit("Нет соединения с порталом Госуслуг.")
        }
    }

    /** @return true, если переход уже обработан и загрузку нужно отменить. */
    private fun inspectUrl(uri: Uri): Boolean {
        if (handled) return true

        val sid = uri.getQueryParameter("sid")
        if (!sid.isNullOrBlank()) {
            exchange(sid, source = "url.sid")
            return true
        }

        val code = uri.getQueryParameter("code")
        val state = uri.getQueryParameter("state")
        if (!code.isNullOrBlank()) lastCode = code
        if (!state.isNullOrBlank()) lastState = state
        if (!code.isNullOrBlank() || !state.isNullOrBlank()) {
            Log.i(TAG, "redirect: code=${code?.length ?: 0}, state=${state?.length ?: 0}, host=${uri.host}")
        }

        // На промежуточном редиректе с code/state портал ещё не выставил X1_SSO.
        // Сначала ищем cookie — это основной и самый надёжный путь.
        checkCookie(uri.toString())
        if (handled) return true

        // Резервный путь: если портал завершил вход OAuth-кодом на финальном
        // хосте, а X1_SSO так и не появился, пробуем обменять код как sid.
        if (!code.isNullOrBlank() && isFinalHost(uri)) {
            exchange(code, source = "url.code")
            return true
        }
        return false
    }

    /** Финальные адреса, на которых портал завершает вход. */
    private fun isFinalHost(uri: Uri): Boolean {
        val host = uri.host.orEmpty()
        if (host == AppConfig.DASHBOARD_HOST) return true
        return host == AppConfig.ESIA_HOST &&
            (uri.path.isNullOrBlank() || uri.path == "/")
    }

    private fun checkCookie(vararg urls: String) {
        if (handled) return
        val manager = CookieManager.getInstance()
        val candidates = buildList {
            addAll(urls.filter { it.isNotBlank() })
            add("https://${AppConfig.ESIA_HOST}/")
            add(AppConfig.ESIA_START_URL)
        }.distinct()

        val sso = candidates.asSequence()
            .mapNotNull { runCatching { manager.getCookie(it) }.getOrNull() }
            .flatMap { it.split(';').asSequence() }
            .map { it.trim() }
            .firstOrNull { it.startsWith("X1_SSO=", ignoreCase = true) }
            ?.substringAfter('=')
            ?.takeIf { it.isNotBlank() }

        if (sso != null) {
            exchange(sso, source = "cookie.X1_SSO")
        }
    }

    /**
     * Читает скрытые поля формы и текст ошибки через `evaluateJavascript` с
     * callback. Выполняется только на HTTPS-страницах портала ЦШО
     * (`edu.orb.ru`/`mp.edu.orb.ru`); на страницах входа ЕСИА и любых
     * остальных хостах скрипт не запускается.
     */
    private fun probePage(view: WebView, url: String?) {
        if (handled || url.isNullOrBlank()) return
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return
        if (!isPortalPage(uri)) return

        view.evaluateJavascript(PROBE_SCRIPT) { result ->
            if (handled || result.isNullOrBlank() || result == "null") return@evaluateJavascript
            runCatching {
                val root = AppJson.instance.parseToJsonElement(result).jsonObject
                val problem = root.string("problem")
                if (problem.isNotBlank()) onPortalProblem(problem)
                if (handled) return@runCatching

                val code = root.string("code")
                val state = root.string("state")
                val pageUrl = root.string("url").ifBlank { url }
                if (code.isNotBlank()) lastCode = code
                if (state.isNotBlank()) lastState = state
                if (code.isNotBlank() || state.isNotBlank()) {
                    Log.d(
                        TAG,
                        "form fields: code=${code.length}, state=${state.length}, " +
                            "host=${runCatching { Uri.parse(pageUrl).host }.getOrNull().orEmpty()}",
                    )
                    checkCookie(pageUrl)
                }
            }
        }
    }

    private fun JsonObject.string(key: String): String =
        (get(key) as? JsonPrimitive)?.contentOrNull.orEmpty()

    /** Страницы портала ЦШО (*.orb.ru), на которых допустим разбор скриптом. */
    private fun isPortalPage(uri: Uri): Boolean {
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase() ?: return false
        return matchesDomain(host, "orb.ru")
    }

    private fun matchesDomain(host: String, domain: String): Boolean =
        host.equals(domain, ignoreCase = true) ||
            host.endsWith(".$domain", ignoreCase = true)

    private fun onPortalProblem(text: String) {
        if (handled || !STATE_ERROR.containsMatchIn(text)) return
        Log.w(TAG, "portal reported state error, attempt=${startUrlIndex + 1}")
        if (startUrlIndex + 1 < startUrls.size) {
            startUrlIndex += 1
            ui = ui.copy(status = "Обновляем сессию входа…", loading = true)
            webView?.let { beginAuth(it) }
        } else {
            handled = false
            ui = ui.copy(status = "Не удалось войти", loading = false)
            errors.tryEmit("Сессия входа устарела. Попробуйте ещё раз.")
        }
    }

    private fun exchange(sid: String, source: String) {
        if (handled || sid.isBlank()) return
        handled = true
        Log.i(TAG, "exchange session from $source, length=${sid.length}")
        ui = ui.copy(status = "Входим в дневник…", loading = true)
        webView?.stopLoading()

        lifecycleScope.launch {
            val outcome = AppGraph.auth.loginWithSid(sid)
            val account = outcome.account
            if (account != null) {
                clearPortalData()
                setResult(RESULT_OK, Intent().putExtra("guid", account.guid))
                finish()
            } else {
                handled = false
                ui = ui.copy(
                    status = "Не удалось войти. Попробуйте ещё раз.",
                    loading = false,
                )
                errors.tryEmit(outcome.error ?: "Портал отклонил вход. Попробуйте ещё раз.")
            }
        }
    }

    private fun clearPortalData() {
        val view = webView
        runCatching {
            view?.stopLoading()
            view?.clearCache(true)
            view?.clearHistory()
            view?.clearFormData()
            WebStorage.getInstance().deleteAllData()
        }
        runCatching {
            val manager = CookieManager.getInstance()
            manager.removeAllCookies(null)
            manager.flush()
        }
    }

    override fun onDestroy() {
        webView?.let { view ->
            runCatching {
                view.stopLoading()
                view.destroy()
            }
        }
        webView = null
        super.onDestroy()
    }

    /**
     * HTTPS-адреса ЦШО/ЕСИА/Госуслуг, которые должны открываться внутри
     * WebView: все поддомены orb.ru, gosuslugi.ru и gu-st.ru участвуют в
     * цепочке редиректов входа, и их нельзя отдавать внешнему браузеру.
     */
    private fun isTrustedUrl(uri: Uri): Boolean {
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase() ?: return false
        return TRUSTED_DOMAINS.any { domain -> matchesDomain(host, domain) }
    }

    private data class EsiaUiState(
        val status: String = "Загрузка Госуслуг…",
        val loading: Boolean = true,
    )

    companion object {
        private const val TAG = "Esia"

        /** Домены (включая все поддомены), которые открываются внутри WebView. */
        private val TRUSTED_DOMAINS = listOf(
            "orb.ru",
            "gosuslugi.ru",
            "gu-st.ru",
        )

        /** Ошибки, после которых `state` заведомо недействителен. */
        private val STATE_ERROR = Regex(
            "(некорректн|неверн|недействительн)[а-яё\\s]*state|" +
                "invalid\\s+state|" +
                "state[^\\n]{0,60}(не совпадает|устарел|некорректен)",
            RegexOption.IGNORE_CASE,
        )

        /**
         * Возвращает JSON-объект с текстом страницы (для поиска ошибки state),
         * скрытыми полями формы и текущим URL. Ничего не отправляет наружу:
         * результат приходит только в callback `evaluateJavascript`.
         * Выполняется исключительно на доверенных HTTPS-страницах ЦШО.
         */
        private val PROBE_SCRIPT = """
            (function () {
              try {
                var text = (document.body && document.body.innerText) || '';
                var out = {};
                var inputs = document.querySelectorAll('input[name]');
                for (var i = 0; i < inputs.length; i++) {
                  var name = String(inputs[i].name);
                  if (/^(code|state|sid)$/i.test(name)) {
                    out[name.toLowerCase()] = inputs[i].value || '';
                  }
                }
                return {
                  problem: text.slice(0, 300),
                  code: out.code || out.sid || '',
                  state: out.state || '',
                  url: location.href
                };
              } catch (e) { return null; }
            })();
        """.trimIndent()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EsiaContent(
    status: String,
    loading: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onCreateWebView: (Context) -> WebView,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Вход через Госуслуги") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    IconButton(onClick = onRetry) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Начать заново")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (loading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
                Spacer(Modifier.height(4.dp))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    status,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = onRetry) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Обновить")
                }
            }
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("esia_webview"),
                factory = onCreateWebView,
                update = { },
            )
        }
    }
}
