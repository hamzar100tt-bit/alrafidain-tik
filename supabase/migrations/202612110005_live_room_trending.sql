-- Curated live Trending feed, controlled by the super administrator.
alter table public.live_rooms
  add column if not exists is_featured boolean not null default false,
  add column if not exists featured_at timestamptz;

create index if not exists live_rooms_featured_live_idx
  on public.live_rooms(is_live, is_featured desc, featured_at desc nulls last, created_at desc);

create or replace function public.set_live_room_featured(
  p_room_key text,
  p_featured boolean
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $function$
begin
  if auth.uid() is null then
    raise exception 'Authentication required';
  end if;

  if not exists (
    select 1
    from public.admin_roles ar
    where ar.user_id = auth.uid()
      and ar.role = 'super_admin'
  ) then
    raise exception 'Only the super administrator can manage Trending';
  end if;

  update public.live_rooms
  set is_featured = p_featured,
      featured_at = case when p_featured then now() else null end
  where room_key = p_room_key
    and is_live = true
    and room_type in ('video', 'private_video');

  if not found then
    raise exception 'البث غير موجود أو انتهى';
  end if;

  return p_featured;
end;
$function$;

revoke all on function public.set_live_room_featured(text, boolean) from public, anon;
grant execute on function public.set_live_room_featured(text, boolean) to authenticated;
