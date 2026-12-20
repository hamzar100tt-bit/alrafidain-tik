package com.alrafidain.tik

import android.content.Intent
import android.net.Uri
import android.text.Html
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.TimeUnit

// Preview feature: external live listings are read-only and refreshed every five minutes.
private data class ExternalLiveItem(
    val provider: String,
    val title: String,
    val channel: String,
    val url: String,
    val embedUrl: String,
    val thumbnail: String,
    val viewers: Long
)

private data class ExternalLiveFeed(
    val items: List<ExternalLiveItem>,
    val providers: Map<String, String>
)

private const val EXTERNAL_PLAYER_ORIGIN = "https://alrafidain-tik.hamzar100tt.workers.dev/"

private fun loadExternalPlayer(webView: WebView, item: ExternalLiveItem) {
    if (item.provider == "youtube") {
        // YouTube error 153 means the embedded player did not receive an HTTP Referer.
        // Serve the iframe from the app website origin and explicitly forward that origin.
        val embedUri = Uri.parse(item.embedUrl).buildUpon()
            .appendQueryParameter("origin", EXTERNAL_PLAYER_ORIGIN.trimEnd('/'))
            .appendQueryParameter("playsinline", "1")
            .appendQueryParameter("enablejsapi", "1")
            .build()
        val safeEmbedUrl = Html.escapeHtml(embedUri.toString())
        val html = """
            <!doctype html>
            <html>
              <head>
                <meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
                <meta name="referrer" content="origin">
                <style>
                  html, body { margin:0; padding:0; width:100%; height:100%; overflow:hidden; background:#000; }
                  iframe { display:block; width:100%; height:100%; border:0; background:#000; }
                </style>
              </head>
              <body>
                <iframe src="$safeEmbedUrl" title="Alrafidain Tik Live" referrerpolicy="origin"
                  allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share; fullscreen"
                  allowfullscreen></iframe>
              </body>
            </html>
        """.trimIndent()
        webView.loadDataWithBaseURL(EXTERNAL_PLAYER_ORIGIN, html, "text/html", "UTF-8", null)
    } else {
        // Twitch validates the parent website through its parent query parameter.
        webView.loadUrl(item.embedUrl)
    }
}
private val externalLiveHttp = OkHttpClient.Builder()
    .connectTimeout(12, TimeUnit.SECONDS)
    .readTimeout(18, TimeUnit.SECONDS)
    .build()

private fun loadExternalLiveFeed(): ExternalLiveFeed {
    val endpoint = BuildConfig.SUPABASE_URL.trimEnd('/') + "/functions/v1/discover-external-lives"
    val request = Request.Builder()
        .url(endpoint)
        .header("apikey", BuildConfig.SUPABASE_KEY)
        .header("Authorization", "Bearer ${BuildConfig.SUPABASE_KEY}")
        .get()
        .build()
    externalLiveHttp.newCall(request).execute().use { response ->
        val body = response.body?.string().orEmpty()
        if (!response.isSuccessful) throw IllegalStateException("تعذر تحميل البثوث (HTTP ${response.code})")
        val root = JSONObject(body)
        val array = root.optJSONArray("items")
        val result = mutableListOf<ExternalLiveItem>()
        if (array != null) for (i in 0 until array.length()) {
            val row = array.optJSONObject(i) ?: continue
            val provider = row.optString("provider")
            val url = row.optString("url")
            val embed = row.optString("embed_url")
            val host = runCatching { URI(embed).host.orEmpty() }.getOrDefault("")
            if (provider !in setOf("youtube", "twitch")) continue
            if (url.isBlank() || (provider == "youtube" && host != "www.youtube-nocookie.com") ||
                (provider == "twitch" && host != "player.twitch.tv")) continue
            result += ExternalLiveItem(
                provider = provider,
                title = row.optString("title").ifBlank { "بث مباشر" },
                channel = row.optString("channel").ifBlank { "قناة مباشرة" },
                url = url,
                embedUrl = embed,
                thumbnail = row.optString("thumbnail"),
                viewers = row.optLong("viewers", 0L)
            )
        }
        val statuses = mutableMapOf<String, String>()
        root.optJSONObject("providers")?.let { obj ->
            obj.keys().forEach { key -> statuses[key] = obj.optString(key) }
        }
        return ExternalLiveFeed(result, statuses)
    }
}

