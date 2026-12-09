-- Secure mobile-admin lookup and adjustment for the separate YUMMY game-points wallet.
-- These RPCs never read or modify support diamonds.
create or replace function public.admin_get_game_points_by_public_id(p_public_id bigint)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user_id uuid;
  v_public_id bigint;
  v_username text;
  v_display_name text;
  v_balance bigint;
begin
  if not public.is_super_admin() then
    raise exception 'Only the super admin can view game points';
  end if;

  select p.id, p.public_id, p.username, p.display_name
    into v_user_id, v_public_id, v_username, v_display_name
  from public.profiles p
  where p.public_id = p_public_id
  limit 1;

  if v_user_id is null then
    raise exception 'User profile not found';
  end if;

  select coalesce(w.balance, 0) into v_balance
  from (select 1) seed
  left join public.game_points_wallet w on w.user_id = v_user_id;

  return jsonb_build_object(
    'public_id', v_public_id,
    'username', coalesce(v_username, ''),
    'display_name', coalesce(v_display_name, ''),
    'game_points', coalesce(v_balance, 0)
  );
end;
$$;

create or replace function public.admin_adjust_game_points_by_public_id(
  p_public_id bigint,
  p_delta bigint,
  p_reason text default null
)
returns bigint
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user_id uuid;
begin
  if not public.is_super_admin() then
    raise exception 'Only the super admin can adjust game points';
  end if;

  select p.id into v_user_id
  from public.profiles p
  where p.public_id = p_public_id
  limit 1;

  if v_user_id is null then
    raise exception 'User profile not found';
  end if;

  return public.admin_adjust_game_points(v_user_id, p_delta, p_reason);
end;
$$;

revoke all on function public.admin_get_game_points_by_public_id(bigint) from public, anon;
revoke all on function public.admin_adjust_game_points_by_public_id(bigint,bigint,text) from public, anon;
grant execute on function public.admin_get_game_points_by_public_id(bigint) to authenticated;
grant execute on function public.admin_adjust_game_points_by_public_id(bigint,bigint,text) to authenticated;
