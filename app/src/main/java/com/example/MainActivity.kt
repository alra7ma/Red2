package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppThemeMode
import com.example.model.CounterProfile
import com.example.model.MonitorPreset
import com.example.service.FloatingCounterOverlayService
import com.example.service.SniperAlarmController
import com.example.ui.MonitorViewModel
import com.example.ui.components.SniperRuleDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LiveWebViewScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TurboCheckoutScreen
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RedCounterTheme
import com.example.ui.theme.VodafoneCrimson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    DASHBOARD(
        titleRes = R.string.nav_dashboard,
        selectedIcon = Icons.Filled.Radar,
        unselectedIcon = Icons.Outlined.Radar,
        testTag = "nav_tab_dashboard",
    ),
    LIVE_PAGE(
        titleRes = R.string.nav_live_page,
        selectedIcon = Icons.Filled.Public,
        unselectedIcon = Icons.Outlined.Public,
        testTag = "nav_tab_live_page",
    ),
    HISTORY(
        titleRes = R.string.nav_history,
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        testTag = "nav_tab_history",
    ),
    SETTINGS(
        titleRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_tab_settings",
    ),
}

data class TurboCheckoutLaunch(
    val url: String,
    val title: String,
)

class MainActivity : ComponentActivity() {
    private val pendingTurboLaunch = MutableStateFlow<TurboCheckoutLaunch?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleSniperActionIntent(intent)
        setContent {
            val viewModel: MonitorViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val useDarkTheme = when (state.prefs.themeMode) {
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            RedCounterTheme(darkTheme = useDarkTheme) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    RedCounterMonitorRoot(
                        viewModel = viewModel,
                        pendingTurboLaunch = pendingTurboLaunch,
                        onClearPendingTurboLaunch = { pendingTurboLaunch.value = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSniperActionIntent(intent)
    }

    private fun handleSniperActionIntent(incoming: Intent?) {
        if (incoming == null) return
        val shouldStop = incoming.getBooleanExtra(SniperAlarmController.EXTRA_STOP_SNIPER, false)
        val urlToOpen = incoming.getStringExtra(SniperAlarmController.EXTRA_SNIPER_OPEN_URL)
        val counterTitle = incoming.getStringExtra(SniperAlarmController.EXTRA_SNIPER_COUNTER_TITLE)
            ?.takeIf { it.isNotBlank() } ?: "العداد المراقب"
        if (shouldStop) {
            (application as? RedCounterApp)?.container?.sniperAlarmController?.stopAlarm(
                cancelNotification = true,
            )
            incoming.removeExtra(SniperAlarmController.EXTRA_STOP_SNIPER)
        }
        if (!urlToOpen.isNullOrBlank()) {
            incoming.removeExtra(SniperAlarmController.EXTRA_SNIPER_OPEN_URL)
            incoming.removeExtra(SniperAlarmController.EXTRA_SNIPER_COUNTER_TITLE)
            pendingTurboLaunch.value = TurboCheckoutLaunch(url = urlToOpen, title = counterTitle)
        }
    }
}

@SuppressLint("BatteryLife")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RedCounterMonitorRoot(
    viewModel: MonitorViewModel = viewModel(),
    pendingTurboLaunch: MutableStateFlow<TurboCheckoutLaunch?>? = null,
    onClearPendingTurboLaunch: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(AppTab.DASHBOARD) }
    var autoEnablePickerForCustom by rememberSaveable { mutableStateOf(false) }
    var dashboardSniperCounter by remember { mutableStateOf<CounterProfile?>(null) }
    var pendingOverlayEnableAfterGrant by remember { mutableStateOf(false) }
    var activeTurboCheckout by remember { mutableStateOf<TurboCheckoutLaunch?>(null) }

    if (pendingTurboLaunch != null) {
        val incomingTurbo by pendingTurboLaunch.collectAsStateWithLifecycle()
        LaunchedEffect(incomingTurbo) {
            incomingTurbo?.let { req ->
                activeTurboCheckout = req
                onClearPendingTurboLaunch()
            }
        }
    }

    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    fun checkIgnoringBattery(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun checkUnrestrictedData(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return true
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        return cm.restrictBackgroundStatus != ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
    }

    var isIgnoringBatteryOptimizations by remember {
        mutableStateOf(checkIgnoringBattery())
    }
    var isBackgroundDataUnrestricted by remember {
        mutableStateOf(checkUnrestrictedData())
    }
    var hasOverlayPermission by remember {
        mutableStateOf(FloatingCounterOverlayService.canDrawOverlays(context))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                viewModel.checkOnAppOpen()
            }
            if (event == Lifecycle.Event.ON_RESUME) {
                isIgnoringBatteryOptimizations = checkIgnoringBattery()
                isBackgroundDataUnrestricted = checkUnrestrictedData()
                hasOverlayPermission = FloatingCounterOverlayService.canDrawOverlays(context)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    hasNotificationPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotificationPermission = granted
    }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        val granted = FloatingCounterOverlayService.canDrawOverlays(context)
        hasOverlayPermission = granted
        if (granted && pendingOverlayEnableAfterGrant) {
            pendingOverlayEnableAfterGrant = false
            viewModel.setFloatingOverlayEnabled(true)
        } else {
            pendingOverlayEnableAfterGrant = false
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val result = runCatching {
                val json = viewModel.exportLocalBackupJson()
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    } ?: error("تعذر فتح ملف التصدير")
                }
            }
            snackbarHostState.showSnackbar(
                if (result.isSuccess) "تم تصدير النسخة الاحتياطية المحلية بنجاح"
                else "تعذر تصدير النسخة الاحتياطية"
            )
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            val jsonText = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    }
                }
            }.getOrNull()
            if (jsonText != null) {
                viewModel.importLocalBackupJson(jsonText)
            } else {
                snackbarHostState.showSnackbar("تعذر قراءة الملف المختار")
            }
        }
    }

    fun requestOverlayPermission() {
        pendingOverlayEnableAfterGrant = true
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        )
        runCatching { overlayPermissionLauncher.launch(intent) }
            .onFailure {
                pendingOverlayEnableAfterGrant = false
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
                }
            }
    }

    fun openBatteryExemptionSettings() {
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}"),
        )
        val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        runCatching { context.startActivity(intent) }
            .onFailure { runCatching { context.startActivity(fallback) } }
    }

    fun openUnrestrictedDataSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            Intent(
                Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            )
        } else {
            Intent(Settings.ACTION_WIRELESS_SETTINGS)
        }
        val fallback = Intent(Settings.ACTION_WIRELESS_SETTINGS)
        runCatching { context.startActivity(intent) }
            .onFailure { runCatching { context.startActivity(fallback) } }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(state.prefs.isMonitoringEnabled) {
        viewModel.ensureServiceRunningIfEnabled()
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Active Sniper Alarm urgent dialog
    state.activeSniperAlarm?.let { alarm ->
        val deltaBadge = when {
            alarm.delta > 0 -> "+${alarm.delta}"
            alarm.delta < 0 -> "${alarm.delta}"
            else -> "ثابت"
        }
        AlertDialog(
            onDismissRequest = viewModel::dismissSniperAlarm,
            icon = {
                Icon(
                    imageVector = Icons.Filled.GpsFixed,
                    contentDescription = null,
                    tint = VodafoneCrimson,
                    modifier = Modifier.size(32.dp),
                )
            },
            title = {
                Text(
                    text = "قناص الأرقام • جرس الإنذار!",
                    fontWeight = FontWeight.Bold,
                    color = VodafoneCrimson,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = alarm.counterTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${alarm.newCount} ($deltaBadge)",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                    )
                    Text(
                        text = "السبب: ${alarm.reasonText}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val launch = TurboCheckoutLaunch(
                            url = alarm.targetUrl,
                            title = alarm.counterTitle,
                        )
                        viewModel.dismissSniperAlarm()
                        activeTurboCheckout = launch
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VodafoneCrimson),
                    modifier = Modifier.testTag("sniper_alarm_dialog_open_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("فتح واقتناص الآن")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissSniperAlarm,
                    modifier = Modifier.testTag("sniper_alarm_dialog_stop_button"),
                ) {
                    Text("إيقاف الجرس")
                }
            },
        )
    }

    // Dashboard Sniper Rule dialog
    dashboardSniperCounter?.let { targetCounter ->
        SniperRuleDialog(
            counter = targetCounter,
            onDismiss = { dashboardSniperCounter = null },
            onSaveRule = { rule -> viewModel.setSniperRule(targetCounter.key, rule) },
            onTestAlarm = viewModel::triggerTestSniperAlarm,
        )
    }

    BackHandler(enabled = currentTab != AppTab.DASHBOARD) {
        currentTab = AppTab.DASHBOARD
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                val topBarTitle = when (state.prefs.monitorPreset) {
                    MonitorPreset.VODAFONE_RED -> "عداد أرقام ريد"
                    MonitorPreset.VODAFONE_FLEX -> "عداد أرقام فليكس"
                    MonitorPreset.CUSTOM -> "عداد الأرقام"
                }
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = topBarTitle,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("top_bar_title"),
                        )
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes),
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes),
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentTab) {
                        AppTab.DASHBOARD -> DashboardScreen(
                            state = state,
                            hasNotificationPermission = hasNotificationPermission,
                            isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                            isBackgroundDataUnrestricted = isBackgroundDataUnrestricted,
                            hasOverlayPermission = hasOverlayPermission,
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                }
                            },
                            onRequestIgnoreBatteryOptimizations = ::openBatteryExemptionSettings,
                            onRequestUnrestrictedData = ::openUnrestrictedDataSettings,
                            onStartMonitoring = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !hasNotificationPermission
                                ) {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                }
                                viewModel.startMonitoring()
                            },
                            onStopMonitoring = viewModel::stopMonitoring,
                            onCheckNow = viewModel::checkNow,
                            onSelectCounter = viewModel::selectCounter,
                            onConfigureSniper = { counter -> dashboardSniperCounter = counter },
                            onToggleFloatingOverlay = { wantEnabled ->
                                if (wantEnabled && !hasOverlayPermission) {
                                    requestOverlayPermission()
                                } else {
                                    viewModel.setFloatingOverlayEnabled(wantEnabled)
                                }
                            },
                            onOpenTurboCheckout = {
                                activeTurboCheckout = TurboCheckoutLaunch(
                                    url = state.prefs.effectiveTargetUrl,
                                    title = state.prefs.activeCounterName,
                                )
                            },
                            onOpenSettingsTab = { currentTab = AppTab.SETTINGS },
                            onOpenLivePickerTab = { currentTab = AppTab.LIVE_PAGE },
                            onOpenHistoryTab = { currentTab = AppTab.HISTORY },
                        )

                        AppTab.LIVE_PAGE -> LiveWebViewScreen(
                            monitorPreset = state.prefs.monitorPreset,
                            targetUrl = state.prefs.effectiveTargetUrl,
                            customCssSelector = state.prefs.effectiveCssSelector,
                            autoEnablePickerOnLoad = autoEnablePickerForCustom,
                            onAutoPickerConsumed = { autoEnablePickerForCustom = false },
                            onLiveReadingDetected = viewModel::onLivePageReading,
                            onElementPicked = viewModel::onCustomElementPicked,
                            onResetToAuto = viewModel::resetToAutoDetection,
                        )

                        AppTab.HISTORY -> HistoryScreen(
                            allSnapshots = state.allHistory,
                            counters = state.counters,
                            activeCounterKey = state.prefs.activeCounterKey,
                            onClearHistory = viewModel::clearHistoryByCounterKey,
                        )

                        AppTab.SETTINGS -> SettingsScreen(
                            prefs = state.prefs,
                            counters = state.counters,
                            isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations,
                            isBackgroundDataUnrestricted = isBackgroundDataUnrestricted,
                            hasOverlayPermission = hasOverlayPermission,
                            formatInterval = viewModel::formatIntervalArabic,
                            onSelectInterval = viewModel::updateIntervalSeconds,
                            onNotifyIncreaseChange = viewModel::setNotifyOnIncrease,
                            onNotifyDecreaseChange = viewModel::setNotifyOnDecrease,
                            onPersistentNotificationChange = viewModel::setShowPersistentNotification,
                            onQuietHoursEnabledChange = viewModel::setQuietHoursEnabled,
                            onQuietStartMinutesChange = viewModel::setQuietStartMinutes,
                            onQuietEndMinutesChange = viewModel::setQuietEndMinutes,
                            onMorningSummaryEnabledChange = viewModel::setMorningSummaryEnabled,
                            onTestMorningSummary = viewModel::testMorningSummaryNotification,
                            onSoundChange = viewModel::setSoundEnabled,
                            onVibrationChange = viewModel::setVibrationEnabled,
                            onSelectAlertTone = viewModel::setAlertTone,
                            onThemeModeChange = viewModel::setThemeMode,
                            onRequestIgnoreBatteryOptimizations = ::openBatteryExemptionSettings,
                            onRequestUnrestrictedData = ::openUnrestrictedDataSettings,
                            onFloatingOverlayChange = viewModel::setFloatingOverlayEnabled,
                            onRequestOverlayPermission = ::requestOverlayPermission,
                            onTestAlert = viewModel::triggerTestAlert,
                            onParallelMonitoringChange = viewModel::setParallelMonitoringEnabled,
                            onCounterParallelChange = viewModel::setCounterParallelEnabled,
                            onSelectCounter = viewModel::selectCounter,
                            onUpdateSniperRule = viewModel::setSniperRule,
                            onTestSniperAlarm = viewModel::triggerTestSniperAlarm,
                            onAddCustomCounter = { name, url ->
                                viewModel.addCustomCounter(name, url)
                                autoEnablePickerForCustom = true
                                currentTab = AppTab.LIVE_PAGE
                            },
                            onUpdateCustomCounter = viewModel::updateCustomCounterDetails,
                            onDeleteCustomCounter = viewModel::deleteCustomCounter,
                            onOpenLivePickerForCounter = { key ->
                                viewModel.selectCounter(key)
                                autoEnablePickerForCustom = true
                                currentTab = AppTab.LIVE_PAGE
                            },
                            onClearCustomSelector = viewModel::resetToAutoDetection,
                            onSaveCheckoutProfile = viewModel::setCheckoutProfile,
                            onOpenTurboCheckout = {
                                activeTurboCheckout = TurboCheckoutLaunch(
                                    url = state.prefs.effectiveTargetUrl,
                                    title = state.prefs.activeCounterName,
                                )
                            },
                            onExportLocalBackup = {
                                exportBackupLauncher.launch("red_counter_backup.json")
                            },
                            onImportLocalBackup = {
                                importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                        )
                    }
                }
            }
        }

        // Full-screen Turbo Sniper Checkout browser overlay when launched
        activeTurboCheckout?.let { turbo ->
            TurboCheckoutScreen(
                counterTitle = turbo.title,
                targetUrl = turbo.url,
                checkoutProfile = state.prefs.checkoutProfile,
                onSaveProfile = viewModel::setCheckoutProfile,
                onClose = { activeTurboCheckout = null },
            )
        }
    }
}

