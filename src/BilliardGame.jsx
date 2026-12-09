import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { ArrowLeft, CircleDot, Crown, Gamepad2, LoaderCircle, Search, ShieldCheck, Swords, Trophy, UserPlus, X } from "lucide-react";
import { supabase } from "./lib/supabase.js";
import "./BilliardGame.css";

const ENTRIES = Array.from({ length: 50 }, (_, i) => i + 1);
const W = 900, H = 500;
const POCKETS = [[78,78],[450,70],[822,78],[78,422],[450,430],[822,422]];
const START_BALLS = [
  { id: 0, x: 190, y: 250, pocketed: false },
  { id: 1, x: 625, y: 250, pocketed: false },
  { id: 2, x: 647, y: 238, pocketed: false },
  { id: 3, x: 647, y: 262, pocketed: false },
  { id: 4, x: 669, y: 226, pocketed: false },
  { id: 5, x: 669, y: 250, pocketed: false },
  { id: 6, x: 669, y: 274, pocketed: false },
  { id: 7, x: 691, y: 214, pocketed: false },
  { id: 8, x: 691, y: 238, pocketed: false },
  { id: 9, x: 691, y: 262, pocketed: false },
];

function simulateShot(input, angle, power) {
  const balls = input.map(b => ({ ...b, vx: 0, vy: 0 }));
  const cue = balls.find(b => b.id === 0 && !b.pocketed);
  if (!cue) return balls.map(({ vx, vy, ...b }) => b);
  cue.vx = Math.cos(angle) * (5 + power * 15);
  cue.vy = Math.sin(angle) * (5 + power * 15);
  const radius = 11;
  for (let frame = 0; frame < 720; frame++) {
    let moving = false;
    for (const ball of balls) {
      if (ball.pocketed) continue;
      ball.x += ball.vx || 0;
      ball.y += ball.vy || 0;
      ball.vx = (ball.vx || 0) * 0.985;
      ball.vy = (ball.vy || 0) * 0.985;
      if (Math.abs(ball.vx) < 0.035) ball.vx = 0;
      if (Math.abs(ball.vy) < 0.035) ball.vy = 0;
      if (ball.vx || ball.vy) moving = true;
      if (ball.x < 95 + radius) { ball.x = 95 + radius; ball.vx = Math.abs(ball.vx) * 0.88; }
      if (ball.x > 805 - radius) { ball.x = 805 - radius; ball.vx = -Math.abs(ball.vx) * 0.88; }
      if (ball.y < 95 + radius) { ball.y = 95 + radius; ball.vy = Math.abs(ball.vy) * 0.88; }
      if (ball.y > 405 - radius) { ball.y = 405 - radius; ball.vy = -Math.abs(ball.vy) * 0.88; }
      for (const [px, py] of POCKETS) {
        if (Math.hypot(ball.x - px, ball.y - py) < 24) {
          ball.pocketed = true; ball.vx = 0; ball.vy = 0; break;
        }
      }
    }
    for (let i = 0; i < balls.length; i++) {
      const a = balls[i]; if (a.pocketed) continue;
      for (let j = i + 1; j < balls.length; j++) {
        const b = balls[j]; if (b.pocketed) continue;
        let dx = b.x - a.x, dy = b.y - a.y;
        const distance = Math.hypot(dx, dy);
        if (distance > 0 && distance < radius * 2) {
          const nx = dx / distance, ny = dy / distance;
          const overlap = radius * 2 - distance;
          a.x -= nx * overlap * 0.5; a.y -= ny * overlap * 0.5;
          b.x += nx * overlap * 0.5; b.y += ny * overlap * 0.5;
          const relative = (a.vx - b.vx) * nx + (a.vy - b.vy) * ny;
          if (relative > 0) {
            a.vx -= relative * nx; a.vy -= relative * ny;
            b.vx += relative * nx; b.vy += relative * ny;
            moving = true;
          }
        }
      }
    }
    if (!moving) break;
  }
  const cueBall = balls.find(b => b.id === 0);
  if (cueBall?.pocketed) Object.assign(cueBall, { x: 190, y: 250, pocketed: false });
  return balls.map(({ vx, vy, ...b }) => ({ ...b, x: Number(b.x.toFixed(2)), y: Number(b.y.toFixed(2)) }));
}

