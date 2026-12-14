package com.alrafidain.tik

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import android.media.MediaPlayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import android.util.Base64
import android.graphics.BitmapFactory
import android.content.Context
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private enum class YummySymbol(val label: String, val multiplier: Int, val special: Boolean = false) {
    CHERRY("كرز", 2), BANANA("موز", 2), STRAWBERRY("فراولة", 3), FRIES("بطاطا", 3),
    PIZZA("بيتزا", 4), BURGER("برغر", 4), CAKE("كيك", 5), GRAPES("ليمون", 5),
    SCATTER("SCATTER", 0, true), WILD("WILD", 0, true),
    BONUS("BONUS", 0, true), JACKPOT("JACKPOT", 0, true)
}
private data class YummySpinResult(val points: Int, val winningLines: List<Int>, val bonusSpins: Int, val scatterCount: Int, val jackpot: Boolean)

private val YummyPaylines = listOf(
    intArrayOf(1,1,1,1,1), intArrayOf(0,0,0,0,0), intArrayOf(2,2,2,2,2),
    intArrayOf(0,1,2,1,0), intArrayOf(2,1,0,1,2), intArrayOf(0,0,1,2,2),
    intArrayOf(2,2,1,0,0), intArrayOf(1,0,0,0,1), intArrayOf(1,2,2,2,1),
    intArrayOf(0,1,1,1,2)
)

private fun randomYummySymbol(): YummySymbol {
    val n = Random.nextInt(1000)
    return when {
        n < 7 -> YummySymbol.JACKPOT
        n < 27 -> YummySymbol.BONUS
        n < 67 -> YummySymbol.SCATTER
        n < 117 -> YummySymbol.WILD
        n < 245 -> YummySymbol.GRAPES
        n < 375 -> YummySymbol.CAKE
        n < 510 -> YummySymbol.BURGER
        n < 645 -> YummySymbol.PIZZA
        n < 765 -> YummySymbol.FRIES
        n < 850 -> YummySymbol.STRAWBERRY
        n < 930 -> YummySymbol.BANANA
        else -> YummySymbol.CHERRY
    }
}
private fun randomYummyGrid() = List(5) { List(3) { randomYummySymbol() } }

private fun evaluateYummyGrid(grid: List<List<YummySymbol>>, activeLines: Int, bet: Int): YummySpinResult {
    var total = 0
    val wins = mutableListOf<Int>()
    var jackpot = false
    YummyPaylines.take(activeLines).forEachIndexed { lineIndex, pattern ->
        val line = pattern.mapIndexed { col, row -> grid[col][row] }
        val target = line.firstOrNull { it != YummySymbol.WILD } ?: YummySymbol.WILD
        val matched = line.takeWhile { it == target || it == YummySymbol.WILD }.size
        if (matched >= 3) {
            val lengthPay = when (matched) { 3 -> 2; 4 -> 5; else -> 12 }
            val symbolPay = when (target) {
                YummySymbol.JACKPOT -> 60
                YummySymbol.BONUS -> 8
                YummySymbol.SCATTER -> 5
                YummySymbol.WILD -> 8
                else -> target.multiplier
            }
            total += bet * lengthPay * symbolPay
            wins += lineIndex
            if (matched == 5 && target == YummySymbol.JACKPOT) jackpot = true
        }
    }
    val symbols = grid.flatten()
    val scatterCount = symbols.count { it == YummySymbol.SCATTER }
    if (scatterCount >= 3) total += bet * when (scatterCount) { 3 -> 4; 4 -> 9; else -> 20 }
    val bonusCount = symbols.count { it == YummySymbol.BONUS }
    val bonusSpins = when { bonusCount >= 5 -> 12; bonusCount == 4 -> 8; bonusCount == 3 -> 5; else -> 0 }
    return YummySpinResult(total, wins, bonusSpins, scatterCount, jackpot)
}

