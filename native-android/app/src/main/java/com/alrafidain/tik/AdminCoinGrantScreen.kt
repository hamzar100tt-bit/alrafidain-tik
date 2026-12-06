package com.alrafidain.tik

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AdminCoinGrantScreen(repository: SupabaseRepository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SupabaseRepository.DiscoverProfile>>(emptyList()) }
    var selected by remember { mutableStateOf<SupabaseRepository.DiscoverProfile?>(null) }
    var selectedBalance by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var balanceLoading by remember { mutableStateOf(false) }
    var coins by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("شحن يدوي من الإدارة") }
    var loading by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val bg = Color(0xFF0B0712)

    Column(Modifier.fillMaxSize().background(bg).statusBarsPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Text("‹", color = Color.White, fontSize = 32.sp) }
            Text("إضافة عملات للحساب", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        OutlinedTextField(value = query, onValueChange = { query = it; selected = null; selectedBalance = null; message = null },
            modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("ابحث بالاسم أو اسم المستخدم") })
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
            LaunchedEffect(user.id) {
                balanceLoading = true
                selectedBalance = null
                try { selectedBalance = withContext(Dispatchers.IO) { repository.loadAdminAccountBalances(user.id) } }
                catch (e: Exception) { message = e.message ?: "تعذر تحميل الرصيد" }
                finally { balanceLoading = false }
            }
            Card(Modifier.fillMaxWidth().padding(top = 12.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF21172B))) {
                Column(Modifier.padding(14.dp)) {
                    Text("الحساب المحدد", color = Color(0xFFFFD36A), fontWeight = FontWeight.Bold)
                    Text(user.displayName, color = Color.White, fontSize = 18.sp)
                    Text("@${user.username} • ${user.id}", color = Color.LightGray, fontSize = 11.sp)
                    if (balanceLoading) {
                        LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp))
                    } else {
                        Text("رصيد العملات: ${selectedBalance?.optLong("coin_balance")?.toString() ?: "—"}",
                            color = Color(0xFF70D6A9), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
                        Text("الماسات المستحقة: ${selectedBalance?.optLong("earned_diamond_balance")?.toString() ?: "—"}",
                            color = Color(0xFFFFD36A), fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(value = coins, onValueChange = { coins = it.filter(Char::isDigit).take(12) },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("عدد العملات") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(value = note, onValueChange = { note = it.take(160) },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp), label = { Text("ملاحظة الإدارة") })
                    Button(enabled = !busy && coins.toLongOrNull()?.let { it > 0 } == true,
                        onClick = {
                            busy = true; message = null
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { repository.adminGrantCoins(user.id, coins.toLong(), note) }
                                    message = "تمت إضافة العملات للحساب المحدد"
                                    coins = ""
                                } catch (e: Exception) { message = e.message ?: "تعذرت إضافة العملات" }
                                finally { busy = false }
                            }
                        }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF198A68))) {
                        Text(if (busy) "جارٍ التنفيذ..." else "تأكيد إضافة العملات")
                    }
                }
            }
        }
        message?.let { Text(it, color = Color(0xFFFFD36A), modifier = Modifier.padding(top = 10.dp)) }
        if (selected == null) {
            LazyColumn(Modifier.weight(1f).padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(results, key = { it.id }) { user ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF21172B))
                        .clickable { selected = user }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(user.displayName, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("@${user.username}", color = Color(0xFFCAB8D9), fontSize = 12.sp)
                            Text(user.id, color = Color.Gray, fontSize = 10.sp)
                        }
                        Text("اختيار", color = Color(0xFFFFD36A))
                    }
                }
            }
        }
    }
}
