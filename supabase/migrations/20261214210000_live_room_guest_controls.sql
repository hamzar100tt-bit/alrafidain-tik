-- Per-guest controls for the native LiveKit video room.
-- Only the room owner can enqueue controls; only the approved target guest can consume them.
create table if not exists public.live_room_guest_controls (
  id uuid primary key default gen_random_uuid(),
  room_id uuid not null references public.live_rooms(id) on delete cascade,
  target_user_id uuid not null references auth.users(id) on delete cascade,
  action text not null check (action in ('mute_microphone','disable_camera','flip_camera')),
  created_at timestamptz not null default now()
);

create index if not exists live_room_guest_controls_target_idx
  on public.live_room_guest_controls(room_id, target_user_id, created_at);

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
set search_path = ''
as $$
declare
  v_room_id uuid;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if p_guest_user_id is null then raise exception 'Invalid guest account'; end if;
  if p_action not in ('mute_microphone','disable_camera','flip_camera') then
    raise exception 'Unsupported guest control';
  end if;

  select r.id into v_room_id
  from public.live_rooms r
  where r.room_key = p_room_key and r.is_live = true and r.owner_id = auth.uid();

  if v_room_id is null then
    raise exception 'Only the live host can control guests';
  end if;

  if not exists (
    select 1 from public.live_video_guest_requests g
    where g.room_id = v_room_id
      and g.requester_id = p_guest_user_id
      and g.status = 'approved'
  ) then
    raise exception 'Guest is not approved in this room';
  end if;

  insert into public.live_room_guest_controls(room_id, target_user_id, action)
  values (v_room_id, p_guest_user_id, p_action);

  return jsonb_build_object('ok', true);
end;
$$;

create or replace function public.consume_live_room_guest_controls(p_room_key text)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_room_id uuid;
  v_actions jsonb;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;

  select r.id into v_room_id
  from public.live_rooms r
  where r.room_key = p_room_key and r.is_live = true;

  if v_room_id is null then
    raise exception 'Live room is not active';
  end if;

  if not exists (
    select 1 from public.live_video_guest_requests g
    where g.room_id = v_room_id
      and g.requester_id = auth.uid()
      and g.status = 'approved'
  ) then
    raise exception 'Only an approved guest can consume guest controls';
  end if;

  with deleted as (
    delete from public.live_room_guest_controls c
    where c.room_id = v_room_id and c.target_user_id = auth.uid()
    returning c.action
  )
  select coalesce(jsonb_agg(deleted.action), '[]'::jsonb)
    into v_actions
  from deleted;

  return jsonb_build_object('ok', true, 'actions', v_actions);
end;
$$;

revoke all on function public.send_live_room_guest_control(text,uuid,text) from public, anon;
revoke all on function public.consume_live_room_guest_controls(text) from public, anon;
grant execute on function public.send_live_room_guest_control(text,uuid,text) to authenticated;
grant execute on function public.consume_live_room_guest_controls(text) to authenticated;

notify pgrst, 'reload schema';
