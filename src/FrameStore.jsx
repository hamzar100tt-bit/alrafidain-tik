import { useEffect, useState } from "react";
import { Check, Crown, LoaderCircle, X } from "lucide-react";
import { supabase } from "./lib/supabase.js";

export default function FrameStore({ userId, activeFrameId, onClose, onApplied }) {
  const [frames, setFrames] = useState([]);
  const [selected, setSelected] = useState(activeFrameId || "");
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    let alive = true;
    supabase.from("profile_frames").select("id,name,description,frame_style")
      .eq("is_active", true).order("sort_order", { ascending: true })
      .then(({ data, error: loadError }) => {
        if (!alive) return;
        if (loadError) setError("تعذر تحميل الإطارات. تأكد من تشغيل إعداد المتجر في قاعدة البيانات.");
        else setFrames(data || []);
        setLoading(false);
      });
    return () => { alive = false; };
  }, []);

  const applyFrame = async () => {
    setSaving(true); setError("");
    const { data, error: saveError } = await supabase.from("profiles")
      .update({ profile_frame_id: selected || null }).eq("id", userId)
      .select("id,profile_frame_id").single();
    setSaving(false);
    if (saveError) { setError("ما قدرنا نفعّل الإطار. حاول مرة ثانية."); return; }
    onApplied(data.profile_frame_id);
    onClose();
  };

  return <div className="modal-backdrop frame-store-backdrop" onClick={onClose}>
    <section className="modal frame-store-modal" onClick={e => e.stopPropagation()}>
      <button className="modal-close" onClick={onClose} aria-label="إغلاق"><X/></button>
      <div className="frame-store-title"><Crown/><div><h2>متجر إطارات الحساب</h2><p>كل الإطارات مجانية — اختار وفعّل مباشرة</p></div></div>
      {loading ? <div className="frame-store-loading"><LoaderCircle className="frame-spin"/> جاري تحميل الإطارات…</div> :
        <div className="frame-store-grid">
          {frames.map(frame => <button type="button" key={frame.id}
            className={`frame-store-item ${selected === frame.id ? "chosen" : ""}`}
            onClick={() => setSelected(frame.id)}>
            <span className={`frame-preview frame-${frame.frame_style}`}><span>ر</span></span>
            <b>{frame.name}</b><small>{frame.description}</small>
            <em>مجاني</em>
            {selected === frame.id && <i><Check size={15}/></i>}
          </button>)}
        </div>}
      <button type="button" className="frame-apply-btn" disabled={loading || saving}
        onClick={applyFrame}>{saving ? "جاري التفعيل…" : selected ? "تفعيل الإطار المختار" : "إزالة الإطار"}</button>
      {error && <p className="auth-error" role="alert">{error}</p>}
    </section>
  </div>;
}
