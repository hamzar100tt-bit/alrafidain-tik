-- Two approved video guest seats per live room. Host remains the room owner.
create table if not exists public.live_room_guest_requests (
  id uuid primary key default gen_random_uuid(),
  room_id uuid not null references public.live_rooms(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  status text not null default 'pending' check (status in ('pending','approved','rejected','removed')),
  seat_number smallint,
  created_at timestamptz not null default now(),
  decided_at timestamptz,
  unique (room_id, user_id),
  check (seat_number is null or seat_number in (1,2))
);

create unique index if not exists live_room_guest_seat_unique
  on public.live_room_guest_requests(room_id, seat_number)
  where status = 'approved' and seat_number is not null;

create index if not exists live_room_guest_requests_room_status_idx
  on public.live_room_guest_requests(room_id, status, created_at);

alter table public.live_room_guest_requests enable row level security;
drop policy if exists "Guests and hosts read room guest requests" on public.live_room_guest_requests;
create policy "Guests and hosts read room guest requests"
  on public.live_room_guest_requests for select to authenticated
  using (
    auth.uid() = user_id or exists (
      select 1 from public.live_rooms r
      where r.id = room_id and r.owner_id = auth.uid()
    )
  );

create or replace function public.request_live_room_guest(p_room_key text)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare v_room public.live_rooms%rowtype;
begin
  if auth.uid() is null then raise exception 'سجّل الدخول أولاً'; end if;
  select * into v_room from public.live_rooms
  where room_key = p_room_key and is_live = true
  for update;
  if not found then raise exception 'الغرفة غير موجودة أو انتهى البث'; end if;
  if v_room.owner_id = auth.uid() then raise exception 'صاحب البث لا يحتاج طلب ضيف'; end if;

  insert into public.live_room_guest_requests(room_id, user_id, status, seat_number, created_at, decided_at)
  values (v_room.id, auth.uid(), 'pending', null, now(), null)
  on conflict (room_id, user_id) do update
    set status = 'pending', seat_number = null, created_at = now(), decided_at = null
    where public.live_room_guest_requests.status in ('rejected','removed');
  if not found then
    return jsonb_build_object('ok', true, 'status', (
      select status from public.live_room_guest_requests
      where room_id = v_room.id and user_id = auth.uid()
    ));
  end if;
  return jsonb_build_object('ok', true, 'status', 'pending');
end;
$$;

create or replace function public.decide_live_room_guest(
  p_room_key text,
  p_guest_user_id uuid,
  p_approve boolean
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_room public.live_rooms%rowtype;
  v_request public.live_room_guest_requests%rowtype;
  v_seat smallint;
begin
  if auth.uid() is null then raise exception 'سجّل الدخول أولاً'; end if;
  if p_guest_user_id is null then raise exception 'حساب الضيف غير صالح'; end if;
  select * into v_room from public.live_rooms
  where room_key = p_room_key and is_live = true
  for update;
  if not found then raise exception 'الغرفة غير موجودة أو انتهى البث'; end if;
  if v_room.owner_id <> auth.uid() then raise exception 'فقط صاحب البث يقدر يدير طلبات الضيوف'; end if;

  select * into v_request from public.live_room_guest_requests
  where room_id = v_room.id and user_id = p_guest_user_id and status = 'pending'
  for update;
  if not found then raise exception 'طلب الضيف غير موجود أو تمت معالجته'; end if;

  if p_approve then
    select candidate into v_seat
    from (values (1::smallint),(2::smallint)) seats(candidate)
    where not exists (
      select 1 from public.live_room_guest_requests g
      where g.room_id = v_room.id and g.status = 'approved' and g.seat_number = candidate
    )
    order by candidate limit 1;
    if v_seat is null then raise exception 'مقاعد الضيوف ممتلئة'; end if;
    update public.live_room_guest_requests
      set status = 'approved', seat_number = v_seat, decided_at = now()
      where id = v_request.id;
    return jsonb_build_object('ok', true, 'status', 'approved', 'seat_number', v_seat);
  else
    update public.live_room_guest_requests
      set status = 'rejected', seat_number = null, decided_at = now()
      where id = v_request.id;
    return jsonb_build_object('ok', true, 'status', 'rejected');
  end if;
end;
$$;

create or replace function public.remove_live_room_guest(p_room_key text, p_guest_user_id uuid)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare v_room public.live_rooms%rowtype;
begin
  if auth.uid() is null then raise exception 'سجّل الدخول أولاً'; end if;
  if p_guest_user_id is null then raise exception 'حساب الضيف غير صالح'; end if;
  select * into v_room from public.live_rooms
  where room_key = p_room_key and is_live = true
  for update;
  if not found or v_room.owner_id <> auth.uid() then
    raise exception 'فقط صاحب البث يقدر ينهي مشاركة الضيف';
  end if;
  update public.live_room_guest_requests
    set status = 'removed', seat_number = null, decided_at = now()
    where room_id = v_room.id and user_id = p_guest_user_id and status = 'approved';
  if not found then raise exception 'الضيف غير موجود في البث'; end if;
  return jsonb_build_object('ok', true, 'status', 'removed');
end;
$$;

revoke all on function public.request_live_room_guest(text) from public;
revoke all on function public.decide_live_room_guest(text, uuid, boolean) from public;
revoke all on function public.remove_live_room_guest(text, uuid) from public;
grant execute on function public.request_live_room_guest(text) to authenticated;
grant execute on function public.decide_live_room_guest(text, uuid, boolean) to authenticated;
grant execute on function public.remove_live_room_guest(text, uuid) to authenticated;
