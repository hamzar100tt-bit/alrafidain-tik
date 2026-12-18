import { createClient } from "npm:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};

function reply(body: Record<string, unknown>, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: corsHeaders });
}

const videoMessages = [
  "هلا بالبث 👋",
  "منورين، اختبار تجريبي",
  "الصورة واضحة؟ — رسالة اختبار",
  "تحية من مختبر الرافدين ✨",
  "جاري اختبار التفاعل",
  "بالتوفيق 🌟",
];
const audioMessages = [
  "اختبار رسالة الغرفة الصوتية 🎙️",
  "الميك ظاهر بحالة تجريبية",
  "تحية من مختبر الصوت",
];

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return reply({ error: "Method not allowed" }, 405);

  try {
    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!supabaseUrl || !anonKey || !serviceKey) {
      return reply({ error: "خدمة مختبر الاختبار غير مهيأة على الخادم." }, 503);
    }

    const authorization = request.headers.get("Authorization") || "";
    const jwt = authorization.startsWith("Bearer ") ? authorization.slice(7) : "";
    if (!jwt) return reply({ error: "سجّل الدخول أولاً." }, 401);

    const userClient = createClient(supabaseUrl, anonKey, {
      global: { headers: { Authorization: `Bearer ${jwt}` } },
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: authData, error: authError } = await userClient.auth.getUser(jwt);
    if (authError || !authData.user) return reply({ error: "جلسة الدخول غير صالحة." }, 401);

    const adminClient = createClient(supabaseUrl, serviceKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: adminRole, error: roleError } = await adminClient
      .from("admin_roles")
      .select("role")
      .eq("user_id", authData.user.id)
      .maybeSingle();
    if (roleError) return reply({ error: "تعذر التحقق من صلاحيات المدير." }, 503);
    if (adminRole?.role !== "super_admin") return reply({ error: "هذه الخدمة للمدير العام فقط." }, 403);

    let body: { action?: unknown; sessionId?: unknown; roomKind?: unknown; botCount?: unknown; intervalSeconds?: unknown };
    try { body = await request.json(); }
    catch { return reply({ error: "الطلب غير صالح." }, 400); }

    const action = typeof body.action === "string" ? body.action : "";
    const ownerId = authData.user.id;

    if (action === "start") {
      const roomKind = body.roomKind === "audio" ? "audio" : body.roomKind === "video" ? "video" : "";
      const botCount = Number(body.botCount);
      const intervalSeconds = Number(body.intervalSeconds);
      if (!roomKind) return reply({ error: "نوع الغرفة غير صالح." }, 400);
      if (!Number.isInteger(botCount) || botCount < 1 || botCount > 12) return reply({ error: "عدد الشخصيات يجب أن يكون بين 1 و12." }, 400);
      if (!Number.isInteger(intervalSeconds) || intervalSeconds < 1 || intervalSeconds > 10) return reply({ error: "الفاصل يجب أن يكون بين 1 و10 ثوانٍ." }, 400);

      await adminClient.from("live_bot_test_sessions")
        .update({ status: "stopped", stopped_at: new Date().toISOString() })
        .eq("created_by", ownerId).eq("status", "running");

      const suffix = crypto.randomUUID().replaceAll("-", "").slice(0, 12).toUpperCase();
      const { data: session, error } = await adminClient
        .from("live_bot_test_sessions")
        .insert({
          created_by: ownerId,
          room_kind: roomKind,
          test_room_key: `QA_${suffix}`,
          bot_count: botCount,
          interval_seconds: intervalSeconds,
          status: "running",
        })
        .select("id,room_kind,test_room_key,bot_count,interval_seconds,status,created_at")
        .single();
      if (error || !session) return reply({ error: "تعذر بدء جلسة الاختبار." }, 500);
      return reply({ session });
    }

    if (action === "snapshot") {
      const { data: sessions, error: sessionError } = await adminClient
        .from("live_bot_test_sessions")
        .select("id,room_kind,test_room_key,bot_count,interval_seconds,status,created_at,last_event_at,stopped_at")
        .eq("created_by", ownerId)
        .order("created_at", { ascending: false })
        .limit(1);
      if (sessionError) return reply({ error: "تعذر تحميل جلسة الاختبار." }, 500);
      const session = sessions?.[0] ?? null;
      if (!session) return reply({ session: null, events: [] });
      const { data: events, error: eventsError } = await adminClient
        .from("live_bot_test_events")
        .select("id,agent_index,agent_name,event_type,payload,created_at")
        .eq("session_id", session.id)
        .order("created_at", { ascending: false })
        .limit(40);
      if (eventsError) return reply({ error: "تعذر تحميل سجل الأحداث." }, 500);
      return reply({ session, events: events ?? [] });
    }

    const sessionId = typeof body.sessionId === "string" ? body.sessionId : "";
    if (!sessionId) return reply({ error: "معرّف جلسة الاختبار مطلوب." }, 400);

    if (action === "stop") {
      const { data: session, error } = await adminClient
        .from("live_bot_test_sessions")
        .update({ status: "stopped", stopped_at: new Date().toISOString() })
        .eq("id", sessionId).eq("created_by", ownerId).eq("status", "running")
        .select("id,status,stopped_at").maybeSingle();
      if (error) return reply({ error: "تعذر إيقاف جلسة الاختبار." }, 500);
      return reply({ stopped: Boolean(session), session: session ?? null });
    }

    if (action === "pulse") {
      const { data: current, error: currentError } = await adminClient
        .from("live_bot_test_sessions")
        .select("id,room_kind,bot_count,interval_seconds,status,last_event_at")
        .eq("id", sessionId).eq("created_by", ownerId).maybeSingle();
      if (currentError) return reply({ error: "تعذر قراءة جلسة الاختبار." }, 500);
      if (!current || current.status !== "running") return reply({ skipped: true, stopped: true });

      const now = new Date();
      const cutoff = new Date(now.getTime() - current.interval_seconds * 1000).toISOString();
      const { data: claimed, error: claimError } = await adminClient
        .from("live_bot_test_sessions")
        .update({ last_event_at: now.toISOString() })
        .eq("id", sessionId).eq("created_by", ownerId).eq("status", "running")
        .or(`last_event_at.is.null,last_event_at.lt.${cutoff}`)
        .select("id,room_kind,bot_count")
        .maybeSingle();
      if (claimError) return reply({ error: "تعذر جدولة حدث الاختبار." }, 500);
      if (!claimed) return reply({ skipped: true, throttled: true });

      const { count, error: countError } = await adminClient
        .from("live_bot_test_events")
        .select("id", { count: "exact", head: true })
        .eq("session_id", sessionId);
      if (countError) return reply({ error: "تعذر حساب أحداث الاختبار." }, 500);

      const eventNumber = (count ?? 0) + 1;
      const agentIndex = ((eventNumber - 1) % claimed.bot_count) + 1;
      let eventType: "chat" | "heart" | "mic_activity";
      let payload: string;
      if (claimed.room_kind === "audio") {
        if (eventNumber % 3 === 0) {
          eventType = "chat";
          payload = audioMessages[(eventNumber - 1) % audioMessages.length];
        } else {
          eventType = "mic_activity";
          payload = "نشاط مايك تجريبي — بدون صوت أو مشارك LiveKit فعلي";
        }
      } else if (eventNumber % 3 === 0) {
        eventType = "chat";
        payload = videoMessages[(eventNumber - 1) % videoMessages.length];
      } else {
        eventType = "heart";
        payload = "❤️ تفاعل تجريبي — لا يدخل في عداد الإعجابات";
      }

      const agentName = `BOT TEST ${String(agentIndex).padStart(2, "0")}`;
      const { data: event, error: insertError } = await adminClient
        .from("live_bot_test_events")
        .insert({
          session_id: sessionId,
          agent_index: agentIndex,
          agent_name: agentName,
          event_type: eventType,
          payload,
        })
        .select("id,agent_index,agent_name,event_type,payload,created_at")
        .single();
      if (insertError || !event) return reply({ error: "تعذر حفظ حدث الاختبار." }, 500);
      return reply({ event });
    }

    return reply({ error: "الإجراء غير مدعوم." }, 400);
  } catch (error) {
    console.error("live-bot-test-control failed:", error);
    return reply({ error: "حدث خطأ غير متوقع في مختبر الاختبار." }, 500);
  }
});
