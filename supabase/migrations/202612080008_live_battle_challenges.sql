-- Live battle challenges between two active broadcasters.
create table if not exists public.live_battles (
  id uuid primary key default gen_random_uuid(),
  challenger_room_key text not null references public.live_rooms(room_key) on delete cascade,
  opponent_room_key text not null references public.live_rooms(room_key) on delete cascade,
  challenger_id uuid not null references auth.users(id) on delete cascade,
  opponent_id uuid not null references auth.users(id) on delete cascade,
  status text not null default 'pending'
    check (status in ('pending','active','completed','declined','expired','cancelled')),
  created_at timestamptz not null default now(),
  invite_expires_at timestamptz not null default now() + interval '45 seconds',
  started_at timestamptz,
  ends_at timestamptz,
  updated_at timestamptz not null default now(),
  winner_id uuid references auth.users(id) on delete set null,
  check (challenger_room_key <> opponent_room_key),
  check (challenger_id <> opponent_id)
);

create index if not exists live_battles_challenger_recent_idx
  on public.live_battles(challenger_room_key, created_at desc);
create index if not exists live_battles_opponent_recent_idx
  on public.live_battles(opponent_room_key, created_at desc);
create index if not exists live_battles_status_deadline_idx
  on public.live_battles(status, ends_at);

alter table public.live_battles enable row level security;
drop policy if exists "Battle participants can view their live battle" on public.live_battles;
create policy "Battle participants can view their live battle"
  on public.live_battles for select to authenticated
  using (auth.uid() = challenger_id or auth.uid() = opponent_id);

create or replace function public.live_battle_room_score(
  p_room_key text, p_owner_id uuid, p_started_at timestamptz, p_ends_at timestamptz
) returns bigint
language sql stable security definer set search_path = ''
as $$
  select coalesce(sum(
    coalesce(abs(spend.amount), t.quantity::bigint * coalesce(g.coin_cost, 0)::bigint)
  ), 0)::bigint
  from public.live_gift_transactions t
  join public.live_rooms r on r.id = t.room_id
  join public.live_gift_catalog g on g.gift_key = t.gift_key
  left join public.coin_ledger spend
    on spend.reference_id = t.id and spend.transaction_type = 'gift_spend'
  where r.room_key = p_room_key
    and r.owner_id = p_owner_id
    and t.receiver_id = p_owner_id
    and t.created_at >= p_started_at
    and t.created_at <= coalesce(p_ends_at, now());
$$;

create or replace function public.create_live_battle_invite(
  p_my_room_key text, p_opponent_room_key text
) returns uuid
language plpgsql security definer set search_path = ''
as $$
declare
  v_user uuid := auth.uid();
  v_my_owner uuid;
  v_opponent_owner uuid;
  v_battle_id uuid;
begin
  if v_user is null then raise exception 'Authentication required'; end if;
  if p_my_room_key is null or p_opponent_room_key is null or p_my_room_key = p_opponent_room_key then
    raise exception 'اختَر بثاً آخر للتحدي';
  end if;

  select owner_id into v_my_owner from public.live_rooms
    where room_key = p_my_room_key and is_live = true for update;
  if v_my_owner is null or v_my_owner <> v_user then
    raise exception 'لازم تكون صاحب البث حتى ترسل تحدياً';
  end if;

  select owner_id into v_opponent_owner from public.live_rooms
    where room_key = p_opponent_room_key and is_live = true for update;
  if v_opponent_owner is null then raise exception 'هذا البث انتهى أو لم يعد متاحاً'; end if;
  if v_opponent_owner = v_user then raise exception 'ما تگدر تتحدى نفسك'; end if;

  perform pg_advisory_xact_lock(hashtextextended(
    least(v_my_owner::text, v_opponent_owner::text) || ':' ||
    greatest(v_my_owner::text, v_opponent_owner::text), 0
  ));

  if exists (
    select 1 from public.live_battles b
    where b.status in ('pending','active')
      and (b.challenger_room_key in (p_my_room_key,p_opponent_room_key)
        or b.opponent_room_key in (p_my_room_key,p_opponent_room_key))
  ) then
    raise exception 'أحد البثين لديه تحدٍ جارٍ بالفعل';
  end if;

  insert into public.live_battles (
    challenger_room_key, opponent_room_key, challenger_id, opponent_id
  ) values (p_my_room_key, p_opponent_room_key, v_user, v_opponent_owner)
  returning id into v_battle_id;

  return v_battle_id;
end;
$$;

create or replace function public.respond_live_battle_invite(
  p_battle_id uuid, p_accept boolean
) returns text
language plpgsql security definer set search_path = ''
as $$
declare
  v_user uuid := auth.uid();
  v_battle public.live_battles%rowtype;