@Composable
fun YummyGameScreen(onBack: () -> Unit) {
    var credits by rememberSaveable { mutableIntStateOf(0) }
    var managerChestVisible by rememberSaveable { mutableStateOf(false) }
    var managerChestClaiming by remember { mutableStateOf(false) }
    var walletLoading by remember { mutableStateOf(true) }
    var bet by rememberSaveable { mutableIntStateOf(1) }
    var lines by rememberSaveable { mutableIntStateOf(1) }
    var reels by remember { mutableStateOf(randomYummyGrid()) }
    val rolling = remember { mutableStateListOf(false, false, false, false, false) }
    var spinning by remember { mutableStateOf(false) }
    var fastMode by rememberSaveable { mutableStateOf(false) }
    var soundEnabled by rememberSaveable { mutableStateOf(true) }
    var autoMode by rememberSaveable { mutableStateOf(false) }
    var freeSpins by rememberSaveable { mutableIntStateOf(0) }
    var lastWin by rememberSaveable { mutableIntStateOf(0) }
    var totalWon by rememberSaveable { mutableIntStateOf(0) }
    var totalSpins by rememberSaveable { mutableIntStateOf(0) }
    var biggestWin by rememberSaveable { mutableIntStateOf(0) }
    var winningLines by remember { mutableStateOf(emptyList<Int>()) }
    var showWin by remember { mutableStateOf(false) }
    var winCaption by remember { mutableStateOf("WIN") }
    var winDetails by remember { mutableStateOf("") }
    var infoDialog by remember { mutableStateOf("") }
    val history = remember { mutableStateListOf<String>() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val symbolSpriteSheet = remember(context) { loadYummySpriteSheet(context) }
    val gameAudio = remember(context) { runCatching { MediaPlayer.create(context, R.raw.yummy_audio) }.getOrNull() }
    DisposableEffect(gameAudio) {
        onDispose {
            runCatching { gameAudio?.stop() }
            gameAudio?.release()
        }
    }
    val repository = remember(context) { SupabaseRepository(context) }
    val spinCost = bet * lines

    LaunchedEffect(repository) {
        walletLoading = true
        runCatching { withContext(Dispatchers.IO) { repository.loadMyGamePoints() } }
            .onSuccess { credits = it.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt() }
            .onFailure { infoDialog = it.message ?: "تعذر تحميل رصيد الماسات" }
        runCatching { withContext(Dispatchers.IO) { repository.getMyYummyManagerChest() } }
            .onSuccess { chest ->
                managerChestVisible = chest.optBoolean("is_manager") && chest.optString("status") == "pending"
            }
        walletLoading = false
    }

    val startSpin: () -> Unit = {
        if (!spinning && !walletLoading) {
            if (freeSpins <= 0 && credits < spinCost) {
                infoDialog = "رصيد ماسات الألعاب غير كافٍ. راجع المدير لإضافة رصيد."
            } else {
                spinning = true
                runCatching {
                    if (soundEnabled) gameAudio?.let { player ->
                        if (player.isPlaying) player.pause()
                        player.isLooping = true
                        player.seekTo(0)
                        player.start()
                    }
                }
                showWin = false
                lastWin = 0
                winningLines = emptyList()
                scope.launch {
                    try {
                        // The server validates the wager, generates the result and updates the wallet atomically.
                        val response = withContext(Dispatchers.IO) { repository.playYummySpin(bet, lines) }
                        val gridJson = response.getJSONArray("grid")
                        val finalGrid = List(5) { col ->
                            val column = gridJson.getJSONArray(col)
                            List(3) { row ->
                                runCatching { YummySymbol.valueOf(column.getString(row)) }.getOrDefault(YummySymbol.CHERRY)
                            }
                        }
                        val points = response.optLong("points", 0L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
                        val bonusAward = response.optInt("bonus_spins", 0)
                        val serverFreeSpins = response.optInt("free_spins", 0)
                        val scatterCount = response.optInt("scatter_count", 0)
                        val jackpot = response.optBoolean("jackpot", false)
                        val winArray = response.optJSONArray("winning_lines")
                        val wins = (0 until (winArray?.length() ?: 0)).map { winArray!!.optInt(it) - 1 }.filter { it in 0..9 }
                        totalSpins++
                        for (col in 0..4) {
                            rolling[col] = true
                            repeat(if (fastMode) 8 else 16) {
                                val next = reels.toMutableList()
                                next[col] = List(3) { randomYummySymbol() }
                                reels = next
                                delay(if (fastMode) 52L else 76L)
                            }
                            val stopped = reels.toMutableList()
                            stopped[col] = finalGrid[col]
                            reels = stopped
                            rolling[col] = false
                            delay(if (fastMode) 100L else 210L)
                        }
                        winningLines = wins
                        lastWin = points
                        credits = response.optLong("balance", credits.toLong()).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
                        freeSpins = serverFreeSpins
                        totalWon += points
                        if (points > biggestWin) biggestWin = points
                        val freeText = if (bonusAward > 0) " • +${bonusAward} دوران مجاني" else ""
                        val scatText = if (scatterCount >= 3) " • SCATTER ×${scatterCount}" else ""
                        history.add(0, "الجولة ${totalSpins}: +${points} ماسة${freeText}${scatText}")
                        while (history.size > 30) history.removeAt(history.lastIndex)
                        when {
                            jackpot -> { winCaption = "JACKPOT!"; winDetails = "جاكبوت! ربحت ${points} ماسة افتراضية" }
                            bonusAward > 0 -> { winCaption = "FREE SPINS"; winDetails = "مبروك! حصلت على ${bonusAward} دورات مجانية" }
                            points > 0 -> { winCaption = "BIG WIN"; winDetails = "ربحت ${points} ماسة افتراضية" }
                            else -> { winCaption = "TRY AGAIN"; winDetails = "ماكو فوز هالمرة. حظ أوفر بالجولة القادمة" }
                        }
                        showWin = points > 0 || bonusAward > 0
                        runCatching {
                            if (soundEnabled) gameAudio?.let { player ->
                                if (showWin) {
                                    player.isLooping = false
                                    player.seekTo(0)
                                    if (!player.isPlaying) player.start()
                                } else {
                                    if (player.isPlaying) player.pause()
                                    player.seekTo(0)
                                }
                            }
                        }
                    } catch (error: Exception) {
                        runCatching { if (gameAudio?.isPlaying == true) gameAudio.pause() }
                        infoDialog = error.message ?: "تعذر تنفيذ الدوران"
                    } finally {
                        spinning = false
                    }
                }
            }
        }
    }
    val latestStartSpin by rememberUpdatedState(startSpin)
    LaunchedEffect(autoMode, spinning, credits, freeSpins, showWin, bet, lines, walletLoading) {
        if (autoMode && !spinning && !showWin && !walletLoading) {
            if (freeSpins <= 0 && credits < bet * lines) autoMode = false
            else { delay(if (fastMode) 450L else 900L); latestStartSpin() }
        }
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF00B8F4),Color(0xFF43D8F2),Color(0xFFDAF9FF),Color(0xFF8DE5F6))))) {
        Canvas(Modifier.fillMaxSize()) {
            val w=size.width; val h=size.height
            drawCircle(Color.White.copy(alpha=.42f),w*.22f,Offset(-w*.04f,h*.25f))
            drawCircle(Color.White.copy(alpha=.3f),w*.17f,Offset(w*.98f,h*.48f))
            for(i in 0..17) drawCircle(Color.White.copy(alpha=.45f),2.2.dp.toPx(),Offset(i*97f%w,i*173f%h))
        }
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal=10.dp,vertical=4.dp),
            horizontalAlignment=Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha=.96f)).padding(horizontal=10.dp),
                verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.SpaceBetween) {
                Text("🎰",fontSize=18.sp)
                Text("YUMMY",color=Color(0xFF272727),fontSize=16.sp)
                Text("›",color=Color.DarkGray,fontSize=28.sp,modifier=Modifier.clickable { autoMode=false; onBack() })
            }
            if (managerChestVisible) {
                Spacer(Modifier.height(7.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFFFE4A6),
                    modifier = Modifier.fillMaxWidth().shadow(5.dp, RoundedCornerShape(14.dp)).clickable {
                        if (!managerChestClaiming) {
                            managerChestClaiming = true
                            scope.launch {
                                try {
                                    val result = withContext(Dispatchers.IO) { repository.claimMyYummyManagerChest() }
                                    credits = result.optLong("balance", credits.toLong()).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
                                    managerChestVisible = false
                                    infoDialog = "مبروك! استلمت صندوق المدير بقيمة 1,500,000 ماسة ألعاب افتراضية."
                                } catch (error: Exception) {
                                    infoDialog = error.message ?: "تعذر استلام صندوق المدير"
                                } finally {
                                    managerChestClaiming = false
                                }
                            }
                        }
                    }
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal=14.dp, vertical=12.dp),
                        verticalAlignment=Alignment.CenterVertically,
                        horizontalArrangement=Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("🎁 صندوق المدير الخاص", color=Color(0xFF713D00), fontSize=15.sp, fontWeight=FontWeight.Black)
                            Text(if (managerChestClaiming) "جارٍ الاستلام..." else "اضغط لاستلام 1,500,000", color=Color(0xFF8B5200), fontSize=13.sp, fontWeight=FontWeight.Bold)
                        }
                        Text("1.5M ◆", color=Color(0xFF9B4D00), fontSize=19.sp, fontWeight=FontWeight.Black)
                    }
                }
            }
            Spacer(Modifier.height(7.dp))
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                Surface(shape=RoundedCornerShape(14.dp),color=Color(0xFF0755C5),modifier=Modifier.shadow(6.dp,RoundedCornerShape(14.dp)).clickable {
                    infoDialog="هذا رصيد ماسات ألعاب مستقل عن ماسات الدعم. لا يمكن تحويله إلى هدايا أو أموال أو سحبه نقداً."
                }) {
                    Row(Modifier.padding(horizontal=10.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically) {
                        Text("＋",color=Color.White,fontSize=19.sp,fontWeight=FontWeight.Black)
                        Text(if(walletLoading) "  ..." else "  ${credits}",color=Color.White,fontSize=18.sp,fontWeight=FontWeight.Black)
                        Text("  ◆",color=Color(0xFFFFB52E),fontSize=18.sp)
                    }
                }
                Row(horizontalArrangement=Arrangement.spacedBy(5.dp),verticalAlignment=Alignment.CenterVertically) {
                    HeaderIcon("📊") { infoDialog="إحصائيات الجلسة\nعدد الجولات: ${totalSpins}\nإجمالي الأرباح: ${totalWon} ماسة\nأكبر فوز: ${biggestWin} ماسة\nالرصيد الحالي: ${credits} ماسة" }
                    HeaderIcon(if(soundEnabled) "🔊" else "🔇") {
                        soundEnabled = !soundEnabled
                        if (!soundEnabled) runCatching { if (gameAudio?.isPlaying == true) gameAudio.pause(); gameAudio?.seekTo(0) }
                        else if (spinning) runCatching { gameAudio?.let { it.isLooping = true; it.seekTo(0); it.start() } }
                    }
                    HeaderIcon("◷") { infoDialog="history" }
                    HeaderIcon("?") { infoDialog="help" }
                    HeaderIcon("⌂") { autoMode=false; onBack() }
                }
            }

            Spacer(Modifier.height(8.dp))
            Column(
                Modifier.fillMaxWidth().shadow(12.dp,RoundedCornerShape(topStart=28.dp,topEnd=28.dp))
                    .clip(RoundedCornerShape(topStart=28.dp,topEnd=28.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF71DCFF),Color(0xFF147DE8),Color(0xFF0642B2))))
                    .border(3.dp,Color(0xFF8DEEFF),RoundedCornerShape(topStart=28.dp,topEnd=28.dp))
                    .padding(horizontal=8.dp,vertical=7.dp), horizontalAlignment=Alignment.CenterHorizontally
            ) {
                Box(Modifier.fillMaxWidth().height(69.dp).clip(RoundedCornerShape(24.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFFB3F6FF),Color(0xFF277FD9),Color(0xFF102C93))))
                    .border(3.dp,Color(0xFFFFDC62),RoundedCornerShape(24.dp)),contentAlignment=Alignment.Center) {
                    Text("👑  YUMMY  👑",color=Color(0xFFFFE34D),fontSize=34.sp,fontWeight=FontWeight.Black,modifier=Modifier.shadow(5.dp,RoundedCornerShape(8.dp)))
                }
                Spacer(Modifier.height(5.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(7.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF071E74),Color(0xFF173FB4))))
                    .border(2.dp,Color(0xFF75D6FF),RoundedCornerShape(7.dp)).padding(vertical=5.dp),
                    horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically) {
                    Text("JACKPOT  ${(credits+totalWon+38000)*7}",color=Color(0xFFFFD331),fontSize=22.sp,fontWeight=FontWeight.Black)
                }
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(292.dp).clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFFFF7D9)).border(4.dp,Color(0xFF9DEAFF),RoundedCornerShape(8.dp)).padding(4.dp)) {
                    Row(Modifier.fillMaxSize()) {
                        repeat(5) { col ->
                            Column(Modifier.weight(1f).fillMaxHeight().background(if(col%2==0) Color(0xFFFFF8E8) else Color(0xFFFFF0C9)),
                                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.SpaceEvenly) {
                                repeat(3) { row ->
                                    SlotSymbolArtwork(reels[col][row],rolling[col],symbolSpriteSheet,Modifier.fillMaxWidth().weight(1f).padding(horizontal=1.dp,vertical=2.dp))
                                }
                            }
                        }
                    }
                    Canvas(Modifier.fillMaxSize()) {
                        val active=if(winningLines.isNotEmpty()) winningLines else (0 until lines).toList()
                        active.forEach { index ->
                            val points=YummyPaylines[index].mapIndexed { col,row -> Offset((col+.5f)*size.width/5f,(row+.5f)*size.height/3f) }
                            val won=index in winningLines
                            val color=if(won) Color(0xFFFF4B22) else Color(0xCCFFE500)
                            for(i in 0 until points.lastIndex) drawLine(color,points[i],points[i+1],if(won) 5.dp.toPx() else 2.dp.toPx())
                            points.forEach { drawCircle(Color.White.copy(alpha=.9f),if(won) 4.dp.toPx() else 2.5.dp.toPx(),it) }
                        }
                    }
                    if(spinning) Box(Modifier.align(Alignment.TopCenter).padding(top=5.dp).clip(CircleShape).background(Color(0xBB052C89)).padding(horizontal=12.dp,vertical=4.dp)) {
                        Text("تدور البكرات...",color=Color.White,fontWeight=FontWeight.Bold,fontSize=11.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(7.dp)).background(Color(0xFF1263CE))
                    .border(1.dp,Color(0xFF71CFFF),RoundedCornerShape(7.dp)).padding(horizontal=5.dp,vertical=3.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                    Text("إجمالي التكلفة",color=Color.White,fontSize=11.sp,fontWeight=FontWeight.Bold)
                    Text("${if(freeSpins>0) 0 else spinCost} 💎",color=Color(0xFFFFE05B),fontSize=16.sp,fontWeight=FontWeight.Black)
                    Text("الخطوط",color=Color.White,fontSize=11.sp,fontWeight=FontWeight.Bold)
                    SmallControl("−",!spinning && lines>1) { lines=(lines-1).coerceAtLeast(1) }
                    Text("$lines",color=Color.White,fontSize=17.sp,fontWeight=FontWeight.Black)
                    SmallControl("+",!spinning && lines<10) { lines=(lines+1).coerceAtMost(10) }
                }
                Row(Modifier.fillMaxWidth().padding(top=2.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                    Text("قيمة اللعب",color=Color.White,fontSize=13.sp,fontWeight=FontWeight.Bold)
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        SmallControl("＋",!spinning && bet<200) { bet=(bet+1).coerceAtMost(200) }
                        Text("$bet",color=Color(0xFFFFE45B),fontSize=18.sp,fontWeight=FontWeight.Black,modifier=Modifier.padding(horizontal=10.dp))
                        SmallControl("－",!spinning && bet>1) { bet=(bet-1).coerceAtLeast(1) }
                    }
                    Text("رصيد الماسات",color=Color.White,fontSize=13.sp,fontWeight=FontWeight.Bold)
                }
                if(freeSpins>0) Text("🎁 لديك ${freeSpins} دورات مجانية",color=Color(0xFFFFF176),fontSize=15.sp,fontWeight=FontWeight.Black)
            }

            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp),verticalAlignment=Alignment.CenterVertically) {
                Button(onClick=startSpin,enabled=!walletLoading && !spinning && (credits>=spinCost || freeSpins>0),
                    modifier=Modifier.weight(1.55f).height(72.dp).shadow(9.dp,RoundedCornerShape(19.dp)),
                    shape=RoundedCornerShape(19.dp),colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFED2922),disabledContainerColor=Color(0xFF9A7777))) {
                    Column(horizontalAlignment=Alignment.CenterHorizontally) {
                        Text(if(spinning) "⏳" else "دوران",color=Color.White,fontSize=26.sp,fontWeight=FontWeight.Black)
                        Text(if(freeSpins>0) "استخدم دورة مجانية" else "اضغط لبدء اللعب",color=Color.White,fontSize=10.sp)
                    }
                }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                    Button(onClick={autoMode=!autoMode},modifier=Modifier.fillMaxWidth().height(34.dp),shape=RoundedCornerShape(12.dp),
                        colors=ButtonDefaults.buttonColors(containerColor=if(autoMode) Color(0xFFB32519) else Color(0xFFFFA51C))) {
                        Text(if(autoMode) "■ إيقاف التلقائي" else "▶ دوران تلقائي",color=Color.White,fontSize=11.sp,fontWeight=FontWeight.Bold)
                    }
                    Button(onClick={fastMode=!fastMode},modifier=Modifier.fillMaxWidth().height(34.dp),shape=RoundedCornerShape(12.dp),
                        colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF087DEB))) {
                        Text(if(fastMode) "الوضع السريع ✓" else "الوضع العادي",color=Color.White,fontSize=11.sp,fontWeight=FontWeight.Bold)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical=6.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                Text("آخر فوز: ${lastWin} ماسة",color=Color(0xFF07377C),fontWeight=FontWeight.Bold,fontSize=12.sp)
                Text("عدد الخطوط: ${lines} / 10",color=Color(0xFF07377C),fontWeight=FontWeight.Bold,fontSize=12.sp)
            }
            Text("ALRAFIDAIN TIK  •  MINI GAMES",color=Color(0xFF47728C),fontSize=10.sp,modifier=Modifier.padding(bottom=8.dp))
        }
    }

    if(showWin) Dialog(onDismissRequest={showWin=false}) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF0B4BC0),Color(0xFF111E67),Color(0xFF07133F))))
            .border(3.dp,Color(0xFFFFD84D),RoundedCornerShape(24.dp)).padding(20.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Text(if(winCaption=="FREE SPINS") "🎁" else "👑",fontSize=48.sp)
            Text(winCaption,color=Color(0xFFFFE34F),fontSize=30.sp,fontWeight=FontWeight.Black)
            Text(winDetails,color=Color.White,fontSize=17.sp,textAlign=TextAlign.Center,modifier=Modifier.padding(vertical=9.dp))
            if(lastWin>0) Text("+$lastWin ماسة",color=Color(0xFF69F4FF),fontSize=27.sp,fontWeight=FontWeight.Black)
            if(freeSpins>0) Text("الدورات المجانية المتبقية: ${freeSpins}",color=Color(0xFFFFE34F),fontSize=14.sp)
            Button(onClick={showWin=false},colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFFFA51C))) {
                Text("متابعة اللعب",color=Color.White,fontWeight=FontWeight.Black)
            }
        }
    }

    if(infoDialog.isNotEmpty()) {
        if(infoDialog=="history") AlertDialog(onDismissRequest={infoDialog=""},title={Text("سجل الجولات")},
            text={Column(Modifier.heightIn(max=300.dp).verticalScroll(rememberScrollState())) {
                if(history.isEmpty()) Text("بعدك ما لعبت أي جولة.")
                history.forEach { Text("• $it",modifier=Modifier.padding(vertical=4.dp)) }
            }},confirmButton={TextButton(onClick={infoDialog=""}) { Text("إغلاق") }})
        else if(infoDialog=="help") AlertDialog(onDismissRequest={infoDialog=""},title={Text("طريقة اللعب")},
            text={Text("اختَر عدد الخطوط وقيمة اللعب، ثم اضغط دوران. يلزم تطابق 3 رموز أو أكثر من اليسار إلى اليمين على خط نشط للفوز. WILD يعوّض الرموز العادية، وSCATTER يمنح ماسات عند ظهور 3 أو أكثر، وBONUS يمنح دورات مجانية، وJACKPOT يمنح جائزة كبيرة. الماسات افتراضية داخل اللعبة فقط.")},
            confirmButton={TextButton(onClick={infoDialog=""}) { Text("فهمت") }})
        else AlertDialog(onDismissRequest={infoDialog=""},title={Text("YUMMY")},text={Text(infoDialog)},
            confirmButton={TextButton(onClick={infoDialog=""}) { Text("حسناً") }})
    }
}

