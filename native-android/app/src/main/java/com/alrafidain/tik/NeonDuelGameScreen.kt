package com.alrafidain.tik

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

private val NeonGreen = Color(0xFF39FF14)
private val NeonRed = Color(0xFFFF2448)
private val NeonBlue = Color(0xFF19BFFF)
private val NeonYellow = Color(0xFFFFE600)

@Composable
fun GamesHubScreen(onBack: () -> Unit) {
    var selectedGame by remember { mutableStateOf("hub") }
    if (selectedGame == "yummy") {
        YummyGameScreen(onBack = { selectedGame = "hub" })
        return
    }
    if (selectedGame == "neon") {
        NeonDuelGameScreen(onBack = { selectedGame = "hub" })
        return
    }
    if (selectedGame == "football") {
        FootballPredictionScreen(onBack = { selectedGame = "hub" })
        return
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val repository = remember(context) { SupabaseRepository(context) }
    var points by remember { mutableLongStateOf(0L) }
    var loading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(repository) {
        runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { repository.loadMyGamePoints() } }
            .onSuccess { points = it }
            .onFailure { message = it.message ?: "تعذر تحميل رصيد الألعاب" }
        loading = false
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF090B12)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("ألعاب الرافدين", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
            Text("رجوع ←", color = NeonBlue, modifier = Modifier.padding(8.dp).clickable { onBack() })
        }
        Column(Modifier.fillMaxWidth().background(Color(0xFF171C29), RoundedCornerShape(18.dp)).padding(16.dp)) {
            Text("رصيد فيش الألعاب", color = Color.LightGray, fontSize = 13.sp)
            Text(if (loading) "..." else "%,d 🎮".format(points), color = NeonYellow, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("رصيد مستقل عن المجوهرات والهدايا", color = Color(0xFF9CA8B8), fontSize = 11.sp)
        }
        Text("اختر لعبتك", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        GameChoiceCard("⚽", "توقع الفائز - كرة القدم", "اختر 5 فرق من 20 • جائزة افتراضية 25,000 فيشة", NeonYellow) { selectedGame = "football" }
        GameChoiceCard("⚡", "مواجهة النيون", "لاعب ضد جهاز ذكي • أول من يسجل 7 أهداف", NeonGreen) { selectedGame = "neon" }
        GameChoiceCard("🍒", "YUMMY", "لعبة الفواكه الحالية", Color(0xFFFF8CC8)) { selectedGame = "yummy" }
        message?.let { Text(it, color = Color(0xFFFFA0A0), fontSize = 12.sp) }
        Spacer(Modifier.weight(1f))
        Text("رصيد افتراضي موحّد للألعاب، منفصل عن ماسات الدعم والهدايا ولا يمكن سحبه أو تحويله.", color = Color(0xFF9CA8B8), fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF252D3D))) {
            Text("العودة إلى التطبيق")
        }
    }
}

