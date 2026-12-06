-- Enforce active account bans at the database write boundary.
create or replace function public.enforce_account_not_banned()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user_id uuid := auth.uid();
begin
  -- Allow cleanup actions (leave seats, delete own content) while banned.
  if tg_op = 'DELETE' then return old; end if;

  -- Allow a banned broadcaster to end an active room they own.
  if tg_table_name = 'live_rooms' and tg_op = 'UPDATE'
     and old.is_live = true and new.is_live = false
     and old.owner_id = v_user_id then
    return new;
  end if;

  -- Service-role jobs have no end-user JWT. Administrators retain moderation access.
  if v_user_id is null or public.is_admin() then
    return new;
  end if;

  if exists (
    select 1 from public.account_bans b
    where b.user_id = v_user_id
      and b.lifted_at is null
      and (b.expires_at is null or b.expires_at > now())
  ) then
    raise exception using errcode = '42501',
      message = 'هذا الحساب محظور حالياً ولا يمكنه تنفيذ هذا الإجراء';
  end if;

  if tg_op = 'DELETE' then return old; end if;
  return new;
end;
$$;

revoke all on function public.enforce_account_not_banned() from public, anon, authenticated;

do $$
declare
  v_table text;
  v_tables text[] := array[
    'videos','comments','likes','follows','messages','live_chat_messages',
    'live_rooms','live_room_speakers','saved_videos','video_views',
    'coin_topup_requests','diamond_cashout_requests','live_gift_transactions',
    'coin_ledger','platform_diamond_ledger'
  ];
begin
  foreach v_table in array v_tables loop
    if to_regclass(format('public.%I', v_table)) is not null then
      execute format('drop trigger if exists enforce_account_not_banned on public.%I', v_table);
      execute format(
        'create trigger enforce_account_not_banned before insert or update or delete on public.%I for each row execute function public.enforce_account_not_banned()',
        v_table
      );
    end if;
  end loop;
end;
$$;
