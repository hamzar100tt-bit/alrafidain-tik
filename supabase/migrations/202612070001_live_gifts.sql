-- Live gift catalog, event history, realtime stream and secure send RPC.
create extension if not exists pgcrypto;

create table if not exists public.live_gift_catalog (
  code text primary key,
  name text not null,
  emoji text not null,
  points integer not null check (points > 0),
  category text not null check (category in ('cute','animals','royal','legendary')),
  sort_order integer not null default 0,
  active boolean not null default true
);

insert into public.live_gift_catalog (code,name,emoji,points,category,sort_order) values
  ('rose','وردة','🌹',1,'cute',1),
  ('heart','قلب','❤️',5,'cute',2),
  ('coffee','قهوة','☕',9,'cute',3),
  ('balloon','بالون','🎈',15,'cute',4),
  ('star','نجمة','⭐',25,'cute',5),
  ('teddy','دب لطيف','🧸',35,'cute',6),
  ('bouquet','باقة ورد','💐',55,'cute',7),
  ('giraffe','زرافة','🦒',88,'animals',8),
  ('horse','حصان','🐎',120,'animals',9),
  ('tiger','نمر','🐅',288,'animals',10),
  ('lion','أسد','🦁',188,'animals',11),
  ('eagle','نسر','🦅',588,'royal',12),
  ('crown','تاج ملكي','👑',388,'royal',13),
  ('golden_lion','الأسد الذهبي','🦁',1888,'royal',14),
  ('dragon','تنين أسطوري','🐉',888,'legendary',15),
  ('castle','قلعة الملوك','🏰',1288,'legendary',16),
  ('galaxy','المجرة','🌌',3888,'legendary',17),
  ('rocket','الصاروخ','🚀',5888,'legendary',18)
on conflict (code) do update set
  name = excluded.name,
  emoji = excluded.emoji,
  points = excluded.points,
  category = excluded.category,
  sort_order = excluded.sort_order,
  active = true;

alter table public.live_gift_catalog enable row level security;
drop policy if exists "Active live gift catalog is publicly readable" on public.live_gift_catalog;
create policy "Active live gift catalog is publicly readable"
  on public.live_gift_catalog for select to anon, authenticated using (active = true);
revoke all on public.live_gift_catalog from public, anon, authenticated;
grant select on public.live_gift_catalog to anon, authenticated;

create table if not exists public.live_gift_events (
  id uuid primary key default gen_random_uuid(),
  room_id uuid not null references public.live_rooms(id) on delete cascade,
  sender_id uuid not null references auth.users(id) on delete cascade,
  recipient_id uuid not null references auth.users(id) on delete cascade,
  sender_name text not null,
  sender_avatar_url text,
  gift_code text not null references public.live_gift_catalog(code),
  gift_name text not null,
  gift_emoji text not null,
  points integer not null check (points > 0),
  created_at timestamptz not null default now()
);

create index if not exists live_gift_events_room_created_idx
  on public.live_gift_events(room_id, created_at desc);
create index if not exists live_gift_events_room_sender_idx
  on public.live_gift_events(room_id, sender_id);

alter table public.live_gift_events enable row level security;
drop policy if exists "Live gift events are publicly readable" on public.live_gift_events;
create policy "Live gift events are publicly readable"
  on public.live_gift_events for select to anon, authenticated using (true);

revoke all on public.live_gift_events from public, anon, authenticated;
grant select on public.live_gift_events to anon, authenticated;

alter table public.live_gift_events replica identity full;

do $$
begin
  if exists (select 1 from pg_publication where pubname = 'supabase_realtime')
     and not exists (
       select 1 from pg_publication_tables
       where pubname = 'supabase_realtime'
         and schemaname = 'public'
         and tablename = 'live_gift_events'
     ) then
    alter publication supabase_realtime add table public.live_gift_events;
  end if;
end;
$$;

create or replace function public.send_live_gift(p_room_key text, p_gift_code text)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_user_id uuid := auth.uid();
  v_room public.live_rooms%rowtype;
  v_gift public.live_gift_catalog%rowtype;
  v_profile public.profiles%rowtype;
  v_event public.live_gift_events%rowtype;
begin
  if v_user_id is null then
    raise exception using errcode = '28000', message = 'سجّل الدخول أولاً حتى ترسل هدية.';
  end if;

  if p_room_key is null or char_length(btrim(p_room_key)) < 3 or char_length(btrim(p_room_key)) > 60 then
    raise exception using errcode = '22023', message = 'اسم غرفة البث غير صالح.';
  end if;

  select * into v_room
  from public.live_rooms
  where room_key = btrim(p_room_key) and is_live = true
  limit 1
  for share;

  if not found then
    raise exception using errcode = 'P0002', message = 'غرفة البث غير موجودة أو انتهى البث.';
  end if;

  select * into v_gift
  from public.live_gift_catalog
  where code = p_gift_code and active = true;

  if not found then
    raise exception using errcode = '22023', message = 'هذه الهدية غير متاحة حالياً.';
  end if;

  if exists (
    select 1 from public.live_gift_events
    where room_id = v_room.id
      and sender_id = v_user_id
      and created_at > now() - interval '700 milliseconds'
  ) then
    raise exception using errcode = 'P0001', message = 'انتظر لحظة قصيرة قبل إرسال هدية ثانية.';
  end if;

  select * into v_profile
  from public.profiles
  where id = v_user_id;

  insert into public.live_gift_events (
    room_id, sender_id, recipient_id, sender_name, sender_avatar_url,
    gift_code, gift_name, gift_emoji, points
  ) values (
    v_room.id,
    v_user_id,
    v_room.owner_id,
    coalesce(nullif(v_profile.display_name, ''), nullif(v_profile.username, ''), 'مستخدم'),
    v_profile.avatar_url,
    v_gift.code,
    v_gift.name,
    v_gift.emoji,
    v_gift.points
  )
  returning * into v_event;

  return jsonb_build_object(
    'id', v_event.id,
    'room_id', v_event.room_id,
    'sender_id', v_event.sender_id,
    'recipient_id', v_event.recipient_id,
    'sender_name', v_event.sender_name,
    'sender_avatar_url', v_event.sender_avatar_url,
    'gift_code', v_event.gift_code,
    'gift_name', v_event.gift_name,
    'gift_emoji', v_event.gift_emoji,
    'points', v_event.points,
    'created_at', v_event.created_at
  );
end;
$$;

revoke all on function public.send_live_gift(text, text) from public;
grant execute on function public.send_live_gift(text, text) to authenticated;