@Composable
fun ExternalLiveDiscoveryScreen(onBack: () -> Unit) {
    var feed by remember { mutableStateOf(ExternalLiveFeed(emptyList(), emptyMap())) }
    var selected by remember { mutableStateOf<ExternalLiveItem?>(null) }
    var selectedProvider by remember { mutableStateOf("all") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var playerError by remember { mutableStateOf(false) }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            runCatching { withContext(Dispatchers.IO) { loadExternalLiveFeed() } }
                .onSuccess { feed = it }
                .onFailure { error = it.message ?: "تعذر جلب البثوث حالياً" }
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        refresh()
        while (true) {
            delay(5 * 60 * 1000L)
            refresh()
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFFF7F7F8))) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { if (selected != null) selected = null else onBack() }) {
                Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color(0xFF202027))
            }
            Text(if (selected == null) "استكشاف البثوث" else "مشاهدة البث", color = Color(0xFF202027), fontWeight = FontWeight.ExtraBold)
            IconButton(onClick = { refresh() }, enabled = !loading) {
                Icon(Icons.Default.Refresh, contentDescription = "تحديث", tint = Color(0xFF202027))
            }
        }

        if (selected != null) {
            val item = selected!!
            AndroidView(
                modifier = Modifier.fillMaxWidth().weight(1f).background(Color.Black),
                factory = { webContext ->
                    WebView(webContext).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.loadsImagesAutomatically = true
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.setSupportMultipleWindows(false)
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun onReceivedError(
                                view: WebView,
                                request: WebResourceRequest,
                                error: WebResourceError
                            ) {
                                if (request.isForMainFrame) playerError = true
                            }
                        }
                        tag = item.embedUrl
                        loadExternalPlayer(this, item)
                    }
                },
                update = { view ->
                    if (view.tag != item.embedUrl) {
                        playerError = false
                        view.tag = item.embedUrl
                        loadExternalPlayer(view, item)
                    }
                }
            )
            if (playerError) {
                Column(
                    Modifier.fillMaxWidth().background(Color.White).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("تعذر تشغيل البث داخل التطبيق. قد يكون التضمين غير مسموح من صاحب القناة.",
                        color = Color(0xFF55555D))
                    Button(onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.url)))
                        }
                    }, modifier = Modifier.padding(top = 8.dp)) {
                        Text(if (item.provider == "youtube") "فتح في YouTube" else "فتح في Twitch")
                    }
                }
            }
            Text(
                item.title,
                color = Color(0xFF202027),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().background(Color.White).padding(14.dp)
            )
        } else {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { selectedProvider = "all" }, label = { Text("الكل") })
                AssistChip(onClick = { selectedProvider = "youtube" }, label = { Text("YouTube") })
                AssistChip(onClick = { selectedProvider = "twitch" }, label = { Text("Twitch") })
            }
            if (loading && feed.items.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else if (error != null && feed.items.isEmpty()) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(error!!, color = Color(0xFF55555D))
                    Text("تأكد من إعداد مفاتيح YouTube وTwitch في الخادم.", color = Color(0xFF777780), modifier = Modifier.padding(top = 8.dp))
                    Button(onClick = { refresh() }, modifier = Modifier.padding(top = 12.dp)) { Text("إعادة المحاولة") }
                }
            } else if (feed.items.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("ماكو بثوث متاحة حالياً أو مفاتيح المصادر غير مهيأة.", color = Color(0xFF55555D))
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(feed.items.filter { selectedProvider == "all" || it.provider == selectedProvider }, key = { "${it.provider}:${it.url}" }) { item ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                playerError = false
                                selected = item
                            },
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column {
                                // Large 16:9 stream thumbnail, similar to YouTube live cards.
                                Box(
                                    Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                                        .background(Color(0xFF17171B))
                                ) {
                                    if (item.thumbnail.isNotBlank()) {
                                        AsyncImage(
                                            model = item.thumbnail,
                                            contentDescription = "صورة البث المباشر",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.LiveTv, contentDescription = null,
                                                tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(54.dp))
                                        }
                                    }
                                    Row(
                                        Modifier.align(Alignment.TopStart).padding(10.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color(0xFFE51D3E)).padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(Modifier.size(7.dp).clip(CircleShape).background(Color.White))
                                        Text(" LIVE ", color = Color.White, fontWeight = FontWeight.ExtraBold,
                                            style = MaterialTheme.typography.labelMedium)
                                    }
                                    if (item.viewers > 0) {
                                        Text(
                                            "${item.viewers} مشاهد",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color.Black.copy(alpha = 0.72f))
                                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                    Text(
                                        if (item.provider == "youtube") "YouTube" else "Twitch",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.72f))
                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        Icons.Default.LiveTv,
                                        contentDescription = null,
                                        tint = Color(0xFFD83B55),
                                        modifier = Modifier.padding(top = 2.dp).size(25.dp)
                                    )
                                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                        Text(
                                            item.title,
                                            color = Color(0xFF202027),
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            item.channel,
                                            color = Color(0xFF777780),
                                            maxLines = 1,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                        Text(
                                            "اضغط للمشاهدة داخل التطبيق",
                                            color = Color(0xFFB02E4B),
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.padding(top = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
