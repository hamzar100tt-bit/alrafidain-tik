create or replace function public.refresh_account_level(p_user_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_is_admin boolean;
  v_support_points bigint;
begin
  select exists(
    select 1 from public.admin_roles r where r.user_id = p_user_id
  ) into v_is_admin;

  select coalesce(support_points, 0)
  into v_support_points
  from public.profiles
  where id = p_user_id;

  if not found then
    return;
  end if;

  update public.profiles
  set level_points = v_support_points,
      account_level = case
        when v_is_admin then 90
        else least(
          40,
          1 + floor((v_support_points::numeric * 39) / 1000000)::integer
        )
      end
  where id = p_user_id;
end;
$$;

-- Backfill current profiles using cumulative gift support only.
update public.profiles p
set level_points = coalesce(p.support_points, 0),
    account_level = case
      when exists(select 1 from public.admin_roles r where r.user_id = p.id) then 90
      else least(
        40,
        1 + floor((coalesce(p.support_points, 0)::numeric * 39) / 1000000)::integer
      )
    end;
