package com.alrafidain.tik

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private val FootballGold = Color(0xFFEBC96B)
private val FootballNavy = Color(0xFF0B1D31)
private val FootballCard = Color(0xFF142A42)
private val FootballGreen = Color(0xFF35E88A)
private val FootballMuted = Color(0xFFB6C4D3)

private data class FootballTeamUi(
    val id: String,
    val name: String,
    val logoUrl: String?,
    val sortOrder: Int,
    val result: String
)

private data class FootballTicketUi(
    val id: String,
    val code: String,
    val status: String,
    val entryFee: Long,
    val prize: Long,
    val roundTitle: String,
    val roundDate: String,
    val picks: List<FootballTeamUi>
)

private data class FootballTeamDraft(
    val name: String = "",
    val logoUrl: String = ""
)

// The 15 teams and their uploaded crests from the user's previous round.
// Reused as the starting list for the next round; users can select these teams after publishing.
private val DefaultFootballTeamDrafts = listOf(
    FootballTeamDraft("سيلتا فيغو", "https://gxzbgwgovtejjsmkouuv.supabase.co/storage/v1/object/public/videos/b4bc6de4-5df5-4f8c-a22b-d4a03797fddd/football/b4287e82-7715-4202-a2a8-3856724f6c75.png"),
    FootballTeamDraft("ميلان", "https://gxzbgwgovtejjsmkouuv.supabase.co/storage/v1/object/public/videos/b4bc6de4-5df5-4f8c-a22b-d4a03797fddd/football/da1ee17d-418f-456e-8d87-bc876f670503.png"),
    FootballTeamDraft("ريغا لاتيفا", "https://gxzbgwgovtejjsmkouuv.supabase.co/storage/v1/object/public/videos/b4bc6de4-5df5-4f8c-a22b-d4a03797fddd/football/a04b579e-81cb-433c-b2e2-e7727217acac.png"),
    FootballTeamDraft("خيتافي", "https://gxzbgwgovtejjsmkouuv.supabase.co/storage/v1/object/public/videos/b4bc6de4-5df5-4f8c-a22b-d4a03797fddd/football/8d8fe7c2-bf9c-4f41-b000-6742a06469cd.png"),
    FootballTeamDraft("سبارتا براغ", "https://gxzbgwgovtejjsmkouuv.supabase.co/storage/v1/object/public/videos/b4bc6de4-5df5-4f8c-a22b-d4a03797fddd/football/aa3e6f85-2247-444b-8602-784bd9086545.png"),
    FootballTeamDraft("سيليي", "https://gxzbgwgovtejjsmkouuv.supabase.co/storage/v1/object/public/videos/b4bc6de4-5df5-4f8c-a22b-d4a03797fddd/football/8499a622-b8ad-4d03-a7d0-0af732e5d5a3.png"),
    FootballTeamDraft("هوفنهايم", "https://gxzbgwgovtejjsmkouuv.supabase.co/storage/v1/object/public/videos/b4bc6de4-5df5-4f8c-a22b-d4a03797fddd/football/6988fce5-d08f-4c1a-a80a-814e2280f9e9.png"),
    FootballTeamDraft("تورنسيي", "https://gxzbgwgovtejjsmkouuv.supabase.co/storage/v1/object/public/videos/b4bc6de4-5df5-4f8c-a22b-d4a03797fddd/football/6ffb84a5-aee7-4aa8-9710-a6ebe6c250d2.png"),
    FootballTeamDraft("يايابلوك", "https://gxzbgwgovtejjsmkouuv.supabase.co/storage/v1/object/public/videos/b4bc6de4-5df5-4f8c-a22b-d4a03797fddd/football/8d89b708-aa98-442f-b8e8-7e298a2d2446.png"),
    FootballTeamDraft("موناكو", "https://gxzbgwgovtejjsmkouuv.supabase.co/storage/v1/object/public/videos/b4bc6de4-5df5-4f8c-a22b-d4a03797fddd/football/51666c04-39ca-4b88-be80-0e96ccdc8493.png"),
    FootballTeamDraft("الرياض السعودي", "https://gxzbgwgovtejjsmkouuv.supabase.co/storage/v1/object/public/videos/b4bc6de4-5df5-4f8c-a22b-d4a03797fddd/football/dc28c7bc-9c35-4d1b-8562-cd2708306333.png"),
    FootballTeamDraft("ليخ بوزنان", "https://gxzbgwgovtejjsmkouuv.supabase.co/storage/v1/object/public/videos/b4bc6de4-5df5-4f8c-a22b-d4a03797fddd/football/f1132c44-99f4-48a5-8b33-1f4e8154780b.png"),
    FootballTeamDraft("بافوس", "https://gxzbgwgovtejjsmkouuv.supabase.co/storage/v1/object/public/videos/b4bc6de4-5df5-4f8c-a22b-d4a03797fddd/football/52958fce-7fb1-4183-9f02-a5257b2d7188.png"),
    FootballTeamDraft("الموصل", "https://gxzbgwgovtejjsmkouuv.supabase.co/storage/v1/object/public/videos/b4bc6de4-5df5-4f8c-a22b-d4a03797fddd/football/bda17b9b-316d-4326-ad95-171704ceffe0.png"),
    FootballTeamDraft("بشكتاش", "https://gxzbgwgovtejjsmkouuv.supabase.co/storage/v1/object/public/videos/b4bc6de4-5df5-4f8c-a22b-d4a03797fddd/football/78869228-5a66-4d93-9848-c314e66e8bd3.png")
)

