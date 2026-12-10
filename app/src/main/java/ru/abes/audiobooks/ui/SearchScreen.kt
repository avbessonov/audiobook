package ru.abes.audiobooks.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.abes.audiobooks.AppViewModel
import ru.abes.audiobooks.BookState
import ru.abes.audiobooks.Library
import ru.abes.audiobooks.SearchItem
import ru.abes.audiobooks.sanitizeName

@Composable
fun SearchScreen(vm: AppViewModel) {
    val state by vm.search.collectAsState()
    var query by rememberSaveable { mutableStateOf(state.query) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("Название, автор или чтец") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { vm.runSearch(query) }),
            )
            IconButton(onClick = { vm.runSearch(query) }) {
                Icon(Icons.Filled.Search, contentDescription = "Искать")
            }
        }

        if (state.loading) {
            LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp))
        }
        state.error?.let {
            Text("Ошибка: $it", color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp))
        }
        if (!state.loading && state.error == null && state.query.isNotEmpty() && state.items.isEmpty()) {
            Text("Ничего не найдено", modifier = Modifier.padding(vertical = 8.dp))
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp),
        ) {
            items(state.items, key = { it.slug }) { item ->
                SearchCard(item) { vm.openBook(item) }
            }
            if (state.hasMore && !state.loading) {
                item {
                    OutlinedButton(
                        onClick = { vm.runSearch(state.query, state.page + 1) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Показать ещё")
                    }
                }
            }
        }
    }

    vm.book.collectAsState().value?.let { BookSheet(vm, it) }
}

@Composable
private fun SearchCard(item: SearchItem, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = item.coverUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(70.dp).clip(RoundedCornerShape(8.dp)),
            )
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(item.author, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (item.reader.isNotBlank()) {
                    Text("Читает: ${item.reader}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(item.duration, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BookSheet(vm: AppViewModel, state: BookState) {
    val favorites by vm.favorites.collectAsState()
    val folder by vm.folderUri.collectAsState()
    val progress by vm.downloadProgress.collectAsState()
    val context = LocalContext.current
    val item = state.item
    val isFavorite = favorites.any { it.slug == item.slug }
    val done = progress[item.slug]

    val localCount by produceState(initialValue = -1, item, folder, done) {
        value = if (folder == null) 0 else withContext(Dispatchers.IO) {
            Library.audioFiles(context, folder!!, sanitizeName(item.title)).size
        }
    }

    ModalBottomSheet(onDismissRequest = vm::closeBook) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = item.coverUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(110.dp).clip(RoundedCornerShape(10.dp)),
                )
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                    Text(item.author, style = MaterialTheme.typography.bodyMedium)
                    if (item.reader.isNotBlank()) {
                        Text("Читает: ${item.reader}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("Длительность: ${item.duration}", style = MaterialTheme.typography.bodySmall)
                    if (!state.loading && state.error == null) {
                        Text("Файлов: ${state.tracks.size}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            HorizontalDivider()

            when {
                state.loading -> CircularProgressIndicator()
                state.error != null -> Text(
                    "Не удалось загрузить список файлов: ${state.error}",
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (done != null && state.tracks.isNotEmpty()) {
                Text("Скачано $done из ${state.tracks.size}")
                LinearProgressIndicator(
                    progress = { done.toFloat() / state.tracks.size },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (localCount > 0) {
                Text("Уже скачано файлов: $localCount")
            }

            Button(
                onClick = { vm.download(item, state.tracks) },
                enabled = state.tracks.isNotEmpty() && done == null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Download, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Скачать в папку")
            }

            OutlinedButton(
                onClick = {
                    if (isFavorite) vm.removeFavorite(item.slug)
                    else vm.addFavorite(item, state.tracks.size)
                },
                enabled = state.tracks.isNotEmpty() || isFavorite,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = null,
                )
                Spacer(Modifier.size(8.dp))
                Text(if (isFavorite) "В избранном" else "Добавить в избранное")
            }

            if (folder == null) {
                Text(
                    "Папка для загрузки не выбрана — откройте «Настройки»",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
