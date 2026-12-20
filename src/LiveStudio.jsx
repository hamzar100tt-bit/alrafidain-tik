import { useEffect, useRef, useState } from "react";
import { Room, RoomEvent, createLocalTracks } from "livekit-client";
import { Radio, Video, VideoOff, Mic, MicOff, PhoneOff, Eye, Sparkles, Camera } from "lucide-react";
import { supabase } from "./lib/supabase.js";
import { LiveGiftStage, LiveGiftsPanel, useLiveGifts } from "./LiveGifts.jsx";

const filters = [
  { id: "natural", label: "طبيعي", css: "none" },
  { id: "beauty", label: "نعومة", css: "brightness(1.08) contrast(.94) saturate(1.08)" },
  { id: "warm", label: "دافئ", css: "sepia(.18) saturate(1.2) brightness(1.04)" },
  { id: "cool", label: "بارد", css: "saturate(.88) hue-rotate(12deg) brightness(1.04)" },
  { id: "mono", label: "أبيض وأسود", css: "grayscale(1) contrast(1.08)" },
  { id: "vivid", label: "ألوان", css: "saturate(1.45) contrast(1.06)" }
];
const liveBackgrounds = [
  { id: "midnight", label: "نيون أزرق", value: "radial-gradient(circle at 50% 20%, #153a73 0%, #090d20 58%, #05060c 100%)" },
  { id: "purple", label: "بنفسجي", value: "radial-gradient(circle at 50% 15%, #592080 0%, #1c1036 55%, #090711 100%)" },
  { id: "gold", label: "ذهبي", value: "radial-gradient(circle at 50% 15%, #76501b 0%, #21170c 55%, #080706 100%)" },
  { id: "rose", label: "وردي", value: "radial-gradient(circle at 50% 15%, #782b50 0%, #26101f 55%, #09070b 100%)" },
  { id: "teal", label: "فيروزي", value: "radial-gradient(circle at 50% 15%, #145b63 0%, #0d252d 55%, #05090d 100%)" },
  { id: "plain", label: "أسود", value: "linear-gradient(145deg, #17171d, #050506)" }
];

