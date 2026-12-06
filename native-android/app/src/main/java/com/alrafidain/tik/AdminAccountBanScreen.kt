package com.alrafidain.tik

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import org.json.JSONObject

@Composable
fun AdminAccountBanScreen(repository: SupabaseRepository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SupabaseRepository.DiscoverProfile>>(emptyList()) }
    var selected by remember { mutableStateOf<SupabaseRepository.DiscoverProfile?>(null) }
    var activeBan by remember { mutableStateOf<JSONObject?>(null) }
    var duration by remember { mutableStateOf("hour") }
    var reason by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val bg = Color(0xFF0B0712)

    LaunchedEffect(selected?.id) {
        val user = selected ?: return@LaunchedEffect
        loading = true
        activeBan = null
        try { activeBan = withContext(Dispatchers.IO) { repository.loadAdminAccountBan(user.id) } }
        catch (e: Exception) { message = e.message ?: "تعذر تحميل حالة الحظر" }
        finally { loading = false }
    }

    Column(Modifier.fillMaxSize().background(bg).statusBarsPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Text("‹", color = Color.White, fontSize = 32.sp) }
            Text("إدارة حظر الحسابات", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        OutlinedTextField(
            value = query, onValueChange = { query = it; selected = null; activeBan = null },
            modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("ابحث بالاسم أو اسم المستخدم") }
        )
        Button(enabled = query.trim().length >= 2 && !loading, onClick = {
            loading = true; message = null
            scope.launch {
                try { results = withContext(Dispatchers.IO) { repository.searchProfiles(query.trim()) } }
                catch (e: Exception) { message = e.message ?: "تعذر البحث" }
                finally { loading = false }
            }
        }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text(if (loading) "جاري البحث..." else "بحث عن الحساب")
        }

        selected?.let { user ->
            Card(Modifier.fillMaxWidth().padding(top = 12.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF21172B))) {
                Column(Modifier.padding(14.dp)) {
                    Text("الحساب المحدد", color = Color(0xFFFFD36A), fontWeight = FontWeight.Bold)
                    Text(user.displayName, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("@${user.username}", color = Color.LightGray, fontSize = 12.sp)
                    when {
                        loading -> CircularProgressIndicator(color = Color(0xFFFFD36A), modifier = Modifier.padding(8.dp))
                        activeBan != null -> {
                            Text("الحساب محظور حالياً", color = Color(0xFFFF8A8A), fontWeight = FontWeight.Bold)
                            Text("السبب: ${activeBan?.optString("reason")}", color = Color.White)
                            Text("المدة: ${when(activeBan?.optString("duration_key")) {
                                "hour" -> "ساعة"; "month" -> "شهر"; "year" -> "سنة"; "permanent" -> "دائم"; else -> "—"
                            }}", color = Color.LightGray)
                            Text("ينتهي: ${activeBan?.optString("expires_at")?.takeIf { !it.isNullOrBlank() } ?: "دون انتهاء"}",
                                color = Color.LightGray, fontSize = 12.sp)
                            Button(enabled = !busy, onClick = {
                                busy = true; message = null
                                scope.launch {
                                    try {
                                        withContext(Dispatchers.IO) { repository.adminLiftAccountBan(user.id) }
                                        activeBan = null
                                        message = "تم فك الحظر عن الحساب"
                                    } catch (e: Exception) { message = e.message ?: "تعذر فك الحظر" }
                                    finally { busy = false }
                                }
                            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF198A68))) {
                                Text(if (busy) "جارٍ..." else "فك الحظر")
                            }
                        }
                        else -> {
                            Text("لا يوجد حظر فعال", color = Color(0xFF70D6A9), fontWeight = FontWeight.Bold)
                            Text("مدة الحظر", color = Color.White, modifier = Modifier.padding(top = 8.dp))
                            listOf("hour" to "ساعة", "month" to "شهر", "year" to "سنة", "permanent" to "دائم").forEach { (key, label) ->
                                Row(Modifier.fillMaxWidth().clickable { duration = key }.padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = duration == key, onClick = { duration = key })
                                    Text(label, color = Color.White)
                                }
                            }
                            OutlinedTextField(value = reason, onValueChange = { reason = it.take(250) },
                                modifier = Modifier.fillMaxWidth(), label = { Text("سبب الحظر") }, minLines = 2)
                            Button(enabled = !busy && reason.trim().length >= 3, onClick = {
                                busy = true; message = null
                                scope.launch {
                                    try {
                                        withContext(Dispatchers.IO) { repository.adminSetAccountBan(user.id, duration, reason.trim()) }
                                        activeBan = withContext(Dispatchers.IO) { repository.loadAdminAccountBan(user.id) }
                                        message = "تم تسجيل الحظر"
                                    } catch (e: Exception) { message = e.message ?: "تعذر حظر الحساب" }
                                    finally { busy = false }
                                }
                            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF9B3549))) {
                                Text(if (busy) "جارٍ التنفيذ..." else "تأكيد حظر الحساب")
                            }
                        }
                    }
                }
            }
        }
        message?.let { Text(it, color = Color(0xFFFFD36A), modifier = Modifier.padding(top = 10.dp)) }
        if (selected == null) {
            LazyColumn(Modifier.weight(1f).padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(results, key = { it.id }) { user ->
                    Row(Modifier.fillMaxWidth().background(Color(0xFF21172B), RoundedCornerShape(12.dp))
                        .clickable { selected = user }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(user.displayName, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("@${user.username}", color = Color(0xFFCAB8D9), fontSize = 12.sp)
                        }
                        Text("اختيار", color = Color(0xFFFFD36A))
                    }
                }
            }
        }
    }
}
