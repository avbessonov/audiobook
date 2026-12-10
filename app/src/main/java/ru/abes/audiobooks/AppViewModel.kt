package ru.abes.audiobooks

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SearchState(
    val query: String = "",
    val items: List<SearchItem> = emptyList(),
    val page: Int = 0,
    val loading: Boolean = false,
    val hasMore: Boolean = false,
    val error: String? = null,
)

data class BookState(
    val item: SearchItem,
    val tracks: List<Track> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
)

data class PlayerState(
    val book: FavoriteBook? = null,
    val chapters: List<String> = emptyList(),
    val index: Int = 0,
    val playing: Boolean = false,
    val position: Long = 0,
    val duration: Long = 0,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SettingsStore(app)

    val favorites = store.favorites.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val folderUri = store.folderUri.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val theme = store.theme.stateIn(viewModelScope, SharingStarted.Eagerly, "system")

    val search = MutableStateFlow(SearchState())
    val book = MutableStateFlow<BookState?>(null)
    val downloadProgress = MutableStateFlow<Map<String, Int>>(emptyMap())
    val player = MutableStateFlow(PlayerState())
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val localCounts = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val refreshTick = MutableStateFlow(0)

    private val exo = ExoPlayer.Builder(app)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                .build(),
            true,
        )
        .build()

    init {
        viewModelScope.launch {
            combine(favorites, folderUri, refreshTick) { favs, tree, _ -> favs to tree }
                .collectLatest { (favs, tree) ->
                    localCounts.value = if (tree == null) {
                        emptyMap()
                    } else {
                        withContext(Dispatchers.IO) {
                            favs.associate { book ->
                                book.slug to Library.audioFiles(getApplication<Application>(), tree, book.folderName).size
                            }
                        }
                    }
                }
        }
        exo.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                player.update { it.copy(playing = isPlaying) }
            }
        })
        viewModelScope.launch {
            while (isActive) {
                player.update {
                    it.copy(
                        position = exo.currentPosition.coerceAtLeast(0),
                        duration = exo.duration.coerceAtLeast(0),
                        index = exo.currentMediaItemIndex,
                        playing = exo.isPlaying,
                    )
                }
                delay(500)
            }
        }
    }

    fun runSearch(query: String, page: Int = 1) {
        if (query.isBlank()) return
        viewModelScope.launch {
            search.update {
                it.copy(
                    query = query,
                    loading = true,
                    error = null,
                    items = if (page == 1) emptyList() else it.items,
                )
            }
            runCatching { withContext(Dispatchers.IO) { KnigaApi.search(query, page) } }
                .onSuccess { list ->
                    search.update {
                        it.copy(
                            items = if (page == 1) list else it.items + list,
                            page = page,
                            loading = false,
                            hasMore = list.isNotEmpty(),
                        )
                    }
                }
                .onFailure { e ->
                    search.update { it.copy(loading = false, error = e.message ?: "Ошибка сети") }
                }
        }
    }

    fun openBook(item: SearchItem) {
        book.value = BookState(item)
        viewModelScope.launch {
            runCatching { withContext(Dispatchers.IO) { KnigaApi.loadTracks(item.slug) } }
                .onSuccess { tracks -> book.update { it?.copy(tracks = tracks, loading = false) } }
                .onFailure { e -> book.update { it?.copy(loading = false, error = e.message) } }
        }
    }

    fun closeBook() {
        book.value = null
    }

    fun addFavorite(item: SearchItem, tracksCount: Int) {
        viewModelScope.launch {
            val current = favorites.value.filterNot { it.slug == item.slug }
            store.saveFavorites(current + item.toFavorite(tracksCount))
        }
    }

    fun removeFavorite(slug: String) {
        viewModelScope.launch {
            store.saveFavorites(favorites.value.filterNot { it.slug == slug })
        }
    }

    fun download(item: SearchItem, tracks: List<Track>) {
        val tree = folderUri.value
        if (tree == null) {
            messages.tryEmit("Сначала выберите папку в настройках")
            return
        }
        val book = item.toFavorite(tracks.size)
        viewModelScope.launch {
            downloadProgress.update { it + (item.slug to 0) }
            runCatching {
                withContext(Dispatchers.IO) {
                    Library.download(getApplication<Application>(), tree, book, tracks) { done ->
                        downloadProgress.update { it + (item.slug to done) }
                    }
                }
            }
                .onSuccess { messages.tryEmit("Скачано: ${book.title}") }
                .onFailure { messages.tryEmit("Ошибка загрузки: ${it.message}") }
            downloadProgress.update { it - item.slug }
            refreshTick.update { it + 1 }
        }
    }

    fun play(book: FavoriteBook) {
        val tree = folderUri.value ?: run {
            messages.tryEmit("Папка не выбрана")
            return
        }
        viewModelScope.launch {
            val files = withContext(Dispatchers.IO) {
                Library.audioFiles(getApplication<Application>(), tree, book.folderName)
            }
            if (files.isEmpty()) {
                messages.tryEmit("Файлы не найдены. Скачайте книгу")
                return@launch
            }
            exo.setMediaItems(files.map { MediaItem.fromUri(it.uri) })
            exo.prepare()
            exo.play()
            player.value = PlayerState(
                book = book,
                chapters = files.map { chapterTitle(it.name.orEmpty()) },
            )
        }
    }

    fun togglePlay() {
        if (exo.isPlaying) exo.pause() else exo.play()
    }

    fun playChapter(index: Int) {
        exo.seekTo(index, 0L)
        exo.play()
    }

    fun nextTrack() = exo.seekToNext()

    fun prevTrack() = exo.seekToPrevious()

    fun seekBy(deltaMs: Long) {
        val max = if (exo.duration > 0) exo.duration else Long.MAX_VALUE
        exo.seekTo((exo.currentPosition + deltaMs).coerceIn(0, max))
    }

    fun seekTo(positionMs: Long) = exo.seekTo(positionMs)

    fun setFolder(uri: android.net.Uri) {
        getApplication<Application>().contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        viewModelScope.launch { store.setFolder(uri.toString()) }
    }

    fun setTheme(value: String) {
        viewModelScope.launch { store.setTheme(value) }
    }

    override fun onCleared() {
        exo.release()
    }

    private fun chapterTitle(fileName: String): String =
        fileName.substringBeforeLast('.').replace(Regex("^\\d+\\s*"), "").trim()
}
