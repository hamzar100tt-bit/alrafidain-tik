-- Host-approved video guest requests for LiveKit rooms.
-- This migration is intentionally additive and safe to re-run.
alter table public.live_rooms
  add column if not exists title text not null default '',
  add column if not exists room_type text not null default 'video';

create table if not exists public.live_video_guest_requests (
  id uuid primary key default gen_random_uuid(),
  room_id uuid not null references public.live_rooms(id) on delete cascade,
  requester_id uuid not null references auth.users(id) on delete cascade,
  status text not null default 'pending'
    check (status in ('pending', 'approved', 'rejected', 'left', 'cancelled')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  responded_at timestamptz
);

create index if not exists live_video_guest_room_status_created_idx
  on public.live_video_guest_requests(room_id, status, created_at);

create unique index if not exists live_video_guest_one_pending_per_user_idx
  on public.live_video_guest_requests(room_id, requester_id)
  where status = 'pending';

create unique index if not exists live_video_guest_one_active_per_room_idx
  on public.live_video_guest_requests(room_id)
  where status = 'approved';

alter table public.live_video_guest_requests enable row level security;

drop policy if exists "Room owners and requesters can read guest requests"
  on public.live_video_guest_requests;
create policy "Room owners and requesters can read guest requests"
  on public.live_video_guest_requests
  for select to authenticated
  using (
    requester_id = auth.uid()
    or exists (
      select 1 from public.live_rooms r
      where r.id = room_id and r.owner_id = auth.uid()
    )
  );

create or replace function public.request_live_video_guest(p_room_key text)
returns text
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_user_id uuid := auth.uid();
  v_room public.live_rooms%rowtype;
  v_status text;
begin
  if v_user_id is null then raise exception 'يجب تسجيل الدخول أولاً.'; end if;

  select * into v_room
  from public.live_rooms
  where room_key = p_room_key and is_live = true
  for update;

  if not found then raise exception 'الغرفة غير موجودة أو انتهى البث.'; end if;
  if v_room.owner_id = v_user_id then raise exception 'صاحب البث لا يحتاج إلى طلب صعود.'; end if;
  if v_room.room_type <> 'video' then raise exception 'طلبات الضيف متاحة في غرف الفيديو فقط.'; end if;

  select status into v_status
  from public.live_video_guest_requests
  where room_id = v_room.id and requester_id = v_user_id
    and status in ('pending', 'approved')
  order by created_at desc limit 1;

  if v_status is not null then return v_status; end if;

  insert into public.live_video_guest_requests(room_id, requester_id, status)
  values (v_room.id, v_user_id, 'pending');

  return 'pending';
end;
$$;

create or replace function public.respond_live_video_guest_request(
  p_request_id uuid,
  p_accept boolean
)
returns text
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_user_id uuid := auth.uid();
  v_request public.live_video_guest_requests%rowtype;
  v_room_owner uuid;
begin
  if v_user_id is null then raise exception 'يجب تسجيل الدخول أولاً.'; end if;

  select * into v_request
  from public.live_video_guest_requests
  where id = p_request_id
  for update;

  if not found then raise exception 'طلب الضيف غير موجود.'; end if;

  select owner_id into v_room_owner
  from public.live_rooms
  where id = v_request.room_id;

  if v_room_owner is distinct from v_user_id then
    raise exception 'فقط صاحب البث يستطيع الرد على الطلب.';
  end if;
  if v_request.status <> 'pending' then raise exception 'تم التعامل مع هذا الطلب مسبقاً.'; end if;

  if p_accept then
    if exists (
      select 1 from public.live_video_guest_requests
      where room_id = v_request.room_id and status = 'approved'
    ) then raise exception 'يوجد ضيف نشط في البث حالياً.'; end if;

    update public.live_video_guest_requests
    set status = 'approved', updated_at = now(), responded_at = now()
    where id = p_request_id;
    return 'approved';
  else
    update public.live_video_guest_requests
    set status = 'rejected', updated_at = now(), responded_at = now()
    where id = p_request_id;
    return 'rejected';
  end if;
end;
$$;

create or replace function public.leave_live_video_guest(p_room_key text)
returns text
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_user_id uuid := auth.uid();
  v_room_id uuid;
  v_owner_id uuid;
begin
  if v_user_id is null then raise exception 'يجب تسجيل الدخول أولاً.'; end if;

  select id, owner_id into v_room_id, v_owner_id
  from public.live_rooms
  where room_key = p_room_key;

  if not found then raise exception 'الغرفة غير موجودة.'; end if;

  if v_owner_id = v_user_id then
    update public.live_video_guest_requests
    set status = 'left', updated_at = now()
    where room_id = v_room_id and status = 'approved';
  else
    update public.live_video_guest_requests
    set status = 'left', updated_at = now()
    where room_id = v_room_id and requester_id = v_user_id and status = 'approved';
    if not found then raise exception 'ليس لديك مقعد ضيف نشط في هذه الغرفة.'; end if;
  end if;

  return 'left';
end;
$$;

create or replace function public.get_live_video_guest_state(p_room_key text)
returns jsonb
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare
  v_user_id uuid := auth.uid();
  v_room public.live_rooms%rowtype;
  v_my_status text;
  v_active_guest jsonb;
  v_pending jsonb;
begin
  if v_user_id is null then raise exception 'يجب تسجيل الدخول أولاً.'; end if;

  select * into v_room
  from public.live_rooms
  where room_key = p_room_key;

  if not found then raise exception 'الغرفة غير موجودة.'; end if;

  select status into v_my_status
  from public.live_video_guest_requests
  where room_id = v_room.id and requester_id = v_user_id
  order by created_at desc limit 1;

  select jsonb_build_object(
    'user_id', q.requester_id,
    'display_name', coalesce(nullif(p.display_name, ''), p.username, 'ضيف'),
    'username', coalesce(p.username, ''),
    'avatar_url', p.avatar_url
  )
  into v_active_guest
  from public.live_video_guest_requests q
  left join public.profiles p on p.id = q.requester_id
  where q.room_id = v_room.id and q.status = 'approved'
  order by q.responded_at desc nulls last
  limit 1;

  if v_user_id = v_room.owner_id then
    select coalesce(jsonb_agg(
      jsonb_build_object(
        'id', q.id,
        'user_id', q.requester_id,
        'display_name', coalesce(nullif(p.display_name, ''), p.username, 'ضيف'),
        'username', coalesce(p.username, ''),
        'avatar_url', p.avatar_url
      ) order by q.created_at
    ), '[]'::jsonb)
    into v_pending
    from public.live_video_guest_requests q
    left join public.profiles p on p.id = q.requester_id
    where q.room_id = v_room.id and q.status = 'pending';
  else
    v_pending := '[]'::jsonb;
  end if;

  return jsonb_build_object(
    'my_status', v_my_status,
    'active_guest', v_active_guest,
    'pending_requests', v_pending
  );
end;
$$;

revoke all on public.live_video_guest_requests from anon, authenticated;
grant select on public.live_video_guest_requests to authenticated;
revoke all on function public.request_live_video_guest(text) from public, anon;
revoke all on function public.respond_live_video_guest_request(uuid, boolean) from public, anon;
revoke all on function public.leave_live_video_guest(text) from public, anon;
revoke all on function public.get_live_video_guest_state(text) from public, anon;
grant execute on function public.request_live_video_guest(text) to authenticated;
grant execute on function public.respond_live_video_guest_request(uuid, boolean) to authenticated;
grant execute on function public.leave_live_video_guest(text) to authenticated;
grant execute on function public.get_live_video_guest_state(text) to authenticated;
