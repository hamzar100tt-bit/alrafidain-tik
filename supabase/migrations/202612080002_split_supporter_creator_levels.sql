
-- Split lifetime donor and host progress. The existing gift RPC credits hosts 60%
-- and the platform 40%; each level advances only by its matching ledger amount.
alter table public.profiles
  add column if not exists received_support_points bigint not null default 0,
  add column if not exists creator_level integer not null default 1;

update public.profiles p
set support_points = greatest(coalesce(p.support_points, 0), coalesce((
      select sum(abs(l.amount))::bigint from public.coin_ledger l
      where l.user_id = p.id and l.transaction_type = 'gift_spend'
    ), 0)),
    received_support_points = greatest(coalesce(p.received_support_points, 0), coalesce((
      select sum(l.amount)::bigint from public.coin_ledger l
      where l.user_id = p.id and l.transaction_type = 'gift_receive' and l.amount > 0
    ), 0));

create or replace function public.refresh_account_level(p_user_id uuid)
returns void language plpgsql security definer set search_path = '' as $$
declare
  v_is_admin boolean;
  v_support_points bigint;
  v_received_points bigint;
begin
  select exists(select 1 from public.admin_roles r where r.user_id = p_user_id) into v_is_admin;
  select coalesce(p.support_points, 0), coalesce(p.received_support_points, 0)
    into v_support_points, v_received_points
  from public.profiles p where p.id = p_user_id;
  if not found then return; end if;
  update public.profiles
  set level_points = v_support_points,
      account_level = case when v_is_admin then 90 else least(40, 1 + floor((v_support_points::numeric * 39) / 1000000)::integer) end,
      creator_level = case when v_is_admin then 90 else least(40, 1 + floor((v_received_points::numeric * 39) / 1000000)::integer) end
  where id = p_user_id;
end;
$$;

create or replace function public.apply_received_gift_level_points()
returns trigger language plpgsql set search_path = '' as $$
begin
  if new.transaction_type = 'gift_receive' and new.amount > 0 then
    update public.profiles
    set received_support_points = coalesce(received_support_points, 0) + new.amount
    where id = new.user_id;
    perform public.refresh_account_level(new.user_id);
  end if;
  return new;
end;
$$;

drop trigger if exists coin_ledger_received_gift_level on public.coin_ledger;
create trigger coin_ledger_received_gift_level
after insert on public.coin_ledger
for each row execute function public.apply_received_gift_level_points();

update public.profiles p
set level_points = coalesce(p.support_points, 0),
    account_level = case when exists(select 1 from public.admin_roles r where r.user_id = p.id) then 90
      else least(40, 1 + floor((coalesce(p.support_points, 0)::numeric * 39) / 1000000)::integer) end,
    creator_level = case when exists(select 1 from public.admin_roles r where r.user_id = p.id) then 90
      else least(40, 1 + floor((coalesce(p.received_support_points, 0)::numeric * 39) / 1000000)::integer) end;

create or replace function public.get_live_gift_room_stats(p_room_key text)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare
  v_user_id uuid := auth.uid();
  v_room_id uuid;
  v_stats jsonb;
