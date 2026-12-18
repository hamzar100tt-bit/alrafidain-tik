-- Allow the designated co-host to leave their own management seat.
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
  ) and v_room.owner_id <> v_user and v_target <> v_user then
    raise exception 'فقط صاحب الغرفة يقدر ينزل مساعد الإدارة';
  end if;

  update public.live_video_guest_requests
  set status = 'left', seat_number = null, updated_at = now()
  where room_id = v_room.id and status = 'approved' and requester_id = v_target;
  if not found then raise exception 'هذا المستخدم ليس في مقعد حالياً'; end if;
  if v_room.is_admin_room then
    delete from public.live_room_admins
    where room_id = v_room.id and user_id = v_target and seat_number = 2;
  end if;
  return 'left';
end;
$$;

revoke all on function public.leave_live_video_guest(text,uuid) from public, anon;
grant execute on function public.leave_live_video_guest(text,uuid) to authenticated;
notify pgrst, 'reload schema';