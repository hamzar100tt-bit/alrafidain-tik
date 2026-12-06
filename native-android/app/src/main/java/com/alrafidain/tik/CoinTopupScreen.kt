package com.alrafidain.tik

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
    var coins by remember { mutableStateOf("1000") }
    var amount by remember { mutableStateOf("") }
    var reference by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var requests by remember { mutableStateOf<org.json.JSONArray?>(null) }
    val bg = Color(0xFF0B0712)
    val accent = Color(0xFF27B889)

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
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF21172B)), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("طريقة الشحن اليدوي", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("حوّل المبلغ إلى جهة الشحن المعتمدة، ثم أرسل وصل التحويل على واتساب. لا تُضاف العملات إلا بعد مراجعة الإدارة.", color = Color(0xFFD1C5DA), modifier = Modifier.padding(top = 8.dp))
                Button(onClick = {
                    val uri = Uri.parse("https://wa.me/9647723765476?text=" + Uri.encode("مرحباً، أريد شحن محفظتي في الرافدين تيك."))
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), colors = ButtonDefaults.buttonColors(containerColor = accent)) {
                    Text("إرسال وصل التحويل عبر واتساب", color = Color.White)
                }
                Text("ملاحظة: لا ترسل رمز OTP أو الرقم السري أو CVV لأي شخص.", color = Color(0xFFFFD36A), fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("إرسال طلب شحن", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = coins, onValueChange = { coins = it.filter(Char::isDigit).take(9) }, label = { Text("عدد العملات") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = amount, onValueChange = { amount = it.filter(Char::isDigit).take(12) }, label = { Text("المبلغ بالدينار العراقي") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        OutlinedTextField(value = reference, onValueChange = { reference = it.take(120) }, label = { Text("رقم مرجع التحويل (اختياري)") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        Button(enabled = !busy && coins.toLongOrNull()?.let { it > 0 } == true && amount.toLongOrNull()?.let { it > 0 } == true,
            onClick = {
                busy = true; message = null
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { repository.createCoinTopupRequest(coins.toLong(), amount.toLong(), "mastercard", reference) }
                        message = "تم إرسال طلب الشحن. الرصيد ينتظر موافقة الإدارة."
                        refresh()
                    } catch (e: Exception) { message = e.message ?: "تعذر إرسال الطلب" }
                    finally { busy = false }
                }
            }, modifier = Modifier.fillMaxWidth().padding(top = 12.dp), colors = ButtonDefaults.buttonColors(containerColor = accent)) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = Color.White) else Text("إرسال الطلب")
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
                    Text("${item.optLong("coins")} عملة • ${item.optLong("amount_iqd")} د.ع", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("الحالة: " + when(item.optString("status")) { "pending" -> "قيد المراجعة"; "approved" -> "تمت الموافقة"; "rejected" -> "مرفوض"; else -> item.optString("status") }, color = Color(0xFFFFD36A))
                    Text(item.optString("created_at"), color = Color(0xFFBBAACB), fontSize = 11.sp)
                }
            }
        }
    }
}
