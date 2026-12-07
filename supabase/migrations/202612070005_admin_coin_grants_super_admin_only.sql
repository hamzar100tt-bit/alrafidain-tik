-- Restrict manual wallet grants to the platform super-admin and audit every change.
create or replace function public.admin_grant_coins(
  p_user_id uuid,
  p_coins bigint,
  p_note text default 'إضافة رصيد من لوحة الإدارة'
)
returns void
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_old_balance bigint;
  v_new_balance bigint;
  v_note text := left(coalesce(nullif(trim(p_note), ''), 'إضافة رصيد من لوحة الإدارة'), 200);
begin
  if auth.uid() is null or not public.is_super_admin() then
    raise exception 'غير مصرح: هذه العملية لصاحب الإدارة العليا فقط';
  end if;
  if p_user_id is null or p_coins is null or p_coins < 1 or p_coins > 1000000 then
    raise exception 'الآيدي أو كمية الرصيد غير صحيحة (الحد الأعلى مليون)';
  end if;

  select p.coin_balance
    into v_old_balance
    from public.profiles p
    where p.id = p_user_id
    for update;

  if not found then
    raise exception 'الحساب غير موجود';
  end if;

  update public.profiles
    set coin_balance = coin_balance + p_coins
    where id = p_user_id
    returning coin_balance into v_new_balance;

  insert into public.coin_ledger(user_id, amount, transaction_type, description)
    values (p_user_id, p_coins, 'admin_adjustment', v_note);

  insert into public.admin_audit_log(actor_id, action, target_user_id, details)
    values (
      auth.uid(),
      'admin_grant_coins',
      p_user_id,
      jsonb_build_object('amount', p_coins, 'old_balance', v_old_balance, 'new_balance', v_new_balance, 'note', v_note)
    );
end;
$function$;

revoke all on function public.admin_grant_coins(uuid, bigint, text) from public, anon;
grant execute on function public.admin_grant_coins(uuid, bigint, text) to authenticated;
