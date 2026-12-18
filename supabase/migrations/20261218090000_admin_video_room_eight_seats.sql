-- Eight-seat administration video room (2 management seats + 6 guest seats).
-- Additive schema: existing audio-room seats and existing non-special video rooms remain unchanged.

alter table public.live_rooms
  add column if not exists is_admin_room boolean not null default false;

alter table public.live_video_guest_requests
  add column if not exists seat_number smallint;

do $$
begin
  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.live_video_guest_requests'::regclass
      and conname = 'live_video_guest_requests_seat_number_check'
  ) then
    alter table public.live_video_guest_requests
      add constraint live_video_guest_requests_seat_number_check
      check (seat_number is null or seat_number between 2 and 8);
  end if;
end
$$;

-- Existing approved video guests keep their seats when the room is upgraded.
create unique index if not exists live_video_guest_requests_one_approved_per_seat
  on public.live_video_guest_requests(room_id, seat_number)
  where status = 'approved' and seat_number is not null;

alter table public.live_room_admins
  add column if not exists seat_number smallint;

do $$
begin
  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.live_room_admins'::regclass
      and conname = 'live_room_admins_seat_number_check'
  ) then
    alter table public.live_room_admins
      add constraint live_room_admins_seat_number_check
      check (seat_number is null or seat_number = 2);
  end if;
end
$$;

create unique index if not exists live_room_admins_one_cohost_seat
  on public.live_room_admins(room_id)
  where seat_number = 2;

create table if not exists public.live_room_video_seat_locks (
  room_id uuid not null references public.live_rooms(id) on delete cascade,
  seat_number smallint not null check (seat_number between 2 and 8),
  locked_by uuid not null references auth.users(id) on delete cascade,
  locked_at timestamptz not null default now(),
  primary key (room_id, seat_number)
);

alter table public.live_room_guest_controls
  drop constraint if exists live_room_guest_controls_action_check;
alter table public.live_room_guest_controls
  add constraint live_room_guest_controls_action_check
  check (action in ('mute_microphone','unmute_microphone','disable_camera','enable_camera'));

alter table public.live_room_video_seat_locks enable row level security;
revoke all on public.live_room_video_seat_locks from public, anon, authenticated;
grant select on public.live_room_video_seat_locks to authenticated;

drop policy if exists live_room_video_seat_locks_read_live_rooms on public.live_room_video_seat_locks;
create policy live_room_video_seat_locks_read_live_rooms
  on public.live_room_video_seat_locks
  for select to authenticated
  using (exists (
    select 1 from public.live_rooms r
    where r.id = live_room_video_seat_locks.room_id and r.is_live = true
  ));

drop policy if exists live_room_admins_read_live_rooms on public.live_room_admins;
create policy live_room_admins_read_live_rooms
  on public.live_room_admins
  for select to authenticated
  using (exists (
    select 1 from public.live_rooms r
    where r.id = live_room_admins.room_id and r.is_live = true
  ));
grant select on public.live_room_admins to authenticated;

drop policy if exists live_video_guest_requests_read_participants on public.live_video_guest_requests;
create policy live_video_guest_requests_read_participants
  on public.live_video_guest_requests
  for select to authenticated
  using (
    requester_id = (select auth.uid())
    or exists (
      select 1 from public.live_rooms r
      where r.id = live_video_guest_requests.room_id
        and r.is_live = true
        and (
          r.owner_id = (select auth.uid())
          or live_video_guest_requests.status = 'approved'
          or exists (
            select 1 from public.live_room_admins a
            where a.room_id = r.id and a.user_id = (select auth.uid())
          )
        )
    )
  );
grant select on public.live_video_guest_requests to authenticated;

