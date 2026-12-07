import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Gift, Trophy, Sparkles, X } from "lucide-react";
import { supabase } from "./lib/supabase.js";

export const LIVE_GIFTS = [
  { code: "rose", name: "وردة", emoji: "🌹", points: 1, category: "cute" },
  { code: "heart", name: "قلب", emoji: "❤️", points: 5, category: "cute" },
  { code: "coffee", name: "قهوة", emoji: "☕", points: 9, category: "cute" },
  { code: "balloon", name: "بالون", emoji: "🎈", points: 15, category: "cute" },
  { code: "star", name: "نجمة", emoji: "⭐", points: 25, category: "cute" },
  { code: "teddy", name: "دب لطيف", emoji: "🧸", points: 35, category: "cute" },
  { code: "bouquet", name: "باقة ورد", emoji: "💐", points: 55, category: "cute" },
  { code: "giraffe", name: "زرافة", emoji: "🦒", points: 88, category: "animals" },
  { code: "horse", name: "حصان", emoji: "🐎", points: 120, category: "animals" },
  { code: "tiger", name: "نمر", emoji: "🐅", points: 288, category: "animals" },
  { code: "lion", name: "أسد", emoji: "🦁", points: 188, category: "animals" },
  { code: "eagle", name: "نسر", emoji: "🦅", points: 588, category: "royal" },
  { code: "crown", name: "تاج ملكي", emoji: "👑", points: 388, category: "royal" },
  { code: "golden_lion", name: "الأسد الذهبي", emoji: "🦁", points: 1888, category: "royal" },
  { code: "dragon", name: "تنين أسطوري", emoji: "🐉", points: 888, category: "legendary" },
  { code: "castle", name: "قلعة الملوك", emoji: "🏰", points: 1288, category: "legendary" },
  { code: "galaxy", name: "المجرة", emoji: "🌌", points: 3888, category: "legendary" },
  { code: "rocket", name: "الصاروخ", emoji: "🚀", points: 5888, category: "legendary" }
];

const CATEGORIES = [
  { id: "all", label: "الكل" },
  { id: "cute", label: "لطيفة" },
  { id: "animals", label: "حيوانات" },
  { id: "royal", label: "ملكية" },
  { id: "legendary", label: "أسطورية" }
];

function mergeEvents(first = [], second = []) {
  const byId = new Map();
  [...first, ...second].forEach(event => {
    if (event?.id) byId.set(event.id, event);
  });
  return [...byId.values()]
    .sort((a, b) => new Date(b.created_at || 0).getTime() - new Date(a.created_at || 0).getTime())
    .slice(0, 100);
}

export function useLiveGifts(roomKey, user, enabled) {
  const [roomId, setRoomId] = useState(null);
  const [events, setEvents] = useState([]);
  const [announcement, setAnnouncement] = useState(null);
  const [sendingCode, setSendingCode] = useState("");
  const [sendError, setSendError] = useState("");
  const seenRef = useRef(new Set());
  const timerRef = useRef(null);

  const receiveGift = useCallback((event) => {
    if (!event?.id || seenRef.current.has(event.id)) return;
    seenRef.current.add(event.id);
    setEvents(previous => mergeEvents([event], previous));
    setAnnouncement(event);
    if (timerRef.current) clearTimeout(timerRef.current);
    timerRef.current = setTimeout(() => {
      setAnnouncement(current => current?.id === event.id ? null : current);
    }, 4400);
  }, []);

  useEffect(() => {
    let cancelled = false;
    let channel = null;

    if (!enabled || !roomKey) {
      setRoomId(null);
      setEvents([]);
      setAnnouncement(null);
      seenRef.current.clear();
      return undefined;
    }

    const connectGiftFeed = async () => {
      const { data: room, error: roomError } = await supabase
        .from("live_rooms")
        .select("id")
        .eq("room_key", roomKey)
        .eq("is_live", true)
        .maybeSingle();

      if (cancelled) return;
      if (roomError || !room?.id) {
        setRoomId(null);
        return;
      }

      setRoomId(room.id);
      channel = supabase
        .channel("live-gifts-" + room.id)
        .on("postgres_changes", {
          event: "INSERT",
          schema: "public",
          table: "live_gift_events",
          filter: "room_id=eq." + room.id
        }, payload => receiveGift(payload.new))
        .subscribe();

      const { data: history, error: historyError } = await supabase
        .from("live_gift_events")
        .select("id,room_id,sender_id,recipient_id,sender_name,sender_avatar_url,gift_code,gift_name,gift_emoji,points,created_at")
        .eq("room_id", room.id)
        .order("created_at", { ascending: false })
        .limit(100);

      if (!cancelled && !historyError && Array.isArray(history)) {
        history.forEach(event => seenRef.current.add(event.id));
        setEvents(previous => mergeEvents(history, previous));
      }
    };

    connectGiftFeed().catch(error => {
      if (!cancelled) setSendError(error?.message || "تعذر تحميل سجل الهدايا.");
    });

    return () => {
      cancelled = true;
      if (channel) supabase.removeChannel(channel);
      if (timerRef.current) clearTimeout(timerRef.current);
      timerRef.current = null;
    };
  }, [enabled, roomKey, receiveGift]);

  const sendGift = useCallback(async (gift) => {
    if (!user?.id) {
      setSendError("سجّل الدخول حتى ترسل هدية.");
      return false;
    }
    if (!roomId || !enabled) {
      setSendError("غرفة البث غير جاهزة لاستقبال الهدايا.");
      return false;
    }

    setSendingCode(gift.code);
    setSendError("");
    try {
      const { data, error } = await supabase.rpc("send_live_gift", {
        p_room_key: roomKey,
        p_gift_code: gift.code
      });
      if (error) throw error;
      const event = Array.isArray(data) ? data[0] : data;
      if (!event?.id) throw new Error("لم يصل تأكيد إرسال الهدية من الخادم.");
      receiveGift(event);
      return true;
    } catch (error) {
      setSendError(error?.message || "تعذر إرسال الهدية. حاول مرة ثانية.");
      return false;
    } finally {
      setSendingCode("");
    }
  }, [user?.id, roomId, enabled, roomKey, receiveGift]);

  const supporters = useMemo(() => {
    const totals = new Map();
    events.forEach(event => {
      const id = event.sender_id;
      if (!id) return;
      const current = totals.get(id) || {
        id,
        name: event.sender_name || "مستخدم",
        avatar: event.sender_avatar_url || "",
        points: 0,
        gifts: 0
      };
      current.points += Number(event.points || 0);
      current.gifts += 1;
      if (!current.avatar && event.sender_avatar_url) current.avatar = event.sender_avatar_url;
      totals.set(id, current);
    });
    return [...totals.values()].sort((a, b) => b.points - a.points).slice(0, 3);
  }, [events]);

  return { roomId, events, announcement, sendingCode, sendError, sendGift, supporters };
}

