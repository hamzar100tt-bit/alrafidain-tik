-- Reliable shared gift events for every viewer in a live room.
create or replace function public.get_live_gift_events(
  p_room_key text,
  p_since timestamptz default now() - interval '10 seconds'
)
returns table (
  gift_id uuid,
  sender_id uuid,
  sender_name text,
  sender_avatar text,
  receiver_id uuid,
  receiver_name text,
  gift_key text,
  gift_name text,
  gift_emoji text,
  quantity integer,
  unit_cost integer,
  created_at timestamptz
)
language sql
security definer
set search_path = ''
as $$
  select t.id, t.sender_id,
    coalesce(nullif(sp.display_name, ''), nullif(sp.username, ''), 'مستخدم'),
    sp.avatar_url, t.receiver_id,
    coalesce(nullif(rp.display_name, ''), nullif(rp.username, ''), 'صاحب البث'),
    t.gift_key, coalesce(g.display_name, 'هدية'), coalesce(g.emoji, '🎁'),
    t.quantity, g.coin_cost, t.created_at
  from public.live_gift_transactions t
  join public.live_rooms r on r.id = t.room_id
  join public.live_gift_catalog g on g.gift_key = t.gift_key
  left join public.profiles sp on sp.id = t.sender_id
  left join public.profiles rp on rp.id = t.receiver_id
  where r.room_key = p_room_key and r.is_live = true
    and t.created_at > coalesce(p_since, now() - interval '10 seconds')
  order by t.created_at asc
  limit 40;
$$;
revoke all on function public.get_live_gift_events(text, timestamptz) from public;
grant execute on function public.get_live_gift_events(text, timestamptz) to authenticated;

update public.live_gift_catalog
set coin_cost = case gift_key
  when 'golden_lion' then 3000 when 'phoenix' then 6500 when 'galaxy' then 9000
  else coin_cost end
where gift_key in ('golden_lion','phoenix','galaxy');

insert into public.live_gift_catalog (gift_key, display_name, emoji, enabled, coin_cost) values
  ('coffee_cup','فنجان قهوة','☕',true,50),
  ('eagle','النسر الذهبي','🦅',true,200),
  ('bouquet','باقة ورد','💐',true,300)
on conflict (gift_key) do update set
  display_name=excluded.display_name, emoji=excluded.emoji,
  enabled=true, coin_cost=excluded.coin_cost;