function BilliardBoard({ balls, onShoot, disabled }) {
  const canvasRef = useRef(null);
  const dragRef = useRef(null);
  const [aim, setAim] = useState(null);
  const ballsRef = useRef(balls);
  useEffect(() => { ballsRef.current = balls; }, [balls]);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ctx = canvas.getContext("2d");
    let frame = 0;
    const draw = () => {
      ctx.clearRect(0, 0, W, H);
      ctx.fillStyle = "#50351f"; ctx.fillRect(18, 18, W - 36, H - 36);
      ctx.fillStyle = "#9a6a38"; ctx.fillRect(35, 35, W - 70, H - 70);
      ctx.fillStyle = "#116448"; ctx.fillRect(82, 82, W - 164, H - 164);
      ctx.strokeStyle = "#d9b77b"; ctx.lineWidth = 5; ctx.strokeRect(87, 87, W - 174, H - 174);
      for (const [x,y] of POCKETS) {
        ctx.beginPath(); ctx.arc(x,y,25,0,Math.PI*2); ctx.fillStyle="#100d0b"; ctx.fill();
        ctx.beginPath(); ctx.arc(x,y,20,0,Math.PI*2); ctx.fillStyle="#070706"; ctx.fill();
      }
      ctx.strokeStyle = "rgba(245,224,180,.38)"; ctx.lineWidth=1.5;
      ctx.beginPath(); ctx.moveTo(290,96); ctx.lineTo(290,404); ctx.stroke();
      ctx.beginPath(); ctx.arc(290,250,4,0,Math.PI*2); ctx.fillStyle="rgba(245,224,180,.55)"; ctx.fill();
      const current = ballsRef.current;
      for (const ball of current) {
        if (ball.pocketed) continue;
        ctx.save();
        ctx.shadowColor="rgba(0,0,0,.5)"; ctx.shadowBlur=7; ctx.shadowOffsetY=3;
        ctx.beginPath(); ctx.arc(ball.x,ball.y,11,0,Math.PI*2);
        ctx.fillStyle = ball.id===0 ? "#fff" : ball.id===9 ? "#161616" : ["#f1c232","#2869c7","#d94841","#7538a6","#f18a21","#287c52","#a13d3d","#252525","#efefef"][((ball.id-1)%9)];
        ctx.fill(); ctx.shadowColor="transparent";
        if (ball.id !== 0) {
          ctx.beginPath(); ctx.arc(ball.x,ball.y,5.3,0,Math.PI*2); ctx.fillStyle="#fff"; ctx.fill();
          ctx.fillStyle="#151515"; ctx.font="bold 8px Arial"; ctx.textAlign="center"; ctx.textBaseline="middle"; ctx.fillText(String(ball.id),ball.x,ball.y+.5);
        }
        ctx.restore();
      }
      const cue = current.find(b=>b.id===0 && !b.pocketed);
      if (cue && aim && !disabled) {
        const angle=Math.atan2(aim.y-cue.y,aim.x-cue.x);
        ctx.save(); ctx.setLineDash([8,7]); ctx.strokeStyle="rgba(255,255,255,.75)"; ctx.lineWidth=2;
        ctx.beginPath(); ctx.moveTo(cue.x,cue.y); ctx.lineTo(cue.x+Math.cos(angle)*150,cue.y+Math.sin(angle)*150); ctx.stroke();
        ctx.setLineDash([]); ctx.strokeStyle="#d9ad70"; ctx.lineWidth=5;
        ctx.beginPath(); ctx.moveTo(cue.x-Math.cos(angle)*28,cue.y-Math.sin(angle)*28); ctx.lineTo(cue.x-Math.cos(angle)*100,cue.y-Math.sin(angle)*100); ctx.stroke();
        ctx.restore();
      }
      frame = requestAnimationFrame(draw);
    };
    frame = requestAnimationFrame(draw);
    return () => cancelAnimationFrame(frame);
  }, [aim, disabled]);

  const point = (event) => {
    const rect = canvasRef.current.getBoundingClientRect();
    return { x: (event.clientX-rect.left)*W/rect.width, y: (event.clientY-rect.top)*H/rect.height };
  };
  const down = e => { if (disabled) return; const p=point(e); dragRef.current=p; setAim(p); e.currentTarget.setPointerCapture?.(e.pointerId); };
  const move = e => { if (dragRef.current) setAim(point(e)); };
  const up = e => {
    if (!dragRef.current || disabled) return;
    const p=point(e), cue=ballsRef.current.find(b=>b.id===0 && !b.pocketed);
    dragRef.current=null; setAim(null);
    if (!cue) return;
    const dx=p.x-cue.x, dy=p.y-cue.y, distance=Math.hypot(dx,dy);
    if(distance<14) return;
    onShoot(Math.atan2(dy,dx),Math.max(.12,Math.min(1,distance/180)));
  };
  return <div className="bill-board-wrap">
    <canvas ref={canvasRef} width={W} height={H} className="bill-board" onPointerDown={down} onPointerMove={move} onPointerUp={up} onPointerCancel={()=>{dragRef.current=null;setAim(null);}}/>
    <div className="bill-board-hint">{disabled ? "انتظر دورك…" : "اسحب باتجاه التصويب ثم ارفع إصبعك للضرب"}</div>
  </div>;
}

