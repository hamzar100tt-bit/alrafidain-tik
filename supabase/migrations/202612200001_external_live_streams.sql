-- External public livestream directory, shown in the same list as native Alrafidain rooms.
-- Only the super-admin can add, pause, approve, or remove external sources.
create table if not exists public.external_live_streams (
  id uuid primary key default gen_random_uuid(),
  provider text not null check (provider in ('youtube','twitch')),
  provider_stream_id text not null check (char_length(provider_stream_id) between 4 and 64),
  title text not null check (char_length(title) between 2 and 100),
  source_url text not null check (char_length(source_url) between 12 and 500),
  status text not null default 'approved' check (status in ('approved','paused')),
  created_by uuid not null references auth.users(id),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  unique (provider, provider_stream_id)
);

create index if not exists external_live_streams_public_idx
  on public.external_live_streams(status, created_at desc);

alter table public.external_live_streams enable row level security;
revoke all on public.external_live_streams from public;
grant select on public.external_live_streams to anon, authenticated;
grant insert, update, delete on public.external_live_streams to authenticated;

drop policy if exists "Anyone can view approved external live streams" on public.external_live_streams;
create policy "Anyone can view approved external live streams"
  on public.external_live_streams for select to anon, authenticated
  using (status = 'approved');

drop policy if exists "Super admins manage external live streams" on public.external_live_streams;
create policy "Super admins manage external live streams"
  on public.external_live_streams for all to authenticated
  using (exists (
    select 1 from public.admin_roles ar
    where ar.user_id = (select auth.uid()) and ar.role = 'super_admin'
  ))
  with check (exists (
    select 1 from public.admin_roles ar
    where ar.user_id = (select auth.uid()) and ar.role = 'super_admin'
  ));

comment on table public.external_live_streams is
  'Approved YouTube Live and Twitch links embedded in the mixed live-room directory. External chat and gifts remain controlled by the source platform.';