export default function LiveStudio({ user, onClose }) {
  const [roomName, setRoomName] = useState("");
  const [mode, setMode] = useState("host");
  const [status, setStatus] = useState("idle");
  const [message, setMessage] = useState("");
  const [cameraOn, setCameraOn] = useState(true);
  const [micOn, setMicOn] = useState(true);
  const [selectedFilter, setSelectedFilter] = useState("natural");
  const [selectedBackground, setSelectedBackground] = useState("midnight");
  const [liveRooms, setLiveRooms] = useState([]);
  const [externalStreams, setExternalStreams] = useState([]);
  const [selectedExternal, setSelectedExternal] = useState(null);
  const [roomsLoading, setRoomsLoading] = useState(false);
  const [previewReady, setPreviewReady] = useState(false);
  const [participantCount, setParticipantCount] = useState(0);
  const [assistantMessages, setAssistantMessages] = useState([]);
  const roomRef = useRef(null);
  const videoRef = useRef(null);
  const previewStreamRef = useRef(null);
  const canvasRef = useRef(null);
  const canvasFrameRef = useRef(0);
  const audioElementsRef = useRef([]);
  const assistantSessionKeyRef = useRef(null);
  const giftState = useLiveGifts(roomName.trim(), user, status === "live");

  const selectedCss = filters.find(item => item.id === selectedFilter)?.css || "none";
  const clearMedia = () => {
    cancelAnimationFrame(canvasFrameRef.current);
    audioElementsRef.current.forEach(element => { element.pause(); element.srcObject = null; element.remove(); });
    audioElementsRef.current = [];
    previewStreamRef.current?.getTracks().forEach(track => track.stop());
    previewStreamRef.current = null;
    setPreviewReady(false);
  };

  const openCameraPreview = async () => {
    setMessage("");
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: false, video: { facingMode: "user", width: { ideal: 720 }, height: { ideal: 1280 } } });
      previewStreamRef.current?.getTracks().forEach(track => track.stop());
      previewStreamRef.current = stream;
      if (videoRef.current) { videoRef.current.srcObject = stream; await videoRef.current.play(); }
      setPreviewReady(true);
    } catch (error) {
      setMessage(error.name === "NotAllowedError" ? "اسمح للتطبيق باستخدام الكاميرا من إعدادات الهاتف." : "تعذر فتح الكاميرا. تأكد أنها غير مستخدمة بتطبيق آخر.");
    }
  };

  useEffect(() => {
    if (mode === "host" && status === "idle" && !previewStreamRef.current) openCameraPreview();
    if (mode !== "host") {
      previewStreamRef.current?.getTracks().forEach(track => track.stop());
      previewStreamRef.current = null;
      setPreviewReady(false);
    }
  }, [mode, status]);

  const connectRoom = async (event) => {
    event.preventDefault();
    const configuredServerUrl = import.meta.env.VITE_LIVEKIT_URL;
    const tokenEndpoint = import.meta.env.VITE_LIVEKIT_TOKEN_ENDPOINT;
    if (!tokenEndpoint) { setMessage("البث يحتاج إعداد خادم آمن لإصدار رموز الدخول (VITE_LIVEKIT_TOKEN_ENDPOINT)."); return; }
    const cleanRoom = roomName.trim();
    if (cleanRoom.length < 3) return setMessage("اسم الغرفة لازم يكون 3 أحرف على الأقل.");
    if (mode === "host" && !previewReady) { await openCameraPreview(); return; }
    if (mode === "host") assistantSessionKeyRef.current = crypto.randomUUID();
    setStatus("connecting"); setMessage("");
    try {
      const { data: sessionData, error: sessionError } = await supabase.auth.getSession();
      if (sessionError || !sessionData.session?.access_token) throw new Error("انتهت جلسة الدخول. سجّل الدخول مرة ثانية.");
      const response = await fetch(tokenEndpoint, {
        method: "POST",
        headers: { "Content-Type": "application/json", "Authorization": "Bearer " + sessionData.session.access_token },
        body: JSON.stringify({ room: cleanRoom, role: mode })
      });
      const payload = await response.json().catch(() => ({}));
      if (!response.ok) throw new Error(payload.error || "تعذر الحصول على تصريح الدخول.");
      const liveToken = payload.participantToken || payload.token;
      const serverUrl = payload.serverUrl || configuredServerUrl;
      if (!serverUrl || !liveToken) throw new Error("خادم البث لم يرجع رابطاً ورمز دخول صالحين.");
      const room = new Room();
      roomRef.current = room;
      room.on(RoomEvent.TrackSubscribed, track => {
        if (track.kind === "video" && videoRef.current && mode === "viewer") track.attach(videoRef.current);
        else if (track.kind === "audio") {
          const element = track.attach(); element.autoplay = true; document.body.appendChild(element); audioElementsRef.current.push(element);
        }
      });
      const refreshParticipantCount = () => setParticipantCount(1 + room.remoteParticipants.size);
      room.on(RoomEvent.ParticipantConnected, refreshParticipantCount);
      room.on(RoomEvent.ParticipantDisconnected, refreshParticipantCount);
      room.on(RoomEvent.Disconnected, () => {
        setParticipantCount(0);
        clearMedia();
        setStatus("idle");
      });
      await room.connect(serverUrl, liveToken);
      refreshParticipantCount();
      if (mode === "host") {
        const audioTracks = await createLocalTracks({ audio: true, video: false });
        for (const track of audioTracks) await room.localParticipant.publishTrack(track);
        const sourceVideo = videoRef.current;
        const canvas = document.createElement("canvas");
        canvas.width = 720; canvas.height = 1280;
        canvasRef.current = canvas;
        const ctx = canvas.getContext("2d");
        const draw = () => {
          if (!sourceVideo || !previewStreamRef.current || !ctx) return;
          ctx.filter = selectedCss;
          ctx.drawImage(sourceVideo, 0, 0, canvas.width, canvas.height);
          canvasFrameRef.current = requestAnimationFrame(draw);
        };
        draw();
        const processedVideoTrack = canvas.captureStream(24).getVideoTracks()[0];
        if (!processedVideoTrack) throw new Error("تعذر تجهيز صورة البث.");
        await room.localParticipant.publishTrack(processedVideoTrack);
      }
      setStatus("live");
    } catch (error) {
      setMessage(error.message || "تعذر الاتصال بالبث.");
      setStatus("idle");
      setParticipantCount(0);
      await roomRef.current?.disconnect(); roomRef.current = null; clearMedia();
    }
  };

  const stopLive = async () => {
    if (mode === "host") {
      try {
        const tokenEndpoint = import.meta.env.VITE_LIVEKIT_TOKEN_ENDPOINT;
        const { data } = await supabase.auth.getSession();
        if (tokenEndpoint && data.session?.access_token) {
          const response = await fetch(tokenEndpoint, { method: "POST", headers: { "Content-Type": "application/json", "Authorization": "Bearer " + data.session.access_token }, body: JSON.stringify({ room: roomName.trim(), action: "end" }) });
          const payload = await response.json().catch(() => ({}));
          if (!response.ok) setMessage(payload.error || "تعذر تأكيد إنهاء الغرفة على الخادم.");
        }
      } catch { setMessage("انقطع الاتصال، لكن تعذر تأكيد إنهاء الغرفة على الخادم."); }
    }
    await roomRef.current?.disconnect(); roomRef.current = null; clearMedia(); setStatus("idle");
    setParticipantCount(0);
    setAssistantMessages([]);
    assistantSessionKeyRef.current = null;
  };

  const loadLiveRooms = async () => {
    setRoomsLoading(true);
    const { data, error } = await supabase.from("live_rooms")
      .select("room_key,title,room_type,owner_id,created_at,profiles:owner_id(display_name,username)")
      .eq("is_live", true).order("created_at", { ascending: false }).limit(50);
    if (error) setMessage("تعذر تحميل الغرف المباشرة: " + error.message);
    else setLiveRooms(data || []);

    const externalResult = await supabase.from("external_live_streams")
      .select("id,provider,provider_stream_id,title,source_url,created_at")
      .eq("status", "approved").order("created_at", { ascending: false }).limit(50);
    if (externalResult.error) {
      setExternalStreams([]);
      setMessage(previous => previous || "روابط البث الخارجي تحتاج تطبيق ترحيل قاعدة البيانات من النسخة التجريبية.");
    } else {
      setExternalStreams(externalResult.data || []);
    }
    setRoomsLoading(false);
  };
  useEffect(() => { if (mode === "viewer" && status !== "live") loadLiveRooms(); }, [mode, status]);
  useEffect(() => () => { roomRef.current?.disconnect(); clearMedia(); }, []);
  useEffect(() => {
    if (status !== "live" || mode !== "viewer" || !videoRef.current || !roomRef.current) return;
    for (const participant of roomRef.current.remoteParticipants.values()) for (const publication of participant.trackPublications.values()) if (publication.track?.kind === "video") publication.track.attach(videoRef.current);
  }, [status, mode]);

  useEffect(() => {
    if (status !== "live" || !roomName.trim()) return undefined;
    let active = true;

    const loadMessages = async () => {
      const { data, error } = await supabase
        .from("live_room_assistant_messages")
        .select("id,room_key,sender_label,sender_kind,body,created_at")
        .eq("room_key", roomName.trim())
        .order("created_at", { ascending: false })
        .limit(15);
      if (active && !error) setAssistantMessages((data || []).reverse());
    };
    loadMessages();

    const channel = supabase
      .channel("live-room-assistant-" + roomName.trim())
      .on("postgres_changes", {
        event: "INSERT",
        schema: "public",
        table: "live_room_assistant_messages",
        filter: "room_key=eq." + roomName.trim()
      }, payload => {
        if (!active || !payload.new) return;
        setAssistantMessages(previous => {
          if (previous.some(item => item.id === payload.new.id)) return previous;
          return [...previous, payload.new].slice(-15);
        });
      })
      .subscribe();

    return () => {
      active = false;
      supabase.removeChannel(channel);
    };
  }, [status, roomName]);

  useEffect(() => {
    if (status !== "live" || mode !== "host") return undefined;
    let active = true;
    const sendAssistant = async action => {
      if (!active) return;
      const { error } = await supabase.functions.invoke("live-room-assistant", {
        body: { roomKey: roomName.trim(), action, sessionKey: assistantSessionKeyRef.current }
      });
      if (error) console.warn("Live room assistant:", error.message);
    };
    sendAssistant("welcome");
    const timer = window.setInterval(() => sendAssistant("pulse"), 80000);
    return () => {
      active = false;
      window.clearInterval(timer);
    };
  }, [status, mode, roomName]);

  const toggleCamera = async () => {
    const next = !cameraOn;
    if (previewStreamRef.current) previewStreamRef.current.getVideoTracks().forEach(track => { track.enabled = next; });
    setCameraOn(next);
  };
  const toggleMic = async () => {
    const next = !micOn;
    await roomRef.current?.localParticipant.setMicrophoneEnabled(next);
    setMicOn(next);
  };

  const mixedLiveItems = [
    ...liveRooms.map(item => ({ ...item, source_kind: "alrafidain" })),
    ...externalStreams.map(item => ({ ...item, source_kind: "external" }))
  ].sort((a, b) => new Date(b.created_at || 0).getTime() - new Date(a.created_at || 0).getTime());
  const externalParent = window.location.hostname;
  const externalPlayerUrl = selectedExternal?.provider === "youtube"
    ? "https://www.youtube-nocookie.com/embed/" + encodeURIComponent(selectedExternal.provider_stream_id) + "?autoplay=1&mute=1&playsinline=1"
    : selectedExternal?.provider === "twitch"
      ? "https://player.twitch.tv/?channel=" + encodeURIComponent(selectedExternal.provider_stream_id) + "&parent=" + encodeURIComponent(externalParent) + "&autoplay=true&muted=true"
      : "";
  const externalChatUrl = selectedExternal?.provider === "youtube"
    ? "https://www.youtube.com/live_chat?v=" + encodeURIComponent(selectedExternal.provider_stream_id) + "&embed_domain=" + encodeURIComponent(externalParent)
    : selectedExternal?.provider === "twitch"
      ? "https://www.twitch.tv/embed/" + encodeURIComponent(selectedExternal.provider_stream_id) + "/chat?parent=" + encodeURIComponent(externalParent) + "&darkpopout"
      : "";

  return <div className="modal-backdrop live-backdrop" onClick={onClose}>
    <section className="modal live-modal" onClick={e => e.stopPropagation()}>
      <button className="modal-close" onClick={onClose}>×</button>
      <h2><Radio size={21}/> البث المباشر</h2>
      {status === "live" ? <>
        <div className="live-preview" style={{ background: liveBackgrounds.find(item => item.id === selectedBackground)?.value || liveBackgrounds[0].value, minHeight: 260, borderRadius: 18, overflow: "hidden", position: "relative" }}>
          <video ref={videoRef} autoPlay playsInline muted={mode === "host"} style={{ filter: mode === "host" ? "none" : selectedCss }}/>
          <span className="live-indicator" style={{ display: "flex", alignItems: "center", gap: 12 }}>
            <span>● مباشر</span>
            <span>👥 {participantCount} متصل فعلياً</span>
          </span>
          <LiveGiftStage gift={giftState.announcement}/>
        </div>
        <LiveGiftsPanel user={user} giftState={giftState} roomRef={roomRef}/>
        <section aria-label="مساعد البث الآلي" style={{ marginTop: 12, padding: 12, borderRadius: 14, background: "#111827", color: "#f9fafb", textAlign: "right" }}>
          <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 8, flexWrap: "wrap" }}>
            <strong style={{ fontSize: 14 }}>مساعد الرافدين <span style={{ color: "#fbbf24", fontSize: 10 }}>BOT · مساعد آلي</span></strong>
            <small style={{ color: "#9ca3af" }}>رسائل ترحيب وتنشيط حوار</small>
          </div>
          <div style={{ display: "grid", gap: 8, marginTop: 10, maxHeight: 150, overflowY: "auto" }}>
            {assistantMessages.length === 0
              ? <small style={{ color: "#9ca3af" }}>رسالة الترحيب تظهر عند تشغيل المساعد في البث العام.</small>
              : assistantMessages.slice(-8).map(item => (
                <div key={item.id} style={{ padding: "8px 10px", borderRadius: 10, background: "#1f2937" }}>
                  <div style={{ fontSize: 11, color: "#fbbf24", marginBottom: 3 }}>{item.sender_label} · BOT</div>
                  <div style={{ fontSize: 13, lineHeight: 1.6 }}>{item.body}</div>
                </div>
              ))}
          </div>
          <small style={{ display: "block", marginTop: 8, color: "#9ca3af" }}>
            هذا مساعد آلي واحد، وليس مشاهداً أو حساباً بشرياً، ولا يدخل في عداد المتصلين.
          </small>
        </section>
        <p className="live-room-name">{mode === "host" ? "أنت تبث الآن في:" : "تشاهد البث في:"} {roomName}</p>
        <div className="live-controls">
          {mode === "host" && <><button type="button" onClick={toggleCamera}>{cameraOn ? <Video/> : <VideoOff/>} الكاميرا</button><button type="button" onClick={toggleMic}>{micOn ? <Mic/> : <MicOff/>} المايك</button></>}
          <button type="button" className="live-stop" onClick={stopLive}><PhoneOff/> {mode === "host" ? "إنهاء البث" : "مغادرة البث"}</button>
        </div>
      </> : <form onSubmit={connectRoom}>
        <p className="live-description">جهّز الكاميرا والفلتر قبل بدء البث، أو ادخل لمشاهدة غرفة مباشرة.</p>
        <div className="live-mode-choice">
          <button type="button" className={mode === "host" ? "selected" : ""} onClick={() => {setMode("host");setMessage("");}}><Video size={17}/> بث فيديو</button>
          <button type="button" className={mode === "viewer" ? "selected" : ""} onClick={() => {setMode("viewer");setMessage("");}}><Eye size={17}/> مشاهدة بث</button>
        </div>
        {mode === "host" && <>
          <div className="live-preview live-camera-setup" style={{ minHeight: 300, background: "#08080b", borderRadius: 16, overflow: "hidden", position: "relative" }}>
            <video ref={videoRef} autoPlay muted playsInline style={{ width: "100%", height: 300, objectFit: "cover", transform: "scaleX(-1)", filter: selectedCss }}/>
            {!previewReady && <div className="live-camera-placeholder"><Camera size={34}/><span>جاري فتح الكاميرا...</span></div>}
            <span className="live-indicator"><Sparkles size={13}/> تجهيز البث</span>
          </div>
          <div className="live-filter-picker" style={{ display: "grid", gridTemplateColumns: "repeat(3,minmax(0,1fr))", gap: 8, margin: "12px 0" }}>
            {filters.map(item => <button key={item.id} type="button" onClick={() => setSelectedFilter(item.id)} aria-pressed={selectedFilter === item.id} style={{ padding: 10, borderRadius: 10, border: selectedFilter === item.id ? "2px solid #ff3157" : "1px solid #ddd", background: selectedFilter === item.id ? "#ffe9ee" : "#f4f4f6", color: "#222", fontWeight: 800 }}>{item.label}{selectedFilter === item.id ? " ✓" : ""}</button>)}
          </div>
          <button type="button" className="live-camera-retry" onClick={openCameraPreview}>فتح الكاميرا / إعادة المحاولة</button>
        </>}
        {!(mode === "viewer" && selectedExternal) && <input value={roomName} onChange={e => { setSelectedExternal(null); setRoomName(e.target.value); }} placeholder="اسم غرفة البث" required maxLength="60"/>}
        {mode === "viewer" && <div className="live-room-list" style={{ margin: "12px 0", display: "grid", gap: 8 }}>
          <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between" }}><strong>كل البثوث المباشرة</strong><button type="button" onClick={loadLiveRooms}>تحديث</button></div>
          {roomsLoading ? <small>جاري تحميل البثوث...</small> : mixedLiveItems.length ? mixedLiveItems.map(item => item.source_kind === "external"
            ? <button key={"external-" + item.id} type="button" onClick={() => { setSelectedExternal(item); setRoomName(""); }} style={{ textAlign: "right", padding: 11, borderRadius: 10, border: selectedExternal?.id === item.id ? "2px solid #ff3157" : "1px solid #555", background: "#25252d", color: "#fff" }}>
                <span style={{ display: "block", fontSize: 10, color: "#ffbd69", marginBottom: 3 }}>{item.provider === "youtube" ? "▶ YouTube Live" : "🟣 Twitch"} · بث خارجي</span>
                <b>{item.title}</b>
              </button>
            : <button key={"local-" + item.room_key} type="button" onClick={() => { setSelectedExternal(null); setRoomName(item.room_key); }} style={{ textAlign: "right", padding: 11, borderRadius: 10, border: roomName === item.room_key && !selectedExternal ? "2px solid #ff3157" : "1px solid #555", background: "#25252d", color: "#fff" }}>
                <span style={{ display: "block", fontSize: 10, color: "#8bd5aa", marginBottom: 3 }}>🔴 الرافدين تيك · {item.room_type === "audio" ? "بث صوتي" : "بث فيديو"}</span>
                <b>{item.title || item.room_key}</b> · {item.profiles?.display_name || item.profiles?.username || "مذيع"}
              </button>) : <small>ماكو بثوث مباشرة حالياً.</small>}
          {selectedExternal && <section style={{ marginTop: 10, display: "grid", gap: 10 }}>
            <button type="button" onClick={() => setSelectedExternal(null)} style={{ justifySelf: "start", border: "1px solid #555", background: "#222", color: "#fff", borderRadius: 8, padding: "7px 12px" }}>رجوع إلى قائمة البثوث</button>
            <strong>{selectedExternal.title} · {selectedExternal.provider === "youtube" ? "YouTube Live" : "Twitch"}</strong>
            <div style={{ width: "100%", aspectRatio: "16 / 9", background: "#000", borderRadius: 12, overflow: "hidden" }}>
              <iframe title={selectedExternal.title} src={externalPlayerUrl} allow="autoplay; fullscreen; picture-in-picture" allowFullScreen loading="lazy" referrerPolicy="strict-origin-when-cross-origin" style={{ width: "100%", height: "100%", border: 0 }}/>
            </div>
            <strong style={{ fontSize: 13 }}>دردشة المنصة الأصلية</strong>
            <div style={{ width: "100%", height: 260, background: "#111", borderRadius: 12, overflow: "hidden" }}>
              <iframe title={"دردشة " + selectedExternal.title} src={externalChatUrl} loading="lazy" referrerPolicy="strict-origin-when-cross-origin" style={{ width: "100%", height: "100%", border: 0 }}/>
            </div>
            <a href={selectedExternal.source_url} target="_blank" rel="noreferrer" style={{ color: "#ff9ab0", fontSize: 12 }}>فتح البث على المنصة الأصلية ↗</a>
          </section>}
        </div>}
        {message && <p className="auth-error" role="alert">{message}</p>}
        {!(mode === "viewer" && selectedExternal) && <button className="login-btn modal-submit" disabled={status === "connecting" || (mode === "host" && !previewReady)}>{status === "connecting" ? "جاري الاتصال..." : mode === "host" ? "بدء بث الفيديو" : "دخول ومشاهدة البث"}</button>}
        <small className="live-setup-note">البث يحتاج رابط LiveKit وخادماً آمناً لإصدار رموز الدخول. لا تضع المفتاح السري داخل التطبيق.</small>
      </form>}
    </section>
  </div>;
}
