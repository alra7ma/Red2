package com.example.model

object MonitorTarget {
    const val RED_URL =
        "https://eshop.vodafone.com.eg/en/lines/red/numbers?channelId=REDPlanAR&c_id=DACS0335&c_medium=PPC&c_name=REDPlanAR&c_source=Search&c_term=REDPlanAR&c_type=Anonymous"

    const val RED_COUNTER_SELECTOR =
        "#red-panel > vf-lines-pool > div.lines-count-footer:nth-of-type(3) > div.lines-count-footer > span.lines-numbers"

    const val FLEX_URL =
        "https://eshop.vodafone.com.eg/en/lines/flex/numbers?channelId=REDPlanAR&c_id=DACS0335&c_medium=PPC&c_name=REDPlanAR&c_source=Search&c_term=REDPlanAR&c_type=Anonymous"

    const val DEFAULT_URL = RED_URL

    val AVAILABLE_INTERVALS_SECONDS = listOf(15, 30, 60, 180, 300, 900)
    const val INCREASE_ALERT_MIN_DELTA = 4 // strictly more than 3 (> 3)

    const val KEY_RED = "VODAFONE_RED"
    const val KEY_FLEX = "VODAFONE_FLEX"
    const val KEY_LEGACY_CUSTOM = "CUSTOM"
}

enum class MonitorPreset {
    VODAFONE_RED,
    VODAFONE_FLEX,
    CUSTOM,
}

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class ChangeDirection {
    BASELINE,
    INCREASED,
    DECREASED,
    UNCHANGED,
    ERROR,
}

data class CounterReading(
    val totalCount: Int,
    val rawCounterText: String,
    val extractionSource: String,
    val cssSelector: String,
    val pageUrl: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class CounterStats(
    val lastKnownCount: Int? = null,
    val previousCount: Int? = null,
    val lastDelta: Int = 0,
    val lastDirection: ChangeDirection = ChangeDirection.UNCHANGED,
    val lastRawText: String = "",
    val lastExtractionSource: String = "",
    val lastCheckTimestampMs: Long? = null,
    val lastErrorMessage: String? = null,
    val totalChecksCount: Int = 0,
    val increaseAlertsCount: Int = 0,
    val decreaseEventsCount: Int = 0,
    val minObservedCount: Int? = null,
    val maxObservedCount: Int? = null,
)

data class SniperRule(
    val enabled: Boolean = false,
    val targetCount: Int? = null,
    val minJumpDelta: Int? = null,
    val bypassSilent: Boolean = true,
) {
    val hasCondition: Boolean
        get() = (targetCount != null && targetCount > 0) || (minJumpDelta != null && minJumpDelta > 0)
}

data class ActiveSniperAlarm(
    val counterKey: String,
    val counterTitle: String,
    val previousCount: Int?,
    val newCount: Int,
    val delta: Int,
    val reasonText: String,
    val targetUrl: String,
    val triggeredAtMs: Long = System.currentTimeMillis(),
)

data class CounterProfile(
    val key: String,
    val preset: MonitorPreset,
    val title: String,
    val shortTitle: String,
    val url: String,
    val cssSelector: String,
    val isBuiltIn: Boolean,
    val includeInParallel: Boolean,
    val sniperRule: SniperRule = SniperRule(),
    val stats: CounterStats = CounterStats(),
)

data class QuietAlertEvent(
    val counterKey: String,
    val counterTitle: String,
    val previousCount: Int,
    val newCount: Int,
    val delta: Int,
    val direction: ChangeDirection,
    val timestampMs: Long,
)

data class CheckoutAutofillProfile(
    val fullName: String = "",
    val nationalId: String = "",
    val phoneNumber: String = "",
    val email: String = "",
    val notes: String = "",
) {
    val configuredFieldCount: Int
        get() = listOf(fullName, nationalId, phoneNumber, email, notes).count { it.isNotBlank() }

    val hasAnyField: Boolean
        get() = configuredFieldCount > 0
}

data class MonitorPreferences(
    val monitorPreset: MonitorPreset = MonitorPreset.VODAFONE_RED,
    val activeCounterKey: String = MonitorTarget.KEY_RED,
    val activeCounterName: String = "أرقام فودافون ريد",
    val targetUrl: String = MonitorTarget.RED_URL,
    val intervalSeconds: Int = 60,
    val customCssSelector: String = "",
    val parallelMonitoringEnabled: Boolean = false,
    val parallelRedEnabled: Boolean = true,
    val parallelFlexEnabled: Boolean = true,
    val notifyOnIncrease: Boolean = true,
    val notifyOnDecrease: Boolean = false,
    val quietHoursEnabled: Boolean = false,
    val quietStartMinutes: Int = 23 * 60,
    val quietEndMinutes: Int = 8 * 60,
    val morningSummaryEnabled: Boolean = true,
    val floatingOverlayEnabled: Boolean = false,
    val checkoutProfile: CheckoutAutofillProfile = CheckoutAutofillProfile(),
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val alertToneUri: String = "",
    val alertToneTitle: String = "النغمة الافتراضية",
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val showPersistentNotification: Boolean = true,
    val isMonitoringEnabled: Boolean = false,
    val lastKnownCount: Int? = null,
    val previousCount: Int? = null,
    val lastDelta: Int = 0,
    val lastDirection: ChangeDirection = ChangeDirection.UNCHANGED,
    val lastRawText: String = "",
    val lastExtractionSource: String = "",
    val lastCheckTimestampMs: Long? = null,
    val lastErrorMessage: String? = null,
    val totalChecksCount: Int = 0,
    val increaseAlertsCount: Int = 0,
    val decreaseEventsCount: Int = 0,
    val minObservedCount: Int? = null,
    val maxObservedCount: Int? = null,
) {
    val effectiveTargetUrl: String
        get() = when (monitorPreset) {
            MonitorPreset.VODAFONE_RED -> MonitorTarget.RED_URL
            MonitorPreset.VODAFONE_FLEX -> MonitorTarget.FLEX_URL
            MonitorPreset.CUSTOM -> targetUrl.ifBlank { MonitorTarget.RED_URL }
        }

    val effectiveCssSelector: String
        get() = when (monitorPreset) {
            MonitorPreset.VODAFONE_RED -> MonitorTarget.RED_COUNTER_SELECTOR
            MonitorPreset.VODAFONE_FLEX -> ""
            MonitorPreset.CUSTOM -> customCssSelector
        }
}

data class LiveMonitorRuntimeState(
    val isServiceRunning: Boolean = false,
    val isCheckingNow: Boolean = false,
    val nextCheckTimestampMs: Long? = null,
)

sealed class FetchCounterResult {
    data class Success(val reading: CounterReading) : FetchCounterResult()
    data class Failure(val reason: String, val rawSnippet: String = "") : FetchCounterResult()
}
