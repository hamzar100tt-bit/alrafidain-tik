import { createClient } from "npm:@supabase/supabase-js@2";
import { RoomServiceClient } from "npm:livekit-server-sdk@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json"
};

const json = (body: Record<string, unknown>, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: corsHeaders });

const EMPTY_ROOM_GRACE_MS = 2 * 60 * 1000;

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return json({ error: "Method not allowed" }, 405);

  const authorization = request.headers.get("Authorization") || "";
  const jwt = authorization.startsWith("Bearer ") ? authorization.slice(7) : "";
  if (!jwt) return json({ error: "سجّل الدخول أولاً." }, 401);

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  const livekitUrl = Deno.env.get("LIVEKIT_URL");
  const livekitApiKey = Deno.env.get("LIVEKIT_API_KEY");
  const livekitApiSecret = Deno.env.get("LIVEKIT_API_SECRET");

  if (!supabaseUrl || !anonKey || !serviceKey || !livekitUrl || !livekitApiKey || !livekitApiSecret) {
    return json({ error: "خدمة تنظيف البث غير مهيأة على الخادم." }, 503);
  }

  const authClient = createClient(supabaseUrl, anonKey, {
    global: { headers: { Authorization: `Bearer ${jwt}` } },
    auth: { persistSession: false, autoRefreshToken: false }
  });
  const { data: authData, error: authError } = await authClient.auth.getUser(jwt);
  if (authError || !authData.user) return json({ error: "جلسة الدخول غير صالحة." }, 401);

  const admin = createClient(supabaseUrl, serviceKey, {
    auth: { persistSession: false, autoRefreshToken: false }
  });
  const livekit = new RoomServiceClient(livekitUrl.trim(), livekitApiKey, livekitApiSecret);

  try {
    const cutoff = new Date(Date.now() - EMPTY_ROOM_GRACE_MS).toISOString();
    const { data: rows, error: rowsError } = await admin
      .from("live_rooms")
      .select("id, room_key, created_at, room_type")
      .eq("is_live", true)
      .lt("created_at", cutoff)
      .limit(100);

    if (rowsError) {
      console.error("Could not load live rooms for cleanup:", rowsError);
      return json({ error: "تعذر قراءة غرف البث." }, 500);
    }

    const liveRooms = await livekit.listRooms();
    const liveRoomNames = new Set(liveRooms.map((room) => room.name));
    const closed: string[] = [];
    const skipped: string[] = [];

    for (const row of rows || []) {
      try {
        let participantCount = 0;
        const existsInLiveKit = liveRoomNames.has(row.room_key);

        if (existsInLiveKit) {
          const participants = await livekit.listParticipants(row.room_key);
          participantCount = participants.length;
        }

        // Keep any room with a connected participant. Only mark empty or missing
        // LiveKit rooms as ended after the startup/reconnect grace period.
        if (participantCount > 0) {
          skipped.push(row.room_key);
          continue;
        }

        const { data: updated, error: updateError } = await admin
          .from("live_rooms")
          .update({ is_live: false, ended_at: new Date().toISOString() })
          .eq("id", row.id)
          .eq("is_live", true)
          .select("id")
          .maybeSingle();

        if (updateError) {
          console.error("Could not close stale room:", row.room_key, updateError);
          skipped.push(row.room_key);
          continue;
        }

        if (updated) {
          if (existsInLiveKit) {
            try {
              await livekit.deleteRoom(row.room_key);
            } catch (deleteError) {
              console.error("Could not delete empty LiveKit room:", row.room_key, deleteError);
            }
          }
          closed.push(row.room_key);
        }
      } catch (roomError) {
        // A LiveKit inspection failure must never be treated as an empty room.
        console.error("Could not inspect room; leaving it live:", row.room_key, roomError);
        skipped.push(row.room_key);
      }
    }

    return json({
      success: true,
      checked: (rows || []).length,
      closedCount: closed.length,
      closedRooms: closed,
      keptRooms: skipped
    });
  } catch (error) {
    console.error("Live room cleanup failed:", error);
    return json({ error: "تعذر فحص غرف LiveKit حالياً." }, 503);
  }
});
