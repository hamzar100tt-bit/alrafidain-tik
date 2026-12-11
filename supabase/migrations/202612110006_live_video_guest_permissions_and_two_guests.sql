-- Allow up to two simultaneous video guests in a live room.
-- Host approval remains mandatory; a guest can publish only while approved.

drop index if exists public.live_video_guest_one_active_idx;

create or replace function public.request_live_video_guest(p_room_key text)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user uuid := auth.uid();
  v_room public.live_rooms%rowtype;
  v_request_id uuid;
  v_active_count integer;
begin
  if v_user is null then raise exception 'Authentication required'; end if;

  select * into v_room
  from public.live_rooms
  where room_key = p_room_key and is_live = true and room_type = 'video'
  for update;

  if not found then raise exception 'هذا البث غير متاح للضيوف'; end if;
  if v_room.owner_id = v_user then raise exception 'أنت صاحب البث'; end if;

  update public.live_video_guest_requests
  set status = 'expired', updated_at = now()
  where room_id = v_room.id and status = 'pending'
    and created_at < now() - interval '90 seconds';

  if exists (
    select 1 from public.live_video_guest_requests
    where room_id = v_room.id and requester_id = v_user and status = 'approved'
  ) then raise exception 'أنت ضيف حالياً في هذا البث'; end if;

  select count(*) into v_active_count
  from public.live_video_guest_requests
  where room_id = v_room.id and status = 'approved';
  if v_active_count >= 2 then raise exception 'اكتمل عدد الضيوف الاثنين حالياً'; end if;

  select id into v_request_id
  from public.live_video_guest_requests
  where room_id = v_room.id and requester_id = v_user and status = 'pending'
  order by created_at desc limit 1;

  if v_request_id is null then
    insert into public.live_video_guest_requests(room_id, requester_id)
    values (v_room.id, v_user)
    returning id into v_request_id;
  end if;

  return jsonb_build_object('request_id', v_request_id, 'status', 'pending');
end;
$function$;

create or replace function public.respond_live_video_guest_request(
  p_request_id uuid,
  p_accept boolean
)
returns text
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user uuid := auth.uid();
  v_room public.live_rooms%rowtype;
  v_req public.live_video_guest_requests%rowtype;
  v_active_count integer;
begin
  if v_user is null then raise exception 'Authentication required'; end if;

  select r.* into v_room
  from public.live_rooms r
  join public.live_video_guest_requests g on g.room_id = r.id
  where g.id = p_request_id
  for update of r;

  if not found then raise exception 'طلب الضيف غير موجود'; end if;
  if v_room.owner_id <> v_user then raise exception 'فقط صاحب البث يوافق على الضيف'; end if;
  if not v_room.is_live then raise exception 'انتهى البث'; end if;

  select * into v_req
  from public.live_video_guest_requests
  where id = p_request_id
  for update;

  if v_req.status <> 'pending' then raise exception 'تم التعامل مع الطلب مسبقاً'; end if;

  if v_req.created_at < now() - interval '90 seconds' then
    update public.live_video_guest_requests
    set status = 'expired', updated_at = now()
    where id = p_request_id;
    return 'expired';
  end if;

  if p_accept then
    select count(*) into v_active_count
    from public.live_video_guest_requests
    where room_id = v_room.id and status = 'approved';
    if v_active_count >= 2 then raise exception 'اكتمل عدد الضيوف الاثنين حالياً'; end if;

    update public.live_video_guest_requests
    set status = 'approved', updated_at = now(), responded_at = now()
    where id = p_request_id;
    return 'approved';
  end if;

  update public.live_video_guest_requests
  set status = 'declined', updated_at = now(), responded_at = now()
  where id = p_request_id;
  return 'declined';
end;
$function$;

drop function if exists public.leave_live_video_guest(text);
create or replace function public.leave_live_video_guest(
  p_room_key text,
  p_guest_user_id uuid
)
returns text
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user uuid := auth.uid();
  v_room public.live_rooms%rowtype;
  v_target uuid;
