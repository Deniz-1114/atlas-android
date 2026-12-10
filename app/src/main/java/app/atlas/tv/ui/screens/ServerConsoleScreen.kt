package app.atlas.tv.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.HttpAuthHandler
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.atlas.tv.AtlasApp
import app.atlas.tv.ui.components.TvPillButton
import app.atlas.tv.ui.theme.AtlasColors
import app.atlas.tv.ui.theme.isTvDevice

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ServerConsoleScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val isTv = remember { isTvDevice(context) }
    val settings by AtlasApp.instance.settings.settingsFlow.collectAsState(initial = null)
    var loading by remember { mutableStateOf(true) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var pendingSslTrust by remember { mutableStateOf<SslErrorHandler?>(null) }
    var pendingSslMessage by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val currentSettings = remember { mutableStateOf<app.atlas.tv.data.AtlasSettings?>(null) }
    currentSettings.value = settings
    val pendingFileChooser = remember { mutableStateOf<android.webkit.ValueCallback<Array<Uri>>?>(null) }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        pendingFileChooser.value?.onReceiveValue(uri?.let { arrayOf(it) })
        pendingFileChooser.value = null
    }

    BackHandler(enabled = true) {
        val view = webViewRef
        if (view?.canGoBack() == true) view.goBack() else onBack()
    }

    Column(Modifier.fillMaxSize().background(AtlasColors.Background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TvPillButton(text = "Geri", icon = Icons.Default.ArrowBack, primary = false, onClick = onBack)
            Text("Atlas Sunucu Arayüzü", color = AtlasColors.TextPrimary, fontSize = 18.sp, modifier = Modifier.weight(1f))
            TvPillButton(text = "Yenile", icon = Icons.Default.Refresh, primary = false, onClick = {
                loading = true
                pageError = null
                webViewRef?.reload()
            })
        }
        Box(Modifier.fillMaxSize().padding(horizontal = if (isTv) 8.dp else 0.dp)) {
            AndroidView(
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(if (isTv) 12.dp else 0.dp)),
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        this.settings.javaScriptEnabled = true
                        this.settings.domStorageEnabled = true
                        this.settings.loadsImagesAutomatically = true
                        this.settings.mediaPlaybackRequiresUserGesture = true
                        this.settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        webChromeClient = object : WebChromeClient() {
                            override fun onShowFileChooser(
                                webView: WebView?,
                                filePathCallback: android.webkit.ValueCallback<Array<Uri>>?,
                                fileChooserParams: FileChooserParams?
                            ): Boolean {
                                pendingFileChooser.value?.onReceiveValue(null)
                                pendingFileChooser.value = filePathCallback
                                filePicker.launch("*/*")
                                return true
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                loading = true
                                pageError = null
                            }
                            override fun onPageFinished(view: WebView?, url: String?) {
                                val token = org.json.JSONObject.quote(currentSettings.value?.externalAdminToken.orEmpty())
                                val syncToken = "(function(){var k='atlas_admin_token_v1',t=$token;if((localStorage.getItem(k)||'')!==t){if(t)localStorage.setItem(k,t);else localStorage.removeItem(k);location.reload();}})();"
                                view?.evaluateJavascript(syncToken, null)
                                loading = false
                            }
                            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?) {
                                if (request?.isForMainFrame == true) {
                                    loading = false
                                    pageError = "Sunucu sayfası yüklenemedi. Sunucu adresini ve ağ bağlantısını kontrol edin."
                                }
                            }
                            override fun onReceivedHttpAuthRequest(view: WebView?, handler: HttpAuthHandler, host: String?, realm: String?) {
                                val current = currentSettings.value
                                if (current != null && host.equals(Uri.parse(current.externalUrl).host, ignoreCase = true) && current.externalUsername.isNotBlank()) {
                                    handler.proceed(current.externalUsername.trim(), current.externalPassword)
                                } else {
                                    handler.cancel()
                                }
                            }
                            override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: android.net.http.SslError?) {
                                // Do not bypass certificate failures without an explicit user confirmation.
                                loading = false
                                pendingSslMessage = error?.let { "${it.url} — ${it.toString()}" } ?: "Sunucu TLS sertifikası doğrulanamadı."
                                pendingSslTrust = handler
                            }
                        }
                        webViewRef = this
                        val current = currentSettings.value
                        if (current != null) loadUrl(current.activeBaseUrl.trimEnd('/') + "/")
                    }
                },
                update = { view ->
                    val current = settings
                    val wanted = current?.activeBaseUrl?.trimEnd('/')?.plus("/")
                    if (wanted != null && view.url == null) view.loadUrl(wanted)
                }
            )
            if (loading) CircularProgressIndicator(Modifier.align(Alignment.Center).size(34.dp), color = AtlasColors.Accent)
            pageError?.let { message ->
                Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(message, color = AtlasColors.TextPrimary, fontSize = 14.sp)
                    Spacer(Modifier.height(12.dp))
                    TvPillButton(text = "Tekrar Dene", icon = Icons.Default.Refresh, primary = true, onClick = {
                        pageError = null
                        loading = true
                        webViewRef?.reload()
                    })
                }
            }
        }
    }

    if (pendingSslTrust != null) {
        AlertDialog(
            onDismissRequest = {
                pendingSslTrust?.cancel()
                pendingSslTrust = null
                pendingSslMessage = null
            },
            title = { Text("Kendinden imzalı sunucu sertifikasına güvenilsin mi?") },
            text = { Text("Yalnızca bu sunucunun size ait olduğunu ve sertifika parmak izini güvenilir bir yoldan doğruladığınızı biliyorsanız devam edin. Doğrulanmamış sertifika kimlik bilgilerinizi ve trafiğinizi açığa çıkarabilir.\n\n${pendingSslMessage.orEmpty()}") },
            confirmButton = {
                TextButton(onClick = {
                    pendingSslTrust?.proceed()
                    pendingSslTrust = null
                    pendingSslMessage = null
                }) { Text("Bu oturum için güven") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingSslTrust?.cancel()
                    pendingSslTrust = null
                    pendingSslMessage = null
                }) { Text("İptal") }
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            pendingFileChooser.value?.onReceiveValue(null)
            pendingFileChooser.value = null
            pendingSslTrust?.cancel()
            pendingSslTrust = null
            webViewRef?.apply {
                stopLoading()
                webChromeClient = null
                webViewClient = WebViewClient()
                destroy()
            }
            webViewRef = null
        }
    }
}

