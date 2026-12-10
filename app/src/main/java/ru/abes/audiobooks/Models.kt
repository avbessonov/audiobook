package ru.abes.audiobooks

data class SearchItem(
    val slug: String,
    val title: String,
    val author: String,
    val reader: String,
    val duration: String,
    val coverUrl: String,
)

data class Track(val title: String, val url: String)

data class FavoriteBook(
    val slug: String,
    val title: String,
    val author: String,
    val reader: String,
    val duration: String,
    val coverUrl: String,
    val folderName: String,
    val tracksCount: Int,
)

fun SearchItem.toFavorite(tracksCount: Int) = FavoriteBook(
    slug = slug,
    title = title,
    author = author,
    reader = reader,
    duration = duration,
    coverUrl = coverUrl,
    folderName = sanitizeName(title),
    tracksCount = tracksCount,
)
