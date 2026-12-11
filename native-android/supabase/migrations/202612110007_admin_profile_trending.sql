-- Allow the super administrator to feature/unfeature any public profile in Trending.
alter table public.profiles
  add column if not exists is_trending boolean not null default false,
  add column if not exists trending_at timestamptz;

create or replace function public.admin_set_profile_trending(
  p_target_user_id uuid,
  p_is_trending boolean
) returns void
language plpgsql
security definer
set search_path = public
as $$
begin
  if not public.is_super_admin() then
    raise exception 'غير مصرح: هذه الخاصية للمدير فقط';
  end if;
  if p_target_user_id is null then
    raise exception 'الحساب غير محدد';
  end if;
  update public.profiles
     set is_trending = p_is_trending,
         trending_at = case when p_is_trending then now() else null end
   where id = p_target_user_id;
  if not found then
    raise exception 'الحساب غير موجود';
  end if;
end;
$$;

revoke all on function public.admin_set_profile_trending(uuid, boolean) from public, anon;
grant execute on function public.admin_set_profile_trending(uuid, boolean) to authenticated;
