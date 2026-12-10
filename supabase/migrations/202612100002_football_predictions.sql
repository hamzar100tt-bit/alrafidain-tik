-- Virtual football predictions, paid only with the shared game-points wallet.
-- No cash-out, transfers, or support-diamond access exist in this feature.
create table if not exists public.football_prediction_rounds (
  id uuid primary key default gen_random_uuid(),
  round_date date not null unique default (timezone('Asia/Baghdad', now())::date),
  title text not null check (char_length(trim(title)) between 3 and 100),
  entry_fee bigint not null default 5000 check (entry_fee = 5000),
  prize_amount bigint not null default 25000 check (prize_amount = 25000),
  required_picks smallint not null default 5 check (required_picks = 5),
  status text not null default 'open' check (status in ('open','settled')),
  picks_closed_at timestamptz,
  created_by uuid not null references auth.users(id),
  created_at timestamptz not null default now(),
  settled_at timestamptz
);

create table if not exists public.football_prediction_teams (
  id uuid primary key default gen_random_uuid(),
  round_id uuid not null references public.football_prediction_rounds(id) on delete cascade,
  name text not null check (char_length(trim(name)) between 2 and 60),
  logo_url text null check (logo_url is null or logo_url ~ '^https://'),
  sort_order smallint not null check (sort_order between 1 and 20),
  result text not null default 'pending' check (result in ('pending','won','lost','draw')),
  created_at timestamptz not null default now(),
  unique(round_id,sort_order)
);
create unique index if not exists football_prediction_teams_round_name_idx
  on public.football_prediction_teams(round_id, lower(name));

create table if not exists public.football_prediction_tickets (
  id uuid primary key default gen_random_uuid(),
  round_id uuid not null references public.football_prediction_rounds(id),
  user_id uuid not null references auth.users(id) on delete cascade,
  receipt_code text not null unique,
  entry_fee bigint not null default 5000 check (entry_fee = 5000),
  prize_amount bigint not null default 25000 check (prize_amount = 25000),
  status text not null default 'pending' check (status in ('pending','won','lost')),
  created_at timestamptz not null default now(),
  settled_at timestamptz,
  unique(round_id,user_id)
);
create index if not exists football_prediction_tickets_user_created_idx
  on public.football_prediction_tickets(user_id,created_at desc);

create table if not exists public.football_prediction_ticket_picks (
  ticket_id uuid not null references public.football_prediction_tickets(id) on delete cascade,
  team_id uuid not null references public.football_prediction_teams(id),
  primary key(ticket_id,team_id)
);

-- Dedicated football-only virtual balance. It is isolated from game_points_wallet,
-- support diamonds, gifts, and the general coin wallet.
create table if not exists public.football_points_wallet (
  user_id uuid primary key references auth.users(id) on delete cascade,
  balance bigint not null default 0 check (balance >= 0),
  updated_at timestamptz not null default now()
);
create table if not exists public.football_points_ledger (
  id bigint generated always as identity primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  delta bigint not null check (delta <> 0),
  reason text not null,
  actor_admin_id uuid references auth.users(id),
  ticket_id uuid references public.football_prediction_tickets(id),
  created_at timestamptz not null default now()
);
create index if not exists football_points_ledger_user_created_idx
  on public.football_points_ledger(user_id,created_at desc);
alter table public.football_points_wallet enable row level security;
alter table public.football_points_ledger enable row level security;
drop policy if exists "Users read own football wallet" on public.football_points_wallet;
create policy "Users read own football wallet" on public.football_points_wallet
  for select to authenticated using (user_id=(select auth.uid()));
drop policy if exists "Users read own football ledger" on public.football_points_ledger;
create policy "Users read own football ledger" on public.football_points_ledger
  for select to authenticated using (user_id=(select auth.uid()));
revoke all on public.football_points_wallet from anon,authenticated;
revoke all on public.football_points_ledger from anon,authenticated;
grant select on public.football_points_wallet,public.football_points_ledger to authenticated;

create or replace function public.get_my_football_wallet()
returns bigint language plpgsql stable security definer set search_path = ''
as $
declare v_user uuid := auth.uid(); v_balance bigint;
begin
  if v_user is null then raise exception 'سجّل الدخول أولاً'; end if;
  select balance into v_balance from public.football_points_wallet where user_id=v_user;
  return coalesce(v_balance,0);
