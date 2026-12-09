-- Notify only the host's existing followers when a live room starts.
create unique index if not exists notifications_live_started_once_idx
  on public.notifications(recipient_id, reference_id)
  where kind = 'live_started' and reference_id is not null;

create or replace function public.notify_followers_live_started()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_name text;
begin
  if not new.is_live then
    return new;
  end if;

  if tg_op = 'UPDATE' and old.is_live then
    return new;
  end if;

  select coalesce(nullif(p.display_name, ''), p.username, 'مستخدم')
    into v_name
  from public.profiles p
  where p.id = new.owner_id;

  insert into public.notifications (
    recipient_id, actor_id, kind, title, body, reference_id
  )
  select
    f.follower_id,
    new.owner_id,
    'live_started',
    'بدأ بث مباشر',
    v_name || ' بدأ بثاً مباشراً، اضغط للمشاهدة',
    new.id
  from public.follows f
  where f.followed_id = new.owner_id
    and f.follower_id <> new.owner_id
  on conflict (recipient_id, reference_id)
    where kind = 'live_started' and reference_id is not null
  do nothing;

  return new;
end;
$$;

revoke all on function public.notify_followers_live_started() from public, anon, authenticated;

drop trigger if exists live_room_started_notify_followers on public.live_rooms;
create trigger live_room_started_notify_followers
after insert or update of is_live on public.live_rooms
for each row
execute function public.notify_followers_live_started();
