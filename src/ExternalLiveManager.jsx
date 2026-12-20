import { useEffect, useState } from "react";
import { ExternalLink, PauseCircle, PlayCircle, Radio, Trash2 } from "lucide-react";
import { supabase } from "./lib/supabase.js";

function parseExternalLiveUrl(raw) {
  let url;
  try { url = new URL(raw.trim()); } catch { throw new Error("أدخل رابط بث صحيح."); }
  if (url.protocol !== "https:") throw new Error("لازم الرابط يبدأ بـ HTTPS.");

  const host = url.hostname.toLowerCase().replace(/^www\./, "");
  if (host === "youtu.be" || host === "youtube.com" || host.endsWith(".youtube.com")) {
    const parts = url.pathname.split("/").filter(Boolean);
    const id = host === "youtu.be" ? parts[0] : url.searchParams.get("v") || (
      ["live", "embed", "shorts"].includes(parts[0]) ? parts[1] : ""
    );
    if (!id || !/^[A-Za-z0-9_-]{11}$/.test(id)) {
      throw new Error("رابط YouTube لازم يكون رابط فيديو بث مباشر محدد، مو رابط قناة فقط.");
    }
    return { provider: "youtube", provider_stream_id: id, source_url: "https://www.youtube.com/watch?v=" + id };
  }

  if (host === "twitch.tv") {
    const channel = url.pathname.split("/").filter(Boolean)[0] || "";
    if (!/^[a-zA-Z0-9_]{4,25}$/.test(channel) || ["videos", "directory", "downloads", "settings"].includes(channel.toLowerCase())) {
      throw new Error("أدخل رابط قناة Twitch مباشرة، وليس مقطعاً أو صفحة فيديو.");
    }
    return { provider: "twitch", provider_stream_id: channel.toLowerCase(), source_url: "https://www.twitch.tv/" + channel.toLowerCase() };
  }

  throw new Error("المصادر المدعومة حالياً: YouTube Live وTwitch فقط.");
}

const card = { background: "#fff", border: "1px solid #e5e9f2", borderRadius: 16, padding: 18, marginBottom: 14 };
const action = { border: 0, borderRadius: 9, padding: "9px 12px", cursor: "pointer", fontWeight: 700 };

