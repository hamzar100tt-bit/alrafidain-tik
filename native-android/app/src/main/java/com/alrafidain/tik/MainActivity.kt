package com.alrafidain.tik

import android.app.Activity
import android.app.PictureInPictureParams
import android.util.Rational
import android.os.Bundle
import android.net.Uri
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import coil.compose.AsyncImage
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import io.livekit.android.LiveKit
import io.livekit.android.room.Room
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.room.participant.Participant
import io.livekit.android.room.track.VideoTrack
import io.livekit.android.room.track.Track
import io.livekit.android.util.flow
import io.livekit.android.compose.ui.VideoTrackView

private val Brand = Color(0xFFFF3157)
private val Ink = Color(0xFF17171B)
private val Muted = Color(0xFF777780)
private val Canvas = Color(0xFFF7F7F8)

private val audioLiveBackgroundUrls = listOf(
    "https://images.unsplash.com/photo-1517649763962-0c623066013b?auto=format&fit=crop&w=1200&q=85",
    "https://images.unsplash.com/photo-1519608487953-e999c86e7455?auto=format&fit=crop&w=1200&q=85",
    "https://images.unsplash.com/photo-1511512578047-dfb367046420?auto=format&fit=crop&w=1200&q=85",
    "https://images.unsplash.com/photo-1519501025264-65ba15a82390?auto=format&fit=crop&w=1200&q=85",
    "https://images.unsplash.com/photo-1500530855697-b586d89ba3ee?auto=format&fit=crop&w=1200&q=85",
    "https://images.unsplash.com/photo-1519817650390-64a93db51149?auto=format&fit=crop&w=1200&q=85"
)

