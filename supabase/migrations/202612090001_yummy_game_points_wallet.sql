-- Separate YUMMY-only points. This balance is not connected to support diamonds or gifts.
create table if not exists public.game_points_wallet (
  user_id uuid primary key references auth.users(id) on delete cascade,
  balance bigint not null default 0 check (balance >= 0),
  updated_at timestamptz not null default now()
);

alter table public.game_points_wallet enable row level security;

drop policy if exists "Users can read their own game points" on public.game_points_wallet;
create policy "Users can read their own game points"
  on public.game_points_wallet for select to authenticated
  using (user_id = (select auth.uid()));

revoke all on public.game_points_wallet from anon, authenticated;
grant select on public.game_points_wallet to authenticated;

create or replace function public.get_my_game_points()
returns bigint
language sql
stable
security definer
set search_path = ''
as $$
  select coalesce((select w.balance from public.game_points_wallet w where w.user_id = auth.uid()), 0);
$$;

create or replace function public.admin_get_game_points(p_target_user_id uuid)
returns bigint
language plpgsql
security definer
set search_path = ''
as $$
declare v_balance bigint;
begin
  if not public.is_super_admin() then
    raise exception 'Only the super admin can view game points';
  end if;
  if not exists (select 1 from public.profiles p where p.id = p_target_user_id) then
    raise exception 'User profile not found';
  end if;
  select w.balance into v_balance
  from public.game_points_wallet w where w.user_id = p_target_user_id;
  return coalesce(v_balance, 0);
end;
$$;

create or replace function public.admin_adjust_game_points(
  p_target_user_id uuid,
  p_delta bigint,
  p_reason text default null
)
returns bigint
language plpgsql
security definer
set search_path = ''
as $$
declare v_balance bigint;
begin
  if not public.is_super_admin() then
    raise exception 'Only the super admin can adjust game points';
  end if;
  if p_delta is null or p_delta = 0 or abs(p_delta::numeric) > 1000000000 then
    raise exception 'Invalid game points amount';
  end if;
  if not exists (select 1 from public.profiles p where p.id = p_target_user_id) then
    raise exception 'User profile not found';
  end if;

  insert into public.game_points_wallet(user_id, balance)
  values (p_target_user_id, 0)
  on conflict (user_id) do nothing;

  select w.balance into v_balance
  from public.game_points_wallet w
  where w.user_id = p_target_user_id
  for update;

  if v_balance + p_delta < 0 then
    raise exception 'Insufficient game points balance';
  end if;

  update public.game_points_wallet
  set balance = balance + p_delta, updated_at = now()
  where user_id = p_target_user_id
  returning balance into v_balance;

  insert into public.admin_audit_log(actor_id, action, target_user_id, details)
  values (
    auth.uid(),
    case when p_delta > 0 then 'add_game_points' else 'remove_game_points' end,
    p_target_user_id,
    jsonb_build_object('delta', p_delta, 'new_balance', v_balance, 'reason', left(coalesce(p_reason,''),500))
  );

  return v_balance;
end;
$$;

revoke all on function public.get_my_game_points() from public, anon;
revoke all on function public.admin_get_game_points(uuid) from public, anon;
revoke all on function public.admin_adjust_game_points(uuid,bigint,text) from public, anon;
grant execute on function public.get_my_game_points() to authenticated;
grant execute on function public.admin_get_game_points(uuid) to authenticated;
grant execute on function public.admin_adjust_game_points(uuid,bigint,text) to authenticated;