begin
  if v_user is null then raise exception 'Authentication required'; end if;
  select * into v_battle from public.live_battles
    where id = p_battle_id for update;
  if not found then raise exception 'دعوة التحدي غير موجودة'; end if;
  if v_battle.opponent_id <> v_user then raise exception 'هذه الدعوة ليست موجهة لحسابك'; end if;
  if v_battle.status <> 'pending' then raise exception 'تم التعامل مع هذه الدعوة مسبقاً'; end if;
  if v_battle.invite_expires_at <= now() then
    update public.live_battles set status='expired', updated_at=now() where id=p_battle_id;
    return 'expired';
  end if;

  if p_accept then
    if not exists (select 1 from public.live_rooms
      where room_key=v_battle.challenger_room_key and is_live=true)
      or not exists (select 1 from public.live_rooms
      where room_key=v_battle.opponent_room_key and is_live=true) then
      update public.live_battles set status='expired', updated_at=now() where id=p_battle_id;
      return 'expired';
    end if;
    update public.live_battles
      set status='active', started_at=now(), ends_at=now()+interval '180 seconds', updated_at=now()
      where id=p_battle_id;
    return 'active';
  end if;

  update public.live_battles set status='declined', updated_at=now() where id=p_battle_id;
  return 'declined';
end;
$$;

create or replace function public.get_live_battle_state(p_room_key text)
returns jsonb
language plpgsql security definer set search_path = ''
as $$
declare
  v_battle public.live_battles%rowtype;
  v_challenger_score bigint := 0;
  v_opponent_score bigint := 0;
  v_challenger_name text;
  v_opponent_name text;
  v_challenger_avatar text;
  v_opponent_avatar text;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if not exists (select 1 from public.live_rooms where room_key=p_room_key and is_live=true) then
    return null;
  end if;

  update public.live_battles
    set status='expired', updated_at=now()
    where status='pending' and invite_expires_at <= now()
      and (challenger_room_key=p_room_key or opponent_room_key=p_room_key);

  for v_battle in
    select * from public.live_battles b
    where b.status='active' and b.ends_at <= now()
      and (b.challenger_room_key=p_room_key or b.opponent_room_key=p_room_key)
    for update
  loop
    v_challenger_score := public.live_battle_room_score(
      v_battle.challenger_room_key, v_battle.challenger_id, v_battle.started_at, v_battle.ends_at);
    v_opponent_score := public.live_battle_room_score(
      v_battle.opponent_room_key, v_battle.opponent_id, v_battle.started_at, v_battle.ends_at);
    update public.live_battles set status='completed',
      winner_id=case when v_challenger_score > v_opponent_score then v_battle.challenger_id
        when v_opponent_score > v_challenger_score then v_battle.opponent_id else null end,
      updated_at=now()
      where id=v_battle.id;
  end loop;

  select * into v_battle
  from public.live_battles b
  where (b.challenger_room_key=p_room_key or b.opponent_room_key=p_room_key)
    and (b.status in ('pending','active') or (b.status='completed' and b.updated_at > now()-interval '30 seconds'))
  order by b.created_at desc limit 1;

  if not found then return null; end if;

  select coalesce(nullif(p.display_name,''), nullif(p.username,''), 'مستخدم'), p.avatar_url
    into v_challenger_name, v_challenger_avatar
    from public.profiles p where p.id=v_battle.challenger_id;
  select coalesce(nullif(p.display_name,''), nullif(p.username,''), 'مستخدم'), p.avatar_url
    into v_opponent_name, v_opponent_avatar
    from public.profiles p where p.id=v_battle.opponent_id;

  if v_battle.started_at is not null then
    v_challenger_score := public.live_battle_room_score(
      v_battle.challenger_room_key, v_battle.challenger_id, v_battle.started_at, v_battle.ends_at);
    v_opponent_score := public.live_battle_room_score(
      v_battle.opponent_room_key, v_battle.opponent_id, v_battle.started_at, v_battle.ends_at);
  else
    v_challenger_score := 0;
    v_opponent_score := 0;
  end if;

  return jsonb_build_object(
    'id',v_battle.id,'status',v_battle.status,
    'challenger_room_key',v_battle.challenger_room_key,
    'opponent_room_key',v_battle.opponent_room_key,
    'challenger_id',v_battle.challenger_id,'opponent_id',v_battle.opponent_id,
    'challenger_name',v_challenger_name,'challenger_avatar',v_challenger_avatar,
    'opponent_name',v_opponent_name,'opponent_avatar',v_opponent_avatar,
    'challenger_score',v_challenger_score,'opponent_score',v_opponent_score,
    'started_at',v_battle.started_at,'ends_at',v_battle.ends_at,
    'remaining_seconds',case when v_battle.ends_at is null then 0
      else greatest(0,ceil(extract(epoch from (v_battle.ends_at-now())))::integer) end,
    'invite_remaining_seconds',greatest(0,ceil(extract(epoch from (v_battle.invite_expires_at-now())))::integer),
    'winner_id',v_battle.winner_id
  );
end;
$$;

revoke all on function public.live_battle_room_score(text,uuid,timestamptz,timestamptz) from public, anon, authenticated;
revoke all on function public.create_live_battle_invite(text,text) from public, anon;
revoke all on function public.respond_live_battle_invite(uuid,boolean) from public, anon;
revoke all on function public.get_live_battle_state(text) from public, anon;
grant execute on function public.create_live_battle_invite(text,text) to authenticated;
grant execute on function public.respond_live_battle_invite(uuid,boolean) to authenticated;
grant execute on function public.get_live_battle_state(text) to authenticated;
