import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Gift, Trophy, Sparkles, X, Coins } from "lucide-react";
import { supabase } from "./lib/supabase.js";

const CATEGORIES = [
  { id: "all", label: "الكل" },
  { id: "popular", label: "اقتصادية" },
  { id: "animals", label: "الحيوانات" },
  { id: "royal", label: "ملكية" },
  { id: "legendary", label: "أسطورية" }
];

function categoryFor(gift) {
  const key = String(gift.gift_key || "");
  const cost = Number(gift.coin_cost || 0);
  if (["giraffe", "horse", "lion", "tiger", "eagle"].includes(key)) return "animals";
  if (["dragon", "galaxy", "phoenix", "golden_lion", "rocket", "castle"].includes(key) || cost >= 5000) return "legendary";
  if (["crown", "sports_car", "golden_lion"].includes(key) || cost >= 1000) return "royal";
  return "popular";
}

function mergeEvents(previous, incoming) {
  const map = new Map();
  [...previous, ...incoming].forEach(event => {
    if (event?.id) map.set(event.id, event);
  });
  return [...map.values()]
    .sort((a, b) => new Date(b.created_at).getTime() - new Date(a.created_at).getTime())
    .slice(0, 100);
}

export function useLiveGifts(roomKey, user, enabled) {
  const [roomId, setRoomId] = useState(null);
  const [recipientId, setRecipientId] = useState(null);
  const [catalog, setCatalog] = useState([]);
  const [events, setEvents] = useState([]);
  const [announcement, setAnnouncement] = useState(null);
  const [balance, setBalance] = useState(null);
  const [sendingCode, setSendingCode] = useState("");
  const [sendError, setSendError] = useState("");
  const seenRef = useRef(new Set());
  const timerRef = useRef(null);

  const decorateRows = useCallback(async (rows, currentCatalog) => {
    if (!rows?.length) return [];
    const senderIds = [...new Set(rows.map(row => row.sender_id).filter(Boolean))];
    const keys = [...new Set(rows.map(row => row.gift_key).filter(Boolean))];
    const [profileResult, giftResult] = await Promise.all([
      senderIds.length
        ? supabase.from("profiles").select("id,display_name,username,avatar_url").in("id", senderIds)
        : Promise.resolve({ data: [], error: null }),
      keys.length
        ? supabase.from("live_gift_catalog").select("gift_key,display_name,emoji,coin_cost").in("gift_key", keys)
        : Promise.resolve({ data: [], error: null })
    ]);
    if (profileResult.error) throw profileResult.error;
    if (giftResult.error) throw giftResult.error;

    const profiles = new Map((profileResult.data || []).map(profile => [profile.id, profile]));
    const gifts = new Map((currentCatalog || giftResult.data || []).map(gift => [gift.gift_key, gift]));

    return rows.map(row => {
      const profile = profiles.get(row.sender_id);
      const gift = gifts.get(row.gift_key);
      const quantity = Number(row.quantity || 1);
      return {
        id: row.id,
        room_id: row.room_id,
        sender_id: row.sender_id,
        sender_name: profile?.display_name || profile?.username || "مستخدم الرافدين",
        sender_avatar_url: profile?.avatar_url || "",
        gift_key: row.gift_key,
        gift_name: gift?.display_name || row.gift_key || "هدية",
        gift_emoji: gift?.emoji || "🎁",
        points: Number(gift?.coin_cost || 0) * quantity,
        quantity,
        created_at: row.created_at
      };
    });
  }, []);

  const receiveRows = useCallback(async (rows, currentCatalog) => {
    const freshRows = (rows || []).filter(row => row?.id && !seenRef.current.has(row.id));
    if (!freshRows.length) return;
    freshRows.forEach(row => seenRef.current.add(row.id));
    try {
      const decorated = await decorateRows(freshRows, currentCatalog);
      if (!decorated.length) return;
      setEvents(previous => mergeEvents(previous, decorated));
      const latest = decorated[0];
      setAnnouncement(latest);
      if (timerRef.current) clearTimeout(timerRef.current);
      timerRef.current = setTimeout(() => {
        setAnnouncement(current => current?.id === latest.id ? null : current);
      }, 4600);
    } catch (error) {
      setSendError(error?.message || "تعذر عرض الهدية.");
    }
  }, [decorateRows]);

  const loadBalance = useCallback(async () => {
    if (!user?.id) {
      setBalance(null);
      return;
    }
    const { data, error } = await supabase
      .from("profiles")
      .select("coin_balance,earned_diamond_balance")
      .eq("id", user.id)
      .maybeSingle();
    if (!error && data) {
      setBalance(Number(data.coin_balance || 0) + Number(data.earned_diamond_balance || 0));
    }
  }, [user?.id]);

  useEffect(() => {
    let cancelled = false;
    let channel = null;
    seenRef.current.clear();
    setEvents([]);
    setAnnouncement(null);
    setRoomId(null);
    setRecipientId(null);
    setCatalog([]);
    setSendError("");

    if (!enabled || !roomKey) return undefined;

    const start = async () => {
      const [roomResult, giftResult] = await Promise.all([
        supabase.from("live_rooms")
          .select("id,owner_id")
          .eq("room_key", roomKey)
          .eq("is_live", true)
          .maybeSingle(),
        supabase.from("live_gift_catalog")
          .select("gift_key,display_name,emoji,coin_cost")
          .eq("enabled", true)
          .order("coin_cost", { ascending: true })
      ]);
      if (cancelled) return;
      if (roomResult.error) throw roomResult.error;
      if (giftResult.error) throw giftResult.error;
      if (!roomResult.data?.id) {
        throw new Error("غرفة البث غير موجودة في قاعدة البيانات.");
      }
      const room = roomResult.data;
      const availableGifts = giftResult.data || [];
      setRoomId(room.id);
      setRecipientId(room.owner_id);
      setCatalog(availableGifts);

      channel = supabase
        .channel("live-gift-transactions-" + room.id)
        .on("postgres_changes", {
          event: "INSERT",
          schema: "public",
          table: "live_gift_transactions",
          filter: "room_id=eq." + room.id
        }, payload => {
          receiveRows([payload.new], availableGifts);
        })
        .subscribe();

      const { data: history, error: historyError } = await supabase
        .from("live_gift_transactions")
        .select("id,room_id,sender_id,receiver_id,gift_key,quantity,created_at")
        .eq("room_id", room.id)
        .order("created_at", { ascending: false })
        .limit(100);
      if (cancelled) return;
      if (historyError) throw historyError;
      if (history?.length) {
        history.forEach(row => seenRef.current.add(row.id));
        const decorated = await decorateRows(history, availableGifts);
        if (!cancelled) setEvents(previous => mergeEvents(previous, decorated));
      }
    };

    start().catch(error => {
      if (!cancelled) setSendError(error?.message || "تعذر تحميل هدايا البث.");
    });
    loadBalance();

    return () => {
      cancelled = true;
      if (channel) supabase.removeChannel(channel);
      if (timerRef.current) clearTimeout(timerRef.current);
      timerRef.current = null;
    };
  }, [enabled, roomKey, receiveRows, decorateRows, loadBalance]);

  const sendGift = useCallback(async (gift) => {
    if (!user?.id) {
      setSendError("سجّل الدخول حتى ترسل هدية.");
      return false;
    }
    if (!roomId || !recipientId) {
      setSendError("غرفة البث غير جاهزة لاستقبال الهدايا.");
      return false;
    }
    if (user.id === recipientId) {
      setSendError("ما تگدر ترسل هدية لحسابك وأنت صاحب البث.");
      return false;
    }

    setSendingCode(gift.gift_key);
    setSendError("");
    try {
      const { error } = await supabase.rpc("send_live_gift", {
        p_room_key: roomKey,
        p_receiver_id: recipientId,
        p_gift_key: gift.gift_key,
        p_quantity: 1
      });
      if (error) throw error;
      await loadBalance();
      return true;
    } catch (error) {
      setSendError(error?.message || "تعذر إرسال الهدية. تأكد من رصيدك وحاول مرة ثانية.");
      return false;
    } finally {
      setSendingCode("");
    }
  }, [user?.id, roomId, recipientId, roomKey, loadBalance]);

  const supporters = useMemo(() => {
    const totals = new Map();
    events.forEach(event => {
      if (!event.sender_id) return;
      const current = totals.get(event.sender_id) || {
        id: event.sender_id,
        name: event.sender_name || "مستخدم",
        avatar: event.sender_avatar_url || "",
        points: 0,
        gifts: 0
      };
      current.points += Number(event.points || 0);
      current.gifts += Number(event.quantity || 1);
      totals.set(event.sender_id, current);
    });
    return [...totals.values()].sort((a, b) => b.points - a.points).slice(0, 3);
  }, [events]);

  return {
    roomId, recipientId, catalog, events, announcement, balance,
    sendingCode, sendError, sendGift, supporters
  };
}

