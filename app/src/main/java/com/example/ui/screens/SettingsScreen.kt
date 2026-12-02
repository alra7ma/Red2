package com.example.ui.screens

import android.app.Activity
import android.app.TimePickerDialog
import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DataSaverOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppThemeMode
import com.example.model.CheckoutAutofillProfile
import com.example.model.CounterProfile
import com.example.model.MonitorPreferences
import com.example.model.MonitorPreset
import com.example.model.MonitorTarget
import com.example.model.SniperRule
import com.example.ui.components.CheckoutProfileDialog
import com.example.ui.components.SniperRuleDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.VodafoneCrimson
import com.example.util.QuietHoursHelper

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    prefs: MonitorPreferences,
    counters: List<CounterProfile>,
    isIgnoringBatteryOptimizations: Boolean,
    isBackgroundDataUnrestricted: Boolean,
    hasOverlayPermission: Boolean,
    formatInterval: (Int) -> String,
    onSelectInterval: (Int) -> Unit,
    onNotifyIncreaseChange: (Boolean) -> Unit,
    onNotifyDecreaseChange: (Boolean) -> Unit,
    onPersistentNotificationChange: (Boolean) -> Unit,
    onQuietHoursEnabledChange: (Boolean) -> Unit,
    onQuietStartMinutesChange: (Int) -> Unit,
    onQuietEndMinutesChange: (Int) -> Unit,
    onMorningSummaryEnabledChange: (Boolean) -> Unit,
    onTestMorningSummary: () -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onVibrationChange: (Boolean) -> Unit,
    onSelectAlertTone: (uri: String, title: String) -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onRequestIgnoreBatteryOptimizations: () -> Unit,
    onRequestUnrestrictedData: () -> Unit,
    onFloatingOverlayChange: (Boolean) -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onTestAlert: () -> Unit,
    onParallelMonitoringChange: (Boolean) -> Unit,
    onCounterParallelChange: (counterKey: String, enabled: Boolean) -> Unit,
    onSelectCounter: (counterKey: String) -> Unit,
    onUpdateSniperRule: (counterKey: String, rule: SniperRule) -> Unit,
    onTestSniperAlarm: () -> Unit,
    onAddCustomCounter: (name: String, url: String) -> Unit,
    onUpdateCustomCounter: (counterKey: String, name: String, url: String) -> Unit,
    onDeleteCustomCounter: (counterKey: String) -> Unit,
    onOpenLivePickerForCounter: (counterKey: String) -> Unit,
    onClearCustomSelector: () -> Unit,
    onSaveCheckoutProfile: (CheckoutAutofillProfile) -> Unit,
    onOpenTurboCheckout: () -> Unit,
    onExportLocalBackup: () -> Unit,
    onImportLocalBackup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showAddCustomDialog by remember { mutableStateOf(false) }
    var editingCounter by remember { mutableStateOf<CounterProfile?>(null) }
    var sniperDialogCounter by remember { mutableStateOf<CounterProfile?>(null) }
    var showCheckoutProfileDialog by remember { mutableStateOf(false) }
    var dialogNameInput by remember { mutableStateOf("") }
    var dialogUrlInput by remember { mutableStateOf("") }
    var dialogError by remember { mutableStateOf<String?>(null) }
    var previewRingtone by remember { mutableStateOf<Ringtone?>(null) }
    var isPreviewPlaying by remember { mutableStateOf(false) }

    val customCounters = remember(counters) { counters.filter { !it.isBuiltIn } }

    if (showCheckoutProfileDialog) {
        CheckoutProfileDialog(
            initialProfile = prefs.checkoutProfile,
            onDismiss = { showCheckoutProfileDialog = false },
            onSave = onSaveCheckoutProfile,
        )
    }

    sniperDialogCounter?.let { targetCounter ->
        SniperRuleDialog(
            counter = targetCounter,
            onDismiss = { sniperDialogCounter = null },
            onSaveRule = { rule -> onUpdateSniperRule(targetCounter.key, rule) },
            onTestAlarm = onTestSniperAlarm,
        )
    }

    if (showAddCustomDialog || editingCounter != null) {
        val isEditing = editingCounter != null
        AlertDialog(
            onDismissRequest = {
                showAddCustomDialog = false
                editingCounter = null
            },
            title = {
                Text(
                    text = if (isEditing) "تعديل العداد المخصص" else "إضافة عداد مخصص جديد",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isEditing) {
                            "يمكنك تعديل اسم العداد أو رابط الصفحة الخاصة به."
                        } else {
                            "الخطوة ١ من ٢: اكتب اسماً للعداد وأدخل رابط الصفحة، ثم سيتم فتحها لتحديد العداد منها باللمس."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = dialogNameInput,
                        onValueChange = {
                            dialogNameInput = it
                            dialogError = null
                        },
                        label = { Text("اسم العداد") },
                        placeholder = { Text("مثلاً: عداد الموقع المفضل") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_setup_name_input"),
                    )
                    OutlinedTextField(
                        value = dialogUrlInput,
                        onValueChange = {
                            dialogUrlInput = it
                            dialogError = null
                        },
                        label = { Text("رابط الصفحة") },
                        placeholder = { Text("https://example.com/...") },
                        isError = dialogError != null,
                        supportingText = dialogError?.let { err -> { Text(err) } },
                        singleLine = false,
                        maxLines = 4,
                        textStyle = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_setup_url_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val normalized = normalizeCustomHttpsUrl(dialogUrlInput)
                        val cleanName = dialogNameInput.trim()
                        if (cleanName.isEmpty()) {
                            dialogError = "يرجى إدخال اسم واضح للعداد"
                        } else if (normalized == null) {
                            dialogError = "يرجى إدخال رابط صحيح يبدأ بـ https://"
                        } else {
                            val targetEdit = editingCounter
                            showAddCustomDialog = false
                            editingCounter = null
                            if (targetEdit != null) {
                                onUpdateCustomCounter(targetEdit.key, cleanName, normalized)
                            } else {
                                onAddCustomCounter(cleanName, normalized)
                            }
                        }
                    },
                    modifier = Modifier.testTag("custom_setup_next_button"),
                ) {
                    Text(if (isEditing) "حفظ التعديلات" else "التالي: تحديد العداد")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAddCustomDialog = false
                        editingCounter = null
                    },
                    modifier = Modifier.testTag("custom_setup_cancel_button"),
                ) {
                    Text("إلغاء")
                }
            },
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { previewRingtone?.stop() }
            previewRingtone = null
        }
    }

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val pickedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(
                    RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
                    Uri::class.java,
                )
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (pickedUri != null) {
                val title = runCatching {
                    RingtoneManager.getRingtone(context, pickedUri)?.getTitle(context)
                }.getOrNull() ?: "نغمة مخصصة"
                onSelectAlertTone(pickedUri.toString(), title)
            } else {
                onSelectAlertTone("", "النغمة الافتراضية")
            }
        }
    }

    val audioFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val displayName = resolveAudioFileName(context, uri) ?: "ملف صوتي مخصص"
            onSelectAlertTone(uri.toString(), displayName)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Theme Selection
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "مظهر التطبيق",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "اختر بين الوضع الفاتح والوضع الداكن لواجهة التطبيق.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = prefs.themeMode == AppThemeMode.LIGHT,
                            onClick = { onThemeModeChange(AppThemeMode.LIGHT) },
                            label = { Text("فاتح") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.LightMode,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_light_chip"),
                        )
                        FilterChip(
                            selected = prefs.themeMode == AppThemeMode.DARK,
                            onClick = { onThemeModeChange(AppThemeMode.DARK) },
                            label = { Text("داكن") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.DarkMode,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_dark_chip"),
                        )
                        FilterChip(
                            selected = prefs.themeMode == AppThemeMode.SYSTEM,
                            onClick = { onThemeModeChange(AppThemeMode.SYSTEM) },
                            label = { Text("النظام") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.BrightnessAuto,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_system_chip"),
                        )
                    }
                }
            }
        }

        // Check Interval
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.settings_interval_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "يحدد مدى سرعة إعادة فحص العداد أثناء تفعيل المراقبة.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MonitorTarget.AVAILABLE_INTERVALS_SECONDS.forEach { seconds ->
                            FilterChip(
                                selected = prefs.intervalSeconds == seconds,
                                onClick = { onSelectInterval(seconds) },
                                label = { Text(formatInterval(seconds)) },
                                modifier = Modifier.testTag("interval_chip_$seconds"),
                            )
                        }
                    }
                }
            }
        }

        // Alerts & Persistent Notification
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.settings_alerts_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    SettingSwitchRow(
                        title = stringResource(R.string.settings_notify_increase),
                        subtitle = "تنبيه فوري عالي الأولوية فقط عندما تزيد الأرقام بأكثر من 3 (+4 فأكثر)",
                        checked = prefs.notifyOnIncrease,
                        onCheckedChange = onNotifyIncreaseChange,
                        testTag = "switch_notify_increase",
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    SettingSwitchRow(
                        title = stringResource(R.string.settings_notify_decrease),
                        subtitle = "إرسال إشعار فوري عند انخفاض العدد الإجمالي في العداد",
                        checked = prefs.notifyOnDecrease,
                        onCheckedChange = onNotifyDecreaseChange,
                        testTag = "switch_notify_decrease",
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    SettingSwitchRow(
                        title = stringResource(R.string.settings_persistent_notification),
                        subtitle = "عرض إشعار مستمر في شريط الإشعارات يعرض القراءة الحالية وأزرار التحكم أثناء تشغيل المراقبة",
                        checked = prefs.showPersistentNotification,
                        onCheckedChange = onPersistentNotificationChange,
                        testTag = "switch_persistent_notification",
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    SettingSwitchRow(
                        title = stringResource(R.string.settings_sound),
                        subtitle = "تشغيل نغمة إشعار عند ارتفاع العداد بأكثر من 3",
                        checked = prefs.soundEnabled,
                        onCheckedChange = onSoundChange,
                        testTag = "switch_sound",
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    SettingSwitchRow(
                        title = stringResource(R.string.settings_vibration),
                        subtitle = "تشغيل اهتزاز مميز عند التنبيه",
                        checked = prefs.vibrationEnabled,
                        onCheckedChange = onVibrationChange,
                        testTag = "switch_vibration",
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Button(
                        onClick = onTestAlert,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("test_alert_button"),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = stringResource(R.string.btn_test_alert))
                    }
                }
            }
        }

        // Sleep Quiet Hours + 8:00 AM Summary Notification
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (prefs.quietHoursEnabled) SignalAmber.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Bedtime,
                            contentDescription = null,
                            tint = if (prefs.quietHoursEnabled) SignalAmber else MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "كتم التنبيهات في وقت النوم",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    SettingSwitchRow(
                        title = "تفعيل وضع النوم الصامت",
                        subtitle = "تستمر المراقبة وتسجيل التغيرات في الخلفية بدون صوت أو إزعاج أثناء وقت النوم، مع إرسال ملخص صباحي.",
                        checked = prefs.quietHoursEnabled,
                        onCheckedChange = onQuietHoursEnabledChange,
                        testTag = "switch_quiet_hours",
                    )

                    if (prefs.quietHoursEnabled) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                        Text(
                            text = "فترة الكتم:",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute ->
                                            onQuietStartMinutesChange(hour * 60 + minute)
                                        },
                                        prefs.quietStartMinutes / 60,
                                        prefs.quietStartMinutes % 60,
                                        false,
                                    ).show()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("quiet_start_time_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "من ${QuietHoursHelper.formatMinutes12h(prefs.quietStartMinutes)}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute ->
                                            onQuietEndMinutesChange(hour * 60 + minute)
                                        },
                                        prefs.quietEndMinutes / 60,
                                        prefs.quietEndMinutes % 60,
                                        false,
                                    ).show()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("quiet_end_time_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Schedule,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "إلى ${QuietHoursHelper.formatMinutes12h(prefs.quietEndMinutes)}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        SettingSwitchRow(
                            title = "إشعار ملخص الساعة ${QuietHoursHelper.formatMinutes12h(prefs.quietEndMinutes)}",
                            subtitle = "إرسال إشعار صباحي شامل بالتغيرات التي حدثت أثناء النوم",
                            checked = prefs.morningSummaryEnabled,
                            onCheckedChange = onMorningSummaryEnabledChange,
                            testTag = "switch_morning_summary",
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        FilledTonalButton(
                            onClick = onTestMorningSummary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("test_morning_summary_button"),
                        ) {
                            Text("اختبار إشعار ملخص الصباح الآن")
                        }
                    }
                }
            }
        }

        // Dedicated Custom Notification Sound Selection Section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.settings_tone_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        if (prefs.alertToneUri.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    runCatching { previewRingtone?.stop() }
                                    isPreviewPlaying = false
                                    onSelectAlertTone("", "النغمة الافتراضية")
                                },
                                modifier = Modifier.testTag("reset_tone_button"),
                            ) {
                                Text("افتراضي")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "اختر نغمة إشعار مخصصة من نغمات النظام أو ملف صوتي من جهازك.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "النغمة الحالية",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = prefs.alertToneTitle,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("selected_tone_title"),
                                )
                            }

                            IconButton(
                                onClick = {
                                    if (isPreviewPlaying) {
                                        runCatching { previewRingtone?.stop() }
                                        isPreviewPlaying = false
                                    } else {
                                        runCatching { previewRingtone?.stop() }
                                        val uri = if (prefs.alertToneUri.isNotBlank()) {
                                            Uri.parse(prefs.alertToneUri)
                                        } else {
                                            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                                        }
                                        val ringtone = RingtoneManager.getRingtone(context, uri)
                                        previewRingtone = ringtone
                                        if (ringtone != null) {
                                            ringtone.play()
                                            isPreviewPlaying = true
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("preview_tone_button"),
                            ) {
                                Icon(
                                    imageVector = if (isPreviewPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                    contentDescription = if (isPreviewPlaying) "إيقاف المعاينة" else "معاينة النغمة",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = {
                                runCatching { previewRingtone?.stop() }
                                isPreviewPlaying = false
                                val existingUri = if (prefs.alertToneUri.isNotBlank()) {
                                    runCatching { Uri.parse(prefs.alertToneUri) }.getOrNull()
                                } else {
                                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                                }
                                val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                    putExtra(
                                        RingtoneManager.EXTRA_RINGTONE_TYPE,
                                        RingtoneManager.TYPE_ALL,
                                    )
                                    putExtra(
                                        RingtoneManager.EXTRA_RINGTONE_TITLE,
                                        "اختر نغمة إشعارات عداد الأرقام",
                                    )
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existingUri)
                                }
                                ringtonePickerLauncher.launch(intent)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pick_tone_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "نغمات النظام",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                runCatching { previewRingtone?.stop() }
                                isPreviewPlaying = false
                                audioFilePickerLauncher.launch(arrayOf("audio/*"))
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pick_audio_file_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AudioFile,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "ملف صوتي",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Background & Battery
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.BatteryChargingFull,
                            contentDescription = null,
                            tint = if (isIgnoringBatteryOptimizations) SignalEmerald
                            else MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.settings_background_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isIgnoringBatteryOptimizations && isBackgroundDataUnrestricted) {
                            "التطبيق يعمل بدون قيود البطارية أو البيانات، ويقوم بإعادة تنشيط نفسه تلقائياً حتى عند إطفاء الشاشة أو إغلاق الواجهة."
                        } else {
                            "لتجنب إيقاف النظام للمراقبة عند إطفاء الشاشة أو إغلاق التطبيق، اسمح بالعمل دون قيود البطارية والبيانات. كما يقوم التطبيق بإعادة تشغيل نفسه تلقائياً."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onRequestIgnoreBatteryOptimizations,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_battery_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BatteryChargingFull,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isIgnoringBatteryOptimizations) "البطارية غير مقيدة ✓"
                                else "استثناء البطارية",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        OutlinedButton(
                            onClick = onRequestUnrestrictedData,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_data_unrestricted_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DataSaverOff,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isBackgroundDataUnrestricted) "بيانات غير مقيدة ✓"
                                else "بيانات غير مقيدة",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Counters & Parallel Multi-Counter Monitoring + Saved Custom Counters
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Layers,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.settings_target_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    SettingSwitchRow(
                        title = "مراقبة عدة عدادات في نفس الوقت",
                        subtitle = "فحص العدادات المحددة بالتوازي في الخلفية وإرسال تنبيهات باسم كل عداد عند تغيره",
                        checked = prefs.parallelMonitoringEnabled,
                        onCheckedChange = onParallelMonitoringChange,
                        testTag = "switch_parallel_monitoring",
                    )

                    HorizontalDivider()

                    val redProfile = counters.firstOrNull { it.key == MonitorTarget.KEY_RED }
                    val flexProfile = counters.firstOrNull { it.key == MonitorTarget.KEY_FLEX }

                    CounterSelectorRow(
                        title = "مراقبة أرقام فودافون ريد",
                        subtitle = "الخيار الأساسي لمراقبة عداد أرقام ريد تلقائياً",
                        badgeText = sniperBadgeText(redProfile?.sniperRule) ?: "الأساسي",
                        countBadge = redProfile?.stats?.lastKnownCount?.toString(),
                        selected = prefs.activeCounterKey == MonitorTarget.KEY_RED,
                        showParallelCheckbox = prefs.parallelMonitoringEnabled,
                        includedInParallel = redProfile?.includeInParallel ?: true,
                        onParallelToggle = { checked ->
                            onCounterParallelChange(MonitorTarget.KEY_RED, checked)
                        },
                        onClick = { onSelectCounter(MonitorTarget.KEY_RED) },
                        testTag = "preset_red_option",
                        trailingActions = redProfile?.let { profile ->
                            {
                                SniperActionRow(
                                    profile = profile,
                                    onConfigureSniper = { sniperDialogCounter = profile },
                                )
                            }
                        },
                    )

                    CounterSelectorRow(
                        title = "مراقبة أرقام فودافون فليكس",
                        subtitle = "مراقبة صفحة وعداد أرقام فليكس تلقائياً",
                        badgeText = sniperBadgeText(flexProfile?.sniperRule),
                        countBadge = flexProfile?.stats?.lastKnownCount?.toString(),
                        selected = prefs.activeCounterKey == MonitorTarget.KEY_FLEX,
                        showParallelCheckbox = prefs.parallelMonitoringEnabled,
                        includedInParallel = flexProfile?.includeInParallel ?: true,
                        onParallelToggle = { checked ->
                            onCounterParallelChange(MonitorTarget.KEY_FLEX, checked)
                        },
                        onClick = { onSelectCounter(MonitorTarget.KEY_FLEX) },
                        testTag = "preset_flex_option",
                        trailingActions = flexProfile?.let { profile ->
                            {
                                SniperActionRow(
                                    profile = profile,
                                    onConfigureSniper = { sniperDialogCounter = profile },
                                )
                            }
                        },
                    )

                    if (customCounters.isNotEmpty()) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        Text(
                            text = "العدادات المخصصة المحفوظة (${customCounters.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )

                        customCounters.forEach { custom ->
                            val isSelected = prefs.activeCounterKey == custom.key
                            val customBadge = sniperBadgeText(custom.sniperRule)
                                ?: if (custom.cssSelector.isNotBlank()) "محدد" else null
                            CounterSelectorRow(
                                title = custom.title,
                                subtitle = if (custom.cssSelector.isNotBlank()) {
                                    "عداد محدد باللمس • ${custom.url}"
                                } else {
                                    "اكتشاف تلقائي • ${custom.url}"
                                },
                                badgeText = customBadge,
                                countBadge = custom.stats.lastKnownCount?.toString(),
                                selected = isSelected,
                                showParallelCheckbox = prefs.parallelMonitoringEnabled,
                                includedInParallel = custom.includeInParallel,
                                onParallelToggle = { checked ->
                                    onCounterParallelChange(custom.key, checked)
                                },
                                onClick = { onSelectCounter(custom.key) },
                                testTag = "custom_counter_option_${custom.key}",
                                trailingActions = {
                                    SniperActionRow(
                                        profile = custom,
                                        onConfigureSniper = { sniperDialogCounter = custom },
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        FilledTonalButton(
                                            onClick = { onOpenLivePickerForCounter(custom.key) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(42.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.TouchApp,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("تحديد العداد", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        IconButton(
                                            onClick = {
                                                editingCounter = custom
                                                dialogNameInput = custom.title
                                                dialogUrlInput = custom.url
                                                dialogError = null
                                            },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "تعديل ${custom.title}",
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteCustomCounter(custom.key) },
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = "حذف ${custom.title}",
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                    if (isSelected && custom.cssSelector.isNotBlank()) {
                                        TextButton(
                                            onClick = onClearCustomSelector,
                                            modifier = Modifier.testTag("clear_custom_selector_button"),
                                        ) {
                                            Text(stringResource(R.string.btn_reset_selector))
                                        }
                                    }
                                },
                            )
                        }
                    }

                    Button(
                        onClick = {
                            editingCounter = null
                            dialogNameInput = "عداد مخصص ${customCounters.size + 1}"
                            dialogUrlInput = ""
                            dialogError = null
                            showAddCustomDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_custom_counter_button"),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إضافة عداد مخصص جديد")
                    }
                }
            }
        }

        // Floating Counter Bubble + Quick Settings Tile Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (prefs.floatingOverlayEnabled) SignalEmerald.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.PictureInPictureAlt,
                            contentDescription = null,
                            tint = if (prefs.floatingOverlayEnabled) SignalEmerald
                            else MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "العداد العائم واختصار الإعدادات السريعة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    SettingSwitchRow(
                        title = "إظهار العداد العائم فوق التطبيقات",
                        subtitle = "نافذة مصغرة عائمة تعرض الرقم الحالي وآخر تغيير مع زر فحص سريع، يمكنك سحبها لأي مكان بالشاشة.",
                        checked = prefs.floatingOverlayEnabled && hasOverlayPermission,
                        onCheckedChange = { wantEnabled ->
                            if (wantEnabled && !hasOverlayPermission) {
                                onRequestOverlayPermission()
                            } else {
                                onFloatingOverlayChange(wantEnabled)
                            }
                        },
                        testTag = "switch_floating_overlay",
                    )

                    if (!hasOverlayPermission) {
                        OutlinedButton(
                            onClick = onRequestOverlayPermission,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("grant_overlay_permission_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PictureInPictureAlt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("منح إذن الظهور فوق التطبيقات")
                        }
                    }

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Widgets,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "لوحة الإعدادات السريعة: اسحب شريط الإشعارات مرتين وأضف زر «عداد الأرقام» لتشغيل وإيقاف المراقبة بلمسة واحدة من أي شاشة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Offline Local JSON Backup & Restore (No Cloud Sync)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Backup,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "النسخ الاحتياطي المحلي",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Text(
                        text = "احفظ جميع إعداداتك والعدادات المخصصة وقواعد القناص في ملف JSON محلي على جهازك، أو استعدها في أي وقت دون اتصال سحابي.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onExportLocalBackup,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_local_backup_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FileUpload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "تصدير ملف",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        OutlinedButton(
                            onClick = onImportLocalBackup,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("import_local_backup_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FileDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "استيراد ملف",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // Turbo Sniper Checkout & Local Autofill Data Card
        item {
            val fieldCount = prefs.checkoutProfile.configuredFieldCount
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (fieldCount > 0) SignalAmber.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                tint = SignalAmber,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "متصفح الاقتناص السريع والملء التلقائي",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (fieldCount > 0) SignalEmerald.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = if (fieldCount > 0) "$fieldCount حقول جاهزة" else "فارغ",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (fieldCount > 0) SignalEmerald
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Text(
                        text = "احفظ بيانات الحجز (الاسم، الرقم القومي، الموبايل، البريد) محلياً على جهازك لملء نماذج الاقتناص بضغطة واحدة داخل المتصفح المدمج.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = { showCheckoutProfileDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("edit_checkout_profile_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (fieldCount > 0) "تعديل البيانات" else "إعداد البيانات",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenTurboCheckout,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("test_turbo_checkout_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "فتح الاقتناص",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun sniperBadgeText(rule: SniperRule?): String? {
    if (rule == null || !rule.enabled || !rule.hasCondition) return null
    val parts = buildList {
        rule.targetCount?.let { add("≥$it") }
        rule.minJumpDelta?.let { add("+$it") }
    }.joinToString(" • ")
    return "قناص $parts"
}

@Composable
private fun SniperActionRow(
    profile: CounterProfile,
    onConfigureSniper: () -> Unit,
) {
    val active = profile.sniperRule.enabled && profile.sniperRule.hasCondition
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = onConfigureSniper,
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .testTag("sniper_rule_button_${profile.key}"),
            border = BorderStroke(
                1.dp,
                if (active) VodafoneCrimson.copy(alpha = 0.7f)
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
            ),
        ) {
            Icon(
                imageVector = Icons.Filled.GpsFixed,
                contentDescription = null,
                tint = if (active) VodafoneCrimson else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (active) {
                    val cond = buildList {
                        profile.sniperRule.targetCount?.let { add("هدف $it") }
                        profile.sniperRule.minJumpDelta?.let { add("قفزة +$it") }
                    }.joinToString(" أو ")
                    "قناص مفعل ($cond)"
                } else {
                    "إعداد وضع القناص والجرس الحرج"
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (active) VodafoneCrimson else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private fun normalizeCustomHttpsUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val candidate = if (trimmed.contains("://")) trimmed else "https://$trimmed"
    if (!candidate.startsWith("https://")) return null
    val host = runCatching { Uri.parse(candidate).host }.getOrNull()
    return if (!host.isNullOrBlank() && host.contains('.')) candidate else null
}

private fun resolveAudioFileName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
    }.getOrNull() ?: uri.lastPathSegment
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
        )
    }
}

@Composable
private fun CounterSelectorRow(
    title: String,
    subtitle: String,
    badgeText: String?,
    countBadge: String?,
    selected: Boolean,
    showParallelCheckbox: Boolean,
    includedInParallel: Boolean,
    onParallelToggle: (Boolean) -> Unit,
    onClick: () -> Unit,
    testTag: String,
    trailingActions: (@Composable () -> Unit)? = null,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.RadioButton, onClick = onClick)
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RadioButton(
                    selected = selected,
                    onClick = null,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!badgeText.isNullOrBlank()) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            ) {
                                Text(
                                    text = badgeText,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!countBadge.isNullOrBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Text(
                            text = countBadge,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                }

                if (showParallelCheckbox) {
                    Checkbox(
                        checked = includedInParallel,
                        onCheckedChange = onParallelToggle,
                    )
                }
            }

            if (trailingActions != null) {
                trailingActions()
            }
        }
    }
}
