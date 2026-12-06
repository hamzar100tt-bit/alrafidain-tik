-- Prevent actively banned users from uploading or replacing app media/receipts.
-- Existing DELETE policies remain untouched so users can clean up their own files.
do $$
declare
  v_policy record;
begin
  for v_policy in
    select policyname from pg_policies
    where schemaname='storage' and tablename='objects'
      and (
        (cmd='INSERT' and policyname in (
          'Users upload their own avatar',
          'Users upload their own videos',
          'Users upload into own folder',
          'Users upload own topup receipts',
          'Owners upload live covers'
        ))
        or (cmd='UPDATE' and policyname='Owners update live covers')
      )
  loop
    execute format('drop policy if exists %I on storage.objects', v_policy.policyname);
  end loop;
end;
$$;

create policy "Users upload their own avatar"
on storage.objects for insert to authenticated
with check (
  bucket_id='avatars'
  and (storage.foldername(name))[1]=auth.uid()::text
  and not exists (
    select 1 from public.account_bans b
    where b.user_id=auth.uid() and b.lifted_at is null
      and (b.expires_at is null or b.expires_at>now())
  )
);

create policy "Users upload their own videos"
on storage.objects for insert to authenticated
with check (
  bucket_id='videos'
  and (storage.foldername(name))[1]=auth.uid()::text
  and not exists (
    select 1 from public.account_bans b
    where b.user_id=auth.uid() and b.lifted_at is null
      and (b.expires_at is null or b.expires_at>now())
  )
);

create policy "Users upload into own folder"
on storage.objects for insert to authenticated
with check (
  bucket_id='videos'
  and (storage.foldername(name))[1]=auth.uid()::text
  and not exists (
    select 1 from public.account_bans b
    where b.user_id=auth.uid() and b.lifted_at is null
      and (b.expires_at is null or b.expires_at>now())
  )
);

create policy "Users upload own topup receipts"
on storage.objects for insert to authenticated
with check (
  bucket_id='coin-topup-receipts'
  and (storage.foldername(name))[1]=auth.uid()::text
  and not exists (
    select 1 from public.account_bans b
    where b.user_id=auth.uid() and b.lifted_at is null
      and (b.expires_at is null or b.expires_at>now())
  )
);

create policy "Owners upload live covers"
on storage.objects for insert to authenticated
with check (
  bucket_id='live-covers'
  and (storage.foldername(name))[1]=auth.uid()::text
  and not exists (
    select 1 from public.account_bans b
    where b.user_id=auth.uid() and b.lifted_at is null
      and (b.expires_at is null or b.expires_at>now())
  )
);

create policy "Owners update live covers"
on storage.objects for update to authenticated
using (
  bucket_id='live-covers'
  and (storage.foldername(name))[1]=auth.uid()::text
  and not exists (
    select 1 from public.account_bans b
    where b.user_id=auth.uid() and b.lifted_at is null
      and (b.expires_at is null or b.expires_at>now())
  )
)
with check (
  bucket_id='live-covers'
  and (storage.foldername(name))[1]=auth.uid()::text
  and not exists (
    select 1 from public.account_bans b
    where b.user_id=auth.uid() and b.lifted_at is null
      and (b.expires_at is null or b.expires_at>now())
  )
);
