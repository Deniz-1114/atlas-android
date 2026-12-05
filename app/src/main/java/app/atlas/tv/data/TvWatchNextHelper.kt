package app.atlas.tv.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import app.atlas.tv.ui.theme.isTvDevice

/**
 * Syncs Atlas's "Devam Et" progress to the Android TV / Google TV home screen "Watch Next" channel.
 * Requires `com.android.providers.tv.permission.WRITE_EPG_DATA` in AndroidManifest.xml.
 */
object TvWatchNextHelper {

    private val WATCH_NEXT_URI: Uri = Uri.parse("content://android.media.tv/watch_next_program")

    fun syncWatchNext(context: Context, item: ContinueWatchingItem) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !isTvDevice(context)) return
        runCatching {
            val resolver = context.contentResolver
            val internalId = item.key
            val existingId = findWatchNextRowId(context, internalId)

            val deepLink = Uri.Builder()
                .scheme("atlas")
                .authority("open")
                .appendQueryParameter("type", item.mediaType)
                .appendQueryParameter("id", item.tmdbId.toString())
                .appendQueryParameter("s", item.season.toString())
                .appendQueryParameter("e", item.episode.toString())
                .build()
                .toString()

            val programType = if (item.mediaType == "movie") 0 else 2 // TYPE_MOVIE = 0, TYPE_TV_EPISODE = 2
            val values = ContentValues().apply {
                put("internal_provider_id", internalId)
                put("type", programType)
                put("title", item.title)
                if (item.subtitle.isNotBlank()) {
                    put("short_description", item.subtitle)
                }
                val artwork = item.backdropUrl.ifBlank { item.posterUrl }
                if (artwork.isNotBlank()) {
                    put("poster_art_uri", artwork)
                    put("poster_art_aspect_ratio", if (item.backdropUrl.isNotBlank()) 0 else 2)
                }
                put("intent_uri", deepLink)
                put("watch_next_type", 0) // WATCH_NEXT_TYPE_CONTINUE
                put("last_engagement_time_utc_millis", item.updatedAtMs)
                if (item.durationMs > 0L) {
                    put("duration_millis", item.durationMs.toInt())
                }
                if (item.positionMs > 0L) {
                    put("last_playback_position_millis", item.positionMs.toInt())
                }
            }

            if (existingId != null) {
                resolver.update(ContentUris.withAppendedId(WATCH_NEXT_URI, existingId), values, null, null)
            } else {
                resolver.insert(WATCH_NEXT_URI, values)
            }
        }
    }

    fun removeWatchNext(context: Context, internalId: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !isTvDevice(context)) return
        if (internalId.isBlank()) return
        runCatching {
            val existingId = findWatchNextRowId(context, internalId) ?: return
            context.contentResolver.delete(
                ContentUris.withAppendedId(WATCH_NEXT_URI, existingId),
                null,
                null
            )
        }
    }

    private fun findWatchNextRowId(context: Context, internalId: String): Long? {
        return runCatching {
            context.contentResolver.query(
                WATCH_NEXT_URI,
                arrayOf("_id", "internal_provider_id"),
                null,
                null,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex("_id")
                val providerIdx = cursor.getColumnIndex("internal_provider_id")
                if (idIdx < 0 || providerIdx < 0) return@use null
                while (cursor.moveToNext()) {
                    if (cursor.getString(providerIdx) == internalId) {
                        return@use cursor.getLong(idIdx)
                    }
                }
                null
            }
        }.getOrNull()
    }
}
