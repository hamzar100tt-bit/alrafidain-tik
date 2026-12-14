-- Host controls for approved LiveKit video guests.
create table if not exists public.live_room_guest_controls (
  id uuid primary key default gen_random_uuid(),
  room_id uuid not null references public.live_rooms(id) on delete cascade,
  guest_user_id uuid not null references auth.users(id) on delete cascade,
  action text not null check (action in ('mute_microphone','disable_camera','flip_camera')),
  created_at timestamptz not null default now(),
  consumed_at timestamptz
);

create index if not exists live_room_guest_controls_pending_idx
  on public.live_room_guest_controls(room_id, guest_user_id, created_at)
  where consumed_at is null;

alter table public.live_room_guest_controls enable row level security;
revoke all on public.live_room_guest_controls from public, anon, authenticated;

create or replace function public.send_live_room_guest_control(
  p_room_key text,
  p_guest_user_id uuid,
  p_action text
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_room_id uuid;
begin
  if auth.uid() is null then raise exception 'سجّل الدخول أولاً'; end if;
  if p_action not in ('mute_microphone','disable_camera','flip_camera') then
    raise exception 'أمر التحكم غير صالح';
  end if;

  select id into v_room_id
  from public.live_rooms
  where room_key = p_room_key and is_live = true and owner_id = auth.uid();

  if v_room_id is null then
    raise exception 'فقط صاحب البث يقدر يتحكم بالضيوف';
  end if;

  if not exists (
    select 1 from public.live_video_guest_requests
    where room_id = v_room_id
      and requester_id = p_guest_user_id
      and status = 'approved'
  ) then
    raise exception 'هذا الحساب ليس ضيفاً نشطاً في البث';
  end if;

  insert into public.live_room_guest_controls(room_id, guest_user_id, action)
  values (v_room_id, p_guest_user_id, p_action);

  return jsonb_build_object('ok', true);
end;
$$;

create or replace function public.consume_live_room_guest_controls(p_room_key text)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_room_id uuid;
  v_commands jsonb;
begin
  if auth.uid() is null then raise exception 'سجّل الدخول أولاً'; end if;

  select id into v_room_id
  from public.live_rooms
  where room_key = p_room_key and is_live = true;

  if v_room_id is null or not exists (
    select 1 from public.live_video_guest_requests
    where room_id = v_room_id
      and requester_id = auth.uid()
      and status = 'approved'
  ) then
    return jsonb_build_object('commands', '[]'::jsonb);
  end if;

  with pending as (
    select id, action
    from public.live_room_guest_controls
    where room_id = v_room_id
      and guest_user_id = auth.uid()
      and consumed_at is null
    order by created_at
    limit 20
    for update skip locked
  ),
  consumed as (
    update public.live_room_guest_controls controls
    set consumed_at = now()
    from pending
    where controls.id = pending.id
    returning controls.id, controls.action
  )
  select coalesce(
    jsonb_agg(jsonb_build_object('id', id, 'action', action) order by id),
    '[]'::jsonb
  ) into v_commands
  from consumed;

  return jsonb_build_object('commands', coalesce(v_commands, '[]'::jsonb));
end;
$$;

revoke all on function public.send_live_room_guest_control(text,uuid,text) from public, anon;
revoke all on function public.consume_live_room_guest_controls(text) from public, anon;
grant execute on function public.send_live_room_guest_control(text,uuid,text) to authenticated;
grant execute on function public.consume_live_room_guest_controls(text) to authenticated;

notify pgrst, 'reload schema';
