package ru.csho.diary

import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.coroutines.runBlocking
import ru.csho.diary.ui.AppViewModel
import ru.csho.diary.ui.AppVmFactory
import ru.csho.diary.ui.GradesViewModel
import ru.csho.diary.ui.MoreViewModel
import ru.csho.diary.ui.NotesViewModel
import ru.csho.diary.ui.ScheduleViewModel
import ru.csho.diary.ui.ToolsViewModel
import ru.csho.diary.ui.auth.LoginScreen
import ru.csho.diary.ui.components.AppBackground
import ru.csho.diary.ui.components.NavPanel
import ru.csho.diary.ui.components.NavPanelItem
import ru.csho.diary.ui.components.UpdatePromptDialog
import ru.csho.diary.ui.components.rememberAppUpdater
import ru.csho.diary.ui.navigation.DeepLinkHandler
import ru.csho.diary.ui.navigation.Route
import ru.csho.diary.ui.navigation.asRoute
import ru.csho.diary.ui.screens.AnalyticsScreen
import ru.csho.diary.ui.screens.AppearanceScreen
import ru.csho.diary.ui.screens.ArchiveScreen
import ru.csho.diary.ui.screens.BackupScreen
import ru.csho.diary.ui.screens.CalculatorScreen
import ru.csho.diary.ui.screens.DataScreen
import ru.csho.diary.ui.screens.DashboardSettingsScreen
import ru.csho.diary.ui.screens.DebugScreen
import ru.csho.diary.ui.screens.DemoModeScreen
import ru.csho.diary.ui.screens.DiagnosticsScreen
import ru.csho.diary.ui.screens.GradesScreen
import ru.csho.diary.ui.screens.HolidayScreen
import ru.csho.diary.ui.screens.HomeScreen
import ru.csho.diary.ui.screens.LockScreen
import ru.csho.diary.ui.screens.MoreScreen
import ru.csho.diary.ui.screens.NotesScreen
import ru.csho.diary.ui.screens.NotificationsSettingsScreen
import ru.csho.diary.ui.screens.OnboardingScreen
import ru.csho.diary.ui.screens.PrivacyPolicyScreen
import ru.csho.diary.ui.screens.ReportCardScreen
import ru.csho.diary.ui.screens.ResultsScreen
import ru.csho.diary.ui.screens.ScheduleScreen
import ru.csho.diary.ui.screens.SearchScreen
import ru.csho.diary.ui.screens.SecurityScreen
import ru.csho.diary.ui.screens.SettingsScreen
import ru.csho.diary.ui.screens.SubjectDetailScreen
import ru.csho.diary.ui.screens.TeachersScreen
import ru.csho.diary.ui.screens.ToolsScreen
import ru.csho.diary.ui.screens.UpdateScreen
import ru.csho.diary.ui.screens.WidgetsScreen
import ru.csho.diary.ui.theme.CshoTheme
import kotlin.math.sqrt

class MainActivity : FragmentActivity() {
    private var pendingDeepLink by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLink = routeFromIntent(intent)

        // Тестовый хук: позволяет androidTest стартовать сразу с экрана входа.
        if (BuildConfig.DEBUG && intent.getBooleanExtra("ui_test", false)) {
            runBlocking {
                AppGraph.settings.completeOnboarding()
                AppGraph.settings.clearPin()
                AppGraph.settings.setDemoMode(false)
                AppGraph.auth.logoutEverywhere()
            }
        }

        setContent {
            val graph = AppGraph
            val factory = remember { AppVmFactory(graph) }
            val vm: AppViewModel = viewModel(factory = factory)
            val settings by vm.settings.collectAsStateWithLifecycle()
            val dark = when (settings.themeMode) {
                1 -> true
                2 -> false
                else -> isSystemInDarkTheme()
            }

            LaunchedEffect(dark) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }

