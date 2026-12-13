package ru.abes.audiobooks.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ru.abes.audiobooks.AppViewModel
import ru.abes.audiobooks.SiteMode

private val THEME_OPTIONS = listOf(
    "system" to "Как в системе",
    "light" to "Светлая",
    "dark" to "Тёмная",
)

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val folder by vm.folderUri.collectAsState()
    val theme by vm.theme.collectAsState()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.setFolder(uri)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Папка для скачанных книг", style = MaterialTheme.typography.titleMedium)
        Text(
            folder?.let { folderLabel(context, it) } ?: "Не выбрана",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            "Файлы сохраняются в выбранную папку и видны в файловом менеджере",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = { picker.launch(null) }) {
            Text("Выбрать папку")
        }

        Spacer(Modifier.size(16.dp))
        Text("Тема", style = MaterialTheme.typography.titleMedium)
        THEME_OPTIONS.forEach { (value, label) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = theme == value,
                        onClick = { vm.setTheme(value) },
                        role = Role.RadioButton,
                    )
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = theme == value, onClick = null)
                Spacer(Modifier.size(8.dp))
                Text(label)
            }
        }

        Spacer(Modifier.size(16.dp))
        Text("Аккаунт knigavuhe.org", style = MaterialTheme.typography.titleMedium)
        Text(
            "Войдите, чтобы перенести книги с полки сайта в «Избранное». Книги не скачиваются автоматически.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onClick = { vm.openSite(SiteMode.LOGIN) }, modifier = Modifier.fillMaxWidth()) {
            Text("Войти на сайт")
        }
        OutlinedButton(onClick = { vm.openSite(SiteMode.SHELF) }, modifier = Modifier.fillMaxWidth()) {
            Text("Импортировать полку в «Избранное»")
        }
        TextButton(onClick = vm::logout) {
            Text("Выйти из аккаунта")
        }
    }
}
