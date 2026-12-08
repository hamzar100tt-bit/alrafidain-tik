drop policy if exists "Users update their own avatar" on storage.objects;
create policy "Users update their own avatar"
on storage.objects for update to authenticated
using (
  bucket_id = 'avatars'
  and (storage.foldername(name))[1] = auth.uid()::text
  and not exists (
    select 1 from public.account_bans b
    where b.user_id = auth.uid()
      and b.lifted_at is null
      and (b.expires_at is null or b.expires_at > now())
  )
)
with check (
  bucket_id = 'avatars'
  and (storage.foldername(name))[1] = auth.uid()::text
  and not exists (
    select 1 from public.account_bans b
    where b.user_id = auth.uid()
      and b.lifted_at is null
      and (b.expires_at is null or b.expires_at > now())
  )
);