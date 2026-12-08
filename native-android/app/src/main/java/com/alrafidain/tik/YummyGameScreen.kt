package com.alrafidain.tik

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val YummySymbols = listOf("🍒","🍋","🍉","🍇","🍊","🍓","🍍","⭐","🍌","🍀")
private val YummyGold = Color(0xFFFFD52E)

@Composable
fun YummyGameScreen(onBack: () -> Unit) {
    var credits by rememberSaveable { mutableIntStateOf(1000) }
    var bet by rememberSaveable { mutableIntStateOf(1) }
    var lines by rememberSaveable { mutableIntStateOf(1) }
    var reels by remember { mutableStateOf(List(15) { YummySymbols.random() }) }
    var spinning by remember { mutableStateOf(false) }
    var fast by rememberSaveable { mutableStateOf(true) }
    var auto by rememberSaveable { mutableStateOf(false) }
    var lastWin by rememberSaveable { mutableIntStateOf(0) }
    var message by rememberSaveable { mutableStateOf("حظاً سعيداً!") }
    val scope = rememberCoroutineScope()
    val cost = bet * lines

    fun spin() {
        if (spinning) return
        if (credits < cost) { message = "رصيد اللعبة الافتراضي غير كافٍ"; return }
        spinning = true
        credits -= cost
        lastWin = 0
        message = "تدور البكرات..."
        scope.launch {
            val finalGrid = List(15) { YummySymbols.random() }
            for (col in 0..4) {
                val until = if (fast) 550L else 1000L
                val tick = if (fast) 55L else 90L
                var elapsed = 0L
                while (elapsed < until) {
                    val temp = reels.toMutableList()
                    for (row in 0..2) temp[row * 5 + col] = YummySymbols.random()
                    reels = temp
                    delay(tick)
                    elapsed += tick
                }
                val stopped = reels.toMutableList()
                for (row in 0..2) stopped[row * 5 + col] = finalGrid[row * 5 + col]
                reels = stopped
                delay(if (fast) 120L else 250L)
            }
            val ways = listOf(
                listOf(5,6,7,8,9), listOf(0,1,2,3,4), listOf(10,11,12,13,14),
                listOf(0,6,12,8,4), listOf(10,6,2,8,14), listOf(0,1,7,13,14),
                listOf(5,1,2,3,9), listOf(10,11,7,3,4), listOf(0,6,7,8,14), listOf(10,6,7,8,4)
            )
            var win = 0
            ways.take(lines).forEach { path ->
                val symbol = finalGrid[path[0]]
                val count = path.takeWhile { finalGrid[it] == symbol }.size
                if (count >= 3) win += bet * when (count) { 3 -> 3; 4 -> 8; else -> 20 }
            }
            lastWin = win
            credits += win
            message = if (win > 0) "مبروك! فزت ${win} نقطة 🎉" else "حظ أوفر بالجولة القادمة"
            spinning = false
            if (auto && credits >= cost) { delay(600); spin() }
        }
    }

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF00BDF5),Color(0xFF83E8F7),Color(0xFFEAFBFF))))
        .statusBarsPadding().navigationBarsPadding().padding(horizontal=12.dp, vertical=6.dp),
        horizontalAlignment=Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
            Text("🍒",fontSize=24.sp)
            Text("YUMMY",Modifier.weight(1f),textAlign=TextAlign.Center,color=Color(0xFF123B80),fontSize=24.sp,fontWeight=FontWeight.Black)
            IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,null,tint=Color(0xFF123B80))}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            Surface(color=Color(0xFF0647B5),shape=RoundedCornerShape(20.dp)){Text("＋  💎 ${credits}",Modifier.padding(9.dp),color=Color.White,fontSize=19.sp,fontWeight=FontWeight.Black)}
            listOf("📊","🎵","◷","?","⌂").forEach { Surface(color=Color(0xFF087DEB),shape=CircleShape,border=androidx.compose.foundation.BorderStroke(2.dp,Color.White)){Text(it,Modifier.padding(9.dp),color=Color.White)} }
        }
        Spacer(Modifier.height(10.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Brush.verticalGradient(listOf(Color(0xFF1C78E7),Color(0xFF063D9D))))
            .border(4.dp,Color(0xFF79D6FF),RoundedCornerShape(28.dp)).padding(9.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Text("👑  YUMMY  👑",color=YummyGold,fontSize=34.sp,fontWeight=FontWeight.Black)
            Text("JACKPOT  ${credits * 37 + 1280}",Modifier.fillMaxWidth().background(Color(0xFF092A86),RoundedCornerShape(8.dp)).padding(8.dp),
                color=YummyGold,fontSize=23.sp,fontWeight=FontWeight.Black,textAlign=TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFFFF8DE))
                .border(3.dp,Color(0xFF9BD9FF),RoundedCornerShape(8.dp))) {
                Row(Modifier.fillMaxSize()) {
                    repeat(5) { col ->
                        Column(Modifier.weight(1f).fillMaxHeight().background(if(col%2==0) Color(0xFFFFF8E7) else Color(0xFFFFF0C9)),
                            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.SpaceEvenly) {
                            repeat(3) { row -> Text(reels[row*5+col],fontSize=37.sp) }
                        }
                    }
                }
                Canvas(Modifier.fillMaxSize()) {
                    val paths=listOf(
                        listOf(.1f to .5f,.3f to .5f,.5f to .5f,.7f to .5f,.9f to .5f),
                        listOf(.1f to .17f,.3f to .17f,.5f to .17f,.7f to .17f,.9f to .17f),
                        listOf(.1f to .83f,.3f to .83f,.5f to .83f,.7f to .83f,.9f to .83f),
                        listOf(.1f to .17f,.3f to .5f,.5f to .83f,.7f to .5f,.9f to .17f),
                        listOf(.1f to .83f,.3f to .5f,.5f to .17f,.7f to .5f,.9f to .83f),
                        listOf(.1f to .17f,.3f to .17f,.5f to .5f,.7f to .83f,.9f to .83f),
                        listOf(.1f to .83f,.3f to .83f,.5f to .5f,.7f to .17f,.9f to .17f),
                        listOf(.1f to .5f,.3f to .17f,.5f to .17f,.7f to .17f,.9f to .5f),
                        listOf(.1f to .5f,.3f to .83f,.5f to .83f,.7f to .83f,.9f to .5f),
                        listOf(.1f to .17f,.3f to .5f,.5f to .5f,.7f to .5f,.9f to .83f))
                    paths.take(lines).forEach { p -> for(i in 0 until p.lastIndex) drawLine(Color(0xCCFFF000),
                        Offset(p[i].first*size.width,p[i].second*size.height),Offset(p[i+1].first*size.width,p[i+1].second*size.height),3.dp.toPx()) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth().background(Color(0xFF1264CF),RoundedCornerShape(8.dp)).padding(5.dp),
                horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                Text("💎 إجمالي التكلفة",color=Color.White,fontSize=12.sp)
                Text("${cost} 💎",color=YummyGold,fontSize=17.sp,fontWeight=FontWeight.Bold)
                Text("الخطوط",color=Color.White,fontSize=12.sp)
                Row(verticalAlignment=Alignment.CenterVertically) {
                    IconButton(onClick={lines=(lines-1).coerceAtLeast(1)},enabled=!spinning){Icon(Icons.Default.Remove,null,tint=Color.White)}
                    Text("${lines}",color=YummyGold,fontSize=18.sp,fontWeight=FontWeight.Bold)
                    IconButton(onClick={lines=(lines+1).coerceAtMost(10)},enabled=!spinning){Icon(Icons.Default.Add,null,tint=Color.White)}
                }
            }
        }
        Text(message,Modifier.padding(5.dp),color=Color(0xFF704000),fontSize=15.sp,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center) {
            IconButton(onClick={bet=(bet-1).coerceAtLeast(1)},enabled=!spinning){Icon(Icons.Default.Remove,null,tint=Color(0xFF123B80))}
            Text("قيمة اللعب  ${bet}",color=Color(0xFF123B80),fontSize=18.sp,fontWeight=FontWeight.Black)
            IconButton(onClick={bet=(bet+1).coerceAtMost(100)},enabled=!spinning){Icon(Icons.Default.Add,null,tint=Color(0xFF123B80))}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
            Button(onClick={spin()},enabled=!spinning && credits>=cost,modifier=Modifier.weight(1.5f).height(68.dp),
                shape=RoundedCornerShape(18.dp),colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFF02D24))) {
                Text(if(spinning) "⏳ دوران..." else "🎰 دوران",fontSize=24.sp,fontWeight=FontWeight.Black,color=Color.White)
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Button(onClick={auto=!auto},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFFF9800))) {
                    Text(if(auto) "إيقاف التلقائي" else "تفعيل التلقائي",fontSize=11.sp)
                }
                Button(onClick={fast=!fast},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF087DEB))) {
                    Text(if(fast) "✓ الوضع السريع" else "الوضع العادي",fontSize=11.sp)
                }
            }
        }
        Text("آخر فوز: ${lastWin} نقطة افتراضية",color=Color(0xFF123B80),fontSize=12.sp)
        Text("الرصيد افتراضي للتسلية فقط، لا يُشحن ولا يُسحب ولا يتحول إلى أموال أو ماسات.",color=Color(0xFF23456D),
            fontSize=10.sp,textAlign=TextAlign.Center,modifier=Modifier.padding(top=7.dp))
        Spacer(Modifier.weight(1f,fill=false))
        Text("ALRAFIDAIN TIK • MINI GAMES",color=Color(0xFF47728C),fontSize=9.sp)
    }
}
