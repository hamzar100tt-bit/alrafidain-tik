-- Serve uploaded videos and photos through signed URLs only.
-- Install the matching Android/web client before applying this migration:
-- older clients use public object URLs and will stop loading media after the bucket is made private.

alter table public.videos
  add column if not exists visibility text not null default 'public';

drop policy if exists "Videos are publicly readable" on public.videos;
drop policy if exists "videos public visible or owner" on public.videos;
create policy "videos public visible or owner" on public.videos
  for select to anon, authenticated
  using (coalesce(visibility, 'public') = 'public' or user_id = auth.uid());

drop policy if exists "Public can view video files" on storage.objects;
drop policy if exists "Public can view videos" on storage.objects;
drop policy if exists "Users can view visible video files" on storage.objects;
create policy "Users can view visible video files" on storage.objects
  for select to anon, authenticated
  using (
    bucket_id = 'videos'
    and exists (
      select 1
      from public.videos v
      where v.storage_path = storage.objects.name
        and (coalesce(v.visibility, 'public') = 'public' or v.user_id = auth.uid())
    )
  );

-- Photos are stored in the same bucket, so retain the supported image MIME types.
update storage.buckets
set public = false,
    file_size_limit = 104857600,
    allowed_mime_types = array[
      'video/mp4', 'video/webm', 'video/quicktime',
      'image/jpeg', 'image/png', 'image/webp'
    ]
where id = 'videos';

-- Remove obsolete public object URLs from metadata; clients now resolve storage_path
-- into short-lived signed URLs after the row passes the videos table RLS policy.
update public.videos
set video_url = null
where video_url is not null;
