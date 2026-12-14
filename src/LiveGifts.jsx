import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { Gift, Trophy, Sparkles, X, Coins } from "lucide-react";
import { supabase } from "./lib/supabase.js";

const DARK_LION_IMAGE = "data:image/webp;base64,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";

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
  if (["giraffe", "horse", "lion", "dark_lion", "tiger", "eagle"].includes(key)) return "animals";
  if (["crown", "sports_car", "golden_lion"].includes(key)) return "royal";
  if (["dragon", "galaxy", "phoenix", "rocket", "castle"].includes(key) || cost >= 10000) return "legendary";
  return "popular";
}

function mergeEvents(previous, incoming) {
  const map = new Map();
  [...previous, ...incoming].forEach(event => {
    if (event?.id) map.set(event.id, event);
  });
  return [...map.values()]
    .sort((a, b) => new Date(b.created_at).getTime() - new Date(a.created_at).getTime())
    .slice(0, 1000);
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
        .limit(1000);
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

  const sendGift = useCallback(async (gift, quantity = 1, roomRef = null) => {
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
    const safeQuantity = Math.max(1, Math.min(20, Number(quantity) || 1));
    setSendingCode(gift.gift_key);
    setSendError("");
    try {
      const { error } = await supabase.rpc("send_live_gift", {
        p_room_key: roomKey,
        p_receiver_id: recipientId,
        p_gift_key: gift.gift_key,
        p_quantity: safeQuantity
      });
      if (error) throw error;
      const { data: profile } = await supabase
        .from("profiles")
        .select("display_name,username,avatar_url")
        .eq("id", user.id)
        .maybeSingle();
      const notice = {
        type: "live_gift",
        id: globalThis.crypto?.randomUUID?.() || String(Date.now()) + "-" + Math.random().toString(16).slice(2),
        sender_name: profile?.display_name || profile?.username || user.user_metadata?.display_name || "مستخدم الرافدين",
        sender_avatar: profile?.avatar_url || "",
        gift_name: gift.display_name,
        gift_key: gift.gift_key,
        gift_emoji: gift.emoji,
        quantity: safeQuantity,
        diamond_cost: Number(gift.coin_cost || 0) * safeQuantity
      };
      try {
        const currentRoom = roomRef?.current;
        if (currentRoom?.localParticipant) {
          await currentRoom.localParticipant.publishData(
            new TextEncoder().encode(JSON.stringify(notice)),
            { reliable: true, topic: "rafidain.live.gift" }
          );
        }
      } catch {
        // The database realtime stream still delivers the gift to web viewers.
      }
      await loadBalance();
      return true;
    } catch (error) {
      setSendError(error?.message || "تعذر إرسال الهدية. تأكد من رصيدك وحاول مرة ثانية.");
      return false;
    } finally {
      setSendingCode("");
    }
  }, [user?.id, user?.user_metadata, roomId, recipientId, roomKey, loadBalance]);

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
  const major = Number(gift.points || 0) >= 500;
  const art = {
    rose: "🌹", lion: "🦁", dark_lion: "🌑", golden_lion: "🦁", dragon: "🐉",
    giraffe: "🦒", horse: "🐎", tiger: "🐅", crown: "👑",
    sports_car: "🏎️", castle: "🏰", rocket: "🚀", phoenix: "🦅",
    galaxy: "🌌"
  }[gift.gift_key] || gift.gift_emoji || "🎁";
  return (
    <div className={`live-gift-stage ${major ? "is-major" : "is-small"}`} aria-live="polite" aria-atomic="true">
      <div className="live-gift-burst" key={gift.id}>
        <div className="live-gift-rays"/>
        <div className="live-gift-orbit orbit-one"/>
        <div className="live-gift-orbit orbit-two"/>
        <div className="live-gift-art-wrap">
          {gift.gift_key === "rose" || gift.gift_key === "lion" || gift.gift_key === "dark_lion" || gift.gift_key === "golden_lion"
            ? {gift.gift_key === "dark_lion" ? <div className="dark-lion-gift-media"><img className="live-gift-art-image" src={DARK_LION_IMAGE} alt={gift.gift_name}/><video className="dark-lion-gift-video" src="/gifts/dark-lion-support.mp4" autoPlay muted playsInline preload="auto" onError={event => { event.currentTarget.style.display = "none"; }} /></div> : <img className="live-gift-art-image" src={gift.gift_key === "rose" ? "/gifts/rose.webp" : "/gifts/lion.webp"} alt={gift.gift_name}/>} 
            : <span className="live-gift-art" role="img" aria-label={gift.gift_name}>{art}</span>}
          <span className="live-gift-art-spark spark-a">✦</span>
          <span className="live-gift-art-spark spark-b">✧</span>
          <span className="live-gift-art-spark spark-c">✦</span>
        </div>
        <div className="live-gift-toast">
          {gift.sender_avatar_url
            ? <img src={gift.sender_avatar_url} alt="" />
            : <span className="live-gift-toast-avatar">⭐</span>}
          <div>
            <b>{gift.sender_name || "مستخدم الرافدين"}</b>
            <small>أرسل {gift.gift_name || "هدية"}</small>
          </div>
          <strong>×{gift.quantity || 1}</strong>
        </div>
        <div className="live-gift-toast-cost">💎 {Number(gift.points || 0).toLocaleString("en-US")}</div>
      </div>
    </div>
  );
}

