import { createClient } from "npm:@supabase/supabase-js@2";
import { AccessToken } from "npm:livekit-server-sdk@2";

const corsHeaders = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type", "Access-Control-Allow-Methods": "POST, OPTIONS", "Content-Type": "application/json" };
function json(body: Record<string, unknown>, status = 200) { return new Response(JSON.stringify(body), { status, headers: corsHeaders }); }

Deno.serve(async (request: Request) => {
  const requestId = crypto.randomUUID();
  const respond = (body: Record<string, unknown>, status = 200) => {
    if (status >= 500) console.error(`[livekit-token] ${requestId} server error: ${String(body.error ?? "unknown")}`);
    return new Response(JSON.stringify({ ...body, requestId }), { status, headers: corsHeaders });
  };
  console.info(`[livekit-token] ${requestId} ${request.method}`);
  try {

  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return respond({ error: "Method not allowed" }, 405);
  const authorization = request.headers.get("Authorization") || "";
  const jwt = authorization.startsWith("Bearer ") ? authorization.slice(7) : "";
  if (!jwt) return respond({ error: "سجّل الدخول أولاً." }, 401);
  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const supabaseAnonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  const livekitUrl = Deno.env.get("LIVEKIT_URL");
  const livekitApiKey = Deno.env.get("LIVEKIT_API_KEY");
  const livekitApiSecret = Deno.env.get("LIVEKIT_API_SECRET");
  if (!supabaseUrl || !supabaseAnonKey || !serviceKey || !livekitUrl || !livekitApiKey || !livekitApiSecret) return respond({ error: "خدمة البث غير مهيأة على الخادم." }, 503);
  const supabase = createClient(supabaseUrl, supabaseAnonKey, { global: { headers: { Authorization: `Bearer ${jwt}` } }, auth: { persistSession: false, autoRefreshToken: false } });
  const { data: authData, error: authError } = await supabase.auth.getUser(jwt);
  if (authError || !authData.user) return respond({ error: "جلسة الدخول غير صالحة." }, 401);
  let body: { room?: unknown; action?: unknown; role?: unknown };
  try { body = await request.json(); } catch { return respond({ error: "طلب غير صالح." }, 400); }
  const room = typeof body.room === "string" ? body.room.trim() : "";
  const action = body.action === "end" ? "end" : "token";
  if (room.length < 3 || room.length > 60 || !/^[\p{L}\p{N} _.-]+$/u.test(room)) return respond({ error: "اسم الغرفة لازم يكون 3 إلى 60 حرفاً أو رقماً." }, 400);
  let { data: roomRow, error: roomError } = await supabase.from("live_rooms").select("id, owner_id, is_live").eq("room_key", room).maybeSingle();
  if (roomError) return respond({ error: "تعذر التحقق من الغرفة." }, 500);
  if (!roomRow && body.role === "host" && action !== "end") {
    const adminDb = createClient(supabaseUrl, serviceKey, { auth: { persistSession: false } });
    const { data: created, error: createError } = await adminDb.from("live_rooms").insert({ room_key: room, title: room, room_type: "audio", owner_id: authData.user.id, is_live: true }).select("id, owner_id, is_live").single();
    if (createError) return respond({ error: createError.code === "23505" ? "اسم الغرفة مستخدم؛ اختار اسم ثاني." : "تعذر إنشاء غرفة البث." }, createError.code === "23505" ? 409 : 500);
    roomRow = created;
  }
  if (!roomRow) return respond({ error: "الغرفة غير موجودة أو انتهى البث." }, 404);
  if (action === "end") {
    if (roomRow.owner_id !== authData.user.id) return respond({ error: "فقط صاحب البث يقدر ينهيه." }, 403);
    const adminDb = createClient(supabaseUrl, serviceKey, { auth: { persistSession: false } });
    const { error: endError } = await adminDb.from("live_rooms").update({ is_live: false, ended_at: new Date().toISOString() }).eq("id", roomRow.id);
    if (endError) return respond({ error: "تعذر إنهاء البث على الخادم." }, 500);
    return respond({ ended: true, room });
  }
  if (!roomRow.is_live) return respond({ error: "الغرفة غير موجودة أو انتهى البث." }, 404);
  const admin = createClient(supabaseUrl, serviceKey, { auth: { persistSession: false } });
  const userId = authData.user.id;
  const { data: ban, error: banError } = await admin.from("live_room_bans").select("user_id").eq("room_id", roomRow.id).eq("user_id", userId).maybeSingle();
  if (banError) return respond({ error: "تعذر التحقق من حالة الحظر." }, 500);
  if (ban) return respond({ error: "تم إخراجك من هذه الغرفة." }, 403);
  let role = "viewer";
  if (roomRow.owner_id === userId) role = "host";
  else {
    const { data: adminRow, error: adminError } = await admin.from("live_room_admins").select("user_id").eq("room_id", roomRow.id).eq("user_id", userId).maybeSingle();
    if (adminError) return respond({ error: "تعذر التحقق من صلاحية المشرف." }, 500);
    if (adminRow) role = "admin";
    else {
      const { data: speaker, error: speakerError } = await supabase.from("live_room_speakers").select("user_id").eq("room_id", roomRow.id).eq("user_id", userId).maybeSingle();
      if (speakerError) return respond({ error: "تعذر التحقق من صلاحية المايك." }, 500);
      if (speaker) role = "speaker";
    }
  }
  const { data: mute, error: muteError } = await admin.from("live_room_mutes").select("user_id").eq("room_id", roomRow.id).eq("user_id", userId).maybeSingle();
  if (muteError) return respond({ error: "تعذر التحقق من حالة كتم المايك." }, 500);
  const displayName = String(authData.user.user_metadata?.display_name || authData.user.user_metadata?.username || authData.user.email || "مستخدم").slice(0, 80);
  const token = new AccessToken(livekitApiKey, livekitApiSecret, { identity: userId, name: displayName, ttl: "1h" });
  token.addGrant({ roomJoin: true, room, canPublish: !mute && (role === "host" || role === "speaker" || role === "admin"), canSubscribe: true, canPublishData: true });
  try { return respond({ serverUrl: livekitUrl.trim(), participantToken: await token.toJwt(), room, role }); }
  catch { return respond({ error: "تعذر إنشاء تصريح البث." }, 500); }
  } catch (error) {
    const message = error instanceof Error ? error.message : String(error);
    console.error(`[livekit-token] ${requestId} unexpected error: ${message}`);
    return respond({ error: "حدث خطأ غير متوقع في خدمة البث.", code: "LIVEKIT_TOKEN_INTERNAL" }, 500);
  }
});