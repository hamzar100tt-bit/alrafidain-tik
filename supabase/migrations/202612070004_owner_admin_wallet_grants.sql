-- Owner-only admin wallet top-up.
insert into public.admin_roles(user_id, role, created_by)
values ('b4bc6de4-5df5-4f8c-a22b-d4a03797fddd'::uuid, 'super_admin',
        'b4bc6de4-5df5-4f8c-a22b-d4a03797fddd'::uuid)
on conflict (user_id) do update set role = 'super_admin';

create or replace function public.admin_grant_coins(
  p_target_user_id uuid,
  p_amount bigint
) returns bigint
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_actor uuid := auth.uid();
  v_balance bigint;
begin
  if v_actor is null
     or v_actor <> 'b4bc6de4-5df5-4f8c-a22b-d4a03797fddd'::uuid
     or not exists (
       select 1 from public.admin_roles
       where user_id = v_actor and role = 'super_admin'
     ) then
    raise exception 'غير مخول لتنفيذ هذه العملية';
  end if;
  if p_target_user_id is null or p_amount is null or p_amount < 1 or p_amount > 1000000000 then
    raise exception 'الآيدي أو كمية الرصيد غير صحيحة';
  end if;
  update public.profiles set coin_balance = coin_balance + p_amount
   where id = p_target_user_id returning coin_balance into v_balance;
  if not found then raise exception 'الحساب غير موجود'; end if;
  insert into public.coin_ledger(user_id, amount, transaction_type, description)
  values (p_target_user_id, p_amount, 'admin_adjustment', 'إضافة رصيد من لوحة الإدارة');
  insert into public.admin_audit_log(actor_id, action, target_user_id, details)
  values (v_actor, 'grant_coins', p_target_user_id,
          jsonb_build_object('amount', p_amount, 'balance_after', v_balance));
  return v_balance;
end;
$$;
revoke all on function public.admin_grant_coins(uuid, bigint) from public, anon;
grant execute on function public.admin_grant_coins(uuid, bigint) to authenticated;
