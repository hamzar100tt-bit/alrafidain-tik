-- Demo-only viewer badge value for live broadcasts.
-- The value is not a LiveKit participant count and must not affect analytics.
alter table public.live_rooms
  add column if not exists display_viewer_count integer;

do $$
begin
  if not exists (
    select 1
    from pg_constraint
    where conrelid = 'public.live_rooms'::regclass
      and conname = 'live_rooms_display_viewer_count_range'
  ) then
    alter table public.live_rooms
      add constraint live_rooms_display_viewer_count_range
      check (display_viewer_count is null or display_viewer_count between 0 and 9999999);
  end if;
end
$$;

comment on column public.live_rooms.display_viewer_count is
  'Demo-only display value for the live viewer badge; separate from real LiveKit participants and analytics.';
