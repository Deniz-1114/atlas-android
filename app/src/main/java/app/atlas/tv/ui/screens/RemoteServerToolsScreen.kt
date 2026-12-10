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
import androidx.compose.foundation.layout.weight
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
import app.atlas.tv.ui.theme.AtlasColors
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

    fun refreshHealth() = runAction("Server health") {
        health = app.repository.serverApiRequest("health")
        "Updated"
    }
    fun refreshLive() = runAction("Live status") {
        liveHealth = app.repository.serverApiRequest("api/live/health")
        epgStatus = app.repository.serverApiRequest("api/live/epg/status")
        scheduler = app.repository.serverApiRequest("api/live/scheduler")
        sourceConfig = app.repository.serverApiRequest("api/live/extra-sources")
        channelPrefsJson = app.repository.serverApiRequest("api/live/prefs")
        "Updated live health, EPG, scheduler, sources and channel preferences"
    }
    fun refreshRadio() = runAction("Radio") {
        radioJson = app.repository.serverApiRequest("api/radio")
        "${JSONObject(radioJson).optInt("count")} stations"
    }
    fun refreshMedia() = runAction("Media") {
        mediaJson = app.repository.serverApiRequest("api/media")
        "${JSONObject(mediaJson).optInt("count")} managed items"
    }
    fun updateConfigList(field: String, item: String, enabled: Boolean) {
        if (item.isBlank()) { message = "Enter an item first"; return }
        runAction("Update $field") {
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
        runAction("Update $field") {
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
        if (id.isBlank()) { message = "Enter a channel ID first"; return }
        runAction("Channel preference") {
            val prefs = JSONObject(app.repository.serverApiRequest("api/live/prefs")).optJSONObject("prefs")
            val preference = prefs?.optJSONObject(id)?.let { JSONObject(it.toString()) } ?: JSONObject()
            if (favorite != null) preference.put("favorite", favorite)
            if (hidden != null) preference.put("hidden", hidden)
            if (channelNameInput.isNotBlank()) preference.put("custom_name", channelNameInput.trim())
            if (channelGroupInput.isNotBlank()) preference.put("custom_group", channelGroupInput.trim())
            app.repository.serverApiRequest("api/live/prefs/${Uri.encode(id)}", "PUT", preference.toString())
            channelPrefsJson = app.repository.serverApiRequest("api/live/prefs")
            "Saved preference for $id"
        }
    }

    val backupExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) runAction("Backup export") {
            val json = app.repository.serverApiRequest("api/backup?download=1")
            withContext(Dispatchers.IO) {
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                    ?: error("Could not open the selected file")
            }
            "Saved"
        }
    }
    val backupImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) runAction("Backup restore") {
            val json = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Could not read the selected backup")
            }
            app.repository.serverApiRequest("api/backup/restore", "POST", json)
        }
    }
    val m3uUpload = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) runAction("M3U upload") {
            val name = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')?.ifBlank { "playlist.m3u" } ?: "playlist.m3u"
            val content = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Could not read playlist file")
            }
            val response = app.repository.serverApiRequest("api/live/extra-sources/upload", "POST", JSONObject().put("name", name).put("content", content).toString())
            sourceConfig = app.repository.serverApiRequest("api/live/extra-sources")
            response
        }
    }
    val mediaUpload = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) runAction("Media upload") {
            val name = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')?.takeIf { it.isNotBlank() } ?: "upload.bin"
            val length = runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L }.getOrDefault(-1L)
            val stream = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri) } ?: error("Could not read the selected file")
            app.repository.uploadServerFile("api/media/upload", name, stream, context.contentResolver.getType(uri) ?: "application/octet-stream", length)
            mediaJson = app.repository.serverApiRequest("api/media")
            "Uploaded $name"
        }
    }

    Column(
        Modifier.fillMaxSize().background(AtlasColors.Background).verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToolButton(text = "Back", icon = Icons.Default.Refresh, primary = false, onClick = onBack)
            Text("Server Tools", color = AtlasColors.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            if (busy) CircularProgressIndicator(Modifier.padding(start = 6.dp), color = AtlasColors.Accent)
        }
        Text(
            "Native client controls for operations provided by the connected server API. Device-local service controls are not available remotely.",
            color = AtlasColors.TextSecondary,
            fontSize = 12.sp
        )
        message?.let { Text(it, color = AtlasColors.Sky, fontSize = 12.sp) }

        ToolsCard("Server status") {
            ToolButton("Refresh health", Icons.Default.Refresh, onClick = ::refreshHealth)
            if (health.isNotBlank()) JsonPreview(health)
        }

        ToolsCard("Live TV, EPG and playlists") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("Refresh status", Icons.Default.Refresh, onClick = ::refreshLive)
                ToolButton("Check streams", Icons.Default.Refresh, primary = false, onClick = {
                    runAction("Stream check") { app.repository.serverApiRequest("api/live/health/check?force=1", "POST") }
                })
                ToolButton("Refresh EPG", Icons.Default.Refresh, primary = false, onClick = {
                    runAction("EPG refresh") { app.repository.serverApiRequest("api/live/epg/refresh", "POST") }
                })
                ToolButton("Reload channels", Icons.Default.Refresh, primary = false, onClick = {
                    runAction("Live reload") { app.repository.serverApiRequest("api/live/reload", "POST") }
                })
            }
            if (liveHealth.isNotBlank()) JsonPreview("Live health\n$liveHealth")
            if (epgStatus.isNotBlank()) JsonPreview("EPG status\n$epgStatus")
            if (scheduler.isNotBlank()) JsonPreview("Auto-refresh scheduler\n$scheduler")
            if (sourceConfig.isNotBlank()) {
                JsonPreview("Playlist configuration\n$sourceConfig")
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
                        ToolButton(if (enabled) "Disable" else "Enable", Icons.Default.Refresh, primary = false, onClick = { updateConfigList("enabled_builtins", id, !enabled) })
                    }
                }
                val customEpgs = sourceSettings.optJSONArray("custom_epg_urls") ?: JSONArray()
                for (index in 0 until customEpgs.length()) {
                    val customEpg = customEpgs.optString(index)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(customEpg, color = AtlasColors.TextPrimary, modifier = Modifier.weight(1f), fontSize = 11.sp)
                        ToolButton("Remove", Icons.Default.DeleteOutline, primary = false, onClick = {
                            runAction("Remove custom EPG") {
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
                    ToolButton(if (includeNew) "Stop including new channels" else "Include new channels", Icons.Default.Refresh, primary = false, onClick = { updateConfigBoolean("include_new_channels", !includeNew) })
                    val autoCheck = sourceSettings.optBoolean("auto_health_check", false)
                    ToolButton(if (autoCheck) "Disable scheduled health check" else "Enable scheduled health check", Icons.Default.Refresh, primary = false, onClick = { updateConfigBoolean("auto_health_check", !autoCheck) })
                }
                val customSources = sourceSettings.optJSONArray("custom_sources") ?: JSONArray()
                for (index in 0 until customSources.length()) {
                    val source = customSources.optJSONObject(index) ?: continue
                    val sourceId = source.optString("id")
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${source.optString("name")} • ${if (source.optBoolean("enabled")) "Enabled" else "Disabled"}", color = AtlasColors.TextPrimary, modifier = Modifier.weight(1f), fontSize = 12.sp)
                        ToolButton(if (source.optBoolean("enabled")) "Disable" else "Enable", Icons.Default.Refresh, primary = false, onClick = {
                            runAction("Toggle playlist") {
                                val fresh = JSONObject(app.repository.serverApiRequest("api/live/extra-sources"))
                                val config = fresh.optJSONObject("config") ?: JSONObject()
                                val sources = config.optJSONArray("custom_sources") ?: JSONArray()
                                for (sourceIndex in 0 until sources.length()) {
                                    val entry = sources.optJSONObject(sourceIndex)
                                    if (entry != null && entry.optString("id") == sourceId) entry.put("enabled", !source.optBoolean("enabled"))
                                }
                                sourceConfig = app.repository.serverApiRequest("api/live/extra-sources", "PUT", config.toString())
                                "Updated"
                            }
                        })
                        ToolButton("Remove", Icons.Default.DeleteOutline, primary = false, onClick = {
                            runAction("Remove playlist") {
                                val response = app.repository.serverApiRequest("api/live/extra-sources/${Uri.encode(sourceId)}", "DELETE")
                                sourceConfig = app.repository.serverApiRequest("api/live/extra-sources")
                                response
                            }
                        })
                    }
                }
            }
            OutlinedTextField(sourceUrl, { sourceUrl = it }, label = { Text("Custom M3U URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            ToolButton("Import M3U file", Icons.Default.CloudDownload, primary = false, onClick = { m3uUpload.launch("*/*") })
            ToolButton("Add playlist URL", Icons.Default.Save, primary = false, onClick = {
                val url = sourceUrl.trim()
                if (!url.startsWith("http://") && !url.startsWith("https://")) {
                    message = "Enter an http:// or https:// M3U URL"
                } else runAction("Add playlist") {
                    val current = JSONObject(app.repository.serverApiRequest("api/live/extra-sources"))
                    val config = current.optJSONObject("config") ?: JSONObject()
                    val list = config.optJSONArray("custom_sources") ?: JSONArray().also { config.put("custom_sources", it) }
                    list.put(JSONObject().put("name", url.substringAfterLast('/').ifBlank { "Custom playlist" }).put("url", url).put("kind", "url").put("enabled", true))
                    val response = app.repository.serverApiRequest("api/live/extra-sources", "PUT", config.toString())
                    sourceConfig = response
                    sourceUrl = ""
                    "Playlist added and sources reloaded"
                }
            })
            OutlinedTextField(epgUrlInput, { epgUrlInput = it }, label = { Text("Custom XMLTV EPG URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(epgRegionInput, { epgRegionInput = it.uppercase().take(2) }, label = { Text("Regional EPG code (AZ, BG, CY; TR is always on)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("Enable region", Icons.Default.Save, primary = false, onClick = { updateConfigList("enabled_epg_regions", epgRegionInput, true) })
                ToolButton("Disable region", Icons.Default.DeleteOutline, primary = false, onClick = { updateConfigList("enabled_epg_regions", epgRegionInput, false) })
            }
            OutlinedTextField(refreshHoursInput, { refreshHoursInput = it.filter(Char::isDigit).take(2) }, label = { Text("Auto-refresh hours (0, 6, 12, 24)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            ToolButton("Save EPG schedule", Icons.Default.Save, primary = false, onClick = {
                runAction("EPG settings") {
                    val hours = refreshHoursInput.toIntOrNull() ?: 0
                    require(hours in setOf(0, 6, 12, 24)) { "Use 0, 6, 12, or 24 hours" }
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
                    "Saved and reloaded"
                }
            })
        }

        ToolsCard("Live channel preferences") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("Load preferences", Icons.Default.Refresh, onClick = {
                    runAction("Channel preferences") {
                        channelPrefsJson = app.repository.serverApiRequest("api/live/prefs")
                        "Loaded"
                    }
                })
                ToolButton("Load channels", Icons.Default.Refresh, primary = false, onClick = {
                    runAction("Live channels") {
                        channelsJson = app.repository.serverApiRequest("api/live/channels")
                        "${JSONObject(channelsJson).optInt("total")} channels"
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
            OutlinedTextField(channelIdInput, { channelIdInput = it }, label = { Text("Channel ID (from server live catalog)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(channelNameInput, { channelNameInput = it }, label = { Text("Custom display name (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(channelGroupInput, { channelGroupInput = it }, label = { Text("Custom group (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("Favorite", Icons.Default.Save, primary = false, onClick = { changeChannelPreference(favorite = true) })
                ToolButton("Unfavorite", Icons.Default.Save, primary = false, onClick = { changeChannelPreference(favorite = false) })
                ToolButton("Hide", Icons.Default.DeleteOutline, primary = false, onClick = { changeChannelPreference(hidden = true) })
                ToolButton("Show", Icons.Default.Refresh, primary = false, onClick = { changeChannelPreference(hidden = false) })
                ToolButton("Save name", Icons.Default.Save, primary = false, onClick = { changeChannelPreference() })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("unhide_all" to "Unhide all", "hide_geo" to "Hide geo-blocked", "hide_dead" to "Hide offline", "reset_all" to "Reset prefs").forEach { (action, title) ->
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

        ToolsCard("Internet radio") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("Refresh stations", Icons.Default.Refresh, onClick = ::refreshRadio)
                ToolButton("Radio playlist", Icons.Default.CloudDownload, primary = false, onClick = {
                    runAction("Radio playlist") { "${app.repository.baseUrl()}/radio.m3u" }
                })
            }
            if (radioJson.isNotBlank()) {
                val stations = runCatching { JSONObject(radioJson).optJSONArray("stations") ?: JSONArray() }.getOrDefault(JSONArray())
                for (index in 0 until stations.length()) {
                    val station = stations.optJSONObject(index) ?: continue
                    val id = station.optString("id")
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${station.optString("name")} • ${if (station.optBoolean("enabled")) "Enabled" else "Disabled"}", color = AtlasColors.TextPrimary, modifier = Modifier.weight(1f), fontSize = 12.sp)
                        ToolButton(if (station.optBoolean("enabled")) "Disable" else "Enable", Icons.Default.Refresh, primary = false, onClick = {
                            runAction("Update station") {
                                val response = app.repository.serverApiRequest("api/radio/${Uri.encode(id)}", "PUT", JSONObject().put("enabled", !station.optBoolean("enabled")).toString())
                                radioJson = app.repository.serverApiRequest("api/radio")
                                response
                            }
                        })
                        if (!station.optBoolean("builtin")) ToolButton("Delete", Icons.Default.DeleteOutline, primary = false, onClick = {
                            runAction("Delete station") {
                                val result = app.repository.serverApiRequest("api/radio/${Uri.encode(id)}", "DELETE")
                                radioJson = app.repository.serverApiRequest("api/radio")
                                result
                            }
                        })
                    }
                }
            }
            OutlinedTextField(radioName, { radioName = it }, label = { Text("Station name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(radioUrl, { radioUrl = it }, label = { Text("Station stream URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            ToolButton("Add station", Icons.Default.Save, primary = false, onClick = {
                runAction("Add station") {
                    require(radioName.isNotBlank() && radioUrl.startsWith("http")) { "Enter a station name and HTTP(S) stream URL" }
                    val response = app.repository.serverApiRequest("api/radio", "POST", JSONObject().put("name", radioName).put("url", radioUrl).toString())
                    radioJson = app.repository.serverApiRequest("api/radio")
                    radioName = ""; radioUrl = ""
                    response
                }
            })
        }

        ToolsCard("Local media library") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("Refresh media", Icons.Default.Refresh, onClick = ::refreshMedia)
                ToolButton("Upload media", Icons.Default.CloudDownload, primary = false, onClick = { mediaUpload.launch("*/*") })
                ToolButton("Media playlist", Icons.Default.CloudDownload, primary = false, onClick = {
                    runAction("Media playlist") { "${app.repository.baseUrl()}/media.m3u" }
                })
            }
            if (mediaJson.isNotBlank()) {
                val items = runCatching { JSONObject(mediaJson).optJSONArray("items") ?: JSONArray() }.getOrDefault(JSONArray())
                for (index in 0 until items.length()) {
                    val item = items.optJSONObject(index) ?: continue
                    val id = item.optString("id")
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${item.optString("name")} • ${item.optString("kind")}", color = AtlasColors.TextPrimary, modifier = Modifier.weight(1f), fontSize = 12.sp)
                        ToolButton("Delete", Icons.Default.DeleteOutline, primary = false, onClick = {
                            runAction("Delete media") {
                                val result = app.repository.serverApiRequest("api/media/${Uri.encode(id)}", "DELETE")
                                mediaJson = app.repository.serverApiRequest("api/media")
                                result
                            }
                        })
                    }
                }
            }
        }

        ToolsCard("Server Web UI appearance") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("Load", Icons.Default.Refresh, onClick = {
                    runAction("UI preferences") {
                        val root = JSONObject(app.repository.serverApiRequest("api/ui-prefs"))
                        val prefs = root.optJSONObject("prefs") ?: JSONObject()
                        uiTheme = prefs.optString("theme", "dark")
                        uiPalette = prefs.optString("palette", "coral")
                        uiLanguage = prefs.optString("lang", "tr")
                        prefs.toString()
                    }
                })
                ToolButton("Save", Icons.Default.Save, primary = false, onClick = {
                    runAction("UI preferences") {
                        app.repository.serverApiRequest(
                            "api/ui-prefs",
                            "PUT",
                            JSONObject().put("theme", uiTheme).put("palette", uiPalette).put("lang", uiLanguage).toString()
                        )
                    }
                })
            }
            OutlinedTextField(uiTheme, { uiTheme = it.lowercase() }, label = { Text("Theme: dark or light") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(uiPalette, { uiPalette = it.lowercase() }, label = { Text("Palette: coral, ocean, forest, violet") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(uiLanguage, { uiLanguage = it.lowercase() }, label = { Text("Language: tr or en") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }

        ToolsCard("Server backup and restore") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolButton("Export backup", Icons.Default.CloudDownload, onClick = { backupExport.launch("atlas-server-backup.json") })
                ToolButton("Restore backup", Icons.Default.Save, primary = false, onClick = { backupImport.launch(arrayOf("application/json", "text/*")) })
            }
            Text("Restore replaces server-side backup data. Keep a copy of the current server backup first.", color = AtlasColors.TextSecondary, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ToolsCard(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().background(AtlasColors.Surface, androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, color = AtlasColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        content()
    }
}

@Composable
private fun JsonPreview(value: String) {
    Text(value.take(6000), color = AtlasColors.TextSecondary, fontSize = 10.sp)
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
