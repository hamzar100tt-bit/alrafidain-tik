package com.alrafidain.tik

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GamesHubScreen(onBack: () -> Unit, onPlayFruit: () -> Unit) {
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF06152C), Color(0xFF102D55), Color(0xFF07101F))))
            .statusBarsPadding()
    ) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color.White)
                }
                Column {
                    Text("مركز الألعاب", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    Text("اختَر لعبتك وابدأ التحدي", color = Color(0xFFB8CBE5), fontSize = 13.sp)
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = Color(0xFF142B4B),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF73CFFF).copy(alpha = .5f))
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        Modifier.size(116.dp).clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFF1C8CCB), Color(0xFF5A2DA5)))),
                        contentAlignment = Alignment.Center
                    ) { Text("🍓🍒🍌", fontSize = 31.sp, textAlign = TextAlign.Center) }
                    Text("لعبة الفواكه", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black)
                    Text("دوّر الرموز، اكتشف المكافآت، وتابع رصيد اللعبة الخاص بك.", color = Color(0xFFD1DDF0), fontSize = 13.sp, textAlign = TextAlign.Center)
                    Button(
                        onClick = onPlayFruit,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3157))
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(7.dp))
                        Text("تشغيل لعبة الفواكه", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF0E203A),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = .08f))
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.SportsEsports, contentDescription = null, tint = Color(0xFF7ED8FF), modifier = Modifier.size(27.dp))
                    Text("رصيد الألعاب منفصل عن ماسات الدعم والهدايا.", color = Color(0xFFCAD8EA), fontSize = 12.sp)
                }
            }
        }
    }
}