private data class LiveChatMessage(val userId: String, val text: String, val displayName: String, val avatarUrl: String?)
private data class LiveGiftFlash(
    val id: String,
    val senderName: String,
    val senderAvatar: String?,
    val giftName: String,
    val giftKey: String,
    val giftEmoji: String,
    val quantity: Int,
    val diamondCost: Int
)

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
        window.decorView.systemUiVisibility =
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
            android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        setContent { NativeTheme { AlrafidainApp() } }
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
    var selected by remember { mutableIntStateOf(0) }
    var replaySignal by remember { mutableIntStateOf(0) }
    var videos by remember { mutableStateOf<List<TikVideo>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    var liveRoomExpanded by remember { mutableStateOf(false) }

    fun refreshFeed() {
        scope.launch {
            loading = true
            error = null
            try { videos = withContext(Dispatchers.IO) { repository.loadVideos() } }
            catch (e: Exception) { error = e.message ?: "تعذر تحميل الفيديوهات" }
            finally { loading = false }
        }
    }

    LaunchedEffect(Unit) { refreshFeed() }

    if (showAuth) {
        AuthScreen(
            onContinueGuest = { showAuth = false },
            onAuth = { email, password, create ->
                scope.launch {
                    loading = true
                    error = null
                    try {
                        val message = withContext(Dispatchers.IO) { repository.authenticate(email, password, create) }
                        if (repository.hasSession()) { signedIn = true; showAuth = false; selected = 0; refreshFeed() } else error = message
                    } catch (e: Exception) { error = e.message ?: "حدث خطأ" }
                    finally { loading = false }
                }
            },
            loading = loading,
            error = error
        )
        return
    }

    val labels = listOf("الرئيسية", "اكتشف", "لايف", "الرسائل", "حسابي")
    val icons = listOf(Icons.Default.Home, Icons.Default.Explore, Icons.Default.Videocam, Icons.Default.ChatBubble, Icons.Default.Person)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (showNotifications) {
            NotificationsScreen(repository, onBack = { showNotifications = false })
        } else when (selected) {
            0 -> FeedScreen(videos, loading, error, ::refreshFeed, replaySignal, repository, signedIn) { showAuth = true }
            1 -> DiscoverScreen(repository)
            2 -> LiveRoomsScreen(repository, onBack = { selected = 0 }, onStartVideoPost = { if (signedIn) selected = 5 else showAuth = true }, onRequireLogin = { showAuth = true }, onRoomExpanded = { liveRoomExpanded = it })
            3 -> if (signedIn) MessagesScreen(repository) else GuestGate { showAuth = true }
            4 -> if (signedIn) ProfileScreen(repository, onSignOut = { repository.signOut(); signedIn = false; selected = 0 }) else GuestGate { showAuth = true }
            5 -> if (signedIn) NativeCameraScreen(repository, onBack = { selected = 2 }, onUploaded = { refreshFeed(); selected = 0 }) else GuestGate { showAuth = true }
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
        } else if (selected != 0 && selected != 2 && selected != 4 && selected != 5) Row(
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
            Text("R", fontSize = 30.sp, fontWeight = FontWeight.Black, color = Color(0xFFD7A64A))
        }

        if (selected != 6 && !(selected == 2 && liveRoomExpanded)) {
            NavigationBar(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .fillMaxWidth(),
                containerColor = if (selected == 5) Color.White else Color.Transparent,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0)
            ) {
                labels.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = selected == index,
                        onClick = { selected = index },
                        icon = { Icon(icons[index], contentDescription = label) },
                        label = { Text(label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Brand,
                            selectedTextColor = Brand,
                            indicatorColor = if (selected == 5) Color(0xFFFFE7ED) else Color.White.copy(alpha = 0.16f),
                            unselectedIconColor = if (selected == 5) Muted else Color.White.copy(alpha = 0.82f),
                            unselectedTextColor = if (selected == 5) Muted else Color.White.copy(alpha = 0.82f)
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveRoomsScreen(repository: SupabaseRepository, onBack: () -> Unit, onStartVideoPost: () -> Unit, onRequireLogin: () -> Unit, onRoomExpanded: (Boolean) -> Unit) {
    var openedRoom by remember { mutableStateOf<String?>(null) }
    var openedVideoRoom by remember { mutableStateOf<String?>(null) }
    var openedVideoRoomIsHost by remember { mutableStateOf(false) }
    var openedAudioRoom by remember { mutableStateOf<String?>(null) }
    var showCreateAudioRoom by remember { mutableStateOf(false) }
    var showCreateVideoRoom by remember { mutableStateOf(false) }
    var videoRoomTitle by remember { mutableStateOf("بث الرافدين المباشر") }
    var creatingVideoRoom by remember { mutableStateOf(false) }
    var videoRoomError by remember { mutableStateOf<String?>(null) }
    var audioRoomTitle by remember { mutableStateOf("غرفة الرافدين الصوتية") }
    var selectedAudioBackground by remember { mutableIntStateOf(0) }
    var creatingAudioRoom by remember { mutableStateOf(false) }
    var audioRoomError by remember { mutableStateOf<String?>(null) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchText by remember { mutableStateOf("") }
    val liveScope = rememberCoroutineScope()
    var rooms by remember { mutableStateOf<List<LiveRoomInfo>>(emptyList()) }
    var roomsLoading by remember { mutableStateOf(true) }
    var roomsError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        try {
            rooms = withContext(Dispatchers.IO) { repository.loadLiveRooms() }
            roomsError = null
        } catch (e: Exception) {
            roomsError = e.message ?: "تعذر تحميل الغرف المباشرة"
        } finally { roomsLoading = false }
    }
    val shownRooms = rooms.filter { room -> (room.roomType == "audio" || room.roomType == "video") && room.title.contains(searchText.trim(), ignoreCase = true) }
    if (openedAudioRoom != null) {
        AudioLiveRoomScreen(repository, roomName = openedAudioRoom!!, backgroundStyle = selectedAudioBackground, onBack = { openedAudioRoom = null; onRoomExpanded(false) })
        return
    }
    if (openedVideoRoom != null) {
        VideoLiveRoomScreen(repository, roomName = openedVideoRoom!!, isHost = openedVideoRoomIsHost, onBack = { openedVideoRoom = null; openedVideoRoomIsHost = false; onRoomExpanded(false) }, onRequireLogin = onRequireLogin)
        return
    }
    if (openedRoom != null) {
        var muted by remember(openedRoom) { mutableStateOf(true) }
        Column(Modifier.fillMaxSize().background(Color(0xFF111B2B)).statusBarsPadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Box(Modifier.fillMaxSize().background(Color(0xFF17354B)))
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { openedRoom = null }) { Icon(Icons.Default.ArrowBack, "رجوع", tint = Color.White) }
                        Text(openedRoom!!, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("● 447", color = Color.White, fontSize = 13.sp)
                        IconButton(onClick = { }) { Icon(Icons.Default.MoreVert, "المزيد", tint = Color.White) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(78.dp).background(Color(0xFF704A83), CircleShape), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(42.dp))
                            }
                            Text("المضيف", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    LazyVerticalGrid(columns = GridCells.Fixed(4), modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        items(4) { seat ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(54.dp).background(Color(0xFF344E69), CircleShape), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(30.dp))
                                }
                                Text((seat + 1).toString(), color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyVerticalGrid(columns = GridCells.Fixed(4), modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        items(4) { seat ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(54.dp).background(Color(0xFF26384E), CircleShape), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Mic, null, tint = Color.White, modifier = Modifier.size(25.dp))
                                }
                                Text((seat + 5).toString(), color = Color.White, fontSize = 12.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("الدردشة", color = Color.White, fontWeight = FontWeight.Bold)
                    listOf("أحمد انضم إلى الغرفة", "نور: مساء الخير للجميع ❤️", "علي: أجواء جميلة").forEach { line ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AccountCircle, null, tint = Color(0xFFB9C8E0))
                            Text(line, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                }
            }
            Row(Modifier.fillMaxWidth().background(Color(0xFF0C101A)).navigationBarsPadding().padding(10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { }) { Icon(Icons.Default.VolumeUp, "الصوت", tint = Color.White) }
                IconButton(onClick = { muted = !muted }) { Icon(if (muted) Icons.Default.MicOff else Icons.Default.Mic, "كتم", tint = if (muted) Brand else Color.White) }
                IconButton(onClick = onRequireLogin) { Icon(Icons.Default.People, "الحضور", tint = Color.White) }
                IconButton(onClick = onRequireLogin) { Icon(Icons.Default.CardGiftcard, "هدايا", tint = Brand) }
                IconButton(onClick = { }) { Icon(Icons.Default.MoreHoriz, "المزيد", tint = Color.White) }
            }
        }
        return
    }
    if (showCreateVideoRoom) {
        Column(
            Modifier.fillMaxSize().background(Color(0xFF09070D)).statusBarsPadding()
                .navigationBarsPadding().padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (!creatingVideoRoom) showCreateVideoRoom = false }) {
                    Icon(Icons.Default.ArrowBack, "رجوع", tint = Color.White)
                }
                Spacer(Modifier.weight(1f))
                Text("إنشاء بث فيديو مباشر", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Default.Videocam, null, tint = Brand, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.height(28.dp))
            Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF5B1837), Color(0xFF182A50)))),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Videocam, null, tint = Color.White, modifier = Modifier.size(76.dp))
            }
            Spacer(Modifier.height(22.dp))
            Text("عنوان البث", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                value = videoRoomTitle, onValueChange = { videoRoomTitle = it },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                placeholder = { Text("اكتب اسم البث") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                    focusedBorderColor = Brand, unfocusedBorderColor = Color.Gray,
                    cursorColor = Color.White
                )
            )
            Spacer(Modifier.height(12.dp))
            Text("سيتم فتح غرفة الفيديو مباشرة بعد إنشائها. اسمح للكاميرا والمايك عند الطلب.",
                color = Color.LightGray, fontSize = 13.sp)
            if (videoRoomError != null) Text(videoRoomError!!, color = Color(0xFFFF879A), modifier = Modifier.padding(top = 12.dp))
            Spacer(Modifier.weight(1f))
            Button(
                enabled = !creatingVideoRoom && videoRoomTitle.isNotBlank(),
                onClick = {
                    creatingVideoRoom = true
                    videoRoomError = null
                    liveScope.launch {
                        try {
                            val roomKey = withContext(Dispatchers.IO) { repository.createLiveRoom(videoRoomTitle, "video") }
                            showCreateVideoRoom = false
                            onRoomExpanded(true)
                            openedVideoRoom = roomKey
                            openedVideoRoomIsHost = true
                        } catch (e: Exception) {
                            videoRoomError = e.message ?: "تعذر إنشاء بث الفيديو"
                        } finally { creatingVideoRoom = false }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(58.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Brand, contentColor = Color.White),
                shape = RoundedCornerShape(28.dp)
            ) {
                Text(if (creatingVideoRoom) "جارٍ إنشاء البث..." else "ابدأ بث الفيديو الآن", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = { if (!creatingVideoRoom) showCreateVideoRoom = false }) {
                Text("إلغاء", color = Color.LightGray)
            }
        }
        return
    }
    if (showCreateAudioRoom) {
            val backgrounds = listOf("ملعب كرة القدم", "خلفية زرقاء", "غرفة ألعاب", "مدينة ليلية", "شاطئ الغروب", "مسجد ليلي")
            val backgroundIcons = listOf("⚽", "🌊", "🎮", "🌃", "🌅", "🕌")
            val backgroundBrushes = listOf(
                listOf(Color(0xFF062C58), Color(0xFF087C9B), Color(0xFF164A32)),
                listOf(Color(0xFF0066CC), Color(0xFF123A9C), Color(0xFF061B4A)),
                listOf(Color(0xFF35105D), Color(0xFF711D86), Color(0xFF120D2B)),
                listOf(Color(0xFF071B3D), Color(0xFF183C66), Color(0xFF030A19)),
                listOf(Color(0xFFFFA45B), Color(0xFFB84F73), Color(0xFF253C70)),
                listOf(Color(0xFF102A53), Color(0xFF28517A), Color(0xFF08192E))
            )
            Column(
                Modifier.fillMaxSize().background(Color(0xFF050817)).statusBarsPadding()
                    .navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (!creatingAudioRoom) showCreateAudioRoom = false }) {
                        Icon(Icons.Default.ArrowBack, "رجوع", tint = Color.White)
                    }
                    Spacer(Modifier.weight(1f))
                    Text("إنشاء بث صوتي مباشر", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Default.Mic, null, tint = Color(0xFF31C8FF), modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.height(12.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF102C50), Color(0xFF071426))))
                    .border(1.dp, Color(0xFF168BD1), RoundedCornerShape(22.dp)).padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(64.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFF7C36E8), Color(0xFF11B8E8)))), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(38.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("مضيف البث", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("غرفتك الصوتية • 8 مقاعد للمايك", color = Color(0xFFB7C9E2), fontSize = 12.sp)
                        }
                        Icon(Icons.Default.Verified, null, tint = Color(0xFF29B6F6))
                    }
                }
                Spacer(Modifier.height(14.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF0A1B31)).border(1.dp, Color(0xFF176B9E), RoundedCornerShape(22.dp)).padding(14.dp)) {
                    Text("عنوان البث", color = Color.White, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = audioRoomTitle, onValueChange = { audioRoomTitle = it }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("اكتب اسم الغرفة") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF24B9F4), unfocusedBorderColor = Color(0xFF385878),
                            focusedLabelColor = Color(0xFF70D7FF), unfocusedLabelColor = Color(0xFFB5C5D8),
                            cursorColor = Color.White
                        )
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("اختر خلفية البث", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                    Text("الخلفية المختارة تظهر داخل غرفة البث", color = Color(0xFFB7C9E2), fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.fillMaxWidth().height(300.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        items(backgrounds.size) { index ->
                            val chosen = selectedAudioBackground == index
                            Column(
                                Modifier.fillMaxWidth().height(132.dp).clip(RoundedCornerShape(16.dp))
                                    .background(Brush.verticalGradient(backgroundBrushes[index]))
                                    .border(if (chosen) 3.dp else 1.dp, if (chosen) Color(0xFFE43DFF) else Color(0xFF287EB2), RoundedCornerShape(16.dp))
                                    .clickable { selectedAudioBackground = index }.padding(11.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                AsyncImage(
                                    model = audioLiveBackgroundUrls[index],
                                    contentDescription = backgrounds[index],
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(10.dp))
                                )
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(backgrounds[index], color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                    if (chosen) Icon(Icons.Default.CheckCircle, "محدد", tint = Color.White, modifier = Modifier.size(23.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("إعدادات الغرفة", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("عدد مقاعد المايك", color = Color.White)
                        Text("8 مقاعد", color = Color(0xFF6BD5FF), fontWeight = FontWeight.Bold)
                    }
                    if (audioRoomError != null) Text(audioRoomError!!, color = Color(0xFFFF7B91))
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    enabled = !creatingAudioRoom && audioRoomTitle.isNotBlank(),
                    onClick = {
                        creatingAudioRoom = true
                        audioRoomError = null
                        liveScope.launch {
                            try {
                                val roomKey = withContext(Dispatchers.IO) { repository.createLiveRoom(audioRoomTitle, "audio") }
                                showCreateAudioRoom = false
                                onRoomExpanded(true)
                                openedAudioRoom = roomKey
                            } catch (e: Exception) {
                                audioRoomError = e.message ?: "تعذر إنشاء الغرفة الصوتية"
                            } finally { creatingAudioRoom = false }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B24E8), contentColor = Color.White),
                    shape = RoundedCornerShape(30.dp)
                ) {
                    Text(if (creatingAudioRoom) "جارٍ بدء البث..." else "بدء البث الآن  ◉", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                }
                TextButton(onClick = { if (!creatingAudioRoom) showCreateAudioRoom = false }) {
                    Text("إلغاء", color = Color(0xFFB9C9E0))
                }
            }
        return
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF09070D)).statusBarsPadding().padding(bottom = 78.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "رجوع إلى الرئيسية", tint = Color.White, modifier = Modifier.size(27.dp))
            }
            Spacer(Modifier.weight(1f))
            Text("البث المباشر", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { searchOpen = !searchOpen }) { Icon(Icons.Default.Search, "بحث عن غرفة", tint = Color.White) }
        }
        if (searchOpen) {
            OutlinedTextField(value = searchText, onValueChange = { searchText = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                singleLine = true, placeholder = { Text("اكتب اسم الغرفة") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = { IconButton(onClick = { searchText = "" }) { Icon(Icons.Default.Close, "مسح") } })
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp).clip(RoundedCornerShape(26.dp))
            .background(Color(0xFF211D29)).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Videocam, null, tint = Brand, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text("غرف البث المباشر", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Spacer(Modifier.weight(1f))
            Text("${shownRooms.size} غرفة", color = Color(0xFFC9B5D4), fontSize = 12.sp)
        }
        Text("غرف مباشرة الآن", color = Color(0xFFFFC04D), modifier = Modifier.padding(18.dp))
        when {
            roomsLoading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Brand) }
            roomsError != null -> Column(Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(roomsError!!, color = Color.White)
                TextButton(onClick = { liveScope.launch { roomsLoading = true; try { rooms = withContext(Dispatchers.IO) { repository.loadLiveRooms() }; roomsError = null } catch (e: Exception) { roomsError = e.message } finally { roomsLoading = false } } }) { Text("إعادة المحاولة", color = Color.White) }
            }
            shownRooms.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("ماكو غرف مباشرة حالياً", color = Color.LightGray)
            }
            else -> LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(shownRooms.size) { i ->
                    val room = shownRooms[i]
                    Column(Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFF251B2B))
                        .clickable { if (room.roomType == "video") { openedVideoRoom = room.roomKey; openedVideoRoomIsHost = false } else openedAudioRoom = room.roomKey }) {
                        Box(Modifier.fillMaxWidth().height(130.dp)
                            .background(listOf(Color(0xFF573C67), Color(0xFF17456A), Color(0xFF70483E))[i % 3], RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                            Icon(if (room.roomType == "video") Icons.Default.Videocam else Icons.Default.Groups, null, tint = Color.White, modifier = Modifier.size(54.dp))
                            Text("LIVE", color = Color.White, modifier = Modifier.align(Alignment.TopEnd).padding(7.dp).clip(RoundedCornerShape(8.dp)).background(Brand).padding(6.dp), fontSize = 11.sp)
                        }
                        Text(room.title, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(8.dp))
                        Text("المضيف: ${room.ownerName}", color = Color.LightGray, fontSize = 11.sp, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { showCreateVideoRoom = true }, modifier = Modifier.weight(1f).height(54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Brand), shape = RoundedCornerShape(28.dp)) {
                Icon(Icons.Default.Videocam, null)
                Spacer(Modifier.width(6.dp))
                Text("بث فيديو", maxLines = 1, fontWeight = FontWeight.Bold)
            }
            Button(onClick = { showCreateAudioRoom = true }, modifier = Modifier.weight(1f).height(54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9226C5)), shape = RoundedCornerShape(28.dp)) {
                Icon(Icons.Default.Headphones, null)
                Spacer(Modifier.width(6.dp))
                Text("بث صوتي", maxLines = 1, fontWeight = FontWeight.Bold)
            }
        }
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
    var myChatProfile by remember { mutableStateOf<SupabaseRepository.DiscoverProfile?>(null) }
    var selectedChatUserId by remember { mutableStateOf<String?>(null) }
    var selectedModerationUserId by remember { mutableStateOf<String?>(null) }
    var moderationBusy by remember { mutableStateOf(false) }
    var moderationMessage by remember { mutableStateOf<String?>(null) }
    var giftsOpen by remember { mutableStateOf(false) }
    var quickGift by remember { mutableStateOf(false) }
    var selectedGiftReceiverId by remember { mutableStateOf<String?>(null) }
    var giftCatalog by remember { mutableStateOf<List<LiveGiftItem>>(emptyList()) }
    var giftCategory by remember { mutableStateOf("الكل") }
    var selectedGiftKey by remember { mutableStateOf("rose") }
    var giftBalance by remember { mutableStateOf(0L) }
    var giftQuantity by remember { mutableStateOf(1) }
    var giftShopLoading by remember { mutableStateOf(false) }
    var giftSendError by remember { mutableStateOf<String?>(null) }
    var giftFlash by remember { mutableStateOf<LiveGiftFlash?>(null) }
    var giftQueue by remember { mutableStateOf<List<LiveGiftFlash>>(emptyList()) }
    var giftHistoryOpen by remember { mutableStateOf(false) }
    var giftHistory by remember { mutableStateOf<List<String>>(emptyList()) }
    var giftBusy by remember { mutableStateOf(false) }
    var chatComposerOpen by remember { mutableStateOf(false) }
    var showAudioControls by remember { mutableStateOf(false) }
    var audioEffectsOpen by remember { mutableStateOf(false) }
    var inviteOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var liked by remember { mutableStateOf(false) }
    var isFollowingHost by remember { mutableStateOf(false) }
    var followHostBusy by remember { mutableStateOf(false) }

    fun enqueueGiftFlash(flash: LiveGiftFlash) {
        if (giftFlash == null) giftFlash = flash
        else giftQueue = (giftQueue + flash).takeLast(12)
    }

    fun openGiftShop(quick: Boolean) {
        quickGift = quick
        giftsOpen = true
        giftCategory = "الكل"
        giftSendError = null
        giftShopLoading = true
        scope.launch {
            try {
                val loaded = withContext(Dispatchers.IO) { repository.loadLiveGiftCatalog() }
                val balance = withContext(Dispatchers.IO) { repository.loadWalletDiamondBalance() }
                giftCatalog = loaded
                giftBalance = balance
                selectedGiftKey = loaded.firstOrNull { it.key == (if (quick) "rose" else selectedGiftKey) }?.key
                    ?: loaded.firstOrNull()?.key.orEmpty()
            } catch (e: Exception) {
                giftSendError = e.message ?: "تعذر تحميل متجر الهدايا"
            } finally {
                giftShopLoading = false
            }
        }
    }

    LaunchedEffect(giftFlash?.id) {
        val shownId = giftFlash?.id ?: return@LaunchedEffect
        delay(5200)
        if (giftFlash?.id == shownId) {
            val nextGift = giftQueue.firstOrNull()
            giftQueue = if (nextGift == null) emptyList() else giftQueue.drop(1)
            giftFlash = nextGift
        }
    }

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
                is RoomEvent.ParticipantConnected, is RoomEvent.ParticipantDisconnected,
                is RoomEvent.TrackMuted, is RoomEvent.TrackUnmuted -> refreshSeats()
                is RoomEvent.ActiveSpeakersChanged -> {
                    activeSpeakers = e.speakers.mapNotNull { it.identity?.value }.toSet()
                    refreshSeats()
                }
                is RoomEvent.DataReceived -> {
                    if (e.topic == "rafidain.live.gift") {
                        val payload = runCatching { org.json.JSONObject(e.data.toString(Charsets.UTF_8)) }.getOrNull()
                        if (payload?.optString("type") == "live_gift") {
                            enqueueGiftFlash(LiveGiftFlash(
                                id = payload.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                                senderName = payload.optString("sender_name").ifBlank { "مستخدم الرافدين" },
                                senderAvatar = payload.optString("sender_avatar").takeIf { it.isNotBlank() },
                                giftName = payload.optString("gift_name").ifBlank { "هدية" },
                                giftKey = payload.optString("gift_key"),
                                giftEmoji = payload.optString("gift_emoji").ifBlank { "🎁" },
                                quantity = payload.optInt("quantity", 1).coerceIn(1, 20),
                                diamondCost = payload.optInt("diamond_cost", 0).coerceAtLeast(0)
                            ))
                        }
                    }
                }
                else -> Unit
            }
        }
    }
    LaunchedEffect(roomName, connected) {
        if (connected) {
            while (true) {
                try {
                    val latest = withContext(Dispatchers.IO) { repository.loadLiveChatMessages(roomName) }
                    chat = latest.map { LiveChatMessage(it.userId, it.body, it.displayName, it.avatarUrl) }
                } catch (_: Exception) { }
                delay(2500)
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
                IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Close, "الخروج من البث", tint = Color.White, modifier = Modifier.size(23.dp))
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
                Column(Modifier.weight(1f).padding(start = 8.dp), horizontalAlignment = Alignment.End) {
                    Text(host?.ownerName ?: "صاحب البث", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                    Text("ID: ${host?.ownerId?.take(12) ?: "—"}", color = Color.White.copy(alpha = .8f), fontSize = 9.sp, maxLines = 1)
                    Text(if (connected) "● بث مباشر" else status, color = Color.White.copy(alpha = .9f), fontSize = 9.sp)
                }
                Spacer(Modifier.width(7.dp))
                Box(Modifier.size(36.dp).clip(CircleShape).background(Color(0xFF244F7D)), contentAlignment = Alignment.Center) {
                    val avatar = host?.ownerAvatar
                    if (!avatar.isNullOrBlank()) AsyncImage(model = avatar, contentDescription = "صورة صاحب البث", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    else Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(23.dp))
                }
            }
            // Room counters and participant avatars.
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clip(RoundedCornerShape(20.dp))
                    .background(Color(0x55304F7A)).clickable { viewersDialog = true }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Icon(Icons.Default.Visibility, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Text(" $viewerCount", color = Color.White, fontSize = 13.sp)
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
                    chat.takeLast(5).forEach { message ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(29.dp).clip(CircleShape).background(Color(0xFFD2E7F8))
                                .clickable { if (message.userId.isNotBlank()) selectedChatUserId = message.userId },
                                contentAlignment = Alignment.Center) {
                                if (!message.avatarUrl.isNullOrBlank()) AsyncImage(
                                    model = message.avatarUrl, contentDescription = message.displayName,
                                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
                                ) else Icon(Icons.Default.AccountCircle, null, tint = Color(0xFF176B78))
                            }
                            Column(Modifier.padding(start = 7.dp).clip(RoundedCornerShape(15.dp))
                                .background(Color(0x55304F7A)).clickable {
                                    if (message.userId.isNotBlank()) selectedChatUserId = message.userId
                                }.padding(horizontal = 11.dp, vertical = 6.dp)) {
                                Text(message.displayName, color = Color(0xFF9FE8FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                Text("🎁", fontSize = 27.sp, modifier = Modifier.clickable { openGiftShop(false) }.padding(horizontal = 7.dp, vertical = 5.dp))
                Text("🌹", fontSize = 26.sp, modifier = Modifier.clickable { openGiftShop(true) }.padding(horizontal = 7.dp, vertical = 5.dp))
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
                                    .map { LiveChatMessage(it.userId, it.body, it.displayName, it.avatarUrl) }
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
        giftFlash?.let { GiftCelebrationOverlay(it, host?.ownerName.orEmpty()) }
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
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { if (!giftBusy) giftsOpen = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            fun matchesGiftCategory(gift: LiveGiftItem, category: String): Boolean {
                if (gift.coinCost !in 1..10000) return false
                return when (category) {
                    "خفيفة" -> gift.coinCost <= 100
                    "حيوانات" -> gift.key in setOf("giraffe", "horse", "eagle", "tiger", "lion", "golden_lion", "phoenix", "dragon")
                    "ملكية" -> gift.key in setOf("crown", "sports_car", "rocket", "castle", "galaxy")
                    "أسطورية" -> gift.coinCost >= 2000
                    else -> true
                }
            }
            val visibleGiftCatalog = giftCatalog.filter { matchesGiftCategory(it, giftCategory) }
            val selectedGift = giftCatalog.firstOrNull { it.key == selectedGiftKey && it.coinCost in 1..10000 }
            val totalCost = (selectedGift?.coinCost ?: 0) * giftQuantity
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF171B2B), Color(0xFF090D18))))
                    .border(1.dp, Color(0xFF8C69C7), RoundedCornerShape(26.dp))
                    .padding(15.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("متجر هدايا الرافدين", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
                        Text("اختَر هديتك وخلي دعمك يظهر بالبث", color = Color(0xFFB8BED0), fontSize = 11.sp)
                    }
                    TextButton(onClick = { if (!giftBusy) giftsOpen = false }) {
                        Text("إغلاق", color = Color(0xFFFF7692))
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF28243B)).padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("💎", fontSize = 20.sp)
                    Text(" رصيد الماسات", color = Color(0xFFD4D8E7), fontSize = 12.sp)
                    Spacer(Modifier.weight(1f))
                    Text(giftBalance.toString(), color = Color(0xFFFFD98D), fontWeight = FontWeight.Black, fontSize = 16.sp)
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    listOf("الكل", "خفيفة", "حيوانات", "ملكية", "أسطورية").forEach { category ->
                        FilterChip(
                            selected = giftCategory == category,
                            onClick = {
                                giftCategory = category
                                val first = giftCatalog.firstOrNull { matchesGiftCategory(it, category) }
                                if (first != null && visibleGiftCatalog.none { it.key == selectedGiftKey }) {
                                    selectedGiftKey = first.key
                                    giftQuantity = 1
                                }
                            },
                            label = { Text(category, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = Color(0xFF8B48C6),
                                selectedLabelColor = Color.White,
                                containerColor = Color(0xFF242A3C),
                                labelColor = Color.White
                            )
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (giftShopLoading) {
                    Box(Modifier.fillMaxWidth().height(280.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFFBE71FF))
                    }
                } else if (giftCatalog.isEmpty()) {
                    Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        Text(giftSendError ?: "ماكو هدايا متاحة حالياً", color = Color.White)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 330.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(visibleGiftCatalog.size) { index ->
                            val gift = visibleGiftCatalog[index]
                            val chosen = gift.key == selectedGiftKey
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
                                    .background(if (chosen) Color(0xFF352344) else Color(0xFF202536))
                                    .border(1.5.dp, if (chosen) Color(0xFFFFC46D) else Color(0xFF343B50), RoundedCornerShape(15.dp))
                                    .clickable {
                                        selectedGiftKey = gift.key
                                        giftSendError = null
                                        giftQuantity = 1
                                    }
                                    .padding(vertical = 9.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(gift.emoji, fontSize = 34.sp)
                                Text(gift.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("💎", fontSize = 12.sp)
                                    Spacer(Modifier.width(3.dp))
                                    Text(gift.coinCost.toString(), color = Color(0xFFFFD98D), fontSize = 12.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(11.dp))
                    if (selectedGift != null) {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
                                .background(Color(0xFF242A3C)).padding(horizontal = 10.dp, vertical = 9.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${selectedGift.emoji} ${selectedGift.name}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Spacer(Modifier.weight(1f))
                                Text("💎 ${selectedGift.coinCost} للهدية", color = Color(0xFFFFD98D), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                            Spacer(Modifier.height(7.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(1, 5, 10, 20).forEach { amount ->
                                    FilterChip(
                                        selected = giftQuantity == amount,
                                        onClick = { if (!giftBusy) giftQuantity = amount },
                                        enabled = !giftBusy,
                                        label = { Text("×$amount", fontWeight = FontWeight.Bold) },
                                        modifier = Modifier.weight(1f),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFFFB84D),
                                            selectedLabelColor = Color(0xFF281900),
                                            containerColor = Color(0xFF323A50),
                                            labelColor = Color.White
                                        )
                                    )
                                }
                            }
                            Text("الإجمالي: 💎 $totalCost ماسة", color = Color(0xFFFFD98D), fontWeight = FontWeight.Black,
                                modifier = Modifier.align(Alignment.End).padding(top = 5.dp), fontSize = 13.sp)
                        }
                    }
                    if (giftSendError != null) {
                        Text(giftSendError!!, color = Color(0xFFFF9BAE), fontSize = 11.sp, modifier = Modifier.padding(top = 7.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        enabled = !giftBusy && !giftShopLoading && selectedGift != null &&
                            totalCost > 0 && giftBalance >= totalCost && host?.ownerId != null &&
                            host?.ownerId != repository.currentUserId(),
                        onClick = {
                            val gift = selectedGift ?: return@Button
                            val receiverId = host?.ownerId ?: return@Button
                            giftBusy = true
                            giftSendError = null
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        repository.sendLiveGift(roomName, receiverId, gift.key, giftQuantity)
                                    }
                                    val sender = viewerProfiles.firstOrNull { it.id == repository.currentUserId() }
                                    val flash = LiveGiftFlash(
                                        id = java.util.UUID.randomUUID().toString(),
                                        senderName = sender?.displayName?.takeIf { it.isNotBlank() } ?: sender?.username?.takeIf { it.isNotBlank() } ?: "مستخدم الرافدين",
                                        senderAvatar = sender?.avatarUrl,
                                        giftName = gift.name,
                                        giftKey = gift.key,
                                        giftEmoji = gift.emoji,
                                        quantity = giftQuantity,
                                        diamondCost = totalCost
                                    )
                                    enqueueGiftFlash(flash)
                                    val notice = org.json.JSONObject()
                                        .put("type", "live_gift")
                                        .put("id", flash.id)
                                        .put("sender_name", flash.senderName)
                                        .put("sender_avatar", flash.senderAvatar ?: "")
                                        .put("gift_name", flash.giftName)
                                        .put("gift_key", flash.giftKey)
                                        .put("gift_emoji", flash.giftEmoji)
                                        .put("quantity", flash.quantity)
                                        .put("diamond_cost", flash.diamondCost)
                                    room.localParticipant.publishData(
                                        notice.toString().toByteArray(Charsets.UTF_8),
                                        topic = "rafidain.live.gift"
                                    ).exceptionOrNull()?.let { error = "تم إرسال الهدية، لكن تعذر بث التأثير فورياً." }
                                    giftBalance = withContext(Dispatchers.IO) { repository.loadWalletDiamondBalance() }
                                    giftsOpen = false
                                } catch (e: Exception) {
                                    giftSendError = e.message ?: "تعذر إرسال الهدية"
                                } finally {
                                    giftBusy = false
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF315F), disabledContainerColor = Color(0xFF55515E))
                    ) {
                        if (giftBusy) CircularProgressIndicator(Modifier.size(19.dp), strokeWidth = 2.dp, color = Color.White)
                        else {
                            Text("إرسال الهدية", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
                            Spacer(Modifier.width(8.dp))
                            Text("💎 $totalCost", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (selectedGift != null && giftBalance < totalCost) {
                        Text("رصيدك أقل من قيمة الهدية. تحتاج ${totalCost - giftBalance} ماسة إضافية.", color = Color(0xFFFFA1B3), fontSize = 11.sp, modifier = Modifier.padding(top = 7.dp))
                    } else if (host?.ownerId == repository.currentUserId()) {
                        Text("أنت صاحب البث؛ ما تگدر ترسل هدية لنفسك.", color = Color(0xFFFFA1B3), fontSize = 11.sp, modifier = Modifier.padding(top = 7.dp))
                    }
                }
            }
        }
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
private fun VideoLiveRoomScreen(
    repository: SupabaseRepository,
    roomName: String,
    isHost: Boolean,
    onBack: () -> Unit,
    onRequireLogin: () -> Unit
) {
    val context = LocalContext.current
    val liveRoom = remember(roomName) { LiveKit.create(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var cameraEnabled by remember(roomName) { mutableStateOf(false) }
    var micEnabled by remember(roomName) { mutableStateOf(false) }
    var connectionState by remember(roomName) { mutableStateOf("جارٍ الاتصال بالغرفة...") }
    var connectionError by remember(roomName) { mutableStateOf<String?>(null) }
    var connected by remember(roomName) { mutableStateOf(false) }
    var credentials by remember(roomName) { mutableStateOf<LiveKitCredentials?>(null) }
    var remoteVideoTrack by remember(roomName) { mutableStateOf<VideoTrack?>(null) }
    var localVideoTrack by remember(roomName) { mutableStateOf<VideoTrack?>(null) }
    var permissionPurpose by remember(roomName) { mutableStateOf("startup") }
    var showChat by remember(roomName) { mutableStateOf(true) }
    var videoExpanded by remember(roomName) { mutableStateOf(false) }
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
                            localVideoTrack = liveRoom.localParticipant.getTrackPublication(Track.Source.CAMERA)?.track as? VideoTrack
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
                            localVideoTrack = if (cameraEnabled) liveRoom.localParticipant.getTrackPublication(Track.Source.CAMERA)?.track as? VideoTrack else null
                            if (next) CameraCrashDiagnostics.complete(context, "manual_camera_enable")
                        }
                        else connectionError = "اسمح للتطبيق باستخدام الكاميرا."
                    }
                    "mic" -> {
                        if (audioGranted) micEnabled = liveRoom.localParticipant.setMicrophoneEnabled(!micEnabled)
                        else connectionError = "اسمح للتطبيق باستخدام المايك."
                    }
                }
            } catch (e: Exception) {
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
                    if (track is VideoTrack) remoteVideoTrack = track
                }
                is RoomEvent.TrackUnsubscribed -> {
                    if (event.track == remoteVideoTrack) remoteVideoTrack = null
                }
                else -> Unit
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
            connected = true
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
    var message by remember(roomName) { mutableStateOf("") }
    var chatItems by remember(roomName) { mutableStateOf<List<LiveChatMessage>>(emptyList()) }
    var chatError by remember(roomName) { mutableStateOf<String?>(null) }
    var sendingChat by remember(roomName) { mutableStateOf(false) }
    var chatRefreshKey by remember(roomName) { mutableStateOf(0) }
    var showMenu by remember(roomName) { mutableStateOf(false) }
    var showReportDialog by remember(roomName) { mutableStateOf(false) }
    LaunchedEffect(roomName, connected, chatRefreshKey, showChat) {
        if (connected && showChat) {
            while (true) {
                try {
                    chatItems = withContext(Dispatchers.IO) { repository.loadLiveChatMessages(roomName).map { LiveChatMessage(it.userId, it.body, it.displayName, it.avatarUrl) } }
                    chatError = null
                } catch (e: Exception) { chatError = e.message ?: "تعذر تحميل التعليقات" }
                kotlinx.coroutines.delay(5000)
            }
        }
    }
    if (showReportDialog) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("الإبلاغ عن الغرفة") },
            text = { Text("ميزة إرسال البلاغات إلى الإدارة غير مربوطة حالياً. الغرفة: $roomName") },
            confirmButton = { TextButton(onClick = { showReportDialog = false }) { Text("حسناً") } }
        )
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF26141A)).statusBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(104.dp).background(Color(0xFF3B202B))) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Default.Close, "إغلاق", tint = Color.White) }
                IconButton(onClick = { videoExpanded = !videoExpanded }) { Icon(Icons.Default.Fullscreen, if (videoExpanded) "تصغير الفيديو" else "تكبير الفيديو", tint = Color.White) }
                IconButton(onClick = { chatRefreshKey++ }) { Icon(Icons.Default.Refresh, "تحديث التعليقات", tint = Color.White) }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(roomName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(if (connected) "● متصل بالبث" else connectionState, color = if (connected) Color(0xFF62E6B2) else Color.LightGray, fontSize = 12.sp)
                }
                IconButton(onClick = { showMenu = true }) { Icon(Icons.Default.MoreVert, "المزيد", tint = Color.White) }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(text = { Text("الإبلاغ عن الغرفة") }, onClick = { showMenu = false; showReportDialog = true })
                    DropdownMenuItem(text = { Text("مشاركة") }, onClick = { showMenu = false; val shareIntent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "تعال إلى غرفة البث: $roomName") }; context.startActivity(Intent.createChooser(shareIntent, "مشاركة غرفة البث")) })
                }
            }
            // لا نعرض عدد مشاهدين أو صور حضور وهمية؛ تُضاف عند ربط بيانات الحضور الفعلية.
        }
        Column(Modifier.weight(1f).fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().height(if (videoExpanded) 560.dp else 390.dp).background(Color(0xFF25171F))) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    (1..2).forEach { seat ->
                        Box(Modifier.weight(1f).fillMaxWidth().padding(1.dp)
                            .background(Color(0xFF402B35)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Chair, null, tint = Color(0xFFC18A52), modifier = Modifier.size(48.dp))
                            Text(seat.toString(), color = Color.LightGray, modifier = Modifier.align(Alignment.TopEnd).padding(6.dp))
                            Icon(Icons.Default.Mic, null, tint = Color(0xFF25D0C4), modifier = Modifier.align(Alignment.TopStart).padding(7.dp).size(18.dp))
                        }
                    }
                }
                Box(Modifier.weight(2f).fillMaxHeight().padding(1.dp).background(Color(0xFF60414A)), contentAlignment = Alignment.Center) {
                    LiveKitRemoteVideo(if (isHost && cameraEnabled) localVideoTrack else remoteVideoTrack, Modifier.fillMaxSize())
                    Text(
                        if (cameraEnabled) "الكاميرا مفعّلة" else "عرض البث",
                        color = Color.White,
                        fontSize = 12.sp,
                        modifier = Modifier.align(Alignment.BottomCenter)
                            .padding(8.dp)
                            .background(Color.Black.copy(alpha = .45f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.align(Alignment.BottomStart).padding(8.dp))
                }
            }
            Row(Modifier.fillMaxWidth().height(92.dp).background(Color(0xFF25171F))) {
                listOf("Host", "4", "3").forEachIndexed { index, label ->
                    Box(Modifier.weight(1f).fillMaxHeight().padding(1.dp).background(Color(0xFF382630)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(38.dp))
                        Text(label, color = if (index == 0) Color.Cyan else Color.White,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp)
                                .background(Color.Black.copy(alpha = .35f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp),
                            fontSize = 12.sp)
                        Icon(Icons.Default.Add, null, tint = Color.White, modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp).size(17.dp))
                    }
                }
            }
            if (showChat) {
                Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).imePadding()) {
                    Spacer(Modifier.weight(1f))
                    chatItems.takeLast(4).forEach { item ->
                        Row(Modifier.padding(top = 6.dp).clip(RoundedCornerShape(18.dp))
                            .background(Color.Black.copy(alpha = .28f)).padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AccountCircle, null, tint = Color.LightGray, modifier = Modifier.size(24.dp))
                            Text("${item.displayName}: ${item.text}", color = Color.White, fontSize = 13.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 7.dp))
                        }
                    }
                    chatError?.let { Text(it, color = Color(0xFFFFA8B8), fontSize = 11.sp) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = message, onValueChange = { message = it }, modifier = Modifier.weight(1f),
                            singleLine = true, placeholder = { Text("اكتب تعليقاً...") })
                        IconButton(enabled = message.isNotBlank() && !sendingChat, onClick = {
                            val text = message.trim()
                            scope.launch {
                                sendingChat = true
                                try {
                                    withContext(Dispatchers.IO) { repository.sendLiveChatMessage(roomName, text) }
                                    chatItems = withContext(Dispatchers.IO) { repository.loadLiveChatMessages(roomName).map { LiveChatMessage(it.userId, it.body, it.displayName, it.avatarUrl) } }
                                    message = ""
                                    chatError = null
                                } catch (e: Exception) { chatError = e.message ?: "تعذر إرسال التعليق" }
                                finally { sendingChat = false }
                            }
                        }) { Icon(Icons.Default.Send, "إرسال", tint = if (message.isBlank()) Color.Gray else Color.White) }
                    }
                }
            }
        }
        if (connectionError != null) Text(connectionError!!, color = Color(0xFFFFA8B8), fontSize = 12.sp, modifier = Modifier.fillMaxWidth().background(Color(0xFF100C13)).padding(horizontal = 12.dp, vertical = 5.dp))
        Row(Modifier.fillMaxWidth().background(Color(0xFF100C13)).navigationBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onRequireLogin) { Icon(Icons.Default.CardGiftcard, "هدايا", tint = Color(0xFFFF3D70)) }
            IconButton(onClick = { if (!connected) connectionError = "انتظر اتصال الغرفة أولاً" else if (credentials?.role == "viewer") connectionError = "أنت مشاهد حالياً؛ المضيف يمنحك صلاحية الكاميرا" else { permissionPurpose = "camera"; permissionLauncher.launch(arrayOf(android.Manifest.permission.CAMERA)) } }) { Icon(if (cameraEnabled) Icons.Default.Videocam else Icons.Default.VideocamOff, "الكاميرا", tint = Color.White) }
            IconButton(onClick = { if (!connected) connectionError = "انتظر اتصال الغرفة أولاً" else if (credentials?.role == "viewer") connectionError = "أنت مشاهد حالياً؛ المضيف يمنحك صلاحية المايك" else { permissionPurpose = "mic"; permissionLauncher.launch(arrayOf(android.Manifest.permission.RECORD_AUDIO)) } }) { Icon(if (micEnabled) Icons.Default.Mic else Icons.Default.MicOff, "المايك", tint = if (micEnabled) Color.Cyan else Color.White) }
            TextButton(onClick = onRequireLogin) { Text("الانضمام ✋", color = Color.White) }
            IconButton(onClick = { showChat = !showChat }) { Icon(Icons.Default.Chat, "التعليقات", tint = Color.White) }
        }
    }
}

