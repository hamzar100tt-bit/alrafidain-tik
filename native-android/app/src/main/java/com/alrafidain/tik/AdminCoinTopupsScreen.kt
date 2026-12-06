package com.alrafidain.tik

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AdminCoinTopupsScreen(repository: SupabaseRepository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var requests by remember { mutableStateOf<List<org.json.JSONObject>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var busyId by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    val bg = Color(0xFF0B0712)

    fun refresh() {
        scope.launch {
            loading = true
            try {
                val rows = withContext(Dispatchers.IO) { repository.loadCoinTopupRequests() }
                requests = (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }
            } catch (e: Exception) {
                message = e.message ?: "تعذر تحميل طلبات الشحن"
            } finally { loading = false }
        }
    }
    LaunchedEffect(Unit) { refresh() }

    Column(Modifier.fillMaxSize().background(bg).statusBarsPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Text("‹", color = Color.White, fontSize = 32.sp) }
            Text("طلبات شحن العملات", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { refresh() }) { Text("تحديث", color = Color(0xFFFFD36A)) }
        }
        message?.let { Text(it, color = Color(0xFFFFD36A), modifier = Modifier.padding(vertical = 8.dp)) }
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color(0xFF27B889))
            }
            requests.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("ماكو طلبات شحن حالياً", color = Color.LightGray)
            }
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(requests, key = { it.optString("id") }) { item ->
                    val id = item.optString("id")
                    val status = item.optString("status")
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF21172B)),
                        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text("${item.optLong("coins")} عملة • ${item.optLong("amount_iqd")} د.ع",
                                color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text("الحساب: " + item.optString("user_id"), color = Color(0xFFCAB8D9), fontSize = 11.sp)
                            Text("طريقة الدفع: " + item.optString("payment_method"), color = Color.LightGray)
                            val ref = item.optString("provider_reference")
                            if (ref.isNotBlank()) Text("مرجع التحويل: $ref", color = Color.LightGray)
                            Text("الحالة: " + when(status) {
                                "pending" -> "قيد المراجعة"
                                "approved" -> "تمت الموافقة"
                                "rejected" -> "مرفوض"
                                else -> status
                            }, color = Color(0xFFFFD36A), modifier = Modifier.padding(top = 4.dp))
                            Text(item.optString("created_at"), color = Color.Gray, fontSize = 10.sp)
                            if (status == "pending") {
                                Row(Modifier.fillMaxWidth().padding(top = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(enabled = busyId == null, onClick = {
                                        busyId = id; message = null
                                        scope.launch {
                                            try {
                                                withContext(Dispatchers.IO) { repository.reviewCoinTopupRequest(id, "approve") }
                                                message = "تمت الموافقة وإضافة العملات للحساب"
                                                refresh()
                                            } catch (e: Exception) { message = e.message ?: "تعذرت الموافقة" }
                                            finally { busyId = null }
                                        }
                                    }, modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF198A68))) {
                                        Text(if (busyId == id) "جارٍ..." else "موافقة وإضافة")
                                    }
                                    OutlinedButton(enabled = busyId == null, onClick = {
                                        busyId = id; message = null
                                        scope.launch {
                                            try {
                                                withContext(Dispatchers.IO) { repository.reviewCoinTopupRequest(id, "reject") }
                                                message = "تم رفض طلب الشحن"
                                                refresh()
                                            } catch (e: Exception) { message = e.message ?: "تعذر رفض الطلب" }
                                            finally { busyId = null }
                                        }
                                    }, modifier = Modifier.weight(1f)) { Text("رفض", color = Color(0xFFFF8A8A)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