end;
$;

create or replace function public.admin_get_football_wallet_by_public_id(p_public_id bigint)
returns jsonb language plpgsql security definer set search_path = ''
as $
declare v_row record;
begin
  if auth.uid() is null or not public.is_super_admin() then raise exception 'غير مخوّل'; end if;
  select p.public_id,p.username,p.display_name,coalesce(w.balance,0) as football_points
    into v_row
    from public.profiles p
    left join public.football_points_wallet w on w.user_id=p.id
    where p.public_id=p_public_id;
  if not found then raise exception 'لا يوجد حساب بهذا الـ ID'; end if;
  return jsonb_build_object('public_id',v_row.public_id,'username',v_row.username,
    'display_name',v_row.display_name,'football_points',v_row.football_points);
end;
$;

create or replace function public.admin_adjust_football_wallet_by_public_id(
  p_public_id bigint,p_amount bigint,p_action text,p_note text default ''
)
returns bigint language plpgsql security definer set search_path = ''
as $
declare
  v_admin uuid := auth.uid();
  v_user uuid;
  v_delta bigint;
  v_balance bigint;
begin
  if v_admin is null or not public.is_super_admin() then raise exception 'غير مخوّل'; end if;
  if p_amount not in (5000,10000,15000,20000,25000,30000,35000,40000,45000,50000) then
    raise exception 'المبلغ يجب أن يكون من فئات 5,000 إلى 50,000 فقط';
  end if;
  if p_action not in ('add','withdraw') then raise exception 'نوع العملية غير صحيح'; end if;
  select id into v_user from public.profiles where public_id=p_public_id;
  if v_user is null then raise exception 'لا يوجد حساب بهذا الـ ID'; end if;
  v_delta := case when p_action='add' then p_amount else -p_amount end;
  insert into public.football_points_wallet(user_id,balance)
    values(v_user,0) on conflict(user_id) do nothing;
  update public.football_points_wallet
    set balance=balance+v_delta,updated_at=now()
    where user_id=v_user and balance+v_delta>=0
    returning balance into v_balance;
  if v_balance is null then raise exception 'رصيد محفظة كرة القدم غير كافٍ للسحب'; end if;
  insert into public.football_points_ledger(user_id,delta,reason,actor_admin_id)
    values(v_user,v_delta,coalesce(nullif(trim(p_note),''),'تعديل محفظة كرة القدم من المدير'),v_admin);
  return v_balance;
end;
$;


alter table public.football_prediction_rounds enable row level security;
alter table public.football_prediction_teams enable row level security;
alter table public.football_prediction_tickets enable row level security;
alter table public.football_prediction_ticket_picks enable row level security;

drop policy if exists "Users read own football prediction tickets" on public.football_prediction_tickets;
create policy "Users read own football prediction tickets"
  on public.football_prediction_tickets for select to authenticated
  using (user_id = (select auth.uid()));
drop policy if exists "Users read picks on own football tickets" on public.football_prediction_ticket_picks;
create policy "Users read picks on own football tickets"
  on public.football_prediction_ticket_picks for select to authenticated
  using (exists (
    select 1 from public.football_prediction_tickets t
    where t.id = ticket_id and t.user_id = (select auth.uid())
  ));

revoke all on public.football_prediction_rounds from anon, authenticated;
revoke all on public.football_prediction_teams from anon, authenticated;
revoke all on public.football_prediction_tickets from anon, authenticated;
revoke all on public.football_prediction_ticket_picks from anon, authenticated;
grant select on public.football_prediction_tickets, public.football_prediction_ticket_picks to authenticated;

