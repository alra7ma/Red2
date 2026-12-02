package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppThemeMode
import com.example.model.ChangeDirection
import com.example.model.CheckoutAutofillProfile
import com.example.model.CounterStats
import com.example.model.MonitorPreferences
import com.example.model.MonitorPreset
import com.example.model.MonitorTarget
import com.example.model.QuietAlertEvent
import com.example.model.SniperRule
import com.example.util.LocalBackupPayload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.monitorDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "red_monitor_prefs")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val MONITOR_PRESET = stringPreferencesKey("monitor_preset")
        val ACTIVE_COUNTER_KEY = stringPreferencesKey("active_counter_key")
        val TARGET_URL = stringPreferencesKey("target_url")
        val INTERVAL_SECONDS = intPreferencesKey("interval_seconds")
        val CUSTOM_CSS_SELECTOR = stringPreferencesKey("custom_css_selector")
        val PARALLEL_MONITORING = booleanPreferencesKey("parallel_monitoring")
        val PARALLEL_RED_ENABLED = booleanPreferencesKey("parallel_red_enabled")
        val PARALLEL_FLEX_ENABLED = booleanPreferencesKey("parallel_flex_enabled")
        val NOTIFY_ON_INCREASE = booleanPreferencesKey("notify_on_increase")
        val NOTIFY_ON_DECREASE = booleanPreferencesKey("notify_on_decrease")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_START_MINUTES = intPreferencesKey("quiet_start_minutes")
        val QUIET_END_MINUTES = intPreferencesKey("quiet_end_minutes")
        val MORNING_SUMMARY_ENABLED = booleanPreferencesKey("morning_summary_enabled")
        val QUIET_PENDING_EVENTS_JSON = stringPreferencesKey("quiet_pending_events_json")
        val LAST_MORNING_SUMMARY_DATE = stringPreferencesKey("last_morning_summary_date")
        val FLOATING_OVERLAY_ENABLED = booleanPreferencesKey("floating_overlay_enabled")
        val SNIPER_RULES_JSON = stringPreferencesKey("sniper_rules_json")
        val CHECKOUT_PROFILE_JSON = stringPreferencesKey("checkout_profile_json")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val ALERT_TONE_URI = stringPreferencesKey("alert_tone_uri")
        val ALERT_TONE_TITLE = stringPreferencesKey("alert_tone_title")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SHOW_PERSISTENT_NOTIFICATION = booleanPreferencesKey("show_persistent_notification")
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val LEGACY_CUSTOM_MIGRATED = booleanPreferencesKey("legacy_custom_migrated")

        // Legacy global stat keys (migrated lazily as fallback for VODAFONE_RED)
        val LAST_KNOWN_COUNT = intPreferencesKey("last_known_count")
        val PREVIOUS_COUNT = intPreferencesKey("previous_count")
        val LAST_DELTA = intPreferencesKey("last_delta")
        val LAST_DIRECTION = stringPreferencesKey("last_direction")
        val LAST_RAW_TEXT = stringPreferencesKey("last_raw_text")
        val LAST_SOURCE = stringPreferencesKey("last_source")
        val LAST_CHECK_MS = longPreferencesKey("last_check_ms")
        val LAST_ERROR = stringPreferencesKey("last_error")
        val TOTAL_CHECKS = intPreferencesKey("total_checks")
        val INCREASE_ALERTS = intPreferencesKey("increase_alerts")
        val DECREASE_EVENTS = intPreferencesKey("decrease_events")
        val MIN_OBSERVED = intPreferencesKey("min_observed")
        val MAX_OBSERVED = intPreferencesKey("max_observed")
    }

    private fun intStatKey(counterKey: String, name: String) =
        intPreferencesKey("${counterKey}_$name")

    private fun longStatKey(counterKey: String, name: String) =
        longPreferencesKey("${counterKey}_$name")

    private fun stringStatKey(counterKey: String, name: String) =
        stringPreferencesKey("${counterKey}_$name")

    val rawDataFlow: Flow<Preferences> = context.monitorDataStore.data

    val preferencesFlow: Flow<MonitorPreferences> =
        context.monitorDataStore.data.map { prefs ->
            toMonitorPreferences(prefs)
        }

    fun toMonitorPreferences(prefs: Preferences): MonitorPreferences {
        val activePreset = prefs[Keys.MONITOR_PRESET]?.let {
            runCatching { MonitorPreset.valueOf(it) }.getOrNull()
        } ?: MonitorPreset.VODAFONE_RED
        val activeKey = prefs[Keys.ACTIVE_COUNTER_KEY]?.takeIf { it.isNotBlank() }
            ?: activePreset.name
        val stats = readCounterStats(prefs, activeKey)
        val defaultName = when (activePreset) {
            MonitorPreset.VODAFONE_RED -> "أرقام فودافون ريد"
            MonitorPreset.VODAFONE_FLEX -> "أرقام فودافون فليكس"
            MonitorPreset.CUSTOM -> "عداد مخصص"
        }

        return MonitorPreferences(
            monitorPreset = activePreset,
            activeCounterKey = activeKey,
            activeCounterName = defaultName,
            targetUrl = prefs[Keys.TARGET_URL] ?: MonitorTarget.DEFAULT_URL,
            intervalSeconds = prefs[Keys.INTERVAL_SECONDS] ?: 60,
            customCssSelector = prefs[Keys.CUSTOM_CSS_SELECTOR] ?: "",
            parallelMonitoringEnabled = prefs[Keys.PARALLEL_MONITORING] ?: false,
            parallelRedEnabled = prefs[Keys.PARALLEL_RED_ENABLED] ?: true,
            parallelFlexEnabled = prefs[Keys.PARALLEL_FLEX_ENABLED] ?: true,
            notifyOnIncrease = prefs[Keys.NOTIFY_ON_INCREASE] ?: true,
            notifyOnDecrease = prefs[Keys.NOTIFY_ON_DECREASE] ?: false,
            quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: false,
            quietStartMinutes = prefs[Keys.QUIET_START_MINUTES] ?: (23 * 60),
            quietEndMinutes = prefs[Keys.QUIET_END_MINUTES] ?: (8 * 60),
            morningSummaryEnabled = prefs[Keys.MORNING_SUMMARY_ENABLED] ?: true,
            floatingOverlayEnabled = prefs[Keys.FLOATING_OVERLAY_ENABLED] ?: false,
            checkoutProfile = readCheckoutProfile(prefs),
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            alertToneUri = prefs[Keys.ALERT_TONE_URI] ?: "",
            alertToneTitle = prefs[Keys.ALERT_TONE_TITLE] ?: "النغمة الافتراضية",
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { AppThemeMode.valueOf(it) }.getOrNull()
            } ?: AppThemeMode.SYSTEM,
            showPersistentNotification = prefs[Keys.SHOW_PERSISTENT_NOTIFICATION] ?: true,
            isMonitoringEnabled = prefs[Keys.MONITORING_ENABLED] ?: false,
            lastKnownCount = stats.lastKnownCount,
            previousCount = stats.previousCount,
            lastDelta = stats.lastDelta,
            lastDirection = stats.lastDirection,
            lastRawText = stats.lastRawText,
            lastExtractionSource = stats.lastExtractionSource,
            lastCheckTimestampMs = stats.lastCheckTimestampMs,
            lastErrorMessage = stats.lastErrorMessage,
            totalChecksCount = stats.totalChecksCount,
            increaseAlertsCount = stats.increaseAlertsCount,
            decreaseEventsCount = stats.decreaseEventsCount,
            minObservedCount = stats.minObservedCount,
            maxObservedCount = stats.maxObservedCount,
        )
    }

    fun readCounterStats(prefs: Preferences, counterKey: String): CounterStats {
        val isRed = counterKey == MonitorTarget.KEY_RED
        return CounterStats(
            lastKnownCount = prefs[intStatKey(counterKey, "last_known_count")]
                ?: if (isRed) prefs[Keys.LAST_KNOWN_COUNT] else null,
            previousCount = prefs[intStatKey(counterKey, "previous_count")]
                ?: if (isRed) prefs[Keys.PREVIOUS_COUNT] else null,
            lastDelta = prefs[intStatKey(counterKey, "last_delta")]
                ?: if (isRed) (prefs[Keys.LAST_DELTA] ?: 0) else 0,
            lastDirection = (
                prefs[stringStatKey(counterKey, "last_direction")]
                    ?: if (isRed) prefs[Keys.LAST_DIRECTION] else null
                )?.let {
                    runCatching { ChangeDirection.valueOf(it) }.getOrNull()
                } ?: ChangeDirection.UNCHANGED,
            lastRawText = prefs[stringStatKey(counterKey, "last_raw_text")]
                ?: if (isRed) (prefs[Keys.LAST_RAW_TEXT] ?: "") else "",
            lastExtractionSource = prefs[stringStatKey(counterKey, "last_source")]
                ?: if (isRed) (prefs[Keys.LAST_SOURCE] ?: "") else "",
            lastCheckTimestampMs = prefs[longStatKey(counterKey, "last_check_ms")]
                ?: if (isRed) prefs[Keys.LAST_CHECK_MS] else null,
            lastErrorMessage = prefs[stringStatKey(counterKey, "last_error")]
                ?: if (isRed) prefs[Keys.LAST_ERROR] else null,
            totalChecksCount = prefs[intStatKey(counterKey, "total_checks")]
                ?: if (isRed) (prefs[Keys.TOTAL_CHECKS] ?: 0) else 0,
            increaseAlertsCount = prefs[intStatKey(counterKey, "increase_alerts")]
                ?: if (isRed) (prefs[Keys.INCREASE_ALERTS] ?: 0) else 0,
            decreaseEventsCount = prefs[intStatKey(counterKey, "decrease_events")]
                ?: if (isRed) (prefs[Keys.DECREASE_EVENTS] ?: 0) else 0,
            minObservedCount = prefs[intStatKey(counterKey, "min_observed")]
                ?: if (isRed) prefs[Keys.MIN_OBSERVED] else null,
            maxObservedCount = prefs[intStatKey(counterKey, "max_observed")]
                ?: if (isRed) prefs[Keys.MAX_OBSERVED] else null,
        )
    }

    fun isLegacyCustomMigrated(prefs: Preferences): Boolean =
        prefs[Keys.LEGACY_CUSTOM_MIGRATED] ?: false

    suspend fun markLegacyCustomMigrated() {
        context.monitorDataStore.edit { it[Keys.LEGACY_CUSTOM_MIGRATED] = true }
    }

    fun readLegacyCustomTarget(prefs: Preferences): Pair<String, String>? {
        val url = prefs[Keys.TARGET_URL]?.trim().orEmpty()
        val selector = prefs[Keys.CUSTOM_CSS_SELECTOR]?.trim().orEmpty()
        val hasCustomUrl = url.isNotBlank() &&
            url != MonitorTarget.RED_URL &&
            url != MonitorTarget.FLEX_URL
        return if (hasCustomUrl || selector.isNotBlank()) {
            url.ifBlank { MonitorTarget.RED_URL } to selector
        } else {
            null
        }
    }

    suspend fun setActiveCounter(
        preset: MonitorPreset,
        counterKey: String,
        targetUrl: String? = null,
        customSelector: String? = null,
    ) {
        context.monitorDataStore.edit { prefs ->
            prefs[Keys.MONITOR_PRESET] = preset.name
            prefs[Keys.ACTIVE_COUNTER_KEY] = counterKey
            if (targetUrl != null) {
                prefs[Keys.TARGET_URL] = targetUrl
            }
            if (customSelector != null) {
                prefs[Keys.CUSTOM_CSS_SELECTOR] = customSelector
            }
        }
    }

    suspend fun updateTargetUrl(url: String) {
        val clean = url.trim().ifEmpty { MonitorTarget.DEFAULT_URL }
        context.monitorDataStore.edit { it[Keys.TARGET_URL] = clean }
    }

    suspend fun updateIntervalSeconds(seconds: Int) {
        context.monitorDataStore.edit { it[Keys.INTERVAL_SECONDS] = seconds.coerceAtLeast(15) }
    }

    suspend fun updateCustomCssSelector(selector: String) {
        context.monitorDataStore.edit { it[Keys.CUSTOM_CSS_SELECTOR] = selector.trim() }
    }

    suspend fun configureCustomTarget(url: String, clearSelector: Boolean) {
        val clean = url.trim()
        context.monitorDataStore.edit { prefs ->
            prefs[Keys.MONITOR_PRESET] = MonitorPreset.CUSTOM.name
            prefs[Keys.ACTIVE_COUNTER_KEY] = MonitorPreset.CUSTOM.name
            if (clean.isNotEmpty()) {
                prefs[Keys.TARGET_URL] = clean
            }
            if (clearSelector) {
                prefs.remove(Keys.CUSTOM_CSS_SELECTOR)
                clearCounterStats(prefs, MonitorPreset.CUSTOM.name)
            }
        }
    }

    suspend fun setParallelMonitoringEnabled(enabled: Boolean) {
        context.monitorDataStore.edit { it[Keys.PARALLEL_MONITORING] = enabled }
    }

    suspend fun setBuiltInParallelEnabled(preset: MonitorPreset, enabled: Boolean) {
        context.monitorDataStore.edit { prefs ->
            when (preset) {
                MonitorPreset.VODAFONE_RED -> prefs[Keys.PARALLEL_RED_ENABLED] = enabled
                MonitorPreset.VODAFONE_FLEX -> prefs[Keys.PARALLEL_FLEX_ENABLED] = enabled
                MonitorPreset.CUSTOM -> Unit
            }
        }
    }

    suspend fun setNotifyOnIncrease(enabled: Boolean) {
        context.monitorDataStore.edit { it[Keys.NOTIFY_ON_INCREASE] = enabled }
    }

    suspend fun setNotifyOnDecrease(enabled: Boolean) {
        context.monitorDataStore.edit { it[Keys.NOTIFY_ON_DECREASE] = enabled }
    }

    suspend fun setQuietHoursEnabled(enabled: Boolean) {
        context.monitorDataStore.edit { it[Keys.QUIET_HOURS_ENABLED] = enabled }
    }

    suspend fun setQuietStartMinutes(minutes: Int) {
        context.monitorDataStore.edit {
            it[Keys.QUIET_START_MINUTES] = minutes.coerceIn(0, 23 * 60 + 59)
        }
    }

    suspend fun setQuietEndMinutes(minutes: Int) {
        context.monitorDataStore.edit {
            it[Keys.QUIET_END_MINUTES] = minutes.coerceIn(0, 23 * 60 + 59)
        }
    }

    suspend fun setMorningSummaryEnabled(enabled: Boolean) {
        context.monitorDataStore.edit { it[Keys.MORNING_SUMMARY_ENABLED] = enabled }
    }

    suspend fun appendQuietAlertEvent(event: QuietAlertEvent) {
        context.monitorDataStore.edit { prefs ->
            val current = parseQuietEvents(prefs[Keys.QUIET_PENDING_EVENTS_JSON].orEmpty())
                .takeLast(39)
                .toMutableList()
            current.add(event)
            prefs[Keys.QUIET_PENDING_EVENTS_JSON] = serializeQuietEvents(current)
        }
    }

    suspend fun consumeQuietAlertEvents(): List<QuietAlertEvent> {
        var result: List<QuietAlertEvent> = emptyList()
        context.monitorDataStore.edit { prefs ->
            result = parseQuietEvents(prefs[Keys.QUIET_PENDING_EVENTS_JSON].orEmpty())
            prefs.remove(Keys.QUIET_PENDING_EVENTS_JSON)
        }
        return result
    }

    fun getLastMorningSummaryDateKey(prefs: Preferences): String =
        prefs[Keys.LAST_MORNING_SUMMARY_DATE].orEmpty()

    suspend fun setLastMorningSummaryDateKey(dateKey: String) {
        context.monitorDataStore.edit { it[Keys.LAST_MORNING_SUMMARY_DATE] = dateKey }
    }

    suspend fun setFloatingOverlayEnabled(enabled: Boolean) {
        context.monitorDataStore.edit { it[Keys.FLOATING_OVERLAY_ENABLED] = enabled }
    }

    fun readCheckoutProfile(prefs: Preferences): CheckoutAutofillProfile {
        val raw = prefs[Keys.CHECKOUT_PROFILE_JSON].orEmpty()
        if (raw.isBlank()) return CheckoutAutofillProfile()
        return runCatching {
            val obj = JSONObject(raw)
            CheckoutAutofillProfile(
                fullName = obj.optString("fullName"),
                nationalId = obj.optString("nationalId"),
                phoneNumber = obj.optString("phoneNumber"),
                email = obj.optString("email"),
                notes = obj.optString("notes"),
            )
        }.getOrDefault(CheckoutAutofillProfile())
    }

    suspend fun setCheckoutProfile(profile: CheckoutAutofillProfile) {
        val json = JSONObject().apply {
            put("fullName", profile.fullName.trim())
            put("nationalId", profile.nationalId.trim())
            put("phoneNumber", profile.phoneNumber.trim())
            put("email", profile.email.trim())
            put("notes", profile.notes.trim())
        }.toString()
        context.monitorDataStore.edit { it[Keys.CHECKOUT_PROFILE_JSON] = json }
    }

    fun readSniperRules(prefs: Preferences): Map<String, SniperRule> {
        val raw = prefs[Keys.SNIPER_RULES_JSON].orEmpty()
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val r = obj.optJSONObject(key) ?: continue
                    val target = if (r.has("targetCount")) r.optInt("targetCount").takeIf { it > 0 } else null
                    val jump = if (r.has("minJumpDelta")) r.optInt("minJumpDelta").takeIf { it > 0 } else null
                    put(
                        key,
                        SniperRule(
                            enabled = r.optBoolean("enabled", false),
                            targetCount = target,
                            minJumpDelta = jump,
                            bypassSilent = r.optBoolean("bypassSilent", true),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    suspend fun setSniperRule(counterKey: String, rule: SniperRule) {
        context.monitorDataStore.edit { prefs ->
            val map = readSniperRules(prefs).toMutableMap()
            if (!rule.enabled && !rule.hasCondition) {
                map.remove(counterKey)
            } else {
                map[counterKey] = rule
            }
            prefs[Keys.SNIPER_RULES_JSON] = serializeSniperRules(map)
        }
    }

    suspend fun removeSniperRule(counterKey: String) {
        context.monitorDataStore.edit { prefs ->
            val map = readSniperRules(prefs).toMutableMap()
            if (map.remove(counterKey) != null) {
                prefs[Keys.SNIPER_RULES_JSON] = serializeSniperRules(map)
            }
        }
    }

    suspend fun applyRestoredSettings(payload: LocalBackupPayload) {
        context.monitorDataStore.edit { prefs ->
            prefs[Keys.INTERVAL_SECONDS] = payload.intervalSeconds.coerceAtLeast(15)
            prefs[Keys.PARALLEL_MONITORING] = payload.parallelMonitoringEnabled
            prefs[Keys.PARALLEL_RED_ENABLED] = payload.parallelRedEnabled
            prefs[Keys.PARALLEL_FLEX_ENABLED] = payload.parallelFlexEnabled
            prefs[Keys.NOTIFY_ON_INCREASE] = payload.notifyOnIncrease
            prefs[Keys.NOTIFY_ON_DECREASE] = payload.notifyOnDecrease
            prefs[Keys.QUIET_HOURS_ENABLED] = payload.quietHoursEnabled
            prefs[Keys.QUIET_START_MINUTES] = payload.quietStartMinutes.coerceIn(0, 23 * 60 + 59)
            prefs[Keys.QUIET_END_MINUTES] = payload.quietEndMinutes.coerceIn(0, 23 * 60 + 59)
            prefs[Keys.MORNING_SUMMARY_ENABLED] = payload.morningSummaryEnabled
            prefs[Keys.SOUND_ENABLED] = payload.soundEnabled
            prefs[Keys.VIBRATION_ENABLED] = payload.vibrationEnabled
            prefs[Keys.SHOW_PERSISTENT_NOTIFICATION] = payload.showPersistentNotification
            prefs[Keys.THEME_MODE] = payload.themeMode.name

            val mergedRules = readSniperRules(prefs).toMutableMap()
            mergedRules.putAll(payload.sniperRules)
            prefs[Keys.SNIPER_RULES_JSON] = serializeSniperRules(mergedRules)
        }
    }

    private fun serializeSniperRules(rules: Map<String, SniperRule>): String {
        val obj = JSONObject()
        rules.forEach { (key, rule) ->
            obj.put(
                key,
                JSONObject().apply {
                    put("enabled", rule.enabled)
                    if (rule.targetCount != null) put("targetCount", rule.targetCount)
                    if (rule.minJumpDelta != null) put("minJumpDelta", rule.minJumpDelta)
                    put("bypassSilent", rule.bypassSilent)
                },
            )
        }
        return obj.toString()
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.monitorDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.monitorDataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setAlertTone(uri: String, title: String) {
        context.monitorDataStore.edit { prefs ->
            prefs[Keys.ALERT_TONE_URI] = uri.trim()
            prefs[Keys.ALERT_TONE_TITLE] = title.trim().ifEmpty { "النغمة الافتراضية" }
        }
    }

    suspend fun setMonitorPreset(preset: MonitorPreset) {
        context.monitorDataStore.edit { prefs ->
            prefs[Keys.MONITOR_PRESET] = preset.name
            prefs[Keys.ACTIVE_COUNTER_KEY] = preset.name
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.monitorDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setShowPersistentNotification(enabled: Boolean) {
        context.monitorDataStore.edit { it[Keys.SHOW_PERSISTENT_NOTIFICATION] = enabled }
    }

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        context.monitorDataStore.edit { it[Keys.MONITORING_ENABLED] = enabled }
    }

    suspend fun recordCheckSuccess(
        counterKey: String,
        newCount: Int,
        previousCount: Int?,
        delta: Int,
        direction: ChangeDirection,
        rawText: String,
        source: String,
        timestampMs: Long,
    ) {
        context.monitorDataStore.edit { prefs ->
            val isRed = counterKey == MonitorTarget.KEY_RED
            val totalKey = intStatKey(counterKey, "total_checks")
            val incKey = intStatKey(counterKey, "increase_alerts")
            val decKey = intStatKey(counterKey, "decrease_events")
            val minKey = intStatKey(counterKey, "min_observed")
            val maxKey = intStatKey(counterKey, "max_observed")

            val prevTotal = prefs[totalKey] ?: if (isRed) (prefs[Keys.TOTAL_CHECKS] ?: 0) else 0
            val prevInc = prefs[incKey] ?: if (isRed) (prefs[Keys.INCREASE_ALERTS] ?: 0) else 0
            val prevDec = prefs[decKey] ?: if (isRed) (prefs[Keys.DECREASE_EVENTS] ?: 0) else 0
            val prevMin = prefs[minKey] ?: if (isRed) prefs[Keys.MIN_OBSERVED] else null
            val prevMax = prefs[maxKey] ?: if (isRed) prefs[Keys.MAX_OBSERVED] else null

            prefs[intStatKey(counterKey, "last_known_count")] = newCount
            if (previousCount != null) {
                prefs[intStatKey(counterKey, "previous_count")] = previousCount
            }
            prefs[intStatKey(counterKey, "last_delta")] = delta
            prefs[stringStatKey(counterKey, "last_direction")] = direction.name
            prefs[stringStatKey(counterKey, "last_raw_text")] = rawText
            prefs[stringStatKey(counterKey, "last_source")] = source
            prefs[longStatKey(counterKey, "last_check_ms")] = timestampMs
            prefs.remove(stringStatKey(counterKey, "last_error"))
            prefs[totalKey] = prevTotal + 1
            if (direction == ChangeDirection.INCREASED) {
                prefs[incKey] = prevInc + 1
            } else if (direction == ChangeDirection.DECREASED) {
                prefs[decKey] = prevDec + 1
            }
            if (prevMin == null || newCount < prevMin) {
                prefs[minKey] = newCount
            }
            if (prevMax == null || newCount > prevMax) {
                prefs[maxKey] = newCount
            }
        }
    }

    suspend fun recordCheckFailure(
        counterKey: String,
        errorMessage: String,
        timestampMs: Long,
    ) {
        context.monitorDataStore.edit { prefs ->
            val isRed = counterKey == MonitorTarget.KEY_RED
            val totalKey = intStatKey(counterKey, "total_checks")
            val prevTotal = prefs[totalKey] ?: if (isRed) (prefs[Keys.TOTAL_CHECKS] ?: 0) else 0
            prefs[longStatKey(counterKey, "last_check_ms")] = timestampMs
            prefs[stringStatKey(counterKey, "last_error")] = errorMessage
            prefs[totalKey] = prevTotal + 1
        }
    }

    suspend fun resetStats(preset: MonitorPreset) = resetStats(preset.name)

    suspend fun resetStats(counterKey: String) {
        context.monitorDataStore.edit { prefs ->
            clearCounterStats(prefs, counterKey)
        }
    }

    private fun clearCounterStats(prefs: MutablePreferences, counterKey: String) {
        prefs.remove(intStatKey(counterKey, "last_known_count"))
        prefs.remove(intStatKey(counterKey, "previous_count"))
        prefs.remove(intStatKey(counterKey, "last_delta"))
        prefs.remove(stringStatKey(counterKey, "last_direction"))
        prefs.remove(stringStatKey(counterKey, "last_raw_text"))
        prefs.remove(stringStatKey(counterKey, "last_source"))
        prefs.remove(longStatKey(counterKey, "last_check_ms"))
        prefs.remove(stringStatKey(counterKey, "last_error"))
        prefs[intStatKey(counterKey, "total_checks")] = 0
        prefs[intStatKey(counterKey, "increase_alerts")] = 0
        prefs[intStatKey(counterKey, "decrease_events")] = 0
        prefs.remove(intStatKey(counterKey, "min_observed"))
        prefs.remove(intStatKey(counterKey, "max_observed"))

        if (counterKey == MonitorTarget.KEY_RED) {
            prefs.remove(Keys.LAST_KNOWN_COUNT)
            prefs.remove(Keys.PREVIOUS_COUNT)
            prefs.remove(Keys.LAST_DELTA)
            prefs.remove(Keys.LAST_DIRECTION)
            prefs.remove(Keys.LAST_RAW_TEXT)
            prefs.remove(Keys.LAST_SOURCE)
            prefs.remove(Keys.LAST_CHECK_MS)
            prefs.remove(Keys.LAST_ERROR)
            prefs.remove(Keys.TOTAL_CHECKS)
            prefs.remove(Keys.INCREASE_ALERTS)
            prefs.remove(Keys.DECREASE_EVENTS)
            prefs.remove(Keys.MIN_OBSERVED)
            prefs.remove(Keys.MAX_OBSERVED)
        }
    }

    private fun serializeQuietEvents(events: List<QuietAlertEvent>): String {
        val arr = JSONArray()
        events.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("counterKey", e.counterKey)
                    put("counterTitle", e.counterTitle)
                    put("previousCount", e.previousCount)
                    put("newCount", e.newCount)
                    put("delta", e.delta)
                    put("direction", e.direction.name)
                    put("timestampMs", e.timestampMs)
                }
            )
        }
        return arr.toString()
    }

    private fun parseQuietEvents(jsonStr: String): List<QuietAlertEvent> {
        if (jsonStr.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(jsonStr)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        QuietAlertEvent(
                            counterKey = o.optString("counterKey"),
                            counterTitle = o.optString("counterTitle"),
                            previousCount = o.optInt("previousCount"),
                            newCount = o.optInt("newCount"),
                            delta = o.optInt("delta"),
                            direction = runCatching {
                                ChangeDirection.valueOf(o.optString("direction"))
                            }.getOrDefault(ChangeDirection.INCREASED),
                            timestampMs = o.optLong("timestampMs"),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
