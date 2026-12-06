create or replace function public.admin_get_account_balances(p_user_id uuid)
returns table(coin_balance bigint, earned_diamond_balance bigint)
language plpgsql
security definer
set search_path = ''
as $$
begin
  if not public.is_admin() then
    raise exception 'غير مصرح';
  end if;
  return query
    select p.coin_balance, p.earned_diamond_balance
    from public.profiles p
    where p.id = p_user_id;
  if not found then
    raise exception 'الحساب غير موجود';
  end if;
end;
$$;

revoke all on function public.admin_get_account_balances(uuid) from public, anon;
grant execute on function public.admin_get_account_balances(uuid) to authenticated;
