package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.RedCounterApp
import com.example.data.CheckOutcome
import com.example.data.MonitorRepository
import com.example.data.local.MonitorSnapshotEntity
import com.example.data.parser.CounterTextParser
import com.example.model.ActiveSniperAlarm
import com.example.model.AppThemeMode
import com.example.model.ChangeDirection
import com.example.model.CheckoutAutofillProfile
import com.example.model.CounterProfile
import com.example.model.LiveMonitorRuntimeState
import com.example.model.MonitorPreferences
import com.example.model.MonitorPreset
import com.example.model.MonitorTarget
import com.example.model.SniperRule
import com.example.service.FloatingCounterOverlayService
import com.example.service.RedMonitorService
import com.example.util.QuietHoursHelper
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MonitorUiState(
    val prefs: MonitorPreferences = MonitorPreferences(),
    val runtime: LiveMonitorRuntimeState = LiveMonitorRuntimeState(),
    val counters: List<CounterProfile> = emptyList(),
    val history: List<MonitorSnapshotEntity> = emptyList(),
    val allHistory: List<MonitorSnapshotEntity> = emptyList(),
    val chartPoints: List<MonitorSnapshotEntity> = emptyList(),
    val activeSniperAlarm: ActiveSniperAlarm? = null,
)

class MonitorViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as RedCounterApp
    private val repository: MonitorRepository = app.container.repository

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    @Volatile
    private var lastOpenCheckTriggerMs: Long = 0L

    private val baseFlow = combine(
        repository.preferencesFlow,
        repository.runtimeState,
        repository.countersFlow,
        repository.activeSniperAlarm,
    ) { prefs, runtime, counters, sniperAlarm ->
        Quad(prefs, runtime, counters, sniperAlarm)
    }

    private data class Quad<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
    )

    val uiState: StateFlow<MonitorUiState> = combine(
        baseFlow,
        repository.snapshotsFlow,
        repository.allSnapshotsFlow,
        repository.chartSeriesFlow,
    ) { base, history, allHistory, chart ->
        MonitorUiState(
            prefs = base.first,
            runtime = base.second,
            counters = base.third,
            history = history,
            allHistory = allHistory,
            chartPoints = chart,
            activeSniperAlarm = base.fourth,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MonitorUiState(),
    )

    fun startMonitoring() {
        val showNotif = uiState.value.prefs.showPersistentNotification
        RedMonitorService.start(app, showNotif)
        _messages.tryEmit("تم تفعيل المراقبة المستمرة في الخلفية")
    }

    fun stopMonitoring() {
        RedMonitorService.cancelWatchdog(app)
        RedMonitorService.stop(app)
        viewModelScope.launch {
            repository.setMonitoringEnabled(false)
            app.container.notificationHelper.cancelServiceStatusNotification()
        }
        _messages.tryEmit("تم إيقاف المراقبة")
    }

    fun ensureServiceRunningIfEnabled() {
        val state = uiState.value
        if (state.prefs.isMonitoringEnabled && !state.runtime.isServiceRunning) {
            RedMonitorService.start(app, state.prefs.showPersistentNotification)
        }
    }

    fun checkNow() {
        val state = uiState.value
        if (state.runtime.isServiceRunning) {
            RedMonitorService.triggerImmediateCheck(app, state.prefs.showPersistentNotification)
            _messages.tryEmit(
                if (state.prefs.parallelMonitoringEnabled) "جاري فحص العدادات المفعّلة الآن…"
                else "جاري فحص العداد الآن…"
            )
        } else {
            viewModelScope.launch {
                val outcome = repository.performCounterCheck()
                emitOutcomeMessage(outcome)
            }
        }
    }

    fun checkOnAppOpen() {
        val now = System.currentTimeMillis()
        if (now - lastOpenCheckTriggerMs < 10_000L) return
        lastOpenCheckTriggerMs = now
        viewModelScope.launch {
            val runtime = repository.runtimeState.value
            if (runtime.isCheckingNow) return@launch
            val prefs = repository.preferencesFlow.first()
            val lastCheck = prefs.lastCheckTimestampMs
            if (lastCheck != null && System.currentTimeMillis() - lastCheck < 5_000L) return@launch

            if (runtime.isServiceRunning) {
                RedMonitorService.triggerImmediateCheck(app, prefs.showPersistentNotification)
            } else {
                repository.performCounterCheck(forceSingleActiveOnly = true)
            }
        }
    }

    private fun emitOutcomeMessage(outcome: CheckOutcome) {
        val label = outcome.counterTitle.ifBlank { "العداد" }
        val msg = when (outcome.direction) {
            ChangeDirection.BASELINE ->
                "تم تسجيل أول قراءة مرجعية لـ $label: ${outcome.currentCount}"
            ChangeDirection.INCREASED ->
                if (outcome.delta >= MonitorTarget.INCREASE_ALERT_MIN_DELTA) {
                    "تنبيه! ارتفع $label من ${outcome.previousCount} إلى ${outcome.currentCount} (+${outcome.delta})"
                } else {
                    "زاد $label بمقدار +${outcome.delta} (أقل من 4، بدون إشعار)"
                }
            ChangeDirection.DECREASED ->
                "تناقص $label من ${outcome.previousCount} إلى ${outcome.currentCount} (${outcome.delta})"
            ChangeDirection.UNCHANGED ->
                "تم الفحص: $label ثابت عند ${outcome.currentCount}"
            ChangeDirection.ERROR ->
                outcome.errorMessage ?: "تعذر قراءة $label من الصفحة"
        }
        _messages.tryEmit(msg)
    }

    fun onLivePageReading(totalCount: Int, rawText: String, source: String) {
        viewModelScope.launch {
            repository.recordLivePageReading(totalCount, rawText, source)
        }
    }

    fun onCustomElementPicked(cssSelector: String, elementText: String) {
        viewModelScope.launch {
            val parsed = CounterTextParser.parseTotalCount(
                rawText = elementText,
                allowStandaloneInteger = true,
            )
            if (parsed != null) {
                repository.updateCustomCssSelector(cssSelector)
                repository.recordLivePageReading(
                    totalCount = parsed,
                    rawText = elementText,
                    source = "CUSTOM_SELECTOR",
                )
                _messages.tryEmit("تم قفل العداد يدوياً ($parsed) من النص: \"$elementText\"")
            } else {
                _messages.tryEmit("العنصر المختار لا يحتوي على رقم واضح للعداد: \"$elementText\"")
            }
        }
    }

    fun resetToAutoDetection() {
        viewModelScope.launch {
            repository.updateCustomCssSelector("")
            _messages.tryEmit("تمت العودة إلى الاكتشاف التلقائي للعداد")
        }
    }

    fun selectCounter(counterKey: String) {
        viewModelScope.launch {
            repository.selectCounter(counterKey)
            val chosen = repository.getCountersSnapshot().firstOrNull { it.key == counterKey }
            if (chosen != null) {
                _messages.tryEmit("تم التبديل إلى: ${chosen.title}")
            }
        }
    }

    fun setMonitorPreset(preset: MonitorPreset) {
        viewModelScope.launch {
            repository.setMonitorPreset(preset)
            val msg = when (preset) {
                MonitorPreset.VODAFONE_RED -> "تم اختيار: مراقبة أرقام فودافون ريد"
                MonitorPreset.VODAFONE_FLEX -> "تم اختيار: مراقبة أرقام فودافون فليكس"
                MonitorPreset.CUSTOM -> "تم اختيار: مراقبة عداد آخر"
            }
            _messages.tryEmit(msg)
        }
    }

    fun addCustomCounter(name: String, url: String) {
        viewModelScope.launch {
            repository.addCustomCounter(name = name, url = url, selectAsActive = true)
            _messages.tryEmit("تم حفظ «$name». المس العداد داخل الصفحة لتحديده")
        }
    }

    fun updateCustomCounterDetails(counterKey: String, name: String, url: String) {
        viewModelScope.launch {
            repository.updateCustomCounterDetails(counterKey, name, url)
            _messages.tryEmit("تم تحديث بيانات «$name»")
        }
    }

    fun deleteCustomCounter(counterKey: String) {
        viewModelScope.launch {
            repository.deleteCustomCounter(counterKey)
            _messages.tryEmit("تم حذف العداد المخصص")
        }
    }

    fun setParallelMonitoringEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setParallelMonitoringEnabled(enabled)
            _messages.tryEmit(
                if (enabled) "تم تفعيل مراقبة عدة عدادات بالتوازي"
                else "تم التبديل إلى مراقبة العداد النشط فقط"
            )
        }
    }

    fun setCounterParallelEnabled(counterKey: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setCounterParallelEnabled(counterKey, enabled)
        }
    }

    fun setSniperRule(counterKey: String, rule: SniperRule) {
        viewModelScope.launch {
            repository.setSniperRule(counterKey, rule)
            _messages.tryEmit(
                if (rule.enabled && rule.hasCondition) "تم حفظ وتفعيل وضع القناص للعداد"
                else "تم تحديث إعدادات القناص"
            )
        }
    }

    fun dismissSniperAlarm() {
        repository.dismissSniperAlarm()
    }

    fun triggerTestSniperAlarm() {
        viewModelScope.launch {
            repository.triggerTestSniperAlarm()
        }
    }

    fun setFloatingOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch {
            if (enabled && !FloatingCounterOverlayService.canDrawOverlays(app)) {
                _messages.tryEmit("يرجى منح إذن الظهور فوق التطبيقات أولاً")
                return@launch
            }
            repository.setFloatingOverlayEnabled(enabled)
            if (enabled) {
                FloatingCounterOverlayService.startIfPermitted(app)
                _messages.tryEmit("تم تفعيل العداد العائم فوق التطبيقات")
            } else {
                FloatingCounterOverlayService.stop(app)
                _messages.tryEmit("تم إيقاف العداد العائم")
            }
        }
    }

    fun setCheckoutProfile(profile: CheckoutAutofillProfile) {
        viewModelScope.launch {
            repository.setCheckoutProfile(profile)
            _messages.tryEmit(
                if (profile.hasAnyField) "تم حفظ بيانات الملء التلقائي محلياً"
                else "تم مسح بيانات الملء التلقائي"
            )
        }
    }

    suspend fun exportLocalBackupJson(): String = repository.exportLocalBackupJson()

    fun importLocalBackupJson(jsonText: String) {
        viewModelScope.launch {
            val ok = repository.importLocalBackupJson(jsonText)
            _messages.tryEmit(
                if (ok) "تم استيراد النسخة الاحتياطية بنجاح"
                else "تعذر قراءة ملف النسخة الاحتياطية أو أنه غير صالح"
            )
        }
    }

    fun configureCustomCounterSetup(url: String) {
        viewModelScope.launch {
            repository.configureCustomTarget(url = url, clearSelector = true)
            _messages.tryEmit("تم حفظ رابط الصفحة. المس العداد داخل الصفحة لتحديده")
        }
    }

    fun updateIntervalSeconds(seconds: Int) {
        viewModelScope.launch {
            repository.updateIntervalSeconds(seconds)
            _messages.tryEmit("تم ضبط الفحص كل ${formatIntervalArabic(seconds)}")
        }
    }

    fun updateTargetUrl(url: String) {
        viewModelScope.launch {
            val trimmed = url.trim()
            if (!trimmed.startsWith("https://")) {
                _messages.tryEmit("يجب أن يبدأ الرابط بـ https://")
                return@launch
            }
            repository.updateTargetUrl(trimmed)
            _messages.tryEmit("تم حفظ رابط المتابعة")
        }
    }

    fun restoreDefaultUrl() {
        viewModelScope.launch {
            repository.updateTargetUrl(MonitorTarget.DEFAULT_URL)
            _messages.tryEmit("تمت استعادة الرابط الافتراضي")
        }
    }

    fun setNotifyOnIncrease(enabled: Boolean) {
        viewModelScope.launch { repository.setNotifyOnIncrease(enabled) }
    }

    fun setNotifyOnDecrease(enabled: Boolean) {
        viewModelScope.launch { repository.setNotifyOnDecrease(enabled) }
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setQuietHoursEnabled(enabled)
            val prefs = repository.preferencesFlow.first()
            QuietHoursHelper.syncMorningAlarm(
                context = app,
                enabled = enabled && prefs.morningSummaryEnabled,
                targetMinutes = prefs.quietEndMinutes,
            )
            _messages.tryEmit(
                if (enabled) "تم تفعيل كتم التنبيهات في وقت النوم مع ملخص الصباح"
                else "تم إيقاف كتم وقت النوم"
            )
        }
    }

    fun setQuietStartMinutes(minutes: Int) {
        viewModelScope.launch { repository.setQuietStartMinutes(minutes) }
    }

    fun setQuietEndMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.setQuietEndMinutes(minutes)
            val prefs = repository.preferencesFlow.first()
            QuietHoursHelper.syncMorningAlarm(
                context = app,
                enabled = prefs.quietHoursEnabled && prefs.morningSummaryEnabled,
                targetMinutes = minutes,
            )
        }
    }

    fun setMorningSummaryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setMorningSummaryEnabled(enabled)
            val prefs = repository.preferencesFlow.first()
            QuietHoursHelper.syncMorningAlarm(
                context = app,
                enabled = prefs.quietHoursEnabled && enabled,
                targetMinutes = prefs.quietEndMinutes,
            )
        }
    }

    fun testMorningSummaryNotification() {
        viewModelScope.launch {
            repository.dispatchMorningSummaryIfDue(force = true)
            _messages.tryEmit("تم إرسال إشعار ملخص الصباح التجريبي")
        }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setSoundEnabled(enabled) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setVibrationEnabled(enabled) }
    }

    fun setAlertTone(uri: String, title: String) {
        viewModelScope.launch {
            repository.setAlertTone(uri, title)
            _messages.tryEmit("تم تحديد نغمة الإشعارات: $title")
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setShowPersistentNotification(enabled: Boolean) {
        viewModelScope.launch {
            repository.setShowPersistentNotification(enabled)
            if (!enabled) {
                app.container.notificationHelper.cancelServiceStatusNotification()
            }
            val state = uiState.value
            if (state.prefs.isMonitoringEnabled || state.runtime.isServiceRunning) {
                RedMonitorService.syncNotificationMode(app, enabled)
            }
            _messages.tryEmit(
                if (enabled) "تم تفعيل الإشعار الدائم أثناء المراقبة"
                else "تم إيقاف الإشعار الدائم مع استمرار المراقبة"
            )
        }
    }

    fun triggerTestAlert() {
        viewModelScope.launch {
            repository.triggerTestIncreaseAlert()
            _messages.tryEmit("تم إرسال إشعار تجريبي للزيادة الفورية (+5)")
        }
    }

    fun clearHistory(preset: MonitorPreset) {
        clearHistoryByCounterKey(preset.name)
    }

    fun clearHistoryByCounterKey(counterKey: String, counterLabel: String? = null) {
        viewModelScope.launch {
            repository.clearHistoryByCounterKey(counterKey)
            val label = counterLabel ?: when (counterKey) {
                MonitorTarget.KEY_RED -> "فودافون ريد"
                MonitorTarget.KEY_FLEX -> "فودافون فليكس"
                else -> "العداد المخصص"
            }
            _messages.tryEmit("تم مسح سجل $label")
        }
    }

    fun formatIntervalArabic(seconds: Int): String = when {
        seconds < 60 -> "$seconds ثانية"
        seconds == 60 -> "دقيقة واحدة"
        seconds % 60 == 0 -> "${seconds / 60} دقائق"
        else -> "$seconds ثانية"
    }
}