create or replace function public.get_active_football_prediction_round()
returns jsonb language plpgsql stable security definer set search_path = ''
as $$
declare v_round public.football_prediction_rounds%rowtype; v_result jsonb;
begin
  if auth.uid() is null then raise exception 'سجّل الدخول أولاً'; end if;
  select * into v_round from public.football_prediction_rounds
    where status='open' order by round_date desc limit 1;
  if not found then return jsonb_build_object('round',null,'teams','[]'::jsonb); end if;
  select jsonb_agg(jsonb_build_object(
    'id',t.id,'name',t.name,'logo_url',t.logo_url,'sort_order',t.sort_order,'result',t.result
  ) order by t.sort_order) into v_result
  from public.football_prediction_teams t where t.round_id=v_round.id;
  return jsonb_build_object(
    'round',jsonb_build_object('id',v_round.id,'round_date',v_round.round_date,
      'title',v_round.title,'entry_fee',v_round.entry_fee,'prize_amount',v_round.prize_amount,
      'required_picks',v_round.required_picks,'status',v_round.status,
      'picks_open',v_round.picks_closed_at is null),
    'teams',coalesce(v_result,'[]'::jsonb)
  );
end;
$$;

create or replace function public.get_my_football_prediction_tickets()
returns jsonb language plpgsql stable security definer set search_path = ''
as $$
declare v_result jsonb;
begin
  if auth.uid() is null then raise exception 'سجّل الدخول أولاً'; end if;
  select jsonb_agg(jsonb_build_object(
    'id',t.id,'receipt_code',t.receipt_code,'status',t.status,
    'entry_fee',t.entry_fee,'prize_amount',t.prize_amount,'created_at',t.created_at,
    'round_title',r.title,'round_date',r.round_date,
    'picks',(select coalesce(jsonb_agg(jsonb_build_object(
       'id',team.id,'name',team.name,'logo_url',team.logo_url,'result',team.result
     ) order by team.sort_order),'[]'::jsonb)
     from public.football_prediction_ticket_picks p
     join public.football_prediction_teams team on team.id=p.team_id
     where p.ticket_id=t.id)
  ) order by t.created_at desc) into v_result
  from public.football_prediction_tickets t
  join public.football_prediction_rounds r on r.id=t.round_id
  where t.user_id=auth.uid();
  return coalesce(v_result,'[]'::jsonb);
end;
$$;

create or replace function public.submit_football_prediction(p_team_ids uuid[])
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare
  v_user uuid := auth.uid();
  v_round public.football_prediction_rounds%rowtype;
  v_balance bigint;
  v_ticket uuid;
  v_code text;
  v_count integer;
begin
  if v_user is null then raise exception 'سجّل الدخول أولاً'; end if;
  if coalesce(array_length(p_team_ids,1),0) <> 5 then
    raise exception 'يجب اختيار خمسة فرق بالضبط';
  end if;
  select count(distinct x) into v_count from unnest(p_team_ids) as x;
  if v_count <> 5 then raise exception 'لا يمكن اختيار الفريق نفسه أكثر من مرة'; end if;

  select * into v_round from public.football_prediction_rounds
   where status='open' order by round_date desc limit 1 for update;
  if not found then raise exception 'لا توجد مسابقة مفتوحة حالياً'; end if;
  if v_round.picks_closed_at is not null then raise exception 'انتهى وقت التوقعات لهذه الجولة'; end if;
  if exists (select 1 from public.football_prediction_tickets
      where round_id=v_round.id and user_id=v_user) then
    raise exception 'لديك وصل مسجل لهذه المسابقة بالفعل';
  end if;
  select count(*) into v_count from public.football_prediction_teams
    where round_id=v_round.id and id=any(p_team_ids) and result='pending';
  if v_count <> 5 then raise exception 'بعض الفرق غير متاحة للاختيار'; end if;

  insert into public.football_points_wallet(user_id,balance)
    values(v_user,0) on conflict(user_id) do nothing;
  select balance into v_balance from public.football_points_wallet
    where user_id=v_user for update;
  if v_balance < v_round.entry_fee then raise exception 'رصيد محفظة كرة القدم غير كافٍ'; end if;
  update public.football_points_wallet set balance=balance-v_round.entry_fee,updated_at=now()
    where user_id=v_user returning balance into v_balance;
  insert into public.football_points_ledger(user_id,delta,reason)
    values(v_user,-v_round.entry_fee,'رسوم وصل توقعات كرة القدم');

  v_code := 'FT-' || to_char(timezone('Asia/Baghdad',now())::date,'YYYYMMDD') || '-' ||
    upper(substr(replace(gen_random_uuid()::text,'-',''),1,8));
  insert into public.football_prediction_tickets(round_id,user_id,receipt_code,entry_fee,prize_amount)
    values(v_round.id,v_user,v_code,v_round.entry_fee,v_round.prize_amount)
    returning id into v_ticket;
  insert into public.football_prediction_ticket_picks(ticket_id,team_id)
    select v_ticket,x from unnest(p_team_ids) as x;

  insert into public.notifications(recipient_id,kind,title,body,reference_id)
    values(v_user,'football_ticket_received','تم استلام وصل توقعاتك',
      'وصل رقم '||v_code||'. اخترت خمسة فرق، ورسوم المشاركة 5,000 فيشة. الجائزة عند صحة التوقعات الخمسة: 25,000 فيشة.',
      v_ticket);
  return jsonb_build_object('ticket_id',v_ticket,'receipt_code',v_code,
    'entry_fee',v_round.entry_fee,'prize_amount',v_round.prize_amount,'balance',v_balance);