private fun parseFootballTeams(array: JSONArray?): List<FootballTeamUi> {
    if (array == null) return emptyList()
    return (0 until array.length()).mapNotNull { index ->
        val row = array.optJSONObject(index) ?: return@mapNotNull null
        FootballTeamUi(
            id = row.optString("id"),
            name = row.optString("name"),
            logoUrl = row.optString("logo_url").takeIf { it.isNotBlank() && it != "null" },
            sortOrder = row.optInt("sort_order", index + 1),
            result = row.optString("result", "pending")
        )
    }
}

private fun parseFootballTickets(array: JSONArray?): List<FootballTicketUi> {
    if (array == null) return emptyList()
    return (0 until array.length()).mapNotNull { index ->
        val row = array.optJSONObject(index) ?: return@mapNotNull null
        FootballTicketUi(
            id = row.optString("id"),
            code = row.optString("receipt_code"),
            status = row.optString("status", "pending"),
            entryFee = row.optLong("entry_fee", 5000L),
            prize = row.optLong("prize_amount", 25000L),
            roundTitle = row.optString("round_title"),
            roundDate = row.optString("round_date"),
            picks = parseFootballTeams(row.optJSONArray("picks"))
        )
    }
}

private fun predictionStatusLabel(status: String): String = when (status) {
    "won" -> "فائز"
    "lost" -> "خاسر"
    "draw" -> "تعادل"
    "settled" -> "مكتملة"
    else -> "بانتظار النتائج"
}