@Composable
private fun HeaderIcon(label: String, onClick: () -> Unit) {
    Surface(Modifier.size(36.dp).shadow(4.dp,CircleShape).clickable(onClick=onClick),shape=CircleShape,
        color=Color(0xFF087BE5),border=androidx.compose.foundation.BorderStroke(2.dp,Color(0xFFB7F4FF))) {
        Box(contentAlignment=Alignment.Center) { Text(label,color=Color.White,fontSize=17.sp,fontWeight=FontWeight.Black) }
    }
}
@Composable
private fun SmallControl(label: String, enabled: Boolean=true, onClick: () -> Unit) {
    Surface(Modifier.size(width=30.dp,height=27.dp).clickable(enabled=enabled,onClick=onClick),shape=RoundedCornerShape(6.dp),
        color=if(enabled) Color(0xFF72CFFF) else Color(0xFF567DA5),
        border=androidx.compose.foundation.BorderStroke(1.dp,Color.White.copy(alpha=.65f))) {
        Box(contentAlignment=Alignment.Center) { Text(label,color=Color(0xFF06377C),fontSize=18.sp,fontWeight=FontWeight.Black) }
    }
}

private const val YUMMY_SPRITE_CELL_SIZE = 150

private fun loadYummySpriteSheet(context: Context): ImageBitmap? = runCatching {
    val parts = context.assets.list("yummy_symbols_sheet")?.sorted().orEmpty()
    if (parts.isEmpty()) return null
    val encoded = buildString {
        parts.forEach { part ->
            append(context.assets.open("yummy_symbols_sheet/$part").bufferedReader().use { it.readText().trim() })
        }
    }
    val bytes = Base64.decode(encoded, Base64.DEFAULT)
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
}.getOrNull()

