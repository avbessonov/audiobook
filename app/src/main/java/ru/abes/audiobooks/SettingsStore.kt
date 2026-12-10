package ru.abes.audiobooks

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {
    private val folderKey = stringPreferencesKey("folder_uri")
    private val themeKey = stringPreferencesKey("theme")
    private val favoritesKey = stringPreferencesKey("favorites")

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