end;
$$;

create or replace function public.admin_create_football_prediction_round(p_title text,p_teams jsonb)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare
  v_admin uuid := auth.uid();
  v_round uuid;
  v_item jsonb;
  v_index integer := 0;
  v_date date := timezone('Asia/Baghdad', now())::date;
begin
  if v_admin is null or not public.is_super_admin() then raise exception 'غير مخوّل لإدارة المسابقة'; end if;
  if p_title is null or char_length(trim(p_title)) not between 3 and 100 then
    raise exception 'عنوان المسابقة غير صحيح';
  end if;
  if jsonb_typeof(p_teams) is distinct from 'array' then
    raise exception 'يجب إدخال قائمة من 20 فريقاً';
  end if;
  if jsonb_array_length(p_teams) <> 20 then
    raise exception 'يجب إدخال 20 فريقاً بالضبط';
  end if;
  if exists(select 1 from public.football_prediction_rounds where status='open') then
    raise exception 'أكمل نتائج المسابقة المفتوحة قبل إنشاء مسابقة جديدة';
  end if;
  if exists(select 1 from public.football_prediction_rounds where round_date=v_date) then
    raise exception 'تم إنشاء مسابقة لهذا اليوم بالفعل';
  end if;
  if exists (
    select 1 from jsonb_array_elements(p_teams) as x(value)
    where length(trim(coalesce(x.value->>'name',''))) not between 2 and 60
  ) then raise exception 'تأكد من أسماء الفرق (2 إلى 60 حرفاً)'; end if;
  if exists (
    select lower(trim(x.value->>'name')) from jsonb_array_elements(p_teams) as x(value)
    group by 1 having count(*) > 1
  ) then raise exception 'أسماء الفرق يجب أن تكون مختلفة'; end if;
  if exists (
    select 1 from jsonb_array_elements(p_teams) as x(value)
    where nullif(trim(coalesce(x.value->>'logo_url','')),'') is not null
      and trim(x.value->>'logo_url') !~ '^https://'
  ) then raise exception 'رابط صورة الفريق يجب أن يبدأ بـ https://'; end if;

  insert into public.football_prediction_rounds(round_date,title,created_by)
    values(v_date,trim(p_title),v_admin) returning id into v_round;
  for v_item in select value from jsonb_array_elements(p_teams)
  loop
    v_index := v_index + 1;
    insert into public.football_prediction_teams(round_id,name,logo_url,sort_order)
      values(v_round,trim(v_item->>'name'),
        nullif(trim(coalesce(v_item->>'logo_url','')),''),v_index);
  end loop;
  return jsonb_build_object('round_id',v_round,'round_date',v_date,'team_count',v_index,
    'entry_fee',5000,'prize_amount',25000,'required_picks',5);
end;
$$;

create or replace function public.admin_set_football_team_result(p_team_id uuid,p_result text)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare
  v_admin uuid := auth.uid();
  v_round_id uuid;
  v_round public.football_prediction_rounds%rowtype;
  v_pending integer;
  v_picks_closed boolean;
