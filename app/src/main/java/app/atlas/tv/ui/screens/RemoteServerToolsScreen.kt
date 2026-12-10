package app.atlas.tv.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atlas.tv.AtlasApp
import app.atlas.tv.ui.components.TvPillButton
import app.atlas.tv.ui.components.TvChip
import app.atlas.tv.ui.theme.AtlasColors
import app.atlas.tv.ui.theme.AtlasShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun RemoteServerToolsScreen(onBack: () -> Unit) {
    val app = AtlasApp.instance
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var health by remember { mutableStateOf("") }
    var liveHealth by remember { mutableStateOf("") }
    var epgStatus by remember { mutableStateOf("") }
    var scheduler by remember { mutableStateOf("") }
    var sourceConfig by remember { mutableStateOf("") }
    var channelPrefsJson by remember { mutableStateOf("") }
    var channelsJson by remember { mutableStateOf("") }
    var channelIdInput by remember { mutableStateOf("") }
    var channelNameInput by remember { mutableStateOf("") }
    var channelGroupInput by remember { mutableStateOf("") }
    var uiTheme by remember { mutableStateOf("dark") }
    var uiPalette by remember { mutableStateOf("coral") }
    var uiLanguage by remember { mutableStateOf("tr") }
    var radioJson by remember { mutableStateOf("") }
    var mediaJson by remember { mutableStateOf("") }
    var sourceUrl by remember { mutableStateOf("") }
    var epgUrlInput by remember { mutableStateOf("") }
    var epgRegionInput by remember { mutableStateOf("BG") }
    var refreshHoursInput by remember { mutableStateOf("0") }
    var radioName by remember { mutableStateOf("") }
    var radioUrl by remember { mutableStateOf("") }

    fun runAction(label: String, action: suspend () -> String) {
        if (busy) return
        scope.launch {
            busy = true
            message = null
            runCatching { action() }
                .onSuccess { message = "$label: $it" }
                .onFailure { message = "$label failed: ${it.message}" }
            busy = false
        }
    }

    fun refreshHealth() = runAction("Sunucu sağlığı") {
        health = app.repository.serverApiRequest("health")
        "Güncellendi"
    }
    fun refreshLive() = runAction("Canlı yayın durumu") {
        liveHealth = app.repository.serverApiRequest("api/live/health")
        epgStatus = app.repository.serverApiRequest("api/live/epg/status")
        scheduler = app.repository.serverApiRequest("api/live/scheduler")
        sourceConfig = app.repository.serverApiRequest("api/live/extra-sources")
        channelPrefsJson = app.repository.serverApiRequest("api/live/prefs")
        "Canlı yayın, EPG, zamanlama, kaynaklar ve kanal tercihleri yenilendi"
    }
    fun refreshRadio() = runAction("Radyo") {
        radioJson = app.repository.serverApiRequest("api/radio")
        "${JSONObject(radioJson).optInt("count")} istasyon"
    }
    fun refreshMedia() = runAction("Medya") {
        mediaJson = app.repository.serverApiRequest("api/media")
        "${JSONObject(mediaJson).optInt("count")} yönetilen öğe"
    }
    fun updateConfigList(field: String, item: String, enabled: Boolean) {
        if (item.isBlank()) { message = "Önce bir değer girin"; return }
        runAction("$field güncelle") {
            val current = JSONObject(app.repository.serverApiRequest("api/live/extra-sources"))
            val config = current.optJSONObject("config") ?: JSONObject()
            val old = config.optJSONArray(field) ?: JSONArray()
            val next = JSONArray()
            for (index in 0 until old.length()) if (old.optString(index) != item) next.put(old.optString(index))
            if (enabled) next.put(item)
            config.put(field, next)
            val response = app.repository.serverApiRequest("api/live/extra-sources", "PUT", config.toString())
            sourceConfig = response
            response
        }
    }
    fun updateConfigBoolean(field: String, value: Boolean) {
        runAction("$field güncelle") {
            val current = JSONObject(app.repository.serverApiRequest("api/live/extra-sources"))
            val config = current.optJSONObject("config") ?: JSONObject()
            config.put(field, value)
            val response = app.repository.serverApiRequest("api/live/extra-sources", "PUT", config.toString())
            sourceConfig = response
            response
        }
    }
    fun changeChannelPreference(favorite: Boolean? = null, hidden: Boolean? = null) {
        val id = channelIdInput.trim()
        if (id.isBlank()) { message = "Önce kanal kimliğini girin"; return }
        runAction("Kanal tercihi") {
            val prefs = JSONObject(app.repository.serverApiRequest("api/live/prefs")).optJSONObject("prefs")
            val preference = prefs?.optJSONObject(id)?.let { JSONObject(it.toString()) } ?: JSONObject()
            if (favorite != null) preference.put("favorite", favorite)
            if (hidden != null) preference.put("hidden", hidden)
            if (channelNameInput.isNotBlank()) preference.put("custom_name", channelNameInput.trim())
            if (channelGroupInput.isNotBlank()) preference.put("custom_group", channelGroupInput.trim())
            app.repository.serverApiRequest("api/live/prefs/${Uri.encode(id)}", "PUT", preference.toString())
            channelPrefsJson = app.repository.serverApiRequest("api/live/prefs")
            "$id kanalı için tercih kaydedildi"
        }
    }

    val backupExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) runAction("Yedek dışa aktarma") {
            val json = app.repository.serverApiRequest("api/backup?download=1")
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                    ?: error("Seçilen dosya açılamadı")
            }
            "Kaydedildi"
        }
    }
    val backupImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) runAction("Yedeği geri yükleme") {
            val json = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Seçilen yedek okunamadı")
            }
            app.repository.serverApiRequest("api/backup/restore", "POST", json)
        }
    }
    val m3uUpload = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) runAction("M3U içe aktarma") {
            val name = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')?.ifBlank { "playlist.m3u" } ?: "playlist.m3u"
            val content = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Oynatma listesi dosyası okunamadı")
            }
            val response = app.repository.serverApiRequest("api/live/extra-sources/upload", "POST", JSONObject().put("name", name).put("content", content).toString())
            sourceConfig = app.repository.serverApiRequest("api/live/extra-sources")
            response
        }
    }
    val mediaUpload = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) runAction("Medya yükleme") {
            val name = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')?.takeIf { it.isNotBlank() } ?: "upload.bin"
            val length = runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L }.getOrDefault(-1L)
            val stream = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri) } ?: error("Seçilen dosya okunamadı")
            app.repository.uploadServerFile("api/media/upload", name, stream, context.contentResolver.getType(uri) ?: "application/octet-stream", length)
            mediaJson = app.repository.serverApiRequest("api/media")
            "Uploaded $name"
        }
    }

    Column(
        Modifier.fillMaxSize().background(AtlasColors.Background).verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToolButton(text = "Geri", icon = Icons.Default.Refresh, primary = false, onClick = onBack)
            Text("Sunucu Araçları", color = AtlasColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (busy) CircularProgressIndicator(Modifier.padding(start = 6.dp), color = AtlasColors.Accent)
        }
        Text(
            "Bağlı sunucunun API üzerinden sunduğu işlemleri buradan yönetin. Sunucu cihazındaki Android hizmeti ve sistem ayarları uzaktan değiştirilemez.",
            color = AtlasColors.TextSecondary,
            fontSize = 12.sp
        )
        message?.let { Text(it, color = AtlasColors.Sky, fontSize = 12.sp) }

        ToolsCard("Sunucu durumu") {
            ToolButton("Sağlığı yenile", Icons.Default.Refresh, onClick = ::refreshHealth)
            if (health.isNotBlank()) JsonPreview(health)
        }

        ToolsCard("Canlı TV, EPG ve oynatma listeleri") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("Durumu yenile", Icons.Default.Refresh, onClick = ::refreshHealth)
                ToolButton("Yayınları denetle", Icons.Default.Refresh, primary = false, onClick = {
                    runAction("Yayın denetimi") { app.repository.serverApiRequest("api/live/health/check?force=1", "POST") }
                })
                ToolButton("EPG’yi yenile", Icons.Default.Refresh, primary = false, onClick = {
                    runAction("EPG yenileme") { app.repository.serverApiRequest("api/live/epg/refresh", "POST") }
                })
                ToolButton("Kanalları yeniden yükle", Icons.Default.Refresh, primary = false, onClick = {
                    runAction("Canlı yayınları yenile") { app.repository.serverApiRequest("api/live/reload", "POST") }
                })
            }
            if (liveHealth.isNotBlank()) JsonPreview("Canlı yayın sağlığı\n$liveHealth")
            if (epgStatus.isNotBlank()) JsonPreview("EPG status\n$epgStatus")
            if (scheduler.isNotBlank()) JsonPreview("Auto-refresh scheduler\n$scheduler")
            if (sourceConfig.isNotBlank()) {
                JsonPreview("Oynatma listesi ayarları\n$sourceConfig")
                val sourceRoot = runCatching { JSONObject(sourceConfig) }.getOrDefault(JSONObject())
                val sourceSettings = sourceRoot.optJSONObject("config") ?: JSONObject()
                val enabledBuiltins = sourceSettings.optJSONArray("enabled_builtins") ?: JSONArray()
                val builtins = sourceRoot.optJSONArray("presets") ?: JSONArray()
                for (index in 0 until builtins.length()) {
                    val preset = builtins.optJSONObject(index) ?: continue
                    val id = preset.optString("id")
                    val enabled = (0 until enabledBuiltins.length()).any { enabledBuiltins.optString(it) == id }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(preset.optString("name", id), color = AtlasColors.TextPrimary, modifier = Modifier.weight(1f), fontSize = 12.sp)
                        ToolButton(if (enabled) "Devre dışı bırak" else "Etkinleştir", Icons.Default.Refresh, primary = false, onClick = { updateConfigList("enabled_builtins", id, !enabled) })
                    }
                }
                val customEpgs = sourceSettings.optJSONArray("custom_epg_urls") ?: JSONArray()
                for (index in 0 until customEpgs.length()) {
                    val customEpg = customEpgs.optString(index)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(customEpg, color = AtlasColors.TextPrimary, modifier = Modifier.weight(1f), fontSize = 11.sp)
                        ToolButton("Kaldır", Icons.Default.DeleteOutline, primary = false, onClick = {
                            runAction("Özel EPG’yi kaldır") {
                                val fresh = JSONObject(app.repository.serverApiRequest("api/live/extra-sources"))
                                val config = fresh.optJSONObject("config") ?: JSONObject()
                                val old = config.optJSONArray("custom_epg_urls") ?: JSONArray()
                                val next = JSONArray()
                                for (epgIndex in 0 until old.length()) if (old.optString(epgIndex) != customEpg) next.put(old.optString(epgIndex))
                                config.put("custom_epg_urls", next)
                                sourceConfig = app.repository.serverApiRequest("api/live/extra-sources", "PUT", config.toString())
                                "Removed $customEpg"
                            }
                        })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val includeNew = sourceSettings.optBoolean("include_new_channels", false)
                    ToolButton(if (includeNew) "Yeni kanalları dahil etmeyi durdur" else "Yeni kanalları dahil et", Icons.Default.Refresh, primary = false, onClick = { updateConfigBoolean("include_new_channels", !includeNew) })
                    val autoCheck = sourceSettings.optBoolean("auto_health_check", false)
                    ToolButton(if (autoCheck) "Zamanlanmış yayın denetimini kapat" else "Zamanlanmış yayın denetimini aç", Icons.Default.Refresh, primary = false, onClick = { updateConfigBoolean("auto_health_check", !autoCheck) })
                }
                val customSources = sourceSettings.optJSONArray("custom_sources") ?: JSONArray()
                for (index in 0 until customSources.length()) {
                    val source = customSources.optJSONObject(index) ?: continue
                    val sourceId = source.optString("id")
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${source.optString("name")} • ${if (source.optBoolean("enabled")) "Etkin" else "Devre dışı"}", color = AtlasColors.TextPrimary, modifier = Modifier.weight(1f), fontSize = 12.sp)
                        ToolButton(if (source.optBoolean("enabled")) "Devre dışı bırak" else "Etkinleştir", Icons.Default.Refresh, primary = false, onClick = {
                            runAction("Oynatma listesini aç/kapat") {
                                val fresh = JSONObject(app.repository.serverApiRequest("api/live/extra-sources"))
                                val config = fresh.optJSONObject("config") ?: JSONObject()
                                val sources = config.optJSONArray("custom_sources") ?: JSONArray()
                                for (sourceIndex in 0 until sources.length()) {
                                    val entry = sources.optJSONObject(sourceIndex)
                                    if (entry != null && entry.optString("id") == sourceId) entry.put("enabled", !source.optBoolean("enabled"))
                                }
                                sourceConfig = app.repository.serverApiRequest("api/live/extra-sources", "PUT", config.toString())
                                "Güncellendi"
                            }
                        })
                        ToolButton("Kaldır", Icons.Default.DeleteOutline, primary = false, onClick = {
                            runAction("Oynatma listesini kaldır") {
                                val response = app.repository.serverApiRequest("api/live/extra-sources/${Uri.encode(sourceId)}", "DELETE")
                                sourceConfig = app.repository.serverApiRequest("api/live/extra-sources")
                                response
                            }
                        })
                    }
                }
            }
            OutlinedTextField(sourceUrl, { sourceUrl = it }, label = { Text("Özel M3U adresi") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            ToolButton("M3U dosyası içe aktar", Icons.Default.CloudDownload, primary = false, onClick = { m3uUpload.launch("*/*") })
            ToolButton("Oynatma listesi adresi ekle", Icons.Default.Save, primary = false, onClick = {
                val url = sourceUrl.trim()
                if (!url.startsWith("http://") && !url.startsWith("https://")) {
                    message = "http:// veya https:// ile başlayan M3U adresi girin"
                } else runAction("Oynatma listesi ekle") {
                    val current = JSONObject(app.repository.serverApiRequest("api/live/extra-sources"))
                    val config = current.optJSONObject("config") ?: JSONObject()
                    val list = config.optJSONArray("custom_sources") ?: JSONArray().also { config.put("custom_sources", it) }
                    list.put(JSONObject().put("name", url.substringAfterLast('/').ifBlank { "Özel oynatma listesi" }).put("url", url).put("kind", "url").put("enabled", true))
                    val response = app.repository.serverApiRequest("api/live/extra-sources", "PUT", config.toString())
                    sourceConfig = response
                    sourceUrl = ""
                    "Oynatma listesi eklendi ve kaynaklar yenilendi"
                }
            })
            OutlinedTextField(epgUrlInput, { epgUrlInput = it }, label = { Text("Özel XMLTV EPG adresi") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(epgRegionInput, { epgRegionInput = it.uppercase().take(2) }, label = { Text("Bölgesel EPG kodu (AZ, BG, CY; TR daima açık)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("Bölgeyi etkinleştir", Icons.Default.Save, primary = false, onClick = { updateConfigList("enabled_epg_regions", epgRegionInput, true) })
                ToolButton("Bölgeyi kapat", Icons.Default.DeleteOutline, primary = false, onClick = { updateConfigList("enabled_epg_regions", epgRegionInput, false) })
            }
            OutlinedTextField(refreshHoursInput, { refreshHoursInput = it.filter(Char::isDigit).take(2) }, label = { Text("Otomatik yenileme saati (0, 6, 12, 24)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            ToolButton("EPG zamanlamasını kaydet", Icons.Default.Save, primary = false, onClick = {
                runAction("EPG ayarları") {
                    val hours = refreshHoursInput.toIntOrNull() ?: 0
                    require(hours in setOf(0, 6, 12, 24)) { "0, 6, 12 veya 24 saat değerlerinden birini kullanın" }
                    val current = JSONObject(app.repository.serverApiRequest("api/live/extra-sources"))
                    val config = current.optJSONObject("config") ?: JSONObject()
                    if (epgUrlInput.startsWith("http://") || epgUrlInput.startsWith("https://")) {
                        val urls = config.optJSONArray("custom_epg_urls") ?: JSONArray().also { config.put("custom_epg_urls", it) }
                        if ((0 until urls.length()).none { urls.optString(it) == epgUrlInput.trim() }) urls.put(epgUrlInput.trim())
                    }
                    config.put("auto_refresh_hours", hours)
                    val result = app.repository.serverApiRequest("api/live/extra-sources", "PUT", config.toString())
                    sourceConfig = result
                    scheduler = app.repository.serverApiRequest("api/live/scheduler")
                    epgUrlInput = ""
                    "Kaydedildi ve yenilendi"
                }
            })
        }

        ToolsCard("Canlı kanal tercihleri") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("Tercihleri yükle", Icons.Default.Refresh, onClick = {
                    runAction("Kanal tercihleri") {
                        channelPrefsJson = app.repository.serverApiRequest("api/live/prefs")
                        "Yüklendi"
                    }
                })
                ToolButton("Kanalları yükle", Icons.Default.Refresh, primary = false, onClick = {
                    runAction("Canlı kanallar") {
                        channelsJson = app.repository.serverApiRequest("api/live/channels")
                        "${JSONObject(channelsJson).optInt("total")} kanal"
                    }
                })
            }
            if (channelsJson.isNotBlank()) {
                val channels = runCatching { JSONObject(channelsJson).optJSONArray("channels") ?: JSONArray() }.getOrDefault(JSONArray())
                for (index in 0 until minOf(channels.length(), 50)) {
                    val channel = channels.optJSONObject(index) ?: continue
                    val id = channel.optString("id")
                    ToolButton("${channel.optString("name", id)}  ·  $id", Icons.Default.Save, primary = false, onClick = { channelIdInput = id })
                }
            }
            OutlinedTextField(channelIdInput, { channelIdInput = it }, label = { Text("Kanal kimliği (sunucu kataloğundan)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(channelNameInput, { channelNameInput = it }, label = { Text("Özel görünen ad (isteğe bağlı)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(channelGroupInput, { channelGroupInput = it }, label = { Text("Özel grup (isteğe bağlı)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("Favoriye ekle", Icons.Default.Save, primary = false, onClick = { changeChannelPreference(favorite = true) })
                ToolButton("Favoriden çıkar", Icons.Default.Save, primary = false, onClick = { changeChannelPreference(favorite = false) })
                ToolButton("Gizle", Icons.Default.DeleteOutline, primary = false, onClick = { changeChannelPreference(hidden = true) })
                ToolButton("Göster", Icons.Default.Refresh, primary = false, onClick = { changeChannelPreference(hidden = false) })
                ToolButton("Adı kaydet", Icons.Default.Save, primary = false, onClick = { changeChannelPreference() })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("unhide_all" to "Tümünü göster", "hide_geo" to "Bölge engellilerini gizle", "hide_dead" to "Çevrimdışı olanları gizle", "reset_all" to "Tercihleri sıfırla").forEach { (action, title) ->
                    ToolButton(title, Icons.Default.Refresh, primary = false, onClick = {
                        runAction(title) {
                            val response = app.repository.serverApiRequest("api/live/prefs/bulk", "POST", JSONObject().put("action", action).toString())
                            channelPrefsJson = app.repository.serverApiRequest("api/live/prefs")
                            response
                        }
                    })
                }
            }
            if (channelPrefsJson.isNotBlank()) JsonPreview(channelPrefsJson)
        }

        ToolsCard("İnternet radyosu") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("İstasyonları yenile", Icons.Default.Refresh, onClick = ::refreshRadio)
                ToolButton("Radyo çalma listesi", Icons.Default.CloudDownload, primary = false, onClick = {
                    runAction("Radyo çalma listesi") { "${app.repository.baseUrl()}/radio.m3u" }
                })
            }
            if (radioJson.isNotBlank()) {
                val stations = runCatching { JSONObject(radioJson).optJSONArray("stations") ?: JSONArray() }.getOrDefault(JSONArray())
                for (index in 0 until stations.length()) {
                    val station = stations.optJSONObject(index) ?: continue
                    val id = station.optString("id")
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${station.optString("name")} • ${if (station.optBoolean("enabled")) "Etkin" else "Devre dışı"}", color = AtlasColors.TextPrimary, modifier = Modifier.weight(1f), fontSize = 12.sp)
                        ToolButton(if (station.optBoolean("enabled")) "Devre dışı bırak" else "Etkinleştir", Icons.Default.Refresh, primary = false, onClick = {
                            runAction("İstasyonu güncelle") {
                                val response = app.repository.serverApiRequest("api/radio/${Uri.encode(id)}", "PUT", JSONObject().put("enabled", !station.optBoolean("enabled")).toString())
                                radioJson = app.repository.serverApiRequest("api/radio")
                                response
                            }
                        })
                        if (!station.optBoolean("builtin")) ToolButton("Sil", Icons.Default.DeleteOutline, primary = false, onClick = {
                            runAction("İstasyonu sil") {
                                val result = app.repository.serverApiRequest("api/radio/${Uri.encode(id)}", "DELETE")
                                radioJson = app.repository.serverApiRequest("api/radio")
                                result
                            }
                        })
                    }
                }
            }
            OutlinedTextField(radioName, { radioName = it }, label = { Text("İstasyon adı") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(radioUrl, { radioUrl = it }, label = { Text("İstasyon yayın adresi") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            ToolButton("İstasyon ekle", Icons.Default.Save, primary = false, onClick = {
                runAction("İstasyon ekle") {
                    require(radioName.isNotBlank() && radioUrl.startsWith("http")) { "İstasyon adı ve HTTP(S) yayın adresi girin" }
                    val response = app.repository.serverApiRequest("api/radio", "POST", JSONObject().put("name", radioName).put("url", radioUrl).toString())
                    radioJson = app.repository.serverApiRequest("api/radio")
                    radioName = ""; radioUrl = ""
                    response
                }
            })
        }

        ToolsCard("Yerel medya kitaplığı") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("Medyayı yenile", Icons.Default.Refresh, onClick = ::refreshMedia)
                ToolButton("Medya yükle", Icons.Default.CloudDownload, primary = false, onClick = { mediaUpload.launch("*/*") })
                ToolButton("Medya çalma listesi", Icons.Default.CloudDownload, primary = false, onClick = {
                    runAction("Medya çalma listesi") { "${app.repository.baseUrl()}/media.m3u" }
                })
            }
            if (mediaJson.isNotBlank()) {
                val items = runCatching { JSONObject(mediaJson).optJSONArray("items") ?: JSONArray() }.getOrDefault(JSONArray())
                for (index in 0 until items.length()) {
                    val item = items.optJSONObject(index) ?: continue
                    val id = item.optString("id")
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val mediaKind = when (item.optString("kind")) { "audio" -> "Ses"; "video" -> "Görüntü"; else -> "Medya" }
                        Text("${item.optString("name")} • $mediaKind", color = AtlasColors.TextPrimary, modifier = Modifier.weight(1f), fontSize = 12.sp)
                        ToolButton("Sil", Icons.Default.DeleteOutline, primary = false, onClick = {
                            runAction("Medyayı sil") {
                                val result = app.repository.serverApiRequest("api/media/${Uri.encode(id)}", "DELETE")
                                mediaJson = app.repository.serverApiRequest("api/media")
                                result
                            }
                        })
                    }
                }
            }
        }

        ToolsCard("Sunucu web arayüzü görünümü") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("Yükle", Icons.Default.Refresh, onClick = {
                    runAction("Arayüz tercihleri") {
                        val root = JSONObject(app.repository.serverApiRequest("api/ui-prefs"))
                        val prefs = root.optJSONObject("prefs") ?: JSONObject()
                        uiTheme = prefs.optString("theme", "dark")
                        uiPalette = prefs.optString("palette", "coral")
                        uiLanguage = prefs.optString("lang", "tr")
                        prefs.toString()
                    }
                })
                ToolButton("Kaydet", Icons.Default.Save, primary = false, onClick = {
                    runAction("Arayüz tercihleri") {
                        app.repository.serverApiRequest(
                            "api/ui-prefs",
                            "PUT",
                            JSONObject().put("theme", uiTheme).put("palette", uiPalette).put("lang", uiLanguage).toString()
                        )
                    }
                })
            }
            Text("Tema", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("dark" to "Koyu", "light" to "Açık").forEach { (value, label) ->
                    TvChip(label = label, selected = uiTheme == value, onClick = { uiTheme = value })
                }
            }
            Text("Renk paleti", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("coral" to "Mercan", "ocean" to "Okyanus", "forest" to "Orman", "violet" to "Menekşe").forEach { (value, label) ->
                    TvChip(label = label, selected = uiPalette == value, onClick = { uiPalette = value })
                }
            }
            Text("Arayüz dili", color = AtlasColors.TextPrimary, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("tr" to "Türkçe", "en" to "İngilizce").forEach { (value, label) ->
                    TvChip(label = label, selected = uiLanguage == value, onClick = { uiLanguage = value })
                }
            }
        }

        ToolsCard("Sunucu yedekleme ve geri yükleme") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("Yedeği dışa aktar", Icons.Default.CloudDownload, onClick = { backupExport.launch("atlas-server-backup.json") })
                ToolButton("Yedeği geri yükle", Icons.Default.Save, primary = false, onClick = { backupImport.launch(arrayOf("application/json", "text/*")) })
            }
            Text("Geri yükleme sunucudaki yedek verilerinin üzerine yazar. Önce mevcut sunucu yedeğini saklayın.", color = AtlasColors.TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ToolsCard(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(AtlasColors.Surface, AtlasShapes.Card).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(title, color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        content()
    }
}

@Composable
private fun JsonPreview(value: String) {
    val labels = listOf(
        "status" to "durum", "provider_count" to "sağlayıcı_sayısı", "library_count" to "kitaplık_sayısı",
        "live_channels_count" to "canlı_kanal_sayısı", "extra_channels_count" to "ek_kanal_sayısı",
        "local_media_count" to "yerel_medya_sayısı", "radio_stations_count" to "radyo_istasyonu_sayısı",
        "channel_health" to "kanal_sağlığı", "summary" to "özet", "config" to "ayarlar",
        "stats" to "istatistikler", "presets" to "hazır_listeler", "epg_status" to "epg_durumu",
        "scheduler" to "zamanlayıcı", "prefs" to "tercihler", "regions" to "bölgeler",
        "enabled" to "etkin", "disabled" to "devre_dışı", "version" to "sürüm", "count" to "sayı",
        "total" to "toplam", "items" to "öğeler", "stations" to "istasyonlar", "name" to "ad",
        "url" to "adres", "kind" to "tür", "theme" to "tema", "palette" to "palet", "lang" to "dil"
    )
    val localized = labels.fold(value) { text, (from, to) -> text.replace("\"$from\"", "\"$to\"") }
        .replace("\"ok\"", "\"hazır\"")
    Text(localized.take(6000), color = AtlasColors.TextSecondary, fontSize = 10.sp)
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun ToolButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    TvPillButton(text = text, onClick = onClick, icon = icon, primary = primary)
}