@Composable
private fun GameChoiceCard(emoji: String, title: String, subtitle: String, accent: Color, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().border(1.dp, accent.copy(alpha = .65f), RoundedCornerShape(20.dp))
            .background(Color(0xFF111722), RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 34.sp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = Color(0xFFB6C1D0), fontSize = 12.sp)
            }
            Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = accent.copy(alpha = .18f))) {
                Text("العب", color = accent, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun NeonDuelGameScreen(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repository = remember(context) { SupabaseRepository(context) }
    var gamePoints by remember { mutableLongStateOf(0L) }
    var loading by remember { mutableStateOf(true) }
    var entryFee by remember { mutableIntStateOf(100) }
    var playerX by remember { mutableFloatStateOf(.5f) }
    var playerY by remember { mutableFloatStateOf(.82f) }
    var aiX by remember { mutableFloatStateOf(.5f) }
    var ballX by remember { mutableFloatStateOf(.5f) }
    var ballY by remember { mutableFloatStateOf(.5f) }
    var vx by remember { mutableFloatStateOf(.80f) }
    var vy by remember { mutableFloatStateOf(1.20f) }
    var playerScore by remember { mutableIntStateOf(0) }
    var aiScore by remember { mutableIntStateOf(0) }
    var running by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("حرّك المضرب أسفل الملعب بإصبعك") }
    var matchId by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(repository) {
        runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { repository.loadMyGamePoints() } }
            .onSuccess { gamePoints = it }
        loading = false
    }

    fun resetBall(towardPlayer: Boolean) {
        ballX = .5f
        ballY = .5f
        vx = if (Random.nextBoolean()) .66f else -.66f
        vy = if (towardPlayer) 1.08f else -1.08f
    }


    LaunchedEffect(finished, matchId) {
        val id = matchId
        if (finished && id != null) {
            busy = true
            runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    repository.finishNeonDuel(id, playerScore, aiScore)
                }
            }.onSuccess { result ->
                gamePoints = result.optLong("balance", gamePoints)
                val payout = result.optLong("payout", 0L)
                note = if (payout > 0) "فزت! جائزتك %,d فيشة (ضعف الدخول) 🏆".format(payout)
                       else "انتهت المباراة. لم تحصل على جائزة."
                matchId = null
            }.onFailure { note = "تعذر تأكيد النتيجة: ${it.message}" }
            busy = false
        }
    }

    LaunchedEffect(running, paused, finished) {
        while (running && !paused && !finished) {
            delay(16)
            val step = .016f
            ballX += vx * step
            ballY += vy * step
            if (ballX < .055f) { ballX = .055f; vx = abs(vx) }
            if (ballX > .945f) { ballX = .945f; vx = -abs(vx) }

            // Fast reactive opponent with a small reaction delay and bounded movement.
            val aiTarget = ballX.coerceIn(.12f, .88f)
            val aiSpeed = .72f
            aiX += (aiTarget - aiX).coerceIn(-aiSpeed * step, aiSpeed * step)

            if (vy < 0f && ballY < .13f && abs(ballX - aiX) < .18f) {
                vy = abs(vy) * 1.035f
                vx += (ballX - aiX) * .55f
                ballY = .13f
            }
            if (vy > 0f && ballY >= playerY - .075f && ballY <= playerY + .10f && abs(ballX - playerX) < .145f) {
                vy = -abs(vy) * 1.08f
                vx += (ballX - playerX) * 1.15f
                ballY = playerY - .075f
            }
            vx = vx.coerceIn(-1.50f, 1.50f)
            vy = vy.coerceIn(-1.85f, 1.85f)

            if (ballY < .015f) {
                playerScore++
                if (playerScore >= 7) {
                    finished = true; running = false; note = "فزت بالمباراة! 🏆"
                } else { note = "هدف لك!"; resetBall(false) }
            } else if (ballY > .985f) {
                aiScore++
                if (aiScore >= 7) {
                    finished = true; running = false; note = "الجهاز فاز هذه الجولة"
                } else { note = "الجهاز سجّل هدفاً"; resetBall(true) }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF050608)).padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onBack() }.padding(horizontal = 10.dp))
            Text("مواجهة النيون", color = NeonGreen, fontSize = 20.sp, fontWeight = FontWeight.Black)
            Text("⏸", color = Color.White, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
        }
        Spacer(Modifier.height(6.dp))
        if (running || finished) {
            Row(Modifier.fillMaxWidth().background(Color(0xFF11151C), RoundedCornerShape(14.dp)).padding(10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                Text("الجهاز  $aiScore", color = NeonRed, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("أول إلى 7", color = Color.White, fontSize = 14.sp)
                Text("$playerScore  أنت", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            Spacer(Modifier.height(8.dp))
        }
        if (running || finished) Canvas(
            Modifier.weight(1f).fillMaxWidth().border(2.dp, Color(0xFF252A32))
                .pointerInput(running, finished) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        playerX = (playerX + drag.x / size.width).coerceIn(.055f, .945f)
                        playerY = (playerY + drag.y / size.height).coerceIn(.53f, .945f)
                    }
                }
        ) {
            val w = size.width; val h = size.height
            val pad = w * .045f
            // Neon perimeter and center line
            drawLine(NeonGreen, Offset(pad, pad), Offset(w*.34f, pad), 7.dp.toPx())
            drawLine(NeonRed, Offset(w*.66f, pad), Offset(w-pad, pad), 7.dp.toPx())
            drawLine(NeonBlue, Offset(pad, h-pad), Offset(w*.34f, h-pad), 7.dp.toPx())
            drawLine(NeonYellow, Offset(w*.66f, h-pad), Offset(w-pad, h-pad), 7.dp.toPx())
            drawLine(NeonGreen, Offset(pad,pad), Offset(pad,h*.49f), 7.dp.toPx())
            drawLine(NeonBlue, Offset(pad,h*.51f), Offset(pad,h-pad), 7.dp.toPx())
            drawLine(NeonRed, Offset(w-pad,pad), Offset(w-pad,h*.49f), 7.dp.toPx())
            drawLine(NeonYellow, Offset(w-pad,h*.51f), Offset(w-pad,h-pad), 7.dp.toPx())
            drawLine(Color(0xFF454A54), Offset(0f,h*.5f), Offset(w,h*.5f), 2.dp.toPx())
            drawCircle(Color(0xFF303640), w*.18f, Offset(w*.5f,h*.5f), style=Stroke(4.dp.toPx()))
            // AI paddle, player paddle and glowing puck
            drawCircle(NeonRed.copy(alpha=.22f), w*.075f, Offset(aiX*w,h*.105f))
            drawCircle(NeonRed, w*.052f, Offset(aiX*w,h*.105f), style=Stroke(7.dp.toPx()))
            drawCircle(NeonGreen.copy(alpha=.22f), w*.075f, Offset(playerX*w,playerY*h))
            drawCircle(NeonGreen, w*.052f, Offset(playerX*w,playerY*h), style=Stroke(7.dp.toPx()))
            drawCircle(Color.White.copy(alpha=.18f), w*.043f, Offset(ballX*w,ballY*h))
            drawCircle(Color.White, w*.025f, Offset(ballX*w,ballY*h))
        }
        Spacer(Modifier.height(8.dp))
        Text(note, color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center)
        if (!running && !finished) {
            Text("اختر مبلغ الدخول", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(100,250,500,1000).forEach { amount ->
                    Button(onClick = { entryFee = amount }, colors = ButtonDefaults.buttonColors(containerColor = if (entryFee == amount) NeonGreen.copy(alpha=.25f) else Color(0xFF202630))) {
                        Text("$amount", color = if (entryFee == amount) NeonGreen else Color.White)
                    }
                }
            }
            Text(if (loading) "جارٍ تحميل الرصيد..." else "رصيدك: %,d فيشة".format(gamePoints), color = NeonYellow, fontSize = 13.sp)
            Text("الفائز يحصل على ضعف رسوم الدخول • الخاسر يخسر رسوم الدخول", color = Color(0xFFFFC66D), fontSize = 11.sp)
            Button(onClick = {
                if (!busy && !loading) {
                    busy = true
                    scope.launch {
                        runCatching {
                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                repository.startNeonDuel(entryFee)
                            }
                        }.onSuccess { result ->
                            matchId = result.optString("match_id")
                            gamePoints = result.optLong("balance", gamePoints)
                            playerScore=0; aiScore=0; finished=false; paused=false
                            resetBall(false); running=true; note="المباراة بدأت!"
                        }.onFailure { note = it.message ?: "تعذر بدء المباراة" }
                        busy = false
                    }
                }
            }, enabled = !busy && !loading, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = NeonGreen)) {
                Text(if (busy) "جارٍ التجهيز..." else "ابدأ المباراة", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { paused = !paused }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF273140))) { Text(if (paused) "متابعة" else "إيقاف") }
                Button(onClick = { running=false; paused=false; finished=false; playerScore=0; aiScore=0; resetBall(false); note="مباراة جديدة" }, colors = ButtonDefaults.buttonColors(containerColor = NeonGreen)) { Text("إعادة", color = Color.Black) }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}