@Composable
private fun LiveKitRemoteVideo(track: VideoTrack?, modifier: Modifier = Modifier) {
    if (track != null) {
        VideoTrackView(videoTrack = track, modifier = modifier)
    } else {
        Box(modifier, contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Person, null, tint = Color.White.copy(alpha = .8f), modifier = Modifier.size(72.dp))
            Text("بانتظار فيديو المضيف...", color = Color.White,
                modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp))
        }
    }
}

@Composable
private fun PublicCommentProfileScreen(repository: SupabaseRepository, userId: String, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var profile by remember(userId) { mutableStateOf<SupabaseRepository.DiscoverProfile?>(null) }
    var stats by remember(userId) { mutableStateOf<TikProfileStats?>(null) }
    var following by remember(userId) { mutableStateOf(false) }
    var loading by remember(userId) { mutableStateOf(true) }
    var followBusy by remember(userId) { mutableStateOf(false) }
    var error by remember(userId) { mutableStateOf<String?>(null) }
    LaunchedEffect(userId) {
        try {
            val result = withContext(Dispatchers.IO) {
                Triple(repository.loadPublicProfile(userId), repository.loadPublicProfileStats(userId), repository.isFollowing(userId))
            }
            profile = result.first
            stats = result.second
            following = result.third
        } catch (e: Exception) { error = e.message ?: "تعذر تحميل الحساب" }
        finally { loading = false }
    }
    Column(Modifier.fillMaxWidth().fillMaxHeight(0.90f)
        .clip(RoundedCornerShape(topStart = 25.dp, topEnd = 25.dp)).background(Color.White)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("الملف الشخصي", color = Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = onBack) { Icon(Icons.Default.Close, "إغلاق", tint = Ink) }
        }
        if (loading) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Brand)
        } else if (error != null) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(error!!, color = Muted)
        } else {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.padding(top = 35.dp).fillMaxWidth().height(110.dp)
                        .background(Brush.verticalGradient(listOf(Color(0xFF281047), Color(0xFF080D24)))))
                    val avatar = profile?.avatarUrl
                    if (!avatar.isNullOrBlank()) AsyncImage(
                        model = avatar, contentDescription = profile?.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(112.dp).clip(CircleShape).border(4.dp, Color.White, CircleShape)
                    ) else Box(Modifier.size(112.dp).clip(CircleShape).background(Brand), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Person, null, tint = Color.White, modifier = Modifier.size(58.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(profile?.displayName.orEmpty(), color = Ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                Text("@${profile?.username.orEmpty()}", color = Muted, fontSize = 14.sp,
                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                Text("ID: $userId", color = Color(0xFF9A9AA3), fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp), textAlign = TextAlign.Center)
                Spacer(Modifier.height(20.dp))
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
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (!followBusy) {
                                followBusy = true
                                scope.launch {
                                    try { following = withContext(Dispatchers.IO) { repository.toggleFollow(userId) } }
                                    catch (e: Exception) { error = e.message ?: "تعذر تحديث المتابعة" }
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
                        Text(if (followBusy) "..." else if (following) "متابَع ✓" else "＋ متابعة", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(25.dp)) { Text("إغلاق الملف") }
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
                            Modifier.fillMaxWidth().aspectRatio(0.78f).background(Color(0xFFF0F0F2))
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
}

@Composable
private fun AuthScreen(
    onContinueGuest: () -> Unit,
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
    repository: SupabaseRepository, signedIn: Boolean, onLogin: () -> Unit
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
            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                key = { index -> videos[index].id }
            ) { page ->
                VideoFeedPage(video = videos[page], repository = repository, active = pagerState.currentPage == page, replaySignal = replaySignal, signedIn = signedIn, onLogin = onLogin, onVideoDeleted = onRefresh)
            }
        }
    }
}

@Composable
private fun VideoFeedPage(video: TikVideo, repository: SupabaseRepository, active: Boolean, replaySignal: Int, signedIn: Boolean, onLogin: () -> Unit, onVideoDeleted: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var liked by remember(video.id) { mutableStateOf(false) }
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
    var viewCount by remember(video.id) { mutableIntStateOf(0) }
    var menuBusy by remember { mutableStateOf(false) }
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
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (video.mediaType == "image") {
            AsyncImage(model = video.videoUrl, contentDescription = video.caption,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else NativeVideoPlayer(video.videoUrl, active, replaySignal, muted)
        Column(
            Modifier.align(Alignment.CenterEnd).padding(end = 9.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF292929)).clickable {
                    if (!signedIn) onLogin() else actionError = "افتح الحساب من اسم الناشر"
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
                Text("@${video.creatorName.ifBlank { "مستخدم" }}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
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
}

@Composable
private fun NativeVideoPlayer(url: String, active: Boolean, replaySignal: Int, muted: Boolean) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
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
        if (selectedCommentProfile != null) {
            PublicCommentProfileScreen(repository, selectedCommentProfile!!, onBack = { selectedCommentProfile = null })
        } else Column(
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
                comments.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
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
                            if (!item.avatarUrl.isNullOrBlank()) {
                                AsyncImage(model = item.avatarUrl, contentDescription = null, contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(40.dp).clip(CircleShape).background(Color(0xFFE9E9ED))
                                        .clickable { if (item.userId.isNotBlank()) selectedCommentProfile = item.userId })
                            } else {
                                Icon(Icons.Default.AccountCircle, null, tint = Muted,
                                    modifier = Modifier.size(40.dp).clip(CircleShape)
                                        .clickable { if (item.userId.isNotBlank()) selectedCommentProfile = item.userId })
                            }
                            Column(Modifier.weight(1f)) {
                                Text(item.displayName, fontSize = 13.sp, color = Muted, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { if (item.userId.isNotBlank()) selectedCommentProfile = item.userId })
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
}

@Composable
private fun UploadScreen(repository: SupabaseRepository, onBack: () -> Unit, onUploaded: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var caption by remember { mutableStateOf("") }
    var uploading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var selectedFilter by remember { mutableStateOf("طبيعي") }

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

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) upload(uri, false)
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) upload(uri, true)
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
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null) upload(uri, false)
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
                Modifier.size(82.dp).background(Brand, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Add, contentDescription = "إنشاء منشور", tint = Color.Black, modifier = Modifier.size(52.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text("إنشاء منشور", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
            Text("التقط صورة أو فيديو أو اختر من الاستديو", color = Color.LightGray, fontSize = 16.sp,
                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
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
                onClick = { photoPicker.launch("image/*") }, enabled = !uploading,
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
                onClick = { videoPicker.launch("video/*") }, enabled = !uploading,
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

    fun load() {
        scope.launch {
            loading = true
            error = null
            try {
                val result = withContext(Dispatchers.IO) {
                    repository.loadProfile() to repository.loadMyProfileStats()
                }
                profile = result.first
                stats = result.second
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
    var avatarLoadFailed by remember(avatar) { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Color(0xFF09070A)).padding(bottom = 82.dp)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, contentDescription = "تعديل الملف الشخصي", tint = Color.White, modifier = Modifier.size(27.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.Menu, contentDescription = "القائمة", tint = Color.White, modifier = Modifier.size(27.dp))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("الإعدادات") }, leadingIcon = { Icon(Icons.Default.Settings, null) },
                            onClick = { menuOpen = false; settingsOpen = true })
                        DropdownMenuItem(text = { Text("تبديل الحساب") }, leadingIcon = { Icon(Icons.Default.SwitchAccount, null) },
                            onClick = { menuOpen = false; settingsOpen = true })
                        DropdownMenuItem(text = { Text("تسجيل الخروج") }, leadingIcon = { Icon(Icons.Default.Logout, null) },
                            onClick = { menuOpen = false; onSignOut() })
                    }
                }
                IconButton(onClick = { settingsOpen = true }) {
                    Icon(Icons.Default.PersonAddAlt, contentDescription = "الإعدادات", tint = Color.White, modifier = Modifier.size(27.dp))
                }
            }
        }

        if (loading && profile == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Brand)
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(displayName, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1)
                    Text("@${username.ifBlank { "user" }}", fontSize = 14.sp, color = Muted)
                    Spacer(Modifier.height(22.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        ProfileStat(stats?.following ?: 0, "أتابعه", Modifier.clickable { peopleType = "following"; peopleLoading = true; scope.launch { people = withContext(Dispatchers.IO) { repository.loadFollowProfiles(repository.currentUserId().orEmpty(), false) }; peopleLoading = false } })
                        ProfileStat(stats?.followers ?: 0, "متابعين", Modifier.clickable { peopleType = "followers"; peopleLoading = true; scope.launch { people = withContext(Dispatchers.IO) { repository.loadFollowProfiles(repository.currentUserId().orEmpty(), true) }; peopleLoading = false } })
                        ProfileStat(stats?.likes ?: 0, "تسجيلات الإعجاب")
                    }
                }
                if (!avatar.isNullOrBlank() && !avatarLoadFailed) {
                    AsyncImage(
                        model = avatar,
                        contentDescription = "الصورة الشخصية - اضغط للتغيير",
                        contentScale = ContentScale.Crop,
                        onError = { avatarLoadFailed = true },
                        modifier = Modifier.size(112.dp).clip(CircleShape)
                            .background(Color(0xFF211B24)).clickable { onEdit() }
                    )
                } else {
                    Box(
                        Modifier.size(112.dp).clip(CircleShape).background(Color(0xFF211B24))
                            .clickable { onEdit() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AddAPhoto, "أضف صورة شخصية", tint = Brand, modifier = Modifier.size(42.dp))
                    }
                }
            }
            Text(
                bio.ifBlank { "أضف نبذة عنك حتى يعرفك الناس" },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 13.dp),
                fontSize = 15.sp,
                color = if (bio.isBlank()) Color(0xFF8F8794) else Color.White,
                textAlign = TextAlign.Start
            )

            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val tabs = listOf(Icons.Default.GridView, Icons.Default.Lock, Icons.Default.Repeat, Icons.Default.BookmarkBorder, Icons.Default.FavoriteBorder)
                tabs.forEachIndexed { index, icon ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(onClick = { selectedTab = index }) {
                            Icon(icon, contentDescription = null, tint = if (selectedTab == index) Color(0xFFD7A64A) else Color(0xFF8F8794), modifier = Modifier.size(28.dp))
                        }
                        Box(Modifier.width(42.dp).height(3.dp).background(if (selectedTab == index) Ink else Color.Transparent, RoundedCornerShape(2.dp)))
                    }
                }
            }
            HorizontalDivider(color = Color(0xFF332B35))
            when {
                error != null -> Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error!!, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                        TextButton(onClick = { load() }) { Text("إعادة المحاولة", color = Brand) }
                    }
                }
                selectedTab == 1 || selectedTab == 2 -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(if (selectedTab == 1) "المحتوى الخاص يظهر لك وحدك" else "إعادات النشر ستظهر هنا", color = Muted)
                }
                selectedTab == 3 || selectedTab == 4 -> {
                    when {
                        extraLoading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Brand)
                        }
                        extraPosts.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(if (selectedTab == 3) "ماكو فيديوهات محفوظة" else "ماكو إعجابات لحد الآن", color = Muted)
                        }
                        else -> LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items(extraPosts.size, key = { index -> extraPosts[index].id }) { index ->
                                val post = extraPosts[index]
                                Box(Modifier.fillMaxWidth().aspectRatio(0.72f).background(Color(0xFF211B24))) {
                                    if (post.mediaType == "image") {
                                        AsyncImage(model = post.videoUrl, contentDescription = post.caption,
                                            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    } else {
                                        VideoPostThumbnail(videoUrl = post.videoUrl, contentDescription = post.caption, modifier = Modifier.fillMaxSize())
                                        Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.align(Alignment.Center).size(28.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                stats?.posts.isNullOrEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.VideoLibrary, null, tint = Muted, modifier = Modifier.size(42.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("ما نشرت أي فيديو أو صورة لحد الآن", color = Muted)
                    }
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(stats!!.posts.size, key = { index -> stats!!.posts[index].id }) { index ->
                        val post = stats!!.posts[index]
                        Box(Modifier.fillMaxWidth().aspectRatio(0.72f).background(Color(0xFF211B24))) {
                            if (post.mediaType == "image") {
                                AsyncImage(model = post.videoUrl, contentDescription = post.caption,
                                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            } else {
                                VideoPostThumbnail(
                                    videoUrl = post.videoUrl,
                                    contentDescription = post.caption,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(Modifier.align(Alignment.Center).size(34.dp)
                                    .background(Color.Black.copy(alpha = 0.42f), CircleShape),
                                    contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(27.dp))
                                }
                            }
                            Row(Modifier.align(Alignment.BottomEnd).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                Text("0", color = Color.White, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
            if (error == null && stats != null) {
                Text("لقد اطلعت على جميع المنشورات", color = Muted, fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), textAlign = TextAlign.Center)
            }
        }
    }

    if (settingsOpen) AlertDialog(
        onDismissRequest = { settingsOpen = false },
        title = { Text("الإعدادات والحساب") },
        text = { Column {
            TextButton(onClick = { settingsOpen = false; onEdit() }) { Text("تعديل الملف الشخصي") }
            TextButton(onClick = { settingsOpen = false; onSignOut() }) { Text("تبديل الحساب / تسجيل الخروج") }
        } },
        confirmButton = { TextButton(onClick = { settingsOpen = false }) { Text("إغلاق") } }
    )
    if (peopleType != null) AlertDialog(
        onDismissRequest = { peopleType = null },
        title = { Text(if (peopleType == "followers") "المتابعون" else "أتابعه") },
        text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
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
        } },
        confirmButton = { TextButton(onClick = { peopleType = null }) { Text("إغلاق") } }
    )
    selectedPerson?.let { personId ->
        ModalBottomSheet(onDismissRequest = { selectedPerson = null }, containerColor = Color.White) {
            PublicCommentProfileScreen(repository, personId, onBack = { selectedPerson = null })
        }
    }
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

@Composable
private fun ProfileStat(value: Int, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink)
        Text(label, fontSize = 11.sp, color = Muted, maxLines = 1)
    }
}

@Composable
private fun ProfileEditScreen(repository: SupabaseRepository, onBack: () -> Unit, onSaved: () -> Unit, onSignOut: () -> Unit) {
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var displayName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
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
                avatarUrl = data.optString("avatar_url").takeIf { it.isNotBlank() }
                message = null
            } catch (e: Exception) {
                message = e.message ?: "تعذر تحميل الحساب"
            } finally { loading = false }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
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
                        modifier = Modifier.size(112.dp).background(Color.White, RoundedCornerShape(100.dp))
                    )
                } else {
                    Icon(Icons.Default.AccountCircle, null, tint = Brand, modifier = Modifier.size(112.dp))
                }
                IconButton(
                    onClick = { imagePicker.launch("image/*") },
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
                            withContext(Dispatchers.IO) { repository.updateProfile(displayName, username, bio) }
                            message = "تم حفظ الملف الشخصي"
                            refresh()
                            onSaved()
                        } catch (e: Exception) {
                            message = e.message ?: "تعذر حفظ التغييرات"
                        } finally { saving = false }
                    }
                },
                enabled = !saving && displayName.isNotBlank() && username.isNotBlank(),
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
                    val action = when (item.kind) { "follow" -> "بدأ بمتابعتك"; "like" -> "أعجب بالفيديو الخاص بك"; "comment" -> "علّق على الفيديو الخاص بك"; else -> "تفاعل مع حسابك" }
                    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(when (item.kind) { "follow" -> Icons.Default.PersonAdd; "like" -> Icons.Default.Favorite; "comment" -> Icons.Default.ChatBubble; else -> Icons.Default.Notifications }, null, tint = Brand, modifier = Modifier.size(34.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(item.actorName, color = Ink, fontWeight = FontWeight.Bold)
                            Text("@${item.actorUsername} $action", color = Muted, fontSize = 13.sp)
                            Text(item.createdAt.replace("T", " ").take(16), color = Muted, fontSize = 10.sp)
                        }
                    }
                    HorizontalDivider(color = Color(0xFFEFEFEF))
                }
            }
        }
    }
}
@Composable
private fun DiscoverScreen(repository: SupabaseRepository) {
    var query by remember { mutableStateOf("") }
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
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!profile.avatarUrl.isNullOrBlank()) AsyncImage(model = profile.avatarUrl, contentDescription = null,
                            contentScale = ContentScale.Crop, modifier = Modifier.size(48.dp).clip(CircleShape))
                        else Icon(Icons.Default.AccountCircle, null, tint = Brand, modifier = Modifier.size(48.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(profile.displayName, color = Ink, fontWeight = FontWeight.Bold)
                            Text("@${profile.username}", color = Muted, fontSize = 12.sp)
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
                            Text(video.creatorName, color = Muted, fontSize = 12.sp)
                        }
                    }
                    HorizontalDivider(color = Color(0xFFEFEFEF))
                }
            }
        }
    }
}