@Composable
fun FootballPredictionScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repository = remember(context) { SupabaseRepository(context) }
    val scope = rememberCoroutineScope()

    var isAdmin by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf("predict") }
    var round by remember { mutableStateOf<JSONObject?>(null) }
    var teams by remember { mutableStateOf<List<FootballTeamUi>>(emptyList()) }
    var tickets by remember { mutableStateOf<List<FootballTicketUi>>(emptyList()) }
    var adminRound by remember { mutableStateOf<JSONObject?>(null) }
    var adminTeams by remember { mutableStateOf<List<FootballTeamUi>>(emptyList()) }
    var adminTickets by remember { mutableStateOf<JSONArray>(JSONArray()) }
    var gamePoints by remember { mutableLongStateOf(0L) }
    var message by remember { mutableStateOf<String?>(null) }
    var selectedIds = remember { mutableStateListOf<String>() }
    var confirmSubmit by remember { mutableStateOf(false) }
    var receiptCode by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            loading = true
            message = null
            try {
                val result = withContext(Dispatchers.IO) {
                    val adminAllowed = runCatching { repository.isSuperAdmin() }.getOrDefault(false)
                    val active = runCatching { repository.loadActiveFootballPredictionRound() }.getOrDefault(JSONObject())
                    val mine = runCatching { repository.loadMyFootballPredictionTickets() }.getOrDefault(JSONArray())
                    val points = runCatching { repository.loadMyFootballWallet() }.getOrDefault(0L)
                    val manager = if (adminAllowed) runCatching {
                        repository.loadAdminFootballPredictionRound()
                    }.getOrDefault(JSONObject()) else JSONObject()
                    listOf(adminAllowed, active, mine, points, manager)
                }
                isAdmin = result[0] as Boolean
                val active = result[1] as JSONObject
                round = active.optJSONObject("round")
                teams = parseFootballTeams(active.optJSONArray("teams"))
                tickets = parseFootballTickets(result[2] as JSONArray)
                gamePoints = result[3] as Long
                if (isAdmin) {
                    val manager = result[4] as JSONObject
                    adminRound = manager.optJSONObject("round")
                    adminTeams = parseFootballTeams(manager.optJSONArray("teams"))
                    adminTickets = manager.optJSONArray("tickets") ?: JSONArray()
                }
            } catch (e: Exception) {
                message = e.message ?: "تعذر تحميل مسابقة كرة القدم"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(repository) { refresh() }

    Column(
        Modifier.fillMaxSize().background(FootballNavy).verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onBack() }.padding(horizontal = 8.dp))
            Column(Modifier.weight(1f)) {
                Text("توقّع الفائز", color = FootballGold, fontSize = 24.sp, fontWeight = FontWeight.Black)
                Text("مسابقة كرة القدم • نقاط افتراضية فقط", color = FootballMuted, fontSize = 11.sp)
            }
            TextButton(onClick = { refresh() }, enabled = !loading) { Text("تحديث", color = FootballGold) }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FootballStatCard("محفظة كرة القدم", "%,d".format(Locale.US, gamePoints), Modifier.weight(1f))
            FootballStatCard("سعر الوصل", "5,000", Modifier.weight(1f))
            FootballStatCard("الجائزة", "25,000", Modifier.weight(1f))
        }
        Text(
            "محفظة كرة القدم مستقلة عن رصيد الألعاب العام وعن ماسات الدعم والهدايا. الإضافة والسحب للمدير فقط.",
            color = FootballMuted, fontSize = 11.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FootballTab("اختيار الفرق", screen == "predict", Modifier.weight(1f)) { screen = "predict" }
            FootballTab("وصولاتي", screen == "tickets", Modifier.weight(1f)) { screen = "tickets" }
            if (isAdmin) FootballTab("المدير", screen == "admin", Modifier.weight(1f)) { screen = "admin" }
        }

        when (screen) {
            "tickets" -> {
                Text("وصولات توقعاتك", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                if (tickets.isEmpty()) {
                    FootballInfo("ما عندك وصولات لهذه المسابقة لحد الآن.")
                } else {
                    tickets.forEach { ticket -> FootballTicketCard(ticket) }
                }
            }
            "admin" -> {
                if (isAdmin) {
                    FootballAdminPanel(
                        repository = repository,
                        round = adminRound,
                        teams = adminTeams,
                        tickets = adminTickets,
                        onChanged = { refresh() },
                        onMessage = { message = it },
                        busy = busy,
                        onBusy = { busy = it }
                    )
                } else FootballInfo("هذه الصفحة خاصة بالمدير.")
            }
            else -> {
                Text("اختر خمسة فرق تتوقع فوزها", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("المتاح 15 فريقاً يومياً. لازم تختار 5 فرق بالضبط حتى يصدر الوصل.", color = FootballMuted, fontSize = 12.sp)
                val activeRound = round
                if (loading) {
                    Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = FootballGold)
                    }
                } else if (activeRound == null) {
                    FootballInfo("ماكو مسابقة مفتوحة حالياً. انتظر إعلان الفرق اليومية من المدير.")
                } else {
                    Text(activeRound.optString("title"), color = FootballGold, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    val picksOpen = activeRound.optBoolean("picks_open", true)
                    Text(
                        if (picksOpen) "التاريخ: ${activeRound.optString("round_date")} • اختر 5 من 15"
                        else "باب التوقعات مغلق • بانتظار اكتمال نتائج المباريات",
                        color = if (picksOpen) FootballMuted else FootballGold, fontSize = 11.sp
                    )
                    teams.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { team ->
                                FootballTeamCard(
                                    team = team,
                                    selected = selectedIds.contains(team.id),
                                    modifier = Modifier.weight(1f),
                                    enabled = picksOpen && team.result == "pending" && (selectedIds.size < 5 || selectedIds.contains(team.id))
                                ) {
                                    if (selectedIds.contains(team.id)) selectedIds.remove(team.id)
                                    else if (selectedIds.size < 5) selectedIds.add(team.id)
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("اختياراتك: ${selectedIds.size} / 5", color = FootballGold, fontWeight = FontWeight.Bold)
                        Text("رسوم المشاركة: 5,000 فيشة", color = Color.White, fontSize = 12.sp)
                    }
                    Button(
                        onClick = { confirmSubmit = true },
                        enabled = picksOpen && selectedIds.size == 5 && !busy && gamePoints >= 5000L && tickets.none {
                            it.roundDate == activeRound.optString("round_date")
                        },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = FootballGold, disabledContainerColor = Color(0xFF4D5661))
                    ) {
                        Text(
                            when {
                                !picksOpen -> "انتهى وقت التوقعات"
                                tickets.any { it.roundDate == activeRound.optString("round_date") } -> "تم تسجيل اختيارك لهذا اليوم"
                                gamePoints < 5000L -> "رصيدك غير كافٍ"
                                else -> "تأكيد الاختيار • 5,000 فيشة"
                            },
                            color = Color(0xFF1A2633), fontWeight = FontWeight.Black
                        )
                    }
                    if (gamePoints < 5000L) {
                        Text("رصيدك الحالي لا يكفي. اطلب شحن فيش كرة القدم من المدير.", color = Color(0xFFFFB5A5), fontSize = 12.sp)
                    }
                    receiptCode?.let {
                        FootballInfo("تم إصدار وصل اختيارك بنجاح. رقم الوصل: $it")
                    }
                }
            }
        }

        message?.let {
            Text(it, color = if (it.contains("تم") || it.contains("نجاح")) FootballGreen else Color(0xFFFFB3A6), fontSize = 12.sp)
        }
        Spacer(Modifier.height(22.dp))
    }

    if (confirmSubmit) {
        AlertDialog(
            onDismissRequest = { confirmSubmit = false },
            title = { Text("تأكيد وصل التوقعات") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("الفرق المختارة:")
                    teams.filter { selectedIds.contains(it.id) }.forEach { Text("• ${it.name}") }
                    Text("سيتم خصم 5,000 فيشة من محفظة كرة القدم.")
                    Text("إذا فازت الفرق الخمسة كلها، تحصل على 25,000 فيشة.")
                    Text("النقاط افتراضية ولا يمكن سحبها أو تحويلها إلى أموال.")
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    confirmSubmit = false
                    scope.launch {
                        busy = true
                        try {
                            val result = withContext(Dispatchers.IO) { repository.submitFootballPrediction(selectedIds.toList()) }
                            receiptCode = result.optString("receipt_code")
                            selectedIds.clear()
                            refresh()
                            screen = "tickets"
                            message = "تم تسجيل اختيارك وإرسال الوصل إلى إشعارات التطبيق."
                        } catch (e: Exception) {
                            message = e.message ?: "تعذر تسجيل التوقعات"
                        } finally { busy = false }
                    }
                }) { Text("تأكيد وإصدار الوصل") }
            },
            dismissButton = { TextButton(onClick = { confirmSubmit = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun FootballStatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(FootballCard).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = FootballMuted, fontSize = 10.sp)
        Text(value, color = FootballGold, fontSize = 15.sp, fontWeight = FontWeight.Black)
    }
}

