package app.atlas.tv.data

import android.content.Context
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import app.atlas.tv.AtlasApp
import app.atlas.tv.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONObject
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class SpotifyPlaylist(val id: String, val name: String, val description: String, val imageUrl: String, val trackCount: Int)
data class SpotifyPlaylistTrack(val id: String, val title: String, val artist: String, val imageUrl: String, val durationMs: Long)

/** Spotify Web API access via Authorization Code + PKCE. No client secret is used by the app. */
object SpotifyClient {
    val authMessage = MutableStateFlow<String?>(null)
    const val REDIRECT_URI = "app.atlas.tv://spotify-callback"
    private const val AUTH_URL = "https://accounts.spotify.com/authorize"
    private const val TOKEN_URL = "https://accounts.spotify.com/api/token"
    private const val API_URL = "https://api.spotify.com/v1"
    private const val STORE = "spotify_secure_tokens"
    private const val TOKEN_KEY = "token_blob"
    private const val KEY_ALIAS = "atlas.spotify.tokens.v1"
    private const val PENDING_STORE = "spotify_oauth_pending"

    private data class Tokens(val access: String, val refresh: String, val expiresAtMs: Long)

    fun authorizationUrl(context: Context): Uri {
        val verifier = randomUrlSafe(64)
        val challenge = Base64.encodeToString(
            MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        val state = randomUrlSafe(24)
        context.getSharedPreferences(PENDING_STORE, Context.MODE_PRIVATE).edit()
            .putString("verifier", verifier).putString("state", state).apply()
        return Uri.parse(AUTH_URL).buildUpon()
            .appendQueryParameter("client_id", BuildConfig.SPOTIFY_CLIENT_ID)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("state", state)
            .appendQueryParameter("scope", "user-read-private playlist-read-private playlist-read-collaborative user-library-read")
            .build()
    }

    suspend fun completeAuthorization(context: Context, callback: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val pending = context.getSharedPreferences(PENDING_STORE, Context.MODE_PRIVATE)
            val expectedState = pending.getString("state", null)
            val verifier = pending.getString("verifier", null)
            require(callback.getQueryParameter("state") == expectedState && !expectedState.isNullOrBlank()) { "Spotify sign-in state did not match" }
            callback.getQueryParameter("error")?.let { throw IllegalStateException("Spotify sign-in cancelled: $it") }
            val code = callback.getQueryParameter("code") ?: error("Spotify did not return an authorization code")
            require(!verifier.isNullOrBlank()) { "Sign-in expired; please try again" }
            val body = FormBody.Builder()
                .add("client_id", BuildConfig.SPOTIFY_CLIENT_ID)
                .add("grant_type", "authorization_code")
                .add("code", code)
                .add("redirect_uri", REDIRECT_URI)
                .add("code_verifier", verifier)
                .build()
            val request = Request.Builder().url(TOKEN_URL).post(body).build()
            val tokens = AtlasApp.instance.repository.httpClient.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                check(response.isSuccessful) { spotifyError(text, "Spotify authorization failed", response.code) }
                parseTokens(JSONObject(text), null)
            }
            saveTokens(context, tokens)
            pending.edit().clear().apply()
            Unit
        }
    }

    suspend fun signOut(context: Context) = withContext(Dispatchers.IO) {
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().remove(TOKEN_KEY).apply()
        deleteEncryptionKey()
    }

    suspend fun isSignedIn(context: Context): Boolean = withContext(Dispatchers.IO) { readTokens(context) != null }

    suspend fun loadPlaylists(context: Context): List<SpotifyPlaylist> = withContext(Dispatchers.IO) {
        val token = validAccessToken(context)
        val request = Request.Builder().url("$API_URL/me/playlists?limit=50")
            .header("Authorization", "Bearer $token").get().build()
        AtlasApp.instance.repository.httpClient.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            check(response.isSuccessful) { spotifyError(text, "Could not load Spotify playlists", response.code) }
            val items = JSONObject(text).optJSONArray("items") ?: return@use emptyList()
            buildList {
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val id = item.optString("id")
                    if (id.isBlank()) continue
                    val images = item.optJSONArray("images")
                    add(SpotifyPlaylist(
                        id = id,
                        name = item.optString("name", "Untitled playlist"),
                        description = item.optString("description"),
                        imageUrl = images?.optJSONObject(0)?.optString("url").orEmpty(),
                        trackCount = item.optJSONObject("tracks")?.optInt("total", 0) ?: 0
                    ))
                }
            }
        }
    }

    suspend fun loadPlaylistTracks(context: Context, playlistId: String): List<SpotifyPlaylistTrack> = withContext(Dispatchers.IO) {
        val token = validAccessToken(context)
        val request = Request.Builder().url("$API_URL/playlists/${Uri.encode(playlistId)}/tracks?limit=100")
            .header("Authorization", "Bearer $token").get().build()
        AtlasApp.instance.repository.httpClient.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            check(response.isSuccessful) { spotifyError(text, "Could not load playlist tracks", response.code) }
            val items = JSONObject(text).optJSONArray("items") ?: return@use emptyList()
            buildList {
                for (i in 0 until items.length()) {
                    val track = items.optJSONObject(i)?.optJSONObject("track") ?: continue
                    val id = track.optString("id")
                    val name = track.optString("name")
                    if (name.isBlank()) continue
                    val artists = track.optJSONArray("artists")
                    val artistNames = mutableListOf<String>()
                    if (artists != null) for (j in 0 until artists.length()) {
                        val artistName = artists.optJSONObject(j)?.optString("name").orEmpty()
                        if (artistName.isNotBlank()) artistNames += artistName
                    }
                    val artist = artistNames.joinToString(", ")
                    val album = track.optJSONObject("album")
                    val images = album?.optJSONArray("images")
                    add(SpotifyPlaylistTrack(id, name, artist, images?.optJSONObject(0)?.optString("url").orEmpty(), track.optLong("duration_ms")))
                }
            }
        }
    }

    private suspend fun validAccessToken(context: Context): String {
        val current = readTokens(context) ?: error("Spotify is not connected")
        if (current.expiresAtMs > System.currentTimeMillis() + 60_000) return current.access
        if (current.refresh.isBlank()) error("Spotify session expired; reconnect your account")
        val body = FormBody.Builder()
            .add("client_id", BuildConfig.SPOTIFY_CLIENT_ID)
            .add("grant_type", "refresh_token")
            .add("refresh_token", current.refresh)
            .build()
        val request = Request.Builder().url(TOKEN_URL).post(body).build()
        val updated = AtlasApp.instance.repository.httpClient.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            check(response.isSuccessful) { spotifyError(text, "Spotify session refresh failed", response.code) }
            parseTokens(JSONObject(text), current.refresh)
        }
        saveTokens(context, updated)
        return updated.access
    }

    private fun parseTokens(json: JSONObject, oldRefresh: String?): Tokens {
        val access = json.optString("access_token")
        require(access.isNotBlank()) { "Spotify returned an empty access token" }
        return Tokens(access, json.optString("refresh_token").ifBlank { oldRefresh.orEmpty() },
            System.currentTimeMillis() + json.optLong("expires_in", 3600) * 1000L)
    }

    private fun saveTokens(context: Context, tokens: Tokens) {
        val plain = JSONObject().put("access", tokens.access).put("refresh", tokens.refresh).put("expires", tokens.expiresAtMs).toString()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, encryptionKey())
        val encrypted = cipher.iv + cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit()
            .putString(TOKEN_KEY, Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
    }

    private fun readTokens(context: Context): Tokens? {
        return runCatching {
            val raw = context.getSharedPreferences(STORE, Context.MODE_PRIVATE).getString(TOKEN_KEY, null) ?: return null
            val bytes = Base64.decode(raw, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, encryptionKey(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
            val json = JSONObject(String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)), Charsets.UTF_8))
            Tokens(json.getString("access"), json.optString("refresh"), json.getLong("expires"))
        }.getOrNull()
    }

    private fun encryptionKey(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return generator.generateKey()
    }

    private fun deleteEncryptionKey() {
        runCatching { KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(KEY_ALIAS) } }
    }

    private fun randomUrlSafe(length: Int): String {
        val bytes = ByteArray(length).also(SecureRandom()::nextBytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun spotifyError(body: String, fallback: String, httpCode: Int): String {
        val detail = runCatching {
            val root = JSONObject(body)
            val error = root.opt("error")
            when (error) {
                is JSONObject -> error.optString("message").takeIf(String::isNotBlank)
                    ?: error.optString("error_description").takeIf(String::isNotBlank)
                is String -> error.takeIf(String::isNotBlank)
                else -> null
            } ?: root.optString("error_description").takeIf(String::isNotBlank)
        }.getOrNull()
        return "$fallback (HTTP $httpCode)${detail?.let { ": $it" } ?: ""}"
    }
}
