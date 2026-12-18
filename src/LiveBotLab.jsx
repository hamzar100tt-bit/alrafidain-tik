import { useEffect, useMemo, useState } from "react";

const agents = [
  { name: "زائر تجريبي 01", avatar: "🟢" },
  { name: "زائر تجريبي 02", avatar: "🟣" },
  { name: "زائر تجريبي 03", avatar: "🔵" },
  { name: "زائر تجريبي 04", avatar: "🟠" },
  { name: "زائر تجريبي 05", avatar: "🟡" },
  { name: "زائر تجريبي 06", avatar: "🔴" },
  { name: "زائر تجريبي 07", avatar: "🟤" },
  { name: "زائر تجريبي 08", avatar: "⚪" },
  { name: "زائر تجريبي 09", avatar: "🟧" },
  { name: "زائر تجريبي 10", avatar: "🟦" },
  { name: "زائر تجريبي 11", avatar: "🟪" },
  { name: "زائر تجريبي 12", avatar: "🟩" }
];
const messages = ["هلا بالبث 👋", "منورين، اختبار تجريبي", "الصوت واضح؟ 🎙️", "تحية من مختبر الرافدين", "جاري اختبار التفاعل ✨", "بالتوفيق 🌟"];

const card = { background: "#fff", border: "1px solid #e5e9f2", borderRadius: 14, padding: 16 };
const button = { border: 0, borderRadius: 9, padding: "10px 14px", background: "#152d24", color: "#fff", fontWeight: 700, cursor: "pointer" };

export default function LiveBotLab() {
  const [running, setRunning] = useState(false);
  const [roomType, setRoomType] = useState("video");
  const [agentCount, setAgentCount] = useState(4);
  const [pace, setPace] = useState(3);
  const [events, setEvents] = useState([]);
  const [tick, setTick] = useState(0);

  useEffect(() => {
    if (!running) return undefined;
    const timer = window.setInterval(() => setTick(value => value + 1), pace * 1000);
    return () => window.clearInterval(timer);
  }, [running, pace]);

  useEffect(() => {
    if (!running || tick === 0) return;
    const agent = agents[(tick - 1) % agentCount];
    const kind = roomType === "audio" ? (tick % 3 === 0 ? "chat" : "mic") : (tick % 3 === 0 ? "chat" : "heart");
    const content = kind === "chat" ? messages[(tick - 1) % messages.length] : kind === "heart" ? "❤️ تفاعل تجريبي" : "🎙️ اختبار اتصال صوتي";
    setEvents(previous => [{ id: tick, name: agent.name, avatar: agent.avatar, kind, content, time: new Date().toLocaleTimeString("ar-IQ") }, ...previous].slice(0, 30));
  }, [tick, running, roomType, agentCount]);

  const counts = useMemo(() => ({
    chat: events.filter(event => event.kind === "chat").length,
    heart: events.filter(event => event.kind === "heart").length,
    mic: events.filter(event => event.kind === "mic").length
  }), [events]);

  const stop = () => setRunning(false);
  const reset = () => { setRunning(false); setTick(0); setEvents([]); };

  return <section style={{ display: "grid", gap: 14 }}>
    <div style={{ ...card, borderColor: "#d9b96d", background: "#fffaf0" }}>
      <strong>مختبر محاكاة فقط — TEST MODE</strong>
      <p style={{ margin: "6px 0 0", color: "#66552d", lineHeight: 1.7 }}>
        كل الأسماء والأحداث هنا تجريبية وتظهر بعلامة بوت. لا تدخل إلى غرف المستخدمين، ولا تزيد المشاهدات أو الإعجابات أو الهدايا أو الترند أو الأرصدة الحقيقية.
      </p>
    </div>
    <div style={{ ...card, display: "grid", gap: 12 }}>
      <h3 style={{ margin: 0 }}>إعداد جلسة الاختبار</h3>
      <label style={{ display: "grid", gap: 6 }}>نوع الغرفة
        <select value={roomType} onChange={event => { stop(); setRoomType(event.target.value); }} style={{ padding: 11, borderRadius: 9, border: "1px solid #dce1ea" }}>
          <option value="video">بث فيديو</option>
          <option value="audio">غرفة صوتية</option>
        </select>
      </label>
      <label style={{ display: "grid", gap: 6 }}>عدد الشخصيات التجريبية: {agentCount}
        <input type="range" min="1" max="12" value={agentCount} onChange={event => setAgentCount(Number(event.target.value))} />
      </label>
      <label style={{ display: "grid", gap: 6 }}>الفاصل بين الأحداث: {pace} ثوانٍ
        <input type="range" min="1" max="10" value={pace} onChange={event => setPace(Number(event.target.value))} />
      </label>
      <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
        <button type="button" style={{ ...button, background: running ? "#697386" : "#18794e" }} onClick={() => setRunning(value => !value)}>{running ? "إيقاف المحاكاة" : "بدء المحاكاة"}</button>
        <button type="button" style={{ ...button, background: "#697386" }} onClick={reset}>مسح الاختبار</button>
      </div>
    </div>
    <div style={{ display: "grid", gridTemplateColumns: "repeat(auto-fit,minmax(130px,1fr))", gap: 10 }}>
      {[["رسائل تجريبية", counts.chat], ["قلوب تجريبية", counts.heart], ["أحداث مايك", counts.mic]].map(([label, value]) => <div key={label} style={card}><small style={{ color: "#687386" }}>{label}</small><div style={{ fontSize: 25, fontWeight: 800, marginTop: 5 }}>{value}</div></div>)}
    </div>
    <div style={card}>
      <div style={{ display: "flex", justifyContent: "space-between", gap: 8, alignItems: "center", flexWrap: "wrap" }}>
        <h3 style={{ margin: 0 }}>سجل الأحداث التجريبية</h3><small style={{ color: "#687386" }}>{running ? "المحاكاة تعمل" : "متوقفة"}</small>
      </div>
      {events.length === 0 ? <p style={{ color: "#687386" }}>ابدأ المحاكاة حتى تظهر رسائل وقلوب وأحداث اختبارية.</p> : <div style={{ display: "grid", gap: 8, marginTop: 12 }}>
        {events.map(event => <div key={event.id} style={{ display: "flex", alignItems: "center", gap: 9, padding: 10, borderRadius: 10, background: "#f7f8fb" }}>
          <span style={{ fontSize: 20 }}>{event.avatar}</span>
          <div style={{ flex: 1, minWidth: 0 }}><b>{event.name}</b> <span style={{ fontSize: 10, color: "#a15b00", fontWeight: 800 }}>BOT · TEST</span><div>{event.content}</div></div>
          <small style={{ color: "#687386" }}>{event.time}</small>
        </div>)}
      </div>}
    </div>
  </section>;
}