@Composable
private fun FootballTab(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        label, color = if (selected) FootballNavy else FootballGold,
        fontWeight = FontWeight.Bold, fontSize = 12.sp, textAlign = TextAlign.Center,
        modifier = modifier.clip(RoundedCornerShape(12.dp))
            .background(if (selected) FootballGold else FootballCard)
            .clickable { onClick() }.padding(vertical = 11.dp)
    )
}

@Composable
private fun FootballInfo(text: String) {
    Text(text, color = FootballMuted, fontSize = 13.sp, textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(FootballCard).padding(18.dp))
}

@Composable
private fun FootballTeamCard(
    team: FootballTeamUi,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp))
            .background(if (selected) Color(0xFF174C45) else FootballCard)
            .border(1.dp, if (selected) FootballGreen else Color(0xFF34506A), RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.size(66.dp), contentAlignment = Alignment.Center) {
            if (team.logoUrl != null) {
                AsyncImage(
                    model = team.logoUrl, contentDescription = team.name,
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit
                )
            } else {
                Text("⚽", fontSize = 35.sp)
            }
        }
        Text(team.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            textAlign = TextAlign.Center, maxLines = 2)
        Text(
            when {
                selected -> "✓ تم الاختيار"
                team.result != "pending" -> predictionStatusLabel(team.result)
                !enabled -> "اكتملت 5 اختيارات"
                else -> "اختر الفريق"
            },
            color = if (selected) FootballGreen else FootballGold, fontSize = 11.sp, fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun FootballTicketCard(ticket: FootballTicketUi) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(FootballCard).border(1.dp, Color(0xFF34506A), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("وصل: ${ticket.code}", color = FootballGold, fontWeight = FontWeight.Black)
            Text(predictionStatusLabel(ticket.status), color = when(ticket.status) {
                "won" -> FootballGreen
                "lost" -> Color(0xFFFF8E8E)
                else -> FootballGold
            }, fontWeight = FontWeight.Bold)
        }
        Text(ticket.roundTitle, color = Color.White, fontSize = 13.sp)
        Text("تاريخ المسابقة: ${ticket.roundDate} • رسوم الوصل: ${ticket.entryFee} • الجائزة: ${ticket.prize}", color = FootballMuted, fontSize = 11.sp)
        ticket.picks.forEach { pick ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(pick.name, color = Color.White, modifier = Modifier.weight(1f), fontSize = 12.sp)
                Text(predictionStatusLabel(pick.result), color = if (pick.result == "won") FootballGreen else FootballGold, fontSize = 11.sp)
            }
        }
        if (ticket.status == "won") Text("مبروك! تمت إضافة 25,000 فيشة إلى محفظة كرة القدم.", color = FootballGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        if (ticket.status == "lost") Text("لم تكتمل التوقعات الخمسة. حظاً أوفر في المرة القادمة.", color = Color(0xFFFFB5A5), fontSize = 12.sp)
    }
}