begin
  if v_user_id is null then raise exception 'Authentication required'; end if;
  select r.id into v_room_id from public.live_rooms r
  where r.room_key = p_room_key and r.is_live = true limit 1;
  if v_room_id is null then
    return jsonb_build_object('total_diamonds', 0, 'gift_count', 0, 'gift_units', 0,
      'supporter_count', 0, 'my_sent_diamonds', 0, 'my_received_diamonds', 0,
      'my_sent_gift_count', 0, 'my_received_gift_count', 0, 'top_supporters', '[]'::jsonb);
  end if;
  with gift_rows as (
    select t.sender_id, t.receiver_id, t.quantity,
      coalesce(abs(spend.amount), t.quantity::bigint * coalesce(g.coin_cost, 0)::bigint)::bigint as total_cost
    from public.live_gift_transactions t
    join public.live_gift_catalog g on g.gift_key = t.gift_key
    left join public.coin_ledger spend on spend.reference_id = t.id and spend.transaction_type = 'gift_spend'
    where t.room_id = v_room_id
  ),
  room_totals as (
    select coalesce(sum(total_cost), 0)::bigint as total_diamonds, count(*)::bigint as gift_count,
      coalesce(sum(quantity), 0)::bigint as gift_units, count(distinct sender_id)::bigint as supporter_count
    from gift_rows
  ),
  personal_totals as (
    select coalesce(sum(total_cost) filter(where sender_id = v_user_id), 0)::bigint as my_sent_diamonds,
      coalesce(sum(total_cost) filter(where receiver_id = v_user_id), 0)::bigint as my_received_diamonds,
      count(*) filter(where sender_id = v_user_id)::bigint as my_sent_gift_count,
      count(*) filter(where receiver_id = v_user_id)::bigint as my_received_gift_count
    from gift_rows
  ),
  top_supporters as (
    select gr.sender_id,
      coalesce(max(nullif(p.display_name, '')), max(nullif(p.username, '')), 'مستخدم') as display_name,
      max(p.avatar_url) as avatar_url, coalesce(max(p.account_level), 1)::integer as account_level,
      sum(gr.total_cost)::bigint as diamonds, count(*)::bigint as gift_count
    from gift_rows gr left join public.profiles p on p.id = gr.sender_id
    group by gr.sender_id order by diamonds desc, gift_count desc limit 3
  )
  select jsonb_build_object(
    'total_diamonds', (select total_diamonds from room_totals),
    'gift_count', (select gift_count from room_totals),
    'gift_units', (select gift_units from room_totals),
    'supporter_count', (select supporter_count from room_totals),
    'my_sent_diamonds', (select my_sent_diamonds from personal_totals),
    'my_received_diamonds', (select my_received_diamonds from personal_totals),
    'my_sent_gift_count', (select my_sent_gift_count from personal_totals),
    'my_received_gift_count', (select my_received_gift_count from personal_totals),
    'top_supporters', coalesce((select jsonb_agg(jsonb_build_object(
      'user_id', sender_id, 'display_name', display_name, 'avatar_url', avatar_url,
      'diamonds', diamonds, 'gift_count', gift_count, 'account_level', account_level
    ) order by diamonds desc, gift_count desc) from top_supporters), '[]'::jsonb)
  ) into v_stats;
  return v_stats;
end;
$$;
revoke all on function public.get_live_gift_room_stats(text) from public, anon;
grant execute on function public.get_live_gift_room_stats(text) to authenticated;

drop function if exists public.get_live_gift_events(text, timestamptz);
create function public.get_live_gift_events(p_room_key text, p_since timestamptz default now() - interval '10 seconds')
returns table (
  gift_id uuid, sender_id uuid, sender_name text, sender_avatar text,
  receiver_id uuid, receiver_name text, gift_key text, gift_name text,
  gift_emoji text, quantity integer, unit_cost integer, created_at timestamptz,
  sender_level integer, receiver_level integer
)
language sql security definer set search_path = '' as $$
  select t.id, t.sender_id,
    coalesce(nullif(sp.display_name, ''), nullif(sp.username, ''), 'مستخدم'),
    sp.avatar_url, t.receiver_id,
    coalesce(nullif(rp.display_name, ''), nullif(rp.username, ''), 'صاحب البث'),
    t.gift_key, coalesce(g.display_name, 'هدية'), coalesce(g.emoji, '🎁'),
    t.quantity, g.coin_cost, t.created_at,
    coalesce(sp.account_level, 1), coalesce(rp.creator_level, 1)
  from public.live_gift_transactions t
  join public.live_rooms r on r.id = t.room_id
  join public.live_gift_catalog g on g.gift_key = t.gift_key
  left join public.profiles sp on sp.id = t.sender_id
  left join public.profiles rp on rp.id = t.receiver_id
  where r.room_key = p_room_key and r.is_live = true
    and t.created_at > coalesce(p_since, now() - interval '10 seconds')
  order by t.created_at asc limit 40;
$$;
revoke all on function public.get_live_gift_events(text, timestamptz) from public, anon;
grant execute on function public.get_live_gift_events(text, timestamptz) to authenticated;
