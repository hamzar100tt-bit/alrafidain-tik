-- Live broadcast cover images
alter table public.live_rooms add column if not exists cover_url text;

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('live-covers', 'live-covers', true, 8388608, array['image/jpeg','image/png','image/webp'])
on conflict (id) do update set public = true, file_size_limit = 8388608,
  allowed_mime_types = array['image/jpeg','image/png','image/webp'];

drop policy if exists "Public can view live covers" on storage.objects;
create policy "Public can view live covers" on storage.objects
for select using (bucket_id = 'live-covers');

drop policy if exists "Owners upload live covers" on storage.objects;
create policy "Owners upload live covers" on storage.objects
for insert to authenticated
with check (bucket_id = 'live-covers' and (storage.foldername(name))[1] = auth.uid()::text);

drop policy if exists "Owners update live covers" on storage.objects;
create policy "Owners update live covers" on storage.objects
for update to authenticated
using (bucket_id = 'live-covers' and (storage.foldername(name))[1] = auth.uid()::text)
with check (bucket_id = 'live-covers' and (storage.foldername(name))[1] = auth.uid()::text);

drop policy if exists "Owners delete live covers" on storage.objects;
create policy "Owners delete live covers" on storage.objects
for delete to authenticated
using (bucket_id = 'live-covers' and (storage.foldername(name))[1] = auth.uid()::text);
