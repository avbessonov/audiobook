package ru.abes.audiobooks.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.abes.audiobooks.AppViewModel
import ru.abes.audiobooks.FavoriteBook
import ru.abes.audiobooks.Library

@Composable
fun FavoritesScreen(vm: AppViewModel) {
    val favorites by vm.favorites.collectAsState()
    val folder by vm.folderUri.collectAsState()
    val counts by vm.localCounts.collectAsState()
    val progress by vm.downloadProgress.collectAsState()

    if (favorites.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Пока нет избранных книг. Добавьте их через «Поиск»")
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(favorites, key = { it.slug }) { book ->
            FavoriteCard(vm, book, folder, counts[book.slug] ?: -1, progress.containsKey(book.slug))
        }
    }
}

@Composable
private fun FavoriteCard(vm: AppViewModel, book: FavoriteBook, folder: String?, count: Int, downloading: Boolean) {
    val context = LocalContext.current

    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = book.coverUrl,
                contentDescription = book.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(90.dp).clip(RoundedCornerShape(8.dp)),
            )
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    book.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(book.author, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Длительность: ${book.duration}", style = MaterialTheme.typography.bodySmall)
                Text(
                    when {
                        count < 0 -> "Проверка файлов…"
                        downloading -> "Скачивается…"
                        count == 0 -> "Не скачано"
                        book.tracksCount > 0 -> "Скачано файлов: $count из ${book.tracksCount}"
                        else -> "Скачано файлов: $count"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (count > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (count > 0) {
                        IconButton(onClick = { vm.play(book) }) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Слушать")
                        }
                    } else {
                        IconButton(
                            onClick = { vm.downloadFavorite(book) },
                            enabled = folder != null && !downloading,
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = "Скачать")
                        }
                    }
                    IconButton(
                        onClick = { folder?.let { openFolder(context, it, book.folderName) } },
                        enabled = folder != null && count > 0,
                    ) {
                        Icon(Icons.Filled.Folder, contentDescription = "Открыть папку")
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { vm.removeFavorite(book.slug) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Убрать из избранного")
                    }
                }
            }
        }
    }
}