begin
  if v_user is null then raise exception 'Authentication required'; end if;

  select * into v_room
  from public.live_rooms
  where room_key = p_room_key and is_live = true;

  if not found then raise exception 'البث غير موجود'; end if;

  if v_room.owner_id = v_user then
    v_target := p_guest_user_id;
    if v_target is null then raise exception 'حدد الضيف المراد إنزاله'; end if;
  else
    v_target := v_user;
  end if;

  update public.live_video_guest_requests
  set status = 'left', updated_at = now()
  where room_id = v_room.id and status = 'approved'
    and requester_id = v_target;

  if not found then raise exception 'هذا المستخدم ليس ضيفاً صاعداً حالياً'; end if;
  return 'left';
end;
$function$;

create or replace function public.get_live_video_guest_state(p_room_key text)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user uuid := auth.uid();
  v_room public.live_rooms%rowtype;
  v_status text;
  v_active_guests jsonb;
  v_pending jsonb;
begin
  if v_user is null then raise exception 'Authentication required'; end if;

  select * into v_room
  from public.live_rooms
  where room_key = p_room_key and is_live = true;

  if not found then return null; end if;

  update public.live_video_guest_requests
  set status = 'expired', updated_at = now()
  where room_id = v_room.id and status = 'pending'
    and created_at < now() - interval '90 seconds';

  select status into v_status
  from public.live_video_guest_requests
  where room_id = v_room.id and requester_id = v_user
  order by created_at desc limit 1;

  select coalesce(jsonb_agg(jsonb_build_object(
    'user_id', g.requester_id,
    'display_name', coalesce(nullif(p.display_name, ''), nullif(p.username, ''), 'ضيف'),
    'username', coalesce(p.username, ''),
    'avatar_url', p.avatar_url
  ) order by g.responded_at asc), '[]'::jsonb)
  into v_active_guests
  from public.live_video_guest_requests g
  join public.profiles p on p.id = g.requester_id
  where g.room_id = v_room.id and g.status = 'approved';

  select coalesce(jsonb_agg(jsonb_build_object(
    'id', g.id,
    'user_id', g.requester_id,
    'display_name', coalesce(nullif(p.display_name, ''), nullif(p.username, ''), 'ضيف'),
    'username', coalesce(p.username, ''),
    'avatar_url', p.avatar_url,
    'status', g.status
  ) order by g.created_at asc), '[]'::jsonb)
  into v_pending
  from public.live_video_guest_requests g
  join public.profiles p on p.id = g.requester_id
  where g.room_id = v_room.id and g.status = 'pending'
    and v_room.owner_id = v_user;

  return jsonb_build_object(
    'my_status', v_status,
    'active_guests', coalesce(v_active_guests, '[]'::jsonb),
    'active_guest', v_active_guests->0,
    'pending_requests', coalesce(v_pending, '[]'::jsonb)
  );
end;
$function$;

revoke all on function public.request_live_video_guest(text) from public, anon;
revoke all on function public.respond_live_video_guest_request(uuid, boolean) from public, anon;
revoke all on function public.leave_live_video_guest(text, uuid) from public, anon;
revoke all on function public.get_live_video_guest_state(text) from public, anon;
grant execute on function public.request_live_video_guest(text) to authenticated;
grant execute on function public.respond_live_video_guest_request(uuid, boolean) to authenticated;
grant execute on function public.leave_live_video_guest(text, uuid) to authenticated;
grant execute on function public.get_live_video_guest_state(text) to authenticated;


-- Allow authenticated clients to read only their own guest requests.
-- Room owners can read all requests for rooms they own, so the host UI can
-- display the pending approval queue. Writes remain restricted to RPCs.
grant select on table public.live_video_guest_requests to authenticated;

drop policy if exists live_video_guest_requests_read_participants
  on public.live_video_guest_requests;

create policy live_video_guest_requests_read_participants
  on public.live_video_guest_requests
  for select
  to authenticated
  using (
    requester_id = (select auth.uid())
    or exists (
      select 1
      from public.live_rooms r
      where r.id = live_video_guest_requests.room_id
        and r.owner_id = (select auth.uid())
    )
  );
