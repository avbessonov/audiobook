package ru.abes.audiobooks

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "settings")

data class Progress(val index: Int, val position: Long)

class SettingsStore(private val context: Context) {
    private val folderKey = stringPreferencesKey("folder_uri")
    private val themeKey = stringPreferencesKey("theme")
    private val favoritesKey = stringPreferencesKey("favorites")
    private val progressKey = stringPreferencesKey("progress")
    private val lastBookKey = stringPreferencesKey("last_book")

    val folderUri: Flow<String?> = context.dataStore.data.map { it[folderKey] }
    val theme: Flow<String> = context.dataStore.data.map { it[themeKey] ?: "system" }
    val favorites: Flow<List<FavoriteBook>> = context.dataStore.data.map { decode(it[favoritesKey]) }

    suspend fun setFolder(uri: String) {
        context.dataStore.edit { it[folderKey] = uri }
    }

    suspend fun setTheme(value: String) {
        context.dataStore.edit { it[themeKey] = value }
    }

    suspend fun saveFavorites(list: List<FavoriteBook>) {
        context.dataStore.edit { it[favoritesKey] = encode(list) }
    }

    suspend fun lastBook(): String? = context.dataStore.data.first()[lastBookKey]

    suspend fun readProgress(slug: String): Progress? =
        decodeProgress(context.dataStore.data.first()[progressKey])[slug]

    suspend fun saveProgress(slug: String, progress: Progress) {
        context.dataStore.edit { prefs ->
            val all = decodeProgress(prefs[progressKey]).toMutableMap()
            all[slug] = progress
            prefs[progressKey] = encodeProgress(all)
            prefs[lastBookKey] = slug
        }
    }

    private fun encodeProgress(map: Map<String, Progress>): String {
        val obj = JSONObject()
        map.forEach { (slug, p) ->
            obj.put(slug, JSONObject().put("index", p.index).put("position", p.position))
        }
        return obj.toString()
    }

    private fun decodeProgress(raw: String?): Map<String, Progress> {
        if (raw.isNullOrBlank()) return emptyMap()
        val obj = JSONObject(raw)
        return obj.keys().asSequence().associateWith { key ->
            val p = obj.getJSONObject(key)
            Progress(p.getInt("index"), p.getLong("position"))
        }
    }

    private fun encode(list: List<FavoriteBook>): String {
        val array = JSONArray()
        list.forEach { b ->
            array.put(
                JSONObject()
                    .put("slug", b.slug)
                    .put("title", b.title)
                    .put("author", b.author)
                    .put("reader", b.reader)
                    .put("duration", b.duration)
                    .put("coverUrl", b.coverUrl)
                    .put("folderName", b.folderName)
                    .put("tracksCount", b.tracksCount)
            )
        }
        return array.toString()
    }

    private fun decode(raw: String?): List<FavoriteBook> {
        if (raw.isNullOrBlank()) return emptyList()
        val array = JSONArray(raw)
        return List(array.length()) { i ->
            val o = array.getJSONObject(i)
            FavoriteBook(
                slug = o.getString("slug"),
                title = o.getString("title"),
                author = o.getString("author"),
                reader = o.getString("reader"),
                duration = o.getString("duration"),
                coverUrl = o.getString("coverUrl"),
                folderName = o.getString("folderName"),
                tracksCount = o.getInt("tracksCount"),
            )
        }
    }
}