@Composable
private fun FootballAdminPanel(
    repository: SupabaseRepository,
    round: JSONObject?,
    teams: List<FootballTeamUi>,
    tickets: JSONArray,
    onChanged: () -> Unit,
    onMessage: (String) -> Unit,
    busy: Boolean,
    onBusy: (Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("توقعات كرة القدم اليومية") }
    val drafts = remember { mutableStateListOf<FootballTeamDraft>().apply {
        addAll(DefaultFootballTeamDrafts)
    } }
    var pendingPhotoIndex by remember { mutableIntStateOf(-1) }
    var creating by remember { mutableStateOf(false) }
    var confirmFinalization by remember { mutableStateOf(false) }
    var confirmCancelEmptyRound by remember { mutableStateOf(false) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        val index = pendingPhotoIndex
        if (uri != null && index in drafts.indices) {
            scope.launch {
                onBusy(true)
                try {
                    val url = withContext(Dispatchers.IO) { repository.uploadFootballTeamLogo(uri) }
                    drafts[index] = drafts[index].copy(logoUrl = url)
                    onMessage("تم رفع صورة ${drafts[index].name}")
                } catch (e: Exception) {
                    onMessage(e.message ?: "تعذر رفع صورة الفريق")
                } finally { onBusy(false) }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("لوحة مدير توقعات كرة القدم", color = FootballGold, fontSize = 18.sp, fontWeight = FontWeight.Black)
        Text("سعر الوصل ثابت 5,000 فيشة، والجائزة 25,000 فيشة عند صحة الفرق الخمسة كلها. أدخل 15 فريقاً كل يوم.", color = FootballMuted, fontSize = 11.sp)
        if (round == null || round.optString("status") == "settled") {
            if (round != null) {
                Text("نتائج الجولة السابقة: ${round.optString("title")}", color = Color.White, fontWeight = FontWeight.Bold)
                teams.forEach { team ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(FootballCard).padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(team.name, color = Color.White, fontSize = 12.sp)
                        Text(predictionStatusLabel(team.result), color = if (team.result == "won") FootballGreen else FootballGold, fontSize = 11.sp)
                    }
                }
                Text("الوصولات النهائية: ${tickets.length()}", color = FootballGold, fontWeight = FontWeight.Bold)
                (0 until tickets.length()).forEach { index ->
                    val item = tickets.optJSONObject(index) ?: JSONObject()
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(FootballCard).padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(item.optString("display_name", "مستخدم"), color = Color.White, fontSize = 12.sp)
                            Text(item.optString("receipt_code"), color = FootballMuted, fontSize = 10.sp)
                        }
                        Text(predictionStatusLabel(item.optString("status")), color = if (item.optString("status") == "won") FootballGreen else FootballGold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
            if (round == null || round.optString("status") == "settled") {
            Text("إنشاء مسابقة اليوم", color = Color.White, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = title, onValueChange = { title = it.take(100) },
                label = { Text("عنوان الجولة") }, modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            drafts.forEachIndexed { index, draft ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(FootballCard).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text("الفريق ${index + 1}", color = FootballGold, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = draft.name,
                        onValueChange = { drafts[index] = draft.copy(name = it.take(60)) },
                        label = { Text("اسم الفريق") }, modifier = Modifier.fillMaxWidth(), singleLine = true
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (draft.logoUrl.isNotBlank()) {
                            AsyncImage(model = draft.logoUrl, contentDescription = null,
                                modifier = Modifier.size(42.dp), contentScale = ContentScale.Fit)
                        } else {
                            Text("⚽", fontSize = 26.sp, modifier = Modifier.padding(horizontal = 8.dp))
                        }
                        TextButton(onClick = {
                            pendingPhotoIndex = index
                            photoPicker.launch("image/*")
                        }, enabled = !busy) { Text(if (draft.logoUrl.isBlank()) "رفع صورة الفريق" else "تغيير الصورة", color = FootballGold) }
                    }
                }
            }
            Button(
                onClick = {
                    val names = drafts.map { it.name.trim() }
                    if (names.any { it.length < 2 } || names.map { it.lowercase(Locale.ROOT) }.distinct().size != 15) {
                        onMessage("أدخل 15 اسماً مختلفاً وصحيحاً.")
                        return@Button
                    }
                    scope.launch {
                        creating = true
                        onBusy(true)
                        try {
                            withContext(Dispatchers.IO) {
                                repository.createFootballPredictionRound(title, drafts.map { it.name to it.logoUrl })
                            }
                            onMessage("تم نشر مسابقة اليوم مع 15 فريقاً.")
                            onChanged()
                        } catch (e: Exception) {
                            onMessage(e.message ?: "تعذر إنشاء المسابقة")
                        } finally {
                            creating = false
                            onBusy(false)
                        }
                    }
                },
                enabled = !busy && !creating,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = FootballGold)
            ) { Text(if (creating) "جارٍ نشر الجولة..." else "نشر فرق اليوم الـ15", color = FootballNavy, fontWeight = FontWeight.Black) }
            } else {
                Text("تم إكمال نتائج مسابقة اليوم. يمكنك نشر الجولة الجديدة في اليوم التالي.", color = FootballMuted, fontSize = 12.sp)
            }
        } else {
            val roundStatus = round.optString("status")
            Text("${round.optString("title")} • ${round.optString("round_date")}", color = Color.White, fontWeight = FontWeight.Bold)
            Text(if (roundStatus == "open") "أغلق باب التوقعات عند بداية المباريات، ثم أدخل نتائج الفرق. بعد مراجعة الفرق الخمسة عشر اعتمد النتائج لإصدار وصولات الفوز والخسارة." else "اكتملت نتائج الجولة وتم حسم الوصولات.", color = FootballMuted, fontSize = 12.sp)
            if (roundStatus == "open" && round.optBoolean("picks_open", true)) {
                Button(
                    onClick = {
                        scope.launch {
                            onBusy(true)
                            try {
                                withContext(Dispatchers.IO) { repository.closeFootballPredictionPicks() }
                                onMessage("تم إغلاق باب التوقعات. لا يمكن تسجيل وصولات جديدة.")
                                onChanged()
                            } catch (e: Exception) {
                                onMessage(e.message ?: "تعذر إغلاق باب التوقعات")
                            } finally { onBusy(false) }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB85C43))
                ) { Text("إغلاق باب التوقعات", color = Color.White, fontWeight = FontWeight.Bold) }
            }
            if (roundStatus == "open") {
                teams.forEach { team ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(FootballCard).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (team.logoUrl != null) AsyncImage(model = team.logoUrl, contentDescription = null,
                                modifier = Modifier.size(38.dp), contentScale = ContentScale.Fit)
                            Text(team.name, color = Color.White, modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                            Text(predictionStatusLabel(team.result), color = FootballGold, fontSize = 11.sp)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FootballResultButton("فاز", team.result == "won", FootballGreen, Modifier.weight(1f)) {
                                saveFootballResult(repository, team.id, "won", onChanged, onMessage, onBusy, scope)
                            }
                            FootballResultButton("خسر", team.result == "lost", Color(0xFFFF8A8A), Modifier.weight(1f)) {
                                saveFootballResult(repository, team.id, "lost", onChanged, onMessage, onBusy, scope)
                            }
                            FootballResultButton("تعادل", team.result == "draw", FootballGold, Modifier.weight(1f)) {
                                saveFootballResult(repository, team.id, "draw", onChanged, onMessage, onBusy, scope)
                            }
                            FootballResultButton("إلغاء", team.result == "pending", FootballMuted, Modifier.weight(1f)) {
                                saveFootballResult(repository, team.id, "pending", onChanged, onMessage, onBusy, scope)
                            }
                        }
                    }
                }
            }
            val allResultsEntered = teams.size == 15 && teams.all { it.result != "pending" }
            if (roundStatus == "open" && tickets.length() == 0) {
                OutlinedButton(
                    onClick = { confirmCancelEmptyRound = true },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFFA49A))
                ) { Text("إلغاء الجولة التجريبية وإنشاء جولة جديدة") }
                Text("يمكن إلغاء الجولة لأنها لا تحتوي على أي وصولات مشاركة.", color = FootballMuted, fontSize = 11.sp)
            }
            if (roundStatus == "open") {
                Text(
                    if (allResultsEntered) "اكتملت نتائج الفرق الخمسة عشر. راجعها ثم اعتمدها."
                    else "النتائج المسجلة: ${teams.count { it.result != "pending" }} / 15",
                    color = if (allResultsEntered) FootballGreen else FootballMuted,
                    fontWeight = FontWeight.Bold, fontSize = 12.sp
                )
                Button(
                    onClick = { confirmFinalization = true },
                    enabled = allResultsEntered && !busy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FootballGreen,
                        disabledContainerColor = Color(0xFF394651)
                    )
                ) { Text("اعتماد النتائج وإصدار الوصولات النهائية", color = FootballNavy, fontWeight = FontWeight.Black) }
            }
            Text("الوصولات المسجلة: ${tickets.length()}", color = FootballGold, fontWeight = FontWeight.Bold)
            (0 until tickets.length()).forEach { index ->
                val item = tickets.optJSONObject(index) ?: JSONObject()
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(FootballCard).padding(10.dp)) {
                    Text(item.optString("display_name", "مستخدم"), color = Color.White, fontWeight = FontWeight.Bold)
                    Text("ID: ${item.optLong("public_id")} • ${item.optString("receipt_code")}", color = FootballMuted, fontSize = 11.sp)
                    Text(predictionStatusLabel(item.optString("status")), color = if (item.optString("status") == "won") FootballGreen else FootballGold, fontSize = 12.sp)
                }
            }
        }
    }
    if (confirmCancelEmptyRound) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmCancelEmptyRound = false },
            title = { Text("إلغاء الجولة التجريبية؟") },
            text = { Text("سيتم حذف الجولة الحالية وفرقها فقط لأنها لا تحتوي على أي وصولات مشاركة. لن تتغير أي محفظة أو وصولات سابقة، وبعدها يمكنك إنشاء جولة جديدة من 15 فريقاً.") },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        confirmCancelEmptyRound = false
                        scope.launch {
                            onBusy(true)
                            try {
                                withContext(Dispatchers.IO) { repository.cancelEmptyFootballPredictionRound() }
                                onMessage("تم إلغاء الجولة التجريبية. يمكنك الآن إنشاء جولة جديدة من 15 فريقاً.")
                                onChanged()
                            } catch (e: Exception) {
                                onMessage(e.message ?: "تعذر إلغاء الجولة")
                            } finally { onBusy(false) }
                        }
                    }
                ) { Text("تأكيد الإلغاء", color = Color(0xFFFF8A8A)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmCancelEmptyRound = false }, enabled = !busy) { Text("رجوع") }
            }
        )
    }
    if (confirmFinalization) {
        AlertDialog(
            onDismissRequest = { if (!busy) confirmFinalization = false },
            title = { Text("اعتماد نتائج المسابقة؟") },
            text = {
                Text("بعد الاعتماد سيتم إغلاق الجولة نهائياً، وإصدار وصولات الفوز والخسارة. من اختار خمسة فرق فائزة يحصل على 25,000 فيشة كرة قدم. لن تستطيع تعديل النتائج بعد ذلك.")
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        confirmFinalization = false
                        scope.launch {
                            onBusy(true)
                            try {
                                val result = withContext(Dispatchers.IO) {
                                    repository.finalizeFootballPredictionRound()
                                }
                                onMessage("تم اعتماد النتائج وإصدار ${result.optInt("tickets_settled")} وصل نهائي.")
                                onChanged()
                            } catch (e: Exception) {
                                onMessage(e.message ?: "تعذر اعتماد النتائج النهائية")
                            } finally { onBusy(false) }
                        }
                    }
                ) { Text("اعتماد نهائي") }
            },
            dismissButton = { TextButton(onClick = { confirmFinalization = false }, enabled = !busy) { Text("مراجعة لاحقاً") } }
        )
    }
}

