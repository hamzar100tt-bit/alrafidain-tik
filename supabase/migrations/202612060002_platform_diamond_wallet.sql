create table if not exists public.platform_wallet (
  singleton boolean primary key default true check (singleton),
  diamond_balance bigint not null default 0 check (diamond_balance >= 0),
  updated_at timestamptz not null default now()
);
insert into public.platform_wallet(singleton,diamond_balance)
values(true,0) on conflict(singleton) do nothing;

create table if not exists public.platform_diamond_ledger (
  id uuid primary key default gen_random_uuid(),
  reference_id uuid not null unique references public.live_gift_transactions(id),
  amount bigint not null check (amount > 0),
  description text not null default 'حصة المنصة من الهدايا',
  created_at timestamptz not null default now()
);
alter table public.platform_wallet enable row level security;
alter table public.platform_diamond_ledger enable row level security;
revoke all on public.platform_wallet, public.platform_diamond_ledger from anon, authenticated;

-- Keep the deployed gift split function reproducible from migrations.
CREATE OR REPLACE FUNCTION public.send_live_gift(p_room_key text, p_receiver_id uuid, p_gift_key text, p_quantity integer DEFAULT 1)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_sender uuid := auth.uid(); v_room_id uuid; v_gift_id uuid; v_cost integer;
  v_total bigint; v_coin_balance bigint; v_earned_balance bigint;
  v_from_coins bigint; v_from_earned bigint; v_receiver_share bigint; v_platform_share bigint;
begin
  if v_sender is null then raise exception 'يجب تسجيل الدخول'; end if;
  if p_quantity < 1 or p_quantity > 20 then raise exception 'الكمية غير صحيحة'; end if;
  if p_receiver_id=v_sender then raise exception 'لا يمكنك إرسال هدية لنفسك'; end if;
  select id into v_room_id from public.live_rooms where room_key=p_room_key and is_live=true limit 1;
  if v_room_id is null then raise exception 'البث غير موجود'; end if;
  if not exists(select 1 from public.profiles where id=p_receiver_id) then raise exception 'المستلم غير موجود'; end if;
  select coin_cost into v_cost from public.live_gift_catalog where gift_key=p_gift_key and enabled=true;
  if v_cost is null then raise exception 'الهدية غير متاحة'; end if;
  v_total := v_cost*p_quantity;
  select coin_balance,earned_diamond_balance into v_coin_balance,v_earned_balance
    from public.profiles where id=v_sender for update;
  if coalesce(v_coin_balance,0)+coalesce(v_earned_balance,0)<v_total then
    raise exception 'رصيد الماسات غير كافٍ. اشحن محفظتك أولاً';
  end if;
  v_from_coins := least(coalesce(v_coin_balance,0),v_total);
  v_from_earned := v_total-v_from_coins;
  update public.profiles set coin_balance=coin_balance-v_from_coins,
    earned_diamond_balance=earned_diamond_balance-v_from_earned,
    support_points=support_points+v_total where id=v_sender;
  v_receiver_share := floor(v_total*0.60)::bigint;
  v_platform_share := v_total-v_receiver_share;
  update public.profiles set earned_diamond_balance=earned_diamond_balance+v_receiver_share where id=p_receiver_id;
  insert into public.live_gift_transactions(room_id,sender_id,receiver_id,gift_key,quantity)
    values(v_room_id,v_sender,p_receiver_id,p_gift_key,p_quantity) returning id into v_gift_id;
  update public.platform_wallet set diamond_balance=diamond_balance+v_platform_share,updated_at=now() where singleton=true;
  insert into public.platform_diamond_ledger(reference_id,amount) values(v_gift_id,v_platform_share);
  insert into public.coin_ledger(user_id,amount,transaction_type,reference_id,description) values
    (v_sender,-v_total,'gift_spend',v_gift_id,'إرسال هدايا في بث مباشر'),
    (p_receiver_id,v_receiver_share,'gift_receive',v_gift_id,'استلام 60% من قيمة الهدية'),
    (v_sender,0,'gift_platform_fee',v_gift_id,'حصة المنصة 40%: '||v_platform_share::text||' ماسة');
  perform public.refresh_account_level(v_sender);
  perform public.refresh_account_level(p_receiver_id);
  return v_gift_id;
end;
$function$;