export default function BilliardGame({ user, onClose }) {
  const [balance,setBalance]=useState(0);
  const [selectedEntry,setSelectedEntry]=useState(10);
  const [mode,setMode]=useState("home");
  const [busy,setBusy]=useState(false);
  const [notice,setNotice]=useState("");
  const [username,setUsername]=useState("");
  const [friend,setFriend]=useState(null);
  const [pendingInvites,setPendingInvites]=useState([]);
  const [activeMatch,setActiveMatch]=useState(null);
  const [matchInfo,setMatchInfo]=useState(null);
  const [events,setEvents]=useState([]);
  const [balls,setBalls]=useState(START_BALLS);
  const [myClaim,setMyClaim]=useState(null);
  const [opponentClaim,setOpponentClaim]=useState(null);
  const [lastShot,setLastShot]=useState(0);
  const [gameLoading,setGameLoading]=useState(false);
  const pollRef=useRef(null);

  const refreshBalance=useCallback(async()=>{
    const {data,error}=await supabase.rpc("get_my_game_points");
    if(!error) setBalance(Number(data||0));
  },[]);

  const loadInvites=useCallback(async()=>{
    const {data}=await supabase.from("billiard_invites")
      .select("id,inviter_id,entry_points,created_at")
      .eq("invitee_id",user.id).eq("status","pending").order("created_at",{ascending:false}).limit(10);
    if(!data?.length){setPendingInvites([]);return;}
    const ids=[...new Set(data.map(x=>x.inviter_id))];
    const {data:profiles}=await supabase.from("profiles").select("id,username,display_name,avatar_url").in("id",ids);
    const names=Object.fromEntries((profiles||[]).map(p=>[p.id,p]));
    setPendingInvites(data.map(x=>({...x,profile:names[x.inviter_id]})));
  },[user.id]);

  const refreshMatch=useCallback(async(matchId=null)=>{
    const {data,error}=await supabase.rpc("billiard_get_my_active_match");
    if(error) throw error;
    if(data?.match_id){
      setActiveMatch(data);
      const {data:row}=await supabase.from("billiard_matches")
        .select("id,status,mode,entry_points,turn_user_id,turn_number,winner_id,last_activity_at")
        .eq("id",data.match_id).maybeSingle();
      if(row) setMatchInfo(row);
      const {data:claims}=await supabase.from("billiard_result_claims").select("user_id,winner_id,created_at").eq("match_id",data.match_id);
      const own=claims?.find(x=>x.user_id===user.id);
      const other=claims?.find(x=>x.user_id!==user.id);
      setMyClaim(own||null); setOpponentClaim(other||null);
      const {data:latest}=await supabase.from("billiard_match_events").select("turn_number,actor_id,payload")
        .eq("match_id",data.match_id).order("turn_number",{ascending:false}).limit(1);
      if(latest?.[0]?.payload?.ball_state?.balls){
        setBalls(latest[0].payload.ball_state.balls);
        setLastShot(Number(latest[0].turn_number||0));
      }
    } else {
      setActiveMatch(data?.status==="waiting"?{status:"waiting"}:null);
      setMyClaim(null);setOpponentClaim(null);
      if(matchId){
        const {data:row}=await supabase.from("billiard_matches")
          .select("id,status,mode,entry_points,turn_user_id,turn_number,winner_id,last_activity_at")
          .eq("id",matchId).maybeSingle();
        if(row?.status==="completed"||row?.status==="cancelled"){
          setMatchInfo(row);setActiveMatch({status:row.status,match_id:matchId,...row});
        }
      }
    }
    await refreshBalance();
  },[refreshBalance,user.id]);

  useEffect(()=>{
    let alive=true;
    const boot=async()=>{
      await refreshBalance();await loadInvites();
      try{
        const {data,error}=await supabase.rpc("billiard_get_my_active_match");
        if(error)throw error;
        if(!alive)return;
        if(data?.match_id){setActiveMatch(data);setMode("match");await refreshMatch(data.match_id);}
        else if(data?.status==="waiting"){setActiveMatch({status:"waiting"});}
      }catch(e){if(alive)setNotice(e.message||"تعذر استعادة حالة البليارد.");}
    };
    boot();
    return()=>{alive=false;};
  },[refreshBalance,loadInvites,refreshMatch]);
  useEffect(()=>{
    const channel=supabase.channel("billiard-ui-"+user.id)
      .on("postgres_changes",{event:"*",schema:"public",table:"billiard_invites",filter:"invitee_id=eq."+user.id},loadInvites)
      .subscribe();
    const timer=setInterval(()=>{loadInvites();refreshBalance();},8000);
    return ()=>{clearInterval(timer);supabase.removeChannel(channel);};
  },[user.id,loadInvites,refreshBalance]);

  useEffect(()=>{
    if(activeMatch?.status!=="waiting") return;
    let alive=true;
    const check=async()=>{
      try{
        const {data,error}=await supabase.rpc("billiard_get_my_active_match");
        if(error) throw error;
        if(!alive) return;
        if(data?.match_id){setActiveMatch(data);setMode("match");}
        else if(data?.status==="none"){setActiveMatch(null);setNotice("انتهى البحث؛ ما لقينا منافس حالياً.");}
      }catch(e){if(alive)setNotice(e.message||"تعذر تحديث البحث.");}
    };
    check();
    const timer=setInterval(check,1800);
    return()=>{alive=false;clearInterval(timer);};
  },[activeMatch?.status]);

  useEffect(()=>{
    if(!activeMatch?.match_id || !["playing","awaiting_confirmation","disputed"].includes(activeMatch.status)) return;
    const matchId=activeMatch.match_id;
    let alive=true;
    const sync=async()=>{try{await refreshMatch(matchId);}catch(e){if(alive)setNotice(e.message||"تعذر تحديث المباراة.");}};
    sync();
    const timer=setInterval(sync,1800);
    const channel=supabase.channel("billiard-match-"+matchId)
      .on("postgres_changes",{event:"INSERT",schema:"public",table:"billiard_match_events",filter:"match_id=eq."+matchId},sync)
      .subscribe();
    return ()=>{alive=false;clearInterval(timer);supabase.removeChannel(channel);};
  },[activeMatch?.match_id,activeMatch?.status,refreshMatch]);

  const startRandom=async()=>{
    setBusy(true);setNotice("");
    try{
      const {data,error}=await supabase.rpc("billiard_join_random",{p_entry_points:selectedEntry});
      if(error)throw error;
      if(data?.status==="waiting"){setActiveMatch({status:"waiting"});setNotice("نبحث عن لاعب اختار نفس قيمة الدخول…");}
      else if(data?.match_id){setActiveMatch({...data,status:"playing"});setMode("match");await refreshMatch(data.match_id);}
    }catch(e){setNotice(e.message||"تعذر بدء البحث.");}
    finally{setBusy(false);}
  };
  const cancelQueue=async()=>{
    setBusy(true);
    const {error}=await supabase.rpc("billiard_leave_queue");
    if(error)setNotice(error.message);else{setActiveMatch(null);setNotice("تم إلغاء البحث.");}
    setBusy(false);
  };
  const searchFriend=async()=>{
    if(!username.trim())return;
    setBusy(true);setNotice("");
    const {data,error}=await supabase.from("profiles").select("id,username,display_name,avatar_url")
      .eq("username",username.trim().replace(/^@/,"")).maybeSingle();
    setBusy(false);
    if(error||!data){setFriend(null);setNotice("ما لقينا هذا الحساب.");return;}
    if(data.id===user.id){setNotice("ما تگدر تدعو نفسك.");return;}
    setFriend(data);
  };
  const sendInvite=async()=>{
    if(!friend)return;setBusy(true);setNotice("");
    const {error}=await supabase.rpc("billiard_send_invite",{p_invitee:friend.id,p_entry_points:selectedEntry});
    setBusy(false);if(error)setNotice(error.message);else setNotice("انرسلت الدعوة. تنتظر موافقة صديقك.");
  };
  const respondInvite=async(inviteId,accept)=>{
    setBusy(true);setNotice("");
    const {data,error}=await supabase.rpc("billiard_respond_invite",{p_invite_id:inviteId,p_accept:accept});
    setBusy(false);if(error){setNotice(error.message);return;}
    await loadInvites();
    if(data?.match_id){setActiveMatch({match_id:data.match_id,status:"playing"});setMode("match");await refreshMatch(data.match_id);}
  };
  const shoot=async(angle,power)=>{
    if(!activeMatch?.match_id||matchInfo?.turn_user_id!==user.id||busy)return;
    setBusy(true);setNotice("");
    const next=simulateShot(balls,angle,power);
    const {data,error}=await supabase.rpc("billiard_submit_shot",{
      p_match_id:activeMatch.match_id,p_angle:angle,p_power:power,p_ball_state:{balls:next}
    });
    setBusy(false);
    if(error){setNotice(error.message);return;}
    setBalls(next);setLastShot(Number(data?.turn_number||lastShot+1));setMatchInfo(m=>m?{...m,turn_user_id:data.next_turn_user_id,turn_number:data.turn_number}:m);
    const nine=next.find(b=>b.id===9);
    if(nine?.pocketed){const {data:result,error:resultError}=await supabase.rpc("billiard_claim_result",{
      p_match_id:activeMatch.match_id,p_winner_id:user.id,p_final_state:{balls:next,shot:lastShot+1}
    });if(resultError)setNotice(resultError.message);else{setNotice(result.status==="completed"?"فزت بالمباراة!":"أرسلت النتيجة وننتظر تأكيد اللاعب الثاني.");await refreshMatch(activeMatch.match_id);}}
  };
  const submitClaim=async(winnerId)=>{
    if(!activeMatch?.match_id)return;setBusy(true);setNotice("");
    const {data,error}=await supabase.rpc("billiard_claim_result",{p_match_id:activeMatch.match_id,p_winner_id:winnerId,p_final_state:{balls,shot:lastShot}});
    setBusy(false);if(error){setNotice(error.message);return;}
    setNotice(data?.status==="completed"?"تم تأكيد النتيجة وتحويل نقاط المباراة للفائز.":data?.status==="disputed"?"النتيجة مختلفة بين اللاعبين؛ تم تعليق التحويل للمراجعة.":"تم تسجيل رأيك بالنتيجة، بانتظار تأكيد اللاعب الثاني.");
    await refreshMatch(activeMatch.match_id);
  };
  const cancelStaleMatch=async()=>{
    if(!activeMatch?.match_id)return;setBusy(true);
    const {data,error}=await supabase.rpc("billiard_cancel_match",{p_match_id:activeMatch.match_id,p_reason:"no_activity"});
    setBusy(false);if(error)setNotice(error.message);else{setNotice("تم إلغاء المباراة وإرجاع النقاط للطرفين.");setActiveMatch({status:"cancelled",...data});await refreshBalance();}
  };
  const myTurn=matchInfo?.turn_user_id===user.id;
  const meHasNine=balls.some(b=>b.id===9&&b.pocketed);
  const opponentName=activeMatch?.opponent_name||"الخصم";
  const opponentId=activeMatch?.opponent_id;
  const currentClaimWinner=myClaim?.winner_id||opponentClaim?.winner_id;

  const goBack=async()=>{
    if(activeMatch?.status==="waiting") await cancelQueue();
    if(!["playing","awaiting_confirmation","disputed"].includes(activeMatch?.status)) {setMode("home");setActiveMatch(null);setMatchInfo(null);}
    else setNotice("المباراة مستمرة. ارجع للطاولة أو انتظر انتهاءها؛ إذا توقفت 3 دقائق تگدر تطلب إلغاءها وإرجاع النقاط.");
  };

  if(!user)return <div className="bill-screen"><button onClick={onClose}>إغلاق</button><h2>سجّل الدخول للعب البليارد</h2></div>;
  return <div className="bill-screen" dir="rtl">
    <header className="bill-header"><button className="bill-icon-btn" onClick={goBack}><ArrowLeft size={20}/></button><div><small>ALRAFIDAIN TIK · GAMES</small><h2>🎱 بليارد الرافدين</h2></div><button className="bill-icon-btn" onClick={onClose}><X size={20}/></button></header>
    {notice&&<div className="bill-notice" role="status">{notice}</div>}
    {activeMatch?.status==="waiting"&&<section className="bill-waiting"><LoaderCircle className="bill-spin" size={34}/><h3>نبحث عن منافس</h3><p>راح نطابقك ويا لاعب اختار {selectedEntry} نقطة دخول بالضبط.</p><button onClick={cancelQueue} disabled={busy}>إلغاء البحث</button></section>}
    {["playing","awaiting_confirmation","disputed"].includes(activeMatch?.status)&&matchInfo&&<section className="bill-play">
      <div className="bill-match-top">
        <div className="bill-player"><span className="bill-avatar">👤</span><b>أنت</b><small>{balance.toLocaleString("en-US")} نقطة</small></div>
        <div className="bill-prize"><span>الجائزة</span><strong>{Number(matchInfo.entry_points)*2}</strong><small>نقطة لعب</small></div>
        <div className="bill-player"><span className="bill-avatar">🎯</span><b>{opponentName}</b><small>منافسك</small></div>
      </div>
      <div className="bill-turn">{matchInfo.status==="awaiting_confirmation"?"بانتظار تأكيد النتيجة":matchInfo.status==="disputed"?"النتيجة قيد المراجعة":myTurn?"دورك — صوب واضرب":"دور اللاعب الثاني"}</div>
      <BilliardBoard balls={balls} onShoot={shoot} disabled={!myTurn||busy||matchInfo.status!=="playing"}/>
      {matchInfo.status==="awaiting_confirmation"&&opponentClaim&&<div className="bill-confirm">
        <p>الخصم يطلب اعتماد فوز {opponentClaim.winner_id===user.id?"إلك":"إله"}.</p>
        <button onClick={()=>submitClaim(opponentClaim.winner_id)} disabled={busy}>تأكيد النتيجة</button>
        <button className="bill-secondary" onClick={()=>submitClaim(opponentClaim.winner_id===user.id?opponentId:user.id)} disabled={busy}>اعتراض على النتيجة</button>
      </div>}
      {matchInfo.status==="disputed"&&<div className="bill-confirm"><p>اختلفت النتيجة. اختار الفائز الصحيح حتى تتطابق إفادة الطرفين.</p>
        <button onClick={()=>submitClaim(user.id)} disabled={busy}>أؤكد فوزي</button>
        <button className="bill-secondary" onClick={()=>submitClaim(opponentId)} disabled={busy}>أؤكد فوز الخصم</button>
      </div>}
      {meHasNine&&matchInfo.status==="playing"&&<button className="bill-primary" onClick={()=>submitClaim(user.id)} disabled={busy}>إعلان فوزي وتأكيد النتيجة</button>}
      <div className="bill-match-meta"><span>الدخول: {matchInfo.entry_points} نقطة لكل لاعب</span><span>الدور رقم {matchInfo.turn_number}</span></div>
      <button className="bill-secondary" onClick={cancelStaleMatch} disabled={busy}>طلب إلغاء إذا توقفت المباراة 3 دقائق</button>
    </section>}
    {activeMatch?.status==="completed"&&<section className="bill-waiting"><Trophy size={42}/><h2>{activeMatch.winner_id===user.id?"مبروك! فزت بالمباراة":"انتهت المباراة"}</h2><p>تمت تسوية نقاط المباراة.</p><button onClick={()=>{setActiveMatch(null);setMatchInfo(null);setMode("home");refreshBalance();}}>العودة إلى البليارد</button></section>}
    {activeMatch?.status==="cancelled"&&<section className="bill-waiting"><ShieldCheck size={42}/><h2>تم إلغاء المباراة</h2><p>تم إرجاع نقاط الدخول للطرفين.</p><button onClick={()=>{setActiveMatch(null);setMatchInfo(null);setMode("home");}}>رجوع</button></section>}
    {(!activeMatch||activeMatch.status==="none")&&<div className="bill-home">
      <div className="bill-wallet"><span>رصيد ألعابك</span><strong>{balance.toLocaleString("en-US")}</strong><small>نقاط بليارد منفصلة عن الهدايا والدعم</small></div>
      {pendingInvites.length>0&&<section className="bill-invites"><h3>دعوات بليارد واردة</h3>{pendingInvites.map(inv=><div className="bill-invite" key={inv.id}><span>{inv.profile?.display_name||inv.profile?.username||"لاعب"} يدعوك للعب</span><b>{inv.entry_points} نقطة</b><button onClick={()=>respondInvite(inv.id,true)} disabled={busy}>قبول</button><button className="bill-secondary" onClick={()=>respondInvite(inv.id,false)} disabled={busy}>رفض</button></div>)}</section>}
      <div className="bill-mode-grid">
        <button className={mode==="random"?"selected":""} onClick={()=>setMode("random")}><Swords size={26}/><b>لاعب عشوائي</b><small>منافس جديد بنفس قيمة الدخول</small></button>
        <button className={mode==="friend"?"selected":""} onClick={()=>setMode("friend")}><UserPlus size={26}/><b>دعوة صديق</b><small>تحدّى شخصاً تعرفه</small></button>
      </div>
      <section className="bill-stakes"><div className="bill-section-head"><h3>اختَر نقاط المباراة</h3><span>من 1 إلى 50</span></div><div className="bill-stake-grid">{ENTRIES.map(n=><button key={n} className={selectedEntry===n?"selected":""} onClick={()=>setSelectedEntry(n)}>{n}</button>)}</div>
        <p>كل لاعب يدفع {selectedEntry} نقطة، والفائز يأخذ {selectedEntry*2} نقطة.</p>
      </section>
      {mode==="random"&&<button className="bill-primary" onClick={startRandom} disabled={busy||balance<selectedEntry}>{busy?"جاري البحث…":"العب الآن — مطابقة عشوائية"}</button>}
      {mode==="friend"&&<section className="bill-friend"><form onSubmit={e=>{e.preventDefault();searchFriend();}}><label>اسم صديقك</label><div><input value={username} onChange={e=>setUsername(e.target.value)} placeholder="اكتب اسم المستخدم"/><button disabled={busy}><Search size={18}/> بحث</button></div></form>
        {friend&&<div className="bill-friend-card"><span>👤</span><b>{friend.display_name||friend.username}</b><small>@{friend.username}</small><button onClick={sendInvite} disabled={busy||balance<selectedEntry}>إرسال دعوة بـ {selectedEntry} نقطة</button></div>}
      </section>}
      {balance<selectedEntry&&<p className="bill-warning">رصيدك لا يكفي لهذه المباراة. اطلب من المدير إضافة نقاط اللعب لحسابك.</p>}
    </div>}
    <footer className="bill-foot"><Gamepad2 size={16}/> لعبة نقاط ترفيهية داخل التطبيق — لا يوجد سحب نقدي</footer>
  </div>;
}
