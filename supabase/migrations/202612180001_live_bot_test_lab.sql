-- Isolated QA-only live interaction simulation.
-- Never writes to production live rooms, chat, gifts, wallet, viewer counts, or trending.

create table if not exists public.live_bot_test_sessions (
  id uuid primary key default gen_random_uuid(),
  created_by uuid not null references auth.users(id) on delete cascade,
  room_kind text not null check (room_kind in ('video','audio')),
  test_room_key text not null unique,
  bot_count smallint not null check (bot_count between 1 and 12),
  interval_seconds smallint not null check (interval_seconds between 1 and 10),
  status text not null default 'running' check (status in ('running','stopped')),
  created_at timestamptz not null default now(),
  last_event_at timestamptz,
  stopped_at timestamptz
);

create index if not exists live_bot_test_sessions_admin_recent_idx
  on public.live_bot_test_sessions(created_by, created_at desc);

create table if not exists public.live_bot_test_events (
  id bigint generated always as identity primary key,
  session_id uuid not null references public.live_bot_test_sessions(id) on delete cascade,
  agent_index smallint not null check (agent_index between 1 and 12),
  agent_name text not null check (char_length(agent_name) between 1 and 40),
  event_type text not null check (event_type in ('chat','heart','mic_activity')),
  payload text not null check (char_length(payload) between 1 and 200),
  created_at timestamptz not null default now()
);

create index if not exists live_bot_test_events_session_recent_idx
  on public.live_bot_test_events(session_id, created_at desc);

alter table public.live_bot_test_sessions enable row level security;
alter table public.live_bot_test_events enable row level security;

revoke all on table public.live_bot_test_sessions from public, anon, authenticated;
revoke all on table public.live_bot_test_events from public, anon, authenticated;

comment on table public.live_bot_test_sessions is
  'Isolated admin-only QA sessions. Not production LiveKit rooms or real audience activity.';
comment on table public.live_bot_test_events is
  'Synthetic BOT TEST events for QA only. Never counted as real chat, hearts, gifts, viewers, or audio participants.';

-- Allow only the backend service role to access these QA tables.
drop policy if exists "QA service role manages live bot test sessions" on public.live_bot_test_sessions;
create policy "QA service role manages live bot test sessions"
  on public.live_bot_test_sessions
  for all
  to service_role
  using (true)
  with check (true);

drop policy if exists "QA service role manages live bot test events" on public.live_bot_test_events;
create policy "QA service role manages live bot test events"
  on public.live_bot_test_events
  for all
  to service_role
  using (true)
  with check (true);
