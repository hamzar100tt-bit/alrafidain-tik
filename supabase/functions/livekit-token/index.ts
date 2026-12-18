import { createClient } from "npm:@supabase/supabase-js@2";
import { AccessToken, RoomServiceClient } from "npm:livekit-server-sdk@2";

const ADMIN_ROOM_OWNER_ID = "b4bc6de4-5df5-4f8c-a22b-d4a03797fddd";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json"
};

function json(body: Record<string, unknown>, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: corsHeaders });
}

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return json({ error: "Method not allowed" }, 405);

  const authorization = request.headers.get("Authorization") || "";
  const jwt = authorization.startsWith("Bearer ") ? authorization.slice(7) : "";
  if (!jwt) return json({ error: "سجّل الدخول أولاً." }, 401);

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const supabaseAnonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const livekitUrl = Deno.env.get("LIVEKIT_URL");
  const livekitApiKey = Deno.env.get("LIVEKIT_API_KEY");
  const livekitApiSecret = Deno.env.get("LIVEKIT_API_SECRET");
  if (!supabaseUrl || !supabaseAnonKey || !livekitUrl || !livekitApiKey || !livekitApiSecret) {
    return json({ error: "خدمة البث غير مهيأة على الخادم." }, 503);
  }

  const supabase = createClient(supabaseUrl, supabaseAnonKey, {
    global: { headers: { Authorization: `Bearer ${jwt}` } },
    auth: { persistSession: false, autoRefreshToken: false }
  });
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!serviceRoleKey) return json({ error: "خدمة صلاحيات الغرفة غير مهيأة." }, 503);
  const adminDb = createClient(supabaseUrl, serviceRoleKey, {
    auth: { persistSession: false, autoRefreshToken: false }
  });
  const { data: authData, error: authError } = await supabase.auth.getUser(jwt);
  if (authError || !authData.user) return json({ error: "جلسة الدخول غير صالحة." }, 401);

  // Never issue a LiveKit token to an actively banned account.
  const { data: activeBan, error: banError } = await supabase
    .from("account_bans")
    .select("reason, expires_at")
    .eq("user_id", authData.user.id)
    .is("lifted_at", null)
    .or("expires_at.is.null,expires_at.gt." + new Date().toISOString())
    .order("created_at", { ascending: false })
    .limit(1)
    .maybeSingle();
  if (banError) return json({ error: "تعذر التحقق من حالة الحساب قبل دخول البث." }, 503);
  if (activeBan) {
    const until = activeBan.expires_at
      ? new Date(activeBan.expires_at).toLocaleString("ar-IQ")
      : "بشكل دائم";
    return json({
      error: "حسابك محظور من استخدام البث حالياً.",
      reason: activeBan.reason,
      expiresAt: activeBan.expires_at,
      message: `سبب الحظر: ${activeBan.reason}. ينتهي: ${until}`
    }, 403);
  }

  let body: { room?: unknown; role?: unknown; action?: unknown };
  try {
    body = await request.json();
  } catch {
    return json({ error: "طلب غير صالح." }, 400);
  }
  const room = typeof body.room === "string" ? body.room.trim() : "";
  const wantsHost = body.role === "host";
  const action = body.action === "end" ? "end" : "token";
  if (room.length < 3 || room.length > 60 || !/^[\p{L}\p{N} _.-]+$/u.test(room)) {
    return json({ error: "اسم الغرفة لازم يكون 3 إلى 60 حرفاً أو رقماً." }, 400);
  }

  let { data: roomRow, error: roomError } = await supabase
    .from("live_rooms")
    .select("id, owner_id, is_live, room_type, is_admin_room")
    .eq("room_key", room)
    .maybeSingle();
  if (roomError) return json({ error: "تعذر التحقق من الغرفة." }, 500);

  // Room bans must be checked on every token refresh as well as at kick time.
  // The user-scoped client cannot read this moderation table; use service role
  // only for this read, and never allow a room ban to affect the room owner.
  if (roomRow && roomRow.owner_id !== authData.user.id) {
    const { data: roomBan, error: roomBanError } = await adminDb
      .from("live_room_bans")
      .select("user_id")
      .eq("room_id", roomRow.id)
      .eq("user_id", authData.user.id)
      .maybeSingle();
    if (roomBanError) return json({ error: "تعذر التحقق من حظر الغرفة." }, 503);
    if (roomBan) return json({ error: "تم حظرك من هذه الغرفة ولا يمكنك العودة إليها." }, 403);
  }

  // Admin rooms are a manager-only room type. Enforce this again at the token
  // boundary so a modified client can never start or publish an admin room.
  if (roomRow?.is_admin_room) {
    if (roomRow.owner_id !== ADMIN_ROOM_OWNER_ID) {
      return json({ error: "هذه الغرفة غير صالحة: غرفة الإدارة مخصصة لحساب المدير فقط." }, 403);
    }
    if (wantsHost && authData.user.id !== ADMIN_ROOM_OWNER_ID) {
      return json({ error: "فتح بث الإدارة متاح لحساب المدير فقط." }, 403);
    }
  }

  if (action === "end") {
    if (!roomRow) return json({ error: "الغرفة غير موجودة." }, 404);
    if (roomRow.owner_id !== authData.user.id) return json({ error: "فقط صاحب البث يقدر ينهيه." }, 403);

    // The database function validates this host and atomically returns all room keys
    // it closed, including older orphaned sessions.
    const { data: endResult, error: endError } = await supabase.rpc("end_live_room", {
      p_room_key: room
    });
    if (endError || !endResult?.ended) {
      console.error("end_live_room RPC failed:", endError);
      return json({ error: endError?.message || "تعذر تحديث حالة البث على الخادم." }, 500);
    }

    // Delete every corresponding LiveKit room to disconnect this host's stale publishers
    // and every viewer attached to them. A cleanup failure never re-opens the DB room.
    const closedRoomKeys: string[] = Array.isArray(endResult.room_keys)
      ? endResult.room_keys.filter((key: unknown): key is string => typeof key === "string" && key.length > 0)
      : [];
    const roomKeys = [...new Set([room, ...closedRoomKeys])];
    const cleanupFailures: string[] = [];
    const roomService = new RoomServiceClient(livekitUrl.trim(), livekitApiKey, livekitApiSecret);
    for (const roomKey of roomKeys) {
      try {
        const activeRooms = await roomService.listRooms([roomKey]);
        if (activeRooms.length > 0) await roomService.deleteRoom(roomKey);
      } catch (error) {
        console.error("LiveKit room cleanup failed:", roomKey, error);
        cleanupFailures.push(roomKey);
      }
    }
    return json({
      ended: true,
      disconnected: cleanupFailures.length === 0,
      room,
      closedRooms: endResult.closed_count ?? roomKeys.length,
      cleanupFailures,
      ...(cleanupFailures.length > 0 ? { warning: "انتهى البث، لكن قد يتأخر فصل بعض المشاهدين." } : {})
    });
  }

  if (!roomRow && wantsHost) {
    const { data: created, error: createError } = await supabase
      .from("live_rooms")
      .insert({ room_key: room, title: room, room_type: "video", owner_id: authData.user.id, is_live: true })
      .select("id, owner_id, is_live")
      .single();
    if (createError || !created) {
      return json({ error: createError?.code === "23505" ? "اسم الغرفة مستخدم، جرّب اسماً آخر." : "تعذر إنشاء غرفة البث." }, 409);
    }
    roomRow = created;
  } else if (roomRow && wantsHost && roomRow.owner_id === authData.user.id && !roomRow.is_live) {
    const { data: reopened, error: reopenError } = await supabase
      .from("live_rooms")
      .update({ is_live: true, ended_at: null })
      .eq("id", roomRow.id)
      .select("id, owner_id, is_live")
      .single();
    if (reopenError || !reopened) return json({ error: "تعذر إعادة تشغيل الغرفة." }, 500);
    roomRow = reopened;
  }

  if (!roomRow || !roomRow.is_live) return json({ error: "الغرفة غير موجودة أو انتهى البث." }, 404);

  // Require a paid entry before issuing a LiveKit token for private video rooms.
  if (roomRow.room_type === "private_video" && roomRow.owner_id !== authData.user.id) {
    const { data: purchase, error: purchaseError } = await supabase.rpc(
      "purchase_private_live_room_entry",
      { p_room_key: room }
    );
    if (purchaseError || !purchase?.allowed) {
      return json({ error: purchaseError?.message || "لازم تدفع 150 ماسة حتى تدخل الفيديو الخاص." }, 402);
    }
  }

  let role = "viewer";
  if (roomRow.owner_id === authData.user.id) {
    role = "host";
  } else {
    const guestQuery = supabase
      .from("live_video_guest_requests")
      .select("id, seat_number")
      .eq("room_id", roomRow.id)
      .eq("requester_id", authData.user.id)
      .eq("status", "approved");

    // Administration rooms publish only from one of the six guest seats or the
    // designated co-host seat (2). Other moderator rows never grant publisher access.
    const { data: guest, error: guestError } = roomRow.is_admin_room
      ? await guestQuery.in("seat_number", [2, 3, 4, 5, 6, 7, 8]).maybeSingle()
      : await guestQuery.maybeSingle();
    if (guestError) return json({ error: "تعذر التحقق من موافقة صاحب البث." }, 500);
    if (guest) {
      role = "guest";
    } else {
      const { data: speaker, error: speakerError } = await supabase
        .from("live_room_speakers")
        .select("user_id")
        .eq("room_id", roomRow.id)
        .eq("user_id", authData.user.id)
        .maybeSingle();
      if (speakerError) return json({ error: "تعذر التحقق من صلاحية المايك." }, 500);
      if (speaker) role = "speaker";
    }
  }

  const displayName = String(
    authData.user.user_metadata?.display_name ||
    authData.user.user_metadata?.username ||
    authData.user.email ||
    "مستخدم"
  ).slice(0, 80);
  const token = new AccessToken(livekitApiKey, livekitApiSecret, {
    identity: authData.user.id,
    name: displayName,
    ttl: "1h"
  });
  token.addGrant({
    roomJoin: true,
    room,
    canPublish: role === "host" || role === "speaker" || role === "guest",
    canSubscribe: true,
    canPublishData: true
  });

  try {
    return json({ serverUrl: livekitUrl.trim(), participantToken: await token.toJwt(), room, role });
  } catch {
    return json({ error: "تعذر إنشاء تصريح البث." }, 500);
  }
});
