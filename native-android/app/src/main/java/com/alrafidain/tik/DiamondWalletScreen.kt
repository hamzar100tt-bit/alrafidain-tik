package com.alrafidain.tik

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
fun DiamondWalletScreen(repository: SupabaseRepository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var balance by remember { mutableLongStateOf(0L) }
    var amountText by remember { mutableStateOf("100") }
    var requests by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    var isAdmin by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            loading = true
            try {
                val result = withContext(Dispatchers.IO) {
                    Triple(repository.loadProfile(), repository.loadDiamondCashouts(), repository.isAdmin())
                }
                balance = result.first.optLong("earned_diamond_balance", 0L)
                requests = (0 until result.second.length()).mapNotNull { result.second.optJSONObject(it) }
                isAdmin = result.third
                message = null
            } catch (e: Exception) { message = e.message ?: "تعذر تحميل المحفظة" }
            finally { loading = false }
        }
    }
    LaunchedEffect(Unit) { refresh() }
    val diamonds = amountText.toLongOrNull() ?: 0L
    val valid = diamonds in 100L..10000L && diamonds % 100L == 0L
    val payout = if (valid) (diamonds / 100L) * 2000L else 0L

    Column(Modifier.fillMaxSize().background(Color(0xFFF7F7F8)).statusBarsPadding().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "رجوع") }
            Text("بيع الماسات للوكيل", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = { refresh() }) { Icon(Icons.Default.Refresh, "تحديث") }
        }
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(18.dp)).padding(16.dp)) {
                Text("رصيد الماسات المستحقة", color = Color.Gray)
                Text("$balance ماسة", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF198A68))
                Text("كل 100 ماسة = 2,000 دينار عراقي", fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = amountText, onValueChange = { amountText = it.filter(Char::isDigit).take(5) },
                    label = { Text("عدد الماسات") }, supportingText = { Text("من 100 إلى 10,000 وبمضاعفات 100") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                Text("المبلغ: ${if (valid) "%,d".format(payout) else "—"} دينار عراقي",
                    modifier = Modifier.padding(vertical = 10.dp), fontWeight = FontWeight.Bold)
                Button(
                    onClick = {
                        scope.launch {
                            busy = true
                            try {
                                val id = withContext(Dispatchers.IO) { repository.requestDiamondCashout(diamonds) }
                                message = "تم إرسال طلب البيع. رقم الطلب: $id"
                                amountText = "100"
                                refresh()
                            } catch (e: Exception) { message = e.message ?: "تعذر إرسال الطلب" }
                            finally { busy = false }
                        }
                    },
                    enabled = !busy && valid && diamonds <= balance,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF198A68))
                ) { if (busy) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White) else Text("إرسال طلب البيع للوكيل") }
                Text("تُحجز الماسات عند إرسال الطلب، ويُسلّم المبلغ بعد مراجعة الوكيل.", fontSize = 12.sp, color = Color.Gray)
            }
            message?.let { Text(it, color = Color(0xFF8A3150), modifier = Modifier.padding(vertical = 8.dp)) }
            Text(if (isAdmin) "طلبات بيع الماسات — لوحة الوكيل" else "سجل طلباتي",
                fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(vertical = 12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(requests, key = { it.optString("id") }) { item ->
                    val status = item.optString("status")
                    val label = when (status) {
                        "pending" -> "قيد المراجعة"
                        "approved" -> "تمت الموافقة — بانتظار التسليم"
                        "paid" -> "تم تسليم المبلغ"
                        "rejected" -> "مرفوض — تمت إعادة الماسات"
                        else -> status
                    }
                    Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(14.dp)).padding(12.dp)) {
                        Text("${item.optLong("diamonds")} ماسة • ${item.optLong("amount_iqd")} د.ع", fontWeight = FontWeight.Bold)
                        Text(label, color = if (status == "paid") Color(0xFF198A68) else Color(0xFF8A6500))
                        if (item.optString("agent_note").isNotBlank()) Text(item.optString("agent_note"), fontSize = 12.sp)
                        if (isAdmin && status in setOf("pending", "approved")) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (status == "pending") OutlinedButton(onClick = {
                                    scope.launch { act(item, "approve", repository, ::refresh, { message = it }, { busy = it }) }
                                }) { Text("موافقة") }
                                if (status == "approved") Button(onClick = {
                                    scope.launch { act(item, "paid", repository, ::refresh, { message = it }, { busy = it }) }
                                }) { Text("تم التسليم") }
                                OutlinedButton(onClick = {
                                    scope.launch { act(item, "reject", repository, ::refresh, { message = it }, { busy = it }) }
                                }) { Text("رفض وإرجاع") }
                            }
                        }
                    }
                }
            }
        }
    }
}

private suspend fun act(
    item: JSONObject, action: String, repository: SupabaseRepository,
    refresh: () -> Unit, setMessage: (String?) -> Unit, setBusy: (Boolean) -> Unit
) {
    setBusy(true)
    try {
        withContext(Dispatchers.IO) { repository.reviewDiamondCashout(item.optString("id"), action, if (action == "reject") "تم رفض الطلب" else "") }
        refresh()
    } catch (e: Exception) { setMessage(e.message ?: "تعذر تنفيذ الإجراء") }
    finally { setBusy(false) }
}