export function LiveGiftStage({ gift }) {
  if (!gift) return null;
  return (
    <div className="live-gift-stage" aria-live="polite" aria-atomic="true">
      <div className="live-gift-announcement" key={gift.id}>
        <div className="live-gift-halo"><span>{gift.gift_emoji || "🎁"}</span></div>
        <div className="live-gift-announcement-copy">
          <b>{gift.sender_name || "مستخدم الرافدين"}</b>
          <span>أرسل {gift.gift_name || "هدية"}{gift.quantity > 1 ? " × " + gift.quantity : ""}</span>
          <small>دعم بقيمة {Number(gift.points || 0).toLocaleString("en-US")} عملة</small>
        </div>
      </div>
    </div>
  );
}

export function LiveGiftsPanel({ user, giftState }) {
  const [isOpen, setIsOpen] = useState(false);
  const [category, setCategory] = useState("all");
  const gifts = useMemo(
    () => giftState.catalog.filter(gift => category === "all" || categoryFor(gift) === category),
    [giftState.catalog, category]
  );

  return (
    <section className="live-gifts-panel" dir="rtl">
      <div className="live-gifts-heading">
        <div>
          <strong><Gift size={18} /> هدايا الرافدين</strong>
          <small>أرسل هدية ويظهر دعمك مباشرة على شاشة البث</small>
        </div>
        <button type="button" className="live-gift-toggle" onClick={() => setIsOpen(value => !value)}>
          {isOpen ? <X size={16} /> : <Sparkles size={16} />}
          {isOpen ? "إغلاق" : "اختيار هدية"}
        </button>
      </div>

      {user?.id && giftState.balance !== null && (
        <div className="live-gift-balance"><Coins size={15} /> رصيدك المتاح: <b>{giftState.balance.toLocaleString("en-US")}</b> عملة</div>
      )}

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
              <article className="live-gift-card" key={gift.gift_key}>
                <span className="live-gift-card-emoji">{gift.emoji}</span>
                <b>{gift.display_name}</b>
                <small>{Number(gift.coin_cost).toLocaleString("en-US")} عملة</small>
                <button
                  type="button"
                  disabled={!user?.id || !!giftState.sendingCode || user.id === giftState.recipientId}
                  onClick={() => giftState.sendGift(gift)}
                >
                  {giftState.sendingCode === gift.gift_key ? "جاري الإرسال..." : "إرسال"}
                </button>
              </article>
            ))}
            {!gifts.length && <p className="live-gift-empty">ماكو هدايا بهذا التصنيف حالياً.</p>}
          </div>
          {!user?.id && <p className="live-gift-error">سجّل الدخول حتى تقدر ترسل هدية.</p>}
          {giftState.sendError && <p className="live-gift-error" role="alert">{giftState.sendError}</p>}
          <p className="live-gift-note">يتم خصم قيمة الهدية من محفظتك بعد تأكيد الخادم، وتُسجّل ضمن دعم البث.</p>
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
