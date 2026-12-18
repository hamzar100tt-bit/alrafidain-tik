import { createClient } from "npm:@supabase/supabase-js@2";
import { RoomServiceClient } from "npm:livekit-server-sdk@2";

const headers = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, apikey, content-type", "Access-Control-Allow-Methods": "POST, OPTIONS", "Content-Type": "application/json" };
const reply = (data: Record<string, unknown>, status = 200) => new Response(JSON.stringify(data), { status, headers });

Deno.serve(async (req: Request) => {
  const requestId = crypto.randomUUID();
  const respond = (body: Record<string, unknown>, status = 200) => {
    if (status >= 500) console.error(`[live-room-moderation] ${requestId} server error: ${String(body.error ?? "unknown")}`);
    return new Response(JSON.stringify({ ...body, requestId }), { status, headers: headers });
  };
  console.info(`[live-room-moderation] ${requestId} ${req.method}`);
  try {

  if (req.method === "OPTIONS") return new Response("ok", { headers });
  if (req.method !== "POST") return respond({ error: "Method not allowed" }, 405);
  const jwt = (req.headers.get("Authorization") || "").replace(/^Bearer\s+/, "");
  if (!jwt) return respond({ error: "سجّل الدخول أولاً" }, 401);
  const url = Deno.env.get("SUPABASE_URL")!;
  const anon = Deno.env.get("SUPABASE_ANON_KEY")!;
  const service = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
  const livekitUrl = Deno.env.get("LIVEKIT_URL")!;
  const apiKey = Deno.env.get("LIVEKIT_API_KEY")!;
  const apiSecret = Deno.env.get("LIVEKIT_API_SECRET")!;
  if (!url || !anon || !service || !livekitUrl || !apiKey || !apiSecret) return respond({ error: "خدمة إدارة البث غير مهيأة" }, 503);
  const auth = createClient(url, anon, { global: { headers: { Authorization: `Bearer ${jwt}` } }, auth: { persistSession: false } });
  const { data: authData, error: authError } = await auth.auth.getUser(jwt);
  if (authError || !authData.user) return respond({ error: "جلسة الدخول غير صالحة" }, 401);
  let body: { room?: string; targetUserId?: string; action?: string };
  try { body = await req.json(); } catch { return respond({ error: "طلب غير صالح" }, 400); }
  const room = String(body.room || "");
  const target = String(body.targetUserId || "");
  const action = String(body.action || "");
  if (!room || !target || !["promote_admin", "remove_admin", "mute", "unmute", "remove_seat", "kick"].includes(action)) return respond({ error: "بيانات الإجراء غير مكتملة" }, 400);
  const db = createClient(url, service, { auth: { persistSession: false } });
  const { data: roomRow, error: roomError } = await db.from("live_rooms").select("id,owner_id,is_admin_room").eq("room_key", room).eq("is_live", true).maybeSingle();
  if (roomError) return respond({ error: "تعذر التحقق من الغرفة." }, 500);
  if (!roomRow) return respond({ error: "الغرفة غير موجودة أو انتهى البث" }, 404);
  const actor = authData.user.id;
  const isOwner = roomRow.owner_id === actor;
  const adminQuery = db.from("live_room_admins").select("user_id,seat_number")
    .eq("room_id", roomRow.id).eq("user_id", actor);
  const { data: adminRow, error: adminError } = roomRow.is_admin_room
    ? await adminQuery.eq("seat_number", 2).maybeSingle()
    : await adminQuery.maybeSingle();
  if (adminError) return respond({ error: "تعذر التحقق من صلاحيات الإدارة." }, 500);
  const isAdmin = !!adminRow;
  if (action === "promote_admin" || action === "remove_admin") {
    if (!isOwner) return respond({ error: "فقط صاحب البث يعيّن أو يلغي المشرف" }, 403);
    if (target === actor) return respond({ error: "لا يمكن اختيار حسابك" }, 400);
    if (roomRow.is_admin_room && action === "promote_admin") {
      const { error: assignError } = await auth.rpc("assign_live_room_video_cohost", {
        p_room_key: room,
        p_user_id: target
      });
      if (assignError) return respond({ error: assignError.message || "تعذر تعيين مساعد الإدارة" }, 400);
      return respond({ success: true, seatNumber: 2 });
    }
    if (roomRow.is_admin_room && action === "remove_admin") {
      const { error: seatCleanupError } = await db.from("live_video_guest_requests")
        .update({ status: "left", seat_number: null, updated_at: new Date().toISOString() })
        .eq("room_id", roomRow.id).eq("requester_id", target)
        .eq("status", "approved").eq("seat_number", 2);
      if (seatCleanupError) return respond({ error: "تعذر إخلاء مقعد مساعد الإدارة" }, 500);
    }
    const result = action === "promote_admin"
      ? await db.from("live_room_admins").upsert({ room_id: roomRow.id, user_id: target })
      : await db.from("live_room_admins").delete().eq("room_id", roomRow.id).eq("user_id", target);
    if (result.error) return respond({ error: "تعذر تحديث صلاحية المشرف" }, 500);
    if (roomRow.is_admin_room && action === "remove_admin") {
      try {
        const livekit = new RoomServiceClient(livekitUrl, apiKey, apiSecret);
        await livekit.removeParticipant(room, target);
      } catch (error) {
        const message = error instanceof Error ? error.message : String(error);
        console.error(`[live-room-moderation] ${requestId} co-host removal failed: ${message}`);
        return respond({ error: "تمت إزالة صلاحية الإدارة، لكن تعذر فصل البث فوراً." }, 502);
      }
    }
    return respond({ success: true });
  }
  if (!isOwner && !isAdmin) return respond({ error: "ما عندك صلاحية إدارة المشاركين" }, 403);
  if (target === roomRow.owner_id) return respond({ error: "لا يمكن تنفيذ هذا الإجراء على صاحب البث" }, 400);
  const livekit = new RoomServiceClient(livekitUrl, apiKey, apiSecret);

  if (action === "remove_seat") {
    if (!roomRow.is_admin_room) return respond({ error: "إنزال المقعد متاح في غرفة الإدارة فقط" }, 400);
    const { data: seatRow, error: seatError } = await db.from("live_video_guest_requests")
      .select("id").eq("room_id", roomRow.id).eq("requester_id", target)
      .eq("status", "approved").gte("seat_number", 3).lte("seat_number", 8).maybeSingle();
    if (seatError) return respond({ error: "تعذر التحقق من مقعد الضيف" }, 500);
    if (!seatRow) return respond({ error: "هذا المستخدم لا يشغل مقعد ضيف" }, 404);
    const { error: leaveError } = await db.from("live_video_guest_requests")
      .update({ status: "left", seat_number: null, updated_at: new Date().toISOString() })
      .eq("id", seatRow.id);
    if (leaveError) return respond({ error: "تعذر إنزال الضيف من المقعد" }, 500);
    try {
      await livekit.removeParticipant(room, target);
    } catch (error) {
      const message = error instanceof Error ? error.message : String(error);
      console.error(`[live-room-moderation] ${requestId} LiveKit seat removal failed: ${message}`);
      return respond({ error: "تم إخلاء المقعد، لكن تعذر فصل البث فوراً." }, 502);
    }
    return respond({ success: true, seatCleared: true });
  }
  if (action === "mute" || action === "unmute") {
    const result = action === "mute"
      ? await db.from("live_room_mutes").upsert({ room_id: roomRow.id, user_id: target })
      : await db.from("live_room_mutes").delete().eq("room_id", roomRow.id).eq("user_id", target);
    if (result.error) return respond({ error: "تعذر تحديث حالة المايك" }, 500);
    try {
      const participants = await livekit.listParticipants(room);
      const participant = participants.find((p) => p.identity === target);
      if (participant) {
        for (const track of participant.tracks || []) {
          if (track.sid) await livekit.mutePublishedTrack(room, target, track.sid, action === "mute");
        }
      }
    } catch (error) {
      const message = error instanceof Error ? error.message : String(error);
      console.error(`[live-room-moderation] ${requestId} LiveKit mute operation failed: ${message}`);
      // The saved mute state is still enforced when the participant requests a new token.
    }
    return respond({ success: true });
  }
  const { error: banError } = await db.from("live_room_bans").upsert({ room_id: roomRow.id, user_id: target });
  if (banError) return respond({ error: "تعذر طرد المستخدم" }, 500);
  const { error: speakerCleanupError } = await db.from("live_room_speakers").delete()
    .eq("room_id", roomRow.id).eq("user_id", target);
  if (speakerCleanupError) {
    console.error(`[live-room-moderation] ${requestId} speaker cleanup failed: ${speakerCleanupError.message}`);
  }
  if (roomRow.is_admin_room) {
    await db.from("live_video_guest_requests")
      .update({ status: "left", seat_number: null, updated_at: new Date().toISOString() })
      .eq("room_id", roomRow.id).eq("requester_id", target).eq("status", "approved");
    await db.from("live_room_admins").delete()
      .eq("room_id", roomRow.id).eq("user_id", target).eq("seat_number", 2);
  }
  try {
    await livekit.removeParticipant(room, target);
  } catch (error) {
    const message = error instanceof Error ? error.message : String(error);
    console.error(`[live-room-moderation] ${requestId} LiveKit kick failed: ${message}`);
    return respond({ error: "تم تسجيل الحظر، لكن تعذر فصل المستخدم فوراً." }, 502);
  }
  return respond({ success: true });
  } catch (error) {
    const message = error instanceof Error ? error.message : String(error);
    console.error(`[live-room-moderation] ${requestId} unexpected error: ${message}`);
    return respond({ error: "حدث خطأ غير متوقع في خدمة البث.", code: "LIVE_ROOM_MODERATION_INTERNAL" }, 500);
  }
});