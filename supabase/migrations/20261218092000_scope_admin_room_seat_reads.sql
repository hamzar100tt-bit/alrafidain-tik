-- Keep management membership visibility scoped to the room owner and the member.
drop policy if exists live_room_admins_read_live_rooms on public.live_room_admins;
create policy live_room_admins_read_live_rooms
  on public.live_room_admins
  for select to authenticated
  using (exists (
    select 1 from public.live_rooms r
    where r.id = live_room_admins.room_id
      and r.is_live = true
      and (
        r.owner_id = (select auth.uid())
        or live_room_admins.user_id = (select auth.uid())
      )
  ));

-- Only the designated seat-2 co-host may see the pending request queue in an
-- administration room. Legacy moderators keep their existing room access.
drop policy if exists live_video_guest_requests_read_participants on public.live_video_guest_requests;
create policy live_video_guest_requests_read_participants
  on public.live_video_guest_requests
  for select to authenticated
  using (
    requester_id = (select auth.uid())
    or exists (
      select 1 from public.live_rooms r
      where r.id = live_video_guest_requests.room_id
        and r.is_live = true
        and (
          r.owner_id = (select auth.uid())
          or live_video_guest_requests.status = 'approved'
          or exists (
            select 1 from public.live_room_admins a
            where a.room_id = r.id
              and a.user_id = (select auth.uid())
              and (not r.is_admin_room or a.seat_number = 2)
          )
        )
    )
  );
