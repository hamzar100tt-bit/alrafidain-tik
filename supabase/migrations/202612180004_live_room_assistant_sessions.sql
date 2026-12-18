-- Give each broadcast connection its own assistant session.
alter table public.live_room_assistant_state
  add column if not exists session_key text not null default 'legacy';