export function LiveGiftsPanel({ user, giftState, roomRef }) {
  const [isOpen, setIsOpen] = useState(false);
  const [category, setCategory] = useState("all");
  const [selectedGiftKey, setSelectedGiftKey] = useState("rose");
  const [quantity, setQuantity] = useState(1);
  const [localError, setLocalError] = useState("");
  const gifts = useMemo(
    () => giftState.catalog.filter(gift => category === "all" || categoryFor(gift) === category),
    [giftState.catalog, category]
  );
  const selectedGift = giftState.catalog.find(gift => gift.gift_key === selectedGiftKey) || gifts[0] || null;
  const totalCost = Number(selectedGift?.coin_cost || 0) * quantity;

  const openShop = () => {
    setSelectedGiftKey(giftState.catalog.find(gift => gift.gift_key === "rose")?.gift_key || giftState.catalog[0]?.gift_key || "");
    setQuantity(1);
    setLocalError("");
    setIsOpen(true);
  };

  const submitGift = async () => {
    if (!selectedGift) return;
    setLocalError("");
    const sent = await giftState.sendGift(selectedGift, quantity, roomRef);
    if (sent) setIsOpen(false);
    else setLocalError(giftState.sendError || "تعذر إرسال الهدية.");
  };

  return (
    <section className="live-gifts-panel" dir="rtl">
      <div className="live-gift-launchbar">
        <button type="button" className="live-gift-launch" onClick={openShop}>
          <Gift size={19}/>
          <span>الهدايا</span>
        </button>
        {user?.id && giftState.balance !== null && (
          <div className="live-gift-balance"><span>💎</span><b>{giftState.balance.toLocaleString("en-US")}</b></div>
        )}
      </div>

      {isOpen && (
        <div className="live-gift-shop-backdrop" onClick={() => setIsOpen(false)}>
          <section className="live-gift-shop" onClick={event => event.stopPropagation()}>
            <div className="live-gift-shop-header">
              <div>
                <b>متجر هدايا الرافدين</b>
                <small>اختَر هدية وأرسلها مباشرة إلى صاحب البث</small>
              </div>
              <div className="live-gift-shop-wallet">💎 {Number(giftState.balance || 0).toLocaleString("en-US")}</div>
              <button type="button" aria-label="إغلاق متجر الهدايا" onClick={() => setIsOpen(false)}>×</button>
            </div>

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
              {gifts.map(gift => {
                const chosen = selectedGift?.gift_key === gift.gift_key;
                return (
                  <button
                    type="button"
                    className={`live-gift-card ${chosen ? "selected" : ""}`}
                    key={gift.gift_key}
                    onClick={() => { setSelectedGiftKey(gift.gift_key); setQuantity(1); setLocalError(""); }}
                  >
                    <span className="live-gift-card-emoji">{gift.gift_key === "dark_lion" ? <img src={DARK_LION_IMAGE} alt="" /> : gift.emoji}</span>
                    <b>{gift.display_name}</b>
                    <small><span>💎</span> {Number(gift.coin_cost || 0).toLocaleString("en-US")}</small>
                  </button>
                );
              })}
              {!gifts.length && <p className="live-gift-empty">ماكو هدايا بهذا التصنيف حالياً.</p>}
            </div>

            {selectedGift && (
              <div className="live-gift-selected">
                <div className="live-gift-selected-name">
                  <span>{selectedGift.gift_key === "dark_lion" ? <img className="live-gift-selected-image" src={DARK_LION_IMAGE} alt="" /> : selectedGift.emoji}</span>
                  <div><b>{selectedGift.display_name}</b><small>💎 {Number(selectedGift.coin_cost).toLocaleString("en-US")} لكل هدية</small></div>
                </div>
                <div className="live-gift-quantity">
                  <button type="button" disabled={quantity <= 1} onClick={() => setQuantity(value => Math.max(1, value - 1))}>−</button>
                  <b>{quantity}</b>
                  <button type="button" disabled={quantity >= 20} onClick={() => setQuantity(value => Math.min(20, value + 1))}>+</button>
                </div>
                <strong>💎 {totalCost.toLocaleString("en-US")}</strong>
              </div>
            )}

            {(localError || giftState.sendError) && <p className="live-gift-error" role="alert">{localError || giftState.sendError}</p>}
            {!user?.id && <p className="live-gift-error">سجّل الدخول حتى تقدر ترسل هدية.</p>}
            {user?.id && giftState.recipientId === user.id && <p className="live-gift-error">أنت صاحب البث، ما تگدر ترسل هدية لنفسك.</p>}
            {user?.id && giftState.balance !== null && giftState.balance < totalCost && (
              <p className="live-gift-error">رصيدك غير كافٍ. تحتاج { (totalCost - giftState.balance).toLocaleString("en-US") } ماسة إضافية.</p>
            )}

            <button
              type="button"
              className="live-gift-send"
              disabled={!user?.id || !selectedGift || !!giftState.sendingCode || user.id === giftState.recipientId || Number(giftState.balance || 0) < totalCost}
              onClick={submitGift}
            >
              {giftState.sendingCode ? "جاري إرسال الهدية..." : <>إرسال الهدية <span>💎 {totalCost.toLocaleString("en-US")}</span></>}
            </button>
            <p className="live-gift-footnote">يُخصم السعر من محفظة الماسات، ويظهر تأثير الهدية لجميع الموجودين بالبث</p>
          </section>
        </div>
      )}

      <div className="live-gift-support">
        <div className="live-gift-support-title"><Trophy size={17} /> أكثر الداعمين في هذا البث</div>
        {giftState.supporters.length ? (
          <div className="live-gift-supporters">
            {giftState.supporters.map((supporter, index) => (
              <div className="live-gift-supporter" key={supporter.id}>
                <span className={"live-gift-rank rank-" + (index + 1)}>{index + 1}</span>
                {supporter.avatar ? <img src={supporter.avatar} alt="" /> : <span className="live-gift-avatar-fallback">⭐</span>}
                <div className="live-gift-supporter-info">
                  <b>{supporter.name}</b>
                  <small>{supporter.gifts} هدية</small>
                </div>
                <strong>💎 {supporter.points.toLocaleString("en-US")}</strong>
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
              <b>💎 {Number(event.points || 0).toLocaleString("en-US")}</b>
            </div>
          ))}
        </div>
      )}
    </section>
  );
}
