package com.alrafidain.tik

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CoinTopupScreen(repository: SupabaseRepository, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedCoins by remember { mutableLongStateOf(1000L) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var requests by remember { mutableStateOf<org.json.JSONArray?>(null) }
    val bg = Color(0xFF0B0712)
    val accent = Color(0xFF27B889)
    val packages = listOf(100L, 200L, 500L, 1000L, 2000L, 5000L, 10000L)
    val amount = selectedCoins * 20L

    fun refresh() {
        scope.launch {
            try { requests = withContext(Dispatchers.IO) { repository.loadCoinTopupRequests() } }
            catch (e: Exception) { message = e.message ?: "تعذر تحميل الطلبات" }
        }
    }
    LaunchedEffect(Unit) { refresh() }

    Column(Modifier.fillMaxSize().background(bg).statusBarsPadding().verticalScroll(rememberScrollState()).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("رجوع", color = Color.White) }
            Text("شحن المحفظة", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Text("اختر باقة الماسات", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 16.dp, bottom = 10.dp))
        packages.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { pack ->
                    val chosen = selectedCoins == pack
                    Card(
                        modifier = Modifier.weight(1f).padding(bottom = 10.dp).clickable { selectedCoins = pack },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = if (chosen) Color(0xFF174B3D) else Color(0xFF21172B)),
                        border = if (chosen) androidx.compose.foundation.BorderStroke(2.dp, accent) else null
                    ) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("%,d".format(pack), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                            Text("ماسة", color = Color(0xFFD1C5DA), fontSize = 13.sp)
                            Text("%,d د.ع".format(pack * 20L), color = Color(0xFFFFD36A), fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF21172B)),
            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("ملخص طلبك", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("%,d ماسة".format(selectedCoins), color = accent, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(top = 8.dp))
                Text("السعر: %,d دينار عراقي".format(amount), color = Color.White, fontSize = 17.sp)
                Text("السعر ثابت: كل 100 ماسة = 2,000 دينار", color = Color(0xFFD1C5DA), fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp))
                Button(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        message = null
                        scope.launch {
                            try {
                                val requestId = withContext(Dispatchers.IO) {
                                    repository.createCoinTopupRequest(selectedCoins, amount, "manual", "")
                                }
                                val text = "مرحباً، أريد شحن محفظتي في تطبيق الرافدين تيك.%0Aرقم الطلب: $requestId%0Aعدد الماسات: $selectedCoins%0Aالمبلغ: $amount دينار عراقي.%0Aسأرفق وصل التحويل هنا، يرجى مراجعة الطلب."
                                val uri = Uri.parse("https://wa.me/9647723756476?text=$text")
                                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                message = "تم إنشاء الطلب. أرسل الوصل داخل واتساب حتى تراجعه الإدارة."
                                refresh()
                            } catch (e: Exception) {
                                message = e.message ?: "تعذر إنشاء طلب الشحن"
                            } finally { busy = false }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp).height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    shape = RoundedCornerShape(28.dp)
                ) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text("إرسال الطلب وفتح واتساب", color = Color.White, fontSize = 16.sp)
                }
                Text("أرفق صورة الوصل في واتساب بعد فتح المحادثة. لا ترسل OTP أو الرقم السري أو CVV. لا تُضاف الماسات إلا بعد تدقيق الوصل وموافقة الإدارة.",
                    color = Color(0xFFFFD36A), fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            }
        }
        message?.let { Text(it, color = Color(0xFFFFD36A), modifier = Modifier.padding(top = 10.dp)) }
        Spacer(Modifier.height(20.dp))
        Text("طلبات الشحن السابقة", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        val rows = requests
        if (rows == null || rows.length() == 0) Text("ماكو طلبات شحن حالياً", color = Color(0xFFBBAACB), modifier = Modifier.padding(top = 8.dp))
        else for (i in 0 until rows.length()) {
            val item = rows.optJSONObject(i) ?: continue
            Card(Modifier.fillMaxWidth().padding(top = 8.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF21172B))) {
                Column(Modifier.padding(12.dp)) {
                    Text("%,d ماسة • %,d د.ع".format(item.optLong("coins"), item.optLong("amount_iqd")),
                        color = Color.White, fontWeight = FontWeight.Bold)
                    Text("الحالة: " + when(item.optString("status")) {
                        "pending" -> "قيد المراجعة"; "approved" -> "تمت الموافقة"; "rejected" -> "مرفوض"; else -> item.optString("status")
                    }, color = Color(0xFFFFD36A))
                    Text(item.optString("created_at"), color = Color(0xFFBBAACB), fontSize = 11.sp)
                }
            }
        }
    }
}
