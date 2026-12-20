// Preview build marker: consolidated successful feature baseline 717.
package com.alrafidain.tik

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.util.Rational
import android.os.Bundle
import android.os.Build
import android.os.SystemClock
import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.content.ContentUris
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.platform.LocalDensity
import coil.compose.AsyncImage
import androidx.activity.ComponentActivity
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import com.uyali.beauty.UyaliBeautyView
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.Spanned
import android.text.SpannableString
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.Effects
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.effect.TextOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID
import io.livekit.android.LiveKit
import io.livekit.android.room.track.video.CameraCapturerUtils
import livekit.org.webrtc.CameraXHelper
import io.livekit.android.room.Room
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.room.participant.Participant
import io.livekit.android.room.track.VideoTrack
import io.livekit.android.room.track.LocalVideoTrack
import io.livekit.android.room.track.CameraPosition
import io.livekit.android.room.track.Track
import io.livekit.android.util.flow
import io.livekit.android.compose.ui.VideoTrackView

private const val DESIGNATED_OWNER_PROFILE_ID = "b4bc6de4-5df5-4f8c-a22b-d4a03797fddd"

private data class GoogleSignInPayload(val idToken: String, val rawNonce: String)

private const val APP_NOTIFICATION_CHANNEL = "alrafidain_updates"

private fun showSystemNotification(context: Context, item: TikNotification) {
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            APP_NOTIFICATION_CHANNEL,
            "إشعارات الرافدين تيك",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "الشحن والتفاعلات وتنبيهات الحساب" }
        manager.createNotificationChannel(channel)
    }
    val intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
        context, item.id.hashCode(), intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val title = item.title.ifBlank {
        when (item.kind) {
            "wallet_topup" -> "تم شحن رصيدك"
            "wallet_withdrawal" -> "تحديث على رصيدك"
            "follow" -> "متابع جديد"
            "like" -> "إعجاب جديد"
            "comment" -> "تعليق جديد"
            else -> "إشعار جديد من الرافدين تيك"
        }
    }
    val body = item.body.ifBlank {
        when (item.kind) {
            "wallet_topup" -> "تمت إضافة ${item.coinAmount} ماسة إلى رصيدك"
            "wallet_withdrawal" -> "تم تحديث رصيد الماسات"
            else -> item.actorName
        }
    }
    val notification = Notification.Builder(context, APP_NOTIFICATION_CHANNEL)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(Notification.BigTextStyle().bigText(body))
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .build()
    manager.notify(item.id.hashCode(), notification)
}

private fun sha256Hex(value: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { byte ->
        (byte.toInt() and 0xff).toString(16).padStart(2, '0')
    }
}

/**
 * Uses Android's native account chooser. The web OAuth client ID is required
 * here; the Android OAuth client is registered separately with the app SHA-1.
 */
private suspend fun requestGoogleSignInPayload(
    context: Context,
    webClientId: String,
): GoogleSignInPayload {
    if (webClientId.isBlank()) {
        throw IOException("تسجيل Google غير مهيأ بعد. أضف Web Client ID في إعدادات التطبيق.")
    }

    val rawNonce = UUID.randomUUID().toString()
    // This is the explicit Google-button flow: it opens Google's account
    // chooser, lists device Google accounts, and offers Add account when needed.
    val googleSignInOption = GetSignInWithGoogleOption.Builder(webClientId)
        .setNonce(sha256Hex(rawNonce))
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleSignInOption)
        .build()

    val credentialManager = CredentialManager.create(context)
    val credentialResult = try {
        credentialManager.getCredential(
            context = context,
            request = request,
        )
    } catch (error: Exception) {
        val detail = error.message.orEmpty()
        val accountReauthFailed =
            detail.contains("Account reauth failed", ignoreCase = true) || detail.contains("[16]")
        if (!accountReauthFailed) throw error

        // Google Credential Manager can retain a stale account re-auth state.
        // Clear it once, then retry the same explicit Google sign-in flow.
        runCatching {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        }
        try {
            credentialManager.getCredential(
                context = context,
                request = request,
            )
        } catch (retryError: Exception) {
            throw IOException(
                "تعذر إعادة التحقق من حساب Google. تحقّق من إعداد Android OAuth وبصمة SHA-1 للتطبيق.",
                retryError,
            )
        }
    }
    val googleCredential = GoogleIdTokenCredential.createFrom(credentialResult.credential.data)
    val idToken = googleCredential.idToken
    if (idToken.isBlank()) throw IOException("Google ما رجّع رمز تسجيل صالح.")
    return GoogleSignInPayload(idToken = idToken, rawNonce = rawNonce)
}

private fun attachUyaliBeautyProcessor(
    track: VideoTrack?,
    context: Context,
    look: LiveYuvFilterProcessor.Look,
    skin: Int = 58,
    white: Int = 20,
): UyaliLiveBeautyProcessor? {
    val localTrack = track as? LocalVideoTrack ?: return null
    val processor = UyaliLiveBeautyProcessor(context, initialLook = look, initialSkin = skin, initialWhite = white)
    localTrack.restartTrack(videoProcessor = processor)
    return processor
}

private val Brand = Color(0xFFFF3157)
private val Ink = Color(0xFF17171B)
private val Muted = Color(0xFF777780)
private val Canvas = Color(0xFFF7F7F8)
private val LocalOpenDirectMessage = compositionLocalOf<((String) -> Unit)?> { null }

private val audioLiveBackgroundUrls = listOf(
    "https://images.unsplash.com/photo-1517649763962-0c623066013b?auto=format&fit=crop&w=1200&q=85",
    "https://images.unsplash.com/photo-1519608487953-e999c86e7455?auto=format&fit=crop&w=1200&q=85",
    "https://images.unsplash.com/photo-1511512578047-dfb367046420?auto=format&fit=crop&w=1200&q=85",
    "https://images.unsplash.com/photo-1519501025264-65ba15a82390?auto=format&fit=crop&w=1200&q=85",
    "https://images.unsplash.com/photo-1500530855697-b586d89ba3ee?auto=format&fit=crop&w=1200&q=85",
    "https://images.unsplash.com/photo-1519817650390-64a93db51149?auto=format&fit=crop&w=1200&q=85"
)

private data class LiveChatMessage(val userId: String, val text: String, val displayName: String, val avatarUrl: String?, val username: String = "", val accountLevel: Int = 1, val isSystem: Boolean = false, val isVerified: Boolean = false)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val savedCrash = java.io.File(filesDir, "last_crash.txt")
        val pendingCameraReport = CameraCrashDiagnostics.pendingReport(this)
        if (savedCrash.exists() || pendingCameraReport != null) {
            val report = if (savedCrash.exists()) savedCrash.readText() else pendingCameraReport.orEmpty()
            setContent {
                CrashReportScreen(report) {
                    CameraCrashDiagnostics.clear(this@MainActivity)
                    recreate()
                }
            }
            return
        }
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.BLACK
        applyImmersiveNavigation()
        setContent { NativeTheme { AlrafidainApp() } }
    }

    private fun applyImmersiveNavigation() {
        window.decorView.systemUiVisibility =
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
            android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
            android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveNavigation()
    }
}

@Composable
private fun NativeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(primary = Brand, onPrimary = Color.White, background = Canvas,
            surface = Color.White, onSurface = Ink, onBackground = Ink),
        content = content
    )
}

@Composable
private fun AlrafidainApp() {
    val context = LocalContext.current
    val repository = remember { SupabaseRepository(context.applicationContext) }
    var signedIn by remember { mutableStateOf(repository.hasSession()) }
    var showAuth by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var pendingChatUserId by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableIntStateOf(0) }
    var gameReturnTab by remember { mutableIntStateOf(0) }
    var replaySignal by remember { mutableIntStateOf(0) }
    var videos by remember { mutableStateOf<List<TikVideo>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var loadingMoreVideos by remember { mutableStateOf(false) }
    var hasMoreVideos by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var liveRoomExpanded by remember { mutableStateOf(false) }
    var rootBackPresses by remember { mutableIntStateOf(0) }
    var lastRootBackAt by remember { mutableLongStateOf(0L) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    fun refreshFeed() {
        scope.launch {
            loading = true
            loadingMoreVideos = false
            hasMoreVideos = true
            error = null
            try {
                val firstBatch = withContext(Dispatchers.IO) { repository.loadVideos(limit = 5, offset = 0) }
                videos = firstBatch
                hasMoreVideos = firstBatch.size == 5
            } catch (e: Exception) { error = e.message ?: "تعذر تحميل الفيديوهات" }
            finally { loading = false }
        }
    }

    fun loadMoreFeedVideos() {
        if (loading || loadingMoreVideos || !hasMoreVideos) return
        scope.launch {
            loadingMoreVideos = true
            try {
                val nextBatch = withContext(Dispatchers.IO) {
                    repository.loadVideos(limit = 5, offset = videos.size)
                }
                videos = videos + nextBatch
                hasMoreVideos = nextBatch.size == 5
            } catch (_: Exception) {
                // Keep the videos already on screen; the next swipe can retry.
            } finally {
                loadingMoreVideos = false
            }
        }
    }

    LaunchedEffect(Unit) { refreshFeed() }

    // Ask for Android 13+ notification permission after the user has a session.
    LaunchedEffect(signedIn) {
        if (signedIn && Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // While the app is open, watch the user's notification feed and surface new items
    // as Android notifications. Background delivery after the app is closed needs FCM.
    LaunchedEffect(signedIn) {
        if (!signedIn) return@LaunchedEffect
        val knownIds = mutableSetOf<String>()
        try {
            withContext(Dispatchers.IO) { repository.loadNotifications() }.forEach { knownIds.add(it.id) }
        } catch (_: Exception) { }
        while (true) {
            delay(30_000)
            try {
                val latest = withContext(Dispatchers.IO) { repository.loadNotifications() }
                latest.asReversed().filter { knownIds.add(it.id) }.forEach { item ->
                    if (Build.VERSION.SDK_INT < 33 ||
                        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                    ) showSystemNotification(context, item)
                }
            } catch (_: Exception) { }
        }
    }

    BackHandler(enabled = true) {
        when {
            showAuth -> showAuth = false
            selected == 5 -> selected = gameReturnTab
            showNotifications -> showNotifications = false
            liveRoomExpanded -> liveRoomExpanded = false
            selected != 0 -> {
                selected = 0
                rootBackPresses = 0
            }
            else -> {
                val now = SystemClock.elapsedRealtime()
                rootBackPresses = if (now - lastRootBackAt <= 2_000L) rootBackPresses + 1 else 1
                lastRootBackAt = now
                if (rootBackPresses >= 3) {
                    (context as? Activity)?.finish()
                } else {
                    Toast.makeText(context, "اضغط رجوع ${3 - rootBackPresses} مرات أخرى للخروج", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    if (showAuth) {
        AuthScreen(
            onContinueGuest = { showAuth = false },
            onGoogleSignIn = {
                scope.launch {
                    loading = true
                    error = null
                    try {
                        val googlePayload = requestGoogleSignInPayload(
                            context = context,
                            webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID,
                        )
                        val message = withContext(Dispatchers.IO) {
                            repository.authenticateWithGoogle(
                                idToken = googlePayload.idToken,
                                rawNonce = googlePayload.rawNonce,
                            )
                        }
                        if (repository.hasSession()) {
                            signedIn = true
                            showAuth = false
                            selected = if (pendingChatUserId != null) 3 else 0
                            refreshFeed()
                        } else {
                            error = message
                        }
                    } catch (e: Exception) {
                        error = e.message ?: "تعذر تسجيل الدخول باستخدام Google"
                    } finally {
                        loading = false
                    }
                }
            },
            onAuth = { email, password, create ->
                scope.launch {
                    loading = true
                    error = null
                    try {
                        val message = withContext(Dispatchers.IO) { repository.authenticate(email, password, create) }
                        if (repository.hasSession()) {
                            signedIn = true
                            showAuth = false
                            selected = if (pendingChatUserId != null) 3 else 0
                            refreshFeed()
                        } else error = message
                    } catch (e: Exception) { error = e.message ?: "حدث خطأ" }
                    finally { loading = false }
                }
            },
            loading = loading,
            error = error
        )
        return
    }

    val labels = listOf("الرئيسية", "اكتشف", "لايف", "الرسائل", "ألعاب", "حسابي", "بثوث")
    val icons = listOf(Icons.Default.Home, Icons.Default.Explore, Icons.Default.Videocam, Icons.Default.ChatBubble, Icons.Default.SportsEsports, Icons.Default.Person, Icons.Default.LiveTv)
    CompositionLocalProvider(
        LocalOpenDirectMessage provides { targetId ->
            if (targetId != repository.currentUserId()) {
                pendingChatUserId = targetId
                if (signedIn) selected = 3 else showAuth = true
            }
        }
    ) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (showNotifications) {
            NotificationsScreen(repository, onBack = { showNotifications = false })
        } else when (selected) {
            0 -> FeedScreen(
                videos, loading, error, ::refreshFeed, replaySignal, repository, signedIn,
                onLogin = { showAuth = true },
                onLoadMore = ::loadMoreFeedVideos,
                loadingMore = loadingMoreVideos,
                hasMore = hasMoreVideos
            )
            1 -> DiscoverScreen(repository, onOpenMessage = { targetId ->
                if (targetId != repository.currentUserId()) {
                    pendingChatUserId = targetId
                    if (signedIn) selected = 3 else showAuth = true
                }
            })
            2 -> LiveRoomsScreen(repository, onBack = { selected = 0 }, onStartVideoPost = { if (signedIn) selected = 7 else showAuth = true }, onRequireLogin = { showAuth = true }, onRoomExpanded = { liveRoomExpanded = it })
            3 -> if (signedIn) MessagesScreen(repository, initialPeerId = pendingChatUserId,
                onInitialPeerHandled = { pendingChatUserId = null }) else GuestGate { showAuth = true }
            4 -> if (signedIn) ProfileScreen(repository, onSignOut = {
                scope.launch {
                    // Clear Google's Credential Manager state as well as the Supabase session.
                    runCatching {
                        CredentialManager.create(context)
                            .clearCredentialState(ClearCredentialStateRequest())
                    }
                    repository.signOut()
                    signedIn = false
                    selected = 0
                }
            }) else GuestGate { showAuth = true }
            5 -> GamesHubScreen(onBack = { selected = gameReturnTab })
            7 -> if (signedIn) NativeCameraScreen(repository, onBack = { selected = 2 }, onUploaded = { refreshFeed(); selected = 0 }) else GuestGate { showAuth = true }
            8 -> ExternalLiveDiscoveryScreen(onBack = { selected = 0 })
            6 -> UploadScreen(repository, onBack = { selected = 0 }, onUploaded = { refreshFeed(); selected = 0 })
        }

        if (selected == 0) {
            IconButton(
                onClick = { selected = 6 },
                modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 10.dp, top = 6.dp)
                    .size(46.dp).background(Color.Black.copy(alpha = .28f), CircleShape)
            ) {
                Icon(Icons.Default.Add, contentDescription = "إضافة فيديو أو صورة", tint = Color.White, modifier = Modifier.size(34.dp))
            }
            IconButton(
                onClick = { if (signedIn) showNotifications = true else showAuth = true },
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(end = 10.dp, top = 6.dp)
            ) {
                Icon(Icons.Default.Notifications, contentDescription = "الإشعارات", tint = Color.White, modifier = Modifier.size(27.dp))
            }
        }
        if (selected == 3) {
            Row(
                Modifier.align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(end = 10.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { selected = 0 }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Ink, modifier = Modifier.size(27.dp))
                }
            }
        } else if (selected != 0 && selected != 2 && selected != 4 && selected != 5 && selected != 7 && selected != 8) Row(
            Modifier.align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .background(Color.Transparent)
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = { if (signedIn) showNotifications = true else showAuth = true }) {
                Icon(Icons.Default.Notifications, contentDescription = "الإشعارات", tint = Ink)
            }
            Icon(Icons.Default.ArrowForward, contentDescription = "شعار الرافدين", tint = Color(0xFFD7A64A), modifier = Modifier.size(32.dp))
        }

        AppUpdatePrompt()

        if (selected != 5 && selected != 6 && !(selected == 2 && liveRoomExpanded)) {
            NavigationBar(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (selected == 2) 8.dp else 0.dp)
                    .fillMaxWidth()
                    .height(60.dp),
                containerColor = when (selected) {
                    1, 3, 4, 7, 8 -> Color.White
                    2 -> Color.Transparent
                    else -> Color.Transparent
                },
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0)
            ) {
                labels.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = when (index) { 4 -> selected == 5; 5 -> selected == 4; 6 -> selected == 8; else -> selected == index },
                        onClick = {
                            when (index) {
                                4 -> {
                                    gameReturnTab = selected
                                    selected = 5
                                }
                                5 -> selected = 4
                                6 -> selected = 8
                                else -> selected = index
                            }
                        },
                        icon = { Icon(icons[index], contentDescription = label, modifier = Modifier.size(20.dp)) },
                        label = { Text(label, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Brand,
                            selectedTextColor = Brand,
                            indicatorColor = if (selected in listOf(1, 2, 3, 4, 7, 8)) Color(0xFFFFE7ED) else Color.White.copy(alpha = 0.16f),
                            unselectedIconColor = if (selected in listOf(1, 2, 3, 4, 7)) Muted else Color.White.copy(alpha = 0.82f),
                            unselectedTextColor = if (selected in listOf(1, 2, 3, 4, 7)) Muted else Color.White.copy(alpha = 0.82f)
                        )
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun LiveRoomsScreen(
    repository: SupabaseRepository,
    onBack: () -> Unit,
    onStartVideoPost: () -> Unit,
    onRequireLogin: () -> Unit,
    onRoomExpanded: (Boolean) -> Unit
) {
    var openedVideoRoom by remember { mutableStateOf<String?>(null) }
    var openedVideoRoomIsHost by remember { mutableStateOf(false) }
    var showCreateVideoRoom by remember { mutableStateOf(false) }
    var newLiveRoomType by remember { mutableStateOf("video") }
    var selectedLiveRoomType by remember { mutableStateOf("video") }
    var pendingLiveLook by remember { mutableStateOf(LiveYuvFilterProcessor.Look.NATURAL) }
    var pendingLiveSkin by remember { mutableIntStateOf(58) }
    var pendingLiveWhite by remember { mutableIntStateOf(20) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    var rooms by remember { mutableStateOf<List<LiveRoomInfo>>(emptyList()) }
    var roomsLoading by remember { mutableStateOf(true) }
    var roomsError by remember { mutableStateOf<String?>(null) }
    var pendingPrivateRoom by remember { mutableStateOf<LiveRoomInfo?>(null) }
    var privatePurchaseBusy by remember { mutableStateOf(false) }
    var privatePurchaseError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        try {
            rooms = withContext(Dispatchers.IO) { repository.loadLiveRooms() }
            roomsError = null
        } catch (e: Exception) {
            roomsError = e.message ?: "تعذر تحميل الغرف المباشرة"
        } finally {
            roomsLoading = false
        }
    }

    if (openedVideoRoom != null) {
        VideoLiveRoomScreen(
            repository = repository,
            roomName = openedVideoRoom!!,
            isHost = openedVideoRoomIsHost,
            initialSkin = pendingLiveSkin,
            initialWhite = pendingLiveWhite,
            onBack = {
                openedVideoRoom = null
                openedVideoRoomIsHost = false
                onRoomExpanded(false)
                scope.launch {
                    runCatching { withContext(Dispatchers.IO) { repository.loadLiveRooms() } }
                        .onSuccess { rooms = it; roomsError = null }
                        .onFailure { roomsError = it.message ?: "تعذر تحديث قائمة البثوث" }
                }
            },
            onRequireLogin = onRequireLogin
        )
        return
    }

    if (showCreateVideoRoom) {
        LiveRoomVideoSetupRoute(
            repository = repository,
            roomType = newLiveRoomType,
            onCancel = {
                showCreateVideoRoom = false
                onRoomExpanded(false)
            },
            onCreated = { roomKey, selectedLook, skin, white ->
                pendingLiveLook = selectedLook
                pendingLiveSkin = skin
                pendingLiveWhite = white
                showCreateVideoRoom = false
                onRoomExpanded(true)
                openedVideoRoom = roomKey
                openedVideoRoomIsHost = true
            }
        )
        return
    }

    if (pendingPrivateRoom != null) {
        AlertDialog(
            onDismissRequest = { if (!privatePurchaseBusy) pendingPrivateRoom = null },
            title = { Text("دخول البث الخاص") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("الغرفة: ${pendingPrivateRoom?.title.orEmpty()}")
                    Text("رسوم الدخول: 150 ماسة", color = Color(0xFFD99B20), fontWeight = FontWeight.Black)
                    Text("سيتم خصم الماسات من محفظتك مرة واحدة لهذه الغرفة.")
                    privatePurchaseError?.let { Text(it, color = Brand) }
                    if (privatePurchaseBusy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Brand)
                }
            },
            confirmButton = {
                TextButton(enabled = !privatePurchaseBusy, onClick = {
                    val room = pendingPrivateRoom ?: return@TextButton
                    privatePurchaseBusy = true
                    privatePurchaseError = null
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { repository.purchasePrivateLiveRoomEntry(room.roomKey) }
                            pendingPrivateRoom = null
                            onRoomExpanded(true)
                            openedVideoRoom = room.roomKey
                            openedVideoRoomIsHost = false
                        } catch (e: Exception) {
                            privatePurchaseError = e.message ?: "تعذر إتمام الدفع"
                        } finally { privatePurchaseBusy = false }
                    }
                }) { Text(if (privatePurchaseBusy) "جارٍ الدفع..." else "ادفع 150 ماسة وادخل", color = Brand, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(enabled = !privatePurchaseBusy, onClick = { pendingPrivateRoom = null }) { Text("إلغاء") }
            }
        )
    }

    LiveRoomDirectoryScreen(
        rooms = rooms.filter {
            it.roomType == selectedLiveRoomType &&
                it.title.contains(searchText.trim(), ignoreCase = true)
        },
        canCreateAdminRoom = repository.currentUserId() == DESIGNATED_OWNER_PROFILE_ID,
        selectedRoomType = selectedLiveRoomType,
        onSelectRoomType = { selectedLiveRoomType = it },
        loading = roomsLoading,
        error = roomsError,
        searchOpen = searchOpen,
        searchText = searchText,
        onSearchToggle = { searchOpen = !searchOpen },
        onSearchChange = { searchText = it },
        onRetry = {
            scope.launch {
                roomsLoading = true
                try {
                    rooms = withContext(Dispatchers.IO) { repository.loadLiveRooms() }
                    roomsError = null
                } catch (e: Exception) {
                    roomsError = e.message ?: "تعذر تحميل الغرف المباشرة"
                } finally {
                    roomsLoading = false
                }
            }
        },
        onBack = onBack,
        onCreateVideo = { roomType ->
            newLiveRoomType = roomType
            onRoomExpanded(true)
            showCreateVideoRoom = true
        },
        onOpenRoom = { room ->
            val openingOwnRoom = room.ownerId == repository.currentUserId()
            if (room.roomType == "private_video" && !openingOwnRoom) {
                pendingPrivateRoom = room
                privatePurchaseError = null
            } else {
                onRoomExpanded(true)
                openedVideoRoom = room.roomKey
                openedVideoRoomIsHost = openingOwnRoom
            }
        }
    )
}

@Composable
private fun LiveRoomVideoSetupRoute(
    repository: SupabaseRepository,
    roomType: String,
    onCancel: () -> Unit,
    onCreated: (String, LiveYuvFilterProcessor.Look, Int, Int) -> Unit
) {
    var title by remember(roomType) { mutableStateOf(if (roomType == "admin_video") "الإدارة" else "بث الرافدين المباشر") }
    var pendingLook by remember { mutableStateOf(LiveYuvFilterProcessor.Look.NATURAL) }
    var pendingSkin by remember { mutableIntStateOf(58) }
    var pendingWhite by remember { mutableIntStateOf(20) }
    var coverUri by remember { mutableStateOf<Uri?>(null) }
    var creating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LiveBroadcastSetupScreen(
        title = title,
        onTitleChange = { title = it },
        busy = creating,
        error = error,
        coverUri = coverUri,
        onCoverSelected = { coverUri = it },
        onCancel = { if (!creating) onCancel() },
        onStart = { selectedLook, skin, white ->
            pendingLook = selectedLook
            pendingSkin = skin
            pendingWhite = white
            creating = true
            error = null
            scope.launch {
                try {
                    val roomKey = withContext(Dispatchers.IO) {
                        repository.createLiveRoom(title.trim(), if (roomType == "admin_video") "video" else roomType, coverUri, isAdminRoom = roomType == "admin_video")
                    }
                    onCreated(roomKey, pendingLook, pendingSkin, pendingWhite)
                } catch (e: Exception) {
                    error = e.message ?: "تعذر إنشاء البث الخاص"
                } finally {
                    creating = false
                }
            }
        }
    )
}

@Composable
private fun LiveRoomAudioSetupRoute(
    repository: SupabaseRepository,
    initialBackground: Int,
    onCancel: () -> Unit,
    onCreated: (String, Int) -> Unit
) {
    var title by remember { mutableStateOf("غرفة الرافدين الصوتية") }
    var selectedBackground by remember(initialBackground) { mutableIntStateOf(initialBackground) }
    var creating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AudioRoomSetupScreen(
        title = title,
        onTitleChange = { title = it },
        selectedBackground = selectedBackground,
        onBackgroundChange = { selectedBackground = it },
        busy = creating,
        error = error,
        onCancel = { if (!creating) onCancel() },
        onCreate = {
            creating = true
            error = null
            scope.launch {
                try {
                    val roomKey = withContext(Dispatchers.IO) {
                        repository.createLiveRoom(title.trim(), "audio")
                    }
                    onCreated(roomKey, selectedBackground)
                } catch (e: Exception) {
                    error = e.message ?: "تعذر إنشاء الغرفة الصوتية"
                } finally {
                    creating = false
                }
            }
        }
    )
}

@Composable
private fun LiveRoomDirectoryScreen(
    rooms: List<LiveRoomInfo>,
    canCreateAdminRoom: Boolean,
    loading: Boolean,
    error: String?,
    searchOpen: Boolean,
    searchText: String,
    onSearchToggle: () -> Unit,
    onSearchChange: (String) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    selectedRoomType: String,
    onSelectRoomType: (String) -> Unit,
    onCreateVideo: (String) -> Unit,
    onOpenRoom: (LiveRoomInfo) -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(Color.White)
            .statusBarsPadding().padding(bottom = 96.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, "رجوع إلى الرئيسية", tint = Color(0xFF17131B))
            }
            Spacer(Modifier.weight(1f))
            Text(if (selectedRoomType == "private_video") "بث خاص" else "بث عام", color = Color(0xFF17131B), fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onSearchToggle) {
                Icon(Icons.Default.Search, "بحث عن غرفة", tint = Color(0xFF17131B))
            }
        }
        if (searchOpen) {
            OutlinedTextField(
                value = searchText,
                onValueChange = onSearchChange,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                singleLine = true,
                placeholder = { Text("اكتب اسم الغرفة") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Close, "مسح")
                    }
                }
            )
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFFF2F2F5))
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Videocam, null, tint = Brand, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text(if (selectedRoomType == "private_video") "غرف الفيديو الخاص" else "غرف البث العام", color = Color(0xFF17131B), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.weight(1f))
            Text("${rooms.size} غرفة", color = Color(0xFF77717D), fontSize = 12.sp)
        }
        when {
            loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Brand)
            }
            error != null -> Column(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(error, color = Color(0xFF17131B))
                TextButton(onClick = onRetry) { Text("إعادة المحاولة", color = Color(0xFF1687E8)) }
            }
            rooms.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("ماكو غرف مباشرة حالياً", color = Color(0xFF77717D))
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(rooms.size) { index ->
                    val room = rooms[index]
                    LiveRoomDirectoryCard(room = room, index = index) { onOpenRoom(room) }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onSelectRoomType("video") },
                modifier = Modifier.weight(1f).height(38.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (selectedRoomType == "video") Color(0xFF1687E8) else Color(0xFFE9E7ED), contentColor = if (selectedRoomType == "video") Color.White else Color(0xFF28232D)),
                shape = RoundedCornerShape(22.dp)
            ) { Text("البث العام", maxLines = 1, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            Button(
                onClick = { onSelectRoomType("private_video") },
                modifier = Modifier.weight(1f).height(38.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (selectedRoomType == "private_video") Brand else Color(0xFFE9E7ED), contentColor = if (selectedRoomType == "private_video") Color.White else Color(0xFF28232D)),
                shape = RoundedCornerShape(22.dp)
            ) { Text("البث الخاص", maxLines = 1, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { onCreateVideo(selectedRoomType) },
                modifier = Modifier.fillMaxWidth(0.72f).height(42.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Brand),
                shape = RoundedCornerShape(24.dp)
            ) {
                Icon(Icons.Default.Videocam, null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (selectedRoomType == "private_video") "بدء بث خاص" else "بدء بث عام",
                    maxLines = 1, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            if (selectedRoomType == "video" && canCreateAdminRoom) {
                OutlinedButton(
                    onClick = { onCreateVideo("admin_video") },
                    modifier = Modifier.fillMaxWidth(0.88f).height(46.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    border = BorderStroke(1.5.dp, Color(0xFFFFD36A)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFF251936),
                        contentColor = Color(0xFFFFD36A)
                    ),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Icon(Icons.Default.WorkspacePremium, null, tint = Color(0xFFFFD36A),
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("إنشاء غرفة الإدارة",
                        maxLines = 1, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(7.dp))
                    Text("2 إدارة + 6 ضيوف", color = Color.White.copy(alpha = .88f),
                        maxLines = 1, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun LiveRoomDirectoryCard(room: LiveRoomInfo, index: Int, onClick: () -> Unit) {
    var showTrendingSamples by remember(room.id) { mutableStateOf(false) }
    val cardColors = listOf(Color(0xFF573C67), Color(0xFF17456A), Color(0xFF70483E))
    Column(
        Modifier.clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFF5F4F7))
            .clickable(onClick = onClick)
    ) {
        Box(
            Modifier.fillMaxWidth().height(130.dp)
                .background(cardColors[index % cardColors.size], RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (!room.coverUrl.isNullOrBlank()) {
                AsyncImage(
                    model = room.coverUrl,
                    contentDescription = "غلاف البث",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    Icons.Default.Videocam,
                    null,
                    tint = Color.White,
                    modifier = Modifier.size(54.dp)
                )
            }
            Text(
                "LIVE",
                color = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(7.dp)
                    .clip(RoundedCornerShape(8.dp)).background(Brand).padding(6.dp),
                fontSize = 11.sp
            )
        }
        if (room.isTrending && room.trendingNumber != null) {
            Text(
                String.format(java.util.Locale.US, "%.1f", room.trendingNumber / 1000.0),
                color = Color(0xFF9A6500),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 6.dp)
            )
        }
        Text(
            "المضيف: ${room.ownerName}",
            color = Color(0xFF77717D),
            fontSize = 11.sp,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
        )
        if (room.isAdminRoom) {
            Text(
                "👑 غرفة الإدارة · 8 مقاعد",
                color = Color(0xFF8C6514),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun AudioRoomSetupScreen(
    title: String,
    onTitleChange: (String) -> Unit,
    selectedBackground: Int,
    onBackgroundChange: (Int) -> Unit,
    busy: Boolean,
    error: String?,
    onCancel: () -> Unit,
    onCreate: () -> Unit
) {
    val backgrounds = listOf("ملعب كرة القدم", "خلفية زرقاء", "غرفة ألعاب", "مدينة ليلية", "شاطئ الغروب", "مسجد ليلي")
    val icons = listOf("⚽", "🌊", "🎮", "🌃", "🌅", "🕌")
    val colors = listOf(
        listOf(Color(0xFF062C58), Color(0xFF087C9B), Color(0xFF164A32)),
        listOf(Color(0xFF0066CC), Color(0xFF123A9C), Color(0xFF061B4A)),
        listOf(Color(0xFF35105D), Color(0xFF711D86), Color(0xFF120D2B)),
        listOf(Color(0xFF071B3D), Color(0xFF183C66), Color(0xFF030A19)),
        listOf(Color(0xFFFFA45B), Color(0xFFB84F73), Color(0xFF253C70)),
        listOf(Color(0xFF102A53), Color(0xFF28517A), Color(0xFF08192E))
    )
    Column(
        Modifier.fillMaxSize().background(Color(0xFF050817)).statusBarsPadding()
            .navigationBarsPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onCancel, enabled = !busy) {
                Icon(Icons.Default.ArrowBack, "رجوع", tint = Color.White)
            }
            Spacer(Modifier.weight(1f))
            Text("إنشاء بث صوتي مباشر", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Default.Mic, null, tint = Color(0xFF31C8FF), modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text("غرفتك الصوتية • 8 مقاعد للمايك", color = Color(0xFFB7C9E2), fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("اكتب اسم الغرفة") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFF24B9F4),
                unfocusedBorderColor = Color(0xFF385878),
                cursorColor = Color.White
            )
        )
        Spacer(Modifier.height(14.dp))
        Text("اختر خلفية البث", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.fillMaxWidth().height(300.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            items(backgrounds.size) { index ->
                val chosen = selectedBackground == index
                Column(
                    Modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(16.dp))
                        .background(Brush.verticalGradient(colors[index]))
                        .border(
                            if (chosen) 3.dp else 1.dp,
                            if (chosen) Color(0xFFE43DFF) else Color(0xFF287EB2),
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { onBackgroundChange(index) }.padding(11.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(icons[index], fontSize = 28.sp)
                    Text(backgrounds[index], color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    if (chosen) Icon(Icons.Default.CheckCircle, "محدد", tint = Color.White, modifier = Modifier.size(23.dp))
                }
            }
        }
        if (error != null) {
            Text(error, color = Color(0xFFFF7B91), modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(16.dp))
        Button(
            enabled = !busy && title.isNotBlank(),
            onClick = onCreate,
            modifier = Modifier.fillMaxWidth().height(58.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B24E8), contentColor = Color.White),
            shape = RoundedCornerShape(30.dp)
        ) {
            if (busy) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp))
            else Text("بدء البث الآن  ◉", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
        }
        TextButton(onClick = onCancel, enabled = !busy) { Text("إلغاء", color = Color(0xFFB9C9E0)) }
    }
}

@Composable
private fun AudioLiveRoomScreen(repository: SupabaseRepository, roomName: String, backgroundStyle: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    val room = remember(roomName) { LiveKit.create(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var connected by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("جارٍ الاتصال بالغرفة...") }
    var error by remember { mutableStateOf<String?>(null) }
    var micEnabled by remember { mutableStateOf(false) }
    var canSpeak by remember { mutableStateOf(false) }
    var connecting by remember { mutableStateOf(true) }
    var seatIds by remember { mutableStateOf<List<String?>>(List(8) { null }) }
    var seatProfiles by remember { mutableStateOf<List<SupabaseRepository.DiscoverProfile>>(emptyList()) }
    var activeSpeakers by remember { mutableStateOf<Set<String>>(emptySet()) }
    var lastLoadedProfileIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var host by remember { mutableStateOf<LiveRoomInfo?>(null) }
    var viewerCount by remember { mutableStateOf(1) }
    var viewerProfiles by remember { mutableStateOf<List<SupabaseRepository.DiscoverProfile>>(emptyList()) }
    var viewersDialog by remember { mutableStateOf(false) }
    var chatOpen by remember { mutableStateOf(true) }
    var draft by remember { mutableStateOf("") }
    var chat by remember { mutableStateOf<List<LiveChatMessage>>(emptyList()) }
    var assistantMessages by remember(roomName) { mutableStateOf<List<LiveRoomAssistantMessage>>(emptyList()) }
    var joinNotice by remember(roomName) { mutableStateOf<String?>(null) }
    var myChatProfile by remember { mutableStateOf<SupabaseRepository.DiscoverProfile?>(null) }
    var selectedChatUserId by remember { mutableStateOf<String?>(null) }
    var selectedModerationUserId by remember { mutableStateOf<String?>(null) }
    var moderationBusy by remember { mutableStateOf(false) }
    var moderationMessage by remember { mutableStateOf<String?>(null) }
    var giftsOpen by remember { mutableStateOf(false) }
    var quickGift by remember { mutableStateOf(false) }
    var selectedGiftReceiverId by remember { mutableStateOf<String?>(null) }
    var giftHistoryOpen by remember { mutableStateOf(false) }
    var giftHistory by remember { mutableStateOf<List<String>>(emptyList()) }
    var giftBusy by remember { mutableStateOf(false) }
    var chatComposerOpen by remember { mutableStateOf(false) }
    var showAudioControls by remember { mutableStateOf(false) }
    var audioEffectsOpen by remember { mutableStateOf(false) }
    var inviteOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var liked by remember { mutableStateOf(false) }
    val isFollowingHostState = remember { mutableStateOf(false) }
    var isFollowingHost by isFollowingHostState
    val followHostBusyState = remember { mutableStateOf(false) }
    var followHostBusy by followHostBusyState
    var showEndAudioBroadcastDialog by remember { mutableStateOf(false) }

    fun refreshSeats() {
        val me = repository.currentUserId()
        viewerCount = 1 + room.remoteParticipants.size
        scope.launch {
            val assignments = withContext(Dispatchers.IO) {
                runCatching { repository.loadLiveRoomSpeakers(roomName) }.getOrDefault(emptyMap())
            }
            val slots = MutableList<String?>(8) { null }
            host?.ownerId?.takeIf { it.isNotBlank() }?.let { slots[0] = it }
            assignments.forEach { (seatNumber, userId) ->
                if (seatNumber in 2..8) slots[seatNumber - 1] = userId
            }
            if (slots[0] == null && me != null && canSpeak && host?.ownerId == me) slots[0] = me
            seatIds = slots
            val seatUsers = slots.filterNotNull()
            val allIds = (listOfNotNull(me) + room.remoteParticipants.values.mapNotNull { it.identity?.value }).distinct()
            val profileIds = (seatUsers + allIds).toSet()
            if (profileIds != lastLoadedProfileIds) {
                lastLoadedProfileIds = profileIds
                withContext(Dispatchers.IO) {
                    runCatching { repository.loadPublicProfiles(seatUsers) }.onSuccess { seatProfiles = it }
                    runCatching { repository.loadPublicProfiles(allIds) }.onSuccess { viewerProfiles = it }
                }
            }
        }
    }

    LaunchedEffect(host?.ownerId) {
        val ownerId = host?.ownerId
        val me = repository.currentUserId()
        if (!ownerId.isNullOrBlank() && ownerId != me) {
            isFollowingHost = withContext(Dispatchers.IO) {
                runCatching { repository.isFollowing(ownerId) }.getOrDefault(false)
            }
        } else isFollowingHost = false
    }

    val latestCanSpeak by rememberUpdatedState(canSpeak)
    val latestHostOwnerId by rememberUpdatedState(host?.ownerId)
    DisposableEffect(room, roomName) {
        onDispose {
            // Release a guest speaker seat when leaving; the room host does not own a guest-seat row.
            if (latestCanSpeak && latestHostOwnerId != repository.currentUserId()) {
                kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                    runCatching { repository.leaveLiveRoomSeat(roomName) }
                }
            }
            room.disconnect()
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scope.launch {
            try { room.localParticipant.setMicrophoneEnabled(true); micEnabled = true; refreshSeats() }
            catch (e: Exception) { error = e.message ?: "تعذر تشغيل المايك" }
        } else error = "اسمح للتطبيق باستخدام المايك."
    }
    LaunchedEffect(room) {
        room.events.collect { e ->
            when (e) {
                is RoomEvent.ParticipantConnected -> {
                    refreshSeats()
                    val joinedId = e.participant.identity?.value.orEmpty()
                    if (joinedId.isNotBlank() && joinedId != repository.currentUserId()) {
                        scope.launch {
                            val joinedProfile = withContext(Dispatchers.IO) {
                                runCatching { repository.loadPublicProfiles(listOf(joinedId)).firstOrNull() }.getOrNull()
                            }
                            val joinedName = joinedProfile?.displayName?.ifBlank { joinedProfile.username }?.ifBlank { "مستخدم" } ?: "مستخدم"
                            joinNotice = "انضم $joinedName إلى البث"
                        }
                    }
                }
                is RoomEvent.ParticipantDisconnected, is RoomEvent.TrackMuted, is RoomEvent.TrackUnmuted -> refreshSeats()
                is RoomEvent.ActiveSpeakersChanged -> {
                    activeSpeakers = e.speakers.mapNotNull { it.identity?.value }.toSet()
                    refreshSeats()
                }
                else -> Unit
            }
        }
    }
    LaunchedEffect(joinNotice) {
        if (joinNotice != null) {
            delay(4000)
            joinNotice = null
        }
    }
    LaunchedEffect(roomName, connected) {
        if (connected) {
            while (true) {
                try {
                    val latest = withContext(Dispatchers.IO) { repository.loadLiveChatMessages(roomName) }
                    chat = latest.map { LiveChatMessage(it.userId, it.body, it.displayName, it.avatarUrl, it.username, it.accountLevel, isVerified = it.isVerified) }
                } catch (_: Exception) { }
                delay(2500)
            }
        }
    }
    LaunchedEffect(roomName, connected) {
        if (connected) {
            while (true) {
                try {
                    assistantMessages = withContext(Dispatchers.IO) {
                        repository.loadLiveRoomAssistantMessages(roomName)
                    }
                } catch (_: Exception) { }
                delay(5000)
            }
        }
    }

    LaunchedEffect(roomName) {
        try {
            // Get the LiveKit token first; room metadata and the local profile load alongside it.
            val tokenTask = async(Dispatchers.IO) { repository.requestLiveKitToken(roomName, "viewer") }
            val hostTask = async(Dispatchers.IO) {
                repository.loadLiveRooms().firstOrNull { it.roomKey == roomName }
            }
            val profileTask = async(Dispatchers.IO) {
                val me = repository.currentUserId()
                if (me.isNullOrBlank()) null else runCatching {
                    val profile = repository.loadProfile()
                    SupabaseRepository.DiscoverProfile(
                        me, profile.optString("username"),
                        profile.optString("display_name").ifBlank { profile.optString("username").ifBlank { "مستخدم" } },
                        profile.optString("avatar_url").takeIf { it.isNotBlank() }
                    )
                }.getOrNull()
            }
            val c = tokenTask.await()
            canSpeak = c.role == "host" || c.role == "speaker"
            room.connect(c.serverUrl, c.participantToken)
            connected = true
            status = if (canSpeak) "أنت المضيف" else "متصل — مستمع"
            viewerCount = 1 + room.remoteParticipants.size
            host = hostTask.await()
            myChatProfile = profileTask.await()
            if (canSpeak) permission.launch(android.Manifest.permission.RECORD_AUDIO)
            refreshSeats()
        } catch (e: Exception) { status = "تعذر الاتصال"; error = e.message ?: "فشل الاتصال بالغرفة" }
        finally { connecting = false }
    }

    LaunchedEffect(roomName, connected, host?.ownerId) {
        if (connected && host?.ownerId == repository.currentUserId()) {
            val sessionKey = UUID.randomUUID().toString()
            suspend fun sendAssistantAction(action: String) {
                withContext(Dispatchers.IO) {
                    repository.requestLiveRoomAssistant(roomName, action, sessionKey)
                }
            }
            try {
                try { sendAssistantAction("welcome") }
                catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch (_: Exception) { }
                while (true) {
                    delay(80_000)
                    try { sendAssistantAction("pulse") }
                    catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                    catch (_: Exception) { }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            }
        }
    }

    val sky = when (backgroundStyle) {
        0 -> Brush.verticalGradient(listOf(Color(0xFF062C58), Color(0xFF087C9B), Color(0xFF164A32)))
        1 -> Brush.verticalGradient(listOf(Color(0xFF0066CC), Color(0xFF123A9C), Color(0xFF061B4A)))
        2 -> Brush.verticalGradient(listOf(Color(0xFF35105D), Color(0xFF711D86), Color(0xFF120D2B)))
        3 -> Brush.verticalGradient(listOf(Color(0xFF071B3D), Color(0xFF183C66), Color(0xFF030A19)))
        4 -> Brush.verticalGradient(listOf(Color(0xFFFFA45B), Color(0xFFB84F73), Color(0xFF253C70)))
        5 -> Brush.verticalGradient(listOf(Color(0xFF102A53), Color(0xFF28517A), Color(0xFF08192E)))
        else -> Brush.verticalGradient(listOf(Color(0xFF070D35), Color(0xFF10134B), Color(0xFF24105A)))
    }
    Box(Modifier.fillMaxSize().background(sky)) {
        AsyncImage(
            model = audioLiveBackgroundUrls.getOrElse(backgroundStyle) { audioLiveBackgroundUrls.first() },
            contentDescription = "خلفية البث المختارة",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.38f)))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // Live room header: close, PiP minimize, share, add/invite, host name + account ID.
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        if (host?.ownerId == repository.currentUserId()) {
                            showEndAudioBroadcastDialog = true
                        } else {
                            onBack()
                        }
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        Icons.Default.Close,
                        if (host?.ownerId == repository.currentUserId()) "إنهاء البث" else "الخروج من البث",
                        tint = Color.White,
                        modifier = Modifier.size(23.dp)
                    )
                }
                IconButton(onClick = {
                    val activity = context as? Activity
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && activity != null) {
                        runCatching {
                            activity.enterPictureInPictureMode(
                                PictureInPictureParams.Builder().setAspectRatio(Rational(9, 16)).build()
                            )
                        }.onFailure { error = "تعذر تصغير البث على هذا الجهاز" }
                    } else error = "تصغير البث يحتاج Android 8 أو أحدث"
                }, modifier = Modifier.size(42.dp)) {
                    Icon(Icons.Default.Fullscreen, "تصغير البث", tint = Color.White, modifier = Modifier.size(21.dp))
                }
                IconButton(onClick = {
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_TEXT, "انضم إلى بث " + (host?.title ?: "غرفة الرافدين") + " على الرافدين تيك")
                    }
                    runCatching { context.startActivity(android.content.Intent.createChooser(send, "مشاركة البث")) }
                        .onFailure { error = "تعذرت مشاركة البث" }
                }, modifier = Modifier.size(42.dp)) {
                    Icon(Icons.Default.Share, "مشاركة البث", tint = Color.White, modifier = Modifier.size(25.dp))
                }
                Spacer(Modifier.width(4.dp))
                IconButton(
                    enabled = !followHostBusy && !host?.ownerId.isNullOrBlank() && host?.ownerId != repository.currentUserId(),
                    onClick = {
                        val ownerId = host?.ownerId ?: return@IconButton
                        followHostBusy = true
                        scope.launch {
                            try {
                                isFollowingHost = withContext(Dispatchers.IO) { repository.toggleFollow(ownerId) }
                            } catch (e: Exception) {
                                error = e.message ?: "تعذرت متابعة صاحب البث"
                            } finally { followHostBusy = false }
                        }
                    },
                    modifier = Modifier.size(22.dp).background(Color(0xFF17C9C6), CircleShape)
                ) {
                    Icon(
                        if (isFollowingHost) Icons.Default.Check else Icons.Default.Add,
                        if (isFollowingHost) "تتابع صاحب البث" else "متابعة صاحب البث",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Column(
                    Modifier.weight(1f).padding(start = 8.dp)
                        .clickable(enabled = !host?.ownerId.isNullOrBlank()) { selectedChatUserId = host?.ownerId },
                    horizontalAlignment = Alignment.End
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(host?.ownerName ?: "صاحب البث", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                        if (host?.ownerId == DESIGNATED_OWNER_PROFILE_ID) {
                            VerifiedBadge(size = 16.dp, modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                    val hostPublicId = (seatProfiles + viewerProfiles).firstOrNull { it.id == host?.ownerId }?.publicId
                    Text("ID: ${hostPublicId?.takeIf { it > 0L } ?: "—"}", color = Color.White.copy(alpha = .8f), fontSize = 9.sp, maxLines = 1)
                    Text(if (connected) "● بث مباشر" else status, color = Color.White.copy(alpha = .9f), fontSize = 9.sp)
                }
                Spacer(Modifier.width(7.dp))
                val hostIsManager = host?.ownerId == DESIGNATED_OWNER_PROFILE_ID
                Box(
                    Modifier.size(if (hostIsManager) 62.dp else 36.dp)
                        .then(if (hostIsManager) Modifier else Modifier.clip(CircleShape).background(Color(0xFF244F7D)))
                        .clickable(enabled = !host?.ownerId.isNullOrBlank()) { selectedChatUserId = host?.ownerId },
                    contentAlignment = Alignment.Center
                ) {
                    val avatar = host?.ownerAvatar
                    if (hostIsManager) {
                        ManagerAvatarWithFrame(avatarUrl = avatar, size = 60.dp, contentDescription = "صورة المدير صاحب البث")
                    } else if (!avatar.isNullOrBlank()) AsyncImage(model = avatar, contentDescription = "صورة صاحب البث", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(23.dp))
                }
            }
            // Room counters and participant avatars.
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clip(RoundedCornerShape(20.dp))
                    .background(Color(0x55304F7A)).clickable { viewersDialog = true }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Icon(Icons.Default.Visibility, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Text(" $viewerCount", color = Color.White, fontSize = 13.sp)
                    Text("متصل فعلياً", color = Color(0xFFBCE9DB), fontSize = 9.sp)
                }
                Spacer(Modifier.width(7.dp))
                Spacer(Modifier.weight(1f))
                Text("🏠 ${host?.title ?: "غرفة الرافدين"}", color = Color.White, fontSize = 12.sp,
                    modifier = Modifier.background(Color(0x55304F7A), RoundedCornerShape(18.dp)).padding(horizontal = 11.dp, vertical = 6.dp), maxLines = 1)
            }

            // Eight voice seats in the same 4-by-2 order as the reference room.
            LazyVerticalGrid(columns = GridCells.Fixed(4), modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(158.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                items(8) { i ->
                    val id = seatIds.getOrNull(i)
                    val profile = id?.let { userId -> seatProfiles.firstOrNull { it.id == userId } }
                    val isSpeaking = id != null && activeSpeakers.contains(id)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(58.dp).clip(CircleShape)
                            .border(2.dp, if (isSpeaking) Color(0xFF31F0D0) else Color(0xFFD05BFF), CircleShape)
                            .background(if (isSpeaking) Color(0xFF16B98D) else if (profile != null) Color(0xFF25194F) else Color(0x553A2C79))
                            .clickable(enabled = id != null || (i > 0 && connected && !connecting)) {
                                if (id != null) {
                                    if (id == repository.currentUserId()) showAudioControls = true
                                    else selectedChatUserId = id
                                } else if (i > 0) {
                                    connecting = true
                                    scope.launch {
                                        try {
                                            val credentials = withContext(Dispatchers.IO) {
                                                repository.joinLiveRoomSeat(roomName, i + 1)
                                            }
                                            room.disconnect()
                                            room.connect(credentials.serverUrl, credentials.participantToken)
                                            canSpeak = true
                                            connected = true
                                            status = "انضممت إلى المقعد ${i + 1}"
                                            val hasMicPermission = androidx.core.content.ContextCompat.checkSelfPermission(
                                                context, android.Manifest.permission.RECORD_AUDIO
                                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                            if (hasMicPermission) {
                                                room.localParticipant.setMicrophoneEnabled(true)
                                                micEnabled = true
                                            } else permission.launch(android.Manifest.permission.RECORD_AUDIO)
                                            delay(350)
                                            refreshSeats()
                                        } catch (e: Exception) {
                                            error = e.message ?: "تعذر الانضمام للمقعد ${i + 1}"
                                        } finally { connecting = false }
                                    }
                                }
                            },
                            contentAlignment = Alignment.Center) {
                            if (!profile?.avatarUrl.isNullOrBlank()) AsyncImage(model = profile?.avatarUrl, contentDescription = profile?.displayName,
                                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            else Icon(if (profile == null) Icons.Default.Add else Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(26.dp))
                            if (isSpeaking) Icon(Icons.Default.Mic, null, tint = Color.White, modifier = Modifier.align(Alignment.BottomEnd).padding(3.dp).size(13.dp))
                        }
                        val seatLabel = profile?.displayName?.trim()?.takeIf { it.isNotEmpty() }
                            ?: profile?.username?.trim()?.takeIf { it.isNotEmpty() }
                            ?: "مقعد ${i + 1}"
                        Text(seatLabel, color = Color.White, fontSize = 12.sp, maxLines = 1, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Chat visibility is controlled from the bottom toolbar to keep mic seats clear.
            if (chatOpen) {
                Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp), verticalArrangement = Arrangement.Bottom) {
                    joinNotice?.let { notice ->
                        Text(notice, color = Color.White.copy(alpha = .78f), fontSize = 10.sp,
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(12.dp)).background(Color(0x55333333)).padding(horizontal = 9.dp, vertical = 4.dp))
                    }
                    assistantMessages.lastOrNull()?.let { assistant ->
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(Color(0x663B2D13))
                                .padding(horizontal = 11.dp, vertical = 7.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("مساعد الرافدين", color = Color(0xFFFFD36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text("BOT · مساعد آلي", color = Color(0xFF9BE7D4), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(assistant.body, color = Color.White, fontSize = 12.sp)
                        }
                    }
                    chat.takeLast(5).forEach { message ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (message.userId == DESIGNATED_OWNER_PROFILE_ID) {
                                ManagerAvatarWithFrame(
                                    avatarUrl = message.avatarUrl,
                                    size = 30.dp,
                                    contentDescription = message.displayName,
                                    modifier = Modifier.clickable { selectedChatUserId = message.userId }
                                )
                            } else {
                                Box(Modifier.size(29.dp).clip(CircleShape).background(Color(0xFFD2E7F8))
                                    .clickable { if (message.userId.isNotBlank()) selectedChatUserId = message.userId },
                                    contentAlignment = Alignment.Center) {
                                    if (!message.avatarUrl.isNullOrBlank()) AsyncImage(
                                        model = message.avatarUrl, contentDescription = message.displayName,
                                        contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                                    ) else Icon(Icons.Default.AccountCircle, null, tint = Color(0xFF176B78))
                                }
                            }
                            Column(Modifier.padding(start = 7.dp).clip(RoundedCornerShape(15.dp))
                                .background(Color(0x55304F7A)).clickable {
                                    if (message.userId.isNotBlank()) selectedChatUserId = message.userId
                                }.padding(horizontal = 11.dp, vertical = 6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(message.displayName, color = Color(0xFF9FE8FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    if (message.isVerified || message.userId == DESIGNATED_OWNER_PROFILE_ID) VerifiedBadge(size = 12.dp)
                                }
                                Text(message.text, color = Color.White, fontSize = 13.sp)
                            }
                        }
                    }
                    error?.let { Text(it, color = Color(0xFFFFD0D8), fontSize = 12.sp, modifier = Modifier.padding(vertical = 3.dp)) }
                }
            } else Spacer(Modifier.weight(1f))

            // Single compact bottom toolbar matching the supplied live-room reference.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .border(1.5.dp, Color(0xFFB44BFF), RoundedCornerShape(32.dp))
                    .background(Color(0xDD100B35))
                    .padding(horizontal = 5.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🎁", fontSize = 27.sp, modifier = Modifier.clickable { quickGift = false; giftsOpen = true }.padding(horizontal = 7.dp, vertical = 5.dp))
                Text("🌹", fontSize = 26.sp, modifier = Modifier.clickable { quickGift = true; giftsOpen = true }.padding(horizontal = 7.dp, vertical = 5.dp))
                Text("🏷️", fontSize = 25.sp, modifier = Modifier.clickable {
                    scope.launch {
                        giftHistory = runCatching { withContext(Dispatchers.IO) { repository.loadLiveGiftHistory(roomName) } }.getOrDefault(emptyList())
                        giftHistoryOpen = true
                    }
                }.padding(horizontal = 7.dp, vertical = 5.dp))
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.Menu, "الخيارات الإضافية", tint = Color.White, modifier = Modifier.size(29.dp))
                }
                Text(
                    "الإنضمام ✋",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(RoundedCornerShape(28.dp))
                        .background(Color(0x664A4D91))
                        .clickable(enabled = connected && !connecting && !canSpeak) {
                            connecting = true
                            scope.launch {
                                try {
                                    val credentials = withContext(Dispatchers.IO) {
                                        val occupied = repository.loadLiveRoomSpeakers(roomName).keys
                                        val firstFreeSeat = (2..8).firstOrNull { it !in occupied }
                                            ?: throw IllegalStateException("كل المقاعد مشغولة حالياً")
                                        repository.joinLiveRoomSeat(roomName, firstFreeSeat)
                                    }
                                    room.disconnect()
                                    room.connect(credentials.serverUrl, credentials.participantToken)
                                    canSpeak = true
                                    connected = true
                                    status = "انضممت إلى المايك"
                                    val hasMicPermission = androidx.core.content.ContextCompat.checkSelfPermission(
                                        context, android.Manifest.permission.RECORD_AUDIO
                                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                                    if (hasMicPermission) {
                                        room.localParticipant.setMicrophoneEnabled(true)
                                        micEnabled = true
                                    } else permission.launch(android.Manifest.permission.RECORD_AUDIO)
                                    kotlinx.coroutines.delay(350)
                                    refreshSeats()
                                } catch (e: Exception) { error = e.message ?: "تعذر طلب الصعود للمايك" }
                                finally { connecting = false }
                            }
                        }
                        .padding(horizontal = 15.dp, vertical = 11.dp)
                )
                IconButton(onClick = { chatOpen = true; chatComposerOpen = true }) {
                    Icon(Icons.Default.ChatBubbleOutline, "كتابة تعليق أو دردشة", tint = Color.White, modifier = Modifier.size(27.dp))
                }
            }

        }
        if (chatComposerOpen) {
            Row(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Color(0xF21A1425))
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("اكتب تعليقك مباشرة...") },
                    singleLine = true,
                    shape = RoundedCornerShape(26.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFB44BFF), unfocusedBorderColor = Color(0xFF76658A),
                        cursorColor = Color.White, focusedPlaceholderColor = Color.LightGray,
                        unfocusedPlaceholderColor = Color.LightGray
                    )
                )
                IconButton(
                    enabled = draft.isNotBlank(),
                    onClick = {
                        val message = draft.trim()
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { repository.sendLiveChatMessage(roomName, message) }
                                chat = withContext(Dispatchers.IO) { repository.loadLiveChatMessages(roomName) }
                                    .map { LiveChatMessage(it.userId, it.body, it.displayName, it.avatarUrl, it.username, it.accountLevel) }
                                draft = ""
                            } catch (e: Exception) { error = e.message ?: "تعذر إرسال التعليق" }
                        }
                    }
                ) {
                    Icon(Icons.Default.Send, "إرسال التعليق", tint = if (draft.isBlank()) Color.Gray else Color(0xFFD65BFF))
                }
                IconButton(onClick = { chatComposerOpen = false }) {
                    Icon(Icons.Default.Close, "إغلاق الكتابة", tint = Color.White)
                }
            }
        }
    }
    if (viewersDialog) {
        AlertDialog(
            onDismissRequest = { viewersDialog = false },
            title = { Text("المشاهدون ($viewerCount)") },
            text = {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    if (viewerProfiles.isEmpty()) Text("لا توجد حسابات ظاهرة حالياً")
                    viewerProfiles.forEach { viewer ->
                        Row(Modifier.fillMaxWidth().clickable { selectedModerationUserId = viewer.id }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(38.dp).clip(CircleShape).background(Color(0xFFE4EAF3)), contentAlignment = Alignment.Center) {
                                if (!viewer.avatarUrl.isNullOrBlank()) AsyncImage(model = viewer.avatarUrl, contentDescription = viewer.displayName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                else Icon(Icons.Default.Person, null, tint = Brand)
                            }
                            Text(viewer.displayName, modifier = Modifier.padding(start = 10.dp), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewersDialog = false }) { Text("إغلاق") } }
        )
    }
    selectedChatUserId?.let { profileUserId ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { selectedChatUserId = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            PublicCommentProfileScreen(repository, profileUserId, onBack = { selectedChatUserId = null })
        }
    }
    if (showEndAudioBroadcastDialog) {
        AlertDialog(
            onDismissRequest = { showEndAudioBroadcastDialog = false },
            title = { Text("إنهاء البث؟") },
            text = { Text("راح ينتهي البث الصوتي وتختفي الغرفة من قائمة البثوث.") },
            confirmButton = {
                TextButton(onClick = {
                    showEndAudioBroadcastDialog = false
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { repository.endLiveRoom(roomName) }
                            runCatching { room.localParticipant.setMicrophoneEnabled(false) }
                            runCatching { room.disconnect() }
                            onBack()
                        } catch (e: Exception) {
                            error = e.message ?: "تعذر إنهاء البث"
                        }
                    }
                }) { Text("إنهاء البث", color = Brand) }
            },
            dismissButton = {
                TextButton(onClick = { showEndAudioBroadcastDialog = false }) { Text("إلغاء") }
            }
        )
    }
    if (menuOpen) AlertDialog(
        onDismissRequest = { menuOpen = false },
        title = { Text("قائمة البث") },
        text = { Column {
            TextButton(onClick = { menuOpen = false; viewersDialog = true }) { Text("عرض المشاهدين وإدارة الحسابات") }
            TextButton(onClick = { menuOpen = false; inviteOpen = true }) { Text("دعوة صديق إلى الغرفة") }
            TextButton(onClick = { menuOpen = false; chatOpen = !chatOpen }) { Text(if (chatOpen) "إخفاء الدردشة" else "إظهار الدردشة") }
        } },
        confirmButton = { TextButton(onClick = { menuOpen = false }) { Text("إغلاق") } }
    )
    if (showAudioControls) {
        AlertDialog(
            onDismissRequest = { showAudioControls = false },
            title = { Text("إعدادات المايك 🎙️") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("تحكم بمقعدك والصوت أثناء البث")
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                try {
                                    val enabled = !room.localParticipant.isMicrophoneEnabled
                                    room.localParticipant.setMicrophoneEnabled(enabled)
                                    micEnabled = enabled
                                    refreshSeats()
                                } catch (e: Exception) { error = e.message ?: "تعذر تغيير حالة المايك" }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(if (micEnabled) Icons.Default.MicOff else Icons.Default.Mic, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (micEnabled) "كتم المايك" else "تشغيل المايك")
                    }
                    OutlinedButton(onClick = { audioEffectsOpen = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Tune, null)
                        Spacer(Modifier.width(8.dp))
                        Text("مؤثرات الصوت والصدى")
                    }
                    Text("تفاعلات سريعة", fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        listOf("😀", "❤️", "👏", "🔥", "🌹").forEach { reaction ->
                            Text(reaction, fontSize = 25.sp, modifier = Modifier.clickable {
                                scope.launch {
                                    runCatching { withContext(Dispatchers.IO) { repository.sendLiveChatMessage(roomName, reaction) } }
                                    showAudioControls = false
                                }.let { }
                            }.padding(5.dp))
                        }
                    }
                    if (host?.ownerId != repository.currentUserId()) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    try {
                                        room.localParticipant.setMicrophoneEnabled(false)
                                        withContext(Dispatchers.IO) { repository.leaveLiveRoomSeat(roomName) }
                                        room.disconnect()
                                        val credentials = withContext(Dispatchers.IO) { repository.requestLiveKitToken(roomName, "viewer") }
                                        room.connect(credentials.serverUrl, credentials.participantToken)
                                        micEnabled = false
                                        canSpeak = false
                                        status = "نزلت من المايك"
                                        showAudioControls = false
                                        refreshSeats()
                                    } catch (e: Exception) { error = e.message ?: "تعذر النزول من المايك" }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Brand)
                        ) {
                            Icon(Icons.Default.CallEnd, null)
                            Spacer(Modifier.width(8.dp))
                            Text("النزول من المايك")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showAudioControls = false }) { Text("إغلاق") } }
        )
    }
    if (audioEffectsOpen) {
        AlertDialog(
            onDismissRequest = { audioEffectsOpen = false },
            title = { Text("مؤثرات الصوت") },
            text = { Text("خيارات دمج الصوت والصدى والإطارات الصوتية تحتاج محرك معالجة صوت إضافي. لم أفعل أزراراً شكلية حتى لا تتوقع أنها تغيّر صوتك فعلياً.") },
            confirmButton = { TextButton(onClick = { audioEffectsOpen = false }) { Text("حسناً") } }
        )
    }
    if (giftsOpen) {
        AlertDialog(
            onDismissRequest = { if (!giftBusy) giftsOpen = false },
            title = { Text(if (quickGift) "إرسال وردة سريعة 🌹" else "إرسال هدية 🎁") },
            text = {
                Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                    Text("اختر المستلم:")
                    (viewerProfiles + seatProfiles).distinctBy { it.id }.filter { it.id != repository.currentUserId() }.forEach { person ->
                        Row(
                            Modifier.fillMaxWidth().clickable { selectedGiftReceiverId = person.id }
                                .background(if (selectedGiftReceiverId == person.id) Color(0xFFEDE5FF) else Color.Transparent,
                                    RoundedCornerShape(10.dp)).padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!person.avatarUrl.isNullOrBlank()) AsyncImage(
                                model = person.avatarUrl, contentDescription = person.displayName,
                                modifier = Modifier.size(34.dp).clip(CircleShape), contentScale = ContentScale.Crop
                            ) else Icon(Icons.Default.AccountCircle, null, tint = Brand)
                            Text(person.displayName, modifier = Modifier.padding(start = 8.dp))
                            Spacer(Modifier.weight(1f))
                            if (selectedGiftReceiverId == person.id) Icon(Icons.Default.CheckCircle, null, tint = Brand)
                        }
                    }
                    if ((viewerProfiles + seatProfiles).none { it.id != repository.currentUserId() }) {
                        Text("لا يوجد مستلم ظاهر حالياً. انتظر دخول شخص إلى الغرفة.")
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        TextButton(enabled = !giftBusy && selectedGiftReceiverId != null, onClick = {
                            giftBusy = true
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { repository.sendLiveGift(roomName, selectedGiftReceiverId!!, "rose") }
                                    giftsOpen = false
                                    error = "تم إرسال الوردة 🌹"
                                } catch (e: Exception) { error = e.message ?: "تعذر إرسال الوردة" }
                                finally { giftBusy = false }
                            }
                        }) { Text("🌹 وردة") }
                        if (!quickGift) TextButton(enabled = !giftBusy && selectedGiftReceiverId != null, onClick = {
                            giftBusy = true
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { repository.sendLiveGift(roomName, selectedGiftReceiverId!!, "gift_box") }
                                    giftsOpen = false
                                    error = "تم إرسال الهدية 🎁"
                                } catch (e: Exception) { error = e.message ?: "تعذر إرسال الهدية" }
                                finally { giftBusy = false }
                            }
                        }) { Text("🎁 صندوق") }
                        if (!quickGift) TextButton(enabled = !giftBusy && selectedGiftReceiverId != null, onClick = {
                            giftBusy = true
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { repository.sendLiveGift(roomName, selectedGiftReceiverId!!, "clap") }
                                    giftsOpen = false
                                    error = "تم إرسال التصفيق 👏"
                                } catch (e: Exception) { error = e.message ?: "تعذر إرسال الهدية" }
                                finally { giftBusy = false }
                            }
                        }) { Text("👏 تصفيق") }
                    }
                    Text("الهدايا تُسجّل داخل البث؛ لا يوجد حالياً شحن عملات أو خصم رصيد.")
                }
            },
            confirmButton = { TextButton(onClick = { giftsOpen = false }) { Text("إغلاق") } }
        )
    }
    if (giftHistoryOpen) AlertDialog(
        onDismissRequest = { giftHistoryOpen = false },
        title = { Text("العروض والحقائب — سجل الهدايا") },
        text = { Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
            if (giftHistory.isEmpty()) Text("ماكو هدايا مسجلة بهذا البث بعد.")
            giftHistory.forEach { Text(it, modifier = Modifier.padding(vertical = 5.dp), fontSize = 18.sp) }
        } },
        confirmButton = { TextButton(onClick = { giftHistoryOpen = false }) { Text("إغلاق") } }
    )
    selectedModerationUserId?.let { targetId ->
        val targetProfile = viewerProfiles.firstOrNull { it.id == targetId }
        val isOwner = repository.currentUserId() == host?.ownerId
        AlertDialog(
            onDismissRequest = { if (!moderationBusy) selectedModerationUserId = null },
            title = { Text("إدارة ${targetProfile?.displayName ?: "المشارك"}") },
            text = {
                Column {
                    Text(if (isOwner) "اختر الإجراء المطلوب لهذا الحساب." else "يمكن للمضيف أو المشرف إدارة المشاركين.")
                    moderationMessage?.let { Text(it, color = Brand, modifier = Modifier.padding(top = 8.dp)) }
                }
            },
            confirmButton = {
                Row {
                    if (isOwner) TextButton(enabled = !moderationBusy, onClick = {
                        moderationBusy = true
                        scope.launch {
                            try { withContext(Dispatchers.IO) { repository.moderateLiveRoom(roomName, targetId, "promote_admin") }; moderationMessage = "تم تعيينه مشرفاً" }
                            catch (e: Exception) { moderationMessage = e.message ?: "تعذر تعيين المشرف" }
                            finally { moderationBusy = false }
                        }
                    }) { Text("جعله مشرف") }
                    TextButton(enabled = !moderationBusy, onClick = {
                        moderationBusy = true
                        scope.launch {
                            try { withContext(Dispatchers.IO) { repository.moderateLiveRoom(roomName, targetId, "mute") }; moderationMessage = "تم كتم المشارك" }
                            catch (e: Exception) { moderationMessage = e.message ?: "تعذر الكتم" }
                            finally { moderationBusy = false }
                        }
                    }) { Text("كتم") }
                    TextButton(enabled = !moderationBusy, onClick = {
                        moderationBusy = true
                        scope.launch {
                            try { withContext(Dispatchers.IO) { repository.moderateLiveRoom(roomName, targetId, "kick") }; moderationMessage = "تم طرد المشارك"; selectedModerationUserId = null; refreshSeats() }
                            catch (e: Exception) { moderationMessage = e.message ?: "تعذر الطرد" }
                            finally { moderationBusy = false }
                        }
                    }) { Text("طرد") }
                }
            },
            dismissButton = { TextButton(enabled = !moderationBusy, onClick = { selectedModerationUserId = null; moderationMessage = null }) { Text("إغلاق") } }
        )
    }
    if (inviteOpen) AlertDialog(onDismissRequest = { inviteOpen = false }, title = { Text("دعوة إلى الغرفة") },
        text = { Text("شارك اسم الغرفة مع أصدقائك: $roomName") },
        confirmButton = { TextButton(onClick = { val clip = android.content.ClipData.newPlainText("room", roomName); (context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(clip); inviteOpen = false }) { Text("نسخ") } },
        dismissButton = { TextButton(onClick = { inviteOpen = false }) { Text("إغلاق") } })
}


@Composable
private fun LiveGiftArtwork(
    giftKey: String,
    fallbackEmoji: String,
    size: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    // Uses the exact phoenix artwork supplied for the flying-dragon gift.
    if (giftKey.equals("dark_lion", ignoreCase = true)) {
        AsyncImage(
            model = "https://raw.githubusercontent.com/hamzar100tt-bit/alrafidain-tik/preview/merged-official-test-706/public/gifts/dark-lion-cover/Gemini_Generated_Image_cnzubicnzubicnzu.png",
            contentDescription = "أسد الظلام",
            modifier = modifier.size(size.dp),
            contentScale = ContentScale.Fit
        )
        return
    }
    val drawableId = remember(giftKey) {
        when (giftKey.lowercase()) {
            "phoenix", "flying_dragon", "dragon_fly" -> R.drawable.gift_phoenix
            else -> context.resources.getIdentifier("gift_$giftKey", "drawable", context.packageName)
        }
    }
    // Decode WebP through BitmapFactory. painterResource assumes BitmapDrawable
    // and can crash on animated WebP resources on some Android versions.
    val giftBitmap = remember(drawableId) {
        if (drawableId != 0) {
            runCatching {
                android.graphics.BitmapFactory.decodeResource(context.resources, drawableId)?.asImageBitmap()
            }.getOrNull()
        } else null
    }
    if (giftBitmap != null) {
        Image(
            bitmap = giftBitmap,
            contentDescription = fallbackEmoji,
            modifier = modifier.size(size.dp),
            contentScale = ContentScale.Fit
        )
    } else {
        Text(fallbackEmoji, fontSize = (size * 0.72f).sp, modifier = modifier)
    }
}


@Composable
private fun LiveGiftVideo(giftKey: String, modifier: Modifier = Modifier, onFinished: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnFinished by rememberUpdatedState(onFinished)
    val remoteGiftVideo = giftKey.equals("dark_lion", ignoreCase = true)
    val rawVideo = when {
        giftKey.contains("sports_car", ignoreCase = true) ||
            giftKey.contains("car", ignoreCase = true) -> R.raw.gift_sports_car
        giftKey.contains("rocket", ignoreCase = true) ||
            giftKey.contains("saruukh", ignoreCase = true) ||
            giftKey.contains("sorakh", ignoreCase = true) -> R.raw.gift_rocket
        giftKey.contains("lion", ignoreCase = true) -> R.raw.gift_lion
        giftKey.contains("castle", ignoreCase = true) ||
            giftKey.contains("qasr", ignoreCase = true) -> R.raw.qasr_alrafidain_20000_diamonds
        giftKey.contains("giraffe", ignoreCase = true) -> R.raw.gift_giraffe
        giftKey.contains("tiger", ignoreCase = true) ||
            giftKey.contains("nimr", ignoreCase = true) -> R.raw.gift_tiger
        giftKey.contains("phoenix", ignoreCase = true) ||
            giftKey.contains("flying_dragon", ignoreCase = true) ||
            giftKey.contains("dragon_fly", ignoreCase = true) -> R.raw.gift_phoenix
        giftKey.contains("dragon", ignoreCase = true) -> R.raw.gift_dragon
        else -> R.raw.gift_lion_roar
    }
    val giftVideoUri = remember(giftKey, rawVideo) {
        if (remoteGiftVideo) {
            "https://raw.githubusercontent.com/hamzar100tt-bit/alrafidain-tik/preview/merged-official-test-706/public/gifts/dark-lion-new-upload/dark-lion-support.mp4"
        } else {
            "android.resource://${context.packageName}/$rawVideo"
        }
    }
    val player = remember(giftVideoUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(giftVideoUri))
            repeatMode = androidx.media3.common.Player.REPEAT_MODE_OFF
            volume = 1f
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && player.playbackState != androidx.media3.common.Player.STATE_ENDED) player.play()
            if (event == Lifecycle.Event.ON_PAUSE) player.pause()
        }
        val completionListener = object : androidx.media3.common.Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == androidx.media3.common.Player.STATE_ENDED) latestOnFinished()
            }
        }
        player.addListener(completionListener)
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            player.removeListener(completionListener)
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.release()
        }
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PlayerView(ctx).apply {
                this.player = player
                useController = false
                resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
            }
        },
        update = { it.player = player }
    )
}

@Composable
private fun LiveGiftCelebrationOverlay(
    gift: LiveGiftEvent,
    recipientRoom: Room,
    recipientTrack: VideoTrack?,
    recipientMirror: Boolean,
    onVideoFinished: () -> Unit
) {
    val context = LocalContext.current
    // Play the original gift video audio during the live celebration.
    val transition = rememberInfiniteTransition(label = "live-gift")
    val scale by transition.animateFloat(
        initialValue = 0.90f, targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(620, easing = LinearEasing), RepeatMode.Reverse),
        label = "gift-scale"
    )
    val rotation by transition.animateFloat(
        initialValue = -3f, targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "gift-rotation"
    )
    val isDarkLion = gift.giftKey.equals("dark_lion", ignoreCase = true)
    val isLion = gift.giftKey.contains("lion", ignoreCase = true)
    val isFlyingDragon = gift.giftKey.contains("phoenix", ignoreCase = true) ||
        gift.giftKey.contains("dragon", ignoreCase = true)
    val isQasr = gift.giftKey.contains("castle", ignoreCase = true) ||
        gift.giftKey.contains("qasr", ignoreCase = true)
    val isTiger = gift.giftKey.contains("tiger", ignoreCase = true) ||
        gift.giftKey.contains("nimr", ignoreCase = true)
    val isGiraffe = gift.giftKey.contains("giraffe", ignoreCase = true)
    val isRocket = gift.giftKey.contains("rocket", ignoreCase = true)
    val isSportsCar = gift.giftKey.contains("sports_car", ignoreCase = true) ||
        gift.giftKey.equals("car", ignoreCase = true)
    val isEpic = gift.unitCost * gift.quantity >= 1000
    if (isLion || isDarkLion || isFlyingDragon || isQasr || isTiger || isGiraffe || isRocket || isSportsCar) {
        // Broadcaster remains visible above; the gift video and horizontal support banner appear below.
        Column(Modifier.fillMaxSize().background(Color.Black)) {
            Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black), contentAlignment = Alignment.Center) {
                LiveKitRemoteVideo(room = recipientRoom, track = recipientTrack,
                    modifier = Modifier.fillMaxSize(), mirror = recipientMirror)
            }
            Box(Modifier.fillMaxWidth().height(2.dp).background(Color(0xFFFFD36B)))
            Box(Modifier.weight(1f).fillMaxWidth().background(Color.Black), contentAlignment = Alignment.Center) {
                LiveGiftVideo(giftKey = gift.giftKey, modifier = Modifier.fillMaxSize(), onFinished = onVideoFinished)
                Row(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xE6000000))))
                        .padding(horizontal = 12.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(Color(0xFF35313C)),
                        contentAlignment = Alignment.Center) {
                        if (!gift.senderAvatar.isNullOrBlank()) {
                            AsyncImage(model = gift.senderAvatar, contentDescription = "صورة الداعم",
                                modifier = Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                        } else Icon(Icons.Default.Person, null, tint = Color.White)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(gift.senderName, color = Color(0xFFFFE39B), fontWeight = FontWeight.Black,
                            fontSize = 14.sp, maxLines = 1)
                        Text("دعم ${gift.giftName} إلى ${gift.receiverName}",
                            color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("×${gift.quantity}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                        Text("💎 ${gift.unitCost.toLong() * gift.quantity}",
                            color = Color(0xFFFFD36B), fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
            }
        }
    } else {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            LiveGiftArtwork(giftKey = gift.giftKey, fallbackEmoji = gift.giftEmoji, size = if (isEpic) 300 else 230,
                modifier = Modifier.graphicsLayer(scaleX = scale, scaleY = scale, rotationZ = rotation))
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xAA000000))))
                .padding(horizontal = 16.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(gift.senderName, color = Color(0xFFFFE39B), fontWeight = FontWeight.Black, fontSize = 17.sp)
                Text("أهدى ${gift.giftName} إلى ${gift.receiverName}",
                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("${gift.quantity} × ${gift.giftName}  •  💎 ${gift.unitCost.toLong() * gift.quantity}",
                    color = Color(0xFFFFE3A0), fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun LiveGiftRoomStatsBar(
    stats: LiveGiftRoomStats,
    isHost: Boolean,
    modifier: Modifier = Modifier
) {
    val personalDiamonds = if (isHost) stats.myReceivedDiamonds else stats.mySentDiamonds
    val personalLabel = if (isHost) "استلمت" else "دعمك"
    if (isHost) {
        Column(
            modifier.clip(RoundedCornerShape(18.dp))
                .background(Color(0x16000000))
                .padding(horizontal = 5.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                LiveGiftStatChip("💎", "دعم", stats.totalDiamonds, Modifier.weight(1f), compact = true)
                LiveGiftStatChip("🎁", "هدايا", stats.giftUnits, Modifier.weight(1f), compact = true)
                LiveGiftStatChip("👥", "داعمين", stats.supporterCount, Modifier.weight(1f), compact = true)
                LiveGiftStatChip("⭐", "دعمك", personalDiamonds, Modifier.weight(1f), compact = true)
            }
            if (stats.topSupporters.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    stats.topSupporters.take(5).forEachIndexed { index, supporter ->
                        Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0x16000000)).padding(horizontal = 5.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(when (index) { 0 -> "🥇"; 1 -> "🥈"; else -> "🥉" }, fontSize = 10.sp)
                            Spacer(Modifier.width(3.dp))
                            Box(Modifier.size(19.dp).clip(CircleShape).background(Color(0x554B4253)), contentAlignment = Alignment.Center) {
                                if (!supporter.avatarUrl.isNullOrBlank()) {
                                    AsyncImage(model = supporter.avatarUrl, contentDescription = supporter.displayName,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                                } else Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(12.dp))
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(supporter.displayName, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Text(" 💎${formatLiveGiftValue(supporter.diamonds)}", color = Color(0xFFFFDA85), fontSize = 8.sp,
                                fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
        }
    } else {
        Column(
            modifier.clip(RoundedCornerShape(15.dp)).background(Color(0xB8171420))
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                LiveGiftStatChip("💎", "دعم البث", stats.totalDiamonds, Modifier.weight(1f))
                LiveGiftStatChip("🎁", "الهدايا", stats.giftUnits, Modifier.weight(1f))
                LiveGiftStatChip("👥", "الداعمين", stats.supporterCount, Modifier.weight(1f))
                LiveGiftStatChip("⭐", personalLabel, personalDiamonds, Modifier.weight(1f))
            }
            if (stats.topSupporters.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                    stats.topSupporters.forEachIndexed { index, supporter ->
                        Row(Modifier.clip(RoundedCornerShape(18.dp)).background(Color(0x22000000)).padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(when (index) { 0 -> "🥇"; 1 -> "🥈"; else -> "🥉" }, fontSize = 12.sp)
                            Spacer(Modifier.width(4.dp))
                            Box(Modifier.size(24.dp).clip(CircleShape).background(Color(0xFF4B4253)), contentAlignment = Alignment.Center) {
                                if (!supporter.avatarUrl.isNullOrBlank()) AsyncImage(model = supporter.avatarUrl,
                                    contentDescription = "صورة الداعم ${supporter.displayName}", modifier = Modifier.fillMaxSize().clip(CircleShape),
                                    contentScale = ContentScale.Crop)
                                else Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(15.dp))
                            }
                            Spacer(Modifier.width(5.dp))
                            Column {
                                Text(supporter.displayName, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                Text("💎 LV.${supporter.accountLevel}  •  ${formatLiveGiftValue(supporter.diamonds)}",
                                    color = Color(0xFFFFDA85), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text("🎁 ${supporter.giftCount} هدية", color = Color.White.copy(alpha = .72f), fontSize = 8.sp,
                                    fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveGiftStatChip(
    emoji: String,
    label: String,
    amount: Long,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Column(
        modifier.clip(RoundedCornerShape(if (compact) 7.dp else 9.dp))
            .background(if (compact) Color(0x22352D40) else Color(0x662E2637))
            .padding(horizontal = if (compact) 2.dp else 4.dp, vertical = if (compact) 3.dp else 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text("$emoji $label", color = Color(0xFFEDE5F5), fontSize = if (compact) 8.sp else 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(
            formatLiveGiftValue(amount),
            color = Color.White,
            fontSize = if (compact) 10.sp else 12.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1
        )
    }
}

private fun formatLiveGiftValue(value: Long): String =
    java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(value.coerceAtLeast(0L))

private fun playLiveGiftSound(context: android.content.Context, giftKey: String, totalDiamonds: Int) {
    // No gift beep, Nokia tone, or other gift sound.
}

@Composable
private fun LiveBattleScoreBoard(
    battle: LiveBattleState,
    currentUserId: String,
    showResult: Boolean,
    cancelling: Boolean,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val total = battle.challengerScore + battle.opponentScore
    val targetFraction = if (total <= 0L) 0.5f else
        (battle.challengerScore.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f)
    val animatedFraction by androidx.compose.animation.core.animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = androidx.compose.animation.core.tween(
            durationMillis = 450,
            easing = androidx.compose.animation.core.FastOutSlowInEasing
        ),
        label = "live-battle-score-marker"
    )
    val isCompleted = battle.status == "completed"
    val seconds = if (battle.status == "pending") battle.inviteRemainingSeconds else battle.remainingSeconds
    val timerText = String.format(java.util.Locale.US, "%02d:%02d", seconds / 60, seconds % 60)
    val canCancel = (battle.status == "pending" && battle.challengerId == currentUserId) ||
        (battle.status in setOf("active", "completed") &&
            (battle.challengerId == currentUserId || battle.opponentId == currentUserId))
    val resultText = when {
        battle.winnerId.isNullOrBlank() -> "تعادل"
        battle.winnerId == currentUserId -> "فزت"
        else -> "خسرت"
    }

    // Compact single-row scoreboard. Each element has reserved space so the
    // cancel control cannot cover a team name and the timer never gets clipped.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp)
            .height(44.dp)
            .background(Color(0xED17131F), RoundedCornerShape(13.dp))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(13.dp))
    ) {
        Row(
            Modifier.fillMaxSize().padding(start = 8.dp, end = 8.dp, top = 2.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // First item is the right-hand team in the Arabic RTL layout.
            Column(
                Modifier.weight(1f).padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    battle.challengerName.ifBlank { "المتحدي" },
                    color = Color(0xFF48D7EA),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
                Text(
                    formatLiveGiftValue(battle.challengerScore),
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
            }

            Column(
                Modifier.width(82.dp)
                    .height(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color(0xFF09090D))
                    .padding(horizontal = 3.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    when {
                        isCompleted && showResult -> resultText
                        isCompleted -> "انتهى"
                        battle.status == "pending" -> "دعوة"
                        else -> "مباشر"
                    },
                    color = Color(0xFFFFD36A),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    if (isCompleted) "✓" else timerText,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1
                )
            }

            // Opponent on the left, with its own reserved width.
            Column(
                Modifier.weight(1f).padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    battle.opponentName.ifBlank { "المنافس" },
                    color = Color(0xFFFF5C9D),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    textAlign = TextAlign.End
                )
                Text(
                    formatLiveGiftValue(battle.opponentScore),
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    textAlign = TextAlign.End
                )
            }

            // A small fixed cancel slot replaces IconButton's 48dp minimum
            // touch target, which previously pushed over the opponent label.
            if (canCancel) {
                Box(
                    Modifier.size(27.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC79283F))
                        .clickable(enabled = !cancelling, onClick = onCancel),
                    contentAlignment = Alignment.Center
                ) {
                    if (cancelling) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = if (battle.status == "pending") "إلغاء الدعوة" else "إلغاء التحدي",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }

        // Thin unified score balance indicator.
        Row(
            Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(bottomStart = 13.dp, bottomEnd = 13.dp))
        ) {
            Box(
                Modifier.weight(animatedFraction.coerceAtLeast(0.001f))
                    .fillMaxHeight()
                    .background(Color(0xFF16BEDB))
            )
            Box(
                Modifier.weight((1f - animatedFraction).coerceAtLeast(0.001f))
                    .fillMaxHeight()
                    .background(Color(0xFFFF2E86))
            )
        }
    }
}

@Composable
private fun LiveBattleCameraTile(
    room: Room,
    track: VideoTrack?,
    mirror: Boolean = false,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0xFF211D27))
            .border(1.dp, Color(0xFF080808), RoundedCornerShape(2.dp))
    ) {
        LiveKitRemoteVideo(room, track, Modifier.fillMaxSize(), mirror = mirror)
    }
}

@Composable
@androidx.compose.runtime.NonRestartableComposable
private fun VideoLiveRoomScreen(
    repository: SupabaseRepository,
    roomName: String,
    isHost: Boolean,
    onBack: () -> Unit,
    onRequireLogin: () -> Unit,
    initialSkin: Int = 58,
    initialWhite: Int = 20
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    // Register LiveKit's supported CameraX provider before enabling the local camera.
    val liveKitCameraProvider = remember(lifecycleOwner) {
        CameraXHelper.createCameraProvider(lifecycleOwner)
    }
    DisposableEffect(liveKitCameraProvider) {
        if (liveKitCameraProvider.isSupported(context.applicationContext)) {
            CameraCapturerUtils.registerCameraProvider(liveKitCameraProvider)
        }
        onDispose {
            if (liveKitCameraProvider.isSupported(context.applicationContext)) {
                CameraCapturerUtils.unregisterCameraProvider(liveKitCameraProvider)
            }
        }
    }
    DisposableEffect(context) {
        val activity = context as? Activity
        val window = activity?.window
        window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN or
            android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN or
                android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    val liveRoom = remember(roomName) { LiveKit.create(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var cameraEnabled by remember(roomName) { mutableStateOf(false) }
    var micEnabled by remember(roomName) { mutableStateOf(false) }
    var connectionState by remember(roomName) { mutableStateOf("جارٍ الاتصال بالغرفة...") }
    val connectionErrorState = remember(roomName) { mutableStateOf<String?>(null) }
    var connectionError by connectionErrorState
    var connected by remember(roomName) { mutableStateOf(false) }
    val liveParticipantCountState = remember(roomName) { mutableIntStateOf(0) }
    var liveParticipantCount by liveParticipantCountState
    var credentials by remember(roomName) { mutableStateOf<LiveKitCredentials?>(null) }
    var remoteVideoTrack by remember(roomName) { mutableStateOf<VideoTrack?>(null) }
    var remoteVideoTracks by remember(roomName) { mutableStateOf<Map<String, VideoTrack>>(emptyMap()) }
    var localVideoTrack by remember(roomName) { mutableStateOf<VideoTrack?>(null) }
    var activeLiveRoomInfo by remember(roomName) { mutableStateOf<LiveRoomInfo?>(null) }
    var liveFilterProcessor by remember(roomName) { mutableStateOf<LiveYuvFilterProcessor?>(null) }
    val showEndBroadcastDialogState = remember(roomName) { mutableStateOf(false) }
    var showEndBroadcastDialog by showEndBroadcastDialogState
    var liveElapsedSeconds by remember(roomName) { mutableLongStateOf(0L) }
    var permissionPurpose by remember(roomName) { mutableStateOf("startup") }
    var guestActivationStarted by remember(roomName) { mutableStateOf(false) }
    var guestActivationFailed by remember(roomName) { mutableStateOf(false) }
    var guestCameraBlockedByAdmin by remember(roomName) { mutableStateOf(false) }
    var guestMicBlockedByAdmin by remember(roomName) { mutableStateOf(false) }
    val showChatState = remember(roomName) { mutableStateOf(true) }
    var showChat by showChatState
    var videoExpanded by remember(roomName) { mutableStateOf(false) }
    val showHeartState = remember(roomName) { mutableStateOf(false) }
    var showHeart by showHeartState
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val cameraGranted = grants[android.Manifest.permission.CAMERA] == true
        val audioGranted = grants[android.Manifest.permission.RECORD_AUDIO] == true
        scope.launch {
            try {
                when (permissionPurpose) {
                    "startup" -> {
                        if (cameraGranted) {
                            CameraCrashDiagnostics.begin(context, "startup_camera_enable")
                            cameraEnabled = liveRoom.localParticipant.setCameraEnabled(true)
                            var publishedTrack: VideoTrack? = null
                            // Give CameraX/LiveKit time to publish the local camera track.
                            // Keep the native track intact here; restarting it through an
                            // optional beauty processor can leave some devices with a black preview.
                            for (attempt in 0 until 30) {
                                publishedTrack = liveRoom.localParticipant
                                    .getTrackPublication(Track.Source.CAMERA)?.track as? VideoTrack
                                if (publishedTrack != null) break
                                delay(200)
                            }
                            localVideoTrack = publishedTrack
                            connectionError = if (publishedTrack == null) {
                                "الكاميرا لم تنشر الصورة بعد. أوقف الكاميرا وشغّلها مرة ثانية."
                            } else null
                            liveFilterProcessor = null
                            CameraCrashDiagnostics.complete(context, "startup_camera_enable")
                        }
                        if (audioGranted) {
                            micEnabled = liveRoom.localParticipant.setMicrophoneEnabled(true)
                        }
                        if (!cameraGranted || !audioGranted) {
                            connectionError = "تم تشغيل الوسائط المسموح بها؛ يمكنك منح الإذن الناقص من أزرار الكاميرا أو المايك."
                        }
                    }
                    "camera" -> {
                        if (cameraGranted) {
                            val next = !cameraEnabled
                            if (next) CameraCrashDiagnostics.begin(context, "manual_camera_enable")
                            cameraEnabled = liveRoom.localParticipant.setCameraEnabled(next)
                            if (next && cameraEnabled) {
                                var publishedTrack: VideoTrack? = null
                                for (attempt in 0 until 30) {
                                    publishedTrack = liveRoom.localParticipant
                                        .getTrackPublication(Track.Source.CAMERA)?.track as? VideoTrack
                                    if (publishedTrack != null) break
                                    delay(200)
                                }
                                localVideoTrack = publishedTrack
                                connectionError = if (publishedTrack == null) {
                                    "الكاميرا لم تنشر الصورة بعد. أوقف الكاميرا وشغّلها مرة ثانية."
                                } else null
                                liveFilterProcessor = null
                                CameraCrashDiagnostics.complete(context, "manual_camera_enable")
                            } else {
                                localVideoTrack = null
                                liveFilterProcessor = null
                            }
                        }
                        else connectionError = "اسمح للتطبيق باستخدام الكاميرا."
                    }
                    "guest" -> {
                        if (!cameraGranted || !audioGranted) {
                            guestActivationStarted = false
                            guestActivationFailed = true
                            connectionError = "حتى تصعد ضيف لازم تسمح بالكاميرا والمايك."
                        } else {
                            connectionState = "تمت الموافقة، جارٍ تفعيل كاميرا الضيف..."
                            val myId = repository.currentUserId()
                                ?: throw IllegalStateException("تعذر تحديد حسابك.")
                            val membership = withContext(Dispatchers.IO) {
                                repository.loadLiveRoomGuestRequests(roomName)
                                    .firstOrNull { it.userId == myId && it.status == "approved" }
                            }
                            val isAdminRoom = activeLiveRoomInfo?.isAdminRoom == true
                            if (membership == null || (isAdminRoom && (membership.seatNumber == null || membership.seatNumber !in 2..8))) {
                                guestActivationStarted = false
                                guestActivationFailed = true
                                throw IllegalStateException("لم يتم تثبيت موافقة مقعدك بعد. حدّث الطلب وحاول مرة ثانية.")
                            }

                            // Reuse a publisher token if this user was assigned as co-host
                            // before connecting. Otherwise refresh the viewer token after
                            // the server has confirmed the approved seat.
                            val existingGuestAuth = credentials?.takeIf { it.role == "guest" }
                            val guestAuth = existingGuestAuth ?: withContext(Dispatchers.IO) {
                                repository.requestLiveKitToken(roomName, "guest")
                            }
                            if (guestAuth.role != "guest") {
                                guestActivationStarted = false
                                guestActivationFailed = true
                                throw IllegalStateException("السيرفر لم يمنح صلاحية نشر الكاميرا لهذا المقعد.")
                            }

                            if (existingGuestAuth == null) {
                                runCatching { liveRoom.localParticipant.setCameraEnabled(false) }
                                runCatching { liveRoom.localParticipant.setMicrophoneEnabled(false) }
                                liveRoom.disconnect()
                                remoteVideoTracks = emptyMap()
                                remoteVideoTrack = null
                                liveRoom.connect(guestAuth.serverUrl, guestAuth.participantToken)
                            }

                            credentials = guestAuth
                            guestCameraBlockedByAdmin = false
                            guestMicBlockedByAdmin = false
                            guestActivationFailed = false
                            val cameraStarted = liveRoom.localParticipant.setCameraEnabled(true)
                            cameraEnabled = cameraStarted
                            val microphoneStarted = runCatching {
                                liveRoom.localParticipant.setMicrophoneEnabled(true)
                            }.getOrDefault(false)
                            micEnabled = microphoneStarted

                            var publishedTrack: VideoTrack? = null
                            for (attempt in 0 until 40) {
                                publishedTrack = liveRoom.localParticipant
                                    .getTrackPublication(Track.Source.CAMERA)?.track as? VideoTrack
                                if (publishedTrack != null) break
                                delay(200)
                            }
                            if (!cameraStarted || publishedTrack == null) {
                                cameraEnabled = false
                                localVideoTrack = null
                                guestActivationStarted = false
                                guestActivationFailed = true
                                throw IllegalStateException("تمت الموافقة، لكن الكاميرا لم تبدأ. اضغط تشغيل الكاميرا وحاول مرة ثانية.")
                            }
                            localVideoTrack = publishedTrack
                            liveFilterProcessor = null
                            connected = true
                            liveParticipantCount = 1 + liveRoom.remoteParticipants.values.count {
                                isCountableLiveParticipantIdentity(it.identity?.value.orEmpty())
                            }
                            connectionState = "متصل كضيف"
                            connectionError = if (microphoneStarted) null else "الكاميرا اشتغلت، لكن المايك لم يبدأ. تحقق من إذن المايك."
                            guestActivationStarted = true
                        }
                    }
                    "mic" -> {
                        if (audioGranted) micEnabled = liveRoom.localParticipant.setMicrophoneEnabled(!micEnabled)
                        else connectionError = "اسمح للتطبيق باستخدام المايك."
                    }
                }
            } catch (e: Exception) {
                if (permissionPurpose == "guest") {
                    guestActivationStarted = false
                    guestActivationFailed = true
                }
                CameraCrashDiagnostics.recordFailure(context, permissionPurpose, e)
                connectionError = e.message ?: "تعذر تغيير إعدادات الكاميرا أو المايك"
            }
        }
    }
    DisposableEffect(liveRoom) {
        onDispose { liveRoom.disconnect() }
    }
    LaunchedEffect(liveRoom) {
        liveRoom.events.collect { event ->
            when (event) {
                is RoomEvent.TrackSubscribed -> {
                    val track = event.track
                    val participantKey = event.participant.identity?.value.orEmpty()
                    if (track is VideoTrack && participantKey.isNotBlank()) {
                        remoteVideoTracks = remoteVideoTracks + (participantKey to track)
                        remoteVideoTrack = remoteVideoTracks.values.firstOrNull()
                    }
                }
                is RoomEvent.TrackUnsubscribed -> {
                    if (event.track is VideoTrack) {
                        val participantKey = event.participant.identity?.value.orEmpty()
                        if (participantKey.isNotBlank() && remoteVideoTracks[participantKey] == event.track) {
                            remoteVideoTracks = remoteVideoTracks - participantKey
                            remoteVideoTrack = remoteVideoTracks.values.firstOrNull()
                        }
                    }
                }
                is RoomEvent.ParticipantDisconnected -> {
                    val participantKey = event.participant.identity?.value.orEmpty()
                    if (participantKey.isNotBlank()) {
                        remoteVideoTracks = remoteVideoTracks - participantKey
                        remoteVideoTrack = remoteVideoTracks.values.firstOrNull()
                    }
                }
                else -> Unit
            }
        }
    }
    LaunchedEffect(connected) {
        if (connected) {
            val startedAt = android.os.SystemClock.elapsedRealtime()
            while (true) {
                liveElapsedSeconds = (android.os.SystemClock.elapsedRealtime() - startedAt) / 1000L
                delay(1000)
            }
        }
    }
    LaunchedEffect(roomName) {
        try {
            connectionState = "جارٍ جلب تصريح الدخول..."
            val auth = withContext(Dispatchers.IO) { repository.requestLiveKitToken(roomName, if (isHost) "host" else "viewer") }
            credentials = auth
            connectionState = "جارٍ الاتصال بخادم البث..."
            liveRoom.connect(auth.serverUrl, auth.participantToken)
            // Recover camera tracks that were already published before the event collector subscribed.
            val existingRemoteTracks = liveRoom.remoteParticipants.values.mapNotNull { participant ->
                val participantId = participant.identity?.value.orEmpty()
                val track = participant.getTrackPublication(Track.Source.CAMERA)?.track as? VideoTrack
                if (participantId.isNotBlank() && track != null) participantId to track else null
            }.toMap()
            if (existingRemoteTracks.isNotEmpty()) {
                remoteVideoTracks = remoteVideoTracks + existingRemoteTracks
                remoteVideoTrack = remoteVideoTracks.values.firstOrNull()
            }
            connected = true
            liveParticipantCount = 1 + liveRoom.remoteParticipants.values.count { participant ->
                isCountableLiveParticipantIdentity(participant.identity?.value.orEmpty())
            }
            connectionState = "متصل بالغرفة"
            if (isHost && auth.role == "host") {
                permissionPurpose = "startup"
                permissionLauncher.launch(arrayOf(android.Manifest.permission.CAMERA, android.Manifest.permission.RECORD_AUDIO))
            }
        } catch (e: Exception) {
            connectionState = "فشل الاتصال"
            connectionError = e.message ?: "تعذر الاتصال بالغرفة"
        }
    }
    val messageState = remember(roomName) { mutableStateOf("") }
    var message by messageState
    val chatItemsState = remember(roomName) { mutableStateOf<List<LiveChatMessage>>(emptyList()) }
    var chatItems by chatItemsState
    val assistantMessagesState = remember(roomName) { mutableStateOf<List<LiveRoomAssistantMessage>>(emptyList()) }
    var assistantMessages by assistantMessagesState
    var joinNotice by remember(roomName) { mutableStateOf<String?>(null) }
    val liveChatListState = rememberLazyListState()
    val chatErrorState = remember(roomName) { mutableStateOf<String?>(null) }
    var chatError by chatErrorState
    val sendingChatState = remember(roomName) { mutableStateOf(false) }
    var sendingChat by sendingChatState
    val chatRefreshKeyState = remember(roomName) { mutableStateOf(0) }
    var chatRefreshKey by chatRefreshKeyState
    val showMenuState = remember(roomName) { mutableStateOf(false) }
    var showMenu by showMenuState
    val showViewersDialogState = remember(roomName) { mutableStateOf(false) }
    var showViewersDialog by showViewersDialogState
    val showRoomDetailsDialogState = remember(roomName) { mutableStateOf(false) }
    var showRoomDetailsDialog by showRoomDetailsDialogState
    val showGiftsDialogState = remember(roomName) { mutableStateOf(false) }
    var showGiftsDialog by showGiftsDialogState
    var giftReceiverId by remember(roomName) { mutableStateOf<String?>(null) }
    val isFollowingHostState = remember(roomName) { mutableStateOf(false) }
    var isFollowingHost by isFollowingHostState
    val followHostBusyState = remember(roomName) { mutableStateOf(false) }
    var followHostBusy by followHostBusyState
    var giftSending by remember(roomName) { mutableStateOf(false) }
    val giftMessageState = remember(roomName) { mutableStateOf<String?>(null) }
    var giftMessage by giftMessageState
    var liveGiftCatalog by remember(roomName) { mutableStateOf<List<LiveGiftItem>>(emptyList()) }
    var giftCatalogLoading by remember(roomName) { mutableStateOf(false) }
    var giftWalletBalance by remember(roomName) { mutableLongStateOf(0L) }
    val selectedGiftKeyState = remember(roomName) { mutableStateOf("dark_lion") }
    var selectedGiftKey by selectedGiftKeyState
    val selectedGiftQuantityState = remember(roomName) { mutableIntStateOf(1) }
    var selectedGiftQuantity by selectedGiftQuantityState
    val giftCategoryState = remember(roomName) { mutableStateOf("الكل") }
    var giftCategory by giftCategoryState
    val liveGiftFlashState = remember(roomName) { mutableStateOf<LiveGiftEvent?>(null) }
    var liveGiftFlash by liveGiftFlashState
    var liveGiftRoomStats by remember(roomName) { mutableStateOf(LiveGiftRoomStats()) }
    val liveGiftQueueState = remember(roomName) { mutableStateOf<List<LiveGiftEvent>>(emptyList()) }
    var liveGiftQueue by liveGiftQueueState
    var seenGiftIds by remember(roomName) { mutableStateOf<Set<String>>(emptySet()) }
    var lastGiftEventAt by remember(roomName) { mutableStateOf(java.time.Instant.now().minusSeconds(5).toString()) }
    var giftOwnerName by remember(roomName) { mutableStateOf("صاحب البث") }
    var broadcastOwnerName by remember(roomName) { mutableStateOf(if (isHost) "حسابك" else "صاحب البث") }
    var broadcastOwnerAvatar by remember(roomName) { mutableStateOf<String?>(null) }
    var broadcastOwnerCreatorLevel by remember(roomName) { mutableIntStateOf(1) }
    var broadcastOwnerPublicId by remember(roomName) { mutableStateOf("—") }
    var broadcastOwnerId by remember(roomName) { mutableStateOf<String?>(repository.currentUserId().takeIf { isHost }) }
    val selectedBroadcastProfileIdState = remember(roomName) { mutableStateOf<String?>(null) }
    var selectedBroadcastProfileId by selectedBroadcastProfileIdState
    val showReportDialogState = remember(roomName) { mutableStateOf(false) }
    var showReportDialog by showReportDialogState
    val showBattleChooserState = remember(roomName) { mutableStateOf(false) }
    var showBattleChooser by showBattleChooserState
    val battleRoomsState = remember(roomName) { mutableStateOf<List<LiveRoomInfo>>(emptyList()) }
    var battleRooms by battleRoomsState
    val battleRoomsLoadingState = remember(roomName) { mutableStateOf(false) }
    var battleRoomsLoading by battleRoomsLoadingState
    val battleSendingState = remember(roomName) { mutableStateOf(false) }
    var battleSending by battleSendingState
    val battleRespondingState = remember(roomName) { mutableStateOf(false) }
    var battleResponding by battleRespondingState
    val battleErrorState = remember(roomName) { mutableStateOf<String?>(null) }
    var battleError by battleErrorState
    val liveBattleStateState = remember(roomName) { mutableStateOf<LiveBattleState?>(null) }
    var liveBattleState by liveBattleStateState
    var showBattleResult by remember(roomName) { mutableStateOf(false) }
    var battleOpponentRoom by remember(roomName) { mutableStateOf<Room?>(null) }
    var battleOpponentVideoTrack by remember(roomName) { mutableStateOf<VideoTrack?>(null) }
    val guestRequestsState = remember(roomName) { mutableStateOf<List<LiveRoomGuestRequest>>(emptyList()) }
    var guestRequests by guestRequestsState
    val guestRequestStatusState = remember(roomName) { mutableStateOf<String?>(null) }
    var guestRequestStatus by guestRequestStatusState
    val guestBusyState = remember(roomName) { mutableStateOf(false) }
    var guestBusy by guestBusyState
    val showGuestManagerState = remember(roomName) { mutableStateOf(false) }
    var showGuestManager by showGuestManagerState
    val guestMessageState = remember(roomName) { mutableStateOf<String?>(null) }
    var guestMessage by guestMessageState
    val guestControlMenuIdState = remember(roomName) { mutableStateOf<String?>(null) }
    val guestControlBusyIdState = remember(roomName) { mutableStateOf<String?>(null) }
    var guestControlMenuId by guestControlMenuIdState
    var guestControlBusyId by guestControlBusyIdState

    fun sendGuestControl(targetId: String, action: String, successMessage: String) {
        if (!isHost || guestControlBusyId != null || targetId.isBlank()) return
        guestControlBusyId = targetId
        guestControlMenuId = null
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (action == "remove_guest") repository.removeLiveRoomGuest(roomName, targetId)
                    else repository.sendLiveRoomGuestControl(roomName, targetId, action)
                }
                if (action == "remove_guest") {
                    guestRequests = withContext(Dispatchers.IO) {
                        repository.loadLiveRoomGuestRequests(roomName).filter { it.status != "removed" }
                    }
                    remoteVideoTracks = remoteVideoTracks - targetId
                    remoteVideoTrack = remoteVideoTracks.values.firstOrNull()
                }
                guestMessage = successMessage
            } catch (e: Exception) {
                guestMessage = e.message ?: "تعذر تنفيذ أمر الضيف"
            } finally {
                guestControlBusyId = null
            }
        }
    }

    fun openBattleRoomPicker() {
        showBattleChooser = true
        battleError = null
        battleRoomsLoading = true
        scope.launch {
            try {
                val myId = repository.currentUserId()
                battleRooms = withContext(Dispatchers.IO) {
                    repository.loadLiveRooms().filter { it.roomKey != roomName && it.ownerId != myId }
                }
            } catch (e: Exception) {
                battleError = e.message ?: "تعذر تحميل البثوث المباشرة"
            } finally {
                battleRoomsLoading = false
            }
        }
    }
    LaunchedEffect(roomName, connected) {
        if (connected) {
            while (true) {
                try {
                    val events = withContext(Dispatchers.IO) {
                        repository.loadLiveGiftEvents(roomName, lastGiftEventAt)
                    }
                    events.forEach { event ->
                        if (event.id.isNotBlank() && event.id !in seenGiftIds) {
                            seenGiftIds = (seenGiftIds + event.id).toList().takeLast(160).toSet()
                            if (liveGiftFlash == null) liveGiftFlash = event
                            else liveGiftQueue = (liveGiftQueue + event).takeLast(20)
                        }
                    }
                    events.maxByOrNull { it.createdAt }?.createdAt?.let { latest ->
                        val safeCursor = runCatching {
                            java.time.Instant.parse(latest).minusMillis(1).toString()
                        }.getOrDefault(latest)
                        if (safeCursor > lastGiftEventAt) lastGiftEventAt = safeCursor
                    }
                } catch (e: Exception) {
                    giftMessage = e.message ?: "تعذر تحديث هدايا البث"
                }
                delay(1200)
            }
        }
    }
    LaunchedEffect(roomName, connected) {
        if (connected) {
            while (true) {
                runCatching {
                    withContext(Dispatchers.IO) { repository.loadLiveGiftRoomStats(roomName) }
                }.onSuccess { liveGiftRoomStats = it }
                delay(5000)
            }
        }
    }
    LaunchedEffect(roomName, connected) {
        if (connected) {
            while (true) {
                runCatching {
                    withContext(Dispatchers.IO) { repository.loadLiveBattleState(roomName) }
                }.onSuccess { liveBattleState = it }
                  .onFailure { battleError = it.message ?: "تعذر تحديث التحدي" }
                delay(1200)
            }
        } else {
            liveBattleState = null
        }
    }
    LaunchedEffect(liveBattleState?.id, liveBattleState?.status) {
        // Keep the finished result and the PK cameras visible until a participant
        // explicitly presses the cancel button.
        showBattleResult = liveBattleState?.status == "completed"
    }
    LaunchedEffect(liveBattleState?.id, liveBattleState?.status, connected) {
        val battle = liveBattleState?.takeIf { it.status == "active" || it.status == "completed" }
        if (connected && battle != null) {
            val opponentRoomKey = if (roomName == battle.challengerRoomKey) battle.opponentRoomKey else battle.challengerRoomKey
            val secondRoom = LiveKit.create(context.applicationContext)
            try {
                val auth = withContext(Dispatchers.IO) { repository.requestLiveKitToken(opponentRoomKey, "viewer") }
                secondRoom.connect(auth.serverUrl, auth.participantToken)
                battleOpponentRoom = secondRoom
                secondRoom.remoteParticipants.values.forEach { participant ->
                    val track = participant.getTrackPublication(Track.Source.CAMERA)?.track as? VideoTrack
                    if (track != null) battleOpponentVideoTrack = track
                }
                secondRoom.events.collect { event ->
                    when (event) {
                        is RoomEvent.TrackSubscribed -> if (event.track is VideoTrack) battleOpponentVideoTrack = event.track as VideoTrack
                        is RoomEvent.TrackUnsubscribed -> if (event.track == battleOpponentVideoTrack) battleOpponentVideoTrack = null
                        else -> Unit
                    }
                }
            } catch (e: Exception) {
                battleError = e.message ?: "تعذر فتح بث المنافس"
            } finally {
                runCatching { secondRoom.disconnect() }
                if (battleOpponentRoom == secondRoom) {
                    battleOpponentRoom = null
                    battleOpponentVideoTrack = null
                }
            }
        } else {
            battleOpponentRoom?.let { runCatching { it.disconnect() } }
            battleOpponentRoom = null
            battleOpponentVideoTrack = null
        }
    }
    LaunchedEffect(liveGiftFlash?.id) {
        val current = liveGiftFlash ?: return@LaunchedEffect
        val isVideoGift = current.giftKey.contains("lion", true) ||
            current.giftKey.contains("dragon", true) ||
            current.giftKey.contains("phoenix", true) ||
            current.giftKey.contains("castle", true) ||
            current.giftKey.contains("qasr", true) ||
            current.giftKey.contains("tiger", true) ||
            current.giftKey.contains("giraffe", true) ||
            current.giftKey.contains("rocket", true) ||
            current.giftKey.contains("sports_car", true) ||
            current.giftKey.equals("car", true)
        if (isVideoGift) return@LaunchedEffect
        delay(5200)
        if (liveGiftFlash?.id == current.id) {
            liveGiftFlash = liveGiftQueue.firstOrNull()
            liveGiftQueue = liveGiftQueue.drop(1)
        }
    }
    LaunchedEffect(chatItems.size, showChat) {
        if (showChat && chatItems.isNotEmpty() &&
            liveChatListState.firstVisibleItemIndex == 0) {
            liveChatListState.animateScrollToItem(0)
        }
    }
    LaunchedEffect(liveRoom) {
        liveRoom.events.collect { event ->
            if (event is RoomEvent.ParticipantConnected || event is RoomEvent.ParticipantDisconnected) {
                liveParticipantCount = 1 + liveRoom.remoteParticipants.values.count { participant ->
                    isCountableLiveParticipantIdentity(participant.identity?.value.orEmpty())
                }
            }
            if (event is RoomEvent.ParticipantConnected) {
                val joinedId = event.participant.identity?.value.orEmpty()
                if (joinedId.isNotBlank() && joinedId != repository.currentUserId()) {
                    val joinedProfile = withContext(Dispatchers.IO) {
                        runCatching { repository.loadPublicProfiles(listOf(joinedId)).firstOrNull() }.getOrNull()
                    }
                    val joinedName = joinedProfile?.displayName?.ifBlank { joinedProfile.username }?.ifBlank { "مستخدم" } ?: "مستخدم"
                    joinNotice = "انضم $joinedName إلى البث"
                }
            }
        }
    }
    LaunchedEffect(joinNotice) {
        if (joinNotice != null) {
            delay(4000)
            joinNotice = null
        }
    }
    LaunchedEffect(guestRequestStatus, connected, credentials?.role, cameraEnabled) {
        if (guestRequestStatus != "approved") {
            guestActivationStarted = false
            guestActivationFailed = false
        } else if (!isHost && connected && credentials?.role in setOf("viewer", "guest") &&
            !cameraEnabled && !guestActivationStarted && !guestActivationFailed) {
            // Claim this activation before launching Android's permission UI.
            // credentials changes during reconnect must not launch a second dialog
            // or disconnect the newly-published guest camera.
            guestActivationStarted = true
            permissionPurpose = "guest"
            permissionLauncher.launch(arrayOf(android.Manifest.permission.CAMERA, android.Manifest.permission.RECORD_AUDIO))
        }
    }
    LaunchedEffect(roomName, connected, isHost) {
        if (connected) {
            while (true) {
                try {
                    val requests = withContext(Dispatchers.IO) { repository.loadLiveRoomGuestRequests(roomName) }
                    if (isHost) {
                        // Removed seats should disappear from the host's guest list immediately.
                        guestRequests = requests.filter { it.status != "removed" }
                    } else {
                        val myStatus = requests.firstOrNull { it.userId == repository.currentUserId() }?.status
                        guestRequestStatus = myStatus
                        if (credentials?.role == "guest" && myStatus == "removed") {
                            // The host removed this guest: stop publishing and leave the LiveKit room.
                            cameraEnabled = false
                            micEnabled = false
                            localVideoTrack = null
                            remoteVideoTracks = emptyMap()
                            remoteVideoTrack = null
                            connectionState = "تم إخراجك من البث"
                            connectionError = "أخرجك صاحب البث من مقعد الضيف."
                            runCatching { liveRoom.disconnect() }
                            connected = false
                            break
                        }
                    }
                } catch (e: Exception) { guestMessage = e.message ?: "تعذر تحديث طلبات الضيوف" }
                delay(2500)
            }
        }
    }

    LaunchedEffect(roomName, connected, credentials?.role) {
        if (connected && credentials?.role == "guest") {
            while (true) {
                try {
                    val commands = withContext(Dispatchers.IO) {
                        repository.consumeLiveRoomGuestControls(roomName)
                    }
                    for (command in commands) {
                        when (command) {
                            "mute_microphone" -> {
                                guestMicBlockedByAdmin = true
                                micEnabled = liveRoom.localParticipant.setMicrophoneEnabled(false)
                                guestMessage = "تم كتم المايك من الإدارة."
                            }
                            "unmute_microphone" -> {
                                guestMicBlockedByAdmin = false
                                micEnabled = liveRoom.localParticipant.setMicrophoneEnabled(true)
                                guestMessage = "تم فتح المايك من الإدارة."
                            }
                            "disable_camera" -> {
                                guestCameraBlockedByAdmin = true
                                cameraEnabled = liveRoom.localParticipant.setCameraEnabled(false)
                                localVideoTrack = null
                                guestMessage = "تم إغلاق الكاميرا من الإدارة."
                            }
                            "enable_camera" -> {
                                guestCameraBlockedByAdmin = false
                                cameraEnabled = liveRoom.localParticipant.setCameraEnabled(true)
                                var restoredTrack: VideoTrack? = null
                                for (attempt in 0 until 20) {
                                    restoredTrack = liveRoom.localParticipant
                                        .getTrackPublication(Track.Source.CAMERA)?.track as? VideoTrack
                                    if (restoredTrack != null) break
                                    delay(150)
                                }
                                localVideoTrack = restoredTrack
                                guestMessage = if (restoredTrack != null) {
                                    "تم تشغيل الكاميرا من الإدارة."
                                } else {
                                    "تم طلب تشغيل الكاميرا، لكن لم تظهر الصورة بعد."
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    guestMessage = e.message ?: "تعذر تطبيق أمر صاحب البث."
                }
                delay(1200)
            }
        }
    }

    LaunchedEffect(roomName, connected) {
        if (connected) {
            while (true) {
                runCatching {
                    withContext(Dispatchers.IO) {
                        repository.loadLiveRooms().firstOrNull { it.roomKey == roomName }
                    }
                }.onSuccess { activeLiveRoomInfo = it }
                delay(15000)
            }
        }
    }
    LaunchedEffect(roomName, connected, chatRefreshKey, showChat) {
        if (connected && showChat) {
            while (true) {
                try {
                    chatItems = withContext(Dispatchers.IO) { repository.loadLiveChatMessages(roomName).map { LiveChatMessage(it.userId, it.body, it.displayName, it.avatarUrl, it.username, it.accountLevel) } }
                    chatError = null
                } catch (e: Exception) { chatError = e.message ?: "تعذر تحميل التعليقات" }
                kotlinx.coroutines.delay(5000)
            }
        }
    }
    LaunchedEffect(roomName, connected, showChat) {
        if (connected && showChat) {
            while (true) {
                try {
                    assistantMessages = withContext(Dispatchers.IO) {
                        repository.loadLiveRoomAssistantMessages(roomName)
                    }
                } catch (_: Exception) { }
                delay(5000)
            }
        }
    }
    LaunchedEffect(roomName, connected, isHost, credentials?.role) {
        if (connected && isHost && credentials?.role == "host") {
            val sessionKey = UUID.randomUUID().toString()
            suspend fun sendAssistantAction(action: String) {
                withContext(Dispatchers.IO) {
                    repository.requestLiveRoomAssistant(roomName, action, sessionKey)
                }
            }
            try {
                try { sendAssistantAction("welcome") }
                catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                catch (_: Exception) { }
                while (true) {
                    delay(80_000)
                    try { sendAssistantAction("pulse") }
                    catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
                    catch (_: Exception) { }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            }
        }
    }
    VideoLiveRoomCoreDialogs(
        state = VideoLiveRoomDialogState(
            showEndBroadcastDialog = showEndBroadcastDialogState,
            connectionError = connectionErrorState,
            showBattleChooser = showBattleChooserState,
            battleSending = battleSendingState,
            battleError = battleErrorState,
            battleRoomsLoading = battleRoomsLoadingState,
            battleRooms = battleRoomsState,
            liveBattleState = liveBattleStateState,
            battleResponding = battleRespondingState,
            showRoomDetailsDialog = showRoomDetailsDialogState,
            showViewersDialog = showViewersDialogState,
            showGiftsDialog = showGiftsDialogState,
            showReportDialog = showReportDialogState,
            showGuestManager = showGuestManagerState,
            guestBusy = guestBusyState,
            guestMessage = guestMessageState,
            guestRequests = guestRequestsState,
            selectedBroadcastProfileId = selectedBroadcastProfileIdState,
            giftMessage = giftMessageState,
            giftCategory = giftCategoryState,
            selectedGiftKey = selectedGiftKeyState,
            selectedGiftQuantity = selectedGiftQuantityState,
            showDisplayAccounts = false
        ),
        repository = repository,
        roomName = roomName,
        isHost = isHost,
        scope = scope,
        liveRoom = liveRoom,
        onBack = onBack,
        liveElapsedSeconds = liveElapsedSeconds,
        liveGiftRoomStats = liveGiftRoomStats,
        broadcastOwnerName = broadcastOwnerName
    )
    LaunchedEffect(roomName, connected, isHost) {
        if (connected && !isHost) {
            runCatching {
                withContext(Dispatchers.IO) {
                    repository.loadLiveRooms().firstOrNull { it.roomKey == roomName }
                }
            }.onSuccess { room ->
                giftReceiverId = room?.ownerId?.takeIf { it.isNotBlank() }
                giftOwnerName = room?.ownerName?.ifBlank { "صاحب البث" } ?: "صاحب البث"
            }.onFailure { giftMessage = it.message ?: "تعذر تحميل بيانات صاحب البث" }
        }
    }
    LaunchedEffect(giftReceiverId, connected) {
        val ownerId = giftReceiverId
        val myId = repository.currentUserId()
        if (connected && !ownerId.isNullOrBlank() && ownerId != myId) {
            isFollowingHost = withContext(Dispatchers.IO) {
                runCatching { repository.isFollowing(ownerId) }.getOrDefault(false)
            }
        } else {
            isFollowingHost = false
        }
    }
    LaunchedEffect(roomName, connected, isHost) {
        if (connected) {
            runCatching {
                withContext(Dispatchers.IO) {
                    if (isHost) {
                        val userId = repository.currentUserId() ?: throw IllegalStateException("تعذر تحديد حساب صاحب البث")
                        repository.loadPublicProfile(userId)
                    } else {
                        val ownerId = repository.loadLiveRooms().firstOrNull { it.roomKey == roomName }?.ownerId
                            ?: throw IllegalStateException("تعذر العثور على صاحب البث")
                        repository.loadPublicProfile(ownerId)
                    }
                }
            }.onSuccess { profile ->
                broadcastOwnerId = profile.id
                broadcastOwnerName = profile.displayName.ifBlank { profile.username.ifBlank { "مستخدم" } }
                broadcastOwnerAvatar = profile.avatarUrl
                broadcastOwnerCreatorLevel = profile.creatorLevel
                broadcastOwnerPublicId = profile.publicId.takeIf { it > 0L }?.toString() ?: "—"
                giftReceiverId = profile.id
                giftOwnerName = profile.displayName.ifBlank { profile.username.ifBlank { "صاحب البث" } }
            }
        }
    }
    fun openLiveGiftShop() {
        showGiftsDialog = true
        if (liveGiftCatalog.isEmpty()) {
            giftCatalogLoading = true
            scope.launch {
                try {
                    val loaded = withContext(Dispatchers.IO) { repository.loadLiveGiftCatalog() }
                    liveGiftCatalog = loaded
                    if (loaded.none { it.key == selectedGiftKey }) selectedGiftKey = loaded.firstOrNull()?.key ?: "rose"
                    giftWalletBalance = withContext(Dispatchers.IO) { repository.loadWalletDiamondBalance() }
                    giftMessage = null
                } catch (e: Exception) {
                    giftMessage = e.message ?: "تعذر تحميل متجر الهدايا"
                } finally { giftCatalogLoading = false }
            }
        } else {
            scope.launch {
                runCatching { withContext(Dispatchers.IO) { repository.loadWalletDiamondBalance() } }
                    .onSuccess { giftWalletBalance = it }
            }
        }
    }
    fun sendLiveGiftFromDialog() {
        val receiverId = giftReceiverId ?: return
        val gift = liveGiftCatalog.firstOrNull { it.key == selectedGiftKey } ?: return
        val total = gift.coinCost.toLong() * selectedGiftQuantity
        if (total <= 0 || total > giftWalletBalance) {
            giftMessage = "رصيد الماسات غير كافٍ"
            return
        }
        giftSending = true
        giftMessage = null
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repository.sendLiveGift(roomName, receiverId, gift.key, selectedGiftQuantity)
                }
                giftWalletBalance = withContext(Dispatchers.IO) { repository.loadWalletDiamondBalance() }
                giftMessage = null
                showGiftsDialog = false
            } catch (e: Exception) {
                giftMessage = e.message ?: "تعذر إرسال الهدية"
            } finally { giftSending = false }
        }
    }
    VideoLiveRoomGiftDialogs(
        state = VideoLiveRoomDialogState(
            showEndBroadcastDialog = showEndBroadcastDialogState,
            connectionError = connectionErrorState,
            showBattleChooser = showBattleChooserState,
            battleSending = battleSendingState,
            battleError = battleErrorState,
            battleRoomsLoading = battleRoomsLoadingState,
            battleRooms = battleRoomsState,
            liveBattleState = liveBattleStateState,
            battleResponding = battleRespondingState,
            showRoomDetailsDialog = showRoomDetailsDialogState,
            showViewersDialog = showViewersDialogState,
            showDisplayAccounts = false,
            showGiftsDialog = showGiftsDialogState,
            showReportDialog = showReportDialogState,
            showGuestManager = showGuestManagerState,
            guestBusy = guestBusyState,
            guestMessage = guestMessageState,
            guestRequests = guestRequestsState,
            selectedBroadcastProfileId = selectedBroadcastProfileIdState,
            giftMessage = giftMessageState,
            giftCategory = giftCategoryState,
            selectedGiftKey = selectedGiftKeyState,
            selectedGiftQuantity = selectedGiftQuantityState,
            isAdminRoom = activeLiveRoomInfo?.isAdminRoom == true
        ),
        roomName = roomName,
        giftOwnerName = giftOwnerName,
        giftWalletBalance = giftWalletBalance,
        giftCatalogLoading = giftCatalogLoading,
        liveGiftCatalog = liveGiftCatalog,
        giftReceiverId = giftReceiverId,
        giftSending = giftSending,
        onSendLiveGift = { sendLiveGiftFromDialog() }
    )

        VideoLiveRoomStage(
        state = VideoLiveRoomStageState(
            showChat = showChatState,
            showHeart = showHeartState,
            message = messageState,
            chatItems = chatItemsState,
            assistantMessages = assistantMessagesState,
            liveParticipantCount = liveParticipantCountState,
            chatError = chatErrorState,
            sendingChat = sendingChatState,
            chatRefreshKey = chatRefreshKeyState,
            showMenu = showMenuState,
            isFollowingHost = isFollowingHostState,
            followHostBusy = followHostBusyState,
            guestRequestStatus = guestRequestStatusState,
            liveGiftFlash = liveGiftFlashState,
            liveGiftQueue = liveGiftQueueState,
            showEndBroadcastDialog = showEndBroadcastDialogState,
            connectionError = connectionErrorState,
            showViewersDialog = showViewersDialogState,
            showRoomDetailsDialog = showRoomDetailsDialogState,
            selectedBroadcastProfileId = selectedBroadcastProfileIdState,
            guestBusy = guestBusyState,
            showGuestManager = showGuestManagerState,
            guestMessage = guestMessageState,
            guestControlMenuId = guestControlMenuIdState,
            guestControlBusyId = guestControlBusyIdState,
            onGuestControl = ::sendGuestControl,
            onGuestFlipCamera = {
                if (credentials?.role == "guest") {
                    scope.launch {
                        try {
                            val track = localVideoTrack as? LocalVideoTrack
                                ?: throw IllegalStateException("شغّل الكاميرا أولاً حتى تقلبها.")
                            val nextPosition = when (track.options?.position) {
                                CameraPosition.FRONT -> CameraPosition.BACK
                                CameraPosition.BACK -> CameraPosition.FRONT
                                else -> CameraPosition.FRONT
                            }
                            track.switchCamera(position = nextPosition)
                            guestMessage = "تم قلب كاميرتك."
                        } catch (e: Exception) {
                            guestMessage = e.message ?: "تعذر قلب الكاميرا."
                        }
                    }
                }
            },
            onGuestLeaveSeat = {
                if (credentials?.role == "guest" && !guestBusy) {
                    scope.launch {
                        guestBusy = true
                        guestMessage = null
                        try {
                            val guestId = repository.currentUserId()
                                ?: throw IllegalStateException("تعذر تحديد حساب الضيف.")
                            // Remove the publisher seat before issuing a viewer token,
                            // so the returned LiveKit grants cannot retain publish access.
                            withContext(Dispatchers.IO) {
                                repository.removeLiveRoomGuest(roomName, guestId)
                            }
                            val viewerAuth = withContext(Dispatchers.IO) {
                                repository.requestLiveKitToken(roomName, "viewer")
                            }
                            guestRequestStatus = "removed"
                            credentials = viewerAuth
                            runCatching { liveRoom.localParticipant.setCameraEnabled(false) }
                            runCatching { liveRoom.localParticipant.setMicrophoneEnabled(false) }
                            liveRoom.disconnect()
                            liveRoom.connect(viewerAuth.serverUrl, viewerAuth.participantToken)
                            cameraEnabled = false
                            micEnabled = false
                            localVideoTrack = null
                            liveFilterProcessor = null
                            connected = true
                            connectionState = "أنت الآن مشاهد"
                            guestMessage = "غادرت مقعد الضيف. تقدر تتابع البث كمشاهد."
                        } catch (e: Exception) {
                            guestMessage = e.message ?: "تعذر النزول من مقعد الضيف."
                        } finally {
                            guestBusy = false
                        }
                    }
                }
            },
            context = context,
            repository = repository,
            roomName = roomName,
            isHost = isHost,
            liveRoom = liveRoom,
            scope = scope,
            onBack = onBack,
            cameraEnabled = cameraEnabled,
            micEnabled = micEnabled,
            connectionState = connectionState,
            connected = connected,
            credentials = credentials,
            remoteVideoTrack = remoteVideoTrack,
            remoteVideoTracks = remoteVideoTracks,
            localVideoTrack = localVideoTrack,
            liveElapsedSeconds = liveElapsedSeconds,
            joinNotice = joinNotice,
            liveChatListState = liveChatListState,
            giftReceiverId = giftReceiverId,
            giftSending = giftSending,
            broadcastOwnerName = broadcastOwnerName,
            broadcastOwnerAvatar = broadcastOwnerAvatar,
            broadcastOwnerCreatorLevel = broadcastOwnerCreatorLevel,
            broadcastOwnerPublicId = broadcastOwnerPublicId,
            broadcastOwnerId = broadcastOwnerId,
            battleError = battleError,
            liveBattleState = liveBattleState,
            showBattleResult = showBattleResult,
            battleOpponentRoom = battleOpponentRoom,
            battleOpponentVideoTrack = battleOpponentVideoTrack,
            guestRequests = guestRequests,
            activeLiveRoomInfo = activeLiveRoomInfo,
            openBattleRoomPicker = ::openBattleRoomPicker,
            openLiveGiftShop = ::openLiveGiftShop,
            onSendGiftUser = { userId, recipientName ->
                giftReceiverId = userId
                giftOwnerName = recipientName
                openLiveGiftShop()
            },
            canRetryGuestActivation = guestActivationFailed && guestRequestStatus == "approved" &&
                !cameraEnabled && credentials?.role in setOf("viewer", "guest"),
            onRequestCameraPermission = {
                if (!isHost && guestCameraBlockedByAdmin && !cameraEnabled) {
                    guestMessage = "الكاميرا مغلقة من الإدارة. اطلب من المضيف تشغيلها."
                } else if (!isHost && guestRequestStatus == "approved" && !cameraEnabled &&
                    (credentials?.role == "viewer" || guestActivationFailed)) {
                    guestActivationStarted = true
                    guestActivationFailed = false
                    permissionPurpose = "guest"
                    permissionLauncher.launch(arrayOf(android.Manifest.permission.CAMERA, android.Manifest.permission.RECORD_AUDIO))
                } else {
                    permissionPurpose = "camera"
                    permissionLauncher.launch(arrayOf(android.Manifest.permission.CAMERA))
                }
            },
            onRequestMicPermission = {
                if (!isHost && guestMicBlockedByAdmin && !micEnabled) {
                    guestMessage = "المايك مكتوم من الإدارة. اطلب من المضيف فتحه."
                } else {
                    permissionPurpose = "mic"
                    permissionLauncher.launch(arrayOf(android.Manifest.permission.RECORD_AUDIO))
                }
            }
        )
    )
    VideoLiveRoomGuestDialogs(
        state = VideoLiveRoomDialogState(
            showEndBroadcastDialog = showEndBroadcastDialogState,
            connectionError = connectionErrorState,
            showBattleChooser = showBattleChooserState,
            battleSending = battleSendingState,
            battleError = battleErrorState,
            battleRoomsLoading = battleRoomsLoadingState,
            battleRooms = battleRoomsState,
            liveBattleState = liveBattleStateState,
            battleResponding = battleRespondingState,
            showRoomDetailsDialog = showRoomDetailsDialogState,
            showViewersDialog = showViewersDialogState,
            showDisplayAccounts = false,
            showGiftsDialog = showGiftsDialogState,
            showReportDialog = showReportDialogState,
            showGuestManager = showGuestManagerState,
            guestBusy = guestBusyState,
            guestMessage = guestMessageState,
            guestRequests = guestRequestsState,
            selectedBroadcastProfileId = selectedBroadcastProfileIdState,
            giftMessage = giftMessageState,
            giftCategory = giftCategoryState,
            selectedGiftKey = selectedGiftKeyState,
            selectedGiftQuantity = selectedGiftQuantityState
        ),
        repository = repository,
        roomName = roomName,
        isHost = isHost,
        scope = scope
    )

}

private data class VideoLiveRoomDialogState(
    val showEndBroadcastDialog: androidx.compose.runtime.MutableState<Boolean>,
    val connectionError: androidx.compose.runtime.MutableState<String?>,
    val showBattleChooser: androidx.compose.runtime.MutableState<Boolean>,
    val battleSending: androidx.compose.runtime.MutableState<Boolean>,
    val battleError: androidx.compose.runtime.MutableState<String?>,
    val battleRoomsLoading: androidx.compose.runtime.MutableState<Boolean>,
    val battleRooms: androidx.compose.runtime.MutableState<List<LiveRoomInfo>>,
    val liveBattleState: androidx.compose.runtime.MutableState<LiveBattleState?>,
    val battleResponding: androidx.compose.runtime.MutableState<Boolean>,
    val showRoomDetailsDialog: androidx.compose.runtime.MutableState<Boolean>,
    val showViewersDialog: androidx.compose.runtime.MutableState<Boolean>,
    val showGiftsDialog: androidx.compose.runtime.MutableState<Boolean>,
    val showReportDialog: androidx.compose.runtime.MutableState<Boolean>,
    val showGuestManager: androidx.compose.runtime.MutableState<Boolean>,
    val guestBusy: androidx.compose.runtime.MutableState<Boolean>,
    val guestMessage: androidx.compose.runtime.MutableState<String?>,
    val guestRequests: androidx.compose.runtime.MutableState<List<LiveRoomGuestRequest>>,
    val selectedBroadcastProfileId: androidx.compose.runtime.MutableState<String?>,
    val giftMessage: androidx.compose.runtime.MutableState<String?>,
    val giftCategory: androidx.compose.runtime.MutableState<String>,
    val selectedGiftKey: androidx.compose.runtime.MutableState<String>,
    val selectedGiftQuantity: androidx.compose.runtime.MutableState<Int>,
    val showDisplayAccounts: Boolean,
    val isAdminRoom: Boolean = false
)

@Composable
private fun VideoLiveRoomCoreDialogs(
    state: VideoLiveRoomDialogState,
    repository: SupabaseRepository,
    roomName: String,
    isHost: Boolean,
    scope: kotlinx.coroutines.CoroutineScope,
    liveRoom: Room,
    onBack: () -> Unit,
    liveElapsedSeconds: Long,
    liveGiftRoomStats: LiveGiftRoomStats,
    broadcastOwnerName: String
) {
    var showEndBroadcastDialog by state.showEndBroadcastDialog
    var connectionError by state.connectionError
    var showBattleChooser by state.showBattleChooser
    var battleSending by state.battleSending
    var battleError by state.battleError
    var battleRoomsLoading by state.battleRoomsLoading
    var battleRooms by state.battleRooms
    var liveBattleState by state.liveBattleState
    var battleResponding by state.battleResponding
    var showRoomDetailsDialog by state.showRoomDetailsDialog
    var showViewersDialog by state.showViewersDialog
    var showGiftsDialog by state.showGiftsDialog
    var showReportDialog by state.showReportDialog
    var showGuestManager by state.showGuestManager
    var guestBusy by state.guestBusy
    var guestMessage by state.guestMessage
    var guestRequests by state.guestRequests
    var selectedBroadcastProfileId by state.selectedBroadcastProfileId
    var giftMessage by state.giftMessage
    if (showEndBroadcastDialog) {
        AlertDialog(
            onDismissRequest = { showEndBroadcastDialog = false },
            title = { Text("إنهاء البث؟") },
            text = { Text("راح ينتهي البث وتطلع من الغرفة وترجع لقائمة البثوث.") },
            confirmButton = {
                TextButton(onClick = {
                    showEndBroadcastDialog = false
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { repository.endLiveRoom(roomName) }
                            runCatching { liveRoom.localParticipant.setCameraEnabled(false) }
                            runCatching { liveRoom.localParticipant.setMicrophoneEnabled(false) }
                            runCatching { liveRoom.disconnect() }
                            onBack()
                        } catch (e: Exception) {
                            connectionError = e.message ?: "تعذر إنهاء البث"
                        }
                    }
                }) { Text("إنهاء البث", color = Brand) }
            },
            dismissButton = { TextButton(onClick = { showEndBroadcastDialog = false }) { Text("إلغاء") } }
        )
    }
    if (showBattleChooser) {
        AlertDialog(
            onDismissRequest = { if (!battleSending) showBattleChooser = false },
            title = { Text("⚔ تحديات البث المباشر") },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("اختَر حساباً يبث الآن حتى ترسل له دعوة تحدي", color = Muted, fontSize = 12.sp)
                    battleError?.let { Text(it, color = Brand, fontSize = 11.sp) }
                    if (battleRoomsLoading) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = Brand)
                        }
                    } else if (battleRooms.isEmpty()) {
                        Text("ماكو حسابات ثانية فاتحة بث حالياً.", color = Muted, fontSize = 12.sp)
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            items(battleRooms) { target ->
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                        .background(Color(0xFFF3F0F7))
                                        .clickable(enabled = !battleSending) {
                                            scope.launch {
                                                battleSending = true
                                                battleError = null
                                                try {
                                                    withContext(Dispatchers.IO) {
                                                        repository.createLiveBattleInvite(roomName, target.roomKey)
                                                    }
                                                    showBattleChooser = false
                                                    liveBattleState = withContext(Dispatchers.IO) { repository.loadLiveBattleState(roomName) }
                                                } catch (e: Exception) {
                                                    battleError = e.message ?: "تعذر إرسال دعوة التحدي"
                                                } finally { battleSending = false }
                                            }
                                        }.padding(9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF443452))) {
                                        if (!target.ownerAvatar.isNullOrBlank()) {
                                            AsyncImage(model = target.ownerAvatar, contentDescription = target.ownerName,
                                                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                        } else Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.align(Alignment.Center))
                                    }
                                    Column(Modifier.weight(1f).padding(horizontal = 9.dp)) {
                                        Text(target.ownerName, color = Ink, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        Text(target.title, color = Muted, fontSize = 10.sp, maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    }
                                    Text(if (battleSending) "..." else "دعوة ⚔", color = Brand, fontWeight = FontWeight.Black, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !battleSending, onClick = { showBattleChooser = false }) { Text("إغلاق") }
            }
        )
    }
    val incomingBattleInvite = liveBattleState?.takeIf {
        isHost && it.status == "pending" && it.opponentId == repository.currentUserId()
    }
    if (incomingBattleInvite != null) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("⚔ وصلتك دعوة تحدي") },
            text = { Text(incomingBattleInvite.challengerName + " يريد يتحدى بثك لمدة 3 دقائق. تقبل التحدي؟") },
            confirmButton = {
                TextButton(enabled = !battleResponding, onClick = {
                    scope.launch {
                        battleResponding = true
                        try {
                            withContext(Dispatchers.IO) { repository.respondLiveBattleInvite(incomingBattleInvite.id, true) }
                            liveBattleState = withContext(Dispatchers.IO) { repository.loadLiveBattleState(roomName) }
                        } catch (e: Exception) { battleError = e.message ?: "تعذر قبول التحدي" }
                        finally { battleResponding = false }
                    }
                }) { Text(if (battleResponding) "..." else "قبول التحدي", color = Brand, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(enabled = !battleResponding, onClick = {
                    scope.launch {
                        battleResponding = true
                        try {
                            withContext(Dispatchers.IO) { repository.respondLiveBattleInvite(incomingBattleInvite.id, false) }
                            liveBattleState = null
                        } catch (e: Exception) { battleError = e.message ?: "تعذر رفض التحدي" }
                        finally { battleResponding = false }
                    }
                }) { Text("رفض") }
            }
        )
    }
    if (showRoomDetailsDialog) {
        AlertDialog(
            onDismissRequest = { showRoomDetailsDialog = false },
            title = { Text("تفاصيل البث") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("صاحب البث: $broadcastOwnerName")
                    Text("مدة البث: ${String.format(java.util.Locale.US, "%02d:%02d", liveElapsedSeconds / 60, liveElapsedSeconds % 60)}")
                    Text("💎 مجموع الدعم: ${formatLiveGiftValue(liveGiftRoomStats.totalDiamonds)}")
                    Text("🎁 عدد الهدايا: ${liveGiftRoomStats.giftUnits}")
                    Text("👥 عدد الداعمين: ${liveGiftRoomStats.supporterCount}")
                    Text("⭐ ${if (isHost) "الماسات المستلمة" else "الماسات التي دعمت بها"}: ${formatLiveGiftValue(if (isHost) liveGiftRoomStats.myReceivedDiamonds else liveGiftRoomStats.mySentDiamonds)}")
                }
            },
            confirmButton = {
                TextButton(onClick = { showRoomDetailsDialog = false }) { Text("إغلاق") }
            }
        )
    }
    var viewerProfiles by remember(roomName) { mutableStateOf<List<SupabaseRepository.DiscoverProfile>>(emptyList()) }
    var viewerProfilesLoading by remember(roomName) { mutableStateOf(false) }
    var viewerProfilesError by remember(roomName) { mutableStateOf<String?>(null) }
    val viewerParticipantIds = (
        liveRoom.remoteParticipants.values.mapNotNull { participant ->
            participant.identity?.value?.takeIf(::isCountableLiveParticipantIdentity)
        } + listOfNotNull(repository.currentUserId())
        ).distinct()
    LaunchedEffect(showViewersDialog, viewerParticipantIds) {
        if (showViewersDialog) {
            viewerProfilesLoading = true
            viewerProfilesError = null
            try {
                viewerProfiles = withContext(Dispatchers.IO) {
                    repository.loadPublicProfiles(viewerParticipantIds)
                }
            } catch (e: Exception) {
                viewerProfilesError = e.message ?: "تعذر تحميل أسماء المشاهدين"
            } finally {
                viewerProfilesLoading = false
            }
        }
    }
    if (showViewersDialog) {
        AlertDialog(
            onDismissRequest = { showViewersDialog = false },
            title = { Text("المشاهدون (${viewerParticipantIds.size})") },
            text = {
                Column(
                    Modifier.fillMaxWidth()
                        .heightIn(max = 350.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (viewerProfilesLoading) {
                        Box(Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Brand, modifier = Modifier.size(22.dp))
                        }
                    } else if (viewerProfilesError != null) {
                        Text(viewerProfilesError!!, color = Brand, fontSize = 12.sp)
                    } else if (viewerProfiles.isEmpty()) {
                        Text("لا توجد حسابات ظاهرة حالياً.", color = Muted, fontSize = 12.sp)
                    } else {
                        viewerProfiles.forEach { viewer ->
                            Column(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFF3F0F7))
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    viewer.displayName.ifBlank { viewer.username.ifBlank { "مستخدم" } },
                                    color = Ink,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Text(
                                    "ID: " + viewer.publicId.takeIf { it > 0L }?.toString()?.padStart(8, '0').orEmpty().ifBlank { "غير متاح" },
                                    color = Muted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                    if (state.showDisplayAccounts) {
                        Spacer(Modifier.height(4.dp))
                        Text("حسابات عرض إضافية", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        val displayAccounts = listOf(
                            "ضيف الرافدين" to "عرض-000001",
                            "نور الرافدين" to "عرض-000002",
                            "علي العراقي" to "عرض-000003",
                            "زهراء" to "عرض-000004",
                            "محمد" to "عرض-000005"
                        )
                        displayAccounts.forEach { (displayName, displayId) ->
                            Column(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFF3F0F7))
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Text(displayName, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text("ID: $displayId", color = Muted, fontSize = 11.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showViewersDialog = false }) { Text("إغلاق") } }
        )
    }
}

@Composable
private fun VideoLiveRoomGiftDialogs(
    state: VideoLiveRoomDialogState,
    roomName: String,
    giftOwnerName: String,
    giftWalletBalance: Long,
    giftCatalogLoading: Boolean,
    liveGiftCatalog: List<LiveGiftItem>,
    giftReceiverId: String?,
    giftSending: Boolean,
    onSendLiveGift: () -> Unit
) {
    var showGiftsDialog by state.showGiftsDialog
    var showReportDialog by state.showReportDialog
    var giftMessage by state.giftMessage
    var giftCategory by state.giftCategory
    var selectedGiftKey by state.selectedGiftKey
    var selectedGiftQuantity by state.selectedGiftQuantity
    if (showGiftsDialog) {
        AlertDialog(
            onDismissRequest = { if (!giftSending) { showGiftsDialog = false; giftMessage = null } },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("متجر الهدايا", color = Color.White, fontWeight = FontWeight.Black)
                    Text("إلى $giftOwnerName", color = Color(0xFFBFB4CB), fontSize = 12.sp)
                    Text("رصيدك: 💎 $giftWalletBalance", color = Color(0xFFFFD36B), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 490.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    listOf("الكل", "خفيفة", "حيوانات", "ملكية", "أسطورية").chunked(3).forEach { categories ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            categories.forEach { category ->
                                FilterChip(
                                    selected = giftCategory == category,
                                    onClick = { giftCategory = category },
                                    label = { Text(category, fontSize = 10.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = Color(0xFF2A2035),
                                        selectedContainerColor = Color(0xFF77305C),
                                        labelColor = Color(0xFFD8CDE2),
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }
                    }
                    if (giftCatalogLoading) {
                        Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Brand)
                        }
                    } else {
                        val visible = liveGiftCatalog.filter { item ->
                            item.coinCost in 1..30000 && when (giftCategory) {
                                "خفيفة" -> item.coinCost <= 100
                                "حيوانات" -> item.key in setOf("giraffe","eagle","tiger","lion","dark_lion","dragon","phoenix")
                                "ملكية" -> item.key in setOf("crown","sports_car","rocket","castle")
                                "أسطورية" -> item.coinCost >= 2000
                                else -> true
                            }
                        }
                        visible.chunked(3).forEach { rowItems ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                rowItems.forEach { item ->
                                    val selectedItem = selectedGiftKey == item.key
                                    Column(
                                        Modifier.weight(1f).clip(RoundedCornerShape(15.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    if (selectedItem) listOf(Color(0xFF642748), Color(0xFF311A3D))
                                                    else listOf(Color(0xFF2A2035), Color(0xFF191321))
                                                )
                                            )
                                            .border(
                                                if (selectedItem) 2.dp else 1.dp,
                                                if (selectedItem) Color(0xFFFF4D87) else Color(0xFF493A56),
                                                RoundedCornerShape(15.dp)
                                            )
                                            .clickable {
                                                selectedGiftKey = item.key
                                                selectedGiftQuantity = 1
                                            }.padding(vertical = 9.dp, horizontal = 3.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        LiveGiftArtwork(item.key, item.emoji, size = 58)
                                        Text(item.name, fontSize = 10.sp, maxLines = 1, fontWeight = FontWeight.Bold, color = Color.White)
                                        Text("💎 ${item.coinCost}", fontSize = 10.sp, color = Color(0xFFFFD36B), fontWeight = FontWeight.Bold)
                                    }
                                }
                                repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    val selected = liveGiftCatalog.firstOrNull { it.key == selectedGiftKey }
                    if (selected != null) {
                        Text("الكمية", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(1,5,10,20).forEach { qty ->
                                FilterChip(
                                    selected = selectedGiftQuantity == qty,
                                    onClick = { selectedGiftQuantity = qty },
                                    label = { Text("×$qty") },
                                    modifier = Modifier.weight(1f),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = Color(0xFF2A2035),
                                        selectedContainerColor = Color(0xFF77305C),
                                        labelColor = Color(0xFFD8CDE2),
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }
                        Text("الإجمالي: 💎 ${selected.coinCost.toLong() * selectedGiftQuantity} ماسة",
                            color = Color(0xFFFFD36B), fontWeight = FontWeight.Black)
                    }
                    if (giftReceiverId == null) Text("جاري تحميل بيانات صاحب البث...", color = Brand)
                    giftMessage?.let { Text(it, color = Brand, fontSize = 12.sp) }
                    if (giftSending) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Brand)
                }
            },
            containerColor = Color(0xFF170F22),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFE8E0EF),
            shape = RoundedCornerShape(26.dp),
            confirmButton = {
                val selected = liveGiftCatalog.firstOrNull { it.key == selectedGiftKey }
                val total = (selected?.coinCost ?: 0).toLong() * selectedGiftQuantity
                Button(
                    enabled = !giftSending && !giftCatalogLoading && giftReceiverId != null &&
                        selected != null && total > 0L && total <= giftWalletBalance,
                    onClick = { onSendLiveGift() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFE62E78),
                        contentColor = Color.White,
                        disabledContainerColor = Color(0xFF493A50),
                        disabledContentColor = Color(0xFFB7AEBE)
                    )
                ) { Text(if (giftSending) "جارٍ الإرسال..." else "إرسال الهدية", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    enabled = !giftSending,
                    onClick = { showGiftsDialog = false; giftMessage = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFFF6B9D))
                ) { Text("إلغاء") }
            }
        )
    }
    if (showReportDialog) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("الإبلاغ عن الغرفة") },
            text = { Text("ميزة إرسال البلاغات إلى الإدارة غير مربوطة حالياً. الغرفة: $roomName") },
            confirmButton = { TextButton(onClick = { showReportDialog = false }) { Text("حسناً") } }
        )
    }
}

@Composable
private fun VideoLiveRoomGuestDialogs(
    state: VideoLiveRoomDialogState,
    repository: SupabaseRepository,
    roomName: String,
    isHost: Boolean,
    scope: kotlinx.coroutines.CoroutineScope
) {
    var showGuestManager by state.showGuestManager
    var guestBusy by state.guestBusy
    var guestMessage by state.guestMessage
    var guestRequests by state.guestRequests
    var selectedBroadcastProfileId by state.selectedBroadcastProfileId
    if (showGuestManager && isHost) {
        AlertDialog(
            onDismissRequest = { showGuestManager = false },
            title = { Text(if (state.isAdminRoom) "إدارة مقاعد غرفة الإدارة" else "إدارة ضيوف البث") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (state.isAdminRoom) {
                            "ستة مقاعد للضيوف مع مقعدين مخصصين للإدارة. بعد الموافقة يتحول حساب الضيف إلى ناشر فيديو."
                        } else {
                            "مقعدان للضيوف كحد أقصى. بعد الموافقة يتحول حساب الضيف إلى ناشر فيديو داخل نفس البث."
                        },
                        fontSize = 12.sp, color = Muted
                    )
                    if (guestRequests.isEmpty()) Text("ماكو طلبات حالياً.", color = Muted)
                    guestRequests.forEach { guest ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("حساب: ${guest.userId.take(8)}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(if (guest.status == "pending") "بانتظار الموافقة" else "مقعد ${guest.seatNumber ?: "—"} • ${guest.status}",
                                    fontSize = 10.sp, color = Muted)
                            }
                            if (guest.status == "pending") {
                                TextButton(enabled = !guestBusy, onClick = {
                                    scope.launch {
                                        guestBusy = true
                                        try {
                                            withContext(Dispatchers.IO) { repository.decideLiveRoomGuest(roomName, guest.userId, true) }
                                            guestRequests = withContext(Dispatchers.IO) { repository.loadLiveRoomGuestRequests(roomName) }
                                        } catch (e: Exception) { guestMessage = e.message ?: "تعذر قبول الضيف" }
                                        finally { guestBusy = false }
                                    }
                                }) { Text("قبول") }
                                TextButton(enabled = !guestBusy, onClick = {
                                    scope.launch {
                                        guestBusy = true
                                        try {
                                            withContext(Dispatchers.IO) { repository.decideLiveRoomGuest(roomName, guest.userId, false) }
                                            guestRequests = withContext(Dispatchers.IO) { repository.loadLiveRoomGuestRequests(roomName) }
                                        } catch (e: Exception) { guestMessage = e.message ?: "تعذر رفض الطلب" }
                                        finally { guestBusy = false }
                                    }
                                }) { Text("رفض") }
                            } else if (guest.status == "approved") {
                                TextButton(enabled = !guestBusy, onClick = {
                                    scope.launch {
                                        guestBusy = true
                                        try {
                                            withContext(Dispatchers.IO) {
                                                if (state.isAdminRoom) {
                                                    repository.moderateLiveRoom(
                                                        roomName,
                                                        guest.userId,
                                                        if (guest.seatNumber == 2) "remove_admin" else "remove_seat"
                                                    )
                                                } else {
                                                    repository.removeLiveRoomGuest(roomName, guest.userId)
                                                }
                                            }
                                            guestRequests = withContext(Dispatchers.IO) { repository.loadLiveRoomGuestRequests(roomName) }
                                        } catch (e: Exception) { guestMessage = e.message ?: "تعذر إخراج الضيف" }
                                        finally { guestBusy = false }
                                    }
                                }) { Text("إخراج") }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showGuestManager = false }) { Text("إغلاق") } }
        )
    }
    selectedBroadcastProfileId?.let { profileId ->
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { selectedBroadcastProfileId = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            PublicCommentProfileScreen(
                repository = repository,
                userId = profileId,
                onBack = { selectedBroadcastProfileId = null }
            )
        }
    }
}



private data class VideoLiveRoomStageState(
    val showChat: androidx.compose.runtime.MutableState<Boolean>,
    val isFollowingHost: androidx.compose.runtime.MutableState<Boolean>,
    val followHostBusy: androidx.compose.runtime.MutableState<Boolean>,
    val guestRequestStatus: androidx.compose.runtime.MutableState<String?>,
    val showHeart: androidx.compose.runtime.MutableState<Boolean>,
    val message: androidx.compose.runtime.MutableState<String>,
    val chatItems: androidx.compose.runtime.MutableState<List<LiveChatMessage>>,
    val assistantMessages: androidx.compose.runtime.MutableState<List<LiveRoomAssistantMessage>>,
    val liveParticipantCount: androidx.compose.runtime.MutableState<Int>,
    val chatError: androidx.compose.runtime.MutableState<String?>,
    val sendingChat: androidx.compose.runtime.MutableState<Boolean>,
    val chatRefreshKey: androidx.compose.runtime.MutableState<Int>,
    val showMenu: androidx.compose.runtime.MutableState<Boolean>,
    val liveGiftFlash: androidx.compose.runtime.MutableState<LiveGiftEvent?>,
    val liveGiftQueue: androidx.compose.runtime.MutableState<List<LiveGiftEvent>>,
    val showEndBroadcastDialog: androidx.compose.runtime.MutableState<Boolean>,
    val connectionError: androidx.compose.runtime.MutableState<String?>,
    val showViewersDialog: androidx.compose.runtime.MutableState<Boolean>,
    val showRoomDetailsDialog: androidx.compose.runtime.MutableState<Boolean>,
    val selectedBroadcastProfileId: androidx.compose.runtime.MutableState<String?>,
    val guestBusy: androidx.compose.runtime.MutableState<Boolean>,
    val showGuestManager: androidx.compose.runtime.MutableState<Boolean>,
    val guestMessage: androidx.compose.runtime.MutableState<String?>,
    val guestControlMenuId: androidx.compose.runtime.MutableState<String?>,
    val guestControlBusyId: androidx.compose.runtime.MutableState<String?>,
    val onGuestControl: (String, String, String) -> Unit,
    val onGuestFlipCamera: () -> Unit,
    val onGuestLeaveSeat: () -> Unit,
    val context: android.content.Context,
    val repository: SupabaseRepository,
    val roomName: String,
    val isHost: Boolean,
    val liveRoom: Room,
    val scope: kotlinx.coroutines.CoroutineScope,
    val onBack: () -> Unit,
    val cameraEnabled: Boolean,
    val micEnabled: Boolean,
    val connectionState: String,
    val connected: Boolean,
    val credentials: LiveKitCredentials?,
    val remoteVideoTrack: VideoTrack?,
    val remoteVideoTracks: Map<String, VideoTrack>,
    val localVideoTrack: VideoTrack?,
    val liveElapsedSeconds: Long,
    val joinNotice: String?,
    val liveChatListState: androidx.compose.foundation.lazy.LazyListState,
    val giftReceiverId: String?,
    val giftSending: Boolean,
    val broadcastOwnerName: String,
    val broadcastOwnerAvatar: String?,
    val broadcastOwnerCreatorLevel: Int,
    val broadcastOwnerPublicId: String,
    val broadcastOwnerId: String?,
    val battleError: String?,
    val liveBattleState: LiveBattleState?,
    val showBattleResult: Boolean,
    val battleOpponentRoom: Room?,
    val battleOpponentVideoTrack: VideoTrack?,
    val guestRequests: List<LiveRoomGuestRequest>,
    val activeLiveRoomInfo: LiveRoomInfo?,
    val openBattleRoomPicker: () -> Unit,
    val openLiveGiftShop: () -> Unit,
    val onSendGiftUser: (String, String) -> Unit,
    val canRetryGuestActivation: Boolean,
    val onRequestCameraPermission: () -> Unit,
    val onRequestMicPermission: () -> Unit
)

@Composable
private fun VideoLiveRoomStage(state: VideoLiveRoomStageState) {
    var showChat by state.showChat
    var isFollowingHost by state.isFollowingHost
    var followHostBusy by state.followHostBusy
    var guestRequestStatus by state.guestRequestStatus
    var showHeart by state.showHeart
    var message by state.message
    var chatItems by state.chatItems
    var assistantMessages by state.assistantMessages
    var liveParticipantCount by state.liveParticipantCount
    var chatError by state.chatError
    var sendingChat by state.sendingChat
    var chatRefreshKey by state.chatRefreshKey
    var showMenu by state.showMenu
    var liveGiftFlash by state.liveGiftFlash
    var liveGiftQueue by state.liveGiftQueue
    var showEndBroadcastDialog by state.showEndBroadcastDialog
    var connectionError by state.connectionError
    var showViewersDialog by state.showViewersDialog
    var showRoomDetailsDialog by state.showRoomDetailsDialog
    var selectedBroadcastProfileId by state.selectedBroadcastProfileId
    var guestBusy by state.guestBusy
    var showGuestManager by state.showGuestManager
    var guestMessage by state.guestMessage
    var guestControlMenuId by state.guestControlMenuId
    var guestControlBusyId by state.guestControlBusyId
    val onGuestControl = state.onGuestControl
    val onGuestFlipCamera = state.onGuestFlipCamera
    val onGuestLeaveSeat = state.onGuestLeaveSeat
    val context = state.context
    val repository = state.repository
    val roomName = state.roomName
    val isHost = state.isHost
    val liveRoom = state.liveRoom
    val scope = state.scope
    val onBack = state.onBack
    val cameraEnabled = state.cameraEnabled
    val micEnabled = state.micEnabled
    val connectionState = state.connectionState
    val connected = state.connected
    val credentials = state.credentials
    val remoteVideoTrack = state.remoteVideoTrack
    val remoteVideoTracks = state.remoteVideoTracks
    val localVideoTrack = state.localVideoTrack
    val liveElapsedSeconds = state.liveElapsedSeconds
    val joinNotice = state.joinNotice
    val liveChatListState = state.liveChatListState
    val giftReceiverId = state.giftReceiverId
    val giftSending = state.giftSending
    val broadcastOwnerName = state.broadcastOwnerName
    val broadcastOwnerAvatar = state.broadcastOwnerAvatar
    val broadcastOwnerCreatorLevel = state.broadcastOwnerCreatorLevel
    val broadcastOwnerPublicId = state.broadcastOwnerPublicId
    val broadcastOwnerId = state.broadcastOwnerId
    val battleError = state.battleError
    val liveBattleState = state.liveBattleState
    var battleCancelling by remember(roomName) { mutableStateOf(false) }
    var battleCancelRequested by remember(roomName) { mutableStateOf(false) }
    LaunchedEffect(liveBattleState?.id) { battleCancelRequested = false }
    val showBattleResult = state.showBattleResult
    val battleOpponentRoom = state.battleOpponentRoom
    val battleOpponentVideoTrack = state.battleOpponentVideoTrack
    val guestRequests = state.guestRequests
    val activeLiveRoomInfo = state.activeLiveRoomInfo
    val openBattleRoomPicker = state.openBattleRoomPicker
    val openLiveGiftShop = state.openLiveGiftShop
    val onSendGiftUser = state.onSendGiftUser
    val canRetryGuestActivation = state.canRetryGuestActivation
    val onRequestCameraPermission = state.onRequestCameraPermission
    val onRequestMicPermission = state.onRequestMicPermission
Box(Modifier.fillMaxSize().background(Color.Black)) {
        // Keep the current broadcaster as the full-screen layer and float both PK feeds above it.
        if ((liveBattleState?.status == "active" || liveBattleState?.status == "completed") &&
            battleOpponentRoom != null && liveBattleState != null) {
            val battle = liveBattleState!!
            val mainTrack = if ((isHost || credentials?.role == "guest") && cameraEnabled) localVideoTrack else remoteVideoTrack
            val isChallengerRoom = roomName == battle.challengerRoomKey
            val localCameraMirror = (isHost || credentials?.role == "guest") &&
                cameraEnabled &&
                (localVideoTrack as? LocalVideoTrack)?.options?.position == CameraPosition.FRONT
            // Active challenge: exactly two equal side-by-side live feeds.
            // Guest PiP tiles are intentionally not rendered while the battle is active.
            BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
                Column(Modifier.fillMaxSize()) {
                    Spacer(Modifier.height(104.dp))
                    LiveBattleScoreBoard(
                        battle = battle,
                        currentUserId = repository.currentUserId().orEmpty(),
                        showResult = showBattleResult,
                        cancelling = battleCancelling || battleCancelRequested,
                        onCancel = {
                            val battleToCancel = liveBattleState
                            if (battleToCancel != null && !battleCancelling && !battleCancelRequested) {
                                scope.launch {
                                    battleCancelling = true
                                    connectionError = null
                                    try {
                                        withContext(Dispatchers.IO) {
                                            repository.cancelLiveBattleInvite(battleToCancel.id)
                                        }
                                        battleCancelRequested = true
                                    } catch (e: Exception) {
                                        connectionError = e.message ?: "تعذر إلغاء التحدي"
                                    } finally {
                                        battleCancelling = false
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        Modifier.fillMaxWidth().fillMaxHeight(0.42f),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                    LiveBattleCameraTile(
                        room = if (isChallengerRoom) liveRoom else battleOpponentRoom!!,
                        track = if (isChallengerRoom) mainTrack else battleOpponentVideoTrack,
                        mirror = isChallengerRoom && localCameraMirror,
                        modifier = Modifier.weight(1f)
                    )
                    LiveBattleCameraTile(
                        room = if (isChallengerRoom) battleOpponentRoom!! else liveRoom,
                        track = if (isChallengerRoom) battleOpponentVideoTrack else mainTrack,
                        mirror = !isChallengerRoom && localCameraMirror,
                        modifier = Modifier.weight(1f)
                    )
                }
                }
            }
        } else if (activeLiveRoomInfo?.isAdminRoom == true) {
            AdminVideoRoomGrid(
                repository = repository,
                roomName = roomName,
                room = liveRoom,
                isHost = isHost,
                ownerId = activeLiveRoomInfo.ownerId,
                ownerName = broadcastOwnerName,
                ownerAvatar = broadcastOwnerAvatar,
                currentUserId = repository.currentUserId(),
                remoteVideoTracks = remoteVideoTracks,
                localVideoTrack = localVideoTrack,
                cameraEnabled = cameraEnabled,
                canRetryGuestActivation = canRetryGuestActivation,
                onRequestCameraPermission = onRequestCameraPermission,
                onOpenProfile = { selectedBroadcastProfileId = it },
                onSendGiftUser = onSendGiftUser
            )
        } else {
            val localIsBroadcastOwner = isHost && credentials?.role != "guest"
            val ownerTrack = if (localIsBroadcastOwner) localVideoTrack else {
                broadcastOwnerId?.let { remoteVideoTracks[it] } ?: remoteVideoTrack
            }
            val remoteGuestTracks = remoteVideoTracks.entries
                .filter { it.value != ownerTrack && it.key != broadcastOwnerId }
                .map { it.key to it.value }
            val guestTracks = (remoteGuestTracks +
                if (credentials?.role == "guest" && cameraEnabled && localVideoTrack != null) {
                    listOf(repository.currentUserId() to localVideoTrack!!)
                } else emptyList()
            ).distinctBy { it.first }.take(2)

            // Keep the broadcaster as the full-screen background.
            // Guest cameras are floating picture-in-picture windows, not a side rail.
            Box(
                Modifier.fillMaxSize()
                    .clip(RoundedCornerShape(0.dp))
                    .background(Color(0xFF101014))
            ) {
                LiveKitRemoteVideo(
                    liveRoom,
                    ownerTrack,
                    Modifier.fillMaxSize(),
                    mirror = localIsBroadcastOwner &&
                        (ownerTrack as? LocalVideoTrack)?.options?.position == CameraPosition.FRONT
                )

                if (guestTracks.isNotEmpty()) {
                    Column(
                        Modifier.align(Alignment.CenterEnd)
                            .padding(end = 12.dp)
                            .offset(y = 110.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        guestTracks.forEachIndexed { index, (guestId, guestTrack) ->
                            val controlGuestId = guestId.orEmpty()
                            val tileWidth = if (guestTracks.size > 1) 98.dp else 118.dp
                            Box(
                                Modifier.width(tileWidth)
                                    .aspectRatio(0.62f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF101014))
                                    .border(1.dp, Color.White.copy(alpha = 0.82f), RoundedCornerShape(16.dp))
                            ) {
                                LiveKitRemoteVideo(
                                    liveRoom,
                                    guestTrack,
                                    Modifier.fillMaxSize(),
                                    mirror = guestId == repository.currentUserId() &&
                                        (guestTrack as? LocalVideoTrack)?.options?.position == CameraPosition.FRONT
                                )
                                Box(
                                    Modifier.align(Alignment.TopStart)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xAA17131F))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        if (guestTracks.size > 1) "ضيف ${index + 1}" else "ضيف",
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (isHost && controlGuestId.isNotBlank()) {
                                    Box(Modifier.align(Alignment.TopEnd).padding(3.dp)) {
                                        Box(
                                            Modifier.size(28.dp).clip(CircleShape)
                                                .background(Color(0xCC17131F))
                                                .clickable { guestControlMenuId = controlGuestId },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("⋮", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
                                        }
                                        DropdownMenu(
                                            expanded = guestControlMenuId == controlGuestId,
                                            onDismissRequest = { guestControlMenuId = null }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("إغلاق كاميرا الضيف") },
                                                leadingIcon = { Icon(Icons.Default.VideocamOff, null) },
                                                enabled = guestControlBusyId == null,
                                                onClick = { onGuestControl(controlGuestId, "disable_camera", "تم إرسال أمر إغلاق كاميرا الضيف.") }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("كتم مايك الضيف") },
                                                leadingIcon = { Icon(Icons.Default.MicOff, null) },
                                                enabled = guestControlBusyId == null,
                                                onClick = { onGuestControl(controlGuestId, "mute_microphone", "تم إرسال أمر كتم مايك الضيف.") }
                                            )
                                            HorizontalDivider()
                                            DropdownMenuItem(
                                                text = { Text("إنزال الضيف من البث", color = Brand, fontWeight = FontWeight.Bold) },
                                                leadingIcon = { Icon(Icons.Default.Close, null, tint = Brand) },
                                                enabled = guestControlBusyId == null,
                                                onClick = { onGuestControl(controlGuestId, "remove_guest", "تم إنزال الضيف من البث.") }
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
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0x99000000), Color.Transparent, Color(0xAA000000)))
        ))
        Row(
            Modifier.align(Alignment.TopStart).fillMaxWidth().statusBarsPadding()
                .padding(start = 10.dp, end = 8.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isHost) {
                IconButton(onClick = { showEndBroadcastDialog = true }, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Default.Close, "إنهاء البث", tint = Color(0xFFFF5268))
                }
            } else {
                IconButton(onClick = onBack, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Default.ArrowBack, "مغادرة البث", tint = Color.White)
                }
            }
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF484848))
                    .clickable(enabled = !broadcastOwnerId.isNullOrBlank()) {
                        selectedBroadcastProfileId = broadcastOwnerId
                    },
                contentAlignment = Alignment.Center
            ) {
                if (!broadcastOwnerAvatar.isNullOrBlank()) {
                    AsyncImage(
                        model = broadcastOwnerAvatar,
                        contentDescription = "صورة صاحب البث",
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(Icons.Default.Person, null, tint = Color.White)
                }
            }
            Column(
                Modifier.weight(1f).padding(start = 8.dp)
                    .clickable(enabled = !broadcastOwnerId.isNullOrBlank()) {
                        selectedBroadcastProfileId = broadcastOwnerId
                    }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(broadcastOwnerName, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Box(
                        Modifier.padding(start = 5.dp).clip(RoundedCornerShape(7.dp))
                            .background(Color(0x663B2C14)).padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text("LV. $broadcastOwnerCreatorLevel", color = Color(0xFFFFDA85), fontSize = 9.sp, fontWeight = FontWeight.Black)
                    }
                    if (broadcastOwnerId == DESIGNATED_OWNER_PROFILE_ID) {
                        Icon(Icons.Default.Verified, contentDescription = "حساب موثق", tint = Color(0xFF168BFA),
                            modifier = Modifier.padding(start = 4.dp).size(16.dp))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (isHost) "أنت تبث الآن" else "بث مباشر", color = Color(0xFFFFB6C4), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    Text("  •  ${String.format(java.util.Locale.US, "%02d:%02d", liveElapsedSeconds / 60, liveElapsedSeconds % 60)}", color = Color.White.copy(alpha = .88f), fontSize = 10.sp)
                }
                Text("ID: $broadcastOwnerPublicId", color = Color.White.copy(alpha = .78f), fontSize = 9.sp)
                activeLiveRoomInfo?.takeIf { it.isTrending && it.trendingNumber != null }?.let { liveInfo ->
                    Text("🔥 الترند رقم ${liveInfo.trendingNumber}", color = Color(0xFFFFD36B),
                        fontSize = 10.sp, fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(top = 2.dp))
                }
            }
            if (!isHost && !giftReceiverId.isNullOrBlank() && giftReceiverId != repository.currentUserId()) {
                Box(
                    Modifier.clip(RoundedCornerShape(20.dp))
                        .background(if (isFollowingHost) Color(0x553F3F3F) else Brand)
                        .clickable(enabled = !followHostBusy) {
                            val ownerId = giftReceiverId
                            if (!ownerId.isNullOrBlank()) {
                                followHostBusy = true
                                scope.launch {
                                    try {
                                        isFollowingHost = withContext(Dispatchers.IO) { repository.toggleFollow(ownerId) }
                                    } catch (e: Exception) {
                                        connectionError = e.message ?: "تعذر متابعة المضيف"
                                    } finally { followHostBusy = false }
                                }
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(if (followHostBusy) "..." else if (isFollowingHost) "متابَع ✓" else "+ متابعة",
                        color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clip(RoundedCornerShape(18.dp))
                        .background(Color(0x66000000))
                        .clickable { showViewersDialog = true }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Icon(Icons.Default.Visibility, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Text("  $liveParticipantCount", color = Color.White, fontSize = 11.sp)
                    Text("متصل فعلياً", color = Color(0xFFBCE9DB), fontSize = 9.sp)
                }
                if (isHost) {
                    Box {
                        IconButton(
                            onClick = { showMenu = !showMenu },
                            modifier = Modifier.size(40.dp).background(Color(0xCC25212B), CircleShape)
                        ) { Icon(Icons.Default.Menu, "قائمة المضيف", tint = Color.White, modifier = Modifier.size(25.dp)) }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(text = { Text("تفاصيل البث") }, leadingIcon = { Icon(Icons.Default.Info, null) },
                                onClick = { showMenu = false; showRoomDetailsDialog = true })
                            DropdownMenuItem(text = { Text("دعم البث") }, leadingIcon = { Icon(Icons.Default.Diamond, null) },
                                onClick = { showMenu = false; showRoomDetailsDialog = true })
                            DropdownMenuItem(text = { Text("الهدايا") }, leadingIcon = { Icon(Icons.Default.CardGiftcard, null) },
                                onClick = { showMenu = false; openLiveGiftShop() })
                            DropdownMenuItem(text = { Text("المشاهدون") }, leadingIcon = { Icon(Icons.Default.Groups, null) },
                                onClick = { showMenu = false; showViewersDialog = true })
                            DropdownMenuItem(text = { Text("المضيف") }, leadingIcon = { Icon(Icons.Default.EmojiEvents, null) },
                                onClick = { showMenu = false; showRoomDetailsDialog = true })
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text("مشاركة") }, leadingIcon = { Icon(Icons.Default.Share, null) },
                                onClick = {
                                    showMenu = false
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, "شاهد بث $roomName على الرافدين تيك")
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(shareIntent, "مشاركة البث")) }
                                })
                            DropdownMenuItem(text = { Text("كاميرا") }, leadingIcon = { Icon(if (cameraEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff, null) },
                                onClick = { showMenu = false; onRequestCameraPermission() })
                            DropdownMenuItem(text = { Text("قلب الكاميرا") }, leadingIcon = { Icon(Icons.Default.Cameraswitch, null) },
                                onClick = {
                                    showMenu = false
                                    scope.launch {
                                        try {
                                            val track = localVideoTrack as? LocalVideoTrack
                                            val nextPosition = when (track?.options?.position) {
                                                CameraPosition.FRONT -> CameraPosition.BACK
                                                CameraPosition.BACK -> CameraPosition.FRONT
                                                else -> CameraPosition.FRONT
                                            }
                                            track?.switchCamera(position = nextPosition)
                                        } catch (e: Exception) { connectionError = e.message ?: "تعذر تبديل الكاميرا" }
                                    }
                                })
                            DropdownMenuItem(text = { Text("مايك") }, leadingIcon = { Icon(if (micEnabled) Icons.Default.Mic else Icons.Default.MicOff, null) },
                                onClick = { showMenu = false; onRequestMicPermission() })
                            DropdownMenuItem(text = { Text("تعليقات") }, leadingIcon = { Icon(Icons.Default.Chat, null) },
                                onClick = { showMenu = false; showChat = !showChat })
                        }
                    }
                }
            }

        }

        val isAdministrationRoom = activeLiveRoomInfo?.isAdminRoom == true
        val activeGuestSeatCount = if (isAdministrationRoom) {
            guestRequests.count { it.status == "approved" && it.seatNumber in 3..8 }
        } else {
            guestRequests.count { it.status == "approved" }
        }
        if (isHost && liveBattleState?.status !in setOf("active", "completed")) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 82.dp, end = 12.dp)
                    .clip(RoundedCornerShape(18.dp)).background(Color(0xCC47236D))
                    .clickable { showGuestManager = true }.padding(horizontal = 13.dp, vertical = 9.dp)
            ) {
                Text("👥 الضيوف " + activeGuestSeatCount + "/" + (if (isAdministrationRoom) "6" else "2") + " • الطلبات " + guestRequests.count { it.status == "pending" },
                    color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        } else if (credentials?.role == "guest") {
            Row(
                Modifier.align(Alignment.TopStart).fillMaxWidth()
                    .padding(horizontal = 12.dp).padding(top = 132.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .background(Color(0xCC25212B))
                        .clickable(enabled = !guestBusy) { onRequestMicPermission() }
                        .padding(horizontal = 5.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(if (micEnabled) Icons.Default.MicOff else Icons.Default.Mic, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text(if (micEnabled) "كتم المايك" else "تشغيل المايك", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .background(Color(0xCC25212B))
                        .clickable(enabled = !guestBusy) { onRequestCameraPermission() }
                        .padding(horizontal = 5.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(if (cameraEnabled) Icons.Default.VideocamOff else Icons.Default.Videocam,
                            null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text(if (cameraEnabled) "إغلاق كاميرتي" else "تشغيل كاميرتي",
                            color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .background(Color(0xCC25212B))
                        .clickable(enabled = !guestBusy && cameraEnabled) { onGuestFlipCamera() }
                        .padding(horizontal = 5.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Cameraswitch, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text("قلب الكاميرا", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .background(Color(0xCC79283F))
                        .clickable(enabled = !guestBusy) { onGuestLeaveSeat() }
                        .padding(horizontal = 5.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Close, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Text(if (guestBusy) "جارٍ النزول..." else "نزول من البث", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            Box(
                Modifier.align(Alignment.TopStart).padding(top = 132.dp, start = 12.dp)
                    .clip(RoundedCornerShape(18.dp)).background(Color(0xCC47236D))
                    .clickable(enabled = !guestBusy && guestRequestStatus != "pending" && guestRequestStatus != "approved") {
                        scope.launch {
                            guestBusy = true
                            guestMessage = null
                            try {
                                guestRequestStatus = withContext(Dispatchers.IO) { repository.requestLiveRoomGuest(roomName) }
                                guestMessage = "تم إرسال طلب الانضمام. انتظر موافقة صاحب البث."
                            } catch (e: Exception) { guestMessage = e.message ?: "تعذر إرسال طلب الضيف" }
                            finally { guestBusy = false }
                        }
                    }.padding(horizontal = 13.dp, vertical = 9.dp)
            ) {
                Text(when (guestRequestStatus) {
                    "pending" -> "⏳ طلبك قيد الانتظار"
                    "approved" -> "✓ تمت الموافقة"
                    "rejected" -> "تم رفض الطلب"
                    "removed" -> "انتهت مشاركتك"
                    else -> if (guestBusy) "جارٍ الإرسال..." else "🎥 طلب الصعود كضيف"
                }, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        guestMessage?.let { msg ->
            Text(msg, color = Color.White, fontSize = 10.sp,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 175.dp, start = 12.dp, end = 12.dp)
                    .clip(RoundedCornerShape(10.dp)).background(Color(0xCC21162B)).padding(8.dp))
        }
        if (!isHost) {
            Row(
                Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal = 12.dp).padding(top = 82.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(Color(0x8821162B))
                    .clickable { showRoomDetailsDialog = true }.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                    Text("تفاصيل البث", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(Color(0x882F1458))
                    .clickable { openLiveGiftShop() }.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                    Text("🎁 الهدايا", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(Color(0x8821162B))
                    .clickable { showViewersDialog = true }.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                    Text("👥 المشاهدون", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (showHeart) {
            Text("♥", color = Color(0xFFFF3157), fontSize = 42.sp,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 30.dp, bottom = 150.dp))
            LaunchedEffect(showHeart) { kotlinx.coroutines.delay(700); showHeart = false }
        }

        Column(
            Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .padding(start = 10.dp, end = if (isHost) 76.dp else 10.dp, bottom = 8.dp)
                .navigationBarsPadding()
                .imePadding()
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0x66000000))))
                .padding(horizontal = 3.dp, vertical = 7.dp)
        ) {
            battleError?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = Color(0xFFFFC1CE), fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
            }
            if (connectionError != null) {
                Text(connectionError!!, color = Color(0xFFFFC1CE), fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 5.dp).clip(RoundedCornerShape(8.dp))
                        .background(Color(0x88000000)).padding(7.dp))
            }
            if (showChat) {
                joinNotice?.let { notice ->
                    Text(notice, color = Color.White.copy(alpha = .78f), fontSize = 10.sp,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 3.dp).clip(RoundedCornerShape(12.dp))
                            .background(Color(0x55333333)).padding(horizontal = 9.dp, vertical = 4.dp),
                        textAlign = TextAlign.Center)
                }
                assistantMessages.lastOrNull()?.let { assistant ->
                    Column(
                        Modifier.fillMaxWidth().padding(bottom = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x663B2D13))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("مساعد الرافدين", color = Color(0xFFFFD36B), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("BOT · مساعد آلي", color = Color(0xFF9BE7D4), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(assistant.body, color = Color.White, fontSize = 11.sp, maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    }
                }
                LazyColumn(
                    state = liveChatListState,
                    reverseLayout = true,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 125.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    items(chatItems.takeLast(40).asReversed()) { item ->
                    Row(
                        Modifier.fillMaxWidth().padding(top = 2.dp),
                        horizontalArrangement = Arrangement.Absolute.Right,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.widthIn(max = 220.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0x770A0A0F))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable(enabled = item.userId.isNotBlank()) {
                                    selectedBroadcastProfileId = item.userId
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(item.displayName, color = Color(0xFFFFD2A5), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                        maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    Text("LV.${item.accountLevel.coerceIn(1, 40)}", color = Color(0xFF9FD8FF), fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold, maxLines = 1)
                                }
                                if (item.isVerified || item.userId == DESIGNATED_OWNER_PROFILE_ID) {
                                    VerifiedBadge(size = 13.dp, modifier = Modifier.padding(start = 3.dp))
                                }
                            }
                            Text(item.text, color = Color.White, fontSize = 11.sp, maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.width(6.dp))
                        if (item.userId == DESIGNATED_OWNER_PROFILE_ID) {
                            ManagerAvatarWithFrame(
                                avatarUrl = item.avatarUrl,
                                size = 40.dp,
                                contentDescription = item.displayName,
                                modifier = Modifier.clickable { selectedBroadcastProfileId = item.userId }
                            )
                        } else {
                            Box(
                                Modifier.size(24.dp).clip(CircleShape).background(Color(0xFF302A3A))
                                    .clickable(enabled = item.userId.isNotBlank()) { selectedBroadcastProfileId = item.userId }
                            ) {
                                if (!item.avatarUrl.isNullOrBlank()) {
                                    AsyncImage(model = item.avatarUrl, contentDescription = item.displayName,
                                        modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                } else {
                                    Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.align(Alignment.Center))
                                }
                            }
                        }
                    }
                    }
                }
                chatError?.let { Text(it, color = Color(0xFFFFA8B8), fontSize = 10.sp) }
            }
            if (!isHost) {
                Row(Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 5.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "شاهد بث $roomName على الرافدين تيك")
                        }
                        runCatching { context.startActivity(Intent.createChooser(shareIntent, "مشاركة البث")) }
                    }, modifier = Modifier.size(40.dp).background(Color(0x88332A40), CircleShape)) {
                        Icon(Icons.Default.Share, "مشاركة البث", tint = Color.White)
                    }
                    IconButton(onClick = { openLiveGiftShop() },
                        modifier = Modifier.size(40.dp).background(Color(0x88332A40), CircleShape)) {
                        Icon(Icons.Default.CardGiftcard, "إرسال هدية", tint = Color(0xFFFFB1CF))
                    }
                    IconButton(enabled = !giftSending && giftReceiverId != null,
                        onClick = { openLiveGiftShop() },
                        modifier = Modifier.size(40.dp).background(Color(0x88332A40), CircleShape)) {
                        Text("🌹", fontSize = 22.sp)
                    }
                    IconButton(onClick = { showViewersDialog = true },
                        modifier = Modifier.size(40.dp).background(Color(0x88332A40), CircleShape)) {
                        Icon(Icons.Default.Groups, "المشاهدون", tint = Color.White)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = message, onValueChange = { message = it },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Send),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                        onSend = {
                            val textToSend = message.trim()
                            if (textToSend.isNotBlank() && !sendingChat) {
                                message = ""
                                chatItems = chatItems + LiveChatMessage("local", textToSend, "أنت", null)
                                scope.launch {
                                    sendingChat = true
                                    try {
                                        withContext(Dispatchers.IO) { repository.sendLiveChatMessage(roomName, textToSend) }
                                        chatError = null
                                        chatRefreshKey++
                                    } catch (e: Exception) {
                                        chatError = e.message ?: "تعذر إرسال التعليق"
                                    } finally { sendingChat = false }
                                }
                            }
                        }
                    ),
                    placeholder = { Text(if (isHost) "أضف تعليقاً..." else "اكتب تعليقاً...") },
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Color.White.copy(alpha = .6f),
                        unfocusedBorderColor = Color.White.copy(alpha = .35f),
                        cursorColor = Color.White,
                        focusedContainerColor = Color(0x66000000),
                        unfocusedContainerColor = Color(0x66000000)
                    )
                )
                IconButton(
                    enabled = message.isNotBlank() && !sendingChat,
                    onClick = {
                        val textToSend = message.trim()
                        if (textToSend.isNotBlank()) {
                            message = ""
                            chatItems = chatItems + LiveChatMessage("local", textToSend, "أنت", null)
                            scope.launch {
                                sendingChat = true
                                try {
                                    withContext(Dispatchers.IO) { repository.sendLiveChatMessage(roomName, textToSend) }
                                    chatError = null
                                    chatRefreshKey++
                                } catch (e: Exception) { chatError = e.message ?: "تعذر إرسال التعليق" }
                                finally { sendingChat = false }
                            }
                        }
                    },
                    modifier = Modifier.padding(start = 5.dp).size(42.dp).background(Brand, CircleShape)
                ) { Icon(Icons.Default.Send, "إرسال التعليق", tint = Color.White) }
                if (isHost) {
                    Box(
                        modifier = Modifier.padding(start = 4.dp).size(38.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFFFF8A35), Color(0xFF5AA9FF))
                                )
                            )
                            .clickable(enabled = liveBattleState?.status != "pending" && liveBattleState?.status != "active") {
                                openBattleRoomPicker()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (liveBattleState?.status == "pending") "…" else "PK",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black
                        )
                        if (liveBattleState?.status == "pending") {
                            Box(
                                Modifier.align(Alignment.BottomEnd).padding(2.dp)
                                    .size(7.dp).background(Color(0xFFFFD45C), CircleShape)
                            )
                        }
                    }
                }
            }
        }
        liveGiftFlash?.let {
            LiveGiftCelebrationOverlay(
                gift = it,
                recipientRoom = liveRoom,
                recipientTrack = if ((isHost || credentials?.role == "guest") && cameraEnabled) localVideoTrack else remoteVideoTrack,
                recipientMirror = isHost && cameraEnabled,
                onVideoFinished = {
                    if (liveGiftFlash?.id == it.id) {
                        liveGiftFlash = liveGiftQueue.firstOrNull()
                        liveGiftQueue = liveGiftQueue.drop(1)
                    }
                }
            )
        }
        if (!connected) {
            if (connectionError != null) {
                Column(
                    Modifier.align(Alignment.Center).padding(horizontal = 24.dp)
                        .fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(Color(0xE6201724)).padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.WifiOff, null, tint = Color(0xFFFF8798), modifier = Modifier.size(30.dp))
                    Text("تعذر الاتصال بالبث", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(connectionError.orEmpty(), color = Color.White.copy(alpha = .86f), fontSize = 12.sp, textAlign = TextAlign.Center)
                    TextButton(onClick = onBack) { Text("رجوع إلى قائمة البثوث", color = Color.White) }
                }
            } else {
                Row(Modifier.align(Alignment.Center).clip(RoundedCornerShape(14.dp))
                    .background(Color(0xAA000000)).padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = Brand, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("  ${connectionState}", color = Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun AdminVideoRoomGrid(
    repository: SupabaseRepository,
    roomName: String,
    room: Room,
    isHost: Boolean,
    ownerId: String?,
    ownerName: String,
    ownerAvatar: String?,
    currentUserId: String?,
    remoteVideoTracks: Map<String, VideoTrack>,
    localVideoTrack: VideoTrack?,
    cameraEnabled: Boolean,
    canRetryGuestActivation: Boolean,
    onRequestCameraPermission: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onSendGiftUser: (String, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var requests by remember(roomName) { mutableStateOf<List<LiveRoomGuestRequest>>(emptyList()) }
    var profiles by remember(roomName) { mutableStateOf<Map<String, SupabaseRepository.DiscoverProfile>>(emptyMap()) }
    var lockedSeats by remember(roomName) { mutableStateOf<Set<Int>>(emptySet()) }
    var error by remember(roomName) { mutableStateOf<String?>(null) }
    var selectedEmptySeat by remember(roomName) { mutableStateOf<Int?>(null) }
    var selectedOccupiedSeat by remember(roomName) { mutableStateOf<Pair<Int, String>?>(null) }
    var selectedProfileUser by remember(roomName) { mutableStateOf<Pair<String, String>?>(null) }
    var showQueue by remember(roomName) { mutableStateOf(false) }
    var busy by remember(roomName) { mutableStateOf(false) }
    var mutedUsers by remember(roomName) { mutableStateOf<Set<String>>(emptySet()) }
    var cameraOffUsers by remember(roomName) { mutableStateOf<Set<String>>(emptySet()) }

    val cohostId = requests.firstOrNull { it.status == "approved" && it.seatNumber == 2 }?.userId
    val isCoHost = !currentUserId.isNullOrBlank() && cohostId == currentUserId
    val isModerator = isHost || isCoHost
    val occupied = remember(requests, ownerId) {
        buildMap<Int, String> {
            if (!ownerId.isNullOrBlank()) put(1, ownerId)
            requests.filter { it.status == "approved" && it.seatNumber in 2..8 }
                .forEach { request -> request.seatNumber?.let { put(it, request.userId) } }
        }
    }

    LaunchedEffect(roomName, currentUserId, isHost) {
        while (true) {
            try {
                requests = withContext(Dispatchers.IO) { repository.loadLiveRoomGuestRequests(roomName) }
                lockedSeats = withContext(Dispatchers.IO) { repository.loadLockedLiveRoomVideoSeats(roomName) }
                val participantIds = room.remoteParticipants.values.mapNotNull { it.identity?.value }
                val allIds = (listOfNotNull(ownerId, cohostId, currentUserId) +
                    requests.map { it.userId } + participantIds).distinct()
                if (allIds.isNotEmpty()) {
                    profiles = withContext(Dispatchers.IO) {
                        repository.loadPublicProfiles(allIds).associateBy { it.id }
                    }
                }
                error = null
            } catch (e: Exception) {
                error = e.message ?: "تعذر تحديث مقاعد الإدارة"
            }
            delay(2200)
        }
    }

    fun displayName(userId: String?, fallback: String): String {
        if (userId.isNullOrBlank()) return fallback
        if (userId == ownerId) return ownerName.ifBlank { "صاحب الغرفة" }
        return profiles[userId]?.displayName?.ifBlank { profiles[userId]?.username.orEmpty() }
            ?.ifBlank { "مستخدم" } ?: "مستخدم"
    }

    fun avatarUrl(userId: String?): String? {
        if (userId.isNullOrBlank()) return null
        if (userId == ownerId) return ownerAvatar
        return profiles[userId]?.avatarUrl
    }

    fun trackFor(userId: String?): VideoTrack? {
        if (userId.isNullOrBlank()) return null
        return if (userId == currentUserId) localVideoTrack else remoteVideoTracks[userId]
    }

    fun requestSeat(seatNumber: Int) {
        if (busy || currentUserId.isNullOrBlank()) return
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { repository.requestLiveRoomVideoSeat(roomName, seatNumber) }
                error = "تم إرسال طلبك للمقعد " + seatNumber + "، بانتظار موافقة الإدارة."
                selectedEmptySeat = null
                requests = withContext(Dispatchers.IO) { repository.loadLiveRoomGuestRequests(roomName) }
            } catch (e: Exception) {
                error = e.message ?: "تعذر إرسال طلب المقعد"
            } finally {
                busy = false
            }
        }
    }

    fun approveForSeat(userId: String, seatNumber: Int) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repository.decideLiveRoomVideoSeat(roomName, userId, true, seatNumber)
                }
                selectedEmptySeat = null
                requests = withContext(Dispatchers.IO) { repository.loadLiveRoomGuestRequests(roomName) }
                error = "تم تعيين الضيف في المقعد " + seatNumber
            } catch (e: Exception) {
                error = e.message ?: "تعذر قبول طلب الضيف"
            } finally {
                busy = false
            }
        }
    }

    fun performSeatAction(targetUserId: String, action: String) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    when (action) {
                        "mute" -> repository.sendLiveRoomGuestControl(roomName, targetUserId, "mute_microphone")
                        "unmute" -> repository.sendLiveRoomGuestControl(roomName, targetUserId, "unmute_microphone")
                        "camera_off" -> repository.sendLiveRoomGuestControl(roomName, targetUserId, "disable_camera")
                        "camera_on" -> repository.sendLiveRoomGuestControl(roomName, targetUserId, "enable_camera")
                        "promote_admin" -> repository.moderateLiveRoom(roomName, targetUserId, "promote_admin")
                        "remove_admin" -> repository.moderateLiveRoom(roomName, targetUserId, "remove_admin")
                        "remove_seat" -> repository.moderateLiveRoom(roomName, targetUserId, "remove_seat")
                        "kick" -> repository.moderateLiveRoom(roomName, targetUserId, "kick")
                    }
                }
                when (action) {
                    "mute" -> mutedUsers = mutedUsers + targetUserId
                    "unmute" -> mutedUsers = mutedUsers - targetUserId
                    "camera_off" -> cameraOffUsers = cameraOffUsers + targetUserId
                    "camera_on" -> cameraOffUsers = cameraOffUsers - targetUserId
                }
                selectedOccupiedSeat = null
                requests = withContext(Dispatchers.IO) { repository.loadLiveRoomGuestRequests(roomName) }
                error = "تم تنفيذ الأمر بنجاح"
            } catch (e: Exception) {
                error = e.message ?: "تعذر تنفيذ أمر الإدارة"
            } finally {
                busy = false
            }
        }
    }

    Column(
        Modifier.fillMaxSize()
            .padding(start = 10.dp, end = 10.dp, top = 164.dp, bottom = 164.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val currentUserIsApprovedSeat = requests.any {
            it.userId == currentUserId && it.status == "approved" &&
                it.seatNumber != null && it.seatNumber in 2..8
        }
        if (!isHost && currentUserIsApprovedSeat && !cameraEnabled && canRetryGuestActivation) {
            OutlinedButton(
                onClick = onRequestCameraPermission,
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, Color(0xFF69D9EE)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Default.Videocam, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("تفعيل الكاميرا والمايك")
            }
        }
        if (isModerator) {
            val pendingCount = requests.count { it.status == "pending" }
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("غرفة الإدارة", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.clip(RoundedCornerShape(20.dp))
                        .background(Color(0xCC382456))
                        .clickable { showQueue = true }
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Notifications, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("طلبات الصعود " + pendingCount, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        if (pendingCount > 0) {
                            Spacer(Modifier.width(5.dp))
                            Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFFF3157)))
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val cohost = cohostId
            AdminRoomSeatCard(
                room = room,
                seatNumber = 1,
                label = "المضيف الرئيسي",
                occupantId = ownerId,
                occupantName = displayName(ownerId, "صاحب الغرفة"),
                avatarUrl = avatarUrl(ownerId),
                track = trackFor(ownerId),
                isAdminSeat = true,
                isLocked = false,
                isCurrentUser = ownerId == currentUserId,
                showControl = false,
                onClick = {
                    if (!ownerId.isNullOrBlank() && ownerId != currentUserId) {
                        selectedProfileUser = ownerId to displayName(ownerId, "صاحب الغرفة")
                    }
                },
                modifier = Modifier.weight(1f).height(128.dp)
            )
            AdminRoomSeatCard(
                room = room,
                seatNumber = 2,
                label = "الإدارة · مساعد المضيف",
                occupantId = cohost,
                occupantName = displayName(cohost, "مقعد الإدارة"),
                avatarUrl = avatarUrl(cohost),
                track = trackFor(cohost),
                isAdminSeat = true,
                isLocked = lockedSeats.contains(2),
                isCurrentUser = cohost == currentUserId,
                showControl = isModerator && cohost != null && cohost != currentUserId,
                onControlClick = { if (cohost != null) selectedOccupiedSeat = 2 to cohost },
                onClick = {
                    if (cohost != null) {
                        if (isModerator && cohost != currentUserId) selectedOccupiedSeat = 2 to cohost
                        else if (cohost != currentUserId) {
                            selectedProfileUser = cohost to displayName(cohost, "مساعد الإدارة")
                        }
                    } else if (isHost) {
                        selectedEmptySeat = 2
                    } else {
                        android.widget.Toast.makeText(
                            context,
                            "هذا المقعد مخصص للإدارة فقط",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                modifier = Modifier.weight(1f).height(128.dp)
            )
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("مقاعد الضيوف", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            Text("6 مقاعد", color = Color(0xFFB9C6E6), fontSize = 10.sp)
        }

        for (rowIndex in 0..1) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                for (columnIndex in 0..2) {
                    val seatNumber = 3 + rowIndex * 3 + columnIndex
                    val occupantId = occupied[seatNumber]
                    AdminRoomSeatCard(
                        room = room,
                        seatNumber = seatNumber,
                        label = "ضيف",
                        occupantId = occupantId,
                        occupantName = displayName(occupantId, "مقعد فارغ"),
                        avatarUrl = avatarUrl(occupantId),
                        track = trackFor(occupantId),
                        isAdminSeat = false,
                        isLocked = lockedSeats.contains(seatNumber),
                        isCurrentUser = occupantId == currentUserId,
                        showControl = isModerator && occupantId != null && occupantId != currentUserId,
                        onControlClick = { if (occupantId != null) selectedOccupiedSeat = seatNumber to occupantId },
                        onClick = {
                            if (occupantId != null) {
                                if (isModerator && occupantId != currentUserId) {
                                    selectedOccupiedSeat = seatNumber to occupantId
                                } else if (occupantId != currentUserId) {
                                    selectedProfileUser = occupantId to displayName(occupantId, "مشارك")
                                }
                            } else if (isModerator) {
                                selectedEmptySeat = seatNumber
                            } else {
                                selectedEmptySeat = seatNumber
                            }
                        },
                        modifier = Modifier.weight(1f).height(104.dp)
                    )
                }
            }
        }

        error?.let {
            Text(
                it,
                color = Color(0xFFFFD36A),
                fontSize = 10.sp,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xAA21162B))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            )
        }
    }

    if (showQueue) {
        val pendingQueue = requests.filter { it.status == "pending" }
        val nextFreeSeat = (3..8).firstOrNull { !lockedSeats.contains(it) && !occupied.containsKey(it) }
        AlertDialog(
            onDismissRequest = { if (!busy) showQueue = false },
            title = { Text("طلبات الصعود إلى غرفة الإدارة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (pendingQueue.isEmpty()) {
                        Text("ماكو طلبات معلقة حالياً.")
                    } else {
                        Text(if (nextFreeSeat == null) "كل المقاعد ممتلئة. تبقى الطلبات بالانتظار." else "المقعد المتاح التالي: " + nextFreeSeat)
                        pendingQueue.forEach { request ->
                            val profile = profiles[request.userId]
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFF4EFFB)).padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    profile?.displayName?.ifBlank { profile.username } ?: request.userId.take(8),
                                    modifier = Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.Bold
                                )
                                TextButton(enabled = !busy && nextFreeSeat != null, onClick = {
                                    val seat = nextFreeSeat ?: return@TextButton
                                    approveForSeat(request.userId, seat)
                                }) { Text("قبول") }
                                TextButton(enabled = !busy, onClick = {
                                    scope.launch {
                                        try {
                                            withContext(Dispatchers.IO) {
                                                repository.decideLiveRoomVideoSeat(roomName, request.userId, false, 3)
                                            }
                                            requests = withContext(Dispatchers.IO) { repository.loadLiveRoomGuestRequests(roomName) }
                                        } catch (e: Exception) {
                                            error = e.message ?: "تعذر رفض الطلب"
                                        }
                                    }
                                }) { Text("رفض", color = Brand) }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showQueue = false }) { Text("إغلاق") } }
        )
    }

    val emptySeat = selectedEmptySeat
    if (emptySeat != null) {
        if (emptySeat == 2) {
            val candidates = remember(room.remoteParticipants.size, cohostId, currentUserId) {
                room.remoteParticipants.values.mapNotNull { it.identity?.value }
                    .filter { it != currentUserId && it != cohostId && it != ownerId }
            }
            AlertDialog(
                onDismissRequest = { if (!busy) selectedEmptySeat = null },
                title = { Text("مقعد الإدارة الذهبي") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("اختر مشاهداً متصلاً لتعيينه مساعداً للمضيف.")
                        if (lockedSeats.contains(2)) {
                            Text("المقعد مقفول حالياً.", color = Brand)
                        }
                        if (candidates.isEmpty()) Text("لا يوجد مشاهدون متصلون حالياً.")
                        candidates.forEach { userId ->
                            val profile = profiles[userId]
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFF4EFFB))
                                    .clickable(enabled = !busy && !lockedSeats.contains(2)) {
                                        busy = true
                                        scope.launch {
                                            try {
                                                withContext(Dispatchers.IO) {
                                                    repository.assignLiveRoomVideoCoHost(roomName, userId)
                                                }
                                                requests = withContext(Dispatchers.IO) {
                                                    repository.loadLiveRoomGuestRequests(roomName)
                                                }
                                                selectedEmptySeat = null
                                                error = "تم تعيين " + (profile?.displayName ?: "المساعد") + " في الإدارة"
                                            } catch (e: Exception) {
                                                error = e.message ?: "تعذر تعيين مساعد الإدارة"
                                            } finally { busy = false }
                                        }
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(profile?.displayName?.ifBlank { profile.username } ?: userId.take(8),
                                    modifier = Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("تعيين", color = Color(0xFF8A5B00), fontSize = 11.sp)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(enabled = !busy, onClick = {
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    repository.setLiveRoomVideoSeatLock(roomName, 2, !lockedSeats.contains(2))
                                }
                                lockedSeats = withContext(Dispatchers.IO) { repository.loadLockedLiveRoomVideoSeats(roomName) }
                                selectedEmptySeat = null
                            } catch (e: Exception) { error = e.message ?: "تعذر تغيير قفل مقعد الإدارة" }
                        }
                    }) { Text(if (lockedSeats.contains(2)) "فتح المقعد" else "قفل المقعد") }
                },
                dismissButton = {
                    TextButton(onClick = { selectedEmptySeat = null }) { Text("إغلاق") }
                }
            )
        } else if (isModerator) {
            val pending = requests.filter { it.status == "pending" }
            AlertDialog(
                onDismissRequest = { if (!busy) selectedEmptySeat = null },
                title = { Text("طلبات المقعد " + emptySeat) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("اختر أحد طالبي الصعود لتعيينه مباشرة بهذا المقعد.")
                        if (pending.isEmpty()) Text("ماكو طلبات معلقة حالياً.")
                        pending.forEach { request ->
                            val profile = profiles[request.userId]
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFF4EFFB)).padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(profile?.displayName?.ifBlank { profile.username } ?: request.userId.take(8),
                                        fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text("طلب صعود", fontSize = 10.sp, color = Muted)
                                }
                                TextButton(enabled = !busy, onClick = { approveForSeat(request.userId, emptySeat) }) {
                                    Text("قبول")
                                }
                                TextButton(enabled = !busy, onClick = {
                                    scope.launch {
                                        try {
                                            withContext(Dispatchers.IO) {
                                                repository.decideLiveRoomVideoSeat(roomName, request.userId, false, emptySeat)
                                            }
                                            requests = withContext(Dispatchers.IO) { repository.loadLiveRoomGuestRequests(roomName) }
                                        } catch (e: Exception) { error = e.message ?: "تعذر رفض الطلب" }
                                    }
                                }) { Text("رفض", color = Brand) }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(enabled = !busy, onClick = {
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    repository.setLiveRoomVideoSeatLock(roomName, emptySeat, !lockedSeats.contains(emptySeat))
                                }
                                lockedSeats = withContext(Dispatchers.IO) { repository.loadLockedLiveRoomVideoSeats(roomName) }
                                selectedEmptySeat = null
                            } catch (e: Exception) { error = e.message ?: "تعذر تغيير قفل المقعد" }
                        }
                    }) { Text(if (lockedSeats.contains(emptySeat)) "فتح المقعد" else "قفل المقعد") }
                },
                dismissButton = { TextButton(onClick = { selectedEmptySeat = null }) { Text("إغلاق") } }
            )
        } else {
            AlertDialog(
                onDismissRequest = { selectedEmptySeat = null },
                title = { Text(if (lockedSeats.contains(emptySeat)) "المقعد مقفول" else "طلب الصعود") },
                text = {
                    Text(
                        if (lockedSeats.contains(emptySeat)) "هذا المقعد مقفول من الإدارة."
                        else "هل تريد طلب الصعود على المقعد " + emptySeat + "؟"
                    )
                },
                confirmButton = {
                    TextButton(enabled = !busy && !lockedSeats.contains(emptySeat), onClick = { requestSeat(emptySeat) }) {
                        Text("إرسال الطلب")
                    }
                },
                dismissButton = { TextButton(onClick = { selectedEmptySeat = null }) { Text("إلغاء") } }
            )
        }
    }

    val profileChoice = selectedProfileUser
    if (profileChoice != null) {
        val (profileId, profileName) = profileChoice
        AlertDialog(
            onDismissRequest = { selectedProfileUser = null },
            title = { Text(profileName) },
            text = { Text("شنو تحب تسوي؟") },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = {
                        selectedProfileUser = null
                        onOpenProfile(profileId)
                    }) { Text("عرض الملف الشخصي") }
                    TextButton(onClick = {
                        selectedProfileUser = null
                        onSendGiftUser(profileId, profileName)
                    }) { Text("إرسال هدية 🎁", color = Color(0xFFB079D4)) }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedProfileUser = null }) { Text("إغلاق") }
            }
        )
    }

    val selected = selectedOccupiedSeat
    if (selected != null) {
        val (seatNumber, targetId) = selected
        val isAdminSeat = seatNumber == 2
        AlertDialog(
            onDismissRequest = { if (!busy) selectedOccupiedSeat = null },
            title = { Text(if (isAdminSeat) "إدارة مساعد المضيف" else "التحكم بالضيف") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(displayName(targetId, "المشارك") + " · المقعد " + seatNumber)
                    Text("اختر الإجراء المطلوب للمشارك.")
                }
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(enabled = !busy, onClick = {
                        performSeatAction(targetId, if (mutedUsers.contains(targetId)) "unmute" else "mute")
                    }) { Text(if (mutedUsers.contains(targetId)) "فتح المايك" else "كتم المايك") }
                    TextButton(enabled = !busy, onClick = {
                        performSeatAction(targetId, if (cameraOffUsers.contains(targetId)) "camera_on" else "camera_off")
                    }) { Text(if (cameraOffUsers.contains(targetId)) "تشغيل الكاميرا" else "إغلاق الكاميرا") }
                    if (!isAdminSeat && isHost && cohostId == null) {
                        TextButton(enabled = !busy, onClick = { performSeatAction(targetId, "promote_admin") }) {
                            Text("ترقية إلى الإدارة")
                        }
                    }
                    TextButton(enabled = !busy, onClick = {
                        performSeatAction(targetId, if (isAdminSeat) "remove_admin" else "remove_seat")
                    }) { Text(if (isAdminSeat) "إزالة من الإدارة" else "إنزال من المقعد") }
                    TextButton(enabled = !busy, onClick = { performSeatAction(targetId, "kick") }) {
                        Text("حظر من الغرفة", color = Brand)
                    }
                }
            },
            dismissButton = { TextButton(onClick = { selectedOccupiedSeat = null }) { Text("إغلاق") } }
        )
    }
}

// Preview room UI: administration controls are attached to each occupied seat.
private fun isCountableLiveParticipantIdentity(identity: String): Boolean {
    val normalized = identity.trim().lowercase()
    if (normalized.isBlank()) return false
    val servicePrefixes = listOf(
        "bot:", "bot_", "bot-", "assistant:", "assistant_", "assistant-",
        "qa-", "test-", "demo-", "display-"
    )
    return servicePrefixes.none(normalized::startsWith)
}

@Composable
private fun AdminRoomSeatCard(
    room: Room,
    seatNumber: Int,
    label: String,
    occupantId: String?,
    occupantName: String,
    avatarUrl: String?,
    track: VideoTrack?,
    isAdminSeat: Boolean,
    isLocked: Boolean,
    isCurrentUser: Boolean,
    showControl: Boolean = false,
    onControlClick: () -> Unit = {},
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (isAdminSeat) Color(0xFFFFD36A) else Color(0xFF69D9EE)
    Box(
        modifier.clip(RoundedCornerShape(if (isAdminSeat) 20.dp else 14.dp))
            .background(Color(0xFF171128))
            .border(if (isAdminSeat) 2.dp else 1.5.dp, accent.copy(alpha = 0.9f),
                RoundedCornerShape(if (isAdminSeat) 20.dp else 14.dp))
            .clickable(onClick = onClick)
    ) {
        if (track != null) {
            LiveKitRemoteVideo(
                room,
                track,
                Modifier.fillMaxSize(),
                mirror = isCurrentUser && (track as? LocalVideoTrack)?.options?.position == CameraPosition.FRONT
            )
        } else if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = occupantName,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color(0xFF33234C), Color(0xFF12101D)))
            ), contentAlignment = Alignment.Center) {
                Icon(if (isAdminSeat) Icons.Default.EmojiEvents else Icons.Default.PersonAdd,
                    null, tint = accent, modifier = Modifier.size(if (isAdminSeat) 35.dp else 25.dp))
            }
        }
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC080610)))
        ))
        if (isAdminSeat) {
            Row(
                Modifier.align(Alignment.TopCenter).padding(top = 4.dp)
                    .clip(RoundedCornerShape(30.dp)).background(Color(0xCC553A12))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.EmojiEvents, null, tint = accent, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(3.dp))
                Text(label, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Black,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        if (occupantId == null) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (isLocked) Icons.Default.Lock else Icons.Default.Add,
                    null, tint = accent, modifier = Modifier.size(25.dp))
                Text(if (isLocked) "مقفل" else "فارغ", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            Text(
                occupantName,
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                color = Color.White,
                fontSize = if (isAdminSeat) 11.sp else 9.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                textAlign = TextAlign.Center,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
            if (isCurrentUser) {
                Text("أنت", Modifier.align(Alignment.BottomEnd).padding(4.dp)
                    .clip(RoundedCornerShape(5.dp)).background(Color(0xCC168BFA)).padding(horizontal = 4.dp, vertical = 2.dp),
                    color = Color.White, fontSize = 7.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (showControl && occupantId != null) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(5.dp)
                    .size(27.dp).clip(CircleShape)
                    .background(Color(0xCC171128))
                    .border(1.dp, Color.White.copy(alpha = .65f), CircleShape)
                    .clickable(onClick = onControlClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.MoreVert, "خيارات المشارك",
                    tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
        if (isLocked && occupantId == null) {
            Icon(Icons.Default.Lock, null, tint = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).size(13.dp))
        }
    }
}

@Composable
private fun LiveKitRemoteVideo(room: Room, track: VideoTrack?, modifier: Modifier = Modifier, mirror: Boolean = false) {
    if (track != null) {
        // Pass the connected Room explicitly; un-mirror the local front-camera preview.
        VideoTrackView(videoTrack = track, modifier = if (mirror) modifier.graphicsLayer { scaleX = -1f } else modifier, passedRoom = room)
    } else {
        Box(modifier, contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Person, null, tint = Color.White.copy(alpha = .8f), modifier = Modifier.size(72.dp))
            Text("بانتظار فيديو المضيف...", color = Color.White,
                modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp))
        }
    }
}

@Composable
private fun VerifiedBadge(size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier = modifier.size(size)) {
        val d = this.size.minDimension
        val center = Offset(d / 2f, d / 2f)
        val radius = d * 0.48f
        val innerRadius = d * 0.415f
        val rosette = androidx.compose.ui.graphics.Path()
        // TikTok-like scalloped verification seal: 12 rounded-looking zigzag lobes.
        for (i in 0 until 24) {
            val angle = -Math.PI / 2.0 + i * Math.PI / 12.0
            val r = if (i % 2 == 0) radius else innerRadius
            val x = center.x + kotlin.math.cos(angle).toFloat() * r
            val y = center.y + kotlin.math.sin(angle).toFloat() * r
            if (i == 0) rosette.moveTo(x, y) else rosette.lineTo(x, y)
        }
        rosette.close()
        drawPath(rosette, Color(0xFF168BFA))
        drawLine(color = Color.White, start = Offset(d * 0.25f, d * 0.52f), end = Offset(d * 0.43f, d * 0.68f), strokeWidth = d * 0.115f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(color = Color.White, start = Offset(d * 0.43f, d * 0.68f), end = Offset(d * 0.76f, d * 0.32f), strokeWidth = d * 0.115f, cap = androidx.compose.ui.graphics.StrokeCap.Round)
    }
}

@Composable
private fun ManagerAvatarWithFrame(
    avatarUrl: String?,
    size: androidx.compose.ui.unit.Dp,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { viewContext -> Vip8FireAuraView(viewContext) },
            modifier = Modifier.fillMaxSize()
        )
        val photoSize = size * 0.52f
        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(photoSize).clip(CircleShape).background(Color(0xFF211B24))
            )
        } else {
            Box(Modifier.size(photoSize).clip(CircleShape).background(Color(0xFF211B24)),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(photoSize * 0.55f))
            }
        }
        AndroidView(
            factory = { viewContext -> Vip8DragonFrameView(viewContext) },
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun PublicCommentProfileScreen(
    repository: SupabaseRepository,
    userId: String,
    onBack: () -> Unit,
    onMessage: ((String) -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val inheritedMessageAction = LocalOpenDirectMessage.current
    val messageAction = onMessage ?: inheritedMessageAction
    var profile by remember(userId) { mutableStateOf<SupabaseRepository.DiscoverProfile?>(null) }
    var stats by remember(userId) { mutableStateOf<TikProfileStats?>(null) }
    var following by remember(userId) { mutableStateOf(false) }
    var loading by remember(userId) { mutableStateOf(true) }
    var followBusy by remember(userId) { mutableStateOf(false) }
    var error by remember(userId) { mutableStateOf<String?>(null) }
    var selectedProfilePost by remember(userId) { mutableStateOf<TikVideo?>(null) }
    LaunchedEffect(userId) {
        try {
            // Load the public identity first. Optional counters/follow state must not blank
            // the entire profile if their table policies reject a request.
            profile = withContext(Dispatchers.IO) { repository.loadPublicProfile(userId) }
            stats = withContext(Dispatchers.IO) {
                runCatching { repository.loadPublicProfileStats(userId) }.getOrNull()
            }
            following = withContext(Dispatchers.IO) {
                runCatching { repository.isFollowing(userId) }.getOrDefault(false)
            }
        } catch (e: Exception) { error = e.message ?: "تعذر تحميل الحساب" }
        finally { loading = false }
    }
    Box(Modifier.fillMaxSize().background(Color.White)) {
        if (userId == DESIGNATED_OWNER_PROFILE_ID) {
            val backdropUrl = remember(userId) { repository.managerProfileVideoUrl(userId) }
            ManagerProfileVideoPlayer(backdropUrl, Modifier.matchParentSize().graphicsLayer(alpha = 0.44f))
            Box(Modifier.matchParentSize().background(Color.White.copy(alpha = 0.70f)))
        }
        Column(Modifier.fillMaxSize().background(Color.Transparent).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "رجوع", tint = Ink) }
            Text("الملف الشخصي", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(48.dp))
        }
        if (loading) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Brand)
        } else if (error != null) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(error!!, color = Muted)
        } else {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                val publicOwnerStyle = profile?.publicId != 10_000_000L
                Box(Modifier.fillMaxWidth().height(212.dp), contentAlignment = Alignment.TopCenter) {
                    // Keep the profile avatar floating on a clean white background.
                    // The old purple banner is intentionally removed from public profiles.
                    Box(
                        Modifier.fillMaxWidth().padding(top = 58.dp).height(126.dp)
                            .background(Color.White)
                    )
                    val avatar = profile?.avatarUrl
                    if (userId == DESIGNATED_OWNER_PROFILE_ID) {
                        Box(Modifier.offset(y = 38.dp)) {
                            ManagerAvatarWithFrame(
                                avatarUrl = avatar,
                                size = 174.dp,
                                contentDescription = profile?.displayName
                            )
                        }
                    } else if (publicOwnerStyle) {
                        Box(Modifier.offset(y = 38.dp)) {
                            AnimatedWingedProfileAvatar(
                                avatarUrl = avatar,
                                frameWidth = 174.dp,
                                contentDescription = profile?.displayName,
                                onClick = null
                            )
                        }
                    } else if (!avatar.isNullOrBlank()) {
                        AsyncImage(
                            model = avatar,
                            contentDescription = profile?.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.offset(y = 53.dp).size(132.dp)
                                .clip(CircleShape).background(Color.White)
                                .border(5.dp, Color.White, CircleShape)
                        )
                    } else {
                        Box(
                            Modifier.offset(y = 53.dp).size(132.dp).clip(CircleShape)
                                .background(Brand).border(5.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(66.dp)) }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text(profile?.displayName.orEmpty(), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    if (profile?.isVerified == true || userId == DESIGNATED_OWNER_PROFILE_ID) {
                        VerifiedBadge(size = 19.dp, modifier = Modifier.padding(start = 4.dp))
                    }
                }
                Text("@${profile?.username.orEmpty()}", color = Muted, fontSize = 14.sp,
                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                if (userId == DESIGNATED_OWNER_PROFILE_ID) {
                    Text("وكيل شحن معتمد", color = Color(0xFF8A5AE8), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp), textAlign = TextAlign.Center)
                }
                Text("ID: ${profile?.publicId?.takeIf { it > 0L } ?: "—"}", color = Color(0xFF9A9AA3), fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp), textAlign = TextAlign.Center)
                Text(
                    profile?.bio?.takeIf { it.isNotBlank() } ?: "ما أضاف نبذة عن نفسه بعد",
                    color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp)
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("الداعم" to (profile?.accountLevel ?: 1), "المضيف" to (profile?.creatorLevel ?: 1)).forEach { item ->
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF1F2F6)).padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(item.first, color = Muted, fontSize = 12.sp)
                            Text("LV. ${item.second.coerceIn(1, 40)}", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${stats?.posts?.size ?: 0}", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                        Text("منشور", color = Muted, fontSize = 12.sp)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${stats?.followers ?: 0}", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                        Text("متابعون", color = Muted, fontSize = 12.sp)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${stats?.following ?: 0}", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                        Text("يتابع", color = Muted, fontSize = 12.sp)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${stats?.likes ?: 0}", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                        Text("إعجابات", color = Muted, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = {
                            if (!followBusy) {
                                followBusy = true
                                scope.launch {
                                    try {
                                        following = withContext(Dispatchers.IO) { repository.toggleFollow(userId) }
                                        stats = withContext(Dispatchers.IO) {
                                            runCatching { repository.loadPublicProfileStats(userId) }.getOrNull()
                                        }
                                    } catch (e: Exception) { error = e.message ?: "تعذر تحديث المتابعة" }
                                    finally { followBusy = false }
                                }
                            }
                        },
                        enabled = !followBusy && repository.currentUserId() != userId,
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = if (following) Color(0xFFECEEF4) else Color(0xFF16C8C3),
                            contentColor = if (following) Ink else Color.White),
                        shape = RoundedCornerShape(25.dp)
                    ) {
                        Text(if (followBusy) "..." else if (following) "متابَع ✓" else "＋ متابعة",
                            fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { messageAction?.invoke(userId) },
                        enabled = messageAction != null && repository.currentUserId() != userId,
                        modifier = Modifier.weight(1f).height(48.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        shape = RoundedCornerShape(25.dp)
                    ) {
                        Icon(Icons.Default.Chat, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("مراسلة", maxLines = 1)
                    }
                    OutlinedButton(onClick = onBack,
                        modifier = Modifier.weight(1f).height(48.dp), contentPadding = PaddingValues(horizontal = 5.dp),
                        shape = RoundedCornerShape(25.dp)) {
                        Text("إغلاق الملف", maxLines = 1, color = Color(0xFFE84D83))
                    }
                }
                Spacer(Modifier.height(18.dp))
                HorizontalDivider(color = Color(0xFFEAEAEA))
                Text("المنشورات", color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                    modifier = Modifier.fillMaxWidth().padding(15.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 900.dp),
                    userScrollEnabled = false,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(stats?.posts.orEmpty().size) { index ->
                        val post = stats?.posts.orEmpty()[index]
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(0.78f)
                                .background(Color(0xFFF0F0F2))
                                .clickable { selectedProfilePost = post }
                        ) {
                            if (post.mediaType == "image" && post.videoUrl.isNotBlank()) {
                                AsyncImage(
                                    model = post.videoUrl,
                                    contentDescription = post.caption,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(Modifier.fillMaxSize().background(Color(0xFF171923)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.PlayCircleFilled, null, tint = Color.White, modifier = Modifier.size(38.dp))
                                }
                            }
                            if (post.mediaType != "image") {
                                Icon(Icons.Default.PlayArrow, "فيديو", tint = Color.White,
                                    modifier = Modifier.align(Alignment.BottomEnd).padding(7.dp))
                            }
                        }
                    }
                }
                if (stats?.posts.isNullOrEmpty()) Text("ماكو منشورات بعد", color = Muted,
                    modifier = Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center)
                Spacer(Modifier.height(18.dp))
            }
        }
    }
    selectedProfilePost?.let { post ->
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { selectedProfilePost = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                VideoFeedPage(
                    video = post,
                    repository = repository,
                    active = true,
                    replaySignal = 0,
                    signedIn = repository.hasSession(),
                    onLogin = {},
                    onVideoDeleted = { selectedProfilePost = null }
                )
                IconButton(
                    onClick = { selectedProfilePost = null },
                    modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(10.dp)
                        .background(Color.Black.copy(alpha = .45f), CircleShape)
                ) {
                    Icon(Icons.Default.Close, "إغلاق المنشور", tint = Color.White)
                }
            }
        }
    }
    }
}

@Composable
private fun AuthScreen(
    onContinueGuest: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onAuth: (String, String, Boolean) -> Unit,
    loading: Boolean,
    error: String?
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var createAccount by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(Color.White).padding(26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.PlayCircleFilled, null, tint = Brand, modifier = Modifier.size(72.dp))
        Spacer(Modifier.height(12.dp))
        Text("الرافدين تيك", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Brand)
        Text(if (createAccount) "أنشئ حسابك وابدأ المشاركة" else "سجّل الدخول لمتابعة الفيديوهات",
            color = Muted, fontSize = 14.sp)
        Spacer(Modifier.height(28.dp))
        OutlinedButton(
            onClick = onGoogleSignIn,
            enabled = !loading,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("G", color = Color(0xFF4285F4), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.width(10.dp))
            Text("المتابعة باستخدام Google", color = Ink, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(18.dp))
        Text("أو باستخدام البريد الإلكتروني", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("البريد الإلكتروني") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("كلمة المرور") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        if (error != null) {
            Spacer(Modifier.height(10.dp))
            Text(error, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = { onAuth(email.trim(), password, createAccount) },
            enabled = !loading && email.contains("@") && password.length >= 6,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Brand)
        ) {
            if (loading) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            else Text(if (createAccount) "إنشاء حساب" else "تسجيل الدخول", fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = { createAccount = !createAccount }) {
            Text(if (createAccount) "عندك حساب؟ سجّل الدخول" else "ما عندك حساب؟ أنشئ حساب جديد", color = Brand)
        }
        TextButton(onClick = onContinueGuest) { Text("متابعة بدون حساب", color = Muted) }
    }
}

@Composable
private fun GuestGate(onLogin: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Canvas).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.PersonOutline, null, tint = Brand, modifier = Modifier.size(64.dp))
        Text("أنشئ حساب حتى تستخدم هذه الميزة", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Button(onClick = onLogin, colors = ButtonDefaults.buttonColors(containerColor = Brand)) { Text("تسجيل الدخول أو إنشاء حساب") }
    }
}

@Composable
private fun FeedScreen(
    videos: List<TikVideo>, loading: Boolean, error: String?, onRefresh: () -> Unit, replaySignal: Int,
    repository: SupabaseRepository, signedIn: Boolean, onLogin: () -> Unit,
    onLoadMore: () -> Unit, loadingMore: Boolean, hasMore: Boolean
) {
    when {
        loading && videos.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Brand)
        }
        error != null && videos.isEmpty() -> Column(Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(error, color = Muted, textAlign = TextAlign.Center)
            TextButton(onClick = onRefresh) { Text("إعادة المحاولة", color = Brand) }
        }
        videos.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("ماكو فيديوهات منشورة حالياً", color = Muted)
        }
        else -> {
            val pagerState = rememberPagerState(pageCount = { videos.size })
            LaunchedEffect(pagerState.currentPage, videos.size, loadingMore, hasMore) {
                if (hasMore && !loadingMore && pagerState.currentPage >= videos.size - 1) {
                    onLoadMore()
                }
            }
            var pullDistance by remember(pagerState) { mutableFloatStateOf(0f) }
            var refreshTriggered by remember(pagerState) { mutableStateOf(false) }
            val refreshThresholdPx = with(LocalDensity.current) { 92.dp.toPx() }
            val pullRefreshConnection = remember(pagerState, loading, onRefresh, refreshThresholdPx) {
                object : NestedScrollConnection {
                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource
                    ): Offset {
                        if (pagerState.currentPage != 0) {
                            pullDistance = 0f
                            refreshTriggered = false
                        } else if (available.y > 0f) {
                            pullDistance += available.y
                            if (pullDistance >= refreshThresholdPx && !refreshTriggered && !loading) {
                                refreshTriggered = true
                                onRefresh()
                            }
                        } else if (available.y < 0f) {
                            pullDistance = 0f
                            refreshTriggered = false
                        }
                        return Offset.Zero
                    }

                    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                        pullDistance = 0f
                        refreshTriggered = false
                        return Velocity.Zero
                    }
                }
            }
            Box(Modifier.fillMaxSize()) {
                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize().nestedScroll(pullRefreshConnection),
                    key = { index -> videos[index].id }
                ) { page ->
                    VideoFeedPage(video = videos[page], repository = repository, active = pagerState.currentPage == page, replaySignal = replaySignal, signedIn = signedIn, onLogin = onLogin, onVideoDeleted = onRefresh)
                }
                if (loading && videos.isNotEmpty()) {
                    CircularProgressIndicator(
                        color = Brand,
                        modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 54.dp).size(25.dp),
                        strokeWidth = 2.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoFeedPage(video: TikVideo, repository: SupabaseRepository, active: Boolean, replaySignal: Int, signedIn: Boolean, onLogin: () -> Unit, onVideoDeleted: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var liked by remember(video.id) { mutableStateOf(false) }
    var showLikeBurst by remember(video.id) { mutableStateOf(false) }
    var saved by remember(video.id) { mutableStateOf(false) }
    var following by remember(video.userId) { mutableStateOf(false) }
    var commentsOpen by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var followBusy by remember { mutableStateOf(false) }
    var muted by remember(video.id) { mutableStateOf(false) }
    var likeCount by remember(video.id) { mutableIntStateOf(0) }
    var commentCount by remember(video.id) { mutableIntStateOf(0) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var viewCount by remember(video.id) { mutableIntStateOf(video.viewCount) }
    var menuBusy by remember { mutableStateOf(false) }
    var selectedCreatorProfileId by remember(video.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(video.id, signedIn, active) {
        withContext(Dispatchers.IO) {
            likeCount = runCatching { repository.videoLikeCount(video.id) }.getOrDefault(0)
            commentCount = runCatching { repository.videoCommentCount(video.id) }.getOrDefault(0)
            if (active) {
                viewCount = runCatching { repository.recordVideoView(video.id) }.getOrDefault(viewCount)
            }
            if (signedIn) {
                liked = runCatching { repository.isLiked(video.id) }.getOrDefault(false)
                saved = runCatching { repository.isSaved(video.id) }.getOrDefault(false)
                following = runCatching { repository.isFollowing(video.userId) }.getOrDefault(false)
            }
        }
    }

    fun likeOnDoubleTap() {
        if (!signedIn) {
            onLogin()
            return
        }
        showLikeBurst = true
        scope.launch {
            delay(650)
            showLikeBurst = false
        }
        if (liked || busy) return
        scope.launch {
            busy = true
            try {
                val alreadyLiked = withContext(Dispatchers.IO) { repository.isLiked(video.id) }
                if (!alreadyLiked) {
                    withContext(Dispatchers.IO) { repository.toggleLike(video.id) }
                }
                liked = true
                likeCount = withContext(Dispatchers.IO) { repository.videoLikeCount(video.id) }
            } catch (e: Exception) {
                actionError = e.message ?: "تعذر تسجيل الإعجاب"
            } finally {
                busy = false
            }
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Box(
            Modifier.fillMaxSize().pointerInput(video.id, signedIn, liked, busy) {
                detectTapGestures(onDoubleTap = { likeOnDoubleTap() })
            }
        ) {
            if (video.mediaType == "image") {
                AsyncImage(model = video.videoUrl, contentDescription = video.caption,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else NativeVideoPlayer(video.videoUrl, active, replaySignal, muted)
        }
        if (showLikeBurst) {
            Icon(
                Icons.Default.Favorite,
                contentDescription = "إعجاب",
                tint = Brand,
                modifier = Modifier.align(Alignment.Center).size(92.dp)
            )
        }
        Column(
            Modifier.align(Alignment.CenterEnd).padding(end = 9.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF292929)).clickable {
                    if (video.userId.isNotBlank()) selectedCreatorProfileId = video.userId
                }, contentAlignment = Alignment.Center) {
                    if (!video.creatorAvatar.isNullOrBlank()) AsyncImage(
                        model = video.creatorAvatar, contentDescription = "صورة صاحب الحساب",
                        contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                    ) else Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(29.dp))
                }
                if (video.userId != repository.currentUserId()) {
                    Box(Modifier.align(Alignment.BottomCenter).size(19.dp).clip(CircleShape)
                        .background(if (following) Color(0xFF21C7B7) else Brand)
                        .clickable(enabled = !followBusy) {
                            if (!signedIn) onLogin() else scope.launch {
                                followBusy = true
                                try { following = withContext(Dispatchers.IO) { repository.toggleFollow(video.userId) } }
                                catch (e: Exception) { actionError = e.message ?: "تعذرت المتابعة" }
                                finally { followBusy = false }
                            }
                        }, contentAlignment = Alignment.Center) {
                        Icon(if (following) Icons.Default.Check else Icons.Default.Add, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(enabled = !busy, onClick = {
                    if (!signedIn) onLogin() else scope.launch {
                        busy = true
                        try {
                            liked = withContext(Dispatchers.IO) { repository.toggleLike(video.id) }
                            likeCount = withContext(Dispatchers.IO) { repository.videoLikeCount(video.id) }
                        } catch (e: Exception) { actionError = e.message ?: "تعذر تسجيل الإعجاب" }
                        finally { busy = false }
                    }
                }) {
                    Icon(if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        "إعجاب", tint = if (liked) Brand else Color.White, modifier = Modifier.size(33.dp))
                }
                Text(if (likeCount >= 1000) String.format("%.1fK", likeCount / 1000f) else likeCount.toString(),
                    color = Color.White, fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = { commentsOpen = true }) {
                    Icon(Icons.Default.ChatBubbleOutline, "التعليقات", tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Text(if (commentCount >= 1000) String.format("%.1fK", commentCount / 1000f) else commentCount.toString(),
                    color = Color.White, fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = {
                    runCatching {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "شاهد هذا الفيديو على الرافدين تيك: ${video.videoUrl}")
                        }
                        context.startActivity(Intent.createChooser(send, "مشاركة الفيديو"))
                    }.onFailure { actionError = "تعذرت مشاركة الفيديو" }
                }) {
                    Icon(Icons.Default.Share, "مشاركة", tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Text("مشاركة", color = Color.White, fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = { muted = !muted }) {
                    Icon(if (muted) Icons.Default.VolumeOff else Icons.Default.MusicNote,
                        "الصوت والموسيقى", tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Text(if (muted) "صامت" else "الصوت", color = Color.White, fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    IconButton(onClick = { showMoreMenu = true }) {
                        Icon(Icons.Default.MoreHoriz, "خيارات الفيديو", tint = Color.White, modifier = Modifier.size(31.dp))
                    }
                    DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                        DropdownMenuItem(text = { Text("نسخ رابط الفيديو") }, leadingIcon = { Icon(Icons.Default.Link, null) }, onClick = {
                            showMoreMenu = false
                            val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("رابط الفيديو", video.videoUrl))
                            actionError = "تم نسخ رابط الفيديو"
                        })
                        if (video.userId == repository.currentUserId()) {
                            DropdownMenuItem(text = { Text("إعدادات الخصوصية") }, leadingIcon = { Icon(Icons.Default.Lock, null) }, onClick = {
                                showMoreMenu = false
                                showPrivacyDialog = true
                            })
                            DropdownMenuItem(text = { Text("مسح الفيديو", color = Brand) }, leadingIcon = { Icon(Icons.Default.Delete, null, tint = Brand) }, onClick = {
                                showMoreMenu = false
                                showDeleteConfirm = true
                            })
                        }
                    }
                }
            }
        }
        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { if (!menuBusy) showDeleteConfirm = false },
                title = { Text("مسح الفيديو؟") },
                text = { Text("راح ينحذف الفيديو نهائياً وما يگدر أحد يشوفه.") },
                confirmButton = {
                    TextButton(enabled = !menuBusy, onClick = {
                        scope.launch {
                            menuBusy = true
                            try {
                                withContext(Dispatchers.IO) { repository.deleteVideo(video.id) }
                                showDeleteConfirm = false
                                onVideoDeleted()
                            } catch (e: Exception) { actionError = e.message ?: "تعذر حذف الفيديو" }
                            finally { menuBusy = false }
                        }
                    }) { Text(if (menuBusy) "جارٍ الحذف..." else "مسح", color = Brand) }
                },
                dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("إلغاء") } }
            )
        }
        if (showPrivacyDialog) {
            AlertDialog(
                onDismissRequest = { showPrivacyDialog = false },
                title = { Text("إعدادات الخصوصية") },
                text = {
                    Column {
                        Text("منو يگدر يشوف هذا الفيديو؟")
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = video.visibility == "public", onClick = {
                                scope.launch {
                                    try { withContext(Dispatchers.IO) { repository.updateVideoPrivacy(video.id, "public") }; showPrivacyDialog = false; onVideoDeleted() }
                                    catch (e: Exception) { actionError = e.message ?: "تعذر تحديث الخصوصية" }
                                }
                            })
                            Text("عام — كل الناس")
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = video.visibility == "private", onClick = {
                                scope.launch {
                                    try { withContext(Dispatchers.IO) { repository.updateVideoPrivacy(video.id, "private") }; showPrivacyDialog = false; onVideoDeleted() }
                                    catch (e: Exception) { actionError = e.message ?: "تعذر تحديث الخصوصية" }
                                }
                            })
                            Text("خاص — أنا فقط")
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("إغلاق") } }
            )
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 14.dp, end = 78.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.clickable {
                    if (video.userId.isNotBlank()) selectedCreatorProfileId = video.userId
                }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(video.creatorName.ifBlank { "مستخدم" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        if (video.creatorIsVerified || video.userId == DESIGNATED_OWNER_PROFILE_ID) VerifiedBadge(size = 15.dp)
                    }
                    if (video.creatorUsername.isNotBlank()) {
                        Text("@${video.creatorUsername}", color = Color.White.copy(alpha = .78f), fontSize = 11.sp)
                    }
                }
                if (video.userId != repository.currentUserId()) {
                    Text(if (following) " ✓" else "  متابعة +", color = Color.White, fontSize = 12.sp,
                        modifier = Modifier.padding(start = 9.dp).clip(RoundedCornerShape(14.dp))
                            .background(Color(0x55333333)).clickable(enabled = !followBusy) {
                                if (!signedIn) onLogin() else scope.launch {
                                    followBusy = true
                                    try { following = withContext(Dispatchers.IO) { repository.toggleFollow(video.userId) } }
                                    catch (e: Exception) { actionError = e.message ?: "تعذرت المتابعة" }
                                    finally { followBusy = false }
                                }
                            }.padding(horizontal = 9.dp, vertical = 4.dp))
                }
            }
            if (video.caption.isNotBlank()) Text(video.caption, color = Color.White, fontSize = 14.sp, maxLines = 3)
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Icon(Icons.Default.PlayArrow, null, tint = Color.White.copy(alpha = .9f), modifier = Modifier.size(15.dp))
                Text(if (viewCount >= 1000) String.format("%.1fK", viewCount / 1000f) + " مشاهدة" else "$viewCount مشاهدة",
                    color = Color.White.copy(alpha = .9f), fontSize = 12.sp)
            }
            Text("♪ الصوت الأصلي · ${video.creatorName.ifBlank { "الرافدين تيك" }}",
                color = Color.White.copy(alpha = .88f), fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
            actionError?.let { Text(it, color = Color.White, fontSize = 11.sp) }
        }
    }
    if (commentsOpen) CommentDialog(video.id, repository, signedIn, onLogin, onDismiss = {
        commentsOpen = false
        scope.launch { commentCount = withContext(Dispatchers.IO) { repository.videoCommentCount(video.id) } }
    })
    selectedCreatorProfileId?.let { creatorId ->
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { selectedCreatorProfileId = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            PublicCommentProfileScreen(
                repository = repository,
                userId = creatorId,
                onBack = { selectedCreatorProfileId = null }
            )
        }
    }
}

@Composable
private fun NativeVideoPlayer(url: String, active: Boolean, replaySignal: Int, muted: Boolean) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var cameraPreviewProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    DisposableEffect(lifecycleOwner) {
        onDispose {
            // Release CameraX before the LiveKit camera capturer starts.
            cameraPreviewProvider?.unbindAll()
            cameraPreviewProvider = null
        }
    }
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            repeatMode = ExoPlayer.REPEAT_MODE_ONE
            prepare()
        }
    }
    var previousReplaySignal by remember(url) { mutableIntStateOf(replaySignal) }
    LaunchedEffect(active, replaySignal, player) {
        player.volume = if (muted) 0f else 1f
        if (active && replaySignal != previousReplaySignal) player.seekTo(0)
        previousReplaySignal = replaySignal
        player.playWhenReady = active
        if (!active) player.pause()
    }
    DisposableEffect(player, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) player.pause()
            if (event == Lifecycle.Event.ON_RESUME && active) player.play()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.release()
        }
    }
    AndroidView(
        factory = { viewContext -> PlayerView(viewContext).apply {
            this.player = player
            useController = false
            resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
        } },
        update = { it.player = player },
        modifier = Modifier.fillMaxSize()
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommentDialog(videoId: String, repository: SupabaseRepository, signedIn: Boolean, onLogin: () -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var comments by remember { mutableStateOf<List<TikComment>>(emptyList()) }
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var sending by remember { mutableStateOf(false) }
    var selectedCommentProfile by remember { mutableStateOf<String?>(null) }

    fun reload() {
        scope.launch {
            loading = true
            try {
                comments = withContext(Dispatchers.IO) { repository.loadComments(videoId) }
                error = null
            } catch (e: Exception) {
                error = e.message ?: "تعذر تحميل التعليقات"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(videoId) { reload() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        contentColor = Ink,
        dragHandle = {
            Box(
                Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.width(38.dp).height(4.dp).background(Color.LightGray, RoundedCornerShape(4.dp)))
            }
        }
    ) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(0.82f)
                .imePadding()
                .navigationBarsPadding()
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("التعليقات  ·  ${comments.size}", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "إغلاق")
                }
            }
            HorizontalDivider(color = Color(0xFFEDEDED))
            when {
                loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Brand)
                }
                comments.isEmpty() -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.ChatBubbleOutline, null, tint = Muted, modifier = Modifier.size(42.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("ماكو تعليقات لحد الآن", color = Muted)
                        Text("كن أول واحد يعلّق", color = Muted, fontSize = 12.sp)
                    }
                }
                else -> LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(comments) { item ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (item.userId == DESIGNATED_OWNER_PROFILE_ID) {
                                ManagerAvatarWithFrame(
                                    avatarUrl = item.avatarUrl,
                                    size = 48.dp,
                                    contentDescription = item.displayName,
                                    modifier = Modifier.clickable { selectedCommentProfile = item.userId }
                                )
                            } else if (!item.avatarUrl.isNullOrBlank()) {
                                AsyncImage(model = item.avatarUrl, contentDescription = null, contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(40.dp).clip(CircleShape).background(Color(0xFFE9E9ED))
                                        .clickable { if (item.userId.isNotBlank()) selectedCommentProfile = item.userId })
                            } else {
                                Icon(Icons.Default.AccountCircle, null, tint = Muted,
                                    modifier = Modifier.size(40.dp).clip(CircleShape)
                                        .clickable { if (item.userId.isNotBlank()) selectedCommentProfile = item.userId })
                            }
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(item.displayName, fontSize = 13.sp, color = Muted, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { if (item.userId.isNotBlank()) selectedCommentProfile = item.userId })
                                    if (item.isVerified || item.userId == DESIGNATED_OWNER_PROFILE_ID) VerifiedBadge(size = 13.dp)
                                }
                                if (item.username.isNotBlank()) Text("@${item.username}", fontSize = 11.sp, color = Muted, modifier = Modifier.clickable { if (item.userId.isNotBlank()) selectedCommentProfile = item.userId })
                                Text(item.body, fontSize = 14.sp, color = Ink)
                            }
                        }
                    }
                }
            }
            if (error != null) {
                Text(error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 18.dp))
            }
            HorizontalDivider(color = Color(0xFFEDEDED))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text("أضف تعليقاً...") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                    maxLines = 3
                )
                IconButton(
                    enabled = text.isNotBlank() && !sending,
                    onClick = {
                        if (!signedIn) { onLogin(); return@IconButton }
                        val comment = text.trim()
                        scope.launch {
                            sending = true
                            try {
                                withContext(Dispatchers.IO) { repository.addComment(videoId, comment) }
                                text = ""
                                reload()
                            } catch (e: Exception) {
                                error = e.message ?: "تعذر إرسال التعليق"
                            } finally {
                                sending = false
                            }
                        }
                    }
                ) {
                    if (sending) CircularProgressIndicator(color = Brand, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    else Icon(Icons.Default.Send, contentDescription = "إرسال التعليق",
                        tint = if (text.isNotBlank()) Brand else Muted)
                }
            }
        }
    }
    selectedCommentProfile?.let { profileId ->
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { selectedCommentProfile = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            PublicCommentProfileScreen(
                repository = repository,
                userId = profileId,
                onBack = { selectedCommentProfile = null }
            )
        }
    }
}


@OptIn(UnstableApi::class)
private suspend fun exportEditedVideo(
    context: Context,
    source: Uri,
    startMs: Long,
    endMs: Long,
    overlayText: String
): java.io.File = suspendCancellableCoroutine { continuation ->
    val output = java.io.File.createTempFile("alrafidain_edit_", ".mp4", context.cacheDir)
    var transformer: Transformer? = null
    try {
        val clipping = MediaItem.ClippingConfiguration.Builder()
            .setStartPositionMs(startMs.coerceAtLeast(0L))
            .setEndPositionMs(endMs.coerceAtLeast(startMs + 500L))
            .build()
        val mediaItem = MediaItem.Builder()
            .setUri(source)
            .setClippingConfiguration(clipping)
            .build()
        val videoEffects = if (overlayText.isBlank()) {
            emptyList()
        } else {
            val styledText = SpannableString(overlayText.trim()).apply {
                setSpan(ForegroundColorSpan(android.graphics.Color.WHITE), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(BackgroundColorSpan(android.graphics.Color.argb(170, 0, 0, 0)), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            listOf(OverlayEffect(listOf(TextOverlay.createStaticTextOverlay(styledText))))
        }
        val editedItem = EditedMediaItem.Builder(mediaItem)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()
        transformer = Transformer.Builder(context)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(
                    composition: androidx.media3.transformer.Composition,
                    exportResult: androidx.media3.transformer.ExportResult
                ) {
                    if (continuation.isActive) continuation.resume(output)
                }
                override fun onError(
                    composition: androidx.media3.transformer.Composition,
                    exportResult: androidx.media3.transformer.ExportResult,
                    exportException: androidx.media3.transformer.ExportException
                ) {
                    output.delete()
                    if (continuation.isActive) continuation.resumeWithException(exportException)
                }
            })
            .build()
        continuation.invokeOnCancellation {
            runCatching { transformer?.cancel() }
            output.delete()
        }
        transformer?.start(editedItem, output.absolutePath)
    } catch (error: Throwable) {
        output.delete()
        if (continuation.isActive) continuation.resumeWithException(error)
    }
}

private data class DeviceVideoItem(
    val id: Long,
    val uri: Uri,
    val name: String,
    val durationMs: Long
)

private fun queryDeviceVideos(context: Context): List<DeviceVideoItem> {
    val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.DURATION
    )
    val results = mutableListOf<DeviceVideoItem>()
    context.contentResolver.query(
        collection,
        projection,
        null,
        null,
        "${MediaStore.Video.Media.DATE_ADDED} DESC"
    )?.use { cursor ->
        val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
        val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
        val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
        while (cursor.moveToNext()) {
            val id = cursor.getLong(idColumn)
            val uri = ContentUris.withAppendedId(collection, id)
            results += DeviceVideoItem(
                id = id,
                uri = uri,
                name = cursor.getString(nameColumn).orEmpty(),
                durationMs = cursor.getLong(durationColumn).coerceAtLeast(0L)
            )
        }
    }
    return results
}

@Composable
private fun DeviceVideoStudioDialog(
    videos: List<DeviceVideoItem>,
    loading: Boolean,
    onClose: () -> Unit,
    onRefresh: () -> Unit,
    onSelect: (Uri) -> Unit
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFF08090D)) {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, contentDescription = "إغلاق الاستديو", tint = Color.White)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("استديو الجهاز", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        Text("فيديوهات محفوظة على هاتفك", color = Color.LightGray, fontSize = 11.sp)
                    }
                    TextButton(onClick = onRefresh) { Text("تحديث", color = Brand) }
                }
                Text(
                    "اختر فيديو حتى يفتح محرر القص والكتابة. ما راح يننشر إلا بعد تأكيدك.",
                    color = Color(0xFFBBC2CC), fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                )
                when {
                    loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Brand)
                    }
                    videos.isEmpty() -> Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Default.VideoLibrary, null, tint = Brand, modifier = Modifier.size(52.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("ما لقينا فيديوهات في الجهاز", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("نزّل فيديو أو صوّر واحد، ثم اضغط تحديث.", color = Color.LightGray, fontSize = 12.sp)
                        TextButton(onClick = onRefresh) { Text("إعادة تحميل الفيديوهات", color = Brand) }
                    }
                    else -> LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(bottom = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(videos, key = { it.id }) { video ->
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFF171A22))
                                    .clickable { onSelect(video.uri) }
                            ) {
                                Box(Modifier.fillMaxWidth().aspectRatio(.78f)) {
                                    AsyncImage(
                                        model = video.uri,
                                        contentDescription = video.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        Modifier.align(Alignment.BottomEnd).padding(4.dp)
                                            .clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = .75f))
                                            .padding(horizontal = 5.dp, vertical = 2.dp)
                                    ) {
                                        val seconds = (video.durationMs / 1000L).coerceAtLeast(0L)
                                        Text(
                                            "%d:%02d".format(seconds / 60L, seconds % 60L),
                                            color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Icon(
                                        Icons.Default.PlayCircle, contentDescription = null,
                                        tint = Color.White.copy(alpha = .9f),
                                        modifier = Modifier.align(Alignment.Center).size(30.dp)
                                    )
                                }
                                Text(
                                    video.name.ifBlank { "فيديو" },
                                    color = Color.White, fontSize = 10.sp, maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UploadScreen(repository: SupabaseRepository, onBack: () -> Unit, onUploaded: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var caption by remember { mutableStateOf("") }
    var uploading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var selectedFilter by remember { mutableStateOf("طبيعي") }
    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var videoDurationMs by remember { mutableLongStateOf(1000L) }
    var trimStartMs by remember { mutableLongStateOf(0L) }
    var trimEndMs by remember { mutableLongStateOf(1000L) }
    var overlayText by remember { mutableStateOf("") }
    var showVideoStudio by remember { mutableStateOf(false) }
    var deviceVideos by remember { mutableStateOf<List<DeviceVideoItem>>(emptyList()) }
    var studioLoading by remember { mutableStateOf(false) }
    val videoReadPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_VIDEO else Manifest.permission.READ_EXTERNAL_STORAGE
    var hasVideoReadPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, videoReadPermission) == PackageManager.PERMISSION_GRANTED)
    }

    fun upload(uri: Uri, isPhoto: Boolean) {
        if (!repository.hasSession()) {
            message = "حتى تنشر صورة أو فيديو، سجّل الدخول أولاً"
            return
        }
        scope.launch {
            uploading = true
            message = if (isPhoto) "جاري رفع الصورة..." else "جاري رفع الفيديو..."
            try {
                val result = withContext(Dispatchers.IO) {
                    if (isPhoto) repository.uploadPhoto(uri, caption.trim(), selectedFilter)
                    else repository.uploadVideo(uri, caption.trim())
                }
                message = result
                onUploaded()
            } catch (e: Exception) {
                message = e.message ?: "تعذر النشر"
            } finally { uploading = false }
        }
    }
    fun prepareVideo(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        videoDurationMs = runCatching {
            val retriever = android.media.MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.coerceAtLeast(1000L) ?: 1000L
            } finally { retriever.release() }
        }.getOrDefault(1000L)
        trimStartMs = 0L
        trimEndMs = videoDurationMs
        overlayText = ""
        selectedVideo = uri
        message = "تم اختيار الفيديو. راجعه واقصه وأضف الكتابة قبل النشر."
    }



    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) prepareVideo(uri)
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) upload(uri, true)
    }
    fun openDeviceStudio(mimeType: String) {
        if (mimeType.startsWith("video/")) videoPicker.launch(arrayOf("video/*")) else photoPicker.launch(arrayOf("image/*"))
    }
    val videoPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasVideoReadPermission = granted
        if (granted) {
            showVideoStudio = true
            message = "تم السماح بفتح استديو الفيديو"
        } else {
            message = "لازم تسمح للتطبيق بالوصول إلى فيديوهات الجهاز حتى يفتح الاستديو."
        }
    }
    fun openVideoStudio() {
        val granted = ContextCompat.checkSelfPermission(context, videoReadPermission) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            hasVideoReadPermission = true
            showVideoStudio = true
        } else {
            videoPermissionLauncher.launch(videoReadPermission)
        }
    }
    LaunchedEffect(showVideoStudio, hasVideoReadPermission) {
        if (showVideoStudio && hasVideoReadPermission) {
            studioLoading = true
            deviceVideos = withContext(Dispatchers.IO) { queryDeviceVideos(context) }
            studioLoading = false
        }
    }

    val cameraPhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) {
            scope.launch {
                uploading = true
                try {
                    val values = android.content.ContentValues().apply {
                        put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "Alrafidain_" + System.currentTimeMillis() + ".jpg")
                        put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                    }
                    val uri = context.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                        ?: throw java.io.IOException("تعذر إنشاء ملف الصورة")
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, out)
                    } ?: throw java.io.IOException("تعذر حفظ الصورة")
                    upload(uri, true)
                } catch (e: Exception) {
                    message = e.message ?: "تعذر التقاط الصورة"
                    uploading = false
                }
            }
        }
    }
    val cameraVideo = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null) prepareVideo(uri)
    }

    if (showVideoStudio) {
        DeviceVideoStudioDialog(
            videos = deviceVideos,
            loading = studioLoading,
            onClose = { showVideoStudio = false },
            onRefresh = {
                scope.launch {
                    studioLoading = true
                    deviceVideos = withContext(Dispatchers.IO) { queryDeviceVideos(context) }
                    studioLoading = false
                }
            },
            onSelect = { uri ->
                prepareVideo(uri)
                showVideoStudio = false
            }
        )
    }

    Column(
        Modifier.fillMaxSize().background(Color.Black).imePadding()
    ) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("الرافدين تيك", color = Brand, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color.White)
            }
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(52.dp))
            Box(
                Modifier.size(82.dp).background(Brand, CircleShape).clickable { openVideoStudio() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Add, contentDescription = "إنشاء منشور", tint = Color.Black, modifier = Modifier.size(52.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text("إنشاء منشور", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
            Text("التقط صورة أو فيديو أو اختر من الاستديو", color = Color.LightGray, fontSize = 16.sp,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(16.dp))
            selectedVideo?.let { selectedUri ->
                Spacer(Modifier.height(16.dp))
                Text("معاينة الفيديو قبل النشر", color = Brand, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                val editorPlayer = remember(selectedUri) {
                    ExoPlayer.Builder(context).build().apply {
                        setMediaItem(MediaItem.fromUri(selectedUri))
                        prepare()
                        playWhenReady = false
                    }
                }
                DisposableEffect(editorPlayer) { onDispose { editorPlayer.release() } }
                Box(Modifier.fillMaxWidth().height(250.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF17171B))) {
                    AndroidView(
                        factory = { viewContext -> PlayerView(viewContext).apply { player = editorPlayer; useController = true } },
                        update = { it.player = editorPlayer },
                        modifier = Modifier.fillMaxSize()
                    )
                    if (overlayText.isNotBlank()) {
                        Text(overlayText, color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(18.dp)
                                .background(Color(0x99000000), RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                }
                Text("قص الفيديو — المدة الكاملة ${videoDurationMs / 1000} ثانية", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp))
                Text("بداية المقطع: ${trimStartMs / 1000} ثانية", color = Color.LightGray, fontSize = 13.sp)
                Slider(
                    value = trimStartMs.toFloat(),
                    onValueChange = { value -> trimStartMs = value.toLong().coerceAtMost((trimEndMs - 500L).coerceAtMost(videoDurationMs - 501L).coerceAtLeast(0L)) },
                    valueRange = 0f..(videoDurationMs - 501L).coerceAtLeast(0L).toFloat(),
                    colors = SliderDefaults.colors(thumbColor = Brand, activeTrackColor = Brand)
                )
                Text("نهاية المقطع: ${trimEndMs / 1000} ثانية", color = Color.LightGray, fontSize = 13.sp)
                Slider(
                    value = trimEndMs.toFloat(),
                    onValueChange = { value -> trimEndMs = value.toLong().coerceIn((trimStartMs + 500L).coerceAtMost(videoDurationMs - 1L), videoDurationMs) },
                    valueRange = (trimStartMs + 500L).coerceAtMost(videoDurationMs - 1L).toFloat()..videoDurationMs.toFloat(),
                    colors = SliderDefaults.colors(thumbColor = Brand, activeTrackColor = Brand)
                )
                OutlinedTextField(
                    value = overlayText, onValueChange = { overlayText = it.take(120) },
                    placeholder = { Text("اكتب عبارة تظهر فوق الفيديو (اختياري)", color = Color.LightGray) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp), minLines = 1, maxLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                        focusedBorderColor = Brand, unfocusedBorderColor = Color.Gray, cursorColor = Brand)
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { selectedVideo = null; overlayText = "" }, enabled = !uploading, modifier = Modifier.weight(1f)) { Text("اختيار فيديو آخر") }
                    Button(
                        onClick = {
                            if (trimEndMs <= trimStartMs) { message = "حدد بداية ونهاية صحيحتين للفيديو" }
                            else if (!repository.hasSession()) { message = "سجّل الدخول أولاً" }
                            else scope.launch {
                                uploading = true
                                message = "جاري تجهيز الفيديو والقص والكتابة..."
                                var editedFile: java.io.File? = null
                                try {
                                    editedFile = exportEditedVideo(context, selectedUri, trimStartMs, trimEndMs, overlayText)
                                    message = "اكتمل التحرير، جاري رفع الفيديو..."
                                    val result = withContext(Dispatchers.IO) { repository.uploadVideo(Uri.fromFile(editedFile), caption.trim()) }
                                    message = result
                                    selectedVideo = null
                                    overlayText = ""
                                    onUploaded()
                                } catch (error: Exception) {
                                    message = error.message ?: "تعذر تجهيز الفيديو أو نشره"
                                } finally {
                                    editedFile?.delete()
                                    uploading = false
                                }
                            }
                        },
                        enabled = !uploading, modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Brand)
                    ) { Text(if (uploading) "جاري التجهيز..." else "تأكيد النشر") }
                }
            }
            Spacer(Modifier.height(26.dp))
            Text("فلتر الصورة", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("طبيعي", "دافئ", "أبيض وأسود", "زاهي").forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter, fontSize = 11.sp, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Brand,
                            selectedLabelColor = Color.White,
                            containerColor = Color.Black,
                            labelColor = Color.White
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selectedFilter == filter,
                            borderColor = Color.Gray,
                            selectedBorderColor = Brand
                        )
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(
                value = caption, onValueChange = { caption = it },
                placeholder = { Text("اكتب وصفاً (اختياري)", color = Color.LightGray) },
                modifier = Modifier.fillMaxWidth().height(112.dp),
                minLines = 2,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.Gray, unfocusedBorderColor = Color.Gray,
                    focusedContainerColor = Color.Black, unfocusedContainerColor = Color.Black,
                    cursorColor = Brand
                )
            )
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { cameraPhoto.launch(null) }, enabled = !uploading,
                modifier = Modifier.fillMaxWidth().height(58.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Brand),
                shape = RoundedCornerShape(30.dp)
            ) {
                Text("التقاط صورة", fontSize = 18.sp)
                Spacer(Modifier.width(12.dp))
                Icon(Icons.Default.CameraAlt, null, modifier = Modifier.size(25.dp))
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { cameraVideo.launch(Intent(android.provider.MediaStore.ACTION_VIDEO_CAPTURE)) },
                enabled = !uploading, modifier = Modifier.fillMaxWidth().height(58.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF29292F)),
                shape = RoundedCornerShape(30.dp)
            ) {
                Text("تصوير فيديو", fontSize = 18.sp)
                Spacer(Modifier.width(12.dp))
                Icon(Icons.Default.Videocam, null, modifier = Modifier.size(25.dp))
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { openDeviceStudio("image/*") }, enabled = !uploading,
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(30.dp),
                border = BorderStroke(1.dp, Color.Gray)
            ) {
                Text("اختيار صورة من الاستديو", color = Brand, fontSize = 17.sp)
                Spacer(Modifier.width(12.dp))
                Icon(Icons.Default.Image, null, tint = Brand)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { openVideoStudio() }, enabled = !uploading,
                modifier = Modifier.fillMaxWidth().height(58.dp),
                shape = RoundedCornerShape(30.dp),
                border = BorderStroke(1.dp, Color.Gray)
            ) {
                Text("اختيار فيديو من الاستديو", color = Brand, fontSize = 17.sp)
                Spacer(Modifier.width(12.dp))
                Icon(Icons.Default.VideoLibrary, null, tint = Brand)
            }
            if (uploading) CircularProgressIndicator(color = Brand, modifier = Modifier.padding(12.dp))
            message?.let { Text(it, color = if (it.contains("نجاح") || it.contains("تم")) Brand else Color.White,
                textAlign = TextAlign.Center, modifier = Modifier.padding(8.dp)) }
            Spacer(Modifier.height(18.dp))
        }
    }
}


@Composable
private fun RechargePackagesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val phone = "9647723756476"
    val pricePerDiamond = 20L // Matches existing packages: 2,000 IQD per 100 diamonds.
    var paymentMethod by remember { mutableStateOf("ماستر كارد") }
    var diamondInput by remember { mutableStateOf("200") }
    val quantity = diamondInput.toLongOrNull()?.takeIf { it in 1L..1_000_000L }
    val totalPrice = quantity?.let { it * pricePerDiamond }

    fun openWhatsApp(message: String) {
        val url = "https://wa.me/$phone?text=" + android.net.Uri.encode(message)
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding()
        .verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "رجوع", tint = Color.White) }
            Spacer(Modifier.weight(1f))
            Text("💎 شحن الماسات", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(48.dp))
        }
        Text("اكتب عدد الماسات الذي تريده (من 1 إلى 1,000,000)", color = Color.LightGray, fontSize = 15.sp,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), textAlign = TextAlign.Center)
        OutlinedTextField(
            value = diamondInput,
            onValueChange = { diamondInput = it.filter(Char::isDigit).take(7) },
            label = { Text("كمية الماسات") },
            leadingIcon = { Text("💎") },
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFF16B7D2), unfocusedBorderColor = Color.Gray,
                focusedLabelColor = Color(0xFF16B7D2), unfocusedLabelColor = Color.LightGray
            )
        )
        if (quantity == null) {
            Text("أدخل كمية صحيحة بين 1 و1,000,000 ماسة", color = Color(0xFFFF8A80), fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp))
        }
        Text("السعر: 20 دينار عراقي لكل ماسة", color = Color.LightGray, fontSize = 13.sp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(22.dp)).border(1.dp, Color(0xFF252525), RoundedCornerShape(22.dp))
            .background(Color(0xFF101010)).padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("الكمية المطلوبة", color = Color.LightGray, fontSize = 14.sp)
            Text(quantity?.let { "%,d".format(it) } ?: "—", color = Color(0xFF16B7D2), fontSize = 30.sp, fontWeight = FontWeight.Black)
            Text("المبلغ الإجمالي", color = Color.LightGray, fontSize = 14.sp)
            Text(totalPrice?.let { "%,d د.ع".format(it) } ?: "أدخل كمية صحيحة", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
        }
        Text("طرق الدفع المتاحة", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp))
        val methods = listOf("ماستر كارد", "آسيا سيل", "زين", "كورك")
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            methods.forEach { method ->
                FilterChip(selected = paymentMethod == method, onClick = { paymentMethod = method },
                    label = { Text(method, fontSize = 11.sp, maxLines = 1) }, modifier = Modifier.weight(1f))
            }
        }
        Text("رقم التواصل والشحن:", color = Color.LightGray, fontSize = 14.sp,
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp), textAlign = TextAlign.Center)
        Text("+$phone  •  اضغط للتواصل عبر واتساب", color = Color(0xFF25D366), fontSize = 16.sp,
            fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().clickable {
                openWhatsApp("مرحباً، أريد الاستفسار عن شحن ${quantity ?: 0L} ماسة. المبلغ: ${totalPrice ?: 0L} دينار عراقي. طريقة الدفع: $paymentMethod")
            }.padding(vertical = 8.dp), textAlign = TextAlign.Center)
        Button(onClick = {
            val amount = quantity ?: return@Button
            val price = totalPrice ?: return@Button
            openWhatsApp("مرحباً، أريد شحن $amount ماسة بسعر ${"%,d".format(price)} دينار عراقي. طريقة الدفع: $paymentMethod. أرجو إكمال طلب الشحن.")
        }, enabled = quantity != null && totalPrice != null,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp).height(54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF087A42))) {
            Text("إكمال طلب الشحن", fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AnimatedWingedProfileAvatar(
    avatarUrl: String?,
    frameWidth: androidx.compose.ui.unit.Dp,
    contentDescription: String?,
    onClick: (() -> Unit)? = null
) {
    val transition = rememberInfiniteTransition(label = "winged-profile-frame")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "winged-frame-rotation"
    )
    val glow by transition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "winged-frame-glow"
    )
    val frameModifier = Modifier
        .width(frameWidth)
        .height(frameWidth * 0.877f)
        .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
    Box(frameModifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                rotate(rotation) {
                    drawCircle(
                        brush = Brush.sweepGradient(
                            listOf(
                                Color(0x00FFD700),
                                Color(0xFF27D9FF).copy(alpha = glow),
                                Color(0xFFFFD15C).copy(alpha = glow),
                                Color(0x00FFD700)
                            )
                        ),
                        style = Stroke(width = 5.dp.toPx()),
                        radius = size.minDimension * 0.47f
                    )
                }
            }
        )
        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(frameWidth * 0.445f)
                    .offset(y = (-1).dp)
                    .clip(CircleShape)
                    .background(Color(0xFF171A20))
            )
        } else {
            Box(
                Modifier.size(frameWidth * 0.445f).clip(CircleShape).background(Color(0xFF171A20)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Person, null, tint = Color.White) }
        }
        AsyncImage(
            model = R.drawable.profile_frame_gold_wings,
            contentDescription = "إطار ذهبي مجنح متحرك",
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun ProfilePostsGrid(posts: List<TikVideo>, onPostClick: (TikVideo) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        posts.chunked(3).forEach { rowPosts ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                rowPosts.forEach { post ->
                    Box(
                        Modifier.weight(1f).aspectRatio(0.72f)
                            .background(Color(0xFF211B24))
                            .clickable { onPostClick(post) }
                    ) {
                        if (post.mediaType == "image") {
                            AsyncImage(model = post.videoUrl, contentDescription = post.caption,
                                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            VideoPostThumbnail(videoUrl = post.videoUrl, contentDescription = post.caption, modifier = Modifier.fillMaxSize())
                            Box(Modifier.align(Alignment.Center).size(32.dp).background(Color.Black.copy(alpha = 0.38f), CircleShape),
                                contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(23.dp))
                            }
                        }
                        Row(Modifier.align(Alignment.BottomEnd).padding(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(13.dp))
                            Text(post.viewCount.toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                repeat((3 - rowPosts.size).coerceAtLeast(0)) {
                    Spacer(Modifier.weight(1f).aspectRatio(0.72f))
                }
            }
        }
    }
}
@Composable
private fun ProfileScreen(repository: SupabaseRepository, onSignOut: () -> Unit) {
    var editing by remember { mutableStateOf(false) }
    if (editing) {
        ProfileEditScreen(repository, onBack = { editing = false }, onSaved = { editing = false }, onSignOut = onSignOut)
    } else {
        ProfileHomeScreen(repository, onEdit = { editing = true }, onSignOut = onSignOut)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileHomeScreen(repository: SupabaseRepository, onEdit: () -> Unit, onSignOut: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var managerVideoUploading by remember { mutableStateOf(false) }
    var managerVideoUrl by remember { mutableStateOf<String?>(null) }
    val managerVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                managerVideoUploading = true
                try {
                    managerVideoUrl = withContext(Dispatchers.IO) { repository.uploadManagerProfileVideo(uri) }
                    Toast.makeText(context, "تم رفع فيديو خلفية حساب المدير", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(context, e.message ?: "تعذر رفع الفيديو", Toast.LENGTH_LONG).show()
                } finally {
                    managerVideoUploading = false
                }
            }
        }
    }
    var profile by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var stats by remember { mutableStateOf<TikProfileStats?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var extraPosts by remember { mutableStateOf<List<TikVideo>>(emptyList()) }
    var extraLoading by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var peopleType by remember { mutableStateOf<String?>(null) }
    var people by remember { mutableStateOf<List<SupabaseRepository.DiscoverProfile>>(emptyList()) }
    var peopleLoading by remember { mutableStateOf(false) }
    var selectedPerson by remember { mutableStateOf<String?>(null) }
    var rechargeOpen by remember { mutableStateOf(false) }
    var supportLevelsOpen by remember { mutableStateOf(false) }
    var adminWalletOpen by remember { mutableStateOf(false) }
    var adminGamePointsOpen by remember { mutableStateOf(false) }
    var adminFootballWalletOpen by remember { mutableStateOf(false) }
    var adminVerificationOpen by remember { mutableStateOf(false) }
    var adminLiveTrendingOpen by remember { mutableStateOf(false) }
    var adminAccess by remember { mutableStateOf(false) }
    var selectedProfilePost by remember { mutableStateOf<TikVideo?>(null) }

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                // The profile identity is essential; counters are optional and must
                // never make the whole profile screen fail with a 403.
                profile = withContext(Dispatchers.IO) { repository.loadProfile() }
                stats = withContext(Dispatchers.IO) {
                    runCatching { repository.loadMyProfileStats() }.getOrNull()
                }
                adminAccess = withContext(Dispatchers.IO) {
                    runCatching { repository.isSuperAdmin() }.getOrDefault(false)
                }
            } catch (e: Exception) {
                error = e.message ?: "تعذر تحميل الملف الشخصي"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { load() }
    LaunchedEffect(selectedTab) {
        if (selectedTab == 3 || selectedTab == 4) {
            extraLoading = true
            try {
                extraPosts = withContext(Dispatchers.IO) {
                    if (selectedTab == 3) repository.loadSavedVideos() else repository.loadLikedVideos()
                }
            } catch (_: Exception) {
                extraPosts = emptyList()
            } finally {
                extraLoading = false
            }
        }
    }
    val displayName = profile?.optString("display_name")?.takeIf { it.isNotBlank() } ?: "مستخدم الرافدين"
    val username = profile?.optString("username").orEmpty()
    val bio = profile?.optString("bio").orEmpty()
    val avatar = profile?.optString("avatar_url")?.takeIf { it.isNotBlank() }
    val supportPoints = profile?.optLong("support_points", 0L)?.coerceAtLeast(0L) ?: 0L
    val receivedSupportPoints = profile?.optLong("received_support_points", 0L)?.coerceAtLeast(0L) ?: 0L
    val donorLevel = profile?.optInt("account_level", supportLevelFor(supportPoints))?.coerceIn(1, 40) ?: 1
    val hostLevel = profile?.optInt("creator_level", supportLevelFor(receivedSupportPoints))?.coerceIn(1, 40) ?: 1
    val publicAccountId = profile?.optLong("public_id", 0L)?.takeIf { it > 0L }?.toString() ?: "—"
    // Special profile styling is restricted to the owner's account only.
    val isDesignatedAgentAccount = publicAccountId == "10000000"
    val isVerifiedAccount = profile?.optBoolean("is_verified", false) == true
    var avatarLoadFailed by remember(avatar) { mutableStateOf(false) }
    val managerBackdropUrl = remember(publicAccountId, adminAccess) {
        if (adminAccess && publicAccountId == "10000000") {
            repository.managerProfileVideoUrl(repository.currentUserId().orEmpty())
        } else ""
    }
    val profileBackdropUrl = managerVideoUrl ?: managerBackdropUrl

    Box(Modifier.fillMaxSize().background(Color.White)) {
        if (adminAccess && publicAccountId == "10000000" && profileBackdropUrl.isNotBlank()) {
            ManagerProfileVideoPlayer(profileBackdropUrl, Modifier.matchParentSize().graphicsLayer(alpha = 0.44f))
            Box(Modifier.matchParentSize().background(Color.White.copy(alpha = 0.70f)))
        }
        Column(Modifier.fillMaxSize().background(Color.Transparent).verticalScroll(rememberScrollState()).padding(bottom = 82.dp)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 1.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "تعديل الملف الشخصي", tint = Color(0xFF222222), modifier = Modifier.size(24.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.Menu, contentDescription = "القائمة", tint = Color(0xFF222222), modifier = Modifier.size(24.dp))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        if (adminAccess) DropdownMenuItem(text = { Text("إدارة الماسات") }, leadingIcon = { Icon(Icons.Default.Diamond, null) },
                            onClick = { menuOpen = false; adminWalletOpen = true })
                        if (adminAccess) DropdownMenuItem(text = { Text("إدارة فيش الألعاب") }, leadingIcon = { Icon(Icons.Default.SportsEsports, null) },
                            onClick = { menuOpen = false; adminGamePointsOpen = true })
                        if (adminAccess) DropdownMenuItem(text = { Text("محفظة كرة القدم") }, leadingIcon = { Icon(Icons.Default.SportsSoccer, null) },
                            onClick = { menuOpen = false; adminFootballWalletOpen = true })
                        if (adminAccess) DropdownMenuItem(text = { Text("توثيق الحسابات") }, leadingIcon = { Icon(Icons.Default.Verified, null, tint = Color(0xFF168BFA)) },
                            onClick = { menuOpen = false; adminVerificationOpen = true })
                        if (adminAccess) DropdownMenuItem(text = { Text("رفع بث إلى الترند") }, leadingIcon = { Icon(Icons.Default.TrendingUp, null, tint = Color(0xFFFFC857)) },
                            onClick = { menuOpen = false; adminLiveTrendingOpen = true })
                        if (adminAccess && publicAccountId == "10000000") DropdownMenuItem(
                            text = { Text(if (managerVideoUploading) "جارٍ رفع فيديو الخلفية..." else "تغيير فيديو خلفية الحساب") },
                            leadingIcon = { Icon(Icons.Default.VideoLibrary, null, tint = Color(0xFFD7A64A)) },
                            enabled = !managerVideoUploading,
                            onClick = { menuOpen = false; managerVideoPicker.launch("video/mp4") }
                        )
                        DropdownMenuItem(text = { Text("الإعدادات") }, leadingIcon = { Icon(Icons.Default.Settings, null) },
                            onClick = { menuOpen = false; settingsOpen = true })
                        DropdownMenuItem(text = { Text("تبديل الحساب") }, leadingIcon = { Icon(Icons.Default.SwitchAccount, null) },
                            onClick = { menuOpen = false; settingsOpen = true })
                        DropdownMenuItem(text = { Text("تسجيل الخروج") }, leadingIcon = { Icon(Icons.Default.Logout, null) },
                            onClick = { menuOpen = false; onSignOut() })
                    }
                }
                IconButton(onClick = { settingsOpen = true }) {
                    Icon(Icons.Default.PersonAddAlt, contentDescription = "الإعدادات", tint = Color(0xFF222222), modifier = Modifier.size(24.dp))
                }
            }
        }

        if (loading && profile == null) {
            Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Brand)
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(displayName, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF171717), maxLines = 1)
                        if (isVerifiedAccount || isDesignatedAgentAccount) {
                            VerifiedBadge(size = 20.dp)
                        }
                    }
                    Text("@${username.ifBlank { "user" }}", fontSize = 14.sp, color = Muted)
                    Text("ID: $publicAccountId", fontSize = 11.sp, color = Color(0xFF777780),
                        modifier = Modifier.padding(top = 2.dp).clickable { onEdit() })
                    if (isDesignatedAgentAccount) {
                        Spacer(Modifier.height(5.dp))
                        Row(
                            Modifier.clip(RoundedCornerShape(50)).background(
                                Brush.horizontalGradient(listOf(Color(0xFF6A11CB), Color(0xFF2575FC), Color(0xFFFFB547)))
                            ).padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.Verified, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Text("وكيل شحن معتمد", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                        ProfileStat((stats?.following ?: 0).toString(), "أتابعه", Modifier.weight(1f).clickable { peopleType = "following"; peopleLoading = true; scope.launch { people = withContext(Dispatchers.IO) { repository.loadFollowProfiles(repository.currentUserId().orEmpty(), false) }; peopleLoading = false } })
                        ProfileStat(if (isDesignatedAgentAccount) "10 مليون" else (stats?.followers ?: 0).toString(), "متابعين", Modifier.weight(1f).clickable {
                            peopleType = "followers"
                            if (!isDesignatedAgentAccount) {
                                peopleLoading = true
                                scope.launch { people = withContext(Dispatchers.IO) { repository.loadFollowProfiles(repository.currentUserId().orEmpty(), true) }; peopleLoading = false }
                            }
                        })
                        ProfileStat(if (isDesignatedAgentAccount) "100 مليون" else (stats?.likes ?: 0).toString(), "تسجيلات الإعجاب", Modifier.weight(1f))
                    }
                    // The virtual-character disclosure is kept inside the followers list, not under the profile stats.
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (isDesignatedAgentAccount) {
                        Box(
                            Modifier.size(164.dp).clickable { onEdit() },
                            contentAlignment = Alignment.Center
                        ) {
                            // Moving flames stay behind the picture and the transparent dragon frame.
                            AndroidView(
                                factory = { viewContext -> Vip8FireAuraView(viewContext) },
                                modifier = Modifier.fillMaxSize()
                            )
                            if (!avatar.isNullOrBlank() && !avatarLoadFailed) {
                                AsyncImage(
                                    model = avatar,
                                    contentDescription = "صورة المدير داخل إطار التنين VIP 8",
                                    contentScale = ContentScale.Crop,
                                    onError = { avatarLoadFailed = true },
                                    modifier = Modifier.size(82.dp).clip(CircleShape)
                                        .background(Color(0xFF211B24))
                                )
                            } else {
                                Box(
                                    Modifier.size(82.dp).clip(CircleShape).background(Color(0xFF211B24)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.AddAPhoto, "أضف صورة شخصية", tint = Brand, modifier = Modifier.size(42.dp))
                                }
                            }
                            AndroidView(
                                factory = { viewContext -> Vip8DragonFrameView(viewContext) },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    } else if (!avatar.isNullOrBlank() && !avatarLoadFailed) {
                        AsyncImage(
                            model = avatar,
                            contentDescription = "الصورة الشخصية - اضغط للتغيير",
                            contentScale = ContentScale.Crop,
                            onError = { avatarLoadFailed = true },
                            modifier = Modifier.size(82.dp).clip(CircleShape)
                                .background(Color(0xFF211B24)).clickable { onEdit() }
                        )
                    } else {
                        Box(
                            Modifier.size(82.dp).clip(CircleShape).background(Color(0xFF211B24))
                                .clickable { onEdit() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AddAPhoto, "أضف صورة شخصية", tint = Brand, modifier = Modifier.size(42.dp))
                        }
                    }
                    Box(
                        Modifier.padding(top = 4.dp).clip(RoundedCornerShape(50))
                            .background(Brush.horizontalGradient(listOf(Color(0xFF6A5CFF), Color(0xFF16B7D2))))
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text("LV. $donorLevel", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
            Text(
                bio.ifBlank { "أضف نبذة عنك حتى يعرفك الناس" },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                fontSize = 15.sp,
                color = if (bio.isBlank()) Color(0xFF888888) else Color(0xFF222222),
                textAlign = TextAlign.Start
            )

            SupportLevelCard(
                supportPoints = supportPoints,
                accountLevel = donorLevel,
                onClick = { supportLevelsOpen = true }
            )
            CreatorLevelCard(
                receivedSupportPoints = receivedSupportPoints,
                creatorLevel = hostLevel
            )

            if (supportLevelsOpen) {
                SupportLevelsDialog(
                    supportPoints = supportPoints,
                    onDismiss = { supportLevelsOpen = false }
                )
            }

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)
                    .clip(RoundedCornerShape(14.dp)).background(Color(0xFFF1F1F3))
                    .clickable { rechargeOpen = true }.padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("💎", fontSize = 23.sp)
                Spacer(Modifier.width(10.dp))
                Text("شحن الماسات", color = Color(0xFF171717), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color(0xFFD7A64A))
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val tabs = listOf(Icons.Default.GridView, Icons.Default.Lock, Icons.Default.Repeat, Icons.Default.BookmarkBorder, Icons.Default.FavoriteBorder)
                tabs.forEachIndexed { index, icon ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(onClick = { selectedTab = index }) {
                            Icon(icon, contentDescription = null, tint = if (selectedTab == index) Color(0xFFD7A64A) else Color(0xFF8F8794), modifier = Modifier.size(28.dp))
                        }
                        Box(Modifier.width(42.dp).height(3.dp).background(if (selectedTab == index) Color(0xFFD7A64A) else Color.Transparent, RoundedCornerShape(2.dp)))
                    }
                }
            }
            HorizontalDivider(color = Color(0xFFE5E5E5))
            when {
                error != null -> Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error!!, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                        TextButton(onClick = { load() }) { Text("إعادة المحاولة", color = Brand) }
                    }
                }
                selectedTab == 1 || selectedTab == 2 -> Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                    Text(if (selectedTab == 1) "المحتوى الخاص يظهر لك وحدك" else "إعادات النشر ستظهر هنا", color = Color(0xFF777777))
                }
                selectedTab == 3 || selectedTab == 4 -> {
                    when {
                        extraLoading -> Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Brand)
                        }
                        extraPosts.isEmpty() -> Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                            Text(if (selectedTab == 3) "ماكو فيديوهات محفوظة" else "ماكو إعجابات لحد الآن", color = Muted)
                        }
                        else -> ProfilePostsGrid(posts = extraPosts, onPostClick = { selectedProfilePost = it })
                    }
                }
                stats?.posts.isNullOrEmpty() -> Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.VideoLibrary, null, tint = Muted, modifier = Modifier.size(42.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("ما نشرت أي فيديو أو صورة لحد الآن", color = Muted)
                    }
                }
                else -> ProfilePostsGrid(posts = stats!!.posts, onPostClick = { selectedProfilePost = it })
            }
            if (error == null && stats != null) {
                Text("لقد اطلعت على جميع المنشورات", color = Muted, fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), textAlign = TextAlign.Center)
            }
        }
    }

    if (rechargeOpen) androidx.compose.ui.window.Dialog(
        onDismissRequest = { rechargeOpen = false },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = Color.Black) {
            RechargePackagesScreen(onBack = { rechargeOpen = false })
        }
    }
    if (adminWalletOpen && adminAccess) AdminWalletDialog(repository, onDismiss = { adminWalletOpen = false })
    if (adminGamePointsOpen && adminAccess) AdminGamePointsDialog(repository, onDismiss = { adminGamePointsOpen = false })
    if (adminFootballWalletOpen && adminAccess) AdminFootballWalletDialog(repository, onDismiss = { adminFootballWalletOpen = false })
    if (adminVerificationOpen && adminAccess) AdminVerificationDialog(repository, onDismiss = { adminVerificationOpen = false })
    if (adminLiveTrendingOpen && adminAccess) AdminLiveTrendingDialog(repository, onDismiss = { adminLiveTrendingOpen = false })
    if (settingsOpen) AlertDialog(
        onDismissRequest = { settingsOpen = false },
        title = { Text("الإعدادات والحساب") },
        text = { Column {
            TextButton(onClick = { settingsOpen = false; onEdit() }) { Text("تعديل الملف الشخصي") }
            TextButton(onClick = { settingsOpen = false; onSignOut() }) { Text("تبديل الحساب / تسجيل الخروج") }
        } },
        confirmButton = { TextButton(onClick = { settingsOpen = false }) { Text("إغلاق") } }
    )
    if (peopleType != null) {
        val virtualFollowers = listOf(
            "أحمد العراقي" to "ahmed_iraq01",
            "ورود" to "wrood_2026",
            "علي الملك" to "ali_almalik",
            "بنت بغداد" to "baghdad_girl",
            "حيدر الكربلائي" to "haider_karbala",
            "نور الهدى" to "noor_alhuda",
            "سجاد الزبيدي" to "sajad_alzubaydi",
            "ريم" to "reem_iraq",
            "مصطفى الجبوري" to "mustafa_jubouri",
            "دنيا" to "dunya_2026"
        )
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { peopleType = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp)
                    .clip(RoundedCornerShape(30.dp)).background(Color.White)
                    .padding(horizontal = 18.dp, vertical = 18.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { peopleType = null }) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Ink)
                    }
                    Text(
                        if (peopleType == "followers" && isDesignatedAgentAccount) "المتابعون (10,000,000)"
                        else if (peopleType == "followers") "المتابعون" else "أتابعه",
                        modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                        color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold
                    )
                    Icon(Icons.Default.Search, contentDescription = "بحث", tint = Ink, modifier = Modifier.size(25.dp))
                }
                if (peopleType == "followers" && isDesignatedAgentAccount) {
                    Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly) {
                        Text("المتابعون", color = Brand, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("المتابَعون", color = Muted, fontSize = 14.sp)
                    }
                    HorizontalDivider(color = Color(0xFFEAEAEA))
                    Text("شخصيات افتراضية للعرض داخل التطبيق", color = Muted, fontSize = 10.sp,
                        modifier = Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 3.dp),
                        textAlign = TextAlign.Center)
                    LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 520.dp)) {
                        items(virtualFollowers) { bot ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    Modifier.size(48.dp).border(1.5.dp, Brand, CircleShape).padding(2.dp)
                                        .clip(CircleShape)
                                ) {
                                    AsyncImage(
                                        model = "https://api.dicebear.com/9.x/adventurer/png?seed=${bot.second}",
                                        contentDescription = "صورة شخصية مولدة",
                                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                Column(Modifier.weight(1f).padding(horizontal = 10.dp),
                                    horizontalAlignment = Alignment.End) {
                                    Text(bot.first, color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("@${bot.second}", color = Muted, fontSize = 12.sp)
                                }
                                Box(
                                    Modifier.width(82.dp).height(36.dp).clip(RoundedCornerShape(9.dp))
                                        .background(Color(0xFFFFE7ED)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("متابعة", color = Brand, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                            HorizontalDivider(color = Color(0xFFEFEFEF))
                        }
                    }
                } else {
                    Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                        if (peopleLoading) CircularProgressIndicator()
                        else if (people.isEmpty()) Text("القائمة فارغة حالياً")
                        people.forEach { person ->
                            Row(Modifier.fillMaxWidth().clickable { selectedPerson = person.id }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                if (!person.avatarUrl.isNullOrBlank()) AsyncImage(model = person.avatarUrl, contentDescription = person.displayName,
                                    modifier = Modifier.size(42.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                                else Icon(Icons.Default.AccountCircle, null, modifier = Modifier.size(42.dp), tint = Muted)
                                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                    Text(person.displayName, color = Ink, fontWeight = FontWeight.Bold)
                                    Text("@${person.username}", color = Muted, fontSize = 12.sp)
                                }
                                Text("عرض", color = Brand, fontSize = 12.sp)
                            }
                            HorizontalDivider(color = Color(0xFFEFEFEF))
                        }
                    }
                }
                TextButton(onClick = { peopleType = null }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("إغلاق", color = Brand, fontSize = 15.sp)
                }
            }
        }
    }
    selectedPerson?.let { personId ->
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { selectedPerson = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            PublicCommentProfileScreen(
                repository = repository,
                userId = personId,
                onBack = { selectedPerson = null }
            )
        }
    }
    selectedProfilePost?.let { post ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { selectedProfilePost = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                VideoFeedPage(
                    video = post,
                    repository = repository,
                    active = true,
                    replaySignal = 0,
                    signedIn = repository.hasSession(),
                    onLogin = {},
                    onVideoDeleted = {
                        selectedProfilePost = null
                        load()
                    }
                )
                IconButton(onClick = { selectedProfilePost = null },
                    modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(10.dp)
                        .background(Color.Black.copy(alpha = .35f), CircleShape)) {
                    Icon(Icons.Default.Close, "إغلاق", tint = Color.White)
                }
            }
        }
    }
    }
}

@Composable
private fun ManagerProfileVideoPlayer(url: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            repeatMode = ExoPlayer.REPEAT_MODE_ONE
            volume = 0f
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(player, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) player.play()
            if (event == Lifecycle.Event.ON_PAUSE) player.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.release()
        }
    }
    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                this.player = player
                useController = false
                resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                setBackgroundColor(android.graphics.Color.TRANSPARENT)
            }
        },
        update = { it.player = player }
    )
}

@Composable
private fun VideoPostThumbnail(
    videoUrl: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, videoUrl) {
        value = withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(videoUrl, emptyMap())
                retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } catch (_: Exception) {
                null
            } finally {
                try { retriever.release() } catch (_: Exception) { }
            }
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap!!.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(modifier.background(Color(0xFF181818)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.PlayArrow, contentDescription = "فيديو", tint = Color.White, modifier = Modifier.size(36.dp))
        }
    }
}

private const val SUPPORT_LEVEL_40_TARGET = 1_000_000L

private fun supportLevelStart(level: Int): Long {
    val safeLevel = level.coerceIn(1, 40)
    if (safeLevel == 1) return 0L
    return (((safeLevel - 1).toLong() * SUPPORT_LEVEL_40_TARGET) + 38L) / 39L
}

private fun supportLevelFor(points: Long): Int {
    val safePoints = points.coerceAtLeast(0L).coerceAtMost(SUPPORT_LEVEL_40_TARGET)
    return (1L + (safePoints * 39L / SUPPORT_LEVEL_40_TARGET)).toInt().coerceIn(1, 40)
}

private fun supportLevelTitle(level: Int): String = when (level) {
    in 1..10 -> "الداعم الصاعد"
    in 11..20 -> "الداعم الفضي"
    in 21..30 -> "الداعم الذهبي"
    in 31..39 -> "الداعم الماسي"
    else -> "أسطورة الدعم"
}

private fun formatSupportDiamonds(value: Long): String =
    java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(value.coerceAtLeast(0L))

@Composable
private fun SupportLevelCard(supportPoints: Long, accountLevel: Int, onClick: () -> Unit) {
    val level = accountLevel.coerceIn(1, 40)
    val currentStart = supportLevelStart(level)
    val nextStart = if (level < 40) supportLevelStart(level + 1) else SUPPORT_LEVEL_40_TARGET
    val progress = if (level >= 40) 1f else ((supportPoints - currentStart).toFloat() / (nextStart - currentStart).coerceAtLeast(1L)).coerceIn(0f, 1f)
    val remaining = (nextStart - supportPoints).coerceAtLeast(0L)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp).clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("الداعم الصاعد", color = Color(0xFF31394A), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(5.dp))
            Text("LV. $level", color = Color(0xFF8A6A22), fontSize = 9.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.weight(1f))
            Text("💎 ${formatSupportDiamonds(supportPoints)}", color = Color(0xFF555B66), fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(8.dp))
            Text(if (level >= 40) "أعلى مستوى" else "باقي ${formatSupportDiamonds(remaining)} للفل ${level + 1}",
                color = Color(0xFF777D87), fontSize = 9.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
        Box(Modifier.fillMaxWidth().height(2.dp).clip(CircleShape).background(Color(0xFFE8EAF0))) {
            Box(Modifier.fillMaxWidth(progress).fillMaxHeight().clip(CircleShape).background(Color(0xFFD3A849)))
        }
    }
}

@Composable
private fun CreatorLevelCard(receivedSupportPoints: Long, creatorLevel: Int) {
    val level = creatorLevel.coerceIn(1, 40)
    val currentStart = supportLevelStart(level)
    val nextStart = if (level < 40) supportLevelStart(level + 1) else SUPPORT_LEVEL_40_TARGET
    val progress = if (level >= 40) 1f else ((receivedSupportPoints - currentStart).toFloat() / (nextStart - currentStart).coerceAtLeast(1L)).coerceIn(0f, 1f)
    val remaining = (nextStart - receivedSupportPoints).coerceAtLeast(0L)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("المضيف الصاعد", color = Color(0xFF245869), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(5.dp))
            Text("LV. $level", color = Color(0xFF28788A), fontSize = 9.sp, fontWeight = FontWeight.Black)
            Spacer(Modifier.weight(1f))
            Text("💎 ${formatSupportDiamonds(receivedSupportPoints)} مستلم", color = Color(0xFF555B66), fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(8.dp))
            Text(if (level >= 40) "أعلى مستوى" else "باقي ${formatSupportDiamonds(remaining)} للفل ${level + 1}",
                color = Color(0xFF777D87), fontSize = 9.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
        Box(Modifier.fillMaxWidth().height(2.dp).clip(CircleShape).background(Color(0xFFE8EAF0))) {
            Box(Modifier.fillMaxWidth(progress).fillMaxHeight().clip(CircleShape).background(Color(0xFF35899A)))
        }
    }
}

@Composable
private fun SupportLevelsDialog(
    supportPoints: Long,
    onDismiss: () -> Unit
) {
    val currentLevel = supportLevelFor(supportPoints)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("مستويات الدعم", fontWeight = FontWeight.Black)
                Text("كل مليون ماسة دعم توصلك إلى لفل 40", fontSize = 12.sp, color = Muted)
            }
        },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                (1..40).forEach { level ->
                    val threshold = supportLevelStart(level)
                    val reached = currentLevel >= level
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (level == currentLevel) Color(0xFFFFF2D8) else Color(0xFFF5F5F7))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "LV. $level",
                            color = if (level == currentLevel) Color(0xFF9A6200) else Ink,
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp,
                            modifier = Modifier.width(58.dp)
                        )
                        Column(Modifier.weight(1f)) {
                            Text(supportLevelTitle(level), color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            Text(
                                if (level == 1) "بداية الحساب" else "${formatSupportDiamonds(threshold)} ماسة دعم",
                                color = Muted,
                                fontSize = 10.sp
                            )
                        }
                        Text(
                            if (reached) "✓" else "🔒",
                            color = if (reached) Color(0xFF15935B) else Muted,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("تم") } }
    )
}

@Composable
private fun ProfileStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = if (value.length > 7) 14.sp else if (value.length > 5) 16.sp else 20.sp,
            fontWeight = FontWeight.Bold, color = Ink, maxLines = 1, softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Clip, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth())
        Text(label, fontSize = 11.sp, color = Muted, maxLines = 1)
    }
}

@Composable
private fun AdminVerificationDialog(repository: SupabaseRepository, onDismiss: () -> Unit) {
    var publicId by remember { mutableStateOf("") }
    var verified by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        title = { Text("توثيق الحسابات", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("أدخل ID الحساب، ثم فعّل أو ألغِ علامة التوثيق الزرقاء.")
                OutlinedTextField(
                    value = publicId,
                    onValueChange = { publicId = it.filter(Char::isDigit).take(12); message = null },
                    label = { Text("رقم الحساب (ID)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = verified, onClick = { verified = true })
                    Text("منح علامة التوثيق الزرقاء")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = !verified, onClick = { verified = false })
                    Text("إزالة علامة التوثيق")
                }
                message?.let { Text(it, color = if (it.startsWith("تم")) Color(0xFF168B57) else Color(0xFFD32F2F)) }
            }
        },
        confirmButton = {
            TextButton(enabled = !loading && publicId.isNotBlank(), onClick = {
                val id = publicId.toLongOrNull()
                if (id == null || id <= 0L) { message = "أدخل رقم حساب صحيح"; return@TextButton }
                loading = true
                message = null
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { repository.setProfileVerified(id, verified) }
                        message = if (verified) "تم تفعيل العلامة الزرقاء للحساب $id" else "تمت إزالة علامة التوثيق للحساب $id"
                    } catch (e: Exception) {
                        message = e.message ?: "تعذر تنفيذ العملية"
                    } finally { loading = false }
                }
            }) { Text(if (loading) "جارٍ الحفظ..." else "حفظ") }
        },
        dismissButton = { TextButton(enabled = !loading, onClick = onDismiss) { Text("إغلاق") } }
    )
}

@Composable
private fun AdminWalletDialog(repository: SupabaseRepository, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var publicId by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var account by remember { mutableStateOf<SupabaseRepository.AdminWalletAccount?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun searchAccount() {
        val id = publicId.toLongOrNull()
        if (publicId.length != 8 || id == null) {
            message = "اكتب ID صحيح من 8 أرقام"
            return
        }
        scope.launch {
            busy = true
            message = null
            try {
                account = withContext(Dispatchers.IO) { repository.loadAdminWalletByPublicId(id) }
                message = "تم العثور على الحساب"
            } catch (e: Exception) {
                account = null
                message = e.message ?: "تعذر العثور على الحساب"
            } finally { busy = false }
        }
    }

    fun changeBalance(action: String) {
        val target = account ?: return
        val quantity = amount.toLongOrNull()
        if (quantity == null || quantity !in 1L..1_000_000L) {
            message = "أدخل كمية من 1 إلى 1,000,000 ماسة"
            return
        }
        scope.launch {
            busy = true
            message = null
            try {
                val newBalance = withContext(Dispatchers.IO) {
                    repository.adjustAdminWalletByPublicId(target.publicId, quantity, action, note)
                }
                account = target.copy(coinBalance = newBalance)
                amount = ""
                message = if (action == "add") "تم شحن الماسات بنجاح" else "تم سحب الماسات بنجاح"
            } catch (e: Exception) {
                message = e.message ?: "تعذر تعديل الرصيد"
            } finally { busy = false }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("لوحة إدارة الماسات", fontWeight = FontWeight.Black) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("ابحث عن الحساب بواسطة الـ ID العام", color = Muted, fontSize = 12.sp)
                OutlinedTextField(
                    value = publicId,
                    onValueChange = { publicId = it.filter(Char::isDigit).take(8); account = null },
                    label = { Text("ID الحساب") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(onClick = { searchAccount() }, enabled = !busy && publicId.length == 8,
                    modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Brand)) {
                    Text("بحث عن الحساب")
                }
                account?.let { target ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFF1F3F7)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(target.displayName.ifBlank { target.username }, color = Ink, fontWeight = FontWeight.Bold)
                        Text("@${target.username}  •  ID: ${target.publicId}", color = Muted, fontSize = 11.sp)
                        Text("الرصيد الحالي: ${formatSupportDiamonds(target.coinBalance)} 💎",
                            color = Color(0xFF167A4B), fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it.filter(Char::isDigit).take(7) },
                        label = { Text("كمية الماسات") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note, onValueChange = { note = it.take(200) },
                        label = { Text("ملاحظة (اختياري)") }, minLines = 1, maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { changeBalance("add") }, enabled = !busy && amount.isNotBlank(),
                            modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF18834B))) {
                            Text("شحن +")
                        }
                        OutlinedButton(onClick = { changeBalance("remove") }, enabled = !busy && amount.isNotBlank(),
                            modifier = Modifier.weight(1f)) {
                            Text("سحب −", color = Color(0xFFB42318))
                        }
                    }
                }
                message?.let {
                    Text(it, color = if (it.contains("تم")) Color(0xFF167A4B) else MaterialTheme.colorScheme.error,
                        fontSize = 12.sp)
                }
                if (busy) CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally), color = Brand)
                Text("كل شحن أو سحب يُسجَّل في سجل الإدارة، والسحب لا يتجاوز رصيد الحساب.",
                    color = Muted, fontSize = 10.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("إغلاق") } }
    )
}

@Composable
private fun AdminFootballWalletDialog(repository: SupabaseRepository, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val allowedAmounts = listOf(5000,10000,15000,20000,25000,30000,35000,40000,45000,50000)
    var publicId by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf(allowedAmounts.first().toString()) }
    var amountMenu by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var account by remember { mutableStateOf<SupabaseRepository.AdminFootballWalletAccount?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun searchAccount() {
        val id = publicId.toLongOrNull()
        if (publicId.length != 8 || id == null) { message = "اكتب ID صحيح من 8 أرقام"; return }
        scope.launch {
            busy = true; message = null
            try {
                account = withContext(Dispatchers.IO) { repository.loadAdminFootballWalletByPublicId(id) }
                message = "تم العثور على الحساب"
            } catch (e: Exception) { account = null; message = e.message ?: "تعذر العثور على الحساب" }
            finally { busy = false }
        }
    }

    fun changeBalance(action: String) {
        val target = account ?: return
        val quantity = amount.toLongOrNull() ?: return
        scope.launch {
            busy = true; message = null
            try {
                val balance = withContext(Dispatchers.IO) {
                    repository.adjustAdminFootballWalletByPublicId(target.publicId, quantity, action, note)
                }
                account = target.copy(footballPoints = balance)
                message = if (action == "add") "تمت إضافة الفيش إلى محفظة كرة القدم" else "تم سحب الفيش من محفظة كرة القدم"
                note = ""
            } catch (e: Exception) { message = e.message ?: "تعذر تعديل محفظة كرة القدم" }
            finally { busy = false }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.SportsSoccer, contentDescription = null, tint = Color(0xFF16834B))
                Text("محفظة كرة القدم", fontWeight = FontWeight.Black)
            }
        },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 540.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text("محفظة مستقلة عن رصيد الألعاب العام والماسات والدعم والهدايا. الإدارة فقط تستطيع الإضافة والسحب بواسطة ID الحساب.", color = Muted, fontSize = 12.sp)
                OutlinedTextField(
                    value = publicId,
                    onValueChange = { publicId = it.filter(Char::isDigit).take(8); account = null },
                    label = { Text("ID الحساب") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { searchAccount() }, enabled = !busy && publicId.length == 8,
                    modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Brand)
                ) { Text("بحث عن الحساب") }
                account?.let { target ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFF1F3F7)).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(target.displayName.ifBlank { target.username }, color = Ink, fontWeight = FontWeight.Bold)
                        Text("@${target.username} • ID: ${target.publicId}", color = Muted, fontSize = 11.sp)
                        Text("رصيد محفظة كرة القدم: ${formatSupportDiamonds(target.footballPoints)} ⚽", color = Color(0xFF167A4B), fontWeight = FontWeight.Bold)
                    }
                    Box {
                        OutlinedButton(
                            onClick = { amountMenu = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("المبلغ: %,d فيشة".format(java.util.Locale.US, amount.toInt()))
                            Spacer(Modifier.weight(1f))
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(expanded = amountMenu, onDismissRequest = { amountMenu = false }) {
                            allowedAmounts.forEach { value ->
                                DropdownMenuItem(
                                    text = { Text("%,d فيشة".format(java.util.Locale.US, value)) },
                                    onClick = { amount = value.toString(); amountMenu = false }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = note, onValueChange = { note = it.take(200) },
                        label = { Text("ملاحظة (اختياري)") }, minLines = 1, maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { changeBalance("add") }, enabled = !busy,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF18834B))
                        ) { Text("إضافة +") }
                        OutlinedButton(
                            onClick = { changeBalance("withdraw") }, enabled = !busy,
                            modifier = Modifier.weight(1f)
                        ) { Text("سحب −", color = Color(0xFFB42318)) }
                    }
                }
                message?.let {
                    Text(it, color = if (it.contains("تم")) Color(0xFF167A4B) else MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
                if (busy) CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally), color = Brand)
                Text("مبالغ محددة من 5,000 إلى 50,000 بزيادة 5,000 فقط. السحب والإضافة محصوران بحساب المدير.", color = Muted, fontSize = 10.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("إغلاق") } }
    )
}

@Composable
private fun AdminGamePointsDialog(repository: SupabaseRepository, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var publicId by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var account by remember { mutableStateOf<SupabaseRepository.AdminGamePointsAccount?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun searchAccount() {
        val id = publicId.toLongOrNull()
        if (publicId.length != 8 || id == null) { message = "اكتب ID صحيح من 8 أرقام"; return }
        scope.launch {
            busy = true; message = null
            try {
                account = withContext(Dispatchers.IO) { repository.loadAdminGamePointsByPublicId(id) }
                message = "تم العثور على الحساب"
            } catch (e: Exception) { account = null; message = e.message ?: "تعذر العثور على الحساب" }
            finally { busy = false }
        }
    }

    fun changeBalance(direction: Int) {
        val target = account ?: return
        val quantity = amount.toLongOrNull()
        if (quantity == null || quantity !in 1L..1_000_000L) { message = "أدخل كمية فيش من 1 إلى 1,000,000"; return }
        scope.launch {
            busy = true; message = null
            try {
                val newBalance = withContext(Dispatchers.IO) { repository.adjustAdminGamePointsByPublicId(target.publicId, direction * quantity, note) }
                account = target.copy(gamePoints = newBalance)
                amount = ""
                message = if (direction > 0) "تمت إضافة فيش الألعاب بنجاح" else "تم سحب فيش الألعاب بنجاح"
            } catch (e: Exception) { message = e.message ?: "تعذر تعديل رصيد الألعاب" }
            finally { busy = false }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("لوحة إدارة فيش الألعاب", fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("لوحة مستقلة عن ماسات الدعم والهدايا. ابحث عن الحساب بواسطة الـ ID العام.", color = Muted, fontSize = 12.sp)
                OutlinedTextField(value = publicId, onValueChange = { publicId = it.filter(Char::isDigit).take(8); account = null }, label = { Text("ID الحساب") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(onClick = { searchAccount() }, enabled = !busy && publicId.length == 8, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Brand)) { Text("بحث عن الحساب") }
                account?.let { target ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFF1F3F7)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(target.displayName.ifBlank { target.username }, color = Ink, fontWeight = FontWeight.Bold)
                        Text("@${target.username}  •  ID: ${target.publicId}", color = Muted, fontSize = 11.sp)
                        Text("رصيد الألعاب الحالي: ${formatSupportDiamonds(target.gamePoints)} 🎮", color = Color(0xFF167A4B), fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(value = amount, onValueChange = { amount = it.filter(Char::isDigit).take(7) }, label = { Text("كمية الفيش") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = note, onValueChange = { note = it.take(200) }, label = { Text("ملاحظة (اختياري)") }, minLines = 1, maxLines = 2, modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { changeBalance(1) }, enabled = !busy && amount.isNotBlank(), modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF18834B))) { Text("إضافة +") }
                        OutlinedButton(onClick = { changeBalance(-1) }, enabled = !busy && amount.isNotBlank(), modifier = Modifier.weight(1f)) { Text("سحب −", color = Color(0xFFB42318)) }
                    }
                }
                message?.let { Text(it, color = if (it.contains("تم")) Color(0xFF167A4B) else MaterialTheme.colorScheme.error, fontSize = 12.sp) }
                if (busy) CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally), color = Brand)
                Text("رصيد ألعاب موحّد لكل الألعاب، ومنفصل تماماً عن ماسات الدعم والهدايا. لا يوجد سحب أو تحويل أموال، وكل تعديل يُسجّل في سجل الإدارة.", color = Muted, fontSize = 10.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("إغلاق") } }
    )
}
@Composable
private fun ProfileEditScreen(repository: SupabaseRepository, onBack: () -> Unit, onSaved: () -> Unit, onSignOut: () -> Unit) {
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var displayName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var publicId by remember { mutableStateOf("") }
    var avatarUrl by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            loading = true
            try {
                val data = withContext(Dispatchers.IO) { repository.loadProfile() }
                profile = data
                displayName = data.optString("display_name")
                username = data.optString("username")
                bio = data.optString("bio")
                publicId = data.optLong("public_id", 0L).takeIf { it > 0L }?.toString().orEmpty()
                avatarUrl = data.optString("avatar_url").takeIf { it.isNotBlank() }
                message = null
            } catch (e: Exception) {
                message = e.message ?: "تعذر تحميل الحساب"
            } finally { loading = false }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                saving = true
                message = "جاري رفع الصورة..."
                try {
                    avatarUrl = withContext(Dispatchers.IO) { repository.uploadAvatar(uri) }
                    message = "تم تحديث الصورة الشخصية"
                } catch (e: Exception) {
                    message = e.message ?: "تعذر رفع الصورة"
                } finally { saving = false }
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Column(
        Modifier.fillMaxSize().background(Canvas).padding(horizontal = 22.dp, vertical = 18.dp)
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (loading && profile == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Brand)
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Ink) }
                Text("تعديل الملف الشخصي", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.size(44.dp))
            }
            Box(contentAlignment = Alignment.BottomEnd) {
                if (!avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = avatarUrl,
                        contentDescription = "الصورة الشخصية",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(112.dp).clip(CircleShape).background(Color.White)
                    )
                } else {
                    Icon(Icons.Default.AccountCircle, null, tint = Brand, modifier = Modifier.size(112.dp))
                }
                IconButton(
                    onClick = { imagePicker.launch(arrayOf("image/*")) },
                    modifier = Modifier.size(36.dp).background(Color.White, RoundedCornerShape(50))
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = "تغيير الصورة", tint = Brand)
                }
            }
            Text("ملفي الشخصي", fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
            Text("غيّر صورتك واسمك ومعلومات حسابك", fontSize = 13.sp, color = Muted)
            OutlinedTextField(
                value = displayName, onValueChange = { displayName = it },
                label = { Text("الاسم الظاهر") }, singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = username, onValueChange = { username = it },
                label = { Text("اسم المستخدم (إنجليزي)") },
                supportingText = { Text("3 إلى 24 حرفاً: a-z و0-9 وشرطة سفلية") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = publicId,
                onValueChange = { publicId = it.filter(Char::isDigit).take(8) },
                label = { Text("ID الحساب (8 أرقام)") },
                supportingText = { Text("هذا رقمك العام الذي يظهر في الحساب والبث، ويجب أن يكون فريداً") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = bio, onValueChange = { bio = it },
                label = { Text("نبذة عنك") }, minLines = 2, maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            if (message != null) Text(message!!, color = if (message!!.contains("تم")) Brand else MaterialTheme.colorScheme.error,
                fontSize = 13.sp, textAlign = TextAlign.Center)
            Button(
                onClick = {
                    scope.launch {
                        saving = true
                        message = null
                        try {
                            if (publicId.length != 8) throw IllegalArgumentException("ID الحساب يجب أن يكون 8 أرقام")
                            withContext(Dispatchers.IO) { repository.updateProfile(displayName, username, bio, publicId.toLong()) }
                            message = "تم حفظ الملف الشخصي"
                            refresh()
                            onSaved()
                        } catch (e: Exception) {
                            message = e.message ?: "تعذر حفظ التغييرات"
                        } finally { saving = false }
                    }
                },
                enabled = !saving && displayName.isNotBlank() && username.isNotBlank() && publicId.length == 8,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Brand)
            ) {
                if (saving) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text("حفظ التغييرات", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                Text("تسجيل الخروج", color = Brand)
            }
        }
    }
}


@Composable
private fun NotificationsScreen(repository: SupabaseRepository, onBack: () -> Unit) {
    var items by remember { mutableStateOf<List<TikNotification>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        try {
            items = withContext(Dispatchers.IO) { repository.loadNotifications() }
            withContext(Dispatchers.IO) { repository.markNotificationsRead() }
        } catch (e: Exception) { error = e.message ?: "تعذر تحميل الإشعارات" }
        finally { loading = false }
    }
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().padding(bottom = 82.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "رجوع", tint = Ink) }
            Text("الإشعارات", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
        }
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Brand) }
            error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(error!!, color = Muted) }
            items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("ما عندك إشعارات حالياً", color = Muted) }
            else -> LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                items(items, key = { it.id }) { item ->
                    val action = when (item.kind) {
                        "follow" -> "بدأ بمتابعتك"
                        "like" -> "أعجب بالفيديو الخاص بك"
                        "comment" -> "علّق على الفيديو الخاص بك"
                        else -> "تفاعل مع حسابك"
                    }
                    val walletEvent = item.kind == "wallet_topup" || item.kind == "wallet_withdrawal"
                    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(when (item.kind) {
                            "follow" -> Icons.Default.PersonAdd
                            "like" -> Icons.Default.Favorite
                            "comment" -> Icons.Default.ChatBubble
                            "wallet_topup", "wallet_withdrawal" -> Icons.Default.Diamond
                            else -> Icons.Default.Notifications
                        }, null, tint = if (item.kind == "wallet_withdrawal") Color(0xFFB7791F) else Brand, modifier = Modifier.size(34.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(item.title.ifBlank { item.actorName }, color = Ink, fontWeight = FontWeight.Bold)
                            Text(item.body.ifBlank { "@${item.actorUsername} $action" }, color = Muted, fontSize = 13.sp)
                            Text(item.createdAt.replace("T", " ").take(16), color = Muted, fontSize = 10.sp)
                        }
                    }
                    HorizontalDivider(color = Color(0xFFEFEFEF))
                }
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiscoverScreen(repository: SupabaseRepository, onOpenMessage: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var selectedProfileId by remember { mutableStateOf<String?>(null) }
    var profiles by remember { mutableStateOf<List<SupabaseRepository.DiscoverProfile>>(emptyList()) }
    var videos by remember { mutableStateOf<List<TikVideo>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("ابحث عن حساب أو فيديو") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().padding(top = 56.dp, bottom = 86.dp).padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("بحث عن حسابات وفيديوهات") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            trailingIcon = {
                if (query.isNotBlank()) IconButton(onClick = { query = ""; profiles = emptyList(); videos = emptyList(); message = "ابحث عن حساب أو فيديو" }) {
                    Icon(Icons.Default.Close, "مسح")
                }
            },
            shape = RoundedCornerShape(16.dp)
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = {
                if (query.trim().isNotEmpty()) scope.launch {
                    loading = true
                    message = ""
                    try {
                        val result = withContext(Dispatchers.IO) {
                            Pair(repository.searchProfiles(query.trim()), repository.searchVideos(query.trim()))
                        }
                        profiles = result.first
                        videos = result.second
                        if (profiles.isEmpty() && videos.isEmpty()) message = "ما لقينا نتائج"
                    } catch (e: Exception) { message = e.message ?: "تعذر البحث" }
                    finally { loading = false }
                }
            },
            enabled = query.isNotBlank() && !loading,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Brand)
        ) { if (loading) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp) else Text("بحث") }

        if (message.isNotBlank()) Text(message, color = Muted, modifier = Modifier.padding(vertical = 12.dp))
        if (profiles.isNotEmpty()) {
            Text("الحسابات", color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(vertical = 8.dp))
            LazyColumn(Modifier.weight(1f, fill = false)) {
                items(profiles, key = { it.id }) { profile ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)
                        .clickable { selectedProfileId = profile.id }, verticalAlignment = Alignment.CenterVertically) {
                        if (!profile.avatarUrl.isNullOrBlank()) AsyncImage(model = profile.avatarUrl, contentDescription = null,
                            contentScale = ContentScale.Crop, modifier = Modifier.size(48.dp).clip(CircleShape))
                        else Icon(Icons.Default.AccountCircle, null, tint = Brand, modifier = Modifier.size(48.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)
                            .clickable { selectedProfileId = profile.id }) {
                            Text(profile.displayName, color = Ink, fontWeight = FontWeight.Bold)
                            Text("@${profile.username}", color = Muted, fontSize = 12.sp)
                            Text("عرض الحساب", color = Brand, fontSize = 10.sp)
                        }
                        var following by remember(profile.id) { mutableStateOf(false) }
                        var followBusy by remember(profile.id) { mutableStateOf(false) }
                        LaunchedEffect(profile.id) {
                            following = withContext(Dispatchers.IO) { runCatching { repository.isFollowing(profile.id) }.getOrDefault(false) }
                        }
                        OutlinedButton(
                            enabled = !followBusy && repository.currentUserId() != profile.id,
                            onClick = {
                                scope.launch {
                                    followBusy = true
                                    try { following = withContext(Dispatchers.IO) { repository.toggleFollow(profile.id) } }
                                    catch (_: Exception) { message = "تعذر تحديث المتابعة" }
                                    finally { followBusy = false }
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) { Text(if (following) "تتابعه" else "متابعة", color = if (following) Muted else Brand, fontSize = 12.sp) }
                    }
                    HorizontalDivider(color = Color(0xFFEFEFEF))
                }
            }
        }
        if (videos.isNotEmpty()) {
            Text("الفيديوهات", color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(vertical = 10.dp))
            LazyColumn(Modifier.weight(1f)) {
                items(videos, key = { it.id }) { video ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(width = 62.dp, height = 82.dp).background(Color.Black, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                            Icon(if (video.mediaType == "image") Icons.Default.Image else Icons.Default.PlayArrow, null, tint = Color.White)
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(video.caption.ifBlank { "منشور بدون وصف" }, color = Ink, maxLines = 2)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(video.creatorName, color = Muted, fontSize = 12.sp)
                                if (video.creatorIsVerified || video.userId == DESIGNATED_OWNER_PROFILE_ID) VerifiedBadge(size = 12.dp)
                            }
                        }
                    }
                    HorizontalDivider(color = Color(0xFFEFEFEF))
                }
            }
        }
        selectedProfileId?.let { profileId ->
            androidx.compose.ui.window.Dialog(
                onDismissRequest = { selectedProfileId = null },
                properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
            ) {
                PublicCommentProfileScreen(
                    repository = repository,
                    userId = profileId,
                    onBack = { selectedProfileId = null },
                    onMessage = { targetId ->
                        selectedProfileId = null
                        onOpenMessage(targetId)
                    }
                )
            }
        }
    }
}

@Composable
private fun MessagesScreen(
    repository: SupabaseRepository,
    initialPeerId: String? = null,
    onInitialPeerHandled: () -> Unit = {}
) {
    var conversations by remember { mutableStateOf<List<SupabaseRepository.InboxConversation>>(emptyList()) }
    var selectedChat by remember { mutableStateOf<SupabaseRepository.InboxConversation?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun refresh() {
        scope.launch {
            loading = true
            try { conversations = withContext(Dispatchers.IO) { repository.loadInbox() }; error = null }
            catch (e: Exception) { error = e.message ?: "تعذر تحميل الرسائل" }
            finally { loading = false }
        }
    }
    LaunchedEffect(selectedChat == null, initialPeerId) {
        if (selectedChat == null && initialPeerId.isNullOrBlank()) {
            while (true) {
                delay(6000)
                runCatching { withContext(Dispatchers.IO) { repository.loadInbox() } }
                    .onSuccess { conversations = it; error = null }
                    .onFailure { error = it.message ?: "تعذر تحديث صندوق الرسائل" }
            }
        }
    }

    LaunchedEffect(initialPeerId) {
        val targetId = initialPeerId?.takeIf { it.isNotBlank() }
        if (targetId == null) {
            refresh()
        } else {
            loading = true
            error = null
            try {
                if (targetId == repository.currentUserId()) throw IllegalArgumentException("ما تكدر تراسل نفسك")
                val profile = withContext(Dispatchers.IO) { repository.loadPublicProfile(targetId) }
                selectedChat = SupabaseRepository.InboxConversation(
                    userId = profile.id,
                    username = profile.username,
                    displayName = profile.displayName,
                    avatarUrl = profile.avatarUrl,
                    lastMessage = ""
                )
            } catch (e: Exception) {
                error = e.message ?: "تعذر فتح المحادثة"
            } finally {
                loading = false
                onInitialPeerHandled()
            }
        }
    }

    if (selectedChat != null) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { selectedChat = null; refresh() },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            DirectChatScreen(
                repository = repository,
                chat = selectedChat!!,
                onBack = { selectedChat = null; refresh() }
            )
        }
        return
    }
    Column(Modifier.fillMaxSize().background(Color.White).statusBarsPadding().padding(top = 56.dp, bottom = 86.dp).padding(horizontal = 16.dp)) {
        Text("الرسائل", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(vertical = 14.dp))
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Brand) }
            error != null -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(error!!, color = Muted)
                TextButton(onClick = { refresh() }) { Text("إعادة المحاولة", color = Brand) }
            }
            conversations.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("ما عندك محادثات حالياً", color = Muted)
            }
            else -> LazyColumn {
                items(conversations, key = { it.userId }) { chat ->
                    Row(Modifier.fillMaxWidth().clickable { selectedChat = chat }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        if (!chat.avatarUrl.isNullOrBlank()) AsyncImage(model = chat.avatarUrl, contentDescription = null,
                            contentScale = ContentScale.Crop, modifier = Modifier.size(52.dp).clip(CircleShape))
                        else Icon(Icons.Default.AccountCircle, null, tint = Brand, modifier = Modifier.size(52.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(chat.displayName, color = Ink, fontWeight = FontWeight.Bold)
                            Text(chat.lastMessage, color = Muted, maxLines = 1, fontSize = 13.sp)
                        }
                    }
                    HorizontalDivider(color = Color(0xFFEFEFEF))
                }
            }
        }
    }
}

@Composable
private fun DirectChatScreen(repository: SupabaseRepository, chat: SupabaseRepository.InboxConversation, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val me = repository.currentUserId()
    var messages by remember(chat.userId) { mutableStateOf<List<SupabaseRepository.DirectMessage>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            try { messages = withContext(Dispatchers.IO) { repository.loadConversation(chat.userId) }; error = null }
            catch (e: Exception) { error = e.message ?: "تعذر تحميل المحادثة" }
            finally { loading = false }
        }
    }
    LaunchedEffect(chat.userId) { refresh() }
    LaunchedEffect(chat.userId) {
        while (true) {
            delay(3000)
            if (!sending) {
                runCatching { withContext(Dispatchers.IO) { repository.loadConversation(chat.userId) } }
                    .onSuccess { messages = it; error = null }
                    .onFailure { error = it.message ?: "تعذر تحديث الرسائل" }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFFF7F7F8)).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "رجوع", tint = Ink) }
            Text(chat.displayName, color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        if (loading) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Brand) }
        else LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(12.dp), reverseLayout = false) {
            items(messages, key = { it.id }) { item ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (item.senderId == me) Arrangement.End else Arrangement.Start) {
                    Text(item.body, color = if (item.senderId == me) Color.White else Ink,
                        modifier = Modifier.padding(vertical = 4.dp).background(
                            if (item.senderId == me) Brand else Color.White, RoundedCornerShape(16.dp)
                        ).padding(horizontal = 14.dp, vertical = 10.dp))
                }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 12.dp)) }
        Row(Modifier.fillMaxWidth().background(Color.White).imePadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = draft, onValueChange = { draft = it.take(2000) }, modifier = Modifier.weight(1f),
                placeholder = { Text("اكتب رسالة نصية...") }, maxLines = 4)
            IconButton(enabled = draft.isNotBlank() && !sending, onClick = {
                val text = draft.trim()
                scope.launch {
                    sending = true
                    try {
                        withContext(Dispatchers.IO) { repository.sendMessage(chat.userId, text) }
                        draft = ""
                        refresh()
                    } catch (e: Exception) { error = e.message ?: "تعذر إرسال الرسالة" }
                    finally { sending = false }
                }
            }) { Icon(Icons.Default.Send, "إرسال", tint = Brand) }
        }
    }
}

@Composable
private fun NativePlaceholder(title: String, description: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Icon(icon, null, tint = Brand, modifier = Modifier.size(52.dp))
        Spacer(Modifier.height(14.dp))
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(8.dp))
        Text(description, fontSize = 14.sp, color = Muted, textAlign = TextAlign.Center)
    }
}


@Composable
private fun LiveBroadcastSetupScreen(
    title: String,
    onTitleChange: (String) -> Unit,
    busy: Boolean,
    error: String?,
    coverUri: Uri?,
    onCoverSelected: (Uri?) -> Unit,
    onCancel: () -> Unit,
    onStart: (LiveYuvFilterProcessor.Look, Int, Int) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.CAMERA
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var beautyPreview by remember { mutableStateOf<UyaliBeautyView?>(null) }
    var beautyCameraController by remember { mutableStateOf<Camera2Controller?>(null) }

    // Use Uyali's GPU preview pipeline so the setup sliders affect the actual
    // camera image, not just a decorative overlay. Stop it before LiveKit opens.
    DisposableEffect(Unit) {
        onDispose {
            runCatching { beautyCameraController?.stop() }
            beautyCameraController = null
            runCatching { beautyPreview?.onPause() }
            beautyPreview = null
        }
    }

    var selectedFilter by remember { mutableIntStateOf(0) }
    var skinStrength by remember { mutableIntStateOf(58) }
    var whiteStrength by remember { mutableIntStateOf(20) }
    var showFilterOptions by remember { mutableStateOf(true) }
    val coverPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> onCoverSelected(uri) }

    val filters = listOf("طبيعي", "دافئ", "وردي", "بارد", "سينمائي")
    val filterTints = listOf(
        Color.Transparent,
        Color(0x44FFB36B),
        Color(0x44FF6F9D),
        Color(0x443A9BFF),
        Color(0x550B1028)
    )
    val filterSwatches = listOf(
        Color(0xFF777777),
        Color(0xFFFFB36B),
        Color(0xFFFF6F9D),
        Color(0xFF3A9BFF),
        Color(0xFF30364A)
    )
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraGranted = granted
        cameraError = if (granted) null else "اسمح للتطبيق باستخدام الكاميرا حتى تظهر معاينتك"
    }

    LaunchedEffect(Unit) {
        if (!cameraGranted) permission.launch(android.Manifest.permission.CAMERA)
    }

    BackHandler(enabled = true) {
        if (!busy) onCancel()
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color(0xFF09090B))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onCancel, enabled = !busy) {
                Icon(Icons.Default.ArrowBack, "رجوع", tint = Color.White)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("استعداد للبث", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text("جهّز الكاميرا قبل الظهور للمتابعين", color = Color(0xFF9B9BA3), fontSize = 11.sp)
            }
            Text(
                "LIVE",
                color = Color.White,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brand)
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.sp
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 5.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            item {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF202027))
                ) {
                    if (cameraGranted) {
                        AndroidView(
                            factory = { ctx ->
                                UyaliBeautyView(ctx).apply {
                                    setGpuTextureProcessing(true)
                                    engine().setSkinDelta(skinStrength.toFloat())
                                    engine().setWhiteDelta(whiteStrength.toFloat())
                                    val controller = Camera2Controller(ctx, object : Camera2Controller.Listener {
                                        override fun onCameraError(message: String) {
                                            cameraError = message
                                        }
                                        override fun onCameraFacingChanged(front: Boolean) {
                                            setOutputMirrored(false)
                                        }
                                        override fun onCameraPreviewSizeSelected(width: Int, height: Int, rotationDegrees: Int) {
                                            setCameraBufferSize(width, height, rotationDegrees)
                                        }
                                        override fun needsAnalysisStream(): Boolean = false
                                        override fun canAcceptAnalysisFrame(): Boolean = false
                                        override fun onAnalysisImage(image: android.media.Image?, rotationDegrees: Int) = Unit
                                    })
                                    beautyPreview = this
                                    beautyCameraController = controller
                                    setCameraSurfaceListener(object : UyaliBeautyView.CameraSurfaceListener {
                                        override fun onCameraSurfaceCreated(surface: android.view.Surface, surfaceTexture: android.graphics.SurfaceTexture) {
                                            controller.setPreviewSurface(surface, surfaceTexture)
                                            cameraError = null
                                        }
                                        override fun onCameraSurfaceDestroyed() {
                                            controller.setPreviewSurface(null, null)
                                        }
                                    })
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                            update = { view ->
                                view.engine().setSkinDelta(skinStrength.toFloat())
                                view.engine().setWhiteDelta(whiteStrength.toFloat())
                                view.requestBeautyRender()
                            }
                        )
                    } else {
                        Column(
                            Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, null, tint = Color.White, modifier = Modifier.size(48.dp))
                            Text("معاينة الكاميرا", color = Color.White, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { permission.launch(android.Manifest.permission.CAMERA) }) {
                                Text("السماح باستخدام الكاميرا", color = Brand)
                            }
                        }
                    }

                    Row(
                        Modifier.align(Alignment.TopStart).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF35D07F)))
                        Text(
                            if (cameraGranted && cameraError == null) "معاينة مباشرة" else "الكاميرا غير جاهزة",
                            color = Color.White,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.Black.copy(alpha = .55f))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Text(
                        "الكاميرا الأمامية",
                        color = Color.White,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(Color.Black.copy(alpha = .55f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                    cameraError?.let {
                        Text(
                            it,
                            color = Color.White,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color(0xCC8D243B))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("الفلاتر", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(
                                "المحدد: ${filters[selectedFilter]} · كلها مجانية",
                                color = Color(0xFFAAAAAF),
                                fontSize = 11.sp
                            )
                        }
                        TextButton(onClick = { showFilterOptions = !showFilterOptions }, enabled = !busy) {
                            Text(
                                if (showFilterOptions) "إخفاء" else "عرض الكل",
                                color = Brand,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (showFilterOptions) {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            filters.forEachIndexed { index, filter ->
                                Column(
                                    Modifier
                                        .width(82.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (selectedFilter == index) Brand else Color(0xFF24242B))
                                        .border(
                                            if (selectedFilter == index) 2.dp else 1.dp,
                                            if (selectedFilter == index) Color.White else Color(0xFF393940),
                                            RoundedCornerShape(16.dp)
                                        )
                                        .clickable(enabled = !busy) { selectedFilter = index }
                                        .padding(vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Box(
                                        Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(filterSwatches[index])
                                            .border(1.dp, Color.White.copy(alpha = .5f), CircleShape)
                                    )
                                    Text(filter, color = Color.White, fontSize = 11.sp, maxLines = 1)
                                    if (selectedFilter == index) {
                                        Text("✓", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF202027))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("تجميل البشرة", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Spacer(Modifier.weight(1f))
                        Text("مجاني", color = Color(0xFF55D69E), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("تنعيم البشرة", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        Text("$skinStrength / 100", color = Brand, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = skinStrength.toFloat(),
                        onValueChange = {
                            skinStrength = it.toInt()
                            beautyPreview?.engine()?.setSkinDelta(skinStrength.toFloat())
                            beautyPreview?.requestBeautyRender()
                        },
                        valueRange = 1f..100f,
                        enabled = !busy,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Brand,
                            inactiveTrackColor = Color(0xFF4A4147)
                        )
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("تفتيح البشرة", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        Text("$whiteStrength / 100", color = Brand, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = whiteStrength.toFloat(),
                        onValueChange = {
                            whiteStrength = it.toInt()
                            beautyPreview?.engine()?.setWhiteDelta(whiteStrength.toFloat())
                            beautyPreview?.requestBeautyRender()
                        },
                        valueRange = 0f..100f,
                        enabled = !busy,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Brand,
                            inactiveTrackColor = Color(0xFF4A4147)
                        )
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { skinStrength = 0; whiteStrength = 0 }, enabled = !busy) {
                            Text("إيقاف التجميل", color = Color(0xFFCFCDD2))
                        }
                        TextButton(onClick = { skinStrength = 58; whiteStrength = 20 }, enabled = !busy) {
                            Text("إعادة الافتراضي", color = Brand)
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("غلاف البث", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(17.dp))
                            .background(Color(0xFF202027))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(Color(0xFF34343B)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (coverUri != null) {
                                AsyncImage(
                                    model = coverUri,
                                    contentDescription = "معاينة غلاف البث",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Default.Image, null, tint = Color.White, modifier = Modifier.size(30.dp))
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (coverUri == null) "أضف صورة تظهر قبل دخول البث" else "تم اختيار غلاف البث",
                                color = Color.White,
                                fontSize = 12.sp
                            )
                            TextButton(onClick = { coverPicker.launch("image/*") }, enabled = !busy) {
                                Text(if (coverUri == null) "اختيار صورة" else "تغيير الصورة", color = Brand)
                            }
                            if (coverUri != null) {
                                TextButton(onClick = { onCoverSelected(null) }, enabled = !busy) {
                                    Text("إزالة الغلاف", color = Color.LightGray)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("اسم البث", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    OutlinedTextField(
                        value = title,
                        onValueChange = onTitleChange,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("اكتب عنوان البث") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Brand,
                            unfocusedBorderColor = Color(0xFF4A4A52),
                            cursorColor = Color.White,
                            focusedLabelColor = Brand
                        )
                    )
                }
            }

            (error ?: cameraError)?.let { message ->
                item {
                    Text(message, color = Color(0xFFFF879A), fontSize = 12.sp)
                }
            }
        }

        Button(
            onClick = {
                val selectedLook = listOf(
                    LiveYuvFilterProcessor.Look.NATURAL,
                    LiveYuvFilterProcessor.Look.WARM,
                    LiveYuvFilterProcessor.Look.PINK,
                    LiveYuvFilterProcessor.Look.COOL,
                    LiveYuvFilterProcessor.Look.CINEMA
                )[selectedFilter]
                onStart(selectedLook, skinStrength, whiteStrength)
            },
            enabled = !busy && cameraGranted && title.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 11.dp)
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Brand,
                disabledContainerColor = Color(0xFF55303A)
            ),
            shape = RoundedCornerShape(18.dp)
        ) {
            if (busy) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(9.dp))
                Text("جارٍ تجهيز البث...", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            } else {
                Icon(Icons.Default.Videocam, null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(9.dp))
                Text("ابدأ البث الآن", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// Build verification trigger: live room connection error UI.
// Beauty levels are selected before broadcast and applied when the LiveKit camera track starts.

// Rebuild after WebP gift decoding fix.
 
@Composable
private fun AdminLiveTrendingDialog(repository: SupabaseRepository, onDismiss: () -> Unit) {
    var publicId by remember { mutableStateOf("") }
    var trendingNumber by remember { mutableStateOf("963") }
    var enabled by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("رفع بث إلى الترند", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("أدخل Public ID لصاحب البث ورقم الترند الثابت. الرقم لا يزيد عند دخول المشاهدين.")
                OutlinedTextField(
                    value = publicId,
                    onValueChange = { publicId = it.filter(Char::isDigit).take(12); message = null },
                    label = { Text("Public ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = trendingNumber,
                    onValueChange = { trendingNumber = it.filter(Char::isDigit).take(8); message = null },
                    label = { Text("رقم الترند الثابت") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = enabled, onClick = { enabled = true })
                    Text("تفعيل الترند")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = !enabled, onClick = { enabled = false })
                    Text("إيقاف الترند")
                }
                message?.let { Text(it, color = if (it.startsWith("تم")) Color(0xFF168B57) else Color(0xFFD32F2F)) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && publicId.isNotBlank(), onClick = {
                val id = publicId.toLongOrNull()
                val number = trendingNumber.toIntOrNull() ?: 0
                if (id == null || id <= 0L) { message = "أدخل Public ID صحيح"; return@TextButton }
                if (enabled && number <= 0) { message = "أدخل رقم ترند أكبر من صفر"; return@TextButton }
                busy = true
                message = null
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { repository.setLiveRoomTrending(id, number, enabled) }
                        message = if (enabled) "تم رفع بث الحساب $id إلى الترند بالرقم $number" else "تم إيقاف ترند بث الحساب $id"
                    } catch (e: Exception) {
                        message = e.message ?: "تعذر تنفيذ العملية"
                    } finally { busy = false }
                }
            }) { Text(if (busy) "جارٍ الحفظ..." else "حفظ") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("إغلاق") } }
    )
}
