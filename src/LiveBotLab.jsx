import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { supabase } from "./lib/supabase.js";

const panelCard = {
  background: "#fff",
  border: "1px solid #e5e9f2",
  borderRadius: 14,
  padding: 16
};
const primaryButton = {
  border: 0,
  borderRadius: 9,
  padding: "10px 14px",
  background: "#152d24",
  color: "#fff",
  fontWeight: 700,
  cursor: "pointer"
};
const secondaryButton = { ...primaryButton, background: "#697386" };

async function invokeLab(action, values = {}) {
  const { data, error } = await supabase.functions.invoke("live-bot-test-control", {
    body: { action, ...values }
  });
  if (error) throw new Error(error.message || "تعذر الاتصال بخدمة المختبر.");
  if (data?.error) throw new Error(data.error);
  return data || {};
}

export default function LiveBotLab() {
  const [roomKind, setRoomKind] = useState("video");
  const [botCount, setBotCount] = useState(4);
  const [intervalSeconds, setIntervalSeconds] = useState(3);
  const [session, setSession] = useState(null);
  const [events, setEvents] = useState([]);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");
  const pulseBusy = useRef(false);

  const running = session?.status === "running";

  const loadSnapshot = useCallback(async () => {
    try {
      const data = await invokeLab("snapshot");
      setSession(data.session || null);
      setEvents(data.events || []);
    } catch (error) {
      setNotice(error.message || "تعذر تحميل سجل المختبر.");
    }
  }, []);

  useEffect(() => { loadSnapshot(); }, [loadSnapshot]);

  const pulse = useCallback(async () => {
    if (!session?.id || pulseBusy.current) return;
    pulseBusy.current = true;
    try {
      const data = await invokeLab("pulse", { sessionId: session.id });
      if (data.event) setEvents(previous => [data.event, ...previous].slice(0, 40));
      if (data.stopped) setSession(previous => previous ? { ...previous, status: "stopped" } : previous);
    } catch (error) {
      setNotice(error.message || "تعذر تسجيل حدث الاختبار.");
    } finally {
      pulseBusy.current = false;
    }
  }, [session?.id]);

  useEffect(() => {
    if (!running) return undefined;
    const timer = window.setInterval(pulse, Math.max(1000, Number(session.interval_seconds) * 1000));
    return () => window.clearInterval(timer);
  }, [running, pulse, session?.interval_seconds]);

  const start = async () => {
    setBusy(true);
    setNotice("");
    try {
      const data = await invokeLab("start", { roomKind, botCount, intervalSeconds });
      setSession(data.session);
      setEvents([]);
      setNotice("بدأت جلسة الاختبار المعزولة. كل النشاط موسوم BOT TEST.");
    } catch (error) {
      setNotice(error.message || "تعذر بدء جلسة الاختبار.");
    } finally {
      setBusy(false);
    }
  };

  const stop = async () => {
    if (!session?.id) return;
    setBusy(true);
    setNotice("");
    try {
      await invokeLab("stop", { sessionId: session.id });
      setSession(previous => previous ? { ...previous, status: "stopped" } : previous);
      setNotice("تم إيقاف جلسة الاختبار.");
    } catch (error) {
      setNotice(error.message || "تعذر إيقاف الجلسة.");
    } finally {
      setBusy(false);
    }
  };

  const stats = useMemo(() => ({
    chat: events.filter(event => event.event_type === "chat").length,
    heart: events.filter(event => event.event_type === "heart").length,
    mic: events.filter(event => event.event_type === "mic_activity").length,
  }), [events]);

  return (
    <section style={{ display: "grid", gap: 14 }}>
      <div style={{ ...panelCard, borderColor: "#d9b96d", background: "#fffaf0" }}>
        <strong>مختبر محاكاة معزول — QA / TEST ONLY</strong>
        <p style={{ margin: "6px 0 0", color: "#66552d", lineHeight: 1.8 }}>
          الشخصيات والرسائل هنا اصطناعية وموسومة BOT TEST. لا تدخل غرف LiveKit الحقيقية،
          ولا تكتب في دردشة المستخدمين، ولا تزيد المشاهدات أو القلوب أو الهدايا أو الترند أو الأرصدة.
          نشاط المايك مجرد حدث اختبار في السجل وليس صوتاً حقيقياً.
        </p>
      </div>

      <div style={{ ...panelCard, display: "grid", gap: 12 }}>
        <h3 style={{ margin: 0 }}>إعداد جلسة الاختبار</h3>
        <label style={{ display: "grid", gap: 6 }}>
          نوع الاختبار
          <select
            value={roomKind}
            disabled={running || busy}
            onChange={event => setRoomKind(event.target.value)}
            style={{ padding: 11, borderRadius: 9, border: "1px solid #dce1ea" }}
          >
            <option value="video">اختبار تفاعل بث الفيديو</option>
            <option value="audio">اختبار تفاعل الغرفة الصوتية</option>
          </select>
        </label>
        <label style={{ display: "grid", gap: 6 }}>
          عدد الشخصيات التجريبية: {botCount}
          <input type="range" min="1" max="12" value={botCount}
            disabled={running || busy}
            onChange={event => setBotCount(Number(event.target.value))} />
        </label>
        <label style={{ display: "grid", gap: 6 }}>
          الفاصل بين الأحداث: {intervalSeconds} ثوانٍ
          <input type="range" min="1" max="10" value={intervalSeconds}
            disabled={running || busy}
            onChange={event => setIntervalSeconds(Number(event.target.value))} />
        </label>
        <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
          {!running
            ? <button type="button" style={{ ...primaryButton, background: "#18794e" }}
                disabled={busy} onClick={start}>{busy ? "جارٍ البدء..." : "بدء جلسة الاختبار"}</button>
            : <button type="button" style={{ ...primaryButton, background: "#b42318" }}
                disabled={busy} onClick={stop}>{busy ? "جارٍ الإيقاف..." : "إيقاف الجلسة"}</button>}
          <button type="button" style={secondaryButton} disabled={busy}
            onClick={loadSnapshot}>تحديث السجل</button>
        </div>
        {notice && <p role="status" style={{ margin: 0, color: "#344054" }}>{notice}</p>}
      </div>

      {session && <div style={{ ...panelCard, display: "grid", gap: 5 }}>
        <div style={{ display: "flex", justifyContent: "space-between", gap: 8, flexWrap: "wrap" }}>
          <strong>جلسة المختبر: {session.test_room_key}</strong>
          <span style={{ color: running ? "#18794e" : "#697386", fontWeight: 700 }}>
            {running ? "تعمل" : "متوقفة"}
          </span>
        </div>
        <small style={{ color: "#687386" }}>
          {session.room_kind === "audio" ? "غرفة صوتية تجريبية" : "بث فيديو تجريبي"}
          {" · "}{session.bot_count} شخصيات · كل {session.interval_seconds} ثوانٍ
        </small>
      </div>}

      <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(130px,1fr))", gap: 10 }}>
        {[["رسائل اختبار", stats.chat], ["قلوب اختبار", stats.heart], ["أحداث مايك", stats.mic]].map(([label, value]) => (
          <div key={label} style={panelCard}>
            <small style={{ color: "#687386" }}>{label}</small>
            <div style={{ fontSize: 25, fontWeight: 800, marginTop: 5 }}>{value}</div>
          </div>
        ))}
      </div>

      <div style={panelCard}>
        <div style={{ display: "flex", justifyContent: "space-between", gap: 8, alignItems: "center", flexWrap: "wrap" }}>
          <h3 style={{ margin: 0 }}>سجل الأحداث التجريبية</h3>
          <small style={{ color: "#687386" }}>{events.length} حدث محفوظ</small>
        </div>
        {events.length === 0
          ? <p style={{ color: "#687386" }}>ابدأ جلسة حتى تظهر الأحداث المحفوظة في قاعدة بيانات الاختبار.</p>
          : <div style={{ display: "grid", gap: 8, marginTop: 12 }}>
              {events.map(event => (
                <div key={event.id} style={{ display: "flex", alignItems: "center", gap: 9, padding: 10, borderRadius: 10, background: "#f7f8fb" }}>
                  <span style={{ fontSize: 20 }}>
                    {event.event_type === "heart" ? "❤️" : event.event_type === "mic_activity" ? "🎙️" : "💬"}
                  </span>
                  <div style={{ flex: 1, minWidth: 0 }}>
                    <b>{event.agent_name}</b>
                    <span style={{ fontSize: 10, color: "#a15b00", fontWeight: 800 }}> · BOT TEST</span>
                    <div>{event.payload}</div>
                  </div>
                  <small style={{ color: "#687386", whiteSpace: "nowrap" }}>
                    {new Date(event.created_at).toLocaleTimeString("ar-IQ")}
                  </small>
                </div>
              ))}
            </div>}
      </div>
    </section>
  );
}
