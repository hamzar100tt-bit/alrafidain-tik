-- Avoid evaluating auth.uid() per live battle row during RLS checks.
drop policy if exists "Battle participants can view their live battle" on public.live_battles;
create policy "Battle participants can view their live battle"
  on public.live_battles for select to authenticated
  using ((select auth.uid()) = challenger_id or (select auth.uid()) = opponent_id);
