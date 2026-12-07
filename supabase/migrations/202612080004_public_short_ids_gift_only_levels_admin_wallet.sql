-- Short public account IDs, actual gift-earned levels, and secure wallet tools for super admins.

create sequence if not exists public.profile_public_id_seq start with 10000000 increment by 1;

alter table public.profiles add column if not exists public_id bigint;

update public.profiles
set public_id = nextval('public.profile_public_id_seq')
where public_id is null;

select setval(
  'public.profile_public_id_seq',
  greatest(coalesce((select max(public_id) from public.profiles), 9999999), 9999999),
  true
);

alter table public.profiles
  alter column public_id set default nextval('public.profile_public_id_seq'),
  alter column public_id set not null;

create unique index if not exists profiles_public_id_uidx on public.profiles(public_id);

do $$
begin
  if not exists (
    select 1 from pg_constraint
    where conrelid = 'public.profiles'::regclass
      and conname = 'profiles_public_id_range_check'
  ) then
    alter table public.profiles
      add constraint profiles_public_id_range_check
      check (public_id between 10000000 and 99999999);
  end if;
end;
$$;

create or replace function public.update_my_public_id(p_public_id bigint)
returns bigint
language plpgsql
security definer
set search_path = ''
as $$
begin
  if auth.uid() is null then
    raise exception 'سجّل الدخول أولاً';
  end if;
  if p_public_id is null or p_public_id < 10000000 or p_public_id > 99999999 then
    raise exception 'رقم الحساب يجب أن يكون 8 أرقام';
  end if;

  update public.profiles
  set public_id = p_public_id
  where id = auth.uid();

  if not found then
    raise exception 'الحساب غير موجود';
  end if;

  return p_public_id;
exception
  when unique_violation then
    raise exception 'هذا الـ ID مستخدم من حساب آخر، اختَر رقماً مختلفاً';
end;
$$;
revoke all on function public.update_my_public_id(bigint) from public, anon;
grant execute on function public.update_my_public_id(bigint) to authenticated;

-- Admin accounts earn levels exactly like every other account; admin privileges do not grant level 90.
create or replace function public.refresh_account_level(p_user_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_support_points bigint;
  v_received_points bigint;
begin
  select coalesce(p.support_points, 0), coalesce(p.received_support_points, 0)
    into v_support_points, v_received_points
  from public.profiles p
  where p.id = p_user_id;

  if not found then
    return;
  end if;

  update public.profiles
  set level_points = v_support_points,
      account_level = least(40, 1 + floor((v_support_points::numeric * 39) / 1000000)::integer),
      creator_level = least(40, 1 + floor((v_received_points::numeric * 39) / 1000000)::integer)
  where id = p_user_id;
end;
$$;
revoke all on function public.refresh_account_level(uuid) from public, anon, authenticated;

update public.profiles p
set level_points = greatest(coalesce(p.support_points, 0), 0),
    account_level = least(40, 1 + floor((greatest(coalesce(p.support_points, 0), 0)::numeric * 39) / 1000000)::integer),
    creator_level = least(40, 1 + floor((greatest(coalesce(p.received_support_points, 0), 0)::numeric * 39) / 1000000)::integer);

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
    select p.public_id, p.username, p.display_name, p.coin_balance
    from public.profiles p
    where p.public_id = p_public_id;
  if not found then
    raise exception 'لا يوجد حساب بهذا الـ ID';
  end if;
end;
$$;
revoke all on function public.admin_get_wallet_by_public_id(bigint) from public, anon;
grant execute on function public.admin_get_wallet_by_public_id(bigint) to authenticated;

create or replace function public.admin_adjust_coins_by_public_id(
  p_public_id bigint,
  p_amount bigint,
  p_action text,
  p_note text default 'تعديل رصيد من لوحة الإدارة'
)
returns bigint
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user_id uuid;
  v_old_balance bigint;
  v_new_balance bigint;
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
  if v_action not in ('add', 'remove') then
    raise exception 'اختر شحن أو سحب';
  end if;

  select p.id, p.coin_balance
    into v_user_id, v_old_balance
  from public.profiles p
  where p.public_id = p_public_id
  for update;

  if not found then
    raise exception 'لا يوجد حساب بهذا الـ ID';
  end if;
  if v_action = 'remove' and p_amount > v_old_balance then
    raise exception 'رصيد المستخدم لا يكفي للسحب';
  end if;

  v_delta := case when v_action = 'add' then p_amount else -p_amount end;
  update public.profiles
    set coin_balance = coin_balance + v_delta
    where id = v_user_id
    returning coin_balance into v_new_balance;

  insert into public.coin_ledger(user_id, amount, transaction_type, description)
    values (v_user_id, v_delta, 'admin_adjustment', v_note);

  insert into public.admin_audit_log(actor_id, action, target_user_id, details)
    values (
      auth.uid(),
      case when v_action = 'add' then 'admin_add_coins_by_public_id' else 'admin_remove_coins_by_public_id' end,
      v_user_id,
      jsonb_build_object(
        'public_id', p_public_id,
        'amount', p_amount,
        'delta', v_delta,
        'old_balance', v_old_balance,
        'new_balance', v_new_balance,
        'note', v_note
      )
    );

  return v_new_balance;
end;
$$;
revoke all on function public.admin_adjust_coins_by_public_id(bigint, bigint, text, text) from public, anon;
grant execute on function public.admin_adjust_coins_by_public_id(bigint, bigint, text, text) to authenticated;
