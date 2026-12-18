package com.alrafidain.tik

import android.content.Context
import android.net.Uri
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

data class TikVideo(val id: String, val caption: String, val videoUrl: String, val userId: String, val creatorName: String = "", val creatorAvatar: String? = null, val mediaType: String = "video", val visibility: String = "public", val creatorUsername: String = "", val viewCount: Int = 0, val creatorIsVerified: Boolean = false)
data class TikComment(val body: String, val displayName: String, val username: String, val avatarUrl: String?, val userId: String = "", val isVerified: Boolean = false)
data class TikProfileStats(val posts: List<TikVideo>, val following: Int, val followers: Int, val likes: Int)
data class TikNotification(
    val id: String, val actorName: String, val actorUsername: String,
    val kind: String, val createdAt: String, val videoId: String?,
    val title: String = "", val body: String = "",
    val coinAmount: Long = 0L, val amountIqd: Long = 0L
)

data class LiveChatItem(val id: String, val userId: String, val body: String, val displayName: String, val avatarUrl: String?, val createdAt: String, val username: String = "", val accountLevel: Int = 1, val isVerified: Boolean = false)
data class LiveRoomAssistantMessage(val id: String, val body: String, val createdAt: String)

data class LiveGiftItem(val key: String, val name: String, val emoji: String, val coinCost: Int)
data class LiveGiftEvent(
    val id: String,
    val senderId: String,
    val senderName: String,
    val senderAvatar: String?,
    val receiverId: String,
    val receiverName: String,
    val giftKey: String,
    val giftName: String,
    val giftEmoji: String,
    val quantity: Int,
    val unitCost: Int,
    val createdAt: String,
    val senderLevel: Int = 1,
    val receiverLevel: Int = 1
)

data class LiveGiftSupporter(
    val userId: String,
    val displayName: String,
    val avatarUrl: String?,
    val diamonds: Long,
    val giftCount: Long,
    val accountLevel: Int = 1
)

data class LiveGiftRoomStats(
    val totalDiamonds: Long = 0L,
    val giftCount: Long = 0L,
    val giftUnits: Long = 0L,
    val supporterCount: Long = 0L,
    val mySentDiamonds: Long = 0L,
    val myReceivedDiamonds: Long = 0L,
    val mySentGiftCount: Long = 0L,
    val myReceivedGiftCount: Long = 0L,
    val topSupporters: List<LiveGiftSupporter> = emptyList()
)

data class LiveKitCredentials(val serverUrl: String, val participantToken: String, val room: String, val role: String)
data class LiveRoomGuestRequest(val userId: String, val status: String, val seatNumber: Int?)

data class LiveRoomInfo(val id: String, val title: String, val roomKey: String, val roomType: String, val ownerId: String, val ownerName: String, val ownerAvatar: String? = null, val coverUrl: String? = null, val isTrending: Boolean = false, val trendingNumber: Int? = null, val displayViewerCount: Int? = null, val isAdminRoom: Boolean = false)
data class LiveBattleState(
    val id: String,
    val status: String,
    val challengerRoomKey: String,
    val opponentRoomKey: String,
    val challengerId: String,
    val opponentId: String,
    val challengerName: String,
    val challengerAvatar: String?,
    val opponentName: String,
    val opponentAvatar: String?,
    val challengerScore: Long,
    val opponentScore: Long,
    val remainingSeconds: Int,
    val inviteRemainingSeconds: Int,
    val winnerId: String?,
    val challengerWinStreak: Int = 0,
    val opponentWinStreak: Int = 0
)