@Composable
private fun MessagesScreen(repository: SupabaseRepository) {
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
    LaunchedEffect(Unit) { refresh() }

    if (selectedChat != null) {
        DirectChatScreen(repository, selectedChat!!, onBack = { selectedChat = null; refresh() })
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
            OutlinedTextField(value = draft, onValueChange = { draft = it }, modifier = Modifier.weight(1f),
                placeholder = { Text("اكتب رسالة...") }, maxLines = 4)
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



private fun playLiveGiftSound(giftKey: String, diamondCost: Int) {
    val sampleRate = 22050
    val durationMs = when {
        diamondCost >= 7500 -> 1500
        diamondCost >= 2000 -> 1250
        diamondCost >= 500 -> 850
        else -> 420
    }
    val sampleCount = sampleRate * durationMs / 1000
    val random = java.util.Random()
    val samples = ShortArray(sampleCount) { index ->
        val progress = index.toDouble() / sampleCount.toDouble()
        val time = index.toDouble() / sampleRate.toDouble()
        val fadeIn = (progress / 0.06).coerceIn(0.0, 1.0)
        val fadeOut = (1.0 - ((progress - 0.72) / 0.28).coerceIn(0.0, 1.0))
        val envelope = fadeIn * fadeOut
        val noise = random.nextDouble() * 2.0 - 1.0
        val frequency = when (giftKey) {
            "lion", "golden_lion", "tiger" -> 92.0
            "dragon" -> 74.0
            "sports_car" -> 135.0
            "rocket" -> 170.0
            "eagle", "phoenix", "butterfly" -> 760.0
            "castle", "galaxy" -> 520.0
            else -> 620.0
        }
        val wave = when (giftKey) {
            "lion", "golden_lion", "tiger" ->
                kotlin.math.sin(2.0 * Math.PI * frequency * time) * (0.58 + 0.22 * kotlin.math.sin(2.0 * Math.PI * 8.0 * time)) +
                    kotlin.math.sin(2.0 * Math.PI * frequency * 1.73 * time) * 0.24 + noise * 0.12
            "dragon" ->
                kotlin.math.sin(2.0 * Math.PI * (frequency + 55.0 * kotlin.math.sin(2.0 * Math.PI * 3.0 * time)) * time) * 0.5 +
                    kotlin.math.sin(2.0 * Math.PI * 31.0 * time) * 0.20 + noise * 0.3
            "rocket", "sports_car" ->
                kotlin.math.sin(2.0 * Math.PI * (frequency + 920.0 * progress) * time) * 0.48 + noise * 0.32
            "eagle", "phoenix", "butterfly" ->
                kotlin.math.sin(2.0 * Math.PI * (frequency + 310.0 * kotlin.math.sin(2.0 * Math.PI * 4.0 * time)) * time) * 0.62 +
                    kotlin.math.sin(2.0 * Math.PI * 1480.0 * time) * 0.16
            "castle", "galaxy" ->
                kotlin.math.sin(2.0 * Math.PI * frequency * time) * 0.42 +
                    kotlin.math.sin(2.0 * Math.PI * frequency * 1.25 * time) * 0.28 +
                    kotlin.math.sin(2.0 * Math.PI * frequency * 1.5 * time) * 0.20
            else ->
                kotlin.math.sin(2.0 * Math.PI * frequency * time) * 0.55 +
                    kotlin.math.sin(2.0 * Math.PI * frequency * 1.5 * time) * 0.22
        }
        (wave * envelope * 0.24 * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
    Thread {
        var audioTrack: android.media.AudioTrack? = null
        try {
            audioTrack = android.media.AudioTrack.Builder()
                .setAudioAttributes(
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_GAME)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    android.media.AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(android.media.AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2)
                .build()
            audioTrack.write(samples, 0, samples.size, android.media.AudioTrack.WRITE_BLOCKING)
            audioTrack.play()
            Thread.sleep(durationMs.toLong() + 100L)
        } catch (_: Exception) {
        } finally {
            runCatching { audioTrack?.stop() }
            audioTrack?.release()
        }
    }.apply { isDaemon = true }.start()
}

@Composable
private fun GiftCelebrationOverlay(gift: LiveGiftFlash, receiverName: String) {
    val context = LocalContext.current
    LaunchedEffect(gift.id) { playLiveGiftSound(gift.giftKey, gift.diamondCost) }
    val major = gift.diamondCost >= 1000
    val transition = rememberInfiniteTransition(label = "live-gift-pulse")
    val scale by transition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.10f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "gift-scale"
    )
    val rotation by transition.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "gift-rotation"
    )
    val floatOffset by transition.animateFloat(
        initialValue = 0f,
        targetValue = -18f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "gift-float"
    )
    Box(
        Modifier.fillMaxSize().zIndex(30f)
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color(0x66080712), Color(0x99080712), Color.Transparent)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("✦     ✧     ✦     ✧     ✦", color = Color(0xFFFFD987), fontSize = if (major) 24.sp else 17.sp)
            Box(
                Modifier.size(if (major) 265.dp else 180.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                if (major) Color(0xFFFFD77C).copy(alpha = .72f) else Color(0xFFFF8BA4).copy(alpha = .55f),
                                Color(0xFF7C3C9F).copy(alpha = .23f),
                                Color.Transparent
                            )
                        )
                    )
                    .border(2.dp, if (major) Color(0xFFFFD987).copy(alpha = .75f) else Color(0xFFFF9CB7).copy(alpha = .65f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier.size(if (major) 225.dp else 150.dp).border(2.dp, Color.White.copy(alpha = .25f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    val artwork = when (gift.giftKey) {
                        "rose" -> R.drawable.gift_rose
                        "lion", "golden_lion" -> R.drawable.gift_lion
                        else -> 0
                    }
                    if (artwork != 0) {
                        AsyncImage(
                            model = artwork,
                            contentDescription = gift.giftName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(if (major) 220.dp else 145.dp)
                                .graphicsLayer(scaleX = scale, scaleY = scale, rotationZ = rotation, translationY = floatOffset)
                        )
                    } else {
                        Text(
                            gift.giftEmoji,
                            fontSize = if (major) 135.sp else 92.sp,
                            modifier = Modifier.graphicsLayer(scaleX = scale, scaleY = scale, rotationZ = rotation, translationY = floatOffset)
                        )
                    }
                }
            }
            Text("✦  ${gift.giftName}  ✦", color = Color(0xFFFFE4A4), fontSize = if (major) 25.sp else 19.sp, fontWeight = FontWeight.Black)
            Text("إلى ${receiverName.ifBlank { "صاحب البث" }}", color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.clip(RoundedCornerShape(26.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xE6121629), Color(0xE33E234F), Color(0xE6121629))))
                    .border(1.5.dp, if (major) Color(0xFFFFC46D) else Color(0xFFCE8BFF), RoundedCornerShape(26.dp))
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!gift.senderAvatar.isNullOrBlank()) {
                    AsyncImage(
                        model = gift.senderAvatar,
                        contentDescription = gift.senderName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(39.dp).clip(CircleShape)
                    )
                } else {
                    Text("⭐", fontSize = 25.sp)
                }
                Column(Modifier.padding(start = 9.dp).weight(1f)) {
                    Text(gift.senderName, color = Color.White, fontWeight = FontWeight.Black, fontSize = 14.sp)
                    Text("أرسل ${gift.giftName}", color = Color(0xFFFFE5B7), fontSize = 12.sp)
                }
                Text("×${gift.quantity}", color = Color(0xFFFFD77C), fontSize = 22.sp, fontWeight = FontWeight.Black)
            }
            Text("💎 ${gift.diamondCost}", color = Color(0xFFFFE5A7), fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 7.dp))
        }
    }
}

