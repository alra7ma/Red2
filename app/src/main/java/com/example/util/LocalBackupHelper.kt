package com.example.util

import com.example.model.AppThemeMode
import com.example.model.MonitorPreferences
import com.example.model.MonitorTarget
import com.example.model.SniperRule
import org.json.JSONArray
import org.json.JSONObject

data class BackupCustomCounter(
    val counterKey: String,
    val name: String,
    val url: String,
    val cssSelector: String,
    val includeInParallel: Boolean,
)

data class LocalBackupPayload(
    val activeCounterKey: String,
    val intervalSeconds: Int,
    val parallelMonitoringEnabled: Boolean,
    val parallelRedEnabled: Boolean,
    val parallelFlexEnabled: Boolean,
    val notifyOnIncrease: Boolean,
    val notifyOnDecrease: Boolean,
    val quietHoursEnabled: Boolean,
    val quietStartMinutes: Int,
    val quietEndMinutes: Int,
    val morningSummaryEnabled: Boolean,
    val soundEnabled: Boolean,
    val vibrationEnabled: Boolean,
    val showPersistentNotification: Boolean,
    val themeMode: AppThemeMode,
    val customCounters: List<BackupCustomCounter>,
    val sniperRules: Map<String, SniperRule>,
)

object LocalBackupHelper {

    private const val BACKUP_VERSION = 1

    fun serialize(
        prefs: MonitorPreferences,
        customCounters: List<BackupCustomCounter>,
        sniperRules: Map<String, SniperRule>,
    ): String {
        val root = JSONObject().apply {
            put("version", BACKUP_VERSION)
            put("exportedAtMs", System.currentTimeMillis())
            put("activeCounterKey", prefs.activeCounterKey)
            put("intervalSeconds", prefs.intervalSeconds)
            put("parallelMonitoringEnabled", prefs.parallelMonitoringEnabled)
            put("parallelRedEnabled", prefs.parallelRedEnabled)
            put("parallelFlexEnabled", prefs.parallelFlexEnabled)
            put("notifyOnIncrease", prefs.notifyOnIncrease)
            put("notifyOnDecrease", prefs.notifyOnDecrease)
            put("quietHoursEnabled", prefs.quietHoursEnabled)
            put("quietStartMinutes", prefs.quietStartMinutes)
            put("quietEndMinutes", prefs.quietEndMinutes)
            put("morningSummaryEnabled", prefs.morningSummaryEnabled)
            put("soundEnabled", prefs.soundEnabled)
            put("vibrationEnabled", prefs.vibrationEnabled)
            put("showPersistentNotification", prefs.showPersistentNotification)
            put("themeMode", prefs.themeMode.name)

            val countersArray = JSONArray()
            customCounters.forEach { c ->
                countersArray.put(
                    JSONObject().apply {
                        put("counterKey", c.counterKey)
                        put("name", c.name)
                        put("url", c.url)
                        put("cssSelector", c.cssSelector)
                        put("includeInParallel", c.includeInParallel)
                    }
                )
            }
            put("customCounters", countersArray)

            val sniperObj = JSONObject()
            sniperRules.forEach { (key, rule) ->
                sniperObj.put(
                    key,
                    JSONObject().apply {
                        put("enabled", rule.enabled)
                        if (rule.targetCount != null) put("targetCount", rule.targetCount)
                        if (rule.minJumpDelta != null) put("minJumpDelta", rule.minJumpDelta)
                        put("bypassSilent", rule.bypassSilent)
                    },
                )
            }
            put("sniperRules", sniperObj)
        }
        return root.toString(2)
    }

    fun parse(jsonText: String): LocalBackupPayload? {
        if (jsonText.isBlank()) return null
        return runCatching {
            val root = JSONObject(jsonText)
            val countersArr = root.optJSONArray("customCounters") ?: JSONArray()
            val customCounters = buildList {
                for (i in 0 until countersArr.length()) {
                    val o = countersArr.optJSONObject(i) ?: continue
                    val key = o.optString("counterKey").trim()
                    val url = o.optString("url").trim()
                    if (key.isEmpty() || !url.startsWith("https://")) continue
                    add(
                        BackupCustomCounter(
                            counterKey = key,
                            name = o.optString("name").ifBlank { "عداد مخصص" },
                            url = url,
                            cssSelector = o.optString("cssSelector"),
                            includeInParallel = o.optBoolean("includeInParallel", true),
                        )
                    )
                }
            }

            val sniperMap = mutableMapOf<String, SniperRule>()
            val sniperObj = root.optJSONObject("sniperRules")
            if (sniperObj != null) {
                val keys = sniperObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val r = sniperObj.optJSONObject(key) ?: continue
                    val target = if (r.has("targetCount")) r.optInt("targetCount").takeIf { it > 0 } else null
                    val jump = if (r.has("minJumpDelta")) r.optInt("minJumpDelta").takeIf { it > 0 } else null
                    sniperMap[key] = SniperRule(
                        enabled = r.optBoolean("enabled", false),
                        targetCount = target,
                        minJumpDelta = jump,
                        bypassSilent = r.optBoolean("bypassSilent", true),
                    )
                }
            }

            val theme = runCatching {
                AppThemeMode.valueOf(root.optString("themeMode", AppThemeMode.SYSTEM.name))
            }.getOrDefault(AppThemeMode.SYSTEM)

            LocalBackupPayload(
                activeCounterKey = root.optString("activeCounterKey", MonitorTarget.KEY_RED)
                    .ifBlank { MonitorTarget.KEY_RED },
                intervalSeconds = root.optInt("intervalSeconds", 60).coerceAtLeast(15),
                parallelMonitoringEnabled = root.optBoolean("parallelMonitoringEnabled", false),
                parallelRedEnabled = root.optBoolean("parallelRedEnabled", true),
                parallelFlexEnabled = root.optBoolean("parallelFlexEnabled", true),
                notifyOnIncrease = root.optBoolean("notifyOnIncrease", true),
                notifyOnDecrease = root.optBoolean("notifyOnDecrease", false),
                quietHoursEnabled = root.optBoolean("quietHoursEnabled", false),
                quietStartMinutes = root.optInt("quietStartMinutes", 23 * 60).coerceIn(0, 23 * 60 + 59),
                quietEndMinutes = root.optInt("quietEndMinutes", 8 * 60).coerceIn(0, 23 * 60 + 59),
                morningSummaryEnabled = root.optBoolean("morningSummaryEnabled", true),
                soundEnabled = root.optBoolean("soundEnabled", true),
                vibrationEnabled = root.optBoolean("vibrationEnabled", true),
                showPersistentNotification = root.optBoolean("showPersistentNotification", true),
                themeMode = theme,
                customCounters = customCounters,
                sniperRules = sniperMap,
            )
        }.getOrNull()
    }
}