export function LiveGiftStage({ gift }) {
  if (!gift) return null;
  return (
    <div className="live-gift-stage" aria-live="polite" aria-atomic="true">
      <div className="live-gift-announcement" key={gift.id}>
        <div className="live-gift-halo"><span>{gift.gift_emoji || "🎁"}</span></div>
        <div className="live-gift-announcement-copy">
          <b>{gift.sender_name || "مستخدم الرافدين"}</b>
          <span>أرسل {gift.gift_name || "هدية"}</span>
          <small>+{Number(gift.points || 0).toLocaleString("en-US")} نقطة دعم</small>
        </div>
      </div>
    </div>
  );
}

export function LiveGiftsPanel({ user, giftState }) {
  const [isOpen, setIsOpen] = useState(false);
  const [category, setCategory] = useState("all");
  const gifts = useMemo(
    () => LIVE_GIFTS.filter(gift => category === "all" || gift.category === category),
    [category]
  );

  return (
    <section className="live-gifts-panel" dir="rtl">
      <div className="live-gifts-heading">
        <div>
          <strong><Gift size={18} /> هدايا الرافدين</strong>
          <small>أرسل هدية وخلي دعمك يظهر على شاشة البث</small>
        </div>
        <button type="button" className="live-gift-toggle" onClick={() => setIsOpen(value => !value)}>
          {isOpen ? <X size={16} /> : <Sparkles size={16} />}
          {isOpen ? "إغلاق" : "اختيار هدية"}
        </button>
      </div>

      {isOpen && (
        <div className="live-gift-picker">
          <div className="live-gift-categories">
            {CATEGORIES.map(item => (
              <button
                type="button"
                key={item.id}
                className={category === item.id ? "active" : ""}
                onClick={() => setCategory(item.id)}
              >
                {item.label}
              </button>
            ))}
          </div>
          <div className="live-gift-grid">
            {gifts.map(gift => (
              <article className="live-gift-card" key={gift.code}>
                <span className="live-gift-card-emoji">{gift.emoji}</span>
                <b>{gift.name}</b>
                <small>{gift.points.toLocaleString("en-US")} نقطة</small>
                <button
                  type="button"
                  disabled={!user?.id || !!giftState.sendingCode}
                  onClick={() => giftState.sendGift(gift)}
                >
                  {giftState.sendingCode === gift.code ? "جاري الإرسال..." : "إرسال"}
                </button>
              </article>
            ))}
          </div>
          {!user?.id && <p className="live-gift-error">سجّل الدخول حتى تقدر ترسل هدية.</p>}
          {giftState.sendError && <p className="live-gift-error" role="alert">{giftState.sendError}</p>}
          <p className="live-gift-note">النقاط توضح قيمة الدعم داخل البث، ولا تمثل رصيداً نقدياً أو عملية شراء حالياً.</p>
        </div>
      )}

      <div className="live-gift-support">
        <div className="live-gift-support-title"><Trophy size={17} /> أكثر الداعمين في هذا البث</div>
        {giftState.supporters.length ? (
          <div className="live-gift-supporters">
            {giftState.supporters.map((supporter, index) => (
              <div className="live-gift-supporter" key={supporter.id}>
                <span className={"live-gift-rank rank-" + (index + 1)}>{index + 1}</span>
                {supporter.avatar
                  ? <img src={supporter.avatar} alt="" />
                  : <span className="live-gift-avatar-fallback">⭐</span>}
                <div className="live-gift-supporter-info">
                  <b>{supporter.name}</b>
                  <small>{supporter.gifts} هدية</small>
                </div>
                <strong>{supporter.points.toLocaleString("en-US")}</strong>
              </div>
            ))}
          </div>
        ) : (
          <p className="live-gift-empty">بعد ما وصل دعم. كن أول داعم 🌟</p>
        )}
      </div>

      {giftState.events.length > 0 && (
        <div className="live-gift-recent">
          <b>آخر الهدايا</b>
          {giftState.events.slice(0, 3).map(event => (
            <div key={event.id}>
              <span>{event.gift_emoji || "🎁"}</span>
              <small><strong>{event.sender_name || "مستخدم"}</strong> أرسل {event.gift_name || "هدية"}</small>
              <b>+{Number(event.points || 0).toLocaleString("en-US")}</b>
            </div>
          ))}
        </div>
      )}
    </section>
  );
}
