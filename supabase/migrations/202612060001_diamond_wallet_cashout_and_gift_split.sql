-- Earned diamonds are distinct from purchased top-up coins.
alter table public.profiles
  add column if not exists earned_diamond_balance bigint not null default 0
  check (earned_diamond_balance >= 0);

alter table public.coin_ledger
  drop constraint if exists coin_ledger_transaction_type_check;
alter table public.coin_ledger
  add constraint coin_ledger_transaction_type_check
  check (transaction_type = any (array[
    'topup','gift_spend','gift_receive','admin_adjustment',
    'gift_platform_fee','cashout_hold','cashout_refund'
  ]));

create table if not exists public.diamond_cashout_requests (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles(id),
  diamonds bigint not null check (diamonds between 100 and 10000 and diamonds % 100 = 0),
  amount_iqd bigint not null check (amount_iqd = (diamonds / 100) * 2000),
  status text not null default 'pending' check (status in ('pending','approved','paid','rejected')),
  agent_note text not null default '',
  created_at timestamptz not null default now(),
  reviewed_at timestamptz,
  reviewed_by uuid references auth.users(id),
  paid_at timestamptz
);
alter table public.diamond_cashout_requests enable row level security;

drop policy if exists "Users read own diamond cashouts" on public.diamond_cashout_requests;
create policy "Users read own diamond cashouts"
  on public.diamond_cashout_requests for select to authenticated
  using (user_id = (select auth.uid()) or public.is_admin());

revoke insert, update, delete on public.diamond_cashout_requests from anon, authenticated;
grant select on public.diamond_cashout_requests to authenticated;

create or replace function public.request_diamond_cashout(p_diamonds bigint)
returns uuid language plpgsql security definer set search_path = ''
as $$
declare v_user uuid := auth.uid(); v_request uuid; v_balance bigint; v_amount bigint;
begin
  if v_user is null then raise exception 'يجب تسجيل الدخول'; end if;
  if p_diamonds < 100 or p_diamonds > 10000 or mod(p_diamonds,100) <> 0 then
    raise exception 'الكمية يجب أن تكون من 100 إلى 10000 وبمضاعفات 100';
  end if;
  v_amount := (p_diamonds / 100) * 2000;
  select earned_diamond_balance into v_balance from public.profiles where id=v_user for update;
  if not found then raise exception 'الحساب غير موجود'; end if;
  if coalesce(v_balance,0) < p_diamonds then raise exception 'رصيد الماسات المستحقة غير كافٍ'; end if;
  update public.profiles set earned_diamond_balance=earned_diamond_balance-p_diamonds where id=v_user;
  insert into public.diamond_cashout_requests(user_id,diamonds,amount_iqd)
    values(v_user,p_diamonds,v_amount) returning id into v_request;
  insert into public.coin_ledger(user_id,amount,transaction_type,reference_id,description)
    values(v_user,-p_diamonds,'cashout_hold',v_request,'حجز ماسات لطلب بيع للوكيل');
  return v_request;
end;
$$;

create or replace function public.review_diamond_cashout(p_request_id uuid,p_action text,p_note text default '')
returns void language plpgsql security definer set search_path = ''
as $$
declare v_request public.diamond_cashout_requests%rowtype;
begin
  if not public.is_admin() then raise exception 'غير مصرح'; end if;
  if p_action not in ('approve','reject','paid') then raise exception 'الإجراء غير صحيح'; end if;
  select * into v_request from public.diamond_cashout_requests where id=p_request_id for update;
  if not found then raise exception 'الطلب غير موجود'; end if;
  if p_action='approve' then
    if v_request.status <> 'pending' then raise exception 'لا يمكن اعتماد هذا الطلب'; end if;
    update public.diamond_cashout_requests set status='approved',agent_note=coalesce(p_note,''),reviewed_at=now(),reviewed_by=auth.uid() where id=p_request_id;
  elsif p_action='paid' then
    if v_request.status <> 'approved' then raise exception 'يجب اعتماد الطلب أولاً'; end if;
    update public.diamond_cashout_requests set status='paid',agent_note=coalesce(p_note,''),paid_at=now(),reviewed_at=now(),reviewed_by=auth.uid() where id=p_request_id;
  else
    if v_request.status not in ('pending','approved') then raise exception 'لا يمكن رفض هذا الطلب'; end if;
    update public.profiles set earned_diamond_balance=earned_diamond_balance+v_request.diamonds where id=v_request.user_id;
    insert into public.coin_ledger(user_id,amount,transaction_type,reference_id,description)
      values(v_request.user_id,v_request.diamonds,'cashout_refund',p_request_id,'إرجاع ماسات طلب بيع مرفوض');
    update public.diamond_cashout_requests set status='rejected',agent_note=coalesce(p_note,''),reviewed_at=now(),reviewed_by=auth.uid() where id=p_request_id;
  end if;
end;
$$;

grant execute on function public.request_diamond_cashout(bigint) to authenticated;
grant execute on function public.review_diamond_cashout(uuid,text,text) to authenticated;

-- Every live gift debits the sender once, gives 60% as transferable/withdrawable diamonds,
-- and records the remaining 40% as the platform share.
create or replace function public.send_live_gift(p_room_key text, p_receiver_id uuid, p_gift_key text, p_quantity integer default 1)
returns uuid language plpgsql security definer set search_path = ''
as $$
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
  insert into public.coin_ledger(user_id,amount,transaction_type,reference_id,description) values
    (v_sender,-v_total,'gift_spend',v_gift_id,'إرسال هدايا في بث مباشر'),
    (p_receiver_id,v_receiver_share,'gift_receive',v_gift_id,'استلام 60% من قيمة الهدية'),
    (v_sender,0,'gift_platform_fee',v_gift_id,'حصة المنصة 40%: '||v_platform_share::text||' ماسة');
  perform public.refresh_account_level(v_sender);
  perform public.refresh_account_level(p_receiver_id);
  return v_gift_id;
end;
$$;
