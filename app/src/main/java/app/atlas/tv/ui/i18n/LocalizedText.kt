package app.atlas.tv.ui.i18n

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit

val LocalAppLanguage = staticCompositionLocalOf { "tr" }

private val trToEn = mapOf(
    "Ana Sayfa" to "Home", "Ara" to "Search", "Canlı TV" to "Live TV", "Kitaplık" to "Library", "Ayarlar" to "Settings",
    "Oynatma" to "Playback", "Görünüm" to "Appearance", "Veri" to "Data", "Sunucu" to "Server",
    "Ekran temasını ve vurgu rengini seçin." to "Choose the display theme and accent color.", "Uygulama dili" to "App language",
    "Tema" to "Theme", "Koyu" to "Dark", "Açık" to "Light", "Renk paleti" to "Color palette",
    "Mercan" to "Coral", "Okyanus" to "Ocean", "Orman" to "Forest", "Menekşe" to "Violet",
    "Sonraki bölümü otomatik oynat" to "Auto-play next episode", "Bölüm bittiğinde geri sayım gösterip sıradaki bölümü başlatır." to "Show a countdown and play the next episode when this one ends.",
    "Altyazı Görünümü" to "Subtitle appearance", "Metin boyutu:" to "Text size:", "Dikey konum" to "Vertical position", "Yazı rengi" to "Text color",
    "Beyaz" to "White", "Sarı" to "Yellow", "Camgöbeği" to "Cyan", "Kontur" to "Outline", "Yok" to "None",
    "Geri" to "Back", "Geri Dön" to "Go back", "Tekrar Dene" to "Try again", "Yeniden Dene" to "Retry", "Yenile" to "Refresh", "Temizle" to "Clear",
    "Tümü" to "All", "Filmler" to "Movies", "Diziler" to "Series", "Animeler" to "Anime", "Favoriler" to "Favorites",
    "İzle" to "Watch", "Detaylar" to "Details", "Devam Et" to "Continue", "Baştan Oynat" to "Play from beginning",
    "Kitaplığa Ekle" to "Add to library", "Kitaplıkta" to "In library", "İzleme Listeme Ekle" to "Add to watchlist", "İzleme Listesinde" to "In watchlist",
    "Arama hatası" to "Search error", "Son Aramalar" to "Recent searches", "Geçmişi Sil" to "Clear history", "Sonuçlar" to "Results", "Sonuç bulunamadı" to "No results found",
    "Film, dizi veya anime ara..." to "Search movies, series, or anime...", "Film, dizi veya anime aramak için en az iki harf yazın." to "Enter at least two characters to search movies, series, or anime.",
    "Sunucuya bağlanılamadı" to "Could not connect to server", "Sunucu bağlantı hatası" to "Server connection error", "Sunucu Ayarları" to "Server settings",
    "Kanallar" to "Channels", "Kanal Ara" to "Search channels", "Kanal ara..." to "Search channels...",
    "Gruplar" to "Groups", "Tüm Kanallar" to "All Channels", "Grupsuz" to "Ungrouped", "Kanal bulunamadı" to "No channels found",
    "Tüm gruplarda aramak için yazın" to "Type to search all groups", "Kanallar yükleniyor…" to "Loading channels…",
    "Kanal listesi yüklenemedi" to "Could not load channels", "Görünür kanal yok" to "No visible channels",
    "Bu grupta kanal yok" to "No channels in this group", "Gezin • Seç • Geri Dön" to "Navigate • Select • Back",
    "Daha fazla sonuç için aramayı daraltın" to "Narrow the search for more results",
    "Henüz favori kanal yok. Kanala basılı tutarak ekleyin." to "No favorite channels yet. Long-press a channel to add it.", "Bu kategoride kanal yok." to "No channels in this category.", "Program Rehberi" to "Program guide",
    "Radyo" to "Radio", "İstasyonlar" to "Stations", "Ara" to "Search", "Duraklat" to "Pause", "Oynat" to "Play", "Şimdi çalıyor" to "Now playing",
    "Yerel sunucu" to "On-device server", "Harici Sunucuya Bağlan" to "Connect to external server", "Sunucu Araçları" to "Server tools",
    "Uygulama Verilerini Yedekle" to "Back up app data", "Yedek Dışa Aktar" to "Export backup", "Yedekten Geri Yükle" to "Restore backup",
    "İndirilenler" to "Downloads", "Bitti" to "Done", "Düzenle" to "Edit", "Koleksiyon oluştur" to "Create collection", "Koleksiyonu Sil" to "Delete collection",
    "Henüz çevrimdışı indirilen içerik yok. Film veya bölüm detayından İndir'e dokunabilirsiniz." to "No offline downloads yet. You can download a movie or episode from its details.",
    "Sunucu sağlığı" to "Server health", "Güncellendi" to "Updated", "Medya" to "Media", "Radyo yayını açılamadı:" to "Could not start radio playback:",
    "İstasyonları arayın, favorilerinize ekleyin ve dinleyin" to "Search stations, add them to favorites, and listen.", "Yayın Açılamadı" to "Could not start playback",
    "Başka Kaynak Seç" to "Choose another source", "Harici Oynatıcı" to "External player", "Otomatik" to "Auto", "Kaynak" to "Source", "Altyazı" to "Subtitles",
    "Bulunamadı" to "Not found", "Filmografi & Yapımlar" to "Filmography & credits", "Daha Fazla Yükle" to "Load more",
    "Bu kategoride içerik bulunamadı." to "No content found in this category.", "Geri" to "Back", "Yönetmen:" to "Director:",
    "Ağdaki Atlas sunucuları otomatik aranıyor..." to "Searching the network for Atlas servers...", "Seçilen dosya açılamadı" to "Could not open the selected file",
    "Seçilen yedek okunamadı" to "Could not read the selected backup", "Ağdaki Atlas sunucuları otomatik aranıyor..." to "Searching the network for Atlas servers...",
    "Program rehberinde ara" to "Search the program guide", "Program, kanal veya kategori ara" to "Search programs, channels, or categories",
    "EPG programı bulunamadı. Rehberi yenileyerek tekrar deneyin." to "No EPG programs found. Refresh the guide and try again.",
    "Favoriye Ekle" to "Add to favorites", "Favorilerden Çıkar" to "Remove from favorites", "Hatırlatmak için seç" to "Select to set a reminder",
    "Programı hatırlat" to "Remind me about this program", "Hatırlatmayı kaldır" to "Remove reminder", "İzleme Listem" to "My watchlist", "Geçmiş" to "History",
    "Ayarlar" to "Settings", "Uygulama Verileri" to "App data", "Sunucu Yönetim Merkezi" to "Server management center",
    "Sunucu API özelliklerini bu uygulamanın araçlarıyla yönetin. Gelişmiş ayarlar ve sunucu cihazına özgü seçenekler için sunucu arayüzünü açın." to "Manage server APIs with this app's tools. Open the server interface for advanced and device-specific settings.",
    "Gelişmiş Sunucu Arayüzü" to "Advanced server interface", "Cihaz içi Atlas sunucusu başlatılıyor…" to "Starting the on-device Atlas server…",
    "Harici sunucu seçildi." to "External server selected.", "Yerel adres: " to "Local address: ", "Sunucu uygulama verileri içinde çalışır." to "The server runs inside app data.",
    "Görünüm" to "Appearance", "Ekran temasını ve vurgu rengini seçin." to "Choose the display theme and accent color.",
    "Daha Fazla Yükle" to "Load more", "İndirme başlatıldı: " to "Download started: ", "İndirme başlatılamadı: " to "Could not start download: ",
    "Detaylar yüklenemedi" to "Could not load details", "Bölümü Atlas ile paylaş" to "Share episode with Atlas", "Paylaşım açılamadı" to "Could not open share sheet",
    "Yayın çözümlenemedi" to "Could not resolve stream", "Bağlantı yenileniyor..." to "Refreshing connection...", "Alternatif kaynak aranıyor..." to "Looking for an alternate source...",
    "Yedek kaynağa geçildi: " to "Switched to backup source: ", "Oynatma hatası" to "Playback error", "VLC veya MX Player bulunamadı" to "VLC or MX Player was not found",
    "İstasyonlar yüklenemedi:" to "Could not load stations:", "Aramanızla eşleşen istasyon bulunamadı." to "No stations matched your search.",
    "Etkin radyo istasyonu bulunamadı. Sunucu ayarlarından istasyon ekleyebilirsiniz." to "No active radio stations found. Add stations in server settings.",
    "Henüz favori istasyonunuz yok." to "You have no favorite stations yet.", "Aramanızla eşleşen istasyon bulunamadı." to "No stations matched your search.",
    "Henüz favori kanal yok. Yıldız simgesine tıklayın veya kanala basılı tutun." to "No favorite channels yet. Tap the star or long-press a channel.",
    "Canlı TV kanalları yüklenemedi" to "Could not load live TV channels", "Canlı TV yüklenemedi" to "Could not load live TV", "Kanal ara..." to "Search channels...",
    "Ağdaki Atlas sunucuları otomatik aranıyor..." to "Searching the network for Atlas servers...", "Sunucu bulunamadı. " to "No server found. ",
    "Seçilen dosya açılamadı" to "Could not open selected file", "Yedek dışa aktarma" to "Backup export", "Yedeği geri yükleme" to "Restore backup",
    "Otomatik bulundu ve seçildi: " to "Found and selected automatically: ", "sunucu bulundu. Seçmek için birine tıklayın." to " servers found. Select one to connect.",
    "Sunucu araçları" to "Server tools", "Bağlantı Testi" to "Test connection", "Kaydet ve Kullan" to "Save and use",
    "Türkçe (Harici)" to "Turkish (External)", "İngilizce (Harici)" to "English (External)", "Yerel altyazı" to "Local subtitles",
    "Sunucu sayfası yüklenemedi. Sunucu adresini ve ağ bağlantısını kontrol edin." to "Could not load the server page. Check the server address and network connection.",
    "Sunucu TLS sertifikası doğrulanamadı." to "The server TLS certificate could not be verified.", "Kendinden imzalı sunucu sertifikasına güvenilsin mi?" to "Trust the self-signed server certificate?",
    "Yalnızca bu sunucunun size ait olduğunu ve sertifika parmak izini güvenilir bir yoldan doğruladığınızı biliyorsanız devam edin. Doğrulanmamış sertifika kimlik bilgilerinizi ve trafiğinizi açığa çıkarabilir." to "Continue only if you know this server belongs to you and have verified its certificate fingerprint through a trusted channel. An unverified certificate may expose your credentials and traffic.",
    "Bu oturum için güven" to "Trust for this session", "İptal" to "Cancel", "Geri" to "Back", "Ana Profil" to "Main profile",
    "Oynatma sırasında otomatik seçilecek" to "Automatically selected during playback", "Bölümler" to "Episodes",
    "Henüz koleksiyon yok. Kitaplık bölümünden bir koleksiyon oluşturun." to "No collections yet. Create one from the Library section.",
    "Koleksiyon adı" to "Collection name", "Koleksiyonlar bu profile özel olarak kaydedilir." to "Collections are saved for this profile only.", "Oluştur" to "Create",
    "6 saatlik zaman çizelgesi • programa dokunarak hatırlatıcı kurun" to "6-hour timeline • select a program to set a reminder",
    "Kaynak & Ses Seç" to "Select source and audio", "Yayın Ses Kanalları" to "Stream audio tracks", "Altyazı Seçimi" to "Subtitle selection", "Yayın Altyazıları" to "Stream subtitles",
    "İstasyon, tür veya ülke ara" to "Search stations, genres, or countries", "ÇALIYOR" to "PLAYING",
    "Bağlı sunucunun API üzerinden sunduğu işlemleri buradan yönetin. Sunucu cihazındaki Android hizmeti ve sistem ayarları uzaktan değiştirilemez." to "Manage the operations exposed by the connected server API here. Android services and system settings on the server device cannot be changed remotely.",
    "Özel M3U adresi" to "Custom M3U URL", "Özel XMLTV EPG adresi" to "Custom XMLTV EPG URL", "Bölgesel EPG kodu (AZ, BG, CY; TR daima açık)" to "Regional EPG code (AZ, BG, CY; TR always enabled)",
    "Kanal kimliği (sunucu kataloğundan)" to "Channel ID (from server catalog)", "Özel görünen ad (isteğe bağlı)" to "Custom display name (optional)", "Özel grup (isteğe bağlı)" to "Custom group (optional)",
    "İstasyon adı" to "Station name", "İstasyon yayın adresi" to "Station stream URL", "Arayüz dili" to "Interface language",
    "Geri yükleme sunucudaki yedek verilerinin üzerine yazar. Önce mevcut sunucu yedeğini saklayın." to "Restoring overwrites the server's backup data. Save the current server backup first.",
    "Ana Sayfa Bölümleri" to "Home sections", "Bölümleri gizleyin veya oklarla sıralarını değiştirin." to "Hide sections or change their order with the arrows.",
    "Program Hatırlatmaları" to "Program reminders", "İzleme tercihlerinizi ve uygulama verilerinizi dışa aktarın veya daha sonra geri yükleyin. İndirmeler, yerel altyazı dosyaları ve sunucu parolaları yedeğe eklenmez." to "Export your viewing preferences and app data, or restore them later. Downloads, local subtitle files, and server passwords are not included.",
    "Harici Sunucuya Bağlan" to "Connect to external server", "Atlas Sunucusu cihazınızın Wi‑Fi, Ethernet veya Tailscale adresi." to "Your Atlas Server's Wi-Fi, Ethernet, or Tailscale address.",
    "Kullanıcı adı (isteğe bağlı)" to "Username (optional)", "Parola (isteğe bağlı)" to "Password (optional)", "Yönetici API anahtarı (isteğe bağlı)" to "Admin API token (optional)",
    "Anahtar bu cihazda saklanır ve yalnızca seçili sunucuya X-Atlas-Token başlığıyla gönderilir. Anahtar, sunucuda tanımlı yönetici izinlerini verir. Güvenilmeyen ağlarda HTTPS kullanın." to "The token is stored on this device and sent only to the selected server in the X-Atlas-Token header. It grants the admin permissions configured on the server. Use HTTPS on untrusted networks.",
    "Kimlik bilgileri yalnızca bu sunucuya gönderilir. HTTP trafiği şifrelenmez; güvenilmeyen ağlarda HTTPS kullanın." to "Credentials are sent only to this server. HTTP traffic is not encrypted; use HTTPS on untrusted networks.",
    "Yerel ağ (LAN) ve Tailscale taranıyor..." to "Scanning local network (LAN) and Tailscale...", "Yayın Açılamadı" to "Could not start playback",
    "Kitaplığım" to "My library", "Koleksiyon oluştur" to "Create collection", "Koleksiyonu Sil" to "Delete collection",
    "Program rehberinde ara" to "Search the program guide", "Kanal Ara" to "Search channels", "Kanallar" to "Channels", "Canlı TV" to "Live TV",
    "İstasyonlar yüklenemedi: " to "Could not load stations: ", "Radyo yayını açılamadı: " to "Could not start radio: ",
    "İstasyonları arayın, favorilerinize ekleyin ve dinleyin" to "Search stations, add them to favorites, and listen.",
    "Şimdi çalıyor" to "Now playing", "Canlı yayın" to "Live stream", "İzleme Listem (" to "My watchlist (", "Geçmiş (" to "History (",
    "İzleme Listesinde" to "In watchlist", "İzleme Listeme Ekle" to "Add to watchlist", "Koleksiyonlar" to "Collections",
    "Yönetmen: " to "Director: ", "Filmografi & Yapımlar" to "Filmography & credits", "Sayfa " to "Page ",
    "Bu bölüm bulunamadı; başlık detayları açıldı" to "Episode not found; opened title details", "Bölüm bulunamadı" to "Episode not found",
    "HLS canlı/parçalı yayın doğrudan indirilemiyor. Farklı bir MP4/MKV kaynağı deneyin." to "HLS live/segmented streams cannot be downloaded directly. Try another MP4/MKV source.",
    "Bölümü Atlas ile paylaş" to "Share episode with Atlas", "İndirme başlatıldı: " to "Download started: ", "İndirme başlatılamadı: " to "Could not start download: ",
    "Devam Et • S" to "Continue • S", "Bölümü Atlas ile paylaş" to "Share episode with Atlas",
    "Yedek dışa aktarma" to "Backup export", "Yedeği geri yükleme" to "Restore backup", "Ağdaki Atlas sunucuları otomatik aranıyor..." to "Searching the network for Atlas servers...",
    "Kanal tercihi" to "Channel preference", "Önce bir değer girin" to "Enter a value first", "Önce kanal kimliğini girin" to "Enter a channel ID first",
    "Yedek Dışa Aktar" to "Export backup", "Yedekten Geri Yükle" to "Restore backup", "Kaydedildi" to "Saved", "İptal" to "Cancel", "Oluştur" to "Create",
    "Düzenle" to "Edit", "Bitti" to "Done", "İndirilenler" to "Downloads", "Eklenme sırası" to "Date added", "Başlık: A–Z" to "Title: A–Z",
    "Yıl: en yeni" to "Year: newest", "Yıl: en eski" to "Year: oldest", "Sırala: " to "Sort: ", "Animeler" to "Anime",
    "Yeniden Dene" to "Retry", "Aramayı Temizle" to "Clear search", "Aramaya başlayın" to "Start searching", "Kaynağı var" to "Has source",
    "TV kanal kategorileri" to "TV channel categories", "Gizlediğiniz kategoriler Canlı TV listesinden ve program rehberinden kaldırılır. Buradan istediğiniz zaman yeniden görünür yapabilirsiniz." to "Hidden categories are removed from the Live TV list and program guide. You can make them visible again here at any time.",
    "Kategoriler yüklenemedi: " to "Could not load categories: ", "Sunucuda kanal kategorisi bulunamadı." to "No channel categories were found on the server.",
    "Gizli" to "Hidden", "Gösteriliyor" to "Visible",
    "Oynatılabilir" to "Playable", "Kontrol ediliyor" to "Checking", "Trend Olanlar" to "Trending", "Geri" to "Back"
)
private val enToTr = trToEn.entries.associate { it.value to it.key } + mapOf(
    "On-device server" to "Yerel sunucu", "Atlas Server could not be started" to "Atlas sunucusu başlatılamadı"
)

fun localize(text: String, language: String): String {
    if (language == "en") {
        trToEn[text]?.let { return it }
        trToEn.entries.firstOrNull { (source, _) -> text.startsWith(source) }?.let { (source, translated) ->
            return translated + text.removePrefix(source)
        }
        return text
    }
    enToTr[text]?.let { return it }
    enToTr.entries.firstOrNull { (source, _) -> text.startsWith(source) }?.let { (source, translated) ->
        return translated + text.removePrefix(source)
    }
    return text
}

@Composable
fun AppLanguageProvider(language: String, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAppLanguage provides language, content = content)
}

@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: androidx.compose.ui.text.TextStyle = LocalTextStyle.current
) {
    MaterialText(
        text = localize(text, LocalAppLanguage.current), modifier = modifier, color = color,
        fontSize = fontSize, fontStyle = fontStyle, fontWeight = fontWeight, fontFamily = fontFamily,
        letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign,
        lineHeight = lineHeight, overflow = overflow, softWrap = softWrap, maxLines = maxLines,
        minLines = minLines, onTextLayout = onTextLayout, style = style
    )
}
