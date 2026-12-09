create or replace function public.end_live_room(p_room_key text)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_room_id uuid;
  v_owner_id uuid;
  v_room_keys jsonb;
  v_closed_count integer := 0;
begin
  if auth.uid() is null then
    raise exception 'يجب تسجيل الدخول لإنهاء البث';
  end if;

  select id, owner_id into v_room_id, v_owner_id
  from public.live_rooms where room_key = p_room_key for update;

  if v_room_id is null then raise exception 'الغرفة غير موجودة'; end if;
  if v_owner_id <> auth.uid() then raise exception 'فقط صاحب البث يقدر ينهيه'; end if;

  select coalesce(jsonb_agg(room_key), '[]'::jsonb) into v_room_keys
  from public.live_rooms
  where owner_id = auth.uid() and is_live = true
    and room_type in ('video', 'private_video');

  update public.live_rooms
  set is_live = false, ended_at = coalesce(ended_at, now())
  where owner_id = auth.uid() and is_live = true
    and room_type in ('video', 'private_video');
  get diagnostics v_closed_count = row_count;

  return jsonb_build_object(
    'ended', true,
    'room_id', v_room_id,
    'room_keys', v_room_keys,
    'closed_count', v_closed_count
  );
end;
$$;

revoke all on function public.end_live_room(text) from public, anon;
grant execute on function public.end_live_room(text) to authenticated;
