package ru.abes.audiobooks.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay30
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import ru.abes.audiobooks.AppViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(vm: AppViewModel) {
    val state by vm.player.collectAsState()
    var showChapters by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf<Float?>(null) }

    val book = state.book
    if (book == null) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("Ничего не играет. Выберите книгу во вкладке «Избранное»", textAlign = TextAlign.Center)
        }
        return
    }

    val duration = state.duration.coerceAtLeast(1)
    val sliderValue = dragging ?: (state.position.toFloat() / duration).coerceIn(0f, 1f)
    val shownPosition = dragging?.let { (it * duration).toLong() } ?: state.position

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AsyncImage(
            model = book.coverUrl,
            contentDescription = book.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(260.dp).clip(RoundedCornerShape(16.dp)),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            book.title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(book.author, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        Text(
            state.chapters.getOrElse(state.index) { "" },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.weight(1f))

        Slider(
            value = sliderValue,
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let { vm.seekTo((it * duration).toLong()) }
                dragging = null
            },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(shownPosition), style = MaterialTheme.typography.labelMedium)
            Text(formatTime(state.duration), style = MaterialTheme.typography.labelMedium)
        }

        Spacer(Modifier.height(16.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = vm::prevTrack) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "Предыдущий файл")
            }
            IconButton(onClick = { vm.seekBy(-30_000) }) {
                Icon(Icons.Filled.Replay30, contentDescription = "Назад на 30 секунд")
            }
            FilledIconButton(onClick = vm::togglePlay, modifier = Modifier.size(72.dp)) {
                Icon(
                    if (state.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (state.playing) "Пауза" else "Играть",
                    modifier = Modifier.size(40.dp),
                )
            }
            IconButton(onClick = { vm.seekBy(30_000) }) {
                Icon(Icons.Filled.Forward30, contentDescription = "Вперёд на 30 секунд")
            }
            IconButton(onClick = vm::nextTrack) {
                Icon(Icons.Filled.SkipNext, contentDescription = "Следующий файл")
            }
        }

        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = { showChapters = true }) {
            Icon(Icons.AutoMirrored.Filled.List, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text("Оглавление")
        }
    }

    if (showChapters) {
        ModalBottomSheet(onDismissRequest = { showChapters = false }) {
            LazyColumn {
                itemsIndexed(state.chapters) { i, name ->
                    ListItem(
                        headlineContent = { Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        supportingContent = {
                            if (i == state.index) Text("Сейчас играет", color = MaterialTheme.colorScheme.primary)
                        },
                        modifier = Modifier.clickable {
                            vm.playChapter(i)
                            showChapters = false
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}
