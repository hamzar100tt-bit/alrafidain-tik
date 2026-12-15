package com.alrafidain.tik

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

private data class AppRelease(val build: Int, val apkUrl: String)

private suspend fun findLatestAppRelease(): AppRelease? = withContext(Dispatchers.IO) {
    val connection = (URL("https://api.github.com/repos/hamzar100tt-bit/alrafidain-tik/releases?per_page=30").openConnection() as HttpURLConnection)
    try {
        connection.connectTimeout = 12000
        connection.readTimeout = 12000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "AlrafidainTik-Android")
        if (connection.responseCode !in 200..299) return@withContext null
        val releases = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
        var best: AppRelease? = null
        for (i in 0 until releases.length()) {
            val release = releases.optJSONObject(i) ?: continue
            if (release.optBoolean("draft", false) || release.optBoolean("prerelease", false)) continue
            val tag = release.optString("tag_name")
            if (!tag.startsWith("android-release-")) continue
            val build = tag.removePrefix("android-release-").toIntOrNull() ?: continue
            val assets = release.optJSONArray("assets") ?: continue
            for (j in 0 until assets.length()) {
                val asset = assets.optJSONObject(j) ?: continue
                val name = asset.optString("name")
                val url = asset.optString("browser_download_url")
                if (name == "app-release.apk" && url.startsWith("https://")) {
                    if (best == null || build > best.build) best = AppRelease(build, url)
                    break
                }
            }
        }
        best
    } finally {
        connection.disconnect()
    }
}

@Composable
internal fun AppUpdatePrompt() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var appResumed by remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    var release by remember { mutableStateOf<AppRelease?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var downloadedUri by remember { mutableStateOf<Uri?>(null) }

    fun installDownloaded() {
        val uri = downloadedUri ?: return
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            val settingsIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            context.startActivity(settingsIntent)
            message = "فعّل السماح بتثبيت التطبيقات من هذا المصدر، ثم ارجع واضغط تثبيت الآن."
            return
        }
        val installIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            data = uri
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(installIntent) }
            .onFailure { message = "تعذر فتح مثبت التحديث: ${it.message ?: "خطأ غير معروف"}" }
    }

    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()) installDownloaded()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> appResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> appResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Check immediately on launch/resume, then retry every minute while foregrounded.
    // A transient GitHub/network error must never permanently disable update discovery.
    LaunchedEffect(appResumed) {
        if (!appResumed) return@LaunchedEffect
        while (appResumed) {
            runCatching { findLatestAppRelease() }
                .onSuccess { latest ->
                    if (latest != null && latest.build > BuildConfig.VERSION_CODE) release = latest
                }
            delay(60_000)
        }
    }

    val currentRelease = release
    if (currentRelease != null) {
        AlertDialog(
            onDismissRequest = { if (!downloading) release = null },
            title = { Text("يوجد تحديث جديد للرافدين تيك") },
            text = {
                androidx.compose.foundation.layout.Column {
                    Text("الإصدار الجديد جاهز. حدّث التطبيق للحصول على آخر التحسينات.")
                    message?.let { Text(it) }
                }
            },
            confirmButton = {
                Button(
                    enabled = !downloading,
                    onClick = {
                        if (downloadedUri != null) {
                            if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
                                settingsLauncher.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
                            } else installDownloaded()
                        } else {
                            downloading = true
                            message = "جارٍ تنزيل التحديث..."
                            scope.launch {
                                try {
                                    val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                    val request = DownloadManager.Request(Uri.parse(currentRelease.apkUrl))
                                        .setTitle("تحديث الرافدين تيك")
                                        .setDescription("تنزيل الإصدار الجديد")
                                        .setMimeType("application/vnd.android.package-archive")
                                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                        .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "alrafidain-update.apk")
                                    val id = manager.enqueue(request)
                                    var finishedUri: Uri? = null
                                    var failure: String? = null
                                    for (attempt in 0 until 900) {
                                        delay(1000)
                                        val query = DownloadManager.Query().setFilterById(id)
                                        val cursor = manager.query(query)
                                        cursor?.use {
                                            if (it.moveToFirst()) {
                                                when (it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))) {
                                                    DownloadManager.STATUS_SUCCESSFUL -> finishedUri = manager.getUriForDownloadedFile(id)
                                                    DownloadManager.STATUS_FAILED -> failure = "فشل تنزيل التحديث (رمز ${it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))})"
                                                }
                                            }
                                        }
                                        if (finishedUri != null || failure != null) break
                                    }
                                    if (finishedUri == null) throw IllegalStateException(failure ?: "انتهت مهلة تنزيل التحديث")
                                    downloadedUri = finishedUri
                                    message = "اكتمل التنزيل. جارٍ فتح مثبت أندرويد..."
                                    if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
                                        settingsLauncher.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
                                    } else installDownloaded()
                                } catch (e: Exception) {
                                    message = e.message ?: "تعذر تنزيل التحديث"
                                } finally {
                                    downloading = false
                                }
                            }
                        }
                    }
                ) { Text(if (downloading) "جارٍ التنزيل..." else if (downloadedUri != null) "تثبيت الآن" else "تحديث الآن") }
            },
            dismissButton = {
                TextButton(onClick = { if (!downloading) release = null }) { Text("لاحقاً") }
            }
        )
    }
}