class SupabaseRepository(private val context: Context) {
    private val prefs = context.getSharedPreferences("alrafidain_session", Context.MODE_PRIVATE)
    private val authRefreshLock = Any()
    private val refreshClient = OkHttpClient()
    private val base = BuildConfig.SUPABASE_URL
    private val key = BuildConfig.SUPABASE_KEY
    private val client = OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        val authorization = request.header("Authorization")
        val userToken = authorization?.removePrefix("Bearer ")?.takeIf {
            authorization.startsWith("Bearer ") && it.isNotBlank() && it != key
        }
        val response = chain.proceed(request)
        if (response.code != 401 || userToken == null || request.header("X-Auth-Retried") == "1") {
            response
        } else if (refreshSessionAfterUnauthorized(userToken)) {
            response.close()
            val retried = request.newBuilder()
                .header("Authorization", "Bearer ${accessToken}")
                .header("X-Auth-Retried", "1")
                .build()
            chain.proceed(retried)
        } else {
            response
        }
    }.build()
    private var accessToken: String?
        get() = prefs.getString("access_token", null)
        set(value) { prefs.edit().putString("access_token", value).apply() }

    private fun refreshSessionAfterUnauthorized(failedToken: String): Boolean = synchronized(authRefreshLock) {
        // Another concurrent request may already have refreshed the session.
        val currentToken = accessToken
        if (!currentToken.isNullOrBlank() && currentToken != failedToken) return@synchronized true

        val refreshToken = prefs.getString("refresh_token", null)?.takeIf { it.isNotBlank() }
            ?: return@synchronized false
        val payload = JSONObject().put("refresh_token", refreshToken)
        val refreshRequest = Request.Builder()
            .url("$base/auth/v1/token?grant_type=refresh_token")
            .addHeader("apikey", key)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        try {
            refreshClient.newCall(refreshRequest).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) return@synchronized false
                val json = JSONObject(body)
                val nextAccessToken = json.optString("access_token").takeIf { it.isNotBlank() }
                    ?: return@synchronized false
                val nextRefreshToken = json.optString("refresh_token").takeIf { it.isNotBlank() } ?: refreshToken
                val userId = json.optJSONObject("user")?.optString("id")?.takeIf { it.isNotBlank() }
                prefs.edit()
                    .putString("access_token", nextAccessToken)
                    .putString("refresh_token", nextRefreshToken)
                    .apply {
                        if (userId != null) putString("user_id", userId)
                    }
                    .apply()
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    fun requestLiveKitToken(room: String, role: String): LiveKitCredentials {
        val payload = JSONObject().put("room", room).put("role", role)
        val request = authedRequest("$base/functions/v1/livekit-token")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(body) }.getOrElse { JSONObject() }
            if (!response.isSuccessful) throw IOException(json.optString("error").ifBlank { "تعذر الاتصال بخدمة البث (${response.code})" })
            val url = json.optString("serverUrl")
            val token = json.optString("participantToken")
            if (url.isBlank() || token.isBlank()) throw IOException("بيانات الاتصال بالبث غير مكتملة")
            return LiveKitCredentials(url, token, json.optString("room", room), json.optString("role", role))
        }
    }
    private fun liveGuestRpc(name: String, payload: JSONObject): JSONObject {
        val request = authedRequest("$base/rest/v1/rpc/$name")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(body) }.getOrElse { JSONObject() }
            if (!response.isSuccessful) {
                throw IOException(json.optString("message").ifBlank { json.optString("error") }.ifBlank { "تعذر تنفيذ طلب الضيف (${response.code})" })
            }
            return json
        }
    }

    fun requestLiveRoomGuest(roomKey: String): String =
        liveGuestRpc("request_live_room_guest", JSONObject().put("p_room_key", roomKey)).optString("status", "pending")

    fun requestLiveRoomVideoSeat(roomKey: String, seatNumber: Int): String {
        if (seatNumber !in 3..8) throw IOException("اختَر مقعداً من 3 إلى 8")
        return liveGuestRpc("request_live_room_video_seat", JSONObject()
            .put("p_room_key", roomKey)
            .put("p_seat_number", seatNumber))
            .optString("status", "pending")
    }

    fun decideLiveRoomGuest(roomKey: String, guestUserId: String, approve: Boolean): Int {
        val result = liveGuestRpc("decide_live_room_guest", JSONObject()
            .put("p_room_key", roomKey)
            .put("p_guest_user_id", guestUserId)
            .put("p_approve", approve))
        return result.optInt("seat_number", 0)
    }

    fun decideLiveRoomVideoSeat(roomKey: String, guestUserId: String, approve: Boolean, seatNumber: Int): Int {
        if (seatNumber !in 3..8) throw IOException("اختَر مقعداً من 3 إلى 8")
        val result = liveGuestRpc("decide_live_room_video_seat", JSONObject()
            .put("p_room_key", roomKey)
            .put("p_guest_user_id", guestUserId)
            .put("p_approve", approve)
            .put("p_seat_number", seatNumber))
        return result.optInt("seat_number", 0)
    }

    fun loadLockedLiveRoomVideoSeats(roomKey: String): Set<Int> {
        val encoded = java.net.URLEncoder.encode(roomKey, "UTF-8")
        val rooms = fetchAuthedRows("live_rooms?room_key=eq.$encoded&is_live=eq.true&select=id&limit=1")
        if (rooms.length() == 0) return emptySet()
        val roomId = rooms.getJSONObject(0).optString("id")
        val rows = fetchAuthedRows("live_room_video_seat_locks?room_id=eq.$roomId&select=seat_number")
        return (0 until rows.length()).mapNotNull { index ->
            rows.getJSONObject(index).optInt("seat_number").takeIf { it in 2..8 }
        }.toSet()
    }

    fun setLiveRoomVideoSeatLock(roomKey: String, seatNumber: Int, locked: Boolean) {
        if (seatNumber !in 2..8) throw IOException("رقم المقعد غير صالح")
        liveGuestRpc("set_live_room_video_seat_lock", JSONObject()
            .put("p_room_key", roomKey)
            .put("p_seat_number", seatNumber)
            .put("p_locked", locked))
    }

    fun assignLiveRoomVideoCoHost(roomKey: String, userId: String) {
        if (userId.isBlank()) throw IOException("اختَر مستخدماً من المشاهدين")
        liveGuestRpc("assign_live_room_video_cohost", JSONObject()
            .put("p_room_key", roomKey)
            .put("p_user_id", userId))
    }

    fun removeLiveRoomGuest(roomKey: String, guestUserId: String) {
        liveGuestRpc("remove_live_room_guest", JSONObject()
            .put("p_room_key", roomKey).put("p_guest_user_id", guestUserId))
    }

    fun loadLiveRoomGuestRequests(roomKey: String): List<LiveRoomGuestRequest> {
        val encoded = java.net.URLEncoder.encode(roomKey, "UTF-8")
        val rooms = publicRows("live_rooms?room_key=eq.$encoded&is_live=eq.true&select=id&limit=1")
        if (rooms.length() == 0) return emptyList()
        val roomId = rooms.getJSONObject(0).optString("id")
        val rows = fetchAuthedRows("live_video_guest_requests?room_id=eq.$roomId&status=in.(pending,approved,left)&select=id,requester_id,status,seat_number,created_at&order=created_at.asc,id.asc")
        // A user may have old declined/left rows followed by a newer approved
        // request or co-host assignment. Only the latest state per user is live.
        val latestByUser = LinkedHashMap<String, LiveRoomGuestRequest>()
        for (index in 0 until rows.length()) {
            val row = rows.getJSONObject(index)
            val userId = row.optString("requester_id")
            if (userId.isBlank()) continue
            val rawStatus = row.optString("status")
            val appStatus = when (rawStatus) {
                "declined", "expired" -> "rejected"
                "left" -> "removed"
                else -> rawStatus
            }
            latestByUser[userId] = LiveRoomGuestRequest(
                userId,
                appStatus,
                if (row.isNull("seat_number")) null else row.optInt("seat_number")
            )
        }
        return latestByUser.values.toList()
    }

    fun loadLiveRooms(): List<LiveRoomInfo> {
        val rows = publicRows("live_rooms?is_live=eq.true&room_type=in.(video,private_video)&select=id,title,room_key,room_type,owner_id,cover_url,created_at,is_trending,trending_number,display_viewer_count,is_admin_room&order=is_trending.desc,trending_number.asc,created_at.desc&limit=50")
        val roomRows = (0 until rows.length()).map { rows.getJSONObject(it) }
        val ownerIds = roomRows.map { it.optString("owner_id") }.filter { it.isNotBlank() }.distinct()
        val profiles = runCatching { loadPublicProfiles(ownerIds).associateBy { it.id } }.getOrDefault(emptyMap())
        return roomRows.map { row ->
            val ownerId = row.optString("owner_id")
            val profile = profiles[ownerId]
            val ownerName = profile?.displayName?.ifBlank { profile.username }?.ifBlank { "مستخدم" } ?: "مستخدم"
            LiveRoomInfo(row.optString("id"), row.optString("title").ifBlank { "بث مباشر" },
                row.optString("room_key"), row.optString("room_type"), ownerId, ownerName, profile?.avatarUrl, row.optString("cover_url").takeIf { it.isNotBlank() }, row.optBoolean("is_trending", false), if (row.isNull("trending_number")) null else row.optInt("trending_number"), if (row.isNull("display_viewer_count")) null else row.optInt("display_viewer_count"), row.optBoolean("is_admin_room", false))
        }
    }

    fun purchasePrivateLiveRoomEntry(roomKey: String): Long {
        if (currentUserId().isNullOrBlank()) throw IOException("سجّل الدخول أولاً")
        val payload = JSONObject().put("p_room_key", roomKey)
        val request = authedRequest("$base/rest/v1/rpc/purchase_private_live_room_entry")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { JSONObject(body).optString("message") }.getOrNull()
                throw IOException(message?.takeIf { it.isNotBlank() } ?: "تعذر دفع 150 ماسة لدخول الفيديو الخاص")
            }
            val result = JSONObject(body)
            if (!result.optBoolean("allowed", false)) throw IOException("تعذر السماح بدخول الغرفة")
            return result.optLong("balance", -1L)
        }
    }

    fun createLiveBattleInvite(myRoomKey: String, opponentRoomKey: String): String {
        val payload = JSONObject().put("p_my_room_key", myRoomKey).put("p_opponent_room_key", opponentRoomKey)
        val request = authedRequest("$base/rest/v1/rpc/create_live_battle_invite")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { JSONObject(body).optString("message") }.getOrNull()
                throw IOException(message?.takeIf { it.isNotBlank() } ?: "تعذر إرسال دعوة التحدي (${response.code})")
            }
            return body.trim().trim('"')
        }
    }

    fun respondLiveBattleInvite(battleId: String, accept: Boolean): String {
        val payload = JSONObject().put("p_battle_id", battleId).put("p_accept", accept)
        val request = authedRequest("$base/rest/v1/rpc/respond_live_battle_invite")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { JSONObject(body).optString("message") }.getOrNull()
                throw IOException(message?.takeIf { it.isNotBlank() } ?: "تعذر الرد على دعوة التحدي (${response.code})")
            }
            return body.trim().trim('"')
        }
    }

    fun loadLiveBattleState(roomKey: String): LiveBattleState? {
        val payload = JSONObject().put("p_room_key", roomKey)
        val request = authedRequest("$base/rest/v1/rpc/get_live_battle_state")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر تحديث التحدي (${response.code}): $body")
            if (body.isBlank() || body.trim() == "null") return null
            val row = runCatching { JSONObject(body) }.getOrElse { return null }
            val id = row.optString("id")
            if (id.isBlank() || id == "null") return null
            fun nullable(name: String): String? = row.optString(name).takeIf { it.isNotBlank() && it != "null" }
            var challengerWinStreak = 0
            var opponentWinStreak = 0
            runCatching {
                val streakRequest = authedRequest("$base/rest/v1/live_battles?id=eq.$id&select=challenger_win_streak,opponent_win_streak")
                    .get().build()
                client.newCall(streakRequest).execute().use { streakResponse ->
                    if (streakResponse.isSuccessful) {
                        val streakRows = JSONArray(streakResponse.body?.string().orEmpty())
                        if (streakRows.length() > 0) {
                            challengerWinStreak = streakRows.getJSONObject(0).optInt("challenger_win_streak", 0)
                            opponentWinStreak = streakRows.getJSONObject(0).optInt("opponent_win_streak", 0)
                        }
                    }
                }
            }
            return LiveBattleState(
                id = id,
                status = row.optString("status"),
                challengerRoomKey = row.optString("challenger_room_key"),
                opponentRoomKey = row.optString("opponent_room_key"),
                challengerId = row.optString("challenger_id"),
                opponentId = row.optString("opponent_id"),
                challengerName = row.optString("challenger_name").ifBlank { "المتحدي" },
                challengerAvatar = nullable("challenger_avatar"),
                opponentName = row.optString("opponent_name").ifBlank { "المنافس" },
                opponentAvatar = nullable("opponent_avatar"),
                challengerScore = row.optLong("challenger_score", 0L).coerceAtLeast(0L),
                opponentScore = row.optLong("opponent_score", 0L).coerceAtLeast(0L),
                remainingSeconds = row.optInt("remaining_seconds", 0).coerceAtLeast(0),
                inviteRemainingSeconds = row.optInt("invite_remaining_seconds", 0).coerceAtLeast(0),
                winnerId = nullable("winner_id"),
                challengerWinStreak = challengerWinStreak,
                opponentWinStreak = opponentWinStreak
            )
        }
    }

    fun loadLiveRoomSpeakers(roomKey: String): Map<Int, String> {
        val encodedRoom = java.net.URLEncoder.encode(roomKey, "UTF-8")
        val rooms = publicRows("live_rooms?room_key=eq.$encodedRoom&is_live=eq.true&select=id&limit=1")
        if (rooms.length() == 0) return emptyMap()
        val roomId = rooms.getJSONObject(0).optString("id")
        val rows = publicRows("live_room_speakers?room_id=eq.$roomId&select=seat_number,user_id&order=seat_number.asc")
        return (0 until rows.length()).mapNotNull { index ->
            val row = rows.getJSONObject(index)
            val seat = row.optInt("seat_number", 0)
            val userId = row.optString("user_id")
            if (seat in 2..8 && userId.isNotBlank()) seat to userId else null
        }.toMap()
    }

    fun joinLiveRoomSeat(roomKey: String, seatNumber: Int): LiveKitCredentials {
        if (currentUserId().isNullOrBlank()) throw IOException("سجّل الدخول أولاً")
        if (seatNumber !in 2..8) throw IOException("هذا المقعد مخصص لصاحب البث أو رقم المقعد غير صحيح")
        val payload = JSONObject().put("p_room_key", roomKey).put("p_seat_number", seatNumber)
        val request = authedRequest("$base/rest/v1/rpc/join_live_room_speaker")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { JSONObject(body).optString("message") }.getOrNull()
                throw IOException(message?.takeIf { it.isNotBlank() } ?: "تعذر حجز المقعد (${response.code})")
            }
        }
        return requestLiveKitToken(roomKey, "speaker")
    }

    fun leaveLiveRoomSeat(roomKey: String) {
        val userId = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        val rooms = publicRows("live_rooms?room_key=eq.$roomKey&is_live=eq.true&select=id&limit=1")
        if (rooms.length() == 0) throw IOException("الغرفة غير موجودة")
        val roomId = rooms.getJSONObject(0).optString("id")
        val request = authedRequest("$base/rest/v1/live_room_speakers?room_id=eq.$roomId&user_id=eq.$userId")
            .delete().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("تعذر النزول من المايك (${response.code})")
        }
    }

    fun sendLiveGift(roomKey: String, receiverId: String, giftKey: String, quantity: Int = 1): String {
        if (quantity !in 1..20) throw IOException("الكمية يجب أن تكون من 1 إلى 20")
        val payload = JSONObject().put("p_room_key", roomKey)
            .put("p_receiver_id", receiverId).put("p_gift_key", giftKey).put("p_quantity", quantity)
        val request = authedRequest("$base/rest/v1/rpc/send_live_gift")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر إرسال الهدية (${response.code}): $body")
            return body.trim().trim('"')
        }
    }

    fun loadLiveGiftCatalog(): List<LiveGiftItem> {
        val rows = fetchAuthedRows("live_gift_catalog?enabled=eq.true&coin_cost=lte.30000&select=gift_key,display_name,emoji,coin_cost&order=coin_cost.asc")
        return (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            LiveGiftItem(row.optString("gift_key"), row.optString("display_name").ifBlank { "هدية" },
                row.optString("emoji").ifBlank { "🎁" }, row.optInt("coin_cost", 0))
        }.filter { it.coinCost in 1..30000 }
    }

    private fun loadMyPrivateAccountData(): JSONObject {
        if (currentUserId().isNullOrBlank()) throw IOException("سجّل الدخول أولاً")
        val request = authedRequest("$base/rest/v1/rpc/get_my_private_profile_data")
            .addHeader("Content-Type", "application/json")
            .post("{}".toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر تحميل بيانات محفظتك: $body")
            return JSONObject(body)
        }
    }

    fun loadWalletDiamondBalance(): Long {
        val data = loadMyPrivateAccountData()
        return data.optLong("coin_balance", 0L) + data.optLong("earned_diamond_balance", 0L)
    }

    fun loadLiveGiftEvents(roomKey: String, since: String): List<LiveGiftEvent> {
        val payload = JSONObject().put("p_room_key", roomKey).put("p_since", since)
        val request = authedRequest("$base/rest/v1/rpc/get_live_gift_events")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر تحديث هدايا البث (${response.code}): $body")
            val rows = JSONArray(body)
            return (0 until rows.length()).map { i ->
                val row = rows.getJSONObject(i)
                LiveGiftEvent(
                    row.optString("gift_id"), row.optString("sender_id"),
                    row.optString("sender_name").ifBlank { "مستخدم" },
                    row.optString("sender_avatar").takeIf { it.isNotBlank() },
                    row.optString("receiver_id"), row.optString("receiver_name").ifBlank { "صاحب البث" },
                    row.optString("gift_key"), row.optString("gift_name").ifBlank { "هدية" },
                    row.optString("gift_emoji").ifBlank { "🎁" },
                    row.optInt("quantity", 1).coerceIn(1, 20),
                    row.optInt("unit_cost", 0).coerceAtLeast(0),
                    row.optString("created_at"),
                    row.optInt("sender_level", 1).coerceIn(1, 40),
                    row.optInt("receiver_level", 1).coerceIn(1, 40)
                )
            }
        }
    }

    fun loadLiveGiftRoomStats(roomKey: String): LiveGiftRoomStats {
        val payload = JSONObject().put("p_room_key", roomKey)
        val request = authedRequest("$base/rest/v1/rpc/get_live_gift_room_stats")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("تعذر تحميل إحصائيات دعم البث (${response.code}): $body")
            }
            val json = JSONObject(body)
            val supporterRows = json.optJSONArray("top_supporters") ?: JSONArray()
            val supporters = (0 until supporterRows.length()).map { index ->
                val row = supporterRows.getJSONObject(index)
                LiveGiftSupporter(
                    userId = row.optString("user_id"),
                    displayName = row.optString("display_name").ifBlank { "مستخدم" },
                    avatarUrl = row.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
                    diamonds = row.optLong("diamonds", 0L).coerceAtLeast(0L),
                    giftCount = row.optLong("gift_count", 0L).coerceAtLeast(0L),
                    accountLevel = row.optInt("account_level", 1).coerceIn(1, 40)
                )
            }
            return LiveGiftRoomStats(
                totalDiamonds = json.optLong("total_diamonds", 0L).coerceAtLeast(0L),
                giftCount = json.optLong("gift_count", 0L).coerceAtLeast(0L),
                giftUnits = json.optLong("gift_units", 0L).coerceAtLeast(0L),
                supporterCount = json.optLong("supporter_count", 0L).coerceAtLeast(0L),
                mySentDiamonds = json.optLong("my_sent_diamonds", 0L).coerceAtLeast(0L),
                myReceivedDiamonds = json.optLong("my_received_diamonds", 0L).coerceAtLeast(0L),
                mySentGiftCount = json.optLong("my_sent_gift_count", 0L).coerceAtLeast(0L),
                myReceivedGiftCount = json.optLong("my_received_gift_count", 0L).coerceAtLeast(0L),
                topSupporters = supporters
            )
        }
    }

    fun loadLiveGiftHistory(roomKey: String): List<String> {
        val rooms = publicRows("live_rooms?room_key=eq.$roomKey&select=id&limit=1")
        if (rooms.length() == 0) return emptyList()
        val roomId = rooms.getJSONObject(0).optString("id")
        val rows = fetchAuthedRows("live_gift_transactions?room_id=eq.$roomId&select=gift_key,quantity,created_at&order=created_at.desc&limit=30")
        return (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            val emoji = when (row.optString("gift_key")) {
                "rose" -> "🌹"; "gift_box" -> "🎁"; "clap" -> "👏"; else -> "🎁"
            }
            "$emoji × ${row.optInt("quantity", 1)}"
        }
    }

    fun moderateLiveRoom(roomKey: String, targetUserId: String, action: String) {
        val payload = JSONObject().put("room", roomKey)
            .put("targetUserId", targetUserId).put("action", action)
        val request = authedRequest("$base/functions/v1/live-room-moderation")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(body) }.getOrElse { JSONObject() }
            if (!response.isSuccessful) throw IOException(json.optString("error").ifBlank { "تعذر تنفيذ الإجراء (${response.code})" })
        }
    }

    fun loadLiveChatMessages(roomKey: String): List<LiveChatItem> {
        val encodedRoom = java.net.URLEncoder.encode(roomKey, "UTF-8")
        val rows = fetchAuthedRows("live_chat_messages?room_key=eq.$encodedRoom&select=id,user_id,body,created_at&order=created_at.asc&limit=60")
        val ids = (0 until rows.length()).map { rows.getJSONObject(it).optString("user_id") }.distinct()
        val profiles = loadPublicProfiles(ids).associateBy { it.id }
        return (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            val userId = row.optString("user_id")
            val profile = profiles[userId]
            LiveChatItem(row.optString("id"), userId, row.optString("body"),
                profile?.displayName ?: "مستخدم", profile?.avatarUrl, row.optString("created_at"),
                profile?.username.orEmpty(), profile?.accountLevel ?: 1, profile?.isVerified ?: false)
        }
    }

    fun loadLiveRoomAssistantMessages(roomKey: String): List<LiveRoomAssistantMessage> {
        val encodedRoom = java.net.URLEncoder.encode(roomKey, "UTF-8")
        val rows = fetchAuthedRows(
            "live_room_assistant_messages?room_key=eq.$encodedRoom&select=id,body,created_at,sender_kind&order=created_at.desc&limit=6"
        )
        val latestMessages = (0 until rows.length()).mapNotNull { index ->
            val row = rows.getJSONObject(index)
            if (row.optString("sender_kind") != "assistant") return@mapNotNull null
            LiveRoomAssistantMessage(
                id = row.optString("id"),
                body = row.optString("body"),
                createdAt = row.optString("created_at")
            )
        }
        return latestMessages.reversed()
    }

    fun requestLiveRoomAssistant(roomKey: String, action: String, sessionKey: String) {
        if (action !in setOf("welcome", "pulse")) throw IOException("طلب مساعد البث غير صالح")
        val payload = JSONObject()
            .put("roomKey", roomKey)
            .put("action", action)
            .put("sessionKey", sessionKey)
        val request = authedRequest("$base/functions/v1/live-room-assistant")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(body) }.getOrElse { JSONObject() }
            if (!response.isSuccessful) {
                throw IOException(json.optString("error").ifBlank { "تعذر تشغيل مساعد البث (${response.code})" })
            }
        }
    }

    fun sendLiveChatMessage(roomKey: String, body: String) {
        val userId = currentUserId() ?: throw IOException("سجّل الدخول لإرسال تعليق")
        val clean = body.trim()
        if (clean.isBlank()) return
        if (clean.length > 500) throw IOException("التعليق طويل جداً")
        val payload = JSONObject().put("room_key", roomKey).put("user_id", userId).put("body", clean)
        val request = authedRequest("$base/rest/v1/live_chat_messages")
            .addHeader("Content-Type", "application/json")
            .addHeader("Prefer", "return=minimal")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("تعذر إرسال التعليق (${response.code})")
        }
    }

    fun createLiveRoom(title: String, roomType: String, coverUri: Uri? = null, isAdminRoom: Boolean = false): String {
        val userId = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        val requestedAdminRoom = isAdminRoom || roomType == "admin_video"
        if (requestedAdminRoom && userId != "b4bc6de4-5df5-4f8c-a22b-d4a03797fddd") {
            throw IOException("إنشاء غرفة الإدارة متاح لحساب المدير فقط.")
        }
        val roomKey = "live-" + UUID.randomUUID().toString().replace("-", "").take(20)
        val coverUrl = coverUri?.let { uploadLiveCover(it, roomKey) }
        val payload = JSONObject()
            .put("room_key", roomKey)
            .put("title", title.trim().ifBlank { "بث مباشر" })
            .put("room_type", if (roomType == "admin_video") "video" else roomType)
            .put("is_admin_room", requestedAdminRoom)
            .put("owner_id", userId)
            .put("cover_url", coverUrl ?: JSONObject.NULL)
            .put("is_live", true)
        val request = authedRequest("$base/rest/v1/live_rooms")
            .addHeader("Content-Type", "application/json")
            .addHeader("Prefer", "return=representation")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر إنشاء الغرفة (${response.code}): $body")
            val rows = JSONArray(body)
            if (rows.length() == 0) throw IOException("لم يتم إنشاء الغرفة")
            return rows.getJSONObject(0).optString("room_key")
        }
    }

    /** Ends the room on the server, removes it from discovery, and disconnects every viewer. */
    fun endLiveRoom(roomKey: String) {
        if (currentUserId().isNullOrBlank()) throw IOException("سجّل الدخول أولاً")
        val payload = JSONObject()
            .put("room", roomKey)
            .put("action", "end")
        val request = authedRequest("$base/functions/v1/livekit-token")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(body) }.getOrElse { JSONObject() }
            if (!response.isSuccessful || !json.optBoolean("ended", false)) {
                throw IOException(
                    json.optString("error").ifBlank {
                        "تعذر إنهاء البث بالكامل (${response.code})"
                    }
                )
            }
        }
    }

    private fun uploadLiveCover(uri: Uri, roomKey: String): String {
        val userId = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        val token = accessToken ?: throw IOException("سجّل الدخول أولاً")
        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
        if (!mime.startsWith("image/")) throw IOException("اختَر صورة صالحة للغلاف")
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IOException("تعذرت قراءة صورة الغلاف")
        if (bytes.size > 8 * 1024 * 1024) throw IOException("حجم صورة الغلاف أكبر من 8 ميغابايت")
        val extension = when (mime.substringAfter("/", "jpeg")) { "png" -> "png"; "webp" -> "webp"; else -> "jpg" }
        val path = userId + "/" + roomKey + "." + extension
        val upload = Request.Builder().url(base + "/storage/v1/object/live-covers/" + path)
            .addHeader("apikey", key).addHeader("Authorization", "Bearer " + token)
            .addHeader("Content-Type", mime).addHeader("x-upsert", "true")
            .put(bytes.toRequestBody(mime.toMediaType())).build()
        client.newCall(upload).execute().use { response ->
            if (!response.isSuccessful) throw IOException("فشل رفع غلاف البث (" + response.code + ")")
        }
        return base + "/storage/v1/object/public/live-covers/" + path + "?v=" + System.currentTimeMillis()
    }
    fun authenticateWithGoogle(idToken: String, rawNonce: String): String {
        if (idToken.isBlank() || rawNonce.isBlank()) {
            throw IOException("بيانات تسجيل Google غير مكتملة")
        }

        val payload = JSONObject()
            .put("provider", "google")
            .put("id_token", idToken)
            .put("nonce", rawNonce)
        val request = Request.Builder()
            .url("$base/auth/v1/token?grant_type=id_token")
            .addHeader("apikey", key)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            val json = runCatching { JSONObject(body) }.getOrElse { JSONObject() }
            if (!response.isSuccessful) {
                val message = listOf("msg", "message", "error_description", "error")
                    .firstNotNullOfOrNull { field ->
                        json.optString(field).takeIf { it.isNotBlank() && it != "null" }
                    }
                throw IOException(message ?: "فشل تسجيل الدخول باستخدام Google (${response.code})")
            }

            val token = json.optString("access_token").takeIf { it.isNotBlank() }
                ?: throw IOException("Supabase ما رجّع جلسة تسجيل الدخول")
            val refreshToken = json.optString("refresh_token").takeIf { it.isNotBlank() }
                ?: throw IOException("Supabase ما رجّع رمز تحديث الجلسة")
            val userId = json.optJSONObject("user")?.optString("id")?.takeIf { it.isNotBlank() }
                ?: throw IOException("تعذر تحديد حساب Google داخل الرافدين تيك")

            prefs.edit()
                .putString("access_token", token)
                .putString("refresh_token", refreshToken)
                .putString("user_id", userId)
                .apply()
            return "تم تسجيل الدخول باستخدام Google"
        }
    }

    fun hasSession(): Boolean = !accessToken.isNullOrBlank()
    fun signOut() {
        accessToken = null
        prefs.edit().remove("refresh_token").remove("user_id").apply()
    }

    fun authenticate(email: String, password: String, createAccount: Boolean): String {
        val endpoint = if (createAccount) "/auth/v1/signup" else "/auth/v1/token?grant_type=password"
        val payload = JSONObject().put("email", email).put("password", password)
        val request = Request.Builder().url(base + endpoint).addHeader("apikey", key)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching {
                    val error = JSONObject(body)
                    error.optString("msg").ifBlank { error.optString("message") }
                }.getOrNull()
                throw IOException(message?.ifBlank { null } ?: "تعذر تسجيل الدخول، تحقق من البيانات وحاول مرة ثانية")
            }
            val json = JSONObject(body)
            val token = json.optString("access_token")
            if (token.isNotBlank()) {
                accessToken = token
                prefs.edit().putString("refresh_token", json.optString("refresh_token"))
                    .putString("user_id", json.optJSONObject("user")?.optString("id")).apply()
            }
            return if (token.isBlank() && createAccount)
                "تم إنشاء الحساب. إذا طُلب تأكيد البريد، فعّل حسابك ثم سجّل الدخول."
            else "تم تسجيل الدخول"
        }
    }

    fun loadVideos(limit: Int = 2, offset: Int = 0): List<TikVideo> {
        val token = accessToken ?: key
        val safeLimit = limit.coerceIn(1, 20)
        val safeOffset = offset.coerceAtLeast(0)
        val payload = JSONObject().put("p_limit", safeLimit).put("p_offset", safeOffset)
        val request = Request.Builder()
            .url("$base/rest/v1/rpc/get_ranked_videos_feed")
            .addHeader("apikey", key)
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر تحميل الفيديوهات (${response.code}): $body")
            val array = JSONArray(body)
            return (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                val stored = item.optString("video_url")
                val path = item.optString("storage_path")
                val encodedPath = path.split("/").joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8") }
                val url = if (stored.isNotBlank()) stored else "$base/storage/v1/object/public/videos/$encodedPath"
                TikVideo(
                    item.optString("id"),
                    item.optString("caption"),
                    url,
                    item.optString("user_id"),
                    item.optString("display_name").takeIf { it.isNotBlank() }
                        ?: item.optString("username"),
                    item.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
                    item.optString("media_type", "video"),
                    item.optString("visibility", "public"),
                    item.optString("username"),
                    item.optLong("view_count", 0L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
                )
            }
        }
    }


    private fun authedRequest(url: String): Request.Builder {
        val token = accessToken ?: throw IOException("سجّل الدخول أولاً")
        return Request.Builder().url(url).addHeader("apikey", key)
            .addHeader("Authorization", "Bearer $token")
    }

    fun currentUserId(): String? = prefs.getString("user_id", null)

    fun loadProfile(): JSONObject {
        val userId = currentUserId() ?: throw IOException("تعذر تحديد الحساب")
        val request = authedRequest("$base/rest/v1/profiles?id=eq.$userId&select=username,display_name,bio,avatar_url,public_id,account_level,creator_level")
            .get().build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر تحميل الملف الشخصي")
            val rows = JSONArray(body)
            if (rows.length() == 0) return JSONObject()
            val profile = rows.getJSONObject(0)
            val privateData = loadMyPrivateAccountData()
            listOf("coin_balance", "earned_diamond_balance", "support_points", "received_support_points")
                .forEach { key -> profile.put(key, privateData.optLong(key, 0L)) }
            return profile
        }
    }



    private fun fetchAuthedRows(path: String): JSONArray {
        val request = authedRequest("$base/rest/v1/$path").get().build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر تحميل بيانات الحساب (${response.code})")
            return JSONArray(body)
        }
    }

    private fun parseVideoRows(rows: JSONArray): List<TikVideo> {
        return (0 until rows.length()).map { index ->
            val item = rows.getJSONObject(index)
            val stored = item.optString("video_url")
            val path = item.optString("storage_path")
            val encodedPath = path.split("/").joinToString("/") { java.net.URLEncoder.encode(it, "UTF-8") }
            val url = if (stored.isNotBlank()) stored else "$base/storage/v1/object/public/videos/$encodedPath"
            val creator = item.optJSONObject("profiles")
            TikVideo(
                item.optString("id"),
                item.optString("caption"),
                url,
                item.optString("user_id"),
                creator?.optString("display_name")?.takeIf { it.isNotBlank() }
                    ?: creator?.optString("username").orEmpty(),
                creator?.optString("avatar_url")?.takeIf { it.isNotBlank() },
                item.optString("media_type", "video"),
                item.optString("visibility", "public"),
                creator?.optString("username").orEmpty(),
                item.optLong("view_count", 0L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt(),
                creator?.optBoolean("is_verified", false) ?: false
            )
        }
    }


    fun loadSavedVideos(): List<TikVideo> = loadRelatedVideos("saved_videos")
    fun loadLikedVideos(): List<TikVideo> = loadRelatedVideos("likes")

    private fun loadRelatedVideos(table: String): List<TikVideo> {
        val userId = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        val relations = fetchAuthedRows("$table?user_id=eq.$userId&select=video_id&order=created_at.desc&limit=100")
        if (relations.length() == 0) return emptyList()
        val ids = (0 until relations.length()).map { relations.getJSONObject(it).optString("video_id") }
        val fields = "id,caption,video_url,storage_path,user_id,media_type,profiles!videos_user_id_fkey(display_name,username,avatar_url,is_verified)"
        val rows = fetchAuthedRows("videos?id=in.(${ids.joinToString(",")})&select=$fields&limit=100")
        val byId = (0 until rows.length()).associateBy { rows.getJSONObject(it).optString("id") }
        return attachVideoViewCounts(ids.mapNotNull { id -> byId[id]?.let { parseVideoRows(JSONArray().put(it))[0] } })
    }

    private fun attachVideoViewCounts(posts: List<TikVideo>): List<TikVideo> {
        if (posts.isEmpty()) return posts
        val ids = posts.map { it.id }.distinct()
        val payload = JSONObject().put("p_video_ids", JSONArray(ids))
        val request = Request.Builder().url("$base/rest/v1/rpc/get_video_view_counts")
            .addHeader("apikey", key)
            .addHeader("Authorization", "Bearer ${accessToken ?: key}")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        val counts = runCatching { client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر تحميل مشاهدات المنشورات (${response.code})")
            val rows = JSONArray(body)
            (0 until rows.length()).associate { index ->
                val row = rows.getJSONObject(index)
                row.optString("video_id") to row.optLong("view_count", 0L)
            }
        } }.getOrElse { return posts }
        return posts.map { post ->
            post.copy(viewCount = counts[post.id]?.coerceIn(0L, Int.MAX_VALUE.toLong())?.toInt() ?: 0)
        }
    }

    fun loadMyProfileStats(): TikProfileStats {
        val userId = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        val fields = "id,caption,video_url,storage_path,user_id,media_type,profiles!videos_user_id_fkey(display_name,username,avatar_url)"
        val videoRows = fetchAuthedRows("videos?user_id=eq.$userId&select=$fields&order=created_at.desc&limit=100")
        val posts = attachVideoViewCounts(parseVideoRows(videoRows))
        val following = fetchAuthedRows("follows?follower_id=eq.$userId&select=followed_id").length()
        val followers = fetchAuthedRows("follows?followed_id=eq.$userId&select=follower_id").length()
        val likes = if (posts.isEmpty()) 0 else {
            val ids = posts.joinToString(",") { it.id }
            fetchAuthedRows("likes?video_id=in.($ids)&select=video_id&limit=1000").length()
        }
        return TikProfileStats(posts, following, followers, likes)
    }

    fun setProfileVerified(publicId: Long, verified: Boolean) {
        if (publicId <= 0L) throw IOException("أدخل رقم حساب صحيح")
        val payload = JSONObject().put("p_public_id", publicId).put("p_verified", verified)
        val request = authedRequest("$base/rest/v1/rpc/admin_set_profile_verified")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException(body.ifBlank { "تعذر تحديث التوثيق" })
        }
    }

    fun setLiveRoomTrending(publicId: Long, trendingNumber: Int, enabled: Boolean) {
        if (publicId <= 0L) throw IOException("أدخل رقم حساب صحيح")
        if (enabled && trendingNumber <= 0) throw IOException("رقم الترند يجب أن يكون أكبر من صفر")
        val payload = JSONObject()
            .put("p_public_id", publicId)
            .put("p_trending_number", if (enabled) trendingNumber else JSONObject.NULL)
            .put("p_enabled", enabled)
        val request = authedRequest("$base/rest/v1/rpc/admin_set_live_room_trending")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { JSONObject(body).optString("message") }.getOrNull()
                throw IOException(message?.takeIf { it.isNotBlank() } ?: "تعذر تحديث ترند البث")
            }
        }
    }

    fun isSuperAdmin(): Boolean {
        val request = authedRequest("$base/rest/v1/rpc/is_super_admin")
            .addHeader("Content-Type", "application/json")
            .post("{}".toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر التحقق من صلاحيات الإدارة")
            return body.trim().equals("true", ignoreCase = true)
        }
    }

    data class AdminWalletAccount(
        val publicId: Long,
        val username: String,
        val displayName: String,
        val coinBalance: Long
    )

    fun loadAdminWalletByPublicId(publicId: Long): AdminWalletAccount {
        val payload = JSONObject().put("p_public_id", publicId)
        val request = authedRequest("$base/rest/v1/rpc/admin_get_wallet_by_public_id")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر العثور على الحساب: $body")
            val rows = JSONArray(body)
            if (rows.length() == 0) throw IOException("لا يوجد حساب بهذا الـ ID")
            val row = rows.getJSONObject(0)
            return AdminWalletAccount(
                row.optLong("public_id", publicId),
                row.optString("username"),
                row.optString("display_name"),
                row.optLong("coin_balance", 0L)
            )
        }
    }

    data class AdminGamePointsAccount(val publicId: Long, val username: String, val displayName: String, val gamePoints: Long)

    fun loadAdminGamePointsByPublicId(publicId: Long): AdminGamePointsAccount {
        val payload = JSONObject().put("p_public_id", publicId)
        val request = authedRequest("$base/rest/v1/rpc/admin_get_game_points_by_public_id")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر العثور على الحساب: $body")
            val row = JSONObject(body)
            return AdminGamePointsAccount(row.optLong("public_id", publicId), row.optString("username"), row.optString("display_name"), row.optLong("game_points", 0L))
        }
    }

    fun adjustAdminGamePointsByPublicId(publicId: Long, delta: Long, note: String): Long {
        val payload = JSONObject().put("p_public_id", publicId).put("p_delta", delta).put("p_reason", note)
        val request = authedRequest("$base/rest/v1/rpc/admin_adjust_game_points_by_public_id")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر تعديل ماسات الألعاب: $body")
            return body.trim().trim('"').toLongOrNull() ?: throw IOException("تعذر قراءة رصيد الألعاب الجديد")
        }
    }

    fun adjustAdminWalletByPublicId(publicId: Long, amount: Long, action: String, note: String): Long {
        val payload = JSONObject()
            .put("p_public_id", publicId)
            .put("p_amount", amount)
            .put("p_action", action)
            .put("p_note", note)
        val request = authedRequest("$base/rest/v1/rpc/admin_adjust_coins_by_public_id")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر تعديل الماسات: $body")
            return body.trim().trim('"').toLongOrNull()
                ?: throw IOException("تم إرسال الطلب لكن تعذر قراءة الرصيد الجديد")
        }
    }

    fun updateMyPublicId(publicId: Long) {
        val payload = JSONObject().put("p_public_id", publicId)
        val request = authedRequest("$base/rest/v1/rpc/update_my_public_id")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر تحديث ID الحساب: $body")
        }
    }

    fun updateProfile(displayName: String, username: String, bio: String, publicId: Long) {
        val userId = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        if (displayName.isBlank()) throw IOException("اكتب اسم العرض")
        if (!username.matches(Regex("[A-Za-z0-9_]{3,24}"))) {
            throw IOException("اسم المستخدم يجب أن يكون 3-24 حرفاً إنجليزياً أو رقماً أو _")
        }
        if (publicId !in 10000000L..99999999L) throw IOException("ID الحساب يجب أن يكون 8 أرقام")
        val payload = JSONObject().put("display_name", displayName.trim())
            .put("username", username.trim()).put("bio", bio.trim())
        val request = authedRequest("$base/rest/v1/profiles?id=eq.$userId")
            .addHeader("Content-Type", "application/json")
            .addHeader("Prefer", "return=minimal")
            .patch(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val body = response.body?.string().orEmpty()
                throw IOException(if (response.code == 409) "اسم المستخدم مستخدم من شخص آخر" else "تعذر حفظ الملف الشخصي: ${response.code} $body")
            }
        }
        updateMyPublicId(publicId)
    }

    fun uploadAvatar(uri: Uri): String {
        val userId = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        val token = accessToken ?: throw IOException("سجّل الدخول أولاً")
        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
        if (!mime.startsWith("image/")) throw IOException("اختَر صورة")
        val sourceBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("تعذرت قراءة الصورة")
        if (sourceBytes.size > 15 * 1024 * 1024) throw IOException("حجم الصورة أكبر من 15 ميغابايت")
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(sourceBytes, 0, sourceBytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("ملف الصورة غير صالح")
        val sample = Integer.highestOneBit((minOf(bounds.outWidth, bounds.outHeight) / 1024).coerceAtLeast(1))
        val options = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = android.graphics.BitmapFactory.decodeByteArray(sourceBytes, 0, sourceBytes.size, options)
            ?: throw IOException("تعذر تجهيز الصورة")
        val side = minOf(decoded.width, decoded.height)
        val left = (decoded.width - side) / 2
        val top = (decoded.height - side) / 2
        val square = android.graphics.Bitmap.createBitmap(decoded, left, top, side, side)
        val output = java.io.ByteArrayOutputStream()
        square.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, output)
        if (square !== decoded) square.recycle()
        decoded.recycle()
        val bytes = output.toByteArray()
        val path = "$userId/avatar.jpg"
        val upload = Request.Builder().url("$base/storage/v1/object/avatars/$path")
            .addHeader("apikey", key).addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", "image/jpeg").addHeader("x-upsert", "true")
            .put(bytes.toRequestBody("image/jpeg".toMediaType())).build()
        client.newCall(upload).execute().use { response ->
            if (!response.isSuccessful) throw IOException("فشل رفع الصورة (${response.code})")
        }
        val publicUrl = "$base/storage/v1/object/public/avatars/$path?v=${System.currentTimeMillis()}"
        val update = authedRequest("$base/rest/v1/profiles?id=eq.$userId")
            .addHeader("Content-Type", "application/json")
            .addHeader("Prefer", "return=minimal")
            .patch(JSONObject().put("avatar_url", publicUrl).toString()
                .toRequestBody("application/json".toMediaType())).build()
        client.newCall(update).execute().use { response ->
            if (!response.isSuccessful) throw IOException("تم رفع الصورة لكن تعذر ربطها بالحساب")
        }
        return publicUrl
    }

    fun isLiked(videoId: String): Boolean = exists("likes", videoId)
    fun isSaved(videoId: String): Boolean = exists("saved_videos", videoId)

    private fun exists(table: String, videoId: String): Boolean {
        val userId = currentUserId() ?: return false
        val request = authedRequest("$base/rest/v1/$table?user_id=eq.$userId&video_id=eq.$videoId&select=video_id")
            .get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return false
            return JSONArray(response.body?.string().orEmpty()).length() > 0
        }
    }

    fun isFollowing(userId: String): Boolean {
        val me = currentUserId() ?: return false
        val rows = fetchAuthedRows("follows?follower_id=eq.$me&followed_id=eq.$userId&select=followed_id")
        return rows.length() > 0
    }

    fun toggleFollow(userId: String): Boolean {
        val me = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        if (me == userId) throw IOException("ما تكدر تتابع حسابك")
        val already = isFollowing(userId)
        val url = "$base/rest/v1/follows?follower_id=eq.$me&followed_id=eq.$userId"
        val request = if (already) {
            authedRequest(url).delete().build()
        } else {
            authedRequest("$base/rest/v1/follows?on_conflict=follower_id,followed_id")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=ignore-duplicates,return=minimal")
                .post(JSONObject().put("follower_id", me).put("followed_id", userId)
                    .toString().toRequestBody("application/json".toMediaType()))
                .build()
        }
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("تعذر تحديث المتابعة (${response.code})")
        }
        return !already
    }

    fun recordVideoView(videoId: String): Int {
        val viewerKey = currentUserId() ?: prefs.getString("anonymous_viewer_key", null)
            ?: UUID.randomUUID().toString().also { prefs.edit().putString("anonymous_viewer_key", it).apply() }
        val payload = JSONObject().put("p_video_id", videoId).put("p_viewer_key", viewerKey)
        val request = Request.Builder().url("$base/rest/v1/rpc/record_video_view")
            .addHeader("apikey", key).addHeader("Authorization", "Bearer ${accessToken ?: key}")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر تسجيل المشاهدة (${response.code})")
            return body.trim().trim('"').toIntOrNull() ?: 0
        }
    }

    fun deleteVideo(videoId: String) {
        val userId = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        val request = authedRequest("$base/rest/v1/videos?id=eq.$videoId&user_id=eq.$userId").delete().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("تعذر حذف الفيديو (${response.code})")
        }
    }

    fun updateVideoPrivacy(videoId: String, visibility: String) {
        if (visibility !in setOf("public", "private")) throw IOException("إعداد خصوصية غير صالح")
        val userId = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        val request = authedRequest("$base/rest/v1/videos?id=eq.$videoId&user_id=eq.$userId")
            .addHeader("Content-Type", "application/json").addHeader("Prefer", "return=minimal")
            .patch(JSONObject().put("visibility", visibility).toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("تعذر تحديث الخصوصية (${response.code})")
        }
    }

    fun videoLikeCount(videoId: String): Int =
        fetchAuthedRows("likes?video_id=eq.$videoId&select=video_id&limit=1000").length()

    fun videoCommentCount(videoId: String): Int =
        fetchAuthedRows("comments?video_id=eq.$videoId&select=id&limit=1000").length()

    fun toggleLike(videoId: String): Boolean = toggleRelation("likes", videoId)
    fun toggleSaved(videoId: String): Boolean = toggleRelation("saved_videos", videoId)

    private fun toggleRelation(table: String, videoId: String): Boolean {
        val userId = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        val already = exists(table, videoId)
        val builder = authedRequest("$base/rest/v1/$table?user_id=eq.$userId&video_id=eq.$videoId")
            .addHeader("Content-Type", "application/json")
        val request = if (already) builder.delete().build() else builder
            .post(JSONObject().put("user_id", userId).put("video_id", videoId)
                .toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("تعذر تحديث التفاعل (${response.code})")
        }
        return !already
    }

    fun loadComments(videoId: String): List<TikComment> {
        val token = accessToken ?: key
        val request = Request.Builder()
            .url("$base/rest/v1/comments?video_id=eq.$videoId&select=body,user_id,profiles!comments_user_id_fkey(display_name,username,avatar_url,is_verified)&order=created_at.desc&limit=100")
            .addHeader("apikey", key).addHeader("Authorization", "Bearer $token").get().build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر تحميل التعليقات")
            val rows = JSONArray(body)
            return (0 until rows.length()).map { i ->
                val row = rows.getJSONObject(i)
                val profile = row.optJSONObject("profiles")
                TikComment(
                    body = row.optString("body"),
                    displayName = profile?.optString("display_name")?.takeIf { it.isNotBlank() } ?: "مستخدم",
                    username = profile?.optString("username").orEmpty(),
                    avatarUrl = profile?.optString("avatar_url")?.takeIf { it.isNotBlank() },
                    userId = row.optString("user_id"),
                    isVerified = profile?.optBoolean("is_verified", false) ?: false
                )
            }
        }
    }

    fun addComment(videoId: String, body: String) {
        val userId = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        val payload = JSONObject().put("video_id", videoId).put("user_id", userId).put("body", body)
        val request = authedRequest("$base/rest/v1/comments")
            .addHeader("Content-Type", "application/json").addHeader("Prefer", "return=minimal")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("تعذر إضافة التعليق (${response.code})")
        }
    }


    data class DiscoverProfile(
        val id: String, val username: String, val displayName: String, val avatarUrl: String?,
        val accountLevel: Int = 1, val creatorLevel: Int = 1, val publicId: Long = 0L,
        val bio: String = "", val supportPoints: Long = 0L, val receivedSupportPoints: Long = 0L,
        val isVerified: Boolean = false
    )
    data class InboxConversation(val userId: String, val username: String, val displayName: String, val avatarUrl: String?, val lastMessage: String)
    data class DirectMessage(val id: String, val senderId: String, val body: String, val createdAt: String)

    private fun publicRows(path: String): JSONArray {
        val token = accessToken ?: key
        val request = Request.Builder().url("$base/rest/v1/$path")
            .addHeader("apikey", key).addHeader("Authorization", "Bearer $token").get().build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر تحميل البيانات (${response.code})")
            return JSONArray(body)
        }
    }

    fun loadPublicProfiles(userIds: List<String>): List<DiscoverProfile> {
        val ids = userIds.distinct().filter { it.matches(Regex("[A-Fa-f0-9-]{16,}")) }
        if (ids.isEmpty()) return emptyList()
        val rows = publicRows("profiles?id=in.(${ids.joinToString(",")})&select=id,public_id,username,display_name,avatar_url,account_level,creator_level,is_verified")
        return (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            DiscoverProfile(row.optString("id"), row.optString("username"),
                row.optString("display_name").ifBlank { row.optString("username").ifBlank { "مستخدم" } },
                row.optString("avatar_url").takeIf { it.isNotBlank() },
                row.optInt("account_level", 1).coerceIn(1, 40),
                row.optInt("creator_level", 1).coerceIn(1, 40),
                row.optLong("public_id", 0L),
                isVerified = row.optBoolean("is_verified", false)
            )
        }
    }

    fun loadPublicProfile(userId: String): DiscoverProfile {
        // Only request profile fields exposed to signed-in users by the public profiles policy.
        // Wallet/support point totals are private and must not be fetched through this public endpoint.
        val rows = publicRows("profiles?id=eq.$userId&select=id,public_id,username,display_name,avatar_url,account_level,creator_level,bio,is_verified&limit=1")
        if (rows.length() == 0) throw IOException("الحساب غير موجود")
        val row = rows.getJSONObject(0)
        return DiscoverProfile(row.optString("id"), row.optString("username"),
            row.optString("display_name").ifBlank { row.optString("username") },
            row.optString("avatar_url").takeIf { it.isNotBlank() },
            row.optInt("account_level", 1).coerceIn(1, 40),
            row.optInt("creator_level", 1).coerceIn(1, 40),
            row.optLong("public_id", 0L),
            row.optString("bio"),
            isVerified = row.optBoolean("is_verified", false)
        )
    }

    fun loadFollowProfiles(userId: String, followers: Boolean): List<DiscoverProfile> {
        val rows = if (followers) {
            publicRows("follows?followed_id=eq.$userId&select=profiles!follows_follower_id_fkey(id,username,display_name,avatar_url)&limit=500")
        } else {
            publicRows("follows?follower_id=eq.$userId&select=profiles!follows_followed_id_fkey(id,username,display_name,avatar_url)&limit=500")
        }
        val relation = if (followers) "profiles" else "profiles"
        return (0 until rows.length()).mapNotNull { i ->
            val profile = rows.getJSONObject(i).optJSONObject(relation) ?: return@mapNotNull null
            DiscoverProfile(
                profile.optString("id"),
                profile.optString("username"),
                profile.optString("display_name").ifBlank { profile.optString("username") },
                profile.optString("avatar_url").takeIf { it.isNotBlank() }
            )
        }
    }

    fun loadPublicProfileStats(userId: String): TikProfileStats {
        val fields = "id,caption,video_url,storage_path,user_id,media_type,profiles!videos_user_id_fkey(display_name,username,avatar_url)"
        val posts = attachVideoViewCounts(parseVideoRows(publicRows("videos?user_id=eq.$userId&select=$fields&order=created_at.desc&limit=100")))
        val following = runCatching { fetchAuthedRows("follows?follower_id=eq.$userId&select=followed_id").length() }.getOrDefault(0)
        val followers = runCatching { fetchAuthedRows("follows?followed_id=eq.$userId&select=follower_id").length() }.getOrDefault(0)
        val likes = if (posts.isEmpty()) 0 else runCatching {
            val ids = posts.joinToString(",") { it.id }
            fetchAuthedRows("likes?video_id=in.($ids)&select=video_id&limit=1000").length()
        }.getOrDefault(0)
        return TikProfileStats(posts, following, followers, likes)
    }

    fun loadPublicUserVideos(userId: String): List<TikVideo> {
        val fields = "id,caption,video_url,storage_path,user_id,media_type,profiles!videos_user_id_fkey(display_name,username,avatar_url)"
        return attachVideoViewCounts(parseVideoRows(publicRows("videos?user_id=eq.$userId&select=$fields&order=created_at.desc&limit=60")))
    }
    fun searchProfiles(term: String): List<DiscoverProfile> {
        val cleaned = term.trim()
        if (cleaned.isEmpty()) return emptyList()
        val q = java.net.URLEncoder.encode("%$cleaned%", "UTF-8")
        // Keep existing name/username search and add exact matching for the account's
        // existing public ID. This does not create or modify any account identifiers.
        val publicIdFilter = cleaned.takeIf { it.matches(Regex("[0-9]{8}")) }
            ?.let { ",public_id.eq.$it" }.orEmpty()
        val rows = publicRows(
            "profiles?select=id,public_id,username,display_name,avatar_url" +
                "&or=(username.ilike.$q,display_name.ilike.$q$publicIdFilter)&limit=30"
        )
        return (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            DiscoverProfile(row.optString("id"), row.optString("username"),
                row.optString("display_name").ifBlank { row.optString("username") },
                row.optString("avatar_url").takeIf { it.isNotBlank() },
                publicId = row.optLong("public_id", 0L))
        }
    }

    fun searchVideos(term: String): List<TikVideo> {
        val q = java.net.URLEncoder.encode("%$term%", "UTF-8")
        val rows = publicRows("videos?select=id,caption,video_url,storage_path,user_id,media_type,profiles!videos_user_id_fkey(display_name,username,avatar_url)&caption=ilike.$q&order=created_at.desc&limit=30")
        return parseVideoRows(rows)
    }

    fun loadNotifications(): List<TikNotification> {
        val me = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        val rows = fetchAuthedRows("notifications?recipient_id=eq.$me&select=id,actor_id,kind,title,body,coin_amount,amount_iqd,created_at,video_id,profiles!notifications_actor_id_fkey(display_name,username)&order=created_at.desc&limit=100")
        return (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            val actor = row.optJSONObject("profiles")
            TikNotification(
                id = row.optString("id"),
                actorName = actor?.optString("display_name")?.takeIf { it.isNotBlank() } ?: "إدارة الرافدين",
                actorUsername = actor?.optString("username").orEmpty(),
                kind = row.optString("kind"),
                createdAt = row.optString("created_at"),
                videoId = row.optString("video_id").takeIf { it.isNotBlank() },
                title = row.optString("title"),
                body = row.optString("body"),
                coinAmount = row.optLong("coin_amount", 0L),
                amountIqd = row.optLong("amount_iqd", 0L)
            )
        }
    }

    fun markNotificationsRead() {
        val me = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        val request = authedRequest("$base/rest/v1/notifications?recipient_id=eq.$me&read_at=is.null")
            .addHeader("Content-Type", "application/json")
            .addHeader("Prefer", "return=minimal")
            .patch(JSONObject().put("read_at", java.time.Instant.now().toString()).toString()
                .toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("تعذر تحديث الإشعارات")
        }
    }

    fun loadInbox(): List<InboxConversation> {
        val me = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        val rows = fetchAuthedRows("messages?or=(sender_id.eq.$me,receiver_id.eq.$me)&select=id,sender_id,receiver_id,body,created_at&order=created_at.desc&limit=500")
        val latest = linkedMapOf<String, JSONObject>()
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            val peer = if (row.optString("sender_id") == me) row.optString("receiver_id") else row.optString("sender_id")
            if (peer.isNotBlank() && !latest.containsKey(peer)) latest[peer] = row
        }
        return latest.map { (peer, message) ->
            val profiles = publicRows("profiles?id=eq.$peer&select=username,display_name,avatar_url")
            val profile = if (profiles.length() > 0) profiles.getJSONObject(0) else JSONObject()
            InboxConversation(peer, profile.optString("username"),
                profile.optString("display_name").ifBlank { profile.optString("username").ifBlank { "مستخدم" } },
                profile.optString("avatar_url").takeIf { it.isNotBlank() }, message.optString("body"))
        }
    }

    fun loadConversation(otherUserId: String): List<DirectMessage> {
        val me = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        val rows = fetchAuthedRows("messages?or=(and(sender_id.eq.$me,receiver_id.eq.$otherUserId),and(sender_id.eq.$otherUserId,receiver_id.eq.$me))&select=id,sender_id,body,created_at&order=created_at.asc&limit=500")
        return (0 until rows.length()).map { i ->
            val row = rows.getJSONObject(i)
            DirectMessage(row.optString("id"), row.optString("sender_id"), row.optString("body"), row.optString("created_at"))
        }
    }

    fun sendMessage(otherUserId: String, body: String) {
        val me = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        val clean = body.trim()
        if (otherUserId.isBlank() || otherUserId == me) throw IOException("ما تكدر تراسل هذا الحساب")
        if (clean.isBlank()) return
        if (clean.length > 2000) throw IOException("الرسالة أطول من الحد المسموح (2000 حرف)")
        val payload = JSONObject().put("sender_id", me).put("receiver_id", otherUserId).put("body", clean)
        val request = authedRequest("$base/rest/v1/messages")
            .addHeader("Content-Type", "application/json").addHeader("Prefer", "return=minimal")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("تعذر إرسال الرسالة (${response.code})")
        }
    }

    private fun applyPhotoFilter(source: android.graphics.Bitmap, filter: String): android.graphics.Bitmap {
        if (filter == "طبيعي") return source
        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)
        for (i in pixels.indices) {
            val color = pixels[i]
            var r = android.graphics.Color.red(color).toFloat()
            var g = android.graphics.Color.green(color).toFloat()
            var b = android.graphics.Color.blue(color).toFloat()
            when (filter) {
                "أبيض وأسود", "رمادي" -> {
                    val gray = 0.299f * r + 0.587f * g + 0.114f * b
                    r = gray; g = gray; b = gray
                }
                "دافئ", "ذهبي" -> { r = (r + if (filter == "ذهبي") 30f else 22f).coerceAtMost(255f); g = (g + 10f).coerceAtMost(255f); b = (b - if (filter == "ذهبي") 24f else 14f).coerceAtLeast(0f) }
                "بارد" -> { r = (r - 8f).coerceAtLeast(0f); g = (g + 3f).coerceAtMost(255f); b = (b + 24f).coerceAtMost(255f) }
                "زاهي" -> {
                    val avg = (r + g + b) / 3f
                    r = (avg + (r - avg) * 1.35f).coerceIn(0f,255f)
                    g = (avg + (g - avg) * 1.35f).coerceIn(0f,255f)
                    b = (avg + (b - avg) * 1.35f).coerceIn(0f,255f)
                }
                "وردي" -> { r = (r + 22f).coerceAtMost(255f); g = (g - 5f).coerceAtLeast(0f); b = (b + 16f).coerceAtMost(255f) }
                "قديم" -> { r = (r * .92f + 20f).coerceIn(0f,255f); g = (g * .88f + 15f).coerceIn(0f,255f); b = (b * .72f + 8f).coerceIn(0f,255f) }
                "سينما" -> { r = (r * 1.10f - 8f).coerceIn(0f,255f); g = (g * 1.04f - 4f).coerceIn(0f,255f); b = (b * .92f + 5f).coerceIn(0f,255f) }
                "ليلي" -> { r = (r * .78f).coerceAtLeast(0f); g = (g * .86f).coerceAtLeast(0f); b = (b * 1.14f).coerceAtMost(255f) }
                "ناعم" -> { r = (r * 1.04f + 8f).coerceAtMost(255f); g = (g * 1.02f + 5f).coerceAtMost(255f); b = (b + 4f).coerceAtMost(255f) }
            }
            pixels[i] = android.graphics.Color.argb(android.graphics.Color.alpha(color), r.toInt(), g.toInt(), b.toInt())
        }
        return android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    fun uploadPhoto(uri: Uri, caption: String, filter: String = "طبيعي"): String {
        val token = accessToken ?: throw IOException("سجّل الدخول أولاً")
        val userId = currentUserId() ?: throw IOException("تعذر تحديد الحساب الحالي")
        val sourceMime = context.contentResolver.getType(uri) ?: "image/jpeg"
        if (!sourceMime.startsWith("image/")) throw IOException("الملف المحدد ليس صورة")
        val mime = "image/jpeg"
        val original = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("تعذر قراءة الصورة")
        if (original.isEmpty()) throw IOException("الصورة فارغة")
        val decoded = android.graphics.BitmapFactory.decodeByteArray(original, 0, original.size)
            ?: throw IOException("صيغة الصورة غير مدعومة")
        val filtered = applyPhotoFilter(decoded, filter)
        val output = java.io.ByteArrayOutputStream()
        filtered.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, output)
        val bytes = output.toByteArray()
        if (bytes.size > 15 * 1024 * 1024) throw IOException("حجم الصورة أكبر من 15 ميغابايت")
        val path = "$userId/${UUID.randomUUID()}.jpg"
        val upload = Request.Builder().url("$base/storage/v1/object/videos/$path")
            .addHeader("apikey", key).addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", mime).put(bytes.toRequestBody(mime.toMediaType())).build()
        client.newCall(upload).execute().use { response ->
            if (!response.isSuccessful) throw IOException("فشل رفع الصورة (${response.code})")
        }
        val publicUrl = "$base/storage/v1/object/public/videos/$path"
        val row = JSONObject().put("user_id", userId).put("caption", caption)
            .put("storage_path", path).put("video_url", publicUrl).put("media_type", "image")
        val insert = Request.Builder().url("$base/rest/v1/videos")
            .addHeader("apikey", key).addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", "application/json").addHeader("Prefer", "return=minimal")
            .post(row.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(insert).execute().use { response ->
            if (!response.isSuccessful) throw IOException("تم رفع الصورة لكن تعذر نشرها (${response.code})")
        }
        return "تم نشر الصورة بنجاح"
    }

    fun uploadVideo(uri: Uri, caption: String): String {
        val token = accessToken ?: throw IOException("سجّل الدخول أولاً")
        val userId = currentUserId() ?: throw IOException("تعذر تحديد الحساب الحالي")
        val mime = if (uri.scheme == "file") {
            android.webkit.MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase().orEmpty())
                ?: "video/mp4"
        } else {
            context.contentResolver.getType(uri) ?: "video/mp4"
        }
        if (!mime.startsWith("video/")) throw IOException("الملف المحدد ليس فيديو")

        // Stream the selected content into a temporary cache file instead of
        // readBytes(), which could hold a video of up to 100 MB in RAM.
        val tempVideo = java.io.File.createTempFile("alrafidain_upload_", ".video", context.cacheDir)
        try {
            val input = if (uri.scheme == "file") {
                java.io.FileInputStream(java.io.File(requireNotNull(uri.path)))
            } else {
                context.contentResolver.openInputStream(uri)
            } ?: throw IOException("تعذر قراءة الفيديو من الجهاز")
            input.use { source ->
                tempVideo.outputStream().buffered().use { destination ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var totalBytes = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        totalBytes += count
                        if (totalBytes > 100L * 1024L * 1024L) {
                            throw IOException("حجم الفيديو أكبر من 100 ميغابايت")
                        }
                        destination.write(buffer, 0, count)
                    }
                }
            }
            if (tempVideo.length() == 0L) throw IOException("الفيديو فارغ")

            val path = "$userId/${UUID.randomUUID()}.mp4"
            val upload = Request.Builder().url("$base/storage/v1/object/videos/$path")
                .addHeader("apikey", key).addHeader("Authorization", "Bearer $token")
                .addHeader("Content-Type", mime).addHeader("x-upsert", "false")
                .put(tempVideo.asRequestBody(mime.toMediaType())).build()
            client.newCall(upload).execute().use { response ->
                if (!response.isSuccessful) throw IOException("فشل رفع الفيديو إلى التخزين (${response.code})")
            }
            val publicUrl = "$base/storage/v1/object/public/videos/$path"
            val row = JSONObject().put("user_id", userId).put("caption", caption)
                .put("storage_path", path).put("video_url", publicUrl).put("media_type", "video")
            val insert = Request.Builder().url("$base/rest/v1/videos")
                .addHeader("apikey", key).addHeader("Authorization", "Bearer $token")
                .addHeader("Content-Type", "application/json").addHeader("Prefer", "return=minimal")
                .post(row.toString().toRequestBody("application/json".toMediaType())).build()
            client.newCall(insert).execute().use { response ->
                if (!response.isSuccessful) throw IOException("تم رفع الملف لكن تعذر تسجيله في قائمة الفيديوهات (${response.code})")
            }
            return "تم نشر الفيديو بنجاح"
        } finally {
            tempVideo.delete()
        }
    }
    fun sendLiveRoomGuestControl(roomKey: String, guestUserId: String, action: String) {
        if (action !in setOf("mute_microphone", "unmute_microphone", "disable_camera", "enable_camera")) {
            throw IOException("أمر التحكم بالضيف غير صالح")
        }
        liveGuestRpc("send_live_room_guest_control", JSONObject()
            .put("p_room_key", roomKey)
            .put("p_guest_user_id", guestUserId)
            .put("p_action", action))
    }

    fun consumeLiveRoomGuestControls(roomKey: String): List<String> {
        val result = liveGuestRpc("consume_live_room_guest_controls", JSONObject()
            .put("p_room_key", roomKey))
        val commands = result.optJSONArray("commands") ?: JSONArray()
        return (0 until commands.length()).mapNotNull { index ->
            commands.optJSONObject(index)?.optString("action")?.takeIf { it.isNotBlank() }
        }
    }

    fun cancelLiveBattleInvite(battleId: String) {
        val payload = JSONObject().put("p_battle_id", battleId)
        val request = authedRequest("$base/rest/v1/rpc/cancel_live_battle_invite")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { JSONObject(body).optString("message") }.getOrNull()
                throw IOException(message?.takeIf { it.isNotBlank() } ?: "تعذر إلغاء دعوة التحدي (${response.code})")
            }
        }
    }

    /** Uploads the designated manager's looping profile backdrop to their own videos folder. */
    fun uploadManagerProfileVideo(uri: Uri): String {
        val userId = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        val token = accessToken ?: throw IOException("سجّل الدخول أولاً")
        if (!isSuperAdmin()) throw IOException("رفع فيديو خلفية الحساب متاح للمدير فقط")
        val profile = loadProfile()
        if (profile.optLong("public_id", 0L) != 10000000L) {
            throw IOException("هذا الخيار مخصص لحساب المدير الرئيسي")
        }
        val mime = context.contentResolver.getType(uri) ?: "video/mp4"
        if (mime != "video/mp4" && mime != "application/mp4") {
            throw IOException("اختَر فيديو MP4")
        }
        val tempVideo = java.io.File.createTempFile("manager_profile_", ".mp4", context.cacheDir)
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IOException("تعذرت قراءة الفيديو")
            input.use { source ->
                tempVideo.outputStream().buffered().use { destination ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > 100L * 1024L * 1024L) {
                            throw IOException("حجم الفيديو أكبر من 100 ميغابايت")
                        }
                        destination.write(buffer, 0, count)
                    }
                }
            }
            if (tempVideo.length() == 0L) throw IOException("ملف الفيديو فارغ")
            val path = "$userId/manager-profile-gold-lion.mp4"
            val upload = Request.Builder().url("$base/storage/v1/object/videos/$path")
                .addHeader("apikey", key).addHeader("Authorization", "Bearer $token")
                .addHeader("Content-Type", "video/mp4").addHeader("x-upsert", "true")
                .put(tempVideo.asRequestBody("video/mp4".toMediaType())).build()
            client.newCall(upload).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("فشل رفع فيديو خلفية الحساب (${response.code})")
                }
            }
            return managerProfileVideoUrl(userId)
        } finally {
            tempVideo.delete()
        }
    }

    fun managerProfileVideoUrl(userId: String): String =
        "$base/storage/v1/object/public/videos/$userId/manager-profile-gold-lion.mp4?v=${System.currentTimeMillis() / 60000L}"

    fun loadMyGamePoints(): Long {
        val request = authedRequest("$base/rest/v1/rpc/get_my_game_points")
            .addHeader("Content-Type", "application/json")
            .post("{}".toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر تحميل رصيد ماسات الألعاب: $body")
            return body.trim().trim('"').toLongOrNull() ?: 0L
        }
    }

    fun getMyYummyManagerChest(): JSONObject = yummyManagerChestRpc("get_my_yummy_manager_chest")

    fun claimMyYummyManagerChest(): JSONObject = yummyManagerChestRpc("claim_my_yummy_manager_chest")

    private fun yummyManagerChestRpc(name: String): JSONObject {
        val request = authedRequest("$base/rest/v1/rpc/$name")
            .addHeader("Content-Type", "application/json")
            .post("{}".toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { JSONObject(body).optString("message") }.getOrNull()
                throw IOException(message?.takeIf { it.isNotBlank() } ?: "تعذر تحميل صندوق المدير")
            }
            return JSONObject(body)
        }
    }

    fun startNeonDuel(entryFee: Int): JSONObject {
        val payload = JSONObject().put("p_entry_fee", entryFee)
        val request = authedRequest("$base/rest/v1/rpc/start_neon_duel")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { JSONObject(body).optString("message") }.getOrNull()
                throw IOException(message?.takeIf { it.isNotBlank() } ?: "تعذر بدء المباراة")
            }
            return JSONObject(body)
        }
    }

    fun finishNeonDuel(matchId: String, playerScore: Int, aiScore: Int): JSONObject {
        val payload = JSONObject().put("p_match_id", matchId)
            .put("p_player_score", playerScore).put("p_ai_score", aiScore)
        val request = authedRequest("$base/rest/v1/rpc/finish_neon_duel")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { JSONObject(body).optString("message") }.getOrNull()
                throw IOException(message?.takeIf { it.isNotBlank() } ?: "تعذر تسوية نتيجة المباراة")
            }
            return JSONObject(body)
        }
    }

    fun playYummySpin(bet: Int, lines: Int): JSONObject {
        val payload = JSONObject().put("p_bet", bet).put("p_lines", lines)
        val request = authedRequest("$base/rest/v1/rpc/play_yummy_spin")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { JSONObject(body).optString("message") }.getOrNull()
                throw IOException(message?.takeIf { it.isNotBlank() } ?: "تعذر تنفيذ الدوران (${response.code})")
            }
            return JSONObject(body)
        }
    }
    private fun footballRpc(name: String, payload: JSONObject): JSONObject {
        val request = authedRequest("$base/rest/v1/rpc/$name")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching { JSONObject(body).optString("message") }.getOrNull()
                throw IOException(message?.takeIf { it.isNotBlank() } ?: "تعذر تنفيذ طلب توقعات كرة القدم (${response.code})")
            }
            return JSONObject(body)
        }
    }

    fun loadActiveFootballPredictionRound(): JSONObject =
        footballRpc("get_active_football_prediction_round", JSONObject())

    fun loadMyFootballPredictionTickets(): JSONArray {
        val request = authedRequest("$base/rest/v1/rpc/get_my_football_prediction_tickets")
            .addHeader("Content-Type", "application/json")
            .post("{}".toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر تحميل وصولات التوقعات")
            return JSONArray(body)
        }
    }

    fun submitFootballPrediction(teamIds: List<String>): JSONObject {
        if (teamIds.size != 5 || teamIds.distinct().size != 5) throw IOException("اختَر خمسة فرق مختلفة بالضبط")
        val ids = JSONArray().apply { teamIds.forEach { put(it) } }
        return footballRpc("submit_football_prediction", JSONObject().put("p_team_ids", ids))
    }

    fun loadAdminFootballPredictionRound(): JSONObject =
        footballRpc("admin_get_football_prediction_round", JSONObject())

    fun createFootballPredictionRound(title: String, teams: List<Pair<String, String?>>): JSONObject {
        if (teams.size != 15) throw IOException("يجب إدخال 15 فريقاً بالضبط")
        val rows = JSONArray()
        teams.forEach { (name, logoUrl) ->
            rows.put(JSONObject().put("name", name.trim()).put("logo_url", logoUrl?.takeIf { it.isNotBlank() }))
        }
        return footballRpc("admin_create_football_prediction_round",
            JSONObject().put("p_title", title.trim()).put("p_teams", rows))
    }

    fun closeFootballPredictionPicks(): JSONObject =
        footballRpc("admin_close_football_prediction_picks", JSONObject())

    fun finalizeFootballPredictionRound(): JSONObject =
        footballRpc("admin_finalize_football_prediction_round", JSONObject())

    fun cancelEmptyFootballPredictionRound(): JSONObject =
        footballRpc("admin_cancel_empty_football_prediction_round", JSONObject())

    fun loadMyFootballWallet(): Long {
        val request = authedRequest("$base/rest/v1/rpc/get_my_football_wallet")
            .addHeader("Content-Type", "application/json")
            .post("{}" .toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر تحميل محفظة كرة القدم: $body")
            return body.trim().trim('"').toLongOrNull() ?: 0L
        }
    }

    data class AdminFootballWalletAccount(
        val publicId: Long, val username: String, val displayName: String, val footballPoints: Long
    )

    fun loadAdminFootballWalletByPublicId(publicId: Long): AdminFootballWalletAccount {
        val payload = JSONObject().put("p_public_id", publicId)
        val request = authedRequest("$base/rest/v1/rpc/admin_get_football_wallet_by_public_id")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر العثور على الحساب: $body")
            val row = JSONObject(body)
            return AdminFootballWalletAccount(
                row.optLong("public_id", publicId), row.optString("username"),
                row.optString("display_name"), row.optLong("football_points", 0L)
            )
        }
    }

    fun adjustAdminFootballWalletByPublicId(publicId: Long, amount: Long, action: String, note: String): Long {
        if (amount !in listOf(5000L,10000L,15000L,20000L,25000L,30000L,35000L,40000L,45000L,50000L))
            throw IOException("اختَر مبلغاً من فئات 5,000 إلى 50,000")
        if (action !in setOf("add","withdraw")) throw IOException("نوع العملية غير صحيح")
        val payload = JSONObject().put("p_public_id",publicId).put("p_amount",amount)
            .put("p_action",action).put("p_note",note)
        val request = authedRequest("$base/rest/v1/rpc/admin_adjust_football_wallet_by_public_id")
            .addHeader("Content-Type","application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType())).build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IOException("تعذر تعديل محفظة كرة القدم: $body")
            return body.trim().trim('"').toLongOrNull() ?: throw IOException("تعذر قراءة الرصيد الجديد")
        }
    }

    fun setFootballTeamResult(teamId: String, result: String): JSONObject {
        if (result !in setOf("pending", "won", "lost", "draw")) throw IOException("نتيجة الفريق غير صحيحة")
        return footballRpc("admin_set_football_team_result",
            JSONObject().put("p_team_id", teamId).put("p_result", result))
    }

    fun uploadFootballTeamLogo(uri: Uri): String {
        val userId = currentUserId() ?: throw IOException("سجّل الدخول أولاً")
        val token = accessToken ?: throw IOException("سجّل الدخول أولاً")
        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
        if (!mime.startsWith("image/")) throw IOException("اختَر صورة صالحة للفريق")
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("تعذرت قراءة صورة الفريق")
        if (bytes.size > 8 * 1024 * 1024) throw IOException("حجم صورة الفريق أكبر من 8 ميغابايت")
        val extension = when (mime.substringAfter("/", "jpeg")) { "png" -> "png"; "webp" -> "webp"; else -> "jpg" }
        val path = "$userId/football/${UUID.randomUUID()}.$extension"
        val upload = Request.Builder().url("$base/storage/v1/object/videos/$path")
            .addHeader("apikey", key).addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", mime).addHeader("x-upsert", "false")
            .put(bytes.toRequestBody(mime.toMediaType())).build()
        client.newCall(upload).execute().use { response ->
            if (!response.isSuccessful) throw IOException("فشل رفع صورة الفريق (${response.code})")
        }
        return "$base/storage/v1/object/public/videos/$path"
    }
}
