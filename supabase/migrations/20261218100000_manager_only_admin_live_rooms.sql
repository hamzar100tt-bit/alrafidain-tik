-- Only the designated manager account may own an administration video room.
-- Downgrade legacy admin-room rows created by another owner to ordinary video rooms.
update public.live_rooms
set is_admin_room = false
where coalesce(is_admin_room, false) = true
  and owner_id <> 'b4bc6de4-5df5-4f8c-a22b-d4a03797fddd'::uuid;

alter table public.live_rooms
  drop constraint if exists live_rooms_admin_room_manager_owner_check;

alter table public.live_rooms
  add constraint live_rooms_admin_room_manager_owner_check
  check (not coalesce(is_admin_room, false) or owner_id = 'b4bc6de4-5df5-4f8c-a22b-d4a03797fddd'::uuid);

drop policy if exists "Owners create live rooms" on public.live_rooms;
create policy "Owners create live rooms"
  on public.live_rooms
  for insert to authenticated
  with check (
    owner_id = (select auth.uid())
    and (
      coalesce(is_admin_room, false) = false
      or (select auth.uid()) = 'b4bc6de4-5df5-4f8c-a22b-d4a03797fddd'::uuid
    )
  );

drop policy if exists "Owners update live rooms" on public.live_rooms;
create policy "Owners update live rooms"
  on public.live_rooms
  for update to authenticated
  using (owner_id = (select auth.uid()))
  with check (
    owner_id = (select auth.uid())
    and (
      coalesce(is_admin_room, false) = false
      or (select auth.uid()) = 'b4bc6de4-5df5-4f8c-a22b-d4a03797fddd'::uuid
    )
  );

notify pgrst, 'reload schema';
