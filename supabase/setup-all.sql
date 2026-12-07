-- الرافدين تيك: إعداد قاعدة البيانات والتخزين دفعة واحدة
-- شغّل هذا الملف مرة واحدة من Supabase Dashboard > SQL Editor > New query.
-- الملف قابل لإعادة التشغيل بأمان قدر الإمكان (IF NOT EXISTS / DROP POLICY IF EXISTS).

-- ===== المخطط الأساسي: الحسابات والفيديوهات والتعليقات والإعجابات والمتابعة =====
create extension if not exists pgcrypto;

create table if not exists public.profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  username text unique not null check (char_length(username) between 3 and 24),
  display_name text not null default '',
  avatar_url text,
  bio text not null default '',
  created_at timestamptz not null default now()
);

create or replace function public.handle_new_user()
returns trigger language plpgsql security definer set search_path = ''
as $$
declare chosen_username text;
begin
  chosen_username := coalesce(
    nullif(new.raw_user_meta_data ->> 'username', ''),
    'user_' || replace(substr(new.id::text, 1, 8), '-', '')
  );
  insert into public.profiles (id, username, display_name)
  values (new.id, chosen_username, chosen_username)
  on conflict (id) do nothing;
  return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created after insert on auth.users
for each row execute procedure public.handle_new_user();

create table if not exists public.videos (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles(id) on delete cascade,
  caption text not null default '' check (char_length(caption) <= 2200),
  storage_path text not null,
  video_url text,
  created_at timestamptz not null default now()
);

create table if not exists public.comments (
  id uuid primary key default gen_random_uuid(),
  video_id uuid not null references public.videos(id) on delete cascade,
  user_id uuid not null references public.profiles(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 1000),
  created_at timestamptz not null default now()
);

