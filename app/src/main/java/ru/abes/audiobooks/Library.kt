package ru.abes.audiobooks

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import okhttp3.OkHttpClient
import okhttp3.Request

fun sanitizeName(name: String): String =
    name.replace(Regex("""[\\/:*?"<>|\n\r\t]"""), "_").trim().take(120).ifEmpty { "book" }

object Library {
    private val http = OkHttpClient()
    private val audioExtensions = setOf("mp3", "m4a", "m4b", "aac", "ogg", "opus", "flac", "wav")

    private fun root(context: Context, treeUri: String): DocumentFile? =
        DocumentFile.fromTreeUri(context, Uri.parse(treeUri))

    fun bookDir(context: Context, treeUri: String, name: String): DocumentFile? =
        root(context, treeUri)?.findFile(name)?.takeIf { it.isDirectory }

    fun audioFiles(context: Context, treeUri: String, name: String): List<DocumentFile> =
        bookDir(context, treeUri, name)?.listFiles()
            ?.filter { file ->
                file.isFile && file.name?.substringAfterLast('.', "")?.lowercase() in audioExtensions
            }
            ?.sortedBy { it.name }
            .orEmpty()

    fun download(
        context: Context,
        treeUri: String,
        book: FavoriteBook,
        tracks: List<Track>,
        onProgress: (Int) -> Unit,
    ) {
        val root = root(context, treeUri) ?: error("Папка недоступна")
        val dir = bookDir(context, treeUri, book.folderName)
            ?: root.createDirectory(book.folderName)
            ?: error("Не удалось создать папку")

        tracks.forEachIndexed { i, track ->
            val name = "%02d %s.mp3".format(i + 1, sanitizeName(track.title))
            if (dir.findFile(name) == null) {
                val file = dir.createFile("audio/mpeg", name) ?: error("Не удалось создать файл")
                try {
                    http.newCall(Request.Builder().url(track.url).build()).execute().use { response ->
                        if (!response.isSuccessful) error("Ошибка загрузки: ${response.code}")
                        val out = context.contentResolver.openOutputStream(file.uri)
                            ?: error("Нет доступа к файлу")
                        out.use { output -> response.body.byteStream().use { it.copyTo(output) } }
                    }
                } catch (e: Exception) {
                    file.delete()
                    throw e
                }
            }
            onProgress(i + 1)
        }
    }

    fun openFolderIntent(context: Context, treeUri: String, name: String): Intent? {
        val dir = bookDir(context, treeUri, name) ?: return null
        return Intent(Intent.ACTION_VIEW)
            .setDataAndType(dir.uri, DocumentsContract.Document.MIME_TYPE_DIR)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
