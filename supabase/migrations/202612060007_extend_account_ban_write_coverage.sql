-- Extend account-ban enforcement to profile edits and room moderation tables.
-- Keep DELETE available for cleanup, and retain the existing admin/service-role bypass.
do $$
declare
  v_table text;
  v_tables text[] := array[
    'profiles',
    'live_room_admins',
    'live_room_bans',
    'live_room_mutes'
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
