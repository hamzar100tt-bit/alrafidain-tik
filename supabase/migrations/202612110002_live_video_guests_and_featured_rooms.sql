-- Admin-curated featured live rooms and a single approved video guest per room.
alter table public.live_rooms add column if not exists is_featured boolean not null default false,
  add column if not exists featured_at timestamptz;
create index if not exists live_rooms_featured_recent_idx
  on public.live_rooms(is_featured desc, featured_at desc, created_at desc) where is_live = true;

create table if not exists public.live_video_guest_requests (
  id uuid primary key default gen_random_uuid(),
  room_id uuid not null references public.live_rooms(id) on delete cascade,
  requester_id uuid not null references auth.users(id) on delete cascade,
  status text not null default 'pending'
    check (status in ('pending','approved','declined','left','cancelled','expired')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  responded_at timestamptz
);
create index if not exists live_video_guest_requests_room_recent_idx on public.live_video_guest_requests(room_id, created_at desc);
create unique index if not exists live_video_guest_one_active_idx on public.live_video_guest_requests(room_id) where status='approved';
create unique index if not exists live_video_guest_one_pending_per_user_idx on public.live_video_guest_requests(room_id, requester_id) where status='pending';
alter table public.live_video_guest_requests enable row level security;
revoke all on public.live_video_guest_requests from anon, authenticated;

create or replace function public.set_live_room_featured(p_room_key text,p_featured boolean)
returns boolean language plpgsql security definer set search_path=''
as $$
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if not public.is_super_admin() then raise exception 'هذه الصلاحية للإدارة فقط'; end if;
  update public.live_rooms set is_featured=p_featured,featured_at=case when p_featured then now() else null end
    where room_key=p_room_key and is_live=true;
  if not found then raise exception 'البث غير موجود أو انتهى'; end if;
  return p_featured;
end;
$$;

create or replace function public.request_live_video_guest(p_room_key text)
returns jsonb language plpgsql security definer set search_path=''
as $$
declare v_user uuid:=auth.uid(); v_room public.live_rooms%rowtype; v_request_id uuid;
begin
  if v_user is null then raise exception 'Authentication required'; end if;
  select * into v_room from public.live_rooms where room_key=p_room_key and is_live=true and room_type='video' for update;
  if not found then raise exception 'هذا البث غير متاح للضيوف'; end if;
  if v_room.owner_id=v_user then raise exception 'أنت صاحب البث'; end if;
  update public.live_video_guest_requests set status='expired',updated_at=now()
    where room_id=v_room.id and status='pending' and created_at<now()-interval '90 seconds';
  if exists(select 1 from public.live_video_guest_requests where room_id=v_room.id and requester_id=v_user and status='approved') then
    raise exception 'أنت ضيف حالياً في هذا البث';
  end if;
  if exists(select 1 from public.live_video_guest_requests where room_id=v_room.id and status='approved') then
    raise exception 'يوجد ضيف واحد على البث حالياً';
  end if;
  select id into v_request_id from public.live_video_guest_requests
    where room_id=v_room.id and requester_id=v_user and status='pending' order by created_at desc limit 1;
  if v_request_id is null then
    insert into public.live_video_guest_requests(room_id,requester_id) values(v_room.id,v_user) returning id into v_request_id;
  end if;
  return jsonb_build_object('request_id',v_request_id,'status','pending');
end;
$$;

create or replace function public.respond_live_video_guest_request(p_request_id uuid,p_accept boolean)
returns text language plpgsql security definer set search_path=''
as $$
declare v_user uuid:=auth.uid(); v_room public.live_rooms%rowtype; v_req public.live_video_guest_requests%rowtype;
begin
  if v_user is null then raise exception 'Authentication required'; end if;
  select r.* into v_room from public.live_rooms r join public.live_video_guest_requests g on g.room_id=r.id
    where g.id=p_request_id for update of r;
  if not found then raise exception 'طلب الضيف غير موجود'; end if;
  if v_room.owner_id<>v_user then raise exception 'فقط صاحب البث يوافق على الضيف'; end if;
  if not v_room.is_live then raise exception 'انتهى البث'; end if;
  select * into v_req from public.live_video_guest_requests where id=p_request_id for update;
  if v_req.status<>'pending' then raise exception 'تم التعامل مع الطلب مسبقاً'; end if;
  if v_req.created_at<now()-interval '90 seconds' then
    update public.live_video_guest_requests set status='expired',updated_at=now() where id=p_request_id;
    return 'expired';
  end if;
  if p_accept then
    if exists(select 1 from public.live_video_guest_requests where room_id=v_room.id and status='approved') then
      raise exception 'يوجد ضيف آخر صاعد حالياً';
    end if;
    update public.live_video_guest_requests set status='approved',updated_at=now(),responded_at=now() where id=p_request_id;
    return 'approved';
  end if;
  update public.live_video_guest_requests set status='declined',updated_at=now(),responded_at=now() where id=p_request_id;
  return 'declined';
end;
$$;

create or replace function public.leave_live_video_guest(p_room_key text)
returns text language plpgsql security definer set search_path=''
as $$
declare v_user uuid:=auth.uid(); v_room public.live_rooms%rowtype;
begin
  if v_user is null then raise exception 'Authentication required'; end if;
  select * into v_room from public.live_rooms where room_key=p_room_key and is_live=true;
  if not found then raise exception 'البث غير موجود'; end if;
  update public.live_video_guest_requests set status='left',updated_at=now()
    where room_id=v_room.id and status='approved' and (requester_id=v_user or v_room.owner_id=v_user);
  if not found then raise exception 'لا يوجد ضيف صاعد حالياً'; end if;
  return 'left';
end;
$$;

create or replace function public.get_live_video_guest_state(p_room_key text)
returns jsonb language plpgsql security definer set search_path=''
as $$
declare v_user uuid:=auth.uid(); v_room public.live_rooms%rowtype; v_status text; v_active jsonb; v_pending jsonb;
begin
  if v_user is null then raise exception 'Authentication required'; end if;
  select * into v_room from public.live_rooms where room_key=p_room_key and is_live=true;
  if not found then return null; end if;
  update public.live_video_guest_requests set status='expired',updated_at=now()
    where room_id=v_room.id and status='pending' and created_at<now()-interval '90 seconds';
  select status into v_status from public.live_video_guest_requests where room_id=v_room.id and requester_id=v_user order by created_at desc limit 1;
  select jsonb_build_object('user_id',g.requester_id,'display_name',coalesce(nullif(p.display_name,''),nullif(p.username,''),'ضيف'),
    'username',coalesce(p.username,''),'avatar_url',p.avatar_url)
    into v_active from public.live_video_guest_requests g join public.profiles p on p.id=g.requester_id
    where g.room_id=v_room.id and g.status='approved' order by g.responded_at desc limit 1;
  select coalesce(jsonb_agg(jsonb_build_object('id',g.id,'user_id',g.requester_id,
    'display_name',coalesce(nullif(p.display_name,''),nullif(p.username,''),'ضيف'),'username',coalesce(p.username,''),
    'avatar_url',p.avatar_url,'status',g.status) order by g.created_at asc),'[]'::jsonb)
    into v_pending from public.live_video_guest_requests g join public.profiles p on p.id=g.requester_id
    where g.room_id=v_room.id and g.status='pending' and v_room.owner_id=v_user;
  return jsonb_build_object('my_status',v_status,'active_guest',v_active,'pending_requests',coalesce(v_pending,'[]'::jsonb));
end;
$$;

revoke all on function public.set_live_room_featured(text,boolean) from public,anon;
revoke all on function public.request_live_video_guest(text) from public,anon;
revoke all on function public.respond_live_video_guest_request(uuid,boolean) from public,anon;
revoke all on function public.leave_live_video_guest(text) from public,anon;
revoke all on function public.get_live_video_guest_state(text) from public,anon;
grant execute on function public.set_live_room_featured(text,boolean) to authenticated;
grant execute on function public.request_live_video_guest(text) to authenticated;
grant execute on function public.respond_live_video_guest_request(uuid,boolean) to authenticated;
grant execute on function public.leave_live_video_guest(text) to authenticated;
grant execute on function public.get_live_video_guest_state(text) to authenticated;
