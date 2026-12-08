package com.alrafidain.tik

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val YummySymbols = listOf("🍒", "🍋", "🍉", "🍇", "🍊", "🍓", "🍍", "⭐")
private val YummyGold = Color(0xFFFFD66B)

@Composable
fun YummyGameScreen(onBack: () -> Unit) {
    var credits by rememberSaveable { mutableIntStateOf(1000) }
    var bet by rememberSaveable { mutableIntStateOf(5) }
    var lines by rememberSaveable { mutableIntStateOf(5) }
    var reels by remember { mutableStateOf(List(15) { YummySymbols.random() }) }
    var spinning by remember { mutableStateOf(false) }
    var result by rememberSaveable { mutableStateOf("اختَر الخطوط وقيمة اللعب ثم ابدأ") }
    var lastWin by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF210D35), Color(0xFF090713))))
        .statusBarsPadding().navigationBarsPadding().padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
            Text("YUMMY", Modifier.weight(1f), color = YummyGold, fontSize = 25.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            Text("🍒", fontSize = 25.sp)
        }
        Text("لعبة ترفيهية • رصيد افتراضي فقط", color = Color(0xFFFFE8B0), fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().background(Color(0xFF3A1D50), RoundedCornerShape(16.dp)).padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween) {
            Column { Text("رصيد اللعبة", color = Color.White); Text("💎 $credits", color = YummyGold, fontSize = 24.sp, fontWeight = FontWeight.Black) }
            Column(horizontalAlignment = Alignment.End) { Text("آخر فوز", color = Color.White); Text("$lastWin نقطة", color = YummyGold) }
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(5) { col ->
                Column(Modifier.weight(1f).background(Color(0xFFFFF3D5), RoundedCornerShape(9.dp)).padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    repeat(3) { row -> Text(reels[row * 5 + col], fontSize = 27.sp, modifier = Modifier.padding(vertical = 6.dp)) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(result, color = YummyGold, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        Text("عدد الخطوط", color = Color.White, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(1, 3, 5, 7, 10).forEach { n ->
                FilterChip(selected = lines == n, onClick = { lines = n }, enabled = !spinning, label = { Text("$n") })
            }
        }
        Text("قيمة النقطة لكل خط", color = Color.White, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { bet = (bet - 1).coerceAtLeast(1) }, enabled = !spinning) { Icon(Icons.Default.Remove, null, tint = Color.White) }
            Text("$bet", color = YummyGold, fontSize = 22.sp, fontWeight = FontWeight.Black)
            IconButton(onClick = { bet = (bet + 1).coerceAtMost(100) }, enabled = !spinning) { Icon(Icons.Default.Add, null, tint = Color.White) }
        }
        Text("تكلفة الجولة: \${bet * lines} نقطة افتراضية", color = Color.White.copy(alpha = .75f), fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        Button(onClick = {
            val cost = bet * lines
            if (!spinning && credits >= cost) {
                spinning = true
                credits -= cost
                lastWin = 0
                scope.launch {
                    repeat(8) { reels = List(15) { YummySymbols.random() }; delay(90) }
                    val final = List(15) { YummySymbols.random() }
                    reels = final
                    val paylines = listOf(
                        listOf(5,6,7,8,9), listOf(0,1,2,3,4), listOf(10,11,12,13,14),
                        listOf(0,6,7,8,14), listOf(10,6,7,8,4), listOf(0,1,7,13,14),
                        listOf(5,1,2,3,9), listOf(10,11,7,3,4), listOf(0,6,12,8,14),
                        listOf(10,6,2,8,4)
                    )
                    var payout = 0
                    paylines.take(lines).forEach { line ->
                        val symbol = final[line[0]]
                        val count = line.takeWhile { final[it] == symbol }.size
                        if (count >= 3) payout += bet * when (count) { 3 -> 2; 4 -> 5; else -> 12 }
                    }
                    lastWin = payout
                    credits += payout
                    result = if (payout > 0) "مبروك! ربحت $payout نقطة افتراضية 🎉" else "حظ أوفر بالجولة القادمة"
                    spinning = false
                }
            } else if (credits < cost) result = "رصيدك الافتراضي غير كافٍ"
        }, enabled = !spinning && credits >= bet * lines, modifier = Modifier.fillMaxWidth().height(54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = YummyGold, contentColor = Color(0xFF271333)),
            shape = RoundedCornerShape(16.dp)) {
            Text(if (spinning) "جاري الدوران..." else "🎰 ابدأ اللعب", fontSize = 19.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.height(10.dp))
        Text("الرصيد افتراضي للتسلية فقط، لا يُشحن ولا يُسحب ولا يُحوّل إلى أموال أو ماسات.",
            color = Color.White.copy(alpha = .65f), fontSize = 10.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.weight(1f))
        Text("ALRAFIDAIN TIK • MINI GAMES", color = Color.White.copy(alpha = .35f), fontSize = 9.sp)
    }
}