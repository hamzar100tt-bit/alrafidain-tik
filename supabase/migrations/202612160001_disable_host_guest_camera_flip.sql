-- A host may mute a guest or disable the guest camera, but may not
-- switch the camera on the guest's device. Camera switching is guest-local.
delete from public.live_room_guest_controls
where action = 'flip_camera';

alter table public.live_room_guest_controls
  drop constraint if exists live_room_guest_controls_action_check;

alter table public.live_room_guest_controls
  add constraint live_room_guest_controls_action_check
  check (action in ('mute_microphone', 'disable_camera'));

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
  if auth.uid() is null then
    raise exception 'سجّل الدخول أولاً';
  end if;

  if p_guest_user_id is null or p_action is null
     or p_action not in ('mute_microphone', 'disable_camera') then
    raise exception 'أمر التحكم بالضيف غير صالح';
  end if;

  select id into v_room_id
  from public.live_rooms
  where room_key = p_room_key
    and is_live = true
    and owner_id = auth.uid();

  if v_room_id is null then
    raise exception 'فقط صاحب البث يقدر يتحكم بالضيوف';
  end if;

  if not exists (
    select 1
    from public.live_video_guest_requests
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

revoke all on function public.send_live_room_guest_control(text, uuid, text)
  from public, anon;
grant execute on function public.send_live_room_guest_control(text, uuid, text)
  to authenticated;

-- Let an approved guest leave their own seat without host intervention.
create or replace function public.leave_live_room_guest(p_room_key text)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $
declare
  v_room_id uuid;
begin
  if auth.uid() is null then
    raise exception 'سجّل الدخول أولاً';
  end if;

  select id into v_room_id
  from public.live_rooms
  where room_key = p_room_key and is_live = true;

  if v_room_id is null then
    raise exception 'الغرفة غير موجودة أو انتهى البث';
  end if;

  update public.live_video_guest_requests
  set status = 'left'
  where room_id = v_room_id
    and requester_id = auth.uid()
    and status = 'approved';

  if not found then
    raise exception 'أنت لست ضيفاً نشطاً في هذا البث';
  end if;

  return jsonb_build_object('ok', true, 'status', 'left');
end;
$;

revoke all on function public.leave_live_room_guest(text) from public, anon;
grant execute on function public.leave_live_room_guest(text) to authenticated;

notify pgrst, 'reload schema';
