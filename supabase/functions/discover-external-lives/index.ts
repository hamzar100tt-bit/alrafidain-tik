// Automatic public live discovery for Alrafidain Tik.
// Provider credentials are server-side Supabase secrets; never ship them in the APK.
const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "GET, OPTIONS",
  "Content-Type": "application/json; charset=utf-8",
  "Cache-Control": "public, max-age=60, s-maxage=60",
};
const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: cors });

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "GET") return json({ error: "Method not allowed" }, 405);

  const youtubeKey = Deno.env.get("YOUTUBE_API_KEY") ?? "";
  const twitchClient = Deno.env.get("TWITCH_CLIENT_ID") ?? "";
  const twitchSecret = Deno.env.get("TWITCH_CLIENT_SECRET") ?? "";
  const items: Array<Record<string, unknown>> = [];
  const providers: Record<string, string> = {};

  if (youtubeKey) {
    try {
      const url = new URL("https://www.googleapis.com/youtube/v3/search");
      url.search = new URLSearchParams({
        part: "snippet",
        type: "video",
        eventType: "live",
        q: "بث مباشر",
        maxResults: "25",
        order: "viewCount",
        key: youtubeKey,
      }).toString();
      const response = await fetch(url);
      if (!response.ok) throw new Error(`YouTube API ${response.status}`);
      const data = await response.json();
      for (const row of data.items ?? []) {
        const id = row.id?.videoId;
        if (!id) continue;
        items.push({
          provider: "youtube",
          title: row.snippet?.title ?? "YouTube Live",
          channel: row.snippet?.channelTitle ?? "YouTube",
          url: `https://www.youtube.com/watch?v=${id}`,
          embed_url: `https://www.youtube-nocookie.com/embed/${id}?autoplay=1`,
          thumbnail: row.snippet?.thumbnails?.high?.url ?? row.snippet?.thumbnails?.medium?.url ?? "",
          viewers: 0,
          started_at: row.snippet?.publishedAt ?? null,
        });
      }
      providers.youtube = "ok";
    } catch (error) {
      providers.youtube = "error";
      console.error("YouTube discovery failed", error);
    }
  } else providers.youtube = "missing_api_key";

  if (twitchClient && twitchSecret) {
    try {
      const tokenResponse = await fetch("https://id.twitch.tv/oauth2/token", {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: new URLSearchParams({
          client_id: twitchClient,
          client_secret: twitchSecret,
          grant_type: "client_credentials",
        }),
      });
      if (!tokenResponse.ok) throw new Error(`Twitch token ${tokenResponse.status}`);
      const tokenData = await tokenResponse.json();
      const streamsResponse = await fetch("https://api.twitch.tv/helix/streams?first=100&language=ar", {
        headers: {
          "Client-Id": twitchClient,
          "Authorization": `Bearer ${tokenData.access_token}`,
        },
      });
      if (!streamsResponse.ok) throw new Error(`Twitch streams ${streamsResponse.status}`);
      const streamsData = await streamsResponse.json();
      for (const row of streamsData.data ?? []) {
        const channel = row.user_login;
        if (!channel) continue;
        items.push({
          provider: "twitch",
          title: row.title ?? "Twitch Live",
          channel: row.user_name ?? channel,
          url: `https://www.twitch.tv/${channel}`,
          embed_url: `https://player.twitch.tv/?channel=${encodeURIComponent(channel)}&parent=alrafidain-tik.hamzar100tt.workers.dev&muted=true`,
          thumbnail: String(row.thumbnail_url ?? "").replace("{width}", "640").replace("{height}", "360"),
          viewers: Number(row.viewer_count ?? 0),
          started_at: row.started_at ?? null,
        });
      }
      providers.twitch = "ok";
    } catch (error) {
      providers.twitch = "error";
      console.error("Twitch discovery failed", error);
    }
  } else providers.twitch = "missing_credentials";

  items.sort((a, b) => Number(b.viewers ?? 0) - Number(a.viewers ?? 0));
  return json({
    items: items.slice(0, 100),
    providers,
    fetched_at: new Date().toISOString(),
  });
});
