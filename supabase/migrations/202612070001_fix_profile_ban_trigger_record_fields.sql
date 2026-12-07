create or replace function public.enforce_account_not_banned()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user_id uuid := auth.uid();
  old_is_live boolean;
  new_is_live boolean;
  old_owner_id uuid;
begin
  if tg_op = 'DELETE' then
    return old;
  end if;

  -- Profiles and other tables do not have live_rooms fields.
  -- Use JSON records so this trigger can safely run on every attached table.
  if tg_table_name = 'live_rooms' and tg_op = 'UPDATE' then
    old_is_live := nullif(to_jsonb(old) ->> 'is_live', '')::boolean;
    new_is_live := nullif(to_jsonb(new) ->> 'is_live', '')::boolean;
    old_owner_id := nullif(to_jsonb(old) ->> 'owner_id', '')::uuid;

    if old_is_live is true and new_is_live is false and old_owner_id = v_user_id then
      return new;
    end if;
  end if;

  if v_user_id is null or public.is_admin() then
    return new;
  end if;

  if exists (
    select 1 from public.account_bans b
    where b.user_id = v_user_id
      and b.lifted_at is null
      and (b.expires_at is null or b.expires_at > now())
  ) then
    raise exception using
      errcode = '42501',
      message = 'هذا الحساب محظور حالياً ولا يمكنه تنفيذ هذا الإجراء';
  end if;

  return new;
end;
$function$;