begin
  if v_admin is null or not public.is_super_admin() then raise exception 'غير مخوّل لإدارة النتائج'; end if;
  if p_result is null or p_result not in ('pending','won','lost','draw') then raise exception 'نتيجة الفريق غير صحيحة'; end if;
  select round_id into v_round_id from public.football_prediction_teams where id=p_team_id;
  if v_round_id is null then raise exception 'الفريق غير موجود'; end if;
  select * into v_round from public.football_prediction_rounds where id=v_round_id for update;
  if v_round.status <> 'open' then raise exception 'هذه المسابقة أُغلقت نتائجها'; end if;
  update public.football_prediction_teams set result=p_result where id=p_team_id;
  if p_result <> 'pending' then
    update public.football_prediction_rounds set picks_closed_at=coalesce(picks_closed_at,now()) where id=v_round_id;
  end if;
  select count(*) into v_pending from public.football_prediction_teams where round_id=v_round_id and result='pending';
  select picks_closed_at is not null into v_picks_closed from public.football_prediction_rounds where id=v_round_id;
  return jsonb_build_object('picks_closed',coalesce(v_picks_closed,false),
    'pending_teams',v_pending,'ready_to_finalize',v_pending=0);
end;
$$;

create or replace function public.admin_finalize_football_prediction_round()
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare
  v_admin uuid := auth.uid();
  v_round public.football_prediction_rounds%rowtype;
  v_pending integer;
  v_ticket record;
  v_won boolean;
  v_balance bigint;
  v_settled integer := 0;
begin
  if v_admin is null or not public.is_super_admin() then raise exception 'غير مخوّل لاعتماد النتائج'; end if;
  select * into v_round from public.football_prediction_rounds
    where status='open' order by round_date desc limit 1 for update;
  if not found then raise exception 'لا توجد جولة مفتوحة للاعتماد'; end if;
  if v_round.picks_closed_at is null then raise exception 'أغلق باب التوقعات أولاً'; end if;
  select count(*) into v_pending from public.football_prediction_teams
    where round_id=v_round.id and result='pending';
  if v_pending <> 0 then raise exception 'لا يمكن اعتماد الجولة قبل تسجيل نتائج الفرق العشرين'; end if;
  update public.football_prediction_rounds set status='settled',settled_at=now() where id=v_round.id;
  for v_ticket in
    select t.id,t.user_id,t.receipt_code,t.prize_amount
    from public.football_prediction_tickets t
    where t.round_id=v_round.id and t.status='pending'
    for update
  loop
    select count(*)=5 and bool_and(team.result='won') into v_won
    from public.football_prediction_ticket_picks p
    join public.football_prediction_teams team on team.id=p.team_id
    where p.ticket_id=v_ticket.id;
    if coalesce(v_won,false) then
      update public.football_prediction_tickets set status='won',settled_at=now() where id=v_ticket.id;
      insert into public.football_points_wallet(user_id,balance) values(v_ticket.user_id,0) on conflict(user_id) do nothing;
      update public.football_points_wallet set balance=balance+v_ticket.prize_amount,updated_at=now()
        where user_id=v_ticket.user_id returning balance into v_balance;
      insert into public.football_points_ledger(user_id,delta,reason,ticket_id)
        values(v_ticket.user_id,v_ticket.prize_amount,'جائزة وصل كرة القدم الفائز',v_ticket.id);
      insert into public.notifications(recipient_id,kind,title,body,reference_id)
        values(v_ticket.user_id,'football_ticket_result','مبروك! فاز وصل التوقعات',
          'وصل '||v_ticket.receipt_code||' فائز. تمت إضافة 25,000 فيشة إلى محفظة كرة القدم.',v_ticket.id);
    else
      update public.football_prediction_tickets set status='lost',settled_at=now() where id=v_ticket.id;
      insert into public.notifications(recipient_id,kind,title,body,reference_id)
        values(v_ticket.user_id,'football_ticket_result','نتيجة وصل التوقعات',
          'انتهى وصل '||v_ticket.receipt_code||' بخسارة. حظاً أوفر في المسابقة القادمة.',v_ticket.id);
    end if;
    v_settled := v_settled + 1;
  end loop;
  return jsonb_build_object('round_settled',true,'tickets_settled',v_settled);
end;
$$;
create or replace function public.admin_get_football_prediction_round()
returns jsonb language plpgsql stable security definer set search_path = ''
as $$
declare v_round public.football_prediction_rounds%rowtype;
  v_teams jsonb; v_tickets jsonb;
