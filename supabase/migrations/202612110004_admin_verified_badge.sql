-- Verified profile badge is controlled only by the super administrator.
alter table public.profiles
  add column if not exists is_verified boolean not null default false;

create or replace function public.admin_set_profile_verified(
  p_target_user_id uuid,
  p_is_verified boolean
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
    raise exception 'Only the super administrator can manage verification';
  end if;

  update public.profiles
  set is_verified = p_is_verified
  where id = p_target_user_id;

  if not found then
    raise exception 'الحساب غير موجود';
  end if;

  return p_is_verified;
end;
$function$;

revoke all on function public.admin_set_profile_verified(uuid, boolean) from public, anon;
grant execute on function public.admin_set_profile_verified(uuid, boolean) to authenticated;
