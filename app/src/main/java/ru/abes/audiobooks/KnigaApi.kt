package ru.abes.audiobooks

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.jsoup.Jsoup
import java.net.URLEncoder

object KnigaApi {
    private const val BASE = "https://knigavuhe.org"
    private val http = OkHttpClient()

    private fun fetch(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36")
            .build()
        http.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Сайт вернул ${response.code}")
            return response.body.string()
        }
    }

    fun search(query: String, page: Int): List<SearchItem> {
        val q = URLEncoder.encode(query, "UTF-8")
        val doc = Jsoup.parse(fetch("$BASE/search/?q=$q&page=$page"), BASE)
        return doc.select("div.bookitem").mapNotNull { el ->
            val href = el.selectFirst("a.bookitem_cover")?.attr("href") ?: return@mapNotNull null
            SearchItem(
                slug = href.trim('/').substringAfterLast('/'),
                title = el.selectFirst("div.bookitem_name a")?.text().orEmpty(),
                author = el.select("span.bookitem_author a").joinToString { it.text() },
                reader = el.select("a[href^='/reader/']").joinToString { it.text() },
                duration = el.selectFirst("span.bookitem_meta_time")?.text().orEmpty(),
                coverUrl = el.selectFirst("img.bookitem_cover_img")?.absUrl("src").orEmpty(),
            )
        }
    }

    fun loadTracks(slug: String): List<Track> {
        val html = fetch("$BASE/book/$slug/")
        val match = Regex("""BookPlayer\(\d+,\s*(\[.*?\])\)""", RegexOption.DOT_MATCHES_ALL)
            .find(html) ?: error("Не найден список файлов книги")
        val array = JSONArray(match.groupValues[1])
        return List(array.length()) { i ->
            val item = array.getJSONObject(i)
            Track(item.getString("title").replace('_', ' ').trim(), item.getString("url"))
        }
    }
}