create or replace function public.request_live_room_video_seat(
  p_room_key text,
  p_seat_number integer default null
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user uuid := auth.uid();
  v_room public.live_rooms%rowtype;
  v_request_id uuid;
  v_active_count integer;
begin
  if v_user is null then raise exception 'سجّل الدخول أولاً'; end if;
  if p_seat_number is not null and p_seat_number not between 3 and 8 then
    raise exception 'مقاعد الضيوف من 3 إلى 8 فقط';
  end if;

  select * into v_room
  from public.live_rooms
  where room_key = p_room_key and is_live = true and room_type = 'video' and is_admin_room = true
  for update;
  if not found then raise exception 'غرفة الإدارة غير متاحة حالياً'; end if;
  if v_room.owner_id = v_user then raise exception 'أنت صاحب الغرفة'; end if;

  if exists (
    select 1 from public.live_room_admins
    where room_id = v_room.id and user_id = v_user and seat_number = 2
  ) then raise exception 'أنت ضمن الإدارة بالفعل'; end if;

  update public.live_video_guest_requests
  set status = 'expired', seat_number = null, updated_at = now()
  where room_id = v_room.id and status = 'pending'
    and created_at < now() - interval '90 seconds';

  if exists (
    select 1 from public.live_video_guest_requests
    where room_id = v_room.id and requester_id = v_user and status = 'approved'
  ) then raise exception 'أنت جالس في مقعد حالياً'; end if;

  if p_seat_number is not null then
    if exists (
      select 1 from public.live_room_video_seat_locks
      where room_id = v_room.id and seat_number = p_seat_number
    ) then raise exception 'هذا المقعد مقفول من الإدارة'; end if;
    if exists (
      select 1 from public.live_video_guest_requests
      where room_id = v_room.id and seat_number = p_seat_number and status = 'approved'
    ) then raise exception 'هذا المقعد مشغول، اختَر مقعداً آخر'; end if;
  end if;

  select count(*) into v_active_count
  from public.live_video_guest_requests
  where room_id = v_room.id and status = 'approved' and seat_number between 3 and 8;
  if v_active_count >= 6 then raise exception 'اكتملت مقاعد الضيوف الستة حالياً'; end if;

  select id into v_request_id
  from public.live_video_guest_requests
  where room_id = v_room.id and requester_id = v_user and status = 'pending'
  order by created_at desc limit 1
  for update;

  if v_request_id is null then
    insert into public.live_video_guest_requests(room_id, requester_id, seat_number)
    values (v_room.id, v_user, p_seat_number)
    returning id into v_request_id;
  else
    update public.live_video_guest_requests
    set seat_number = p_seat_number, created_at = now(), updated_at = now()
    where id = v_request_id;
  end if;

  return jsonb_build_object('ok', true, 'status', 'pending', 'request_id', v_request_id);
end;
$$;

create or replace function public.decide_live_room_video_seat(
  p_room_key text,
  p_guest_user_id uuid,
  p_approve boolean,
  p_seat_number integer default null
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user uuid := auth.uid();
  v_room public.live_rooms%rowtype;
  v_request public.live_video_guest_requests%rowtype;
  v_seat integer;
  v_active_count integer;
begin
  if v_user is null then raise exception 'سجّل الدخول أولاً'; end if;

  select * into v_room from public.live_rooms
  where room_key = p_room_key and is_live = true and room_type = 'video'
  for update;
  if not found then raise exception 'الغرفة غير موجودة أو انتهى البث'; end if;

  if v_room.owner_id <> v_user and not exists (
    select 1 from public.live_room_admins
    where room_id = v_room.id and user_id = v_user and seat_number = 2
  ) then raise exception 'هذا الإجراء مخصص لصاحب الغرفة والإدارة'; end if;

  select * into v_request
  from public.live_video_guest_requests
  where room_id = v_room.id and requester_id = p_guest_user_id and status = 'pending'
  order by created_at desc limit 1
  for update;
  if not found then raise exception 'طلب الصعود غير موجود أو تم التعامل معه'; end if;

  if v_request.created_at < now() - interval '90 seconds' then
    update public.live_video_guest_requests
    set status = 'expired', seat_number = null, updated_at = now()
    where id = v_request.id;
    return jsonb_build_object('ok', false, 'status', 'expired');
  end if;

  if not p_approve then
    update public.live_video_guest_requests
    set status = 'declined', seat_number = null, updated_at = now(), responded_at = now()
    where id = v_request.id;
    return jsonb_build_object('ok', true, 'status', 'declined');
  end if;

  v_seat := coalesce(p_seat_number, v_request.seat_number);
  if v_seat is not null and v_seat not between 3 and 8 then
    raise exception 'اختَر مقعد ضيف من 3 إلى 8';
  end if;

  if v_seat is null then
    select candidate.seat into v_seat
    from generate_series(3, 8) as candidate(seat)
    where not exists (
      select 1 from public.live_room_video_seat_locks l
      where l.room_id = v_room.id and l.seat_number = candidate.seat
    )
    and not exists (
      select 1 from public.live_video_guest_requests g
      where g.room_id = v_room.id and g.seat_number = candidate.seat and g.status = 'approved'
    )
    order by candidate.seat
    limit 1;
  end if;

  if v_seat is null then raise exception 'ماكو مقعد ضيف فارغ ومفتوح حالياً'; end if;
  if exists (
    select 1 from public.live_room_video_seat_locks
    where room_id = v_room.id and seat_number = v_seat
  ) then raise exception 'هذا المقعد مقفول من الإدارة'; end if;
  if exists (
    select 1 from public.live_video_guest_requests
    where room_id = v_room.id and seat_number = v_seat and status = 'approved' and requester_id <> p_guest_user_id
  ) then raise exception 'هذا المقعد مشغول'; end if;

  select count(*) into v_active_count
  from public.live_video_guest_requests
  where room_id = v_room.id and status = 'approved' and seat_number between 3 and 8;
  if v_active_count >= 6 and not exists (
    select 1 from public.live_video_guest_requests
    where room_id = v_room.id and requester_id = p_guest_user_id and status = 'approved'
  ) then raise exception 'اكتملت مقاعد الضيوف الستة حالياً'; end if;

  update public.live_video_guest_requests
  set status = 'approved', seat_number = v_seat, updated_at = now(), responded_at = now()
  where id = v_request.id;

  return jsonb_build_object('ok', true, 'status', 'approved', 'seat_number', v_seat);
end;
$$;

create or replace function public.assign_live_room_video_cohost(
  p_room_key text,
  p_user_id uuid
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user uuid := auth.uid();
  v_room public.live_rooms%rowtype;
begin
  if v_user is null then raise exception 'سجّل الدخول أولاً'; end if;
  if p_user_id is null or p_user_id = v_user then raise exception 'اختَر مستخدماً آخر كمساعد'; end if;

  select * into v_room from public.live_rooms
  where room_key = p_room_key and is_live = true and room_type = 'video' and is_admin_room = true
  for update;
  if not found or v_room.owner_id <> v_user then
    raise exception 'فقط صاحب الغرفة يقدر يعيّن مساعد الإدارة';
  end if;

  if exists (
    select 1 from public.live_room_video_seat_locks
    where room_id = v_room.id and seat_number = 2
  ) then raise exception 'مقعد الإدارة الثاني مقفول'; end if;

  if exists (
    select 1 from public.live_room_admins
    where room_id = v_room.id and seat_number = 2 and user_id <> p_user_id
  ) then raise exception 'مقعد الإدارة الثاني مشغول، أزل المشرف الحالي أولاً'; end if;

  update public.live_video_guest_requests
  set status = 'left', seat_number = null, updated_at = now()
  where room_id = v_room.id and requester_id = p_user_id and status = 'approved';

  insert into public.live_room_admins(room_id, user_id, seat_number)
  values (v_room.id, p_user_id, 2)
  on conflict (room_id, user_id) do update set seat_number = 2;

  insert into public.live_video_guest_requests(room_id, requester_id, status, seat_number, responded_at)
  values (v_room.id, p_user_id, 'approved', 2, now());

  return jsonb_build_object('ok', true, 'seat_number', 2);
end;
$$;

create or replace function public.set_live_room_video_seat_lock(
  p_room_key text,
  p_seat_number integer,
  p_locked boolean
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user uuid := auth.uid();
  v_room public.live_rooms%rowtype;
  v_is_cohost boolean;
begin
  if v_user is null then raise exception 'سجّل الدخول أولاً'; end if;
  if p_seat_number not between 2 and 8 then raise exception 'رقم المقعد غير صالح'; end if;

  select * into v_room from public.live_rooms
  where room_key = p_room_key and is_live = true and room_type = 'video' and is_admin_room = true;
  if not found then raise exception 'الغرفة غير متاحة'; end if;

  select exists (
    select 1 from public.live_room_admins
    where room_id = v_room.id and user_id = v_user and seat_number = 2
  ) into v_is_cohost;

  if p_seat_number = 2 then
    if v_room.owner_id <> v_user then raise exception 'قفل مقعد الإدارة من صلاحية صاحب الغرفة فقط'; end if;
  elsif v_room.owner_id <> v_user and not v_is_cohost then
    raise exception 'هذا الإجراء مخصص للإدارة';
  end if;

  if p_locked then
    insert into public.live_room_video_seat_locks(room_id, seat_number, locked_by)
    values (v_room.id, p_seat_number, v_user)
    on conflict (room_id, seat_number) do update
      set locked_by = excluded.locked_by, locked_at = now();
  else
    delete from public.live_room_video_seat_locks
    where room_id = v_room.id and seat_number = p_seat_number;
  end if;

  return jsonb_build_object('ok', true, 'seat_number', p_seat_number, 'locked', p_locked);
end;
$$;

-- Keep old client RPCs working while routing them through the eight-seat model.
create or replace function public.request_live_room_guest(p_room_key text)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $
declare v_room public.live_rooms%rowtype;
begin
  select * into v_room from public.live_rooms where room_key = p_room_key and is_live = true;
  if not found then raise exception 'الغرفة غير موجودة أو انتهى البث'; end if;
  if v_room.is_admin_room then
    return public.request_live_room_video_seat(p_room_key, null);
  end if;
  return public.request_live_video_guest(p_room_key);
end;
$;

create or replace function public.decide_live_room_guest(
  p_room_key text,
  p_guest_user_id uuid,
  p_approve boolean
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $
declare
  v_room public.live_rooms%rowtype;
  v_request_id uuid;
  v_status text;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  select * into v_room from public.live_rooms
    where room_key = p_room_key and is_live = true;
  if not found then raise exception 'الغرفة غير موجودة أو انتهى البث'; end if;
  if v_room.is_admin_room then
    return public.decide_live_room_video_seat(p_room_key, p_guest_user_id, p_approve, null);
  end if;
  if v_room.owner_id <> auth.uid() then raise exception 'Only the live host can approve guests'; end if;
  select id into v_request_id from public.live_video_guest_requests
    where room_id = v_room.id and requester_id = p_guest_user_id and status = 'pending'
    order by created_at desc limit 1 for update;
  if v_request_id is null then raise exception 'Guest request not found or already handled'; end if;
  v_status := public.respond_live_video_guest_request(v_request_id, p_approve);
  return jsonb_build_object('ok', v_status in ('approved','declined'),
    'status', case when v_status='declined' then 'rejected' else v_status end);
end;
$;

create or replace function public.leave_live_video_guest(p_room_key text, p_guest_user_id uuid)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user uuid := auth.uid();
  v_room public.live_rooms%rowtype;
  v_target uuid;
begin
  if v_user is null then raise exception 'Authentication required'; end if;
  select * into v_room from public.live_rooms
  where room_key = p_room_key and is_live = true;
  if not found then raise exception 'البث غير موجود'; end if;

  if v_room.owner_id = v_user or (v_room.is_admin_room and exists (
    select 1 from public.live_room_admins
    where room_id = v_room.id and user_id = v_user and seat_number = 2
  )) then
    v_target := p_guest_user_id;
  else
    v_target := v_user;
  end if;
  if v_target is null then raise exception 'حدد الضيف المراد إنزاله'; end if;
  if v_room.is_admin_room and exists (
    select 1 from public.live_room_admins
    where room_id = v_room.id and user_id = v_target and seat_number = 2
  ) and v_room.owner_id <> v_user then
    raise exception 'فقط صاحب الغرفة يقدر ينزل مساعد الإدارة';
  end if;

  update public.live_video_guest_requests
  set status = 'left', seat_number = null, updated_at = now()
  where room_id = v_room.id and status = 'approved' and requester_id = v_target;
  if not found then raise exception 'هذا المستخدم ليس في مقعد حالياً'; end if;
  if v_room.is_admin_room and v_room.owner_id = v_user then
    delete from public.live_room_admins
    where room_id = v_room.id and user_id = v_target and seat_number = 2;
  end if;
  return 'left';
end;
$$;

-- Moderators may only command active seat occupants; ordinary viewers cannot consume another user's commands.
create or replace function public.send_live_room_guest_control(
  p_room_key text,
  p_guest_user_id uuid,
  p_action text
)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user uuid := auth.uid();
  v_room public.live_rooms%rowtype;
begin
  if v_user is null then raise exception 'سجّل الدخول أولاً'; end if;
  if p_action not in ('mute_microphone','unmute_microphone','disable_camera','enable_camera') then
    raise exception 'أمر التحكم غير صالح';
  end if;
  select * into v_room from public.live_rooms
  where room_key = p_room_key and is_live = true;
  if not found then raise exception 'الغرفة غير متاحة'; end if;
  if v_room.is_admin_room then
    if v_room.owner_id <> v_user and not exists (
      select 1 from public.live_room_admins
      where room_id = v_room.id and user_id = v_user and seat_number = 2
    ) then raise exception 'هذا الإجراء مخصص للإدارة'; end if;
    if not exists (
      select 1 from public.live_video_guest_requests
      where room_id = v_room.id and requester_id = p_guest_user_id
        and status = 'approved' and seat_number between 2 and 8
    ) then raise exception 'هذا المستخدم ليس في مقعد فعّال'; end if;
  else
    if v_room.owner_id <> v_user then raise exception 'فقط صاحب البث يقدر يتحكم بالضيوف'; end if;
    if not exists (
      select 1 from public.live_video_guest_requests
      where room_id = v_room.id and requester_id = p_guest_user_id and status = 'approved'
    ) then raise exception 'هذا الحساب ليس ضيفاً نشطاً'; end if;
  end if;
  insert into public.live_room_guest_controls(room_id, guest_user_id, action)
  values (v_room.id, p_guest_user_id, p_action);
  return jsonb_build_object('ok', true);
end;
$$;

revoke all on function public.request_live_room_video_seat(text,integer) from public, anon;
revoke all on function public.decide_live_room_video_seat(text,uuid,boolean,integer) from public, anon;
revoke all on function public.assign_live_room_video_cohost(text,uuid) from public, anon;
revoke all on function public.set_live_room_video_seat_lock(text,integer,boolean) from public, anon;
revoke all on function public.request_live_room_guest(text) from public, anon;
revoke all on function public.decide_live_room_guest(text,uuid,boolean) from public, anon;
revoke all on function public.leave_live_video_guest(text,uuid) from public, anon;
revoke all on function public.send_live_room_guest_control(text,uuid,text) from public, anon;
grant execute on function public.request_live_room_video_seat(text,integer) to authenticated;
grant execute on function public.decide_live_room_video_seat(text,uuid,boolean,integer) to authenticated;
grant execute on function public.assign_live_room_video_cohost(text,uuid) to authenticated;
grant execute on function public.set_live_room_video_seat_lock(text,integer,boolean) to authenticated;
grant execute on function public.request_live_room_guest(text) to authenticated;
grant execute on function public.decide_live_room_guest(text,uuid,boolean) to authenticated;
grant execute on function public.leave_live_video_guest(text,uuid) to authenticated;
grant execute on function public.send_live_room_guest_control(text,uuid,text) to authenticated;

notify pgrst, 'reload schema';
