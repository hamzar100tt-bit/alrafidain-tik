-- Allow a signed-in user to replace video files only inside their own videos folder.
-- The bucket remains public for reading, while writes stay scoped to the authenticated owner.
drop policy if exists "Users can update own video files" on storage.objects;

create policy "Users can update own video files"
on storage.objects
for update
to authenticated
using (
  bucket_id = 'videos'
  and (storage.foldername(name))[1] = (select auth.uid())::text
  and not exists (
    select 1
    from public.account_bans b
    where b.user_id = (select auth.uid())
      and b.lifted_at is null
      and (b.expires_at is null or b.expires_at > now())
  )
)
with check (
  bucket_id = 'videos'
  and (storage.foldername(name))[1] = (select auth.uid())::text
  and not exists (
    select 1
    from public.account_bans b
    where b.user_id = (select auth.uid())
      and b.lifted_at is null
      and (b.expires_at is null or b.expires_at > now())
  )
);