create table if not exists public.likes (
  user_id uuid not null references public.profiles(id) on delete cascade,
  video_id uuid not null references public.videos(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (user_id, video_id)
);

create table if not exists public.follows (
  follower_id uuid not null references public.profiles(id) on delete cascade,
  followed_id uuid not null references public.profiles(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (follower_id, followed_id),
  check (follower_id <> followed_id)
);

alter table public.profiles enable row level security;
alter table public.videos enable row level security;
alter table public.comments enable row level security;
alter table public.likes enable row level security;
alter table public.follows enable row level security;

drop policy if exists "Profiles are publicly readable" on public.profiles;
create policy "Profiles are publicly readable" on public.profiles for select using (true);
drop policy if exists "Users update their own profile" on public.profiles;
create policy "Users update their own profile" on public.profiles for update using (auth.uid() = id) with check (auth.uid() = id);

drop policy if exists "Videos are publicly readable" on public.videos;
create policy "Videos are publicly readable" on public.videos for select using (true);
drop policy if exists "Authenticated users publish videos" on public.videos;
create policy "Authenticated users publish videos" on public.videos for insert with check (auth.uid() = user_id);
drop policy if exists "Owners update videos" on public.videos;
create policy "Owners update videos" on public.videos for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
drop policy if exists "Owners delete videos" on public.videos;
create policy "Owners delete videos" on public.videos for delete using (auth.uid() = user_id);

drop policy if exists "Comments are publicly readable" on public.comments;
create policy "Comments are publicly readable" on public.comments for select using (true);
drop policy if exists "Authenticated users comment as themselves" on public.comments;
create policy "Authenticated users comment as themselves" on public.comments for insert with check (auth.uid() = user_id);
drop policy if exists "Comment owners delete" on public.comments;
create policy "Comment owners delete" on public.comments for delete using (auth.uid() = user_id);

drop policy if exists "Likes are publicly readable" on public.likes;
create policy "Likes are publicly readable" on public.likes for select using (true);
drop policy if exists "Users manage own likes" on public.likes;
create policy "Users manage own likes" on public.likes for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

drop policy if exists "Follows are publicly readable" on public.follows;
create policy "Follows are publicly readable" on public.follows for select using (true);
drop policy if exists "Users manage own follows" on public.follows;
create policy "Users manage own follows" on public.follows for all using (auth.uid() = follower_id) with check (auth.uid() = follower_id);

-- ===== تخزين الفيديوهات: 100 MB =====
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('videos', 'videos', true, 104857600, array['video/mp4','video/webm','video/quicktime'])
on conflict (id) do update set public = true, file_size_limit = 104857600,
  allowed_mime_types = array['video/mp4','video/webm','video/quicktime'];

drop policy if exists "Public can view video files" on storage.objects;
create policy "Public can view video files" on storage.objects for select using (bucket_id = 'videos');
drop policy if exists "Users upload into own folder" on storage.objects;
create policy "Users upload into own folder" on storage.objects for insert to authenticated
with check (bucket_id = 'videos' and (storage.foldername(name))[1] = auth.uid()::text);
drop policy if exists "Users delete own video files" on storage.objects;
create policy "Users delete own video files" on storage.objects for delete to authenticated
using (bucket_id = 'videos' and (storage.foldername(name))[1] = auth.uid()::text);

-- ===== صور الحسابات: 5 MB =====
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('avatars', 'avatars', true, 5242880, array['image/jpeg','image/png','image/webp','image/gif'])
on conflict (id) do update set public = true, file_size_limit = 5242880,
  allowed_mime_types = array['image/jpeg','image/png','image/webp','image/gif'];

drop policy if exists "Public can view profile avatars" on storage.objects;
create policy "Public can view profile avatars" on storage.objects for select using (bucket_id = 'avatars');
drop policy if exists "Users upload their own avatar" on storage.objects;
create policy "Users upload their own avatar" on storage.objects for insert to authenticated
with check (bucket_id = 'avatars' and (storage.foldername(name))[1] = auth.uid()::text);
drop policy if exists "Users delete their own avatar" on storage.objects;
create policy "Users delete their own avatar" on storage.objects for delete to authenticated
using (bucket_id = 'avatars' and (storage.foldername(name))[1] = auth.uid()::text);

-- ===== الرسائل الخاصة =====
create table if not exists public.messages (
  id uuid primary key default gen_random_uuid(),
  sender_id uuid not null references public.profiles(id) on delete cascade,
  receiver_id uuid not null references public.profiles(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 2000),
  created_at timestamptz not null default now(),
  check (sender_id <> receiver_id)
);
create index if not exists messages_sender_receiver_created_idx on public.messages(sender_id, receiver_id, created_at);
create index if not exists messages_receiver_sender_created_idx on public.messages(receiver_id, sender_id, created_at);
alter table public.messages enable row level security;
drop policy if exists "Participants can read messages" on public.messages;
create policy "Participants can read messages" on public.messages for select to authenticated
using (auth.uid() = sender_id or auth.uid() = receiver_id);
drop policy if exists "Users send messages as themselves" on public.messages;
create policy "Users send messages as themselves" on public.messages for insert to authenticated
with check (auth.uid() = sender_id);


-- ===== الفيديوهات المحفوظة =====
create table if not exists public.saved_videos (
  user_id uuid not null references public.profiles(id) on delete cascade,
  video_id uuid not null references public.videos(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (user_id, video_id)
);
alter table public.saved_videos enable row level security;
drop policy if exists "Users manage own saved videos" on public.saved_videos;
create policy "Users manage own saved videos" on public.saved_videos
for all to authenticated using (auth.uid() = user_id) with check (auth.uid() = user_id);


-- ===== الإشعارات: متابعة وإعجاب وتعليق =====
create table if not exists public.notifications (
  id uuid primary key default gen_random_uuid(),
  recipient_id uuid not null references public.profiles(id) on delete cascade,
  actor_id uuid not null references public.profiles(id) on delete cascade,
  kind text not null check (kind in ('follow','like','comment')),
  video_id uuid references public.videos(id) on delete cascade,
  created_at timestamptz not null default now(),
  read_at timestamptz,
  check (recipient_id <> actor_id)
);
create index if not exists notifications_recipient_created_idx
  on public.notifications(recipient_id, created_at desc);
alter table public.notifications enable row level security;
drop policy if exists "Users read their notifications" on public.notifications;
create policy "Users read their notifications" on public.notifications
  for select to authenticated using (auth.uid() = recipient_id);
drop policy if exists "Users mark their notifications read" on public.notifications;
create policy "Users mark their notifications read" on public.notifications
  for update to authenticated using (auth.uid() = recipient_id)
  with check (auth.uid() = recipient_id);

create or replace function public.notify_new_follow()
returns trigger language plpgsql security definer set search_path = public
as $$
begin
  insert into public.notifications(recipient_id, actor_id, kind)
  values (new.followed_id, new.follower_id, 'follow');
  return new;
end;
$$;
drop trigger if exists follows_create_notification on public.follows;
create trigger follows_create_notification after insert on public.follows
for each row execute function public.notify_new_follow();

create or replace function public.notify_new_like()
returns trigger language plpgsql security definer set search_path = public
as $$
declare owner_id uuid;
begin
  select user_id into owner_id from public.videos where id = new.video_id;
  if owner_id is not null and owner_id <> new.user_id then
    insert into public.notifications(recipient_id, actor_id, kind, video_id)
    values (owner_id, new.user_id, 'like', new.video_id);
  end if;
  return new;
end;
$$;
drop trigger if exists likes_create_notification on public.likes;
create trigger likes_create_notification after insert on public.likes
for each row execute function public.notify_new_like();

create or replace function public.notify_new_comment()
returns trigger language plpgsql security definer set search_path = public
as $$
declare owner_id uuid;
begin
  select user_id into owner_id from public.videos where id = new.video_id;
  if owner_id is not null and owner_id <> new.user_id then
    insert into public.notifications(recipient_id, actor_id, kind, video_id)
    values (owner_id, new.user_id, 'comment', new.video_id);
  end if;
  return new;
end;
$$;
drop trigger if exists comments_create_notification on public.comments;
create trigger comments_create_notification after insert on public.comments
for each row execute function public.notify_new_comment();


-- ===== غرف البث المباشر =====
-- Live rooms used by the LiveKit token edge function.
create extension if not exists pgcrypto;

create table if not exists public.live_rooms (
  id uuid primary key default gen_random_uuid(),
  room_key text not null unique check (char_length(room_key) between 3 and 60),
  owner_id uuid not null references auth.users(id) on delete cascade,
  is_live boolean not null default false,
  created_at timestamptz not null default now(),
  ended_at timestamptz
);

create table if not exists public.live_room_speakers (
  room_id uuid not null references public.live_rooms(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (room_id, user_id)
);

create index if not exists live_rooms_live_created_idx
  on public.live_rooms(is_live, created_at desc);

alter table public.live_rooms enable row level security;
alter table public.live_room_speakers enable row level security;

drop policy if exists "Live rooms are publicly readable" on public.live_rooms;
create policy "Live rooms are publicly readable"
  on public.live_rooms for select using (is_live = true or auth.uid() = owner_id);

drop policy if exists "Users create their own live rooms" on public.live_rooms;
create policy "Users create their own live rooms"
  on public.live_rooms for insert to authenticated
  with check (auth.uid() = owner_id);

drop policy if exists "Owners update their live rooms" on public.live_rooms;
create policy "Owners update their live rooms"
  on public.live_rooms for update to authenticated
  using (auth.uid() = owner_id)
  with check (auth.uid() = owner_id);

drop policy if exists "Live speakers readable by room owner or self" on public.live_room_speakers;
create policy "Live speakers readable by room owner or self"
  on public.live_room_speakers for select to authenticated
  using (
    auth.uid() = user_id or exists (
      select 1 from public.live_rooms r
      where r.id = room_id and r.owner_id = auth.uid()
    )
  );

drop policy if exists "Room owners manage speakers" on public.live_room_speakers;
create policy "Room owners manage speakers"
  on public.live_room_speakers for all to authenticated
  using (exists (
    select 1 from public.live_rooms r
    where r.id = room_id and r.owner_id = auth.uid()
  ))
  with check (exists (
    select 1 from public.live_rooms r
    where r.id = room_id and r.owner_id = auth.uid()
  ));


-- ===== هدايا البث المباشر =====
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