private fun yummySpriteIndex(symbol: YummySymbol): Int = when (symbol) {
    YummySymbol.BANANA -> 0
    YummySymbol.BURGER -> 1
    YummySymbol.FRIES -> 2
    YummySymbol.STRAWBERRY -> 3
    YummySymbol.GRAPES -> 4 // visual lemon; keep the existing server symbol key for compatibility
    YummySymbol.CHERRY -> 5
    YummySymbol.PIZZA -> 6
    YummySymbol.CAKE -> 7
    YummySymbol.WILD -> 8
    YummySymbol.JACKPOT -> 9
    YummySymbol.SCATTER -> 10
    YummySymbol.BONUS -> 11
}

@Composable
private fun SlotSymbolArtwork(
    symbol: YummySymbol,
    rolling: Boolean,
    spriteSheet: ImageBitmap?,
    modifier: Modifier = Modifier
) {
    val tilt by animateFloatAsState(
        if (rolling) 24f else 0f,
        tween(if (rolling) 90 else 260, easing = FastOutSlowInEasing),
        label = "reel-tilt"
    )
    Box(
        modifier.graphicsLayer {
            rotationX = tilt
            scaleY = if (rolling) .88f else 1f
            cameraDistance = 18 * density
        },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize().padding(4.dp)) {
            val sheet = spriteSheet
            if (sheet == null) {
                drawSymbolArt(symbol)
            } else {
                val index = yummySpriteIndex(symbol)
                drawImage(
                    image = sheet,
                    srcOffset = IntOffset(
                        (index % 4) * YUMMY_SPRITE_CELL_SIZE,
                        (index / 4) * YUMMY_SPRITE_CELL_SIZE
                    ),
                    srcSize = IntSize(YUMMY_SPRITE_CELL_SIZE, YUMMY_SPRITE_CELL_SIZE),
                    dstSize = IntSize(
                        size.width.toInt().coerceAtLeast(1),
                        size.height.toInt().coerceAtLeast(1)
                    )
                )
            }
        }
        if (spriteSheet == null && symbol.special) {
            Text(
                symbol.label,
                Modifier.align(Alignment.BottomCenter).padding(bottom = 1.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        when (symbol) {
                            YummySymbol.WILD -> Color(0xFF9A4A09)
                            YummySymbol.SCATTER -> Color(0xFF159447)
                            YummySymbol.BONUS -> Color(0xFFE28D09)
                            else -> Color(0xFFB51E4B)
                        }
                    )
                    .padding(horizontal = 3.dp, vertical = 1.dp),
                color = Color.White,
                fontSize = 7.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSymbolArt(symbol: YummySymbol) {
    val w=size.width; val h=size.height; val s=minOf(w,h); val cx=w/2f; val cy=h/2f
    fun pt(x:Float,y:Float)=Offset(cx+x*s,cy+y*s)
    fun sphere(x:Float,y:Float,r:Float,colors:List<Color>) {
        drawCircle(Brush.radialGradient(colors,pt(x-r*.28f,y-r*.38f),r*s*1.8f),r*s,pt(x,y))
    }
    when(symbol) {
        YummySymbol.CHERRY -> {
            val stems=Path().apply { moveTo(cx-s*.13f,cy-s*.12f); cubicTo(cx-s*.18f,cy-s*.48f,cx+s*.04f,cy-s*.5f,cx+s*.07f,cy-s*.18f); moveTo(cx+s*.12f,cy-s*.12f); cubicTo(cx+s*.2f,cy-s*.55f,cx+s*.4f,cy-s*.45f,cx+s*.28f,cy-s*.2f) }
            drawPath(stems,Color(0xFF337B36),style=Stroke(s*.045f))
            drawPath(Path().apply { moveTo(cx,cy-s*.28f); quadraticTo(cx+s*.28f,cy-s*.53f,cx+s*.43f,cy-s*.34f); quadraticTo(cx+s*.2f,cy-s*.22f,cx,cy-s*.28f); close() },Brush.linearGradient(listOf(Color(0xFFB8F54A),Color(0xFF278D38),Color(0xFF176B2E))))
            sphere(-.19f,.17f,.25f,listOf(Color(0xFFFFB4B0),Color(0xFFE61B35),Color(0xFF79051B)))
            sphere(.20f,.17f,.25f,listOf(Color(0xFFFFC0B2),Color(0xFFE71935),Color(0xFF80051C)))
            drawCircle(Color.White.copy(alpha=.65f),s*.045f,pt(-.28f,.05f))
            drawCircle(Color.White.copy(alpha=.58f),s*.045f,pt(.11f,.05f))
        }
        YummySymbol.BANANA -> {
            val p=Path().apply { moveTo(cx-s*.38f,cy-s*.24f); cubicTo(cx-s*.28f,cy+s*.28f,cx+s*.22f,cy+s*.42f,cx+s*.4f,cy+s*.05f); cubicTo(cx+s*.26f,cy+s*.56f,cx-s*.31f,cy+s*.52f,cx-s*.42f,cy-s*.09f); close() }
            drawPath(p,Brush.linearGradient(listOf(Color(0xFFFFFF9B),Color(0xFFFFD51E),Color(0xFFC88700))))
            drawPath(p,Color(0xFFB77B00),style=Stroke(s*.035f))
            drawLine(Color.White.copy(alpha=.75f),pt(-.25f,-.13f),pt(.20f,.18f),s*.045f)
        }
        YummySymbol.STRAWBERRY -> {
            val p=Path().apply { moveTo(cx,cy-s*.36f); cubicTo(cx+s*.45f,cy-s*.28f,cx+s*.42f,cy+s*.12f,cx,cy+s*.42f); cubicTo(cx-s*.42f,cy+s*.12f,cx-s*.45f,cy-s*.28f,cx,cy-s*.36f); close() }
            drawPath(p,Brush.radialGradient(listOf(Color(0xFFFFA1A1),Color(0xFFFF263C),Color(0xFF990C2C)),pt(-.15f,-.13f),s*.66f))
            for(r in 0..2) for(c in 0..2) drawCircle(Color(0xFFFFF0A6),s*.018f,pt((c-1)*.16f,(r-1)*.13f))
            drawPath(Path().apply { moveTo(cx,cy-s*.27f); lineTo(cx-s*.3f,cy-s*.4f); lineTo(cx-s*.12f,cy-s*.18f); lineTo(cx+s*.06f,cy-s*.42f); lineTo(cx+s*.19f,cy-s*.18f); lineTo(cx+s*.36f,cy-s*.35f); close() },Color(0xFF24853D))
        }
        YummySymbol.FRIES -> {
            for(i in 0..4) { val x=cx+(i-2)*s*.105f; drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFFFF2A1),Color(0xFFFFB51B),Color(0xFFD46E08))),Offset(x-s*.055f,cy-s*(.4f-(i%2)*.05f)),Size(s*.11f,s*.52f),androidx.compose.ui.geometry.CornerRadius(s*.035f)) }
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFFF5540),Color(0xFFB9081B))),Offset(cx-s*.34f,cy-s*.06f),Size(s*.68f,s*.5f),androidx.compose.ui.geometry.CornerRadius(s*.08f))
        }
        YummySymbol.PIZZA -> {
            val p=Path().apply { moveTo(cx-s*.36f,cy-s*.33f); lineTo(cx+s*.42f,cy-s*.27f); lineTo(cx+s*.08f,cy+s*.39f); close() }
            drawPath(p,Brush.linearGradient(listOf(Color(0xFFFFF6A2),Color(0xFFFFB52A),Color(0xFFBE5A18))))
            drawPath(Path().apply { moveTo(cx-s*.32f,cy-s*.30f); lineTo(cx+s*.37f,cy-s*.25f); lineTo(cx+s*.08f,cy+s*.27f); close() },Brush.linearGradient(listOf(Color(0xFFFFE85C),Color(0xFFE84B25))))
            listOf(pt(-.11f,-.17f),pt(.18f,-.1f),pt(.02f,.1f)).forEach { drawCircle(Color(0xFFB71621),s*.07f,it) }
        }
        YummySymbol.BURGER -> {
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFFFE19A),Color(0xFFB85A18))),Offset(cx-s*.38f,cy+s*.06f),Size(s*.76f,s*.22f),androidx.compose.ui.geometry.CornerRadius(s*.12f))
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFFFF1B5),Color(0xFF8B3511))),Offset(cx-s*.38f,cy-s*.05f),Size(s*.76f,s*.18f),androidx.compose.ui.geometry.CornerRadius(s*.04f))
            val lettuce=Path().apply { moveTo(cx-s*.37f,cy-s*.04f); for(i in 0..7) lineTo(cx-s*.37f+i*s*.105f,cy-s*.13f+(i%2)*s*.12f); lineTo(cx+s*.38f,cy+s*.06f); lineTo(cx-s*.38f,cy+s*.06f); close() }
            drawPath(lettuce,Color(0xFF55B833))
            drawRoundRect(Color(0xFF6A301C),Offset(cx-s*.36f,cy+s*.03f),Size(s*.72f,s*.1f),androidx.compose.ui.geometry.CornerRadius(s*.04f))
            drawRoundRect(Color(0xFFFFD331),Offset(cx-s*.31f,cy+s*.08f),Size(s*.62f,s*.035f),androidx.compose.ui.geometry.CornerRadius(s*.02f))
        }
        YummySymbol.CAKE -> {
            val p=Path().apply { moveTo(cx-s*.38f,cy-s*.12f); lineTo(cx+s*.38f,cy-s*.12f); lineTo(cx+s*.32f,cy+s*.34f); lineTo(cx-s*.38f,cy+s*.34f); close() }
            drawPath(p,Brush.verticalGradient(listOf(Color(0xFFFFA5C2),Color(0xFFE44E88),Color(0xFFAC235D))))
            drawPath(Path().apply { moveTo(cx-s*.38f,cy-s*.12f); lineTo(cx,cy-s*.38f); lineTo(cx+s*.38f,cy-s*.12f); close() },Brush.linearGradient(listOf(Color(0xFFFFF0FA),Color(0xFFFF8DC2))))
            drawCircle(Color(0xFFE82B4D),s*.12f,pt(.03f,-.32f))
        }
        YummySymbol.GRAPES -> {
            val centers=listOf(-.18f to -.18f,.02f to -.23f,.22f to -.14f,-.28f to .02f,-.08f to .02f,.14f to .04f,-.16f to .22f,.05f to .22f,-.05f to .4f)
            centers.forEach { sphere(it.first,it.second,.13f,listOf(Color(0xFFE9C4FF),Color(0xFF9B35C9),Color(0xFF4B087E))) }
            drawPath(Path().apply { moveTo(cx,cy-s*.25f); quadraticTo(cx+s*.1f,cy-s*.55f,cx+s*.38f,cy-s*.4f); quadraticTo(cx+s*.23f,cy-s*.18f,cx,cy-s*.25f); close() },Color(0xFF24863A))
        }
        YummySymbol.SCATTER -> {
            drawCircle(Color(0xFFDBF7A1),s*.43f,pt(0f,0f),style=Stroke(s*.035f))
            listOf(-.17f to -.13f,.17f to -.13f,-.17f to .16f,.17f to .16f).forEach { sphere(it.first,it.second,.19f,listOf(Color(0xFFC6FF81),Color(0xFF39B848),Color(0xFF09692F))) }
            drawCircle(Color(0xFFB2EE55),s*.12f,pt(0f,0f))
        }
        YummySymbol.WILD -> {
            drawRoundRect(Brush.linearGradient(listOf(Color.White,Color(0xFFE6EAF2),Color(0xFF8B9AB0))),Offset(cx-s*.36f,cy-s*.33f),Size(s*.72f,s*.68f),androidx.compose.ui.geometry.CornerRadius(s*.13f))
            drawRoundRect(Color(0xFFFFD55C),Offset(cx-s*.30f,cy-s*.27f),Size(s*.60f,s*.56f),androidx.compose.ui.geometry.CornerRadius(s*.1f),style=Stroke(s*.045f))
            listOf(-.16f to -.13f,.16f to -.13f,0f to 0f,-.16f to .16f,.16f to .16f).forEach { drawCircle(Color(0xFFB87919),s*.045f,pt(it.first,it.second)) }
        }
        YummySymbol.BONUS -> {
            val p=Path()
            for(i in 0..9) { val radius=if(i%2==0) .4f else .19f; val angle=(-90+i*36)*Math.PI/180; val x=cx+cos(angle).toFloat()*radius*s; val y=cy+sin(angle).toFloat()*radius*s; if(i==0) p.moveTo(x,y) else p.lineTo(x,y) }
            p.close()
            drawPath(p,Brush.linearGradient(listOf(Color(0xFFFFFFB1),Color(0xFFFFD22B),Color(0xFFCC6900))))
            drawPath(p,Color(0xFFFFF4A2),style=Stroke(s*.035f))
            drawCircle(Color.White.copy(alpha=.85f),s*.05f,pt(-.12f,-.14f))
        }
        YummySymbol.JACKPOT -> {
            val p=Path().apply { moveTo(cx,cy-s*.43f); lineTo(cx+s*.39f,cy-s*.2f); lineTo(cx+s*.3f,cy+s*.3f); lineTo(cx,cy+s*.43f); lineTo(cx-s*.3f,cy+s*.3f); lineTo(cx-s*.39f,cy-s*.2f); close() }
            drawPath(p,Brush.linearGradient(listOf(Color(0xFFFFF5FF),Color(0xFFCA7CFF),Color(0xFF6711B7))))
            drawPath(p,Color(0xFFFFE26A),style=Stroke(s*.045f))
            drawLine(Color.White,pt(0f,-.38f),pt(-.23f,-.12f),s*.025f)
            drawLine(Color.White,pt(0f,-.38f),pt(.23f,-.12f),s*.025f)
            drawCircle(Color.White,s*.045f,pt(0f,-.1f))
        }
    }
}
