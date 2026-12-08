-- Make admin wallet tools use the same spendable balance shown in the user's wallet.
-- Gift recipients receive their 60% share in earned_diamond_balance, while purchased/admin
-- credits remain in coin_balance. The admin sees and adjusts their combined total.

create or replace function public.admin_get_wallet_by_public_id(p_public_id bigint)
returns table(public_id bigint, username text, display_name text, coin_balance bigint)
language plpgsql
security definer
set search_path = ''
as $$
begin
  if auth.uid() is null or not public.is_super_admin() then
    raise exception 'غير مصرح: هذه العملية لصاحب الإدارة العليا فقط';
  end if;

  return query
    select p.public_id, p.username, p.display_name,
      (coalesce(p.coin_balance, 0) + coalesce(p.earned_diamond_balance, 0))::bigint
    from public.profiles p
    where p.public_id = p_public_id;

  if not found then raise exception 'لا يوجد حساب بهذا الـ ID'; end if;
end;
$$;

revoke all on function public.admin_get_wallet_by_public_id(bigint) from public, anon;
grant execute on function public.admin_get_wallet_by_public_id(bigint) to authenticated;

create or replace function public.admin_adjust_coins_by_public_id(
  p_public_id bigint, p_amount bigint, p_action text,
  p_note text default 'تعديل رصيد من لوحة الإدارة'
)
returns bigint
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user_id uuid;
  v_coin_balance bigint;
  v_earned_balance bigint;
  v_old_balance bigint;
  v_new_balance bigint;
  v_from_earned bigint := 0;
  v_from_coins bigint := 0;
  v_delta bigint;
  v_action text := lower(trim(coalesce(p_action, '')));
  v_note text := left(coalesce(nullif(trim(p_note), ''), 'تعديل رصيد من لوحة الإدارة'), 200);
begin
  if auth.uid() is null or not public.is_super_admin() then
    raise exception 'غير مصرح: هذه العملية لصاحب الإدارة العليا فقط';
  end if;
  if p_public_id is null or p_amount is null or p_amount < 1 or p_amount > 1000000 then
    raise exception 'الـ ID أو كمية الماسات غير صحيحة (الحد الأعلى مليون)';
  end if;
  if v_action not in ('add', 'remove') then raise exception 'اختر شحن أو سحب'; end if;

  select p.id, coalesce(p.coin_balance, 0), coalesce(p.earned_diamond_balance, 0)
    into v_user_id, v_coin_balance, v_earned_balance
  from public.profiles p where p.public_id = p_public_id for update;

  if not found then raise exception 'لا يوجد حساب بهذا الـ ID'; end if;
  v_old_balance := v_coin_balance + v_earned_balance;
  if v_action = 'remove' and p_amount > v_old_balance then
    raise exception 'رصيد المستخدم غير كافٍ للسحب';
  end if;

  if v_action = 'add' then
    update public.profiles set coin_balance = coalesce(coin_balance, 0) + p_amount where id = v_user_id;
    v_delta := p_amount;
  else
    -- Withdraw gift-earned diamonds first, then coin balance.
    v_from_earned := least(v_earned_balance, p_amount);
    v_from_coins := p_amount - v_from_earned;
    update public.profiles
      set earned_diamond_balance = coalesce(earned_diamond_balance, 0) - v_from_earned,
          coin_balance = coalesce(coin_balance, 0) - v_from_coins
      where id = v_user_id;
    v_delta := -p_amount;
  end if;

  select coalesce(p.coin_balance, 0) + coalesce(p.earned_diamond_balance, 0)
    into v_new_balance from public.profiles p where p.id = v_user_id;

  insert into public.coin_ledger(user_id, amount, transaction_type, description)
    values (v_user_id, v_delta, 'admin_adjustment', v_note);

  insert into public.admin_audit_log(actor_id, action, target_user_id, details)
    values (auth.uid(),
      case when v_action = 'add' then 'admin_add_coins_by_public_id' else 'admin_remove_coins_by_public_id' end,
      v_user_id,
      jsonb_build_object('public_id', p_public_id, 'amount', p_amount, 'delta', v_delta,
        'old_balance', v_old_balance, 'new_balance', v_new_balance,
        'withdrawn_from_earned_diamonds', v_from_earned,
        'withdrawn_from_coin_balance', v_from_coins, 'note', v_note));

  return v_new_balance;
end;
$$;

revoke all on function public.admin_adjust_coins_by_public_id(bigint, bigint, text, text) from public, anon;
grant execute on function public.admin_adjust_coins_by_public_id(bigint, bigint, text, text) to authenticated;
