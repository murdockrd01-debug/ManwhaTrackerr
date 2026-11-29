package com.manhwatracker.app

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.manhwatracker.app.data.SiteUrl
import com.manhwatracker.app.ext.ExtensionHost

/**
 * Abre la web de una fuente dentro de la app para resolver la verificación anti-robot o iniciar sesión.
 * Usa el mismo "navegador" y las mismas cookies que las fuentes, así que al terminar basta con reintentar.
 */
class SiteActivity : ComponentActivity() {
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemeState.load(this)
        val url = SiteUrl.safe(intent.getStringExtra(EXTRA_URL))
        if (url == null) { finish(); return }
        val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        val ua = runCatching { ExtensionHost.network(applicationContext).defaultUserAgentProvider() }.getOrNull()

        setContent {
            ManhwaTheme {
                Surface(Modifier.fillMaxSize()) {
                    var loading by remember { mutableStateOf(true) }
                    var web by remember { mutableStateOf<WebView?>(null) }
                    var canBack by remember { mutableStateOf(false) }
                    BackHandler(enabled = canBack) { web?.goBack() }
                    Column(Modifier.fillMaxSize().statusBarsPadding()) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(title.ifBlank { "Sitio" }, fontWeight = FontWeight.Bold)
                                Text(SiteUrl.host(url), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Button(onClick = { finishAndFlush() }) { Text("Listo") }
                        }
                        Text(
                            "Si la página pide verificar que eres humano o iniciar sesión, hazlo aquí. Al terminar toca Listo y reintenta en la fuente.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                WebView(ctx).also { wv ->
                                    wv.settings.javaScriptEnabled = true
                                    wv.settings.domStorageEnabled = true
                                    wv.settings.allowFileAccess = false
                                    wv.settings.allowContentAccess = false
                                    if (ua != null) wv.settings.userAgentString = ua
                                    CookieManager.getInstance().setAcceptCookie(true)
                                    CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true)
                                    wv.webViewClient = object : WebViewClient() {
                                        override fun onPageStarted(view: WebView, u: String?, favicon: Bitmap?) { loading = true }
                                        override fun onPageFinished(view: WebView, u: String?) { loading = false; canBack = view.canGoBack() }
                                    }
                                    wv.loadUrl(url)
                                    web = wv
                                }
                            },
                            onRelease = { it.destroy() }
                        )
                    }
                }
            }
        }
    }

    private fun finishAndFlush() {
        CookieManager.getInstance().flush()
        finish()
    }

    override fun onPause() {
        CookieManager.getInstance().flush()
        super.onPause()
    }

    companion object {
        private const val EXTRA_URL = "url"
        private const val EXTRA_TITLE = "title"
        /** Abre [url] (solo http/https) dentro de la app; si no es válida, no hace nada. */
        fun open(ctx: Context, url: String?, title: String) {
            val safe = SiteUrl.safe(url) ?: return
            ctx.startActivity(Intent(ctx, SiteActivity::class.java).putExtra(EXTRA_URL, safe).putExtra(EXTRA_TITLE, title))
        }
    }
}
