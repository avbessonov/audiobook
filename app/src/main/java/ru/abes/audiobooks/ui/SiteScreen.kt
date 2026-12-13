package ru.abes.audiobooks.ui

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import ru.abes.audiobooks.AppViewModel
import ru.abes.audiobooks.SiteMode

private const val BASE_URL = "https://knigavuhe.org"
private const val SHELF_URL = "$BASE_URL/shelf/"
private const val LOGIN_URL = "$BASE_URL/login/"
private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36"

private val SCRAPE_SHELF_JS = """
(async () => {
  const wait = ms => new Promise(r => setTimeout(r, ms));
  const list = () => document.querySelectorAll('#books_list .bookitem');
  let prev = -1, same = 0;
  for (let i = 0; i < 80 && same < 4; i++) {
    const more = document.querySelector('#books_list__pn_show_more');
    if (more && more.offsetParent !== null) more.click();
    window.scrollTo(0, document.body.scrollHeight);
    await wait(700);
    const n = list().length;
    same = n === prev ? same + 1 : 0;
    prev = n;
  }
  const items = [...list()].map(el => {
    const link = el.querySelector('a.bookitem_cover');
    const texts = sel => [...el.querySelectorAll(sel)].map(a => a.textContent.trim()).join(', ');
    const name = el.querySelector('.bookitem_name a');
    const time = [...el.querySelectorAll('*')].find(n => n.children.length === 0 && /\d+\s*(час|минут|секунд)/.test(n.textContent));
    const img = el.querySelector('img.bookitem_cover_img');
    return {
      slug: link ? link.getAttribute('href').split('/').filter(Boolean).pop() : '',
      title: name ? name.textContent.trim() : '',
      author: texts('a[href^="/author/"]'),
      reader: texts('a[href^="/reader/"]'),
      duration: time ? time.textContent.trim() : '',
      cover: img ? img.src : ''
    };
  }).filter(i => i.slug);
  Android.onShelf(JSON.stringify(items));
})();
""".trimIndent()

private class ShelfBridge(private val onResult: (String) -> Unit) {
    @JavascriptInterface
    fun onShelf(json: String) {
        onResult(json)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SiteScreen(vm: AppViewModel, mode: SiteMode) {
    var status by remember { mutableStateOf<String?>(null) }
    var needLogin by remember { mutableStateOf(false) }

    BackHandler { vm.closeSite() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (mode == SiteMode.LOGIN) "Вход на сайт" else "Импорт полки",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 8.dp).weight(1f),
            )
            if (mode == SiteMode.LOGIN) {
                TextButton(onClick = vm::closeSite) { Text("Готово") }
            } else {
                TextButton(onClick = vm::closeSite) { Text("Отмена") }
            }
        }

        status?.let {
            Text(it, modifier = Modifier.padding(horizontal = 16.dp))
        }
        if (needLogin && mode == SiteMode.SHELF) {
            Button(
                onClick = { vm.openSite(SiteMode.LOGIN) },
                modifier = Modifier.padding(16.dp),
            ) {
                Text("Войти на сайт")
            }
        }

        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.userAgentString = DESKTOP_USER_AGENT
                    CookieManager.getInstance().setAcceptCookie(true)
                    addJavascriptInterface(ShelfBridge { json -> vm.onShelfScraped(json) }, "Android")
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            val current = url.orEmpty()
                            if (mode != SiteMode.SHELF) return
                            if (current.contains("/login")) {
                                needLogin = true
                                status = "Нужен вход в аккаунт. Войдите и откройте импорт снова"
                            } else if (current.contains("/shelf")) {
                                needLogin = false
                                status = "Загружаем полку и прокручиваем список…"
                                view?.evaluateJavascript(SCRAPE_SHELF_JS, null)
                            }
                        }
                    }
                    loadUrl(if (mode == SiteMode.LOGIN) LOGIN_URL else SHELF_URL)
                }
            },
        )
    }
}
