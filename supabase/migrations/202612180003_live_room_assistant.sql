-- Public, clearly identified live-room assistant.
create table if not exists public.live_room_assistant_state (
  room_id uuid primary key references public.live_rooms(id) on delete cascade,
  last_message_at timestamptz,
  welcome_sent_at timestamptz
);

create table if not exists public.live_room_assistant_messages (
  id uuid primary key default gen_random_uuid(),
  room_id uuid not null references public.live_rooms(id) on delete cascade,
  room_key text not null,
  sender_label text not null default 'مساعد الرافدين',
  sender_kind text not null default 'assistant' check (sender_kind = 'assistant'),
  body text not null check (char_length(body) between 1 and 300),
  created_at timestamptz not null default now()
);

create index if not exists live_room_assistant_messages_room_recent_idx
  on public.live_room_assistant_messages(room_id, created_at desc);

alter table public.live_room_assistant_state enable row level security;
alter table public.live_room_assistant_messages enable row level security;
revoke all on table public.live_room_assistant_state from public, anon, authenticated;
revoke all on table public.live_room_assistant_messages from public, anon, authenticated;
grant select on table public.live_room_assistant_messages to authenticated;

drop policy if exists "Authenticated users read assistant messages in public live rooms"
  on public.live_room_assistant_messages;
create policy "Authenticated users read assistant messages in public live rooms"
  on public.live_room_assistant_messages
  for select to authenticated
  using (
    exists (
      select 1 from public.live_rooms r
      where r.id = room_id
        and r.room_key = live_room_assistant_messages.room_key
        and r.is_live = true
        and r.room_type in ('video','audio')
    )
  );

do $$
begin
  if exists (select 1 from pg_publication where pubname = 'supabase_realtime')
     and not exists (
       select 1 from pg_publication_tables
       where pubname = 'supabase_realtime'
         and schemaname = 'public'
         and tablename = 'live_room_assistant_messages'
     ) then
    alter publication supabase_realtime add table public.live_room_assistant_messages;
  end if;
end
$$;

comment on table public.live_room_assistant_messages is
  'Clearly labeled automated moderator prompts. Not user messages, viewers, or LiveKit participants.';