            CshoTheme(settings = settings) {
                AppRoot(
                    vm = vm,
                    factory = factory,
                    deepLink = pendingDeepLink,
                    onDeepLinkConsumed = { pendingDeepLink = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        routeFromIntent(intent)?.let { pendingDeepLink = it }
    }

    private fun routeFromIntent(intent: Intent?): String? =
        DeepLinkHandler.routeFor(intent?.data)
}

private data class TabSpec(val route: Route, val label: String, val icon: ImageVector)

private val tabs = listOf(
    TabSpec(Route.Home, "Главная", Icons.Rounded.Home),
    TabSpec(Route.Schedule, "Дневник", Icons.Rounded.CalendarMonth),
    TabSpec(Route.Grades, "Оценки", Icons.Rounded.Grade),
    TabSpec(Route.Tools, "Инструменты", Icons.Rounded.Handyman),
    TabSpec(Route.More, "Ещё", Icons.Rounded.MoreHoriz),
)

@Composable
private fun AppRoot(
    vm: AppViewModel,
    factory: AppVmFactory,
    deepLink: String?,
    onDeepLinkConsumed: () -> Unit,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    val account by vm.activeAccount.collectAsStateWithLifecycle()
    val decoy by vm.decoy.collectAsStateWithLifecycle()
    val ready by vm.ready.collectAsStateWithLifecycle()
    val lockChecked by vm.lockChecked.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val locked by vm.locked.collectAsStateWithLifecycle()
    // Обновления: в standard — проверка релизов GitHub и установка APK,
    // в rustore — пустая заглушка без сети и установщика.
    val updater = rememberAppUpdater()

    LaunchedEffect(settings.autoUpdateCheck, settings.onboardingDone, account?.guid) {
        if (updater.supported) {
            updater.autoCheckOnce(
                settings.autoUpdateCheck && settings.onboardingDone && account != null,
            )
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val current = backStackEntry?.destination

    LaunchedEffect(Unit) {
        vm.events.collect { message -> snackbar.showSnackbar(message) }
    }

    // Блокировка больше НЕ снимается из UI. `AppViewModel` сам читает
    // сохранённый PIN из DataStore и только после этого выставляет
    // lockChecked = true. Раньше здесь стоял `if (ready && !settings.hasPin)
    // markUnlocked()`, и из-за гонки с начальным AppSettings() (hasPin =
    // false) холодный старт открывался мимо PIN.

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, settings.hasPin, account?.guid) {
        val observer = LifecycleEventObserver { _, event ->
            // ON_STOP срабатывает и при сворачивании, и при блокировке
            // экрана телефона — именно здесь ставим флаг блокировки.
            if (event == Lifecycle.Event.ON_STOP && settings.hasPin && account != null) {
                vm.lockIfProtected()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(account?.guid) {
        if (account != null) {
            vm.refresh(silent = true)
            runCatching {
                navController.navigate(Route.Home) {
                    popUpTo(navController.graph.findStartDestination().id) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }
    }

    LaunchedEffect(deepLink) {
        val route = deepLink ?: return@LaunchedEffect
        onDeepLinkConsumed()
        runCatching {
            navController.navigate(route.asRoute()) { launchSingleTop = true }
        }
    }

    ShakePanic(
        enabled = settings.panicEnabled && settings.shakePanic && account != null && !locked,
        onShake = { vm.panic() },
    )

    Box(modifier = Modifier.fillMaxSize()) {
        AppBackground(settings)
        UpdatePromptDialog(updater)

        when {
            !ready || !lockChecked -> SplashScreen()

            !settings.onboardingDone -> OnboardingScreen(
                vm = vm,
                onDone = { vm.completeOnboarding() },
            )

            settings.hasPin && locked -> LockScreen(
                vm = vm,
                onUnlocked = { vm.markUnlocked() },
            )

            accounts.isEmpty() || account == null -> LoginScreen(vm = vm)

            else -> {
                val isTab = tabs.any { tab -> current?.hasRoute(tab.route::class) == true }

                fun navigate(route: String) {
                    if (route.isBlank()) return
                    navController.navigate(route.asRoute()) { launchSingleTop = true }
                }

                fun goBack() {
                    if (!navController.popBackStack()) {
                        navController.navigate(Route.Home) { launchSingleTop = true }
                    }
                }

                fun navigateTab(route: Route) {
                    if (current?.hasRoute(route::class) == true) {
                        // Повторный тап по активной вкладке возвращает к её
                        // корню. Раньше restoreState открывал последний
                        // вложенный экран — отсюда «перекинуло на другую
                        // страницу».
                        navController.popBackStack(route, inclusive = false)
                        return
                    }
                    navController.navigate(route) {
                        // Сбрасываем только вложенные экраны текущей вкладки,
                        // не сохраняя их состояние. Это гарантирует, что по
                        // нажатию откроется именно выбранный раздел.
                        popUpTo(navController.graph.findStartDestination().id) { inclusive = false }
                        launchSingleTop = true
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbar) },
                    bottomBar = {
                        if (isTab) {
                            // Плавающая панель эталона: таблетка surfaceContainer
                            // с тенью 14 dp и обводкой outlineVariant. Логика
                            // navigateTab не меняется.
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                val selectedKey = tabs
                                    .firstOrNull { current?.hasRoute(it.route::class) == true }
                                    ?.route?.let { it::class.simpleName.orEmpty() }
                                    .orEmpty()
                                NavPanel(
                                    items = tabs.map { tab ->
                                        NavPanelItem(
                                            key = tab.route::class.simpleName.orEmpty(),
                                            label = tab.label,
                                            icon = tab.icon,
                                            testTag = "tab_" + tab.route::class.simpleName.orEmpty().lowercase(),
                                        )
                                    },
                                    selectedKey = selectedKey,
                                    onSelect = { key ->
                                        tabs.firstOrNull { it.route::class.simpleName == key }
                                            ?.let { navigateTab(it.route) }
                                    },
                                    showLabels = settings.navStyle != 2,
                                    labelsForSelectedOnly = false,
                                    modifier = Modifier
                                        .widthIn(max = 560.dp)
                                        .fillMaxWidth()
                                        .testTag("nav_panel"),
                                )
                            }
                        }
                    },
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (isTab) Modifier.padding(bottom = padding.calculateBottomPadding())
                                else Modifier.navigationBarsPadding(),
                            ),
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = Route.Home,
                            modifier = Modifier.fillMaxSize(),
                            // Material Motion: мягкое появление с масштабом
                            // 0.96 → 1 и пружиной StiffnessMediumLow.
                            enterTransition = {
                                fadeIn(tween(240)) + scaleIn(
                                    initialScale = 0.96f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow,
                                    ),
                                )
                            },
                            exitTransition = { fadeOut(tween(160)) },
                            popEnterTransition = {
                                fadeIn(tween(200)) + scaleIn(initialScale = 0.98f)
                            },
                            popExitTransition = { fadeOut(tween(140)) },
                        ) {
                            composable<Route.Home> {
                                HomeScreen(vm = vm, navigate = ::navigate, decoy = decoy)
                            }
                            composable<Route.Schedule> {
                                val screenVm: ScheduleViewModel = viewModel(factory = factory)
                                ScheduleScreen(vm = screenVm, navigate = ::navigate, decoy = decoy)
                            }
                            composable<Route.Grades> {
                                val screenVm: GradesViewModel = viewModel(factory = factory)
                                GradesScreen(
                                    vm = screenVm,
                                    navigate = ::navigate,
                                    decoy = decoy,
                                    showPeriodAverages = settings.showPeriodAverages,
                                )
                            }
                            composable<Route.Tools> {
                                ToolsScreen(navigate = ::navigate)
                            }
                            composable<Route.More> {
                                val screenVm: MoreViewModel = viewModel(factory = factory)
                                MoreScreen(
                                    vm = vm,
                                    more = screenVm,
                                    navigate = ::navigate,
                                    decoy = decoy,
                                    onExitDecoy = { vm.exitDecoy() },
                                    onProfiles = { vm.logout() },
                                    updater = updater,
                                )
                            }
                            composable<Route.Search> {
                                val screenVm: ToolsViewModel = viewModel(factory = factory)
                                SearchScreen(vm = screenVm, navigateBack = ::goBack, navigate = ::navigate)
                            }
                            composable<Route.Notes> {
                                val screenVm: NotesViewModel = viewModel(factory = factory)
                                NotesScreen(vm = screenVm, navigateBack = ::goBack, decoy = decoy)
                            }
                            composable<Route.Note> { entry ->
                                val route = entry.toRoute<Route.Note>()
                                val screenVm: NotesViewModel = viewModel(factory = factory)
                                NotesScreen(
                                    vm = screenVm,
                                    navigateBack = ::goBack,
                                    decoy = decoy,
                                    initialNoteId = route.id,
                                )
                            }
                            composable<Route.Teachers> {
                                val screenVm: NotesViewModel = viewModel(factory = factory)
                                TeachersScreen(vm = screenVm, navigateBack = ::goBack)
                            }
                            composable<Route.Archive> {
                                val screenVm: MoreViewModel = viewModel(factory = factory)
                                ArchiveScreen(vm = screenVm, navigateBack = ::goBack)
                            }
                            composable<Route.Backup> {
                                val screenVm: ToolsViewModel = viewModel(factory = factory)
                                BackupScreen(vm = screenVm, navigateBack = ::goBack)
                            }
                            composable<Route.Diagnostics> {
                                val screenVm: ToolsViewModel = viewModel(factory = factory)
                                DiagnosticsScreen(appVm = vm, toolsVm = screenVm, navigateBack = ::goBack)
                            }
                            composable<Route.Debug> {
                                if (BuildConfig.DEBUG) {
                                    DebugScreen(navigateBack = ::goBack)
                                } else {
                                    LaunchedEffect(Unit) { goBack() }
                                }
                            }
                            composable<Route.Widgets> {
                                WidgetsScreen(navigateBack = ::goBack)
                            }
                            composable<Route.Analytics> {
                                val screenVm: GradesViewModel = viewModel(factory = factory)
                                AnalyticsScreen(vm = screenVm, navigateBack = ::goBack)
                            }
                            composable<Route.Calculator> {
                                CalculatorScreen(navigateBack = ::goBack)
                            }
                            composable<Route.ReportCard> {
                                val screenVm: GradesViewModel = viewModel(factory = factory)
                                val account by vm.activeAccount.collectAsStateWithLifecycle()
                                ReportCardScreen(
                                    vm = screenVm,
                                    studentName = account?.name.orEmpty(),
                                    studentClass = account?.grade.orEmpty(),
                                    school = account?.school.orEmpty(),
                                    navigateBack = ::goBack,
                                )
                            }
                            composable<Route.Tabel> {
                                val screenVm: GradesViewModel = viewModel(factory = factory)
                                val account by vm.activeAccount.collectAsStateWithLifecycle()
                                ResultsScreen(
                                    vm = screenVm,
                                    studentName = account?.name.orEmpty(),
                                    studentClass = account?.grade.orEmpty(),
                                    school = account?.school.orEmpty(),
                                    navigateBack = ::goBack,
                                )
                            }
                            composable<Route.Update> {
                                UpdateScreen(updater = updater, navigateBack = ::goBack)
                            }
                            composable<Route.Settings> {
                                SettingsScreen(
                                    vm = vm,
                                    navigate = ::navigate,
                                    navigateBack = ::goBack,
                                    updater = updater,
                                )
                            }
                            composable<Route.Privacy> {
                                PrivacyPolicyScreen(navigateBack = ::goBack)
                            }
                            composable<Route.Appearance> {
                                AppearanceScreen(vm = vm, navigateBack = ::goBack)
                            }
                            composable<Route.Security> {
                                SecurityScreen(vm = vm, navigateBack = ::goBack)
                            }
                            composable<Route.Notifications> {
                                NotificationsSettingsScreen(vm = vm, navigateBack = ::goBack)
                            }
                            composable<Route.Data> {
                                val screenVm: MoreViewModel = viewModel(factory = factory)
                                DataScreen(
                                    vm = vm,
                                    more = screenVm,
                                    navigate = ::navigate,
                                    navigateBack = ::goBack,
                                )
                            }
                            composable<Route.Holiday> {
                                HolidayScreen(vm = vm, navigateBack = ::goBack)
                            }
                            composable<Route.DashboardSettings> {
                                DashboardSettingsScreen(vm = vm, navigateBack = ::goBack)
                            }
                            composable<Route.Demo> {
                                DemoModeScreen(vm = vm, navigateBack = ::goBack)
                            }
                            composable<Route.Subject> { entry ->
                                val route = entry.toRoute<Route.Subject>()
                                val screenVm: GradesViewModel = viewModel(factory = factory)
                                SubjectDetailScreen(
                                    guid = route.guid,
                                    from = route.from,
                                    to = route.to,
                                    vm = screenVm,
                                    navigateBack = ::goBack,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SplashScreen() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_app_logo),
                contentDescription = null,
                modifier = Modifier
                    .size(84.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(24.dp)),
            )
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 3.dp)
        }
    }
}

@Composable
private fun ShakePanic(enabled: Boolean, onShake: () -> Unit) {
    val context = LocalContext.current
    val latestOnShake by rememberUpdatedState(onShake)

    DisposableEffect(enabled) {
        if (!enabled) {
            onDispose { }
        } else {
            val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val sensor = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if (manager == null || sensor == null) {
                onDispose { }
            } else {
                var lastShake = 0L
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        val gX = event.values[0] / SensorManager.GRAVITY_EARTH
                        val gY = event.values[1] / SensorManager.GRAVITY_EARTH
                        val gZ = event.values[2] / SensorManager.GRAVITY_EARTH
                        val g = sqrt(gX * gX + gY * gY + gZ * gZ)
                        val now = System.currentTimeMillis()
                        if (g > 2.7f && now - lastShake > 1_500L) {
                            lastShake = now
                            latestOnShake()
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }
                manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
                onDispose { manager.unregisterListener(listener) }
            }
        }
    }
}
