package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPasteGo
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.web.TurboCheckoutJsHelper
import com.example.data.web.WebResourceBlocker
import com.example.model.CheckoutAutofillProfile
import com.example.ui.components.CheckoutProfileDialog
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.VodafoneCrimson
import kotlinx.coroutines.delay
import org.json.JSONObject

private data class QuickFillChipItem(
    val label: String,
    val value: String,
    val icon: ImageVector,
    val tag: String,
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TurboCheckoutScreen(
    counterTitle: String,
    targetUrl: String,
    checkoutProfile: CheckoutAutofillProfile,
    onSaveProfile: (CheckoutAutofillProfile) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var isLoading by remember { mutableStateOf(true) }
    var currentUrl by remember(targetUrl) { mutableStateOf(targetUrl) }
    var elapsedSeconds by remember(targetUrl) { mutableIntStateOf(0) }
    var statusFeedback by remember { mutableStateOf<String?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var webViewGeneration by remember { mutableIntStateOf(0) }
    var webViewAlive by remember(webViewGeneration) { mutableStateOf(true) }

    LaunchedEffect(targetUrl) {
        elapsedSeconds = 0
        while (true) {
            delay(1000L)
            elapsedSeconds += 1
        }
    }

    LaunchedEffect(statusFeedback) {
        if (statusFeedback != null) {
            delay(3200L)
            statusFeedback = null
        }
    }

    if (showEditDialog) {
        CheckoutProfileDialog(
            initialProfile = checkoutProfile,
            onDismiss = { showEditDialog = false },
            onSave = { updated ->
                onSaveProfile(updated)
                statusFeedback = "تم تحديث بيانات الملء التلقائي"
            },
        )
    }

    val containerLayout = remember(context) {
        FrameLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
        }
    }

    val webView = remember(context, webViewGeneration) {
        WebView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            }
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            }
        }
    }

    BackHandler {
        if (webViewAlive && webView.canGoBack()) {
            webView.goBack()
        } else {
            onClose()
        }
    }

    DisposableEffect(webView, targetUrl) {
        webViewAlive = true
        containerLayout.removeAllViews()
        containerLayout.addView(webView)
        val pageHost = runCatching { Uri.parse(targetUrl).host?.lowercase() }.getOrNull()

        webView.onResume()
        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?,
            ): WebResourceResponse? {
                if (request?.isForMainFrame == false &&
                    WebResourceBlocker.isTrackerOrFont(request.url, pageHost)
                ) {
                    return WebResourceBlocker.emptyResponse()
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (!webViewAlive) return
                isLoading = false
                if (!url.isNullOrBlank()) {
                    currentUrl = url
                }
                runCatching { CookieManager.getInstance().flush() }
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?,
            ): Boolean {
                webViewAlive = false
                isLoading = false
                containerLayout.removeAllViews()
                runCatching { view?.destroy() }
                if (webViewGeneration < 3) {
                    webViewGeneration += 1
                }
                return true
            }
        }
        webView.loadUrl(targetUrl)

        onDispose {
            webViewAlive = false
            runCatching { CookieManager.getInstance().flush() }
            containerLayout.removeAllViews()
            runCatching {
                webView.stopLoading()
                webView.onPause()
                webView.webViewClient = WebViewClient()
                webView.destroy()
            }
        }
    }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun triggerSmartAutofill() {
        if (!checkoutProfile.hasAnyField) {
            showEditDialog = true
            return
        }
        if (!webViewAlive) return
        val js = TurboCheckoutJsHelper.buildSmartFormFillJs(checkoutProfile)
        runCatching {
            webView.evaluateJavascript(js) { raw ->
                val resultJson = runCatching {
                    val unquoted = JSONObject("{\"v\":$raw}").getString("v")
                    JSONObject(unquoted)
                }.getOrNull()
                val count = resultJson?.optInt("filledCount", 0) ?: 0
                statusFeedback = if (count > 0) {
                    "تم ملء $count حقول في النموذج تلقائياً!"
                } else {
                    "لم يتم العثور على حقول واضحة؛ المس أي خانة ثم اضغط شريحة البيان بالأسفل."
                }
            }
        }
    }

    fun fillFocusedOrCopy(item: QuickFillChipItem) {
        copyToClipboard(item.label, item.value)
        if (!webViewAlive) {
            statusFeedback = "تم نسخ ${item.label} للحافظة"
            return
        }
        val js = TurboCheckoutJsHelper.buildInsertIntoActiveElementJs(item.value)
        runCatching {
            webView.evaluateJavascript(js) { raw ->
                val injected = raw?.contains("true") == true
                statusFeedback = if (injected) {
                    "تم إدخال ${item.label} في الخانة المحددة + نسخة في الحافظة"
                } else {
                    "تم نسخ ${item.label} — المس الخانة المطلوبة للصق"
                }
            }
        }.onFailure {
            statusFeedback = "تم نسخ ${item.label} للحافظة"
        }
    }

    val quickChips = remember(checkoutProfile) {
        buildList {
            if (checkoutProfile.fullName.isNotBlank()) {
                add(QuickFillChipItem("الاسم", checkoutProfile.fullName, Icons.Filled.Person, "quick_fill_name"))
            }
            if (checkoutProfile.nationalId.isNotBlank()) {
                add(QuickFillChipItem("الرقم القومي", checkoutProfile.nationalId, Icons.Filled.Badge, "quick_fill_nid"))
            }
            if (checkoutProfile.phoneNumber.isNotBlank()) {
                add(QuickFillChipItem("الموبايل", checkoutProfile.phoneNumber, Icons.Filled.Phone, "quick_fill_phone"))
            }
            if (checkoutProfile.email.isNotBlank()) {
                add(QuickFillChipItem("البريد", checkoutProfile.email, Icons.Filled.Email, "quick_fill_email"))
            }
            if (checkoutProfile.notes.isNotBlank()) {
                add(QuickFillChipItem("العنوان/ملاحظات", checkoutProfile.notes, Icons.Filled.ContentPasteGo, "quick_fill_notes"))
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("turbo_checkout_screen"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // High-speed dark command top bar
            Surface(
                color = ObsidianBg,
                contentColor = Color.White,
                tonalElevation = 4.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("turbo_checkout_close_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "إغلاق متصفح الاقتناص",
                                tint = Color.White,
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = null,
                                    tint = SignalAmber,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "اقتناص سريع • $counterTitle",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = currentUrl,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFB0B7C8),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // Speed Stopwatch Pill
                        val mins = elapsedSeconds / 60
                        val secs = elapsedSeconds % 60
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = VodafoneCrimson.copy(alpha = 0.28f),
                            border = BorderStroke(1.dp, VodafoneCrimson.copy(alpha = 0.6f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Timer,
                                    contentDescription = null,
                                    tint = Color(0xFFFFCDD2),
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = String.format(java.util.Locale.US, "%02d:%02d", mins, secs),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = Color.White,
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (webViewAlive) {
                                    isLoading = true
                                    webView.reload()
                                } else {
                                    webViewGeneration += 1
                                }
                            },
                            modifier = Modifier.testTag("turbo_checkout_reload_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "إعادة تحميل",
                                tint = Color.White,
                            )
                        }

                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.testTag("turbo_checkout_edit_profile_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "تعديل بيانات الحجز",
                                tint = SignalEmerald,
                            )
                        }

                        IconButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl.ifBlank { targetUrl }))
                                    )
                                }
                            },
                            modifier = Modifier.testTag("turbo_checkout_external_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = "فتح في المتصفح الخارجي",
                                tint = Color(0xFFD0D5E0),
                            )
                        }
                    }
                }
            }

            if (isLoading) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = VodafoneCrimson,
                )
            }

            // WebView Content
            Box(modifier = Modifier.weight(1f)) {
                AndroidView(
                    factory = { containerLayout },
                    modifier = Modifier.fillMaxSize(),
                )

                // Back-in-page floating pill if page navigated deeper
                if (webViewAlive && webView.canGoBack()) {
                    Surface(
                        onClick = { if (webViewAlive && webView.canGoBack()) webView.goBack() },
                        shape = RoundedCornerShape(20.dp),
                        color = ObsidianBg.copy(alpha = 0.88f),
                        contentColor = Color.White,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "رجوع للصفحة السابقة",
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "رجوع",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }

            // Feedback Banner + Floating Autofill Dock
            Surface(
                color = ObsidianBg,
                contentColor = Color.White,
                tonalElevation = 8.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AnimatedVisibility(visible = statusFeedback != null) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = SignalEmerald.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = statusFeedback.orEmpty(),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = SignalEmerald,
                            )
                        }
                    }

                    if (!checkoutProfile.hasAnyField) {
                        FilledTonalButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("turbo_checkout_setup_profile_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("إضافة بيانات الملء التلقائي (الاسم، الرقم القومي، الهاتف…)")
                        }
                    } else {
                        Button(
                            onClick = ::triggerSmartAutofill,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("turbo_checkout_smart_fill_button"),
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VodafoneCrimson,
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "ملء النموذج تلقائياً بلمسة واحدة",
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            quickChips.forEach { item ->
                                AssistChip(
                                    onClick = { fillFocusedOrCopy(item) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = SignalAmber,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = item.label,
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = Color.White.copy(alpha = 0.09f),
                                    ),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                    modifier = Modifier.testTag(item.tag),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