begin
  if auth.uid() is null or not public.is_super_admin() then raise exception 'غير مخوّل'; end if;
  select * into v_round from public.football_prediction_rounds
    order by round_date desc,created_at desc limit 1;
  if not found then return jsonb_build_object('round',null,'teams','[]'::jsonb,'tickets','[]'::jsonb); end if;
  select coalesce(jsonb_agg(jsonb_build_object(
    'id',t.id,'name',t.name,'logo_url',t.logo_url,'sort_order',t.sort_order,'result',t.result
  ) order by t.sort_order),'[]'::jsonb) into v_teams
  from public.football_prediction_teams t where t.round_id=v_round.id;
  select coalesce(jsonb_agg(jsonb_build_object(
    'id',tk.id,'user_id',tk.user_id,'receipt_code',tk.receipt_code,'status',tk.status,
    'created_at',tk.created_at,'display_name',coalesce(p.display_name,p.username,'مستخدم'),
    'public_id',p.public_id
  ) order by tk.created_at desc),'[]'::jsonb) into v_tickets
  from public.football_prediction_tickets tk
  join public.profiles p on p.id=tk.user_id
  where tk.round_id=v_round.id;
  return jsonb_build_object(
    'round',jsonb_build_object('id',v_round.id,'round_date',v_round.round_date,
      'title',v_round.title,'entry_fee',v_round.entry_fee,'prize_amount',v_round.prize_amount,
      'required_picks',v_round.required_picks,'status',v_round.status,
      'picks_open',v_round.picks_closed_at is null),
    'teams',v_teams,'tickets',v_tickets
  );
end;
$$;

create or replace function public.admin_close_football_prediction_picks()
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare v_admin uuid := auth.uid(); v_round_id uuid;
begin
  if v_admin is null or not public.is_super_admin() then raise exception 'غير مخوّل لإدارة المسابقة'; end if;
  select id into v_round_id from public.football_prediction_rounds
    where status='open' order by round_date desc limit 1 for update;
  if v_round_id is null then raise exception 'لا توجد جولة مفتوحة'; end if;
  update public.football_prediction_rounds
    set picks_closed_at=coalesce(picks_closed_at,now())
    where id=v_round_id;
  return jsonb_build_object('closed',true,'round_id',v_round_id);
end;
$$;

revoke all on function public.get_active_football_prediction_round() from public,anon;
revoke all on function public.get_my_football_prediction_tickets() from public,anon;
revoke all on function public.submit_football_prediction(uuid[]) from public,anon;
revoke all on function public.admin_create_football_prediction_round(text,jsonb) from public,anon;
revoke all on function public.admin_set_football_team_result(uuid,text) from public,anon;
revoke all on function public.admin_get_football_prediction_round() from public,anon;
revoke all on function public.admin_close_football_prediction_picks() from public,anon;
revoke all on function public.admin_finalize_football_prediction_round() from public,anon;
revoke all on function public.get_my_football_wallet() from public,anon;
revoke all on function public.admin_get_football_wallet_by_public_id(bigint) from public,anon;
revoke all on function public.admin_adjust_football_wallet_by_public_id(bigint,bigint,text,text) from public,anon;
grant execute on function public.get_active_football_prediction_round() to authenticated;
grant execute on function public.get_my_football_prediction_tickets() to authenticated;
grant execute on function public.submit_football_prediction(uuid[]) to authenticated;
grant execute on function public.admin_create_football_prediction_round(text,jsonb) to authenticated;
grant execute on function public.admin_set_football_team_result(uuid,text) to authenticated;
grant execute on function public.admin_get_football_prediction_round() to authenticated;
grant execute on function public.admin_close_football_prediction_picks() to authenticated;
grant execute on function public.admin_finalize_football_prediction_round() to authenticated;
grant execute on function public.get_my_football_wallet() to authenticated;
grant execute on function public.admin_get_football_wallet_by_public_id(bigint) to authenticated;
grant execute on function public.admin_adjust_football_wallet_by_public_id(bigint,bigint,text,text) to authenticated;

notify pgrst, 'reload schema';
