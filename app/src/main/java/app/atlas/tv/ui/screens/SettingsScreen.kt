package app.atlas.tv.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.Role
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atlas.tv.AtlasApp
import app.atlas.tv.BuildConfig
import app.atlas.tv.data.ProfileProtection
import app.atlas.tv.data.AppReleaseInfo
import app.atlas.tv.data.DiscoveredServer
import app.atlas.tv.data.ServerHealth
import app.atlas.tv.data.ServerMode
import app.atlas.tv.data.AtlasSettings
import app.atlas.tv.data.HOME_SECTION_IDS
import app.atlas.tv.data.PlaybackPreferences
import java.text.DateFormat
import java.util.Date
import app.atlas.tv.data.UserProfile
import app.atlas.tv.data.isValidLanCredentials
import app.atlas.tv.service.AtlasServerService
import app.atlas.tv.ui.components.TvChip
import app.atlas.tv.ui.components.TvIconButton
import app.atlas.tv.ui.components.TvPillButton
import app.atlas.tv.ui.components.tvClickable
import app.atlas.tv.ui.components.rememberTvTextFieldActivation
import app.atlas.tv.ui.components.tvTextFieldFocusExit
import app.atlas.tv.ui.theme.AtlasColors
import app.atlas.tv.ui.theme.AtlasShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(isTv: Boolean = false) {
    val context = LocalContext.current
    val app = AtlasApp.instance
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val settings by app.settings.settingsFlow.collectAsState(initial = AtlasSettings())
    val profiles by app.settings.profilesFlow.collectAsState(initial = listOf(UserProfile()))
    val activeProfileId by app.settings.activeProfileIdFlow.collectAsState(initial = "default")
    val profileProtection by app.settings.activeProfileProtectionFlow.collectAsState(initial = ProfileProtection())
    val playbackPreferences by app.settings.playbackPreferencesFlow.collectAsState(initial = PlaybackPreferences())
    val epgReminders by app.settings.epgRemindersFlow.collectAsState(initial = emptyList())
    val homeSectionOrder by app.settings.homeSectionOrderFlow.collectAsState(initial = HOME_SECTION_IDS)
    val serverStatus by AtlasServerService.state.collectAsState()

    var settingsCategory by remember { mutableStateOf("profile") }
    var newProfileInput by remember { mutableStateOf("") }
    var parentalPinInput by remember(activeProfileId) { mutableStateOf("") }
    var parentalPinError by remember(activeProfileId) { mutableStateOf<String?>(null) }
    var mergeBackupOnImport by remember { mutableStateOf(false) }
    var switchPinTarget by remember { mutableStateOf<UserProfile?>(null) }
    var switchPinInput by remember { mutableStateOf("") }
    var switchPinError by remember { mutableStateOf<String?>(null) }
    var externalInput by remember(settings.externalUrl) { mutableStateOf(settings.externalUrl) }
    var externalUsernameInput by remember(settings.externalUsername) { mutableStateOf(settings.externalUsername) }
    var externalPasswordInput by remember(settings.externalPassword) { mutableStateOf(settings.externalPassword) }
    var lanUsernameInput by remember(settings.lanUsername) { mutableStateOf(settings.lanUsername) }
    var lanPasswordInput by remember(settings.lanPassword) { mutableStateOf(settings.lanPassword) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var healthInfo by remember { mutableStateOf<ServerHealth?>(null) }
    var testing by remember { mutableStateOf(false) }
    var discoveringServers by remember { mutableStateOf(false) }
    var discoveredServers by remember { mutableStateOf<List<DiscoveredServer>>(emptyList()) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    var latestRelease by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var updateAvailable by remember { mutableStateOf(false) }

    var onDeviceFocused by remember { mutableStateOf(false) }
    var externalFocused by remember { mutableStateOf(false) }
    val lanSharingFocusRequester = remember { FocusRequester() }
    val externalAddressFocusRequester = remember { FocusRequester() }
    val parentalPinFieldActivation = rememberTvTextFieldActivation(isTv)
    val profileNameFieldActivation = rememberTvTextFieldActivation(isTv)
    val lanUsernameFieldActivation = rememberTvTextFieldActivation(isTv)
    val lanPasswordFieldActivation = rememberTvTextFieldActivation(isTv)
    val externalAddressFieldActivation = rememberTvTextFieldActivation(isTv)
    val externalUsernameFieldActivation = rememberTvTextFieldActivation(isTv)
    val externalPasswordFieldActivation = rememberTvTextFieldActivation(isTv)
    val switchPinFieldActivation = rememberTvTextFieldActivation(isTv)

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = app.settings.exportBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                            ?: error("Backup file could not be opened")
                    }
                }.onSuccess {
                    Toast.makeText(context, "Atlas yedeği kaydedildi", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "Yedek dışa aktarılamadı: ${it.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("Backup file could not be opened")
                    }
                    if (mergeBackupOnImport) app.settings.mergeBackupJson(json)
                    else app.settings.restoreBackupJson(json)
                }.onSuccess {
                    val restored = app.settings.getSettings()
                    if (restored.serverMode == ServerMode.ON_DEVICE) {
                        val enableLan = restored.bindLan && restored.hasValidLanCredentials
                        if (restored.bindLan && !enableLan) app.settings.updateBindLan(false)
                        AtlasServerService.start(
                            context,
                            enableLan,
                            restored.localPort,
                            if (enableLan) restored.lanUsername else "",
                            if (enableLan) restored.lanPassword else ""
                        )
                    }
                    Toast.makeText(context, if (mergeBackupOnImport) "Profil verileri cihazlar arasında birleştirildi" else "Profil verileri içe aktarıldı", Toast.LENGTH_SHORT).show()
                    mergeBackupOnImport = false
                }.onFailure {
                    Toast.makeText(context, "Yedek içe aktarılamadı: ${it.message}", Toast.LENGTH_LONG).show()
                    mergeBackupOnImport = false
                }
            }
        } else {
            mergeBackupOnImport = false
        }
    }

    suspend fun runAutoServerDiscovery(autoSelect: Boolean) {
        if (discoveringServers) return
        discoveringServers = true
        testResult = "Ağdaki Anthology / Atlas sunucuları otomatik aranıyor..."
        val found = runCatching {
            app.repository.discoverServers(
                extraCandidates = listOf(externalInput.trim(), settings.externalUrl),
                localPort = settings.localPort,
                username = externalUsernameInput,
                password = externalPasswordInput
            )
        }.getOrDefault(emptyList())
        discoveredServers = found
        if (found.isNotEmpty()) {
            val best = found.first()
            if (autoSelect) {
                externalInput = best.url
                healthInfo = best.health
                app.settings.updateExternalUrl(best.url)
                app.settings.updateExternalCredentials(externalUsernameInput, externalPasswordInput)
                app.repository.updateExternalAuth(best.url, externalUsernameInput, externalPasswordInput)
                testResult = "Otomatik bulundu ve seçildi: ${best.url} • ${best.health.providerCount} Sağlayıcı • ${best.health.liveChannelsCount} Canlı Kanal"
            } else {
                testResult = "${found.size} sunucu bulundu. Seçmek için birine tıklayın."
            }
        } else {
            testResult = "Sunucu bulunamadı. Telefon aynı Wi‑Fi/Tailscale ağında olmalı; misafir ağı yalıtımı veya güvenlik duvarı sunucu portunu engelliyor olabilir. Adresi elle deneyin."
        }
        discoveringServers = false
    }

    fun selectExternalServerMode() {
        scope.launch {
            app.settings.updateServerMode(ServerMode.EXTERNAL)
            AtlasServerService.stop(context)
            runAutoServerDiscovery(autoSelect = true)
        }
    }

    fun toggleHomeSection(sectionId: String, visible: Boolean) {
        val updated = homeSectionOrder.toMutableList()
        if (visible && sectionId !in updated) updated.add(sectionId)
        if (!visible) updated.remove(sectionId)
        scope.launch { app.settings.updateHomeSectionOrder(updated) }
    }

    fun moveHomeSection(sectionId: String, delta: Int) {
        val updated = homeSectionOrder.toMutableList()
        val index = updated.indexOf(sectionId)
        val target = index + delta
        if (index >= 0 && target in updated.indices) {
            val value = updated.removeAt(index)
            updated.add(target, value)
            scope.launch { app.settings.updateHomeSectionOrder(updated) }
        }
    }

    suspend fun restartLocalServer(
        bindLan: Boolean,
        port: Int,
        username: String = settings.lanUsername,
        password: String = settings.lanPassword
    ) {
        val effectiveBindLan = bindLan && isValidLanCredentials(username, password)
        if (bindLan && !effectiveBindLan) app.settings.updateBindLan(false)
        AtlasServerService.start(
            context,
            effectiveBindLan,
            port,
            if (effectiveBindLan) username.trim() else "",
            if (effectiveBindLan) password else ""
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (isTv) 22.dp else 16.dp, vertical = 16.dp)
    ) {
        Text("Ayarlar", color = AtlasColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("profile" to "Profil", "playback" to "Oynatma", "appearance" to "Görünüm", "data" to "Veri", "server" to "Sunucu").forEach { (key, label) ->
                TvChip(label = label, selected = settingsCategory == key, onClick = { settingsCategory = key })
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        if (settingsCategory == "appearance") {
            Surface(
                shape = AtlasShapes.Card,
                color = AtlasColors.Surface,
                border = BorderStroke(1.dp, AtlasColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("Görünüm", color = AtlasColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Ekran temasını ve vurgu rengini seçin.", color = AtlasColors.TextSecondary, fontSize = 13.sp)
                    Text("Tema", color = AtlasColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("dark" to "Koyu", "light" to "Açık").forEach { (mode, label) ->
                            TvChip(
                                label = label,
                                selected = settings.themeMode == mode,
                                onClick = { scope.launch { app.settings.updateThemeMode(mode) } }
                            )
                        }
                    }
                    Text("Renk paleti", color = AtlasColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("coral" to "Mercan", "ocean" to "Okyanus", "forest" to "Orman", "violet" to "Menekşe").forEach { (palette, label) ->
                            TvChip(
                                label = label,
                                selected = settings.colorPalette == palette,
                                onClick = { scope.launch { app.settings.updateColorPalette(palette) } }
                            )
                        }
                    }
                }
            }
        }

        if (settingsCategory == "profile") {
            // Local User Profiles Card
            Surface(
                shape = AtlasShapes.Card,
                color = AtlasColors.Surface,
                border = BorderStroke(1.dp, AtlasColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = AtlasColors.Accent)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text("Kullanıcı Profilleri", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Devam Et, Favori Kanallar ve Son Aramalar profile göre ayrılır.", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        profiles.forEach { prof ->
                            TvChip(
                                label = if (prof.id == activeProfileId) "${prof.name} (Aktif)" else prof.name,
                                selected = prof.id == activeProfileId,
                                onClick = {
                                    scope.launch {
                                        if (app.settings.profileSwitchRequiresPin(prof.id)) {
                                            switchPinTarget = prof
                                            switchPinInput = ""
                                            switchPinError = null
                                        } else {
                                            app.settings.selectProfile(prof.id)
                                        }
                                    }
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("Profil PIN koruması", color = AtlasColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text("Profil değiştirmek için 4–12 haneli PIN iste.", color = AtlasColors.TextSecondary, fontSize = 11.sp)
                        }
                        Text(
                            if (profileProtection.enabled) "Etkin" else "Kapalı",
                            color = if (profileProtection.enabled) AtlasColors.Success else AtlasColors.TextSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                    if (!profileProtection.pinConfigured || profileProtection.enabled) {
                        OutlinedTextField(
                            value = parentalPinInput,
                            readOnly = parentalPinFieldActivation.readOnly,
                            onValueChange = { input -> parentalPinInput = input.filter(Char::isDigit).take(12); parentalPinError = null },
                            label = { Text(if (profileProtection.pinConfigured) "Mevcut PIN" else "Yeni PIN (4–12 hane)") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().then(parentalPinFieldActivation.modifier).tvTextFieldFocusExit(isTv),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AtlasColors.Accent,
                                unfocusedBorderColor = AtlasColors.CardBorder,
                                focusedTextColor = AtlasColors.TextPrimary,
                                unfocusedTextColor = AtlasColors.TextPrimary
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!profileProtection.pinConfigured) {
                                TvPillButton(
                                    text = "PIN Koru",
                                    icon = Icons.Default.Lock,
                                    primary = true,
                                    enabled = parentalPinInput.length >= 4,
                                    onClick = {
                                        scope.launch {
                                            runCatching { app.settings.setProfileParentalPin(activeProfileId, parentalPinInput) }
                                                .onSuccess { parentalPinInput = ""; parentalPinError = null }
                                                .onFailure { parentalPinError = it.message ?: "PIN kaydedilemedi" }
                                        }
                                    }
                                )
                            } else {
                                TvPillButton(
                                    text = "PIN Korumasını Kaldır",
                                    primary = false,
                                    enabled = parentalPinInput.isNotBlank(),
                                    onClick = {
                                        scope.launch {
                                            runCatching { app.settings.clearProfileParentalPin(activeProfileId, parentalPinInput) }
                                                .onSuccess { parentalPinInput = ""; parentalPinError = null }
                                                .onFailure { parentalPinError = it.message ?: "PIN doğrulanamadı" }
                                        }
                                    }
                                )
                            }
                        }
                    }
                    if (parentalPinError != null) Text(parentalPinError.orEmpty(), color = AtlasColors.Sky, fontSize = 11.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("Yetişkin içeriklerine izin ver", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                            Text("Etkinleştirmek veya kapatmak için profil PIN'i gerekir.", color = AtlasColors.TextSecondary, fontSize = 11.sp)
                        }
                        Switch(
                            checked = profileProtection.adultContentAllowed,
                            enabled = profileProtection.enabled && profileProtection.pinConfigured,
                            onCheckedChange = { allowed ->
                                scope.launch {
                                    if (app.settings.verifyProfilePin(activeProfileId, parentalPinInput)) {
                                        app.settings.updateAdultContentAllowed(allowed)
                                        parentalPinInput = ""
                                        parentalPinError = null
                                    } else {
                                        parentalPinError = "Yetişkin içerik ayarı için doğru PIN'i girin."
                                    }
                                }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = AtlasColors.Accent)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("İzin verilen yaş derecelendirmesi", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    Text("TMDB ABD yaş sınıflandırması; derecelendirme bulunmayan başlıklar için ayrı politika uygulanır.", color = AtlasColors.TextSecondary, fontSize = 11.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(7, 10, 13, 16, 18).forEach { age ->
                            TvChip(
                                label = "$age+",
                                selected = profileProtection.maximumAge == age,
                                enabled = profileProtection.enabled && profileProtection.pinConfigured,
                                onClick = {
                                    scope.launch {
                                        if (profileProtection.pinConfigured && app.settings.verifyProfilePin(activeProfileId, parentalPinInput)) {
                                            app.settings.updateMaximumAge(age)
                                            parentalPinInput = ""
                                            parentalPinError = null
                                        } else parentalPinError = "Yaş derecelendirmesini değiştirmek için profil PIN'ini girin."
                                    }
                                }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Text("Derecelendirilmemiş içeriklere izin ver", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                            Text("Kapalı olduğunda yaş derecelendirmesi bulunmayan başlıklar engellenir.", color = AtlasColors.TextSecondary, fontSize = 11.sp)
                        }
                        Switch(
                            checked = profileProtection.allowUnrated,
                            enabled = profileProtection.enabled && profileProtection.pinConfigured,
                            onCheckedChange = { allowed ->
                                scope.launch {
                                    if (app.settings.verifyProfilePin(activeProfileId, parentalPinInput)) {
                                        app.settings.updateAllowUnrated(allowed)
                                        parentalPinInput = ""
                                        parentalPinError = null
                                    } else parentalPinError = "Bu ayarı değiştirmek için profil PIN'ini girin."
                                }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = AtlasColors.Accent)
                        )
                    }
                    if (!profileProtection.enabled) Text("Yetişkin içeriği ve yaş sınırlarını yönetmek için önce PIN korumasını etkinleştirin.", color = AtlasColors.TextSecondary, fontSize = 11.sp)
                    if (profiles.size < 6) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newProfileInput,
                                readOnly = profileNameFieldActivation.readOnly,
                                onValueChange = { newProfileInput = it },
                                label = { Text("Yeni Profil Adı") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AtlasColors.Accent,
                                    unfocusedBorderColor = AtlasColors.CardBorder,
                                    focusedTextColor = AtlasColors.TextPrimary,
                                    unfocusedTextColor = AtlasColors.TextPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .then(profileNameFieldActivation.modifier)
                                    .onPreviewKeyEvent { ev ->
                                        if (isTv && ev.type == KeyEventType.KeyDown) {
                                            when (ev.key) {
                                                Key.DirectionDown, Key.Escape, Key.Back -> {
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
                            TvPillButton(
                                text = "Ekle",
                                icon = Icons.Default.PersonAdd,
                                primary = true,
                                enabled = newProfileInput.trim().isNotEmpty(),
                                onClick = {
                                    val name = newProfileInput.trim()
                                    if (name.isNotEmpty()) {
                                        scope.launch {
                                            app.settings.addProfile(name)
                                            newProfileInput = ""
                                            Toast.makeText(context, "Profil oluşturuldu. Geçiş için profil adını seçin.", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            )
                        }
                    }
                    if (activeProfileId != "default") {
                        Spacer(modifier = Modifier.height(8.dp))
                        TvPillButton(
                            text = "Aktif Profili Sil",
                            icon = Icons.Default.DeleteOutline,
                            primary = false,
                            onClick = { scope.launch { app.settings.deleteProfile(activeProfileId) } }
                        )
                    }
                }
            }

        }

        if (settingsCategory == "playback") {
            Surface(
                shape = AtlasShapes.Card,
                color = AtlasColors.Surface,
                border = BorderStroke(1.dp, AtlasColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Sonraki bölümü otomatik oynat", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        Text("Bölüm bittiğinde geri sayım gösterip sıradaki bölümü başlatır.", color = AtlasColors.TextSecondary, fontSize = 11.sp)
                    }
                    Switch(
                        checked = playbackPreferences.autoPlayNextEpisode,
                        onCheckedChange = { enabled -> scope.launch { app.settings.updateAutoPlayNextEpisode(enabled) } },
                        colors = SwitchDefaults.colors(checkedTrackColor = AtlasColors.Accent)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                shape = AtlasShapes.Card,
                color = AtlasColors.Surface,
                border = BorderStroke(1.dp, AtlasColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text("Altyazı Görünümü", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Metin boyutu: ${(playbackPreferences.captionScale * 100).toInt()}%", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                    Slider(
                        value = playbackPreferences.captionScale,
                        onValueChange = { value -> scope.launch { app.settings.updateCaptionScale(value) } },
                        valueRange = 0.75f..1.5f,
                        steps = 2
                    )
                    Text("Dikey konum", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                    Slider(
                        value = playbackPreferences.captionBottomPadding,
                        onValueChange = { value -> scope.launch { app.settings.updateCaptionBottomPadding(value) } },
                        valueRange = 0.02f..0.25f
                    )
                    Text("Yazı rengi", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("WHITE" to "Beyaz", "YELLOW" to "Sarı", "CYAN" to "Camgöbeği").forEach { (color, label) ->
                            TvChip(label = label, selected = playbackPreferences.captionColor == color,
                                onClick = { scope.launch { app.settings.updateCaptionColor(color) } })
                        }
                    }
                    Text("Kontur", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("NONE" to "Yok", "SHADOW" to "Gölge", "OUTLINE" to "Kontur").forEach { (outline, label) ->
                            TvChip(label = label, selected = playbackPreferences.captionOutline == outline,
                                onClick = { scope.launch { app.settings.updateCaptionOutline(outline) } })
                        }
                    }
                    Text("Arka plan", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SHADOW" to "Saydam", "DARK" to "Koyu zemin", "BOX" to "Siyah kutu").forEach { (mode, label) ->
                            TvChip(
                                label = label,
                                selected = playbackPreferences.captionBackground == mode,
                                onClick = { scope.launch { app.settings.updateCaptionBackground(mode) } }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Surface(
                shape = AtlasShapes.Card,
                color = AtlasColors.Surface,
                border = BorderStroke(1.dp, AtlasColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text("Ana Sayfa Bölümleri", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Bölümleri gizleyin veya oklarla sıralarını değiştirin.", color = AtlasColors.TextSecondary, fontSize = 11.sp)
                    val labels = mapOf(
                        "library" to "Kitaplığım",
                        "trending" to "Haftanın Trendleri",
                        "popular_movies" to "Popüler Filmler",
                        "popular_series" to "Popüler Diziler",
                        "popular_anime" to "Popüler Animeler",
                        "top_movies" to "En Yüksek Puanlı Filmler",
                        "top_series" to "En Yüksek Puanlı Diziler"
                    )
                    HOME_SECTION_IDS.forEach { sectionId ->
                        val visible = sectionId in homeSectionOrder
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Switch(
                                checked = visible,
                                onCheckedChange = { toggleHomeSection(sectionId, it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = AtlasColors.Accent)
                            )
                            Text(labels[sectionId].orEmpty(), color = AtlasColors.TextPrimary, modifier = Modifier.weight(1f), fontSize = 13.sp)
                            if (visible) {
                                val idx = homeSectionOrder.indexOf(sectionId)
                                if (idx > 0) TvIconButton(Icons.Default.ArrowUpward, "Yukarı taşı", { moveHomeSection(sectionId, -1) }, size = 34.dp, iconSize = 16.dp)
                                if (idx < homeSectionOrder.lastIndex) TvIconButton(Icons.Default.ArrowDownward, "Aşağı taşı", { moveHomeSection(sectionId, 1) }, size = 34.dp, iconSize = 16.dp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

        }

        if (settingsCategory == "data") {
            if (epgReminders.isNotEmpty()) {
                Surface(
                    shape = AtlasShapes.Card,
                    color = AtlasColors.Surface,
                    border = BorderStroke(1.dp, AtlasColors.CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text("Program Hatırlatmaları", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        epgReminders.forEach { reminder ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(reminder.startUnix * 1000L))
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(reminder.programmeTitle, color = AtlasColors.TextPrimary, fontSize = 13.sp, maxLines = 1)
                                    Text("${reminder.channelName} • $time", color = AtlasColors.TextSecondary, fontSize = 11.sp)
                                }
                                TvPillButton(
                                    text = "Kaldır",
                                    icon = Icons.Default.DeleteOutline,
                                    primary = false,
                                    onClick = { scope.launch { app.settings.removeEPGReminder(reminder.id) } }
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            Surface(
                shape = AtlasShapes.Card,
                color = AtlasColors.Surface,
                border = BorderStroke(1.dp, AtlasColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text("Profilleri Yedekle", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Yedeği başka cihazda birleştirerek izleme verilerini taşıyın. Favoriler ve geçmiş birleştirilir, izleme konumunda en ileri ilerleme korunur; içe aktarılan oynatma tercihleri uygulanır. İndirmeler ve LAN parolası yedeğe eklenmez.",
                        color = AtlasColors.TextSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TvPillButton(
                            text = "Yedek Dışa Aktar",
                            icon = Icons.Default.Save,
                            primary = true,
                            onClick = { exportBackupLauncher.launch("atlas-backup.json") }
                        )
                        TvPillButton(
                            text = "Yedekten Geri Yükle",
                            icon = Icons.Default.Download,
                            primary = false,
                            onClick = {
                                mergeBackupOnImport = false
                                importBackupLauncher.launch(arrayOf("application/json", "text/*"))
                            }
                        )
                        TvPillButton(
                            text = "Cihazlar Arası Birleştir",
                            icon = Icons.Default.Cloud,
                            primary = false,
                            onClick = {
                                mergeBackupOnImport = true
                                importBackupLauncher.launch(arrayOf("application/json", "text/*"))
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

        }

        if (settingsCategory == "server") {
            // Option 1: On-Device Server
            Surface(
                shape = AtlasShapes.Card,
                color = if (onDeviceFocused) AtlasColors.SurfaceVariant else AtlasColors.Surface,
                border = when {
                    onDeviceFocused -> BorderStroke(2.5.dp, AtlasColors.Accent)
                    settings.serverMode == ServerMode.ON_DEVICE -> BorderStroke(2.dp, AtlasColors.Accent)
                    else -> BorderStroke(1.dp, AtlasColors.CardBorder)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AtlasShapes.Card)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { onDeviceFocused = it.isFocused }
                            .onPreviewKeyEvent { event ->
                                if (isTv && settings.serverMode == ServerMode.ON_DEVICE &&
                                    event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown
                                ) {
                                    runCatching { lanSharingFocusRequester.requestFocus() }.isSuccess
                                } else false
                            }
                            .tvClickable(role = Role.RadioButton) {
                                scope.launch {
                                    app.settings.updateServerMode(ServerMode.ON_DEVICE)
                                    restartLocalServer(settings.bindLan, settings.localPort)
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.serverMode == ServerMode.ON_DEVICE,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = AtlasColors.Accent)
                        )
                        Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = AtlasColors.Sky)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Cihaz Üzerinde Çalıştır (On-Device)", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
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
                                Text("Yerel Ağda Paylaş (LAN 0.0.0.0)", color = AtlasColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text("Diğer cihazların (Kodi / TV) bu telefona bağlanmasına izin ver", color = AtlasColors.TextSecondary, fontSize = 11.sp)
                            }
                            Switch(
                                modifier = Modifier.focusRequester(lanSharingFocusRequester),
                                checked = settings.bindLan,
                                onCheckedChange = { checked ->
                                    if (checked && !settings.hasValidLanCredentials) {
                                        Toast.makeText(context, "Önce geçerli bir LAN kullanıcı adı ve parolası kaydedin", Toast.LENGTH_LONG).show()
                                    } else {
                                        scope.launch {
                                            app.settings.updateBindLan(checked)
                                            restartLocalServer(checked, settings.localPort)
                                        }
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = AtlasColors.Accent)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text("LAN Erişim Bilgileri", color = AtlasColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        OutlinedTextField(
                            value = lanUsernameInput,
                            readOnly = lanUsernameFieldActivation.readOnly,
                            onValueChange = { lanUsernameInput = it.take(64) },
                            label = { Text("Kullanıcı adı") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth().then(lanUsernameFieldActivation.modifier).tvTextFieldFocusExit(isTv)
                        )
                        OutlinedTextField(
                            value = lanPasswordInput,
                            readOnly = lanPasswordFieldActivation.readOnly,
                            onValueChange = { lanPasswordInput = it.take(128) },
                            label = { Text("Parola (en az 8 karakter)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                            modifier = Modifier.fillMaxWidth().then(lanPasswordFieldActivation.modifier).tvTextFieldFocusExit(isTv)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        TvPillButton(
                            text = "LAN bilgilerini kaydet",
                            icon = Icons.Default.Save,
                            onClick = {
                                if (!isValidLanCredentials(lanUsernameInput, lanPasswordInput)) {
                                    Toast.makeText(
                                        context,
                                        "Kullanıcı adı 1–64 harf/rakam/nokta/alt çizgi/tire; parola 8–128 karakter olmalı",
                                        Toast.LENGTH_LONG
                                    ).show()
                                } else {
                                    scope.launch {
                                        runCatching {
                                            app.settings.updateLanCredentials(lanUsernameInput, lanPasswordInput)
                                            restartLocalServer(
                                                settings.bindLan,
                                                settings.localPort,
                                                lanUsernameInput.trim(),
                                                lanPasswordInput
                                            )
                                        }.onSuccess {
                                            Toast.makeText(context, "LAN erişim bilgileri kaydedildi", Toast.LENGTH_SHORT).show()
                                        }.onFailure {
                                            Toast.makeText(context, "LAN bilgileri kaydedilemedi: ${it.message}", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            }
                        )
                        Text(
                            if (settings.bindLan) {
                                "Bu kullanıcı adı ve parola Kodi/VLC gibi istemcilerde kullanılacak. HTTP Basic parola aktarımını şifrelemez; yalnızca güvendiğiniz ağlarda paylaşın."
                            } else {
                                "LAN paylaşımını açmadan önce bir kullanıcı adı ve en az 8 karakterli parola kaydedin."
                            },
                            color = AtlasColors.TextSecondary,
                            fontSize = 11.sp
                        )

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

            Spacer(modifier = Modifier.height(16.dp))

            // Option 2: External Server
            Surface(
                shape = AtlasShapes.Card,
                color = if (externalFocused) AtlasColors.SurfaceVariant else AtlasColors.Surface,
                border = when {
                    externalFocused -> BorderStroke(2.5.dp, AtlasColors.Accent)
                    settings.serverMode == ServerMode.EXTERNAL -> BorderStroke(2.dp, AtlasColors.Accent)
                    else -> BorderStroke(1.dp, AtlasColors.CardBorder)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(AtlasShapes.Card)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { externalFocused = it.isFocused }
                            .onPreviewKeyEvent { event ->
                                if (isTv && event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                                    runCatching { externalAddressFocusRequester.requestFocus() }.isSuccess
                                } else false
                            }
                            .tvClickable(role = Role.RadioButton, onClick = { selectExternalServerMode() }),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.serverMode == ServerMode.EXTERNAL,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = AtlasColors.Accent)
                        )
                        Icon(Icons.Default.Cloud, contentDescription = null, tint = AtlasColors.AccentGold)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Harici Sunucuya Bağlan", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Debian ev sunucusu veya Tailscale üzerinden uzak Anthology sunucusu.", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = externalInput,
                        readOnly = externalAddressFieldActivation.readOnly,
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
                            focusedTextColor = AtlasColors.TextPrimary,
                            unfocusedTextColor = AtlasColors.TextPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(externalAddressFocusRequester)
                            .then(externalAddressFieldActivation.modifier)
                            .tvTextFieldFocusExit(isTv)
                            .onPreviewKeyEvent { ev ->
                                if (isTv && ev.type == KeyEventType.KeyDown) {
                                    when (ev.key) {
                                        Key.DirectionDown, Key.Escape, Key.Back -> {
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
                    OutlinedTextField(
                        value = externalUsernameInput,
                        readOnly = externalUsernameFieldActivation.readOnly,
                        onValueChange = { externalUsernameInput = it.take(128) },
                        label = { Text("Kullanıcı Adı (isteğe bağlı)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth().then(externalUsernameFieldActivation.modifier).tvTextFieldFocusExit(isTv),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AtlasColors.Accent,
                            unfocusedBorderColor = AtlasColors.CardBorder,
                            focusedTextColor = AtlasColors.TextPrimary,
                            unfocusedTextColor = AtlasColors.TextPrimary
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = externalPasswordInput,
                        readOnly = externalPasswordFieldActivation.readOnly,
                        onValueChange = { externalPasswordInput = it.take(256) },
                        label = { Text("Parola (isteğe bağlı)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth().then(externalPasswordFieldActivation.modifier).tvTextFieldFocusExit(isTv),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AtlasColors.Accent,
                            unfocusedBorderColor = AtlasColors.CardBorder,
                            focusedTextColor = AtlasColors.TextPrimary,
                            unfocusedTextColor = AtlasColors.TextPrimary
                        )
                    )
                    Text(
                        "Kimlik bilgileri yalnızca bu sunucu adresine gönderilir. HTTP bağlantısında şifrelenmez; dış ağlarda HTTPS kullanın.",
                        color = AtlasColors.TextSecondary,
                        fontSize = 11.sp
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

                    if (discoveringServers) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = AtlasColors.Accent
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Yerel ağ (LAN) ve Tailscale taranıyor...", color = AtlasColors.Sky, fontSize = 12.sp)
                        }
                    }

                    if (discoveredServers.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Bulunan Sunucular", color = AtlasColors.Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            discoveredServers.forEach { srv ->
                                val shortUrl = srv.url.removePrefix("http://").removePrefix("https://")
                                TvChip(
                                    label = "$shortUrl (${srv.health.liveChannelsCount} Kanal)",
                                    selected = externalInput.trim().equals(srv.url, ignoreCase = true),
                                    onClick = {
                                        externalInput = srv.url
                                        healthInfo = srv.health
                                        scope.launch {
                                            app.settings.updateExternalUrl(srv.url)
                                            app.settings.updateServerMode(ServerMode.EXTERNAL)
                                            AtlasServerService.stop(context)
                                            testResult = "Seçildi: ${srv.url} • ${srv.health.providerCount} Sağlayıcı • ${srv.health.liveChannelsCount} Canlı Kanal"
                                        }
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TvPillButton(
                            text = "Kaydet ve Kullan",
                            icon = Icons.Default.Save,
                            primary = true,
                            onClick = {
                                scope.launch {
                                    app.settings.updateExternalUrl(externalInput)
                                    app.settings.updateExternalCredentials(externalUsernameInput, externalPasswordInput)
                                    app.repository.updateExternalAuth(externalInput, externalUsernameInput, externalPasswordInput)
                                    app.settings.updateServerMode(ServerMode.EXTERNAL)
                                    AtlasServerService.stop(context)
                                    testResult = "Harici sunucu kaydedildi."
                                }
                            }
                        )
                        TvPillButton(
                            text = if (discoveringServers) "Aranıyor..." else "Otomatik Ara",
                            icon = Icons.Default.Search,
                            primary = false,
                            enabled = !discoveringServers,
                            onClick = { scope.launch { runAutoServerDiscovery(autoSelect = true) } }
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
                                        app.repository.updateExternalAuth(externalInput, externalUsernameInput, externalPasswordInput)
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
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = testResult.orEmpty(),
                    color = if (healthInfo != null && testResult?.startsWith("Bağlantı Başarılı") == true) AtlasColors.Success else AtlasColors.Sky,
                    fontSize = 13.sp
                )
            }

        }

        if (settingsCategory == "data") {
            Spacer(modifier = Modifier.height(16.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                TvPillButton(
                    text = if (checkingUpdate) "Kontrol Ediliyor..." else "Güncellemeleri Kontrol Et",
                    icon = Icons.Default.SystemUpdate,
                    primary = false,
                    enabled = !checkingUpdate,
                    onClick = {
                        scope.launch {
                            checkingUpdate = true
                            updateMessage = null
                            val rel = runCatching { app.repository.checkLatestRelease() }.getOrNull()
                            latestRelease = rel
                            if (rel == null) {
                                updateAvailable = false
                                updateMessage = "GitHub sürüm bilgisi alınamadı."
                            } else {
                                val currentVer = BuildConfig.VERSION_NAME.substringBefore("-")
                                val newer = isNewerSemver(rel.versionName, currentVer)
                                updateAvailable = newer
                                updateMessage = if (newer) {
                                    "Yeni sürüm bulundu: ${rel.tagName} (Mevcut: v$currentVer)"
                                } else {
                                    "Güncelsiniz • Mevcut: v$currentVer (Son sürüm: ${rel.tagName})"
                                }
                            }
                            checkingUpdate = false
                        }
                    }
                )
            }

            if (updateMessage != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = updateMessage.orEmpty(),
                    color = if (updateAvailable) AtlasColors.Accent else AtlasColors.Sky,
                    fontSize = 13.sp,
                    fontWeight = if (updateAvailable) FontWeight.SemiBold else FontWeight.Normal
                )
                if (updateAvailable && latestRelease != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    TvPillButton(
                        text = "${latestRelease!!.tagName} APK İndir",
                        icon = Icons.Default.Download,
                        primary = true,
                        onClick = {
                            val url = latestRelease!!.apkDownloadUrl
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }.onFailure {
                                Toast.makeText(context, "Tarayıcı açılamadı", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("Atlas v${BuildConfig.VERSION_NAME} • app.atlas.tv", color = AtlasColors.TextSecondary, fontSize = 12.sp)
    }

    switchPinTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { switchPinTarget = null },
            title = { Text("PIN ile profil değiştir") },
            text = {
                Column {
                    Text("${target.name} profiline geçmek için mevcut profilin veya hedef profilin PIN'ini girin.")
                    if (switchPinError != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(switchPinError.orEmpty(), color = AtlasColors.Error, fontSize = 12.sp)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = switchPinInput,
                        readOnly = switchPinFieldActivation.readOnly,
                        onValueChange = { switchPinInput = it.filter(Char::isDigit).take(12) },
                        label = { Text("PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.then(switchPinFieldActivation.modifier).tvTextFieldFocusExit(isTv)
                    )
                }
            },
            confirmButton = {
                TvPillButton(
                    text = "Değiştir",
                    primary = true,
                    enabled = switchPinInput.length >= 4,
                    onClick = {
                        scope.launch {
                            runCatching { app.settings.selectProfile(target.id, switchPinInput) }
                                .onSuccess { switchPinTarget = null; switchPinInput = ""; switchPinError = null }
                                .onFailure { switchPinError = "PIN yanlış. Tekrar deneyin." }
                        }
                    }
                )
            },
            dismissButton = {
                TvPillButton(text = "İptal", primary = false, onClick = { switchPinTarget = null })
            }
        )
    }
}

private fun isNewerSemver(remote: String, current: String): Boolean {
    val rParts = remote.trim().removePrefix("v").removePrefix("V").split(".").map { it.toIntOrNull() ?: 0 }
    val cParts = current.trim().removePrefix("v").removePrefix("V").split(".").map { it.toIntOrNull() ?: 0 }
    val maxLen = maxOf(rParts.size, cParts.size)
    for (i in 0 until maxLen) {
        val r = rParts.getOrElse(i) { 0 }
        val c = cParts.getOrElse(i) { 0 }
        if (r > c) return true
        if (r < c) return false
    }
    return false
}