@Composable
private fun FootballResultButton(
    label: String,
    selected: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Text(
        label, color = if (selected) FootballNavy else color,
        fontWeight = FontWeight.Bold, fontSize = 10.sp, textAlign = TextAlign.Center,
        modifier = modifier.clip(RoundedCornerShape(8.dp))
            .background(if (selected) color else Color(0xFF203B53))
            .clickable(onClick = onClick).padding(vertical = 9.dp)
    )
}

private fun saveFootballResult(
    repository: SupabaseRepository,
    teamId: String,
    result: String,
    onChanged: () -> Unit,
    onMessage: (String) -> Unit,
    onBusy: (Boolean) -> Unit,
    scope: kotlinx.coroutines.CoroutineScope
) {
    scope.launch {
        onBusy(true)
        try {
            val response = withContext(Dispatchers.IO) { repository.setFootballTeamResult(teamId, result) }
            onMessage(if (response.optBoolean("ready_to_finalize")) {
                "اكتملت نتائج الفرق العشرين. راجعها ثم اضغط اعتماد النتائج النهائية."
            } else "تم حفظ النتيجة.")
            onChanged()
        } catch (e: Exception) {
            onMessage(e.message ?: "تعذر حفظ النتيجة")
        } finally { onBusy(false) }
    }
}
