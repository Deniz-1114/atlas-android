package app.atlas.tv.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atlas.tv.AtlasApp
import app.atlas.tv.data.ServerHealth
import app.atlas.tv.data.ServerMode
import app.atlas.tv.data.AtlasSettings
import app.atlas.tv.service.AtlasServerService
import app.atlas.tv.ui.components.TvChip
import app.atlas.tv.ui.components.TvPillButton
import app.atlas.tv.ui.theme.AtlasColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(isTv: Boolean = false) {
    val context = LocalContext.current
    val app = AtlasApp.instance
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val settings by app.settings.settingsFlow.collectAsState(initial = AtlasSettings())
    val serverStatus by AtlasServerService.state.collectAsState()

    var externalInput by remember(settings.externalUrl) { mutableStateOf(settings.externalUrl) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var healthInfo by remember { mutableStateOf<ServerHealth?>(null) }
    var testing by remember { mutableStateOf(false) }

    var onDeviceFocused by remember { mutableStateOf(false) }
    var externalFocused by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (isTv) 22.dp else 16.dp, vertical = 16.dp)
    ) {
        Text("Ayarlar", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(4.dp))
        Text("Sunucu Modu ve Bağlantı Tercihleri", color = AtlasColors.TextSecondary, fontSize = 13.sp)

        Spacer(modifier = Modifier.height(16.dp))

        // Option 1: On-Device Server
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (onDeviceFocused) AtlasColors.SurfaceVariant else AtlasColors.Surface,
            border = when {
                onDeviceFocused -> BorderStroke(2.5.dp, Color.White)
                settings.serverMode == ServerMode.ON_DEVICE -> BorderStroke(2.dp, AtlasColors.Accent)
                else -> BorderStroke(1.dp, AtlasColors.CardBorder)
            },
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { onDeviceFocused = it.isFocused }
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                    scope.launch {
                        app.settings.updateServerMode(ServerMode.ON_DEVICE)
                        AtlasServerService.start(context, settings.bindLan, settings.localPort)
                    }
                }
                .focusable()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = settings.serverMode == ServerMode.ON_DEVICE,
                        onClick = {
                            scope.launch {
                                app.settings.updateServerMode(ServerMode.ON_DEVICE)
                                AtlasServerService.start(context, settings.bindLan, settings.localPort)
                            }
                        },
                        colors = RadioButtonDefaults.colors(selectedColor = AtlasColors.Accent)
                    )
                    Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = AtlasColors.Sky)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Cihaz Üzerinde Çalıştır (On-Device)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Gömülü Anthology motoru bu cihazda çalışır. Harici PC gerekmez.", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                    }
                }

                if (settings.serverMode == ServerMode.ON_DEVICE) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Yerel Ağda Paylaş (LAN 0.0.0.0)", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text("Diğer cihazların (Kodi / TV) bu telefona bağlanmasına izin ver", color = AtlasColors.TextSecondary, fontSize = 11.sp)
                        }
                        Switch(
                            checked = settings.bindLan,
                            onCheckedChange = { checked ->
                                scope.launch {
                                    app.settings.updateBindLan(checked)
                                    AtlasServerService.start(context, checked, settings.localPort)
                                }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = AtlasColors.Accent)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (serverStatus.running) AtlasColors.Success else AtlasColors.AccentGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val statusMsg = when {
                            serverStatus.running && settings.bindLan && serverStatus.lanUrl.isNotBlank() ->
                                "Çalışıyor • ${serverStatus.baseUrl} (LAN: ${serverStatus.lanUrl})"
                            serverStatus.running -> "Çalışıyor • ${serverStatus.baseUrl}"
                            serverStatus.error != null -> "Hata: ${serverStatus.error}"
                            else -> "Başlatılıyor..."
                        }
                        Text(statusMsg, color = AtlasColors.Sky, fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Option 2: External Server
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (externalFocused) AtlasColors.SurfaceVariant else AtlasColors.Surface,
            border = when {
                externalFocused -> BorderStroke(2.5.dp, Color.White)
                settings.serverMode == ServerMode.EXTERNAL -> BorderStroke(2.dp, AtlasColors.Accent)
                else -> BorderStroke(1.dp, AtlasColors.CardBorder)
            },
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { externalFocused = it.isFocused }
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                    scope.launch {
                        app.settings.updateServerMode(ServerMode.EXTERNAL)
                        AtlasServerService.stop(context)
                    }
                }
                .focusable()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = settings.serverMode == ServerMode.EXTERNAL,
                        onClick = {
                            scope.launch {
                                app.settings.updateServerMode(ServerMode.EXTERNAL)
                                AtlasServerService.stop(context)
                            }
                        },
                        colors = RadioButtonDefaults.colors(selectedColor = AtlasColors.Accent)
                    )
                    Icon(Icons.Default.Cloud, contentDescription = null, tint = AtlasColors.AccentGold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Harici Sunucuya Bağlan", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Debian ev sunucusu veya Tailscale üzerinden uzak Anthology sunucusu.", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = externalInput,
                    onValueChange = { externalInput = it },
                    label = { Text("Sunucu Adresi") },
                    placeholder = { Text("http://debian:8085") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        keyboardController?.hide()
                        focusManager.moveFocus(FocusDirection.Down)
                    }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AtlasColors.Accent,
                        unfocusedBorderColor = AtlasColors.CardBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onPreviewKeyEvent { ev ->
                            if (isTv && ev.type == KeyEventType.KeyDown) {
                                when (ev.key) {
                                    Key.DirectionDown, Key.Escape -> {
                                        keyboardController?.hide()
                                        focusManager.moveFocus(FocusDirection.Down)
                                        true
                                    }
                                    Key.DirectionUp -> {
                                        keyboardController?.hide()
                                        focusManager.moveFocus(FocusDirection.Up)
                                        true
                                    }
                                    else -> false
                                }
                            } else false
                        }
                )

                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "http://debian:8085",
                        "http://192.168.0.237:8085",
                        "http://100.87.104.11:8085"
                    ).forEach { preset ->
                        TvChip(
                            label = preset.removePrefix("http://"),
                            selected = externalInput.trim().equals(preset, ignoreCase = true),
                            onClick = { externalInput = preset }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvPillButton(
                        text = "Kaydet ve Kullan",
                        icon = Icons.Default.Save,
                        primary = true,
                        onClick = {
                            scope.launch {
                                app.settings.updateExternalUrl(externalInput)
                                app.settings.updateServerMode(ServerMode.EXTERNAL)
                                AtlasServerService.stop(context)
                                testResult = "Harici sunucu kaydedildi."
                            }
                        }
                    )
                    TvPillButton(
                        text = if (testing) "Test Ediliyor..." else "Bağlantıyı Test Et",
                        icon = Icons.Default.NetworkCheck,
                        primary = false,
                        enabled = !testing,
                        onClick = {
                            scope.launch {
                                testing = true
                                testResult = null
                                try {
                                    val h = app.repository.checkHealth(externalInput.trim())
                                    healthInfo = h
                                    testResult = "Bağlantı Başarılı • ${h.providerCount} Sağlayıcı • ${h.liveChannelsCount} Canlı Kanal"
                                } catch (e: Exception) {
                                    testResult = "Bağlantı Hatası: ${e.message}"
                                } finally {
                                    testing = false
                                }
                            }
                        }
                    )
                }
            }
        }

        if (testResult != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = testResult.orEmpty(),
                color = if (healthInfo != null && testResult?.startsWith("Bağlantı Başarılı") == true) AtlasColors.Success else AtlasColors.Sky,
                fontSize = 13.sp
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        TvPillButton(
            text = "İzleme Geçmişini Sıfırla",
            icon = Icons.Default.DeleteOutline,
            primary = false,
            onClick = {
                scope.launch {
                    app.settings.clearResumePositions()
                    testResult = "Kaldığı yerden devam etme geçmişi temizlendi."
                }
            }
        )

        Spacer(modifier = Modifier.height(16.dp))
        Text("Atlas v1.1.0 • app.atlas.tv", color = AtlasColors.TextSecondary, fontSize = 12.sp)
    }
}
