package com.everybuy.mobile.updater

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.updaterStore by preferencesDataStore("everybuy_updater")

private val CHANNEL_KEY = stringPreferencesKey("update_channel")
private val DISMISSED_TAG_KEY = stringPreferencesKey("dismissed_release_tag")
private val LAST_CHECKED_AT_KEY = longPreferencesKey("last_checked_at_millis")
private val ETAG_KEY = stringPreferencesKey("releases_etag")
private val CACHED_RELEASES_KEY = stringPreferencesKey("cached_releases_json")

data class StoredUpdaterState(
    val channel: UpdateChannel?,
    val dismissedTag: String?,
    val lastCheckedAtMillis: Long?,
    val etag: String?,
    val cachedReleases: List<GitHubReleaseDto>,
)

@Singleton
class UpdatePreferences @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val store = context.updaterStore
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    val channelFlow: Flow<UpdateChannel?> = store.data.map { prefs ->
        prefs[CHANNEL_KEY]?.let { raw -> runCatching { UpdateChannel.valueOf(raw) }.getOrNull() }
    }

    val lastCheckedAtFlow: Flow<Long?> = store.data.map { prefs -> prefs[LAST_CHECKED_AT_KEY] }

    suspend fun readSnapshot(): StoredUpdaterState {
        val prefs = store.data.first()
        val channel = prefs[CHANNEL_KEY]?.let { raw -> runCatching { UpdateChannel.valueOf(raw) }.getOrNull() }
        val cachedJson = prefs[CACHED_RELEASES_KEY]
        val cached = if (cachedJson.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching { json.decodeFromString<List<GitHubReleaseDto>>(cachedJson) }.getOrDefault(emptyList())
        }
        return StoredUpdaterState(
            channel = channel,
            dismissedTag = prefs[DISMISSED_TAG_KEY],
            lastCheckedAtMillis = prefs[LAST_CHECKED_AT_KEY],
            etag = prefs[ETAG_KEY],
            cachedReleases = cached,
        )
    }

    suspend fun setChannel(channel: UpdateChannel) {
        store.edit { it[CHANNEL_KEY] = channel.name }
    }

    suspend fun setDismissedTag(tag: String?) {
        store.edit { prefs ->
            if (tag.isNullOrBlank()) prefs.remove(DISMISSED_TAG_KEY) else prefs[DISMISSED_TAG_KEY] = tag
        }
    }

    suspend fun saveReleasesCache(
        releases: List<GitHubReleaseDto>,
        etag: String?,
        checkedAtMillis: Long,
    ) {
        val encoded = runCatching { json.encodeToString(releases) }.getOrNull()
        store.edit { prefs ->
            prefs[LAST_CHECKED_AT_KEY] = checkedAtMillis
            if (etag != null) prefs[ETAG_KEY] = etag else prefs.remove(ETAG_KEY)
            if (encoded != null) prefs[CACHED_RELEASES_KEY] = encoded
        }
    }

    suspend fun touchLastChecked(checkedAtMillis: Long) {
        store.edit { it[LAST_CHECKED_AT_KEY] = checkedAtMillis }
    }
}
