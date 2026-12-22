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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import app.atlas.tv.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import app.atlas.tv.data.AppReleaseInfo
import app.atlas.tv.data.DiscoveredServer
import app.atlas.tv.data.ServerHealth
import app.atlas.tv.data.ServerMode
import app.atlas.tv.data.AtlasSettings
import app.atlas.tv.data.HOME_SECTION_IDS
import app.atlas.tv.data.PlaybackPreferences
import java.text.DateFormat
import java.util.Date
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
fun SettingsScreen(
    isTv: Boolean = false,
    onOpenServerConsole: () -> Unit = {},
    onOpenRemoteServerTools: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = AtlasApp.instance
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val settings by app.settings.settingsFlow.collectAsState(initial = AtlasSettings())
    val playbackPreferences by app.settings.playbackPreferencesFlow.collectAsState(initial = PlaybackPreferences())
    val epgReminders by app.settings.epgRemindersFlow.collectAsState(initial = emptyList())
    val homeSectionOrder by app.settings.homeSectionOrderFlow.collectAsState(initial = HOME_SECTION_IDS)
    val hiddenLiveCategories by app.settings.hiddenLiveCategoriesFlow.collectAsState(initial = emptySet())

    var settingsCategory by remember { mutableStateOf("playback") }
    var liveCategories by remember { mutableStateOf<List<String>>(emptyList()) }
    var liveCategoriesLoading by remember { mutableStateOf(false) }
    var liveCategoriesError by remember { mutableStateOf<String?>(null) }
    var externalInput by remember(settings.externalUrl) { mutableStateOf(settings.externalUrl) }
    var externalUsernameInput by remember(settings.externalUsername) { mutableStateOf(settings.externalUsername) }
    var externalPasswordInput by remember(settings.externalPassword) { mutableStateOf(settings.externalPassword) }
    var externalAdminTokenInput by remember(settings.externalAdminToken) { mutableStateOf(settings.externalAdminToken) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var healthInfo by remember { mutableStateOf<ServerHealth?>(null) }
    var testing by remember { mutableStateOf(false) }
    var discoveringServers by remember { mutableStateOf(false) }
    var discoveredServers by remember { mutableStateOf<List<DiscoveredServer>>(emptyList()) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateMessage by remember { mutableStateOf<String?>(null) }
    var latestRelease by remember { mutableStateOf<AppReleaseInfo?>(null) }
    var updateAvailable by remember { mutableStateOf(false) }

    var externalFocused by remember { mutableStateOf(false) }
    val externalAddressFocusRequester = remember { FocusRequester() }
    val lanUsernameFieldActivation = rememberTvTextFieldActivation(isTv)
    val lanPasswordFieldActivation = rememberTvTextFieldActivation(isTv)
    val externalAddressFieldActivation = rememberTvTextFieldActivation(isTv)
    val externalUsernameFieldActivation = rememberTvTextFieldActivation(isTv)
    val externalPasswordFieldActivation = rememberTvTextFieldActivation(isTv)

    LaunchedEffect(settingsCategory) {
        if (settingsCategory == "live" && liveCategories.isEmpty()) {
            liveCategoriesLoading = true
            liveCategoriesError = null
            val result = runCatching {
                app.repository.getLiveChannels().map { it.cleanGroup.trim() }
                    .filter { it.isNotBlank() }.distinct().sortedBy { it.lowercase() }
            }
            liveCategories = result.getOrDefault(emptyList())
            liveCategoriesError = result.exceptionOrNull()?.message
            liveCategoriesLoading = false
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = app.settings.exportBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                            ?: error("Yedek dosyası açılamadı")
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
                            ?: error("Yedek dosyası açılamadı")
                    }
                    app.settings.restoreBackupJson(json)
                }.onSuccess {
                    Toast.makeText(context, "Uygulama verileri yedekten geri yüklendi", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, "Yedek içe aktarılamadı: ${it.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    suspend fun runAutoServerDiscovery(autoSelect: Boolean) {
        if (discoveringServers) return
        discoveringServers = true
        testResult = "Ağdaki Atlas sunucuları otomatik aranıyor..."
        val found = runCatching {
            app.repository.discoverServers(
                extraCandidates = listOf(externalInput.trim(), settings.externalUrl),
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
                app.settings.updateExternalCredentials(externalUsernameInput, externalPasswordInput, externalAdminTokenInput)
                app.repository.updateExternalAuth(best.url, externalUsernameInput, externalPasswordInput, externalAdminTokenInput)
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


    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (isTv) 26.dp else 20.dp, vertical = 20.dp)
    ) {
        Text("Ayarlar", color = AtlasColors.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            listOf("playback" to "Oynatma", "appearance" to "Görünüm", "data" to "Veri", "live" to "Canlı TV", "server" to "Sunucu").forEach { (key, label) ->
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
                    Text(if (settings.appLanguage == "tr") "Ekran temasını ve vurgu rengini seçin." else "Choose the display theme and accent color.", color = AtlasColors.TextSecondary, fontSize = 13.sp)
                    Text(if (settings.appLanguage == "tr") "Uygulama dili" else "App language", color = AtlasColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("tr" to "Türkçe", "en" to "English").forEach { (language, label) ->
                            TvChip(label = label, selected = settings.appLanguage == language, onClick = { scope.launch { app.settings.updateAppLanguage(language) } })
                        }
                    }
                    Text(if (settings.appLanguage == "tr") "Tema" else "Theme", color = AtlasColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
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

        if (settingsCategory == "live") {
            Surface(
                shape = AtlasShapes.Card,
                color = AtlasColors.Surface,
                border = BorderStroke(1.dp, AtlasColors.CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("TV kanal kategorileri", color = AtlasColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Gizlediğiniz kategoriler Canlı TV listesinden ve program rehberinden kaldırılır. Buradan istediğiniz zaman yeniden görünür yapabilirsiniz.", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                    when {
                        liveCategoriesLoading -> CircularProgressIndicator(color = AtlasColors.Accent)
                        liveCategoriesError != null -> {
                            Text("Kategoriler yüklenemedi: ${liveCategoriesError}", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                            TvPillButton(text = "Tekrar Dene", icon = Icons.Default.NetworkCheck, primary = true, onClick = {
                                liveCategories = emptyList()
                                liveCategoriesError = null
                                liveCategoriesLoading = true
                                scope.launch {
                                    val result = runCatching {
                                        app.repository.getLiveChannels().map { it.cleanGroup.trim() }.filter { it.isNotBlank() }.distinct().sortedBy { it.lowercase() }
                                    }
                                    liveCategories = result.getOrDefault(emptyList())
                                    liveCategoriesError = result.exceptionOrNull()?.message
                                    liveCategoriesLoading = false
                                }
                            })
                        }
                        liveCategories.isEmpty() -> Text("Sunucuda kanal kategorisi bulunamadı.", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                        else -> liveCategories.forEach { category ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(category, color = AtlasColors.TextPrimary, fontSize = 14.sp)
                                    Text(if (category in hiddenLiveCategories) "Gizli" else "Gösteriliyor", color = AtlasColors.TextSecondary, fontSize = 11.sp)
                                }
                                Switch(
                                    checked = category !in hiddenLiveCategories,
                                    onCheckedChange = { visible -> scope.launch { app.settings.setLiveCategoryHidden(category, hidden = !visible) } },
                                    colors = SwitchDefaults.colors(checkedTrackColor = AtlasColors.Accent)
                                )
                            }
                        }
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
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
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
                Column(modifier = Modifier.padding(20.dp)) {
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
                Column(modifier = Modifier.padding(20.dp)) {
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
                    Column(modifier = Modifier.padding(20.dp)) {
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
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("Uygulama Verilerini Yedekle", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "İzleme tercihlerinizi ve uygulama verilerinizi dışa aktarın veya daha sonra geri yükleyin. İndirmeler, yerel altyazı dosyaları ve sunucu parolaları yedeğe eklenmez.",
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
                                            importBackupLauncher.launch(arrayOf("application/json", "text/*"))
                            }
                        )

                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

        }

        if (settingsCategory == "server") {
            Surface(
                shape = AtlasShapes.Card,
                color = AtlasColors.Surface,
                border = BorderStroke(1.dp, AtlasColors.CardBorder),
                modifier = Modifier.fillMaxWidth().clip(AtlasShapes.Card)
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text("Sunucu Yönetim Merkezi", color = AtlasColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Sunucu API özelliklerini bu uygulamanın araçlarıyla yönetin. Gelişmiş ayarlar ve sunucu cihazına özgü seçenekler için sunucu arayüzünü açın.",
                        color = AtlasColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TvPillButton(
                            text = "Sunucu Araçları",
                            icon = Icons.Default.NetworkCheck,
                            primary = true,
                            onClick = onOpenRemoteServerTools
                        )
                        TvPillButton(
                            text = "Gelişmiş Sunucu Arayüzü",
                            icon = Icons.Default.Cloud,
                            primary = false,
                            onClick = onOpenServerConsole
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))

            // Embedded on-device server
            Surface(
                shape = AtlasShapes.Card,
                color = AtlasColors.Surface,
                border = BorderStroke(if (settings.serverMode == ServerMode.ON_DEVICE) 2.dp else 1.dp, if (settings.serverMode == ServerMode.ON_DEVICE) AtlasColors.Accent else AtlasColors.CardBorder),
                modifier = Modifier.fillMaxWidth().clip(AtlasShapes.Card)
            ) {
                Column(Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().tvClickable(role = Role.Button, onClick = {
                            scope.launch {
                                app.settings.updateServerMode(ServerMode.ON_DEVICE)
                                testResult = "Cihaz içi Atlas sunucusu başlatılıyor…"
                            }
                        }),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Cloud, contentDescription = null, tint = AtlasColors.AccentGold)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (settings.appLanguage == "tr") "Yerel sunucu" else "On-device server", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(if (settings.appLanguage == "tr") "Atlas sunucusunu bu cihazda çalıştır ve uygulamayı yerel sunucuya bağla." else "Run Atlas Server on this device and connect the app to it.", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                        }
                        Switch(
                            checked = settings.serverMode == ServerMode.ON_DEVICE,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    app.settings.updateServerMode(if (enabled) ServerMode.ON_DEVICE else ServerMode.EXTERNAL)
                                    testResult = if (enabled) "Cihaz içi Atlas sunucusu başlatılıyor…" else "Harici sunucu seçildi."
                                }
                            }
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Yerel adres: http://127.0.0.1:${settings.localPort} • Sunucu uygulama verileri içinde çalışır.", color = AtlasColors.TextSecondary, fontSize = 11.sp)
                }
            }
            Spacer(Modifier.height(14.dp))

            // External server connection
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
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { externalFocused = it.isFocused }
                            .onPreviewKeyEvent { event ->
                                if (isTv && event.type == KeyEventType.KeyDown && event.key == Key.DirectionDown) {
                                    runCatching { externalAddressFocusRequester.requestFocus() }.isSuccess
                                } else false
                            }
                            .tvClickable(role = Role.Button, onClick = { selectExternalServerMode() }),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Cloud, contentDescription = null, tint = AtlasColors.AccentGold)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Harici Sunucuya Bağlan", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("Atlas Sunucusu cihazınızın Wi‑Fi, Ethernet veya Tailscale adresi.", color = AtlasColors.TextSecondary, fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = externalInput,
                        readOnly = externalAddressFieldActivation.readOnly,
                        onValueChange = { externalInput = it },
                        label = { Text("Sunucu Adresi") },
                        placeholder = { Text("http://127.0.0.1:8085") },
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
                        label = { Text("Kullanıcı adı (isteğe bağlı)") },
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
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = externalAdminTokenInput,
                        onValueChange = { externalAdminTokenInput = it.take(1024) },
                        label = { Text("Yönetici API anahtarı (isteğe bağlı)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth().tvTextFieldFocusExit(isTv),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AtlasColors.Accent,
                            unfocusedBorderColor = AtlasColors.CardBorder,
                            focusedTextColor = AtlasColors.TextPrimary,
                            unfocusedTextColor = AtlasColors.TextPrimary
                        )
                    )
                    Text(
                        "Anahtar bu cihazda saklanır ve yalnızca seçili sunucuya X-Atlas-Token başlığıyla gönderilir. Anahtar, sunucuda tanımlı yönetici izinlerini verir. Güvenilmeyen ağlarda HTTPS kullanın.",
                        color = AtlasColors.TextSecondary,
                        fontSize = 11.sp
                    )
                    Text(
                        "Kimlik bilgileri yalnızca bu sunucuya gönderilir. HTTP trafiği şifrelenmez; güvenilmeyen ağlarda HTTPS kullanın.",
                        color = AtlasColors.TextSecondary,
                        fontSize = 11.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))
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
                                    app.settings.updateExternalCredentials(externalUsernameInput, externalPasswordInput, externalAdminTokenInput)
                                    app.repository.updateExternalAuth(externalInput, externalUsernameInput, externalPasswordInput, externalAdminTokenInput)
                                    app.settings.updateServerMode(ServerMode.EXTERNAL)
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
                                        app.repository.updateExternalAuth(externalInput, externalUsernameInput, externalPasswordInput, externalAdminTokenInput)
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