export default function ExternalLiveManager({ user }) {
  const [title, setTitle] = useState("");
  const [url, setUrl] = useState("");
  const [consent, setConsent] = useState(false);
  const [streams, setStreams] = useState([]);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");

  const load = async () => {
    setBusy(true);
    const { data, error } = await supabase.from("external_live_streams")
      .select("id,provider,provider_stream_id,title,source_url,status,created_at")
      .order("created_at", { ascending: false }).limit(100);
    setBusy(false);
    if (error) setNotice("طبّق ترحيل قاعدة البيانات أولاً: " + error.message);
    else { setStreams(data || []); setNotice(""); }
  };

  useEffect(() => { load(); }, []);

  const add = async (event) => {
    event.preventDefault();
    setNotice("");
    let parsed;
    try { parsed = parseExternalLiveUrl(url); } catch (error) { setNotice(error.message); return; }
    if (!consent) { setNotice("أكد أن لديك إذناً بعرض هذا البث أو أن صاحبه سمح بالتضمين."); return; }
    if (title.trim().length < 2) { setNotice("اكتب عنواناً واضحاً للبث."); return; }

    setBusy(true);
    const { error } = await supabase.from("external_live_streams").insert({
      ...parsed, title: title.trim(), status: "approved", created_by: user.id
    });
    setBusy(false);
    if (error) setNotice(error.code === "23505" ? "هذا البث مضاف مسبقاً." : error.message);
    else { setTitle(""); setUrl(""); setConsent(false); setNotice("تمت إضافة البث إلى قائمة البثوث المختلطة."); await load(); }
  };

  const toggle = async (stream) => {
    setBusy(true);
    const { error } = await supabase.from("external_live_streams")
      .update({ status: stream.status === "approved" ? "paused" : "approved", updated_at: new Date().toISOString() })
      .eq("id", stream.id);
    setBusy(false);
    if (error) setNotice(error.message); else await load();
  };

  const remove = async (stream) => {
    if (!window.confirm("تريد حذف رابط هذا البث من الرافدين تيك؟")) return;
    setBusy(true);
    const { error } = await supabase.from("external_live_streams").delete().eq("id", stream.id);
    setBusy(false);
    if (error) setNotice(error.message); else { setNotice("تم حذف الرابط من القائمة."); await load(); }
  };

  return <section style={{ direction: "rtl", color: "#182033" }}>
    <div style={card}>
      <h2 style={{ marginTop: 0 }}>إضافة بث خارجي للقائمة المختلطة</h2>
      <p style={{ color: "#687386", lineHeight: 1.8, fontSize: 13 }}>
        أضف رابط بث عام من YouTube Live أو قناة Twitch. سيظهر مع بثوث الرافدين تيك في نفس قائمة المشاهدة.
        الدردشة والهدايا الخارجية تبقى خاضعة لقواعد المنصة الأصلية.
      </p>
      <form onSubmit={add} style={{ display: "grid", gap: 10 }}>
        <input value={title} onChange={e => setTitle(e.target.value)} required minLength={2} maxLength={100}
          placeholder="عنوان البث، مثال: مباراة مباشرة" style={{ padding: 12, border: "1px solid #dce1ea", borderRadius: 10 }}/>
        <input value={url} onChange={e => setUrl(e.target.value)} required type="url"
          placeholder="رابط YouTube Live أو Twitch" style={{ padding: 12, border: "1px solid #dce1ea", borderRadius: 10, direction: "ltr" }}/>
        <label style={{ display: "flex", gap: 9, alignItems: "flex-start", fontSize: 12, lineHeight: 1.7 }}>
          <input type="checkbox" checked={consent} onChange={e => setConsent(e.target.checked)} style={{ marginTop: 4 }}/>
          لدي إذن بعرض هذا البث، وصاحبه يسمح بالتضمين وإعادة العرض داخل التطبيق.
        </label>
        <button disabled={busy} style={{ ...action, background: "#152d24", color: "#fff" }}>{busy ? "جارٍ الحفظ..." : "إضافة البث"}</button>
      </form>
    </div>
    {notice && <p role="status" style={{ ...card, borderColor: "#d5b76b" }}>{notice}</p>}
    <div style={card}>
      <header style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 10 }}>
        <h3 style={{ margin: 0 }}>إدارة البثوث الخارجية ({streams.length})</h3>
        <button onClick={load} disabled={busy} style={{ ...action, background: "#e7ebf2", color: "#263247" }}>تحديث</button>
      </header>
      <div style={{ display: "grid", gap: 9, marginTop: 14 }}>
        {streams.map(stream => <article key={stream.id} style={{ border: "1px solid #e5e9f2", borderRadius: 12, padding: 12, display: "flex", alignItems: "center", justifyContent: "space-between", gap: 12, flexWrap: "wrap" }}>
          <div style={{ minWidth: 0, flex: "1 1 180px" }}>
            <b>{stream.title}</b>
            <div style={{ color: "#687386", fontSize: 12, marginTop: 4 }}>{stream.provider === "youtube" ? "YouTube Live" : "Twitch"} · {stream.status === "approved" ? "ظاهر للمستخدمين" : "متوقف مؤقتاً"}</div>
            <a href={stream.source_url} target="_blank" rel="noreferrer" style={{ fontSize: 11, color: "#3569b8", overflowWrap: "anywhere" }}>فتح المصدر <ExternalLink size={12}/></a>
          </div>
          <div style={{ display: "flex", gap: 7 }}>
            <button onClick={() => toggle(stream)} disabled={busy} title={stream.status === "approved" ? "إيقاف الظهور" : "إظهار البث"} style={{ ...action, background: "#edf1f6", color: "#263247" }}>
              {stream.status === "approved" ? <PauseCircle size={17}/> : <PlayCircle size={17}/>}
            </button>
            <button onClick={() => remove(stream)} disabled={busy} title="حذف" style={{ ...action, background: "#fde8e8", color: "#a11" }}><Trash2 size={17}/></button>
          </div>
        </article>)}
        {!streams.length && <p style={{ color: "#687386" }}>لا توجد روابط مضافة حالياً.</p>}
      </div>
    </div>
    <p style={{ color: "#687386", fontSize: 12, lineHeight: 1.7 }}>لا نقوم بسحب الفيديو أو إعادة بثه على خوادمنا؛ المشغل الرسمي للمنصة يعرض المحتوى مباشرة، ويظل صاحب البث والمنصة مسؤولين عن الدردشة وحقوق المحتوى.</p>
  </section>;
}
