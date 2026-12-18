import { createClient } from "npm:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};

function respond(body: Record<string, unknown>, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: corsHeaders });
}

const prompts = [
  "شنو الموضوع اللي تحبون نحچي عنه اليوم؟ 💬",
  "نرحب بالداخلين الجدد، شاركوا المضيف بتحياتكم 👋",
  "خلّونا نخلي الحوار لطيف ومحترم للجميع ❤️",
  "من أي محافظة تتابعونا اليوم؟ 🇮🇶",
  "إذا عندكم سؤال للمضيف، اكتبوه بالتعليقات.",
  "استمتعوا بالبث، ولا تنسون تدعمون صاحب المحتوى بكلمة طيبة ✨",
];

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return respond({ error: "Method not allowed" }, 405);

  try {
    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!supabaseUrl || !anonKey || !serviceKey) {
      return respond({ error: "مساعد البث غير مهيأ على الخادم." }, 503);
    }

    const authorization = request.headers.get("Authorization") || "";
    const jwt = authorization.startsWith("Bearer ") ? authorization.slice(7) : "";
    if (!jwt) return respond({ error: "سجّل الدخول أولاً." }, 401);

    const userClient = createClient(supabaseUrl, anonKey, {
      global: { headers: { Authorization: `Bearer ${jwt}` } },
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: authData, error: authError } = await userClient.auth.getUser(jwt);
    if (authError || !authData.user) return respond({ error: "جلسة الدخول غير صالحة." }, 401);

    let body: { roomKey?: unknown; action?: unknown; sessionKey?: unknown };
    try { body = await request.json(); }
    catch { return respond({ error: "الطلب غير صالح." }, 400); }

    const roomKey = typeof body.roomKey === "string" ? body.roomKey.trim() : "";
    const action = typeof body.action === "string" ? body.action : "";
    const sessionKey = typeof body.sessionKey === "string" ? body.sessionKey : "";
    if (roomKey.length < 3 || roomKey.length > 60) return respond({ error: "اسم الغرفة غير صالح." }, 400);
    if (action !== "welcome" && action !== "pulse") return respond({ error: "الإجراء غير مدعوم." }, 400);
    if (!/^[0-9a-f-]{36}$/i.test(sessionKey)) return respond({ error: "معرّف جلسة البث غير صالح." }, 400);

    const { data: room, error: roomError } = await userClient
      .from("live_rooms")
      .select("id,owner_id,is_live,room_type")
      .eq("room_key", roomKey)
      .maybeSingle();
    if (roomError) return respond({ error: "تعذر التحقق من غرفة البث." }, 503);
    if (!room || !room.is_live || room.room_type === "private_video") {
      return respond({ error: "المساعد متاح في غرف البث العامة المباشرة فقط." }, 404);
    }
    if (room.owner_id !== authData.user.id) {
      return respond({ error: "مساعد البث يعمل بإذن صاحب الغرفة فقط." }, 403);
    }

    const admin = createClient(supabaseUrl, serviceKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: currentState, error: currentStateError } = await admin
      .from("live_room_assistant_state")
      .select("session_key")
      .eq("room_id", room.id)
      .maybeSingle();
    if (currentStateError) return respond({ error: "تعذر قراءة حالة مساعد البث." }, 500);

    // Reset welcome/cooldown state only when a genuinely new broadcast session starts.
    if (!currentState || currentState.session_key !== sessionKey) {
      const { error: stateError } = await admin
        .from("live_room_assistant_state")
        .upsert({
          room_id: room.id,
          session_key: sessionKey,
          welcome_sent_at: null,
          last_message_at: null,
        }, { onConflict: "room_id" });
      if (stateError) return respond({ error: "تعذر تجهيز حالة مساعد البث." }, 500);
    }

    const now = new Date().toISOString();
    let claimed = null;

    if (action === "welcome") {
      const { data, error } = await admin
        .from("live_room_assistant_state")
        .update({ welcome_sent_at: now, last_message_at: now })
        .eq("room_id", room.id)
        .eq("session_key", sessionKey)
        .is("welcome_sent_at", null)
        .select("room_id")
        .maybeSingle();
      if (error) return respond({ error: "تعذر إرسال الترحيب الأول." }, 500);
      claimed = data;
      if (!claimed) return respond({ sent: false, reason: "already_welcomed" });
    } else {
      const cutoff = new Date(Date.now() - 80000).toISOString();
      const { data, error } = await admin
        .from("live_room_assistant_state")
        .update({ last_message_at: now })
        .eq("room_id", room.id)
        .eq("session_key", sessionKey)
        .or(`last_message_at.is.null,last_message_at.lt.${cutoff}`)
        .select("room_id")
        .maybeSingle();
      if (error) return respond({ error: "تعذر جدولة رسالة المساعد." }, 500);
      claimed = data;
      if (!claimed) return respond({ sent: false, reason: "rate_limited" });
    }

    const bodyText = action === "welcome"
      ? "أهلاً وسهلاً بكم في بث الرافدين تيك 👋 أنا مساعد آلي معلن، أساعد في الترحيب وتنشيط الحوار."
      : prompts[Math.floor(Date.now() / 80000) % prompts.length];

    const { data: inserted, error: insertError } = await admin
      .from("live_room_assistant_messages")
      .insert({
        room_id: room.id,
        room_key: roomKey,
        sender_label: "مساعد الرافدين",
        sender_kind: "assistant",
        body: bodyText,
      })
      .select("id,room_id,room_key,sender_label,sender_kind,body,created_at")
      .single();
    if (insertError || !inserted) return respond({ error: "تعذر حفظ رسالة مساعد البث." }, 500);
    return respond({ sent: true, message: inserted });
  } catch (error) {
    console.error("live-room-assistant failed:", error);
    return respond({ error: "حدث خطأ غير متوقع بمساعد البث." }, 500);
  }
});
