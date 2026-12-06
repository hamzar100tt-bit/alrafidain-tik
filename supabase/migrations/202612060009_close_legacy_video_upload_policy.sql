-- Replace the legacy permissive video upload policy with the ban-aware check.
drop policy if exists "Users can upload their own videos" on storage.objects;
create policy "Users can upload their own videos"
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
