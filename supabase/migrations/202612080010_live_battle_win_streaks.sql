-- Persist consecutive live-battle wins and snapshot the streak on each completed battle.
alter table public.live_battles
  add column if not exists challenger_win_streak integer not null default 0,
  add column if not exists opponent_win_streak integer not null default 0;

create table if not exists public.live_battle_win_streaks (
  user_id uuid primary key references auth.users(id) on delete cascade,
  current_streak integer not null default 0 check (current_streak >= 0),
  best_streak integer not null default 0 check (best_streak >= 0),
  total_wins bigint not null default 0 check (total_wins >= 0),
  updated_at timestamptz not null default now()
);

alter table public.live_battle_win_streaks enable row level security;
drop policy if exists "Users can view own live battle streak" on public.live_battle_win_streaks;
create policy "Users can view own live battle streak"
  on public.live_battle_win_streaks for select to authenticated
  using ((select auth.uid()) = user_id);

create or replace function public.apply_live_battle_win_streak()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
  if old.status = 'active' and new.status = 'completed' then
    if new.winner_id = new.challenger_id then
      insert into public.live_battle_win_streaks(user_id,current_streak,best_streak,total_wins,updated_at)
      values(new.challenger_id,1,1,1,now())
      on conflict(user_id) do update set
        current_streak = public.live_battle_win_streaks.current_streak + 1,
        best_streak = greatest(public.live_battle_win_streaks.best_streak, public.live_battle_win_streaks.current_streak + 1),
        total_wins = public.live_battle_win_streaks.total_wins + 1,
        updated_at = now()
      returning current_streak into new.challenger_win_streak;

      insert into public.live_battle_win_streaks(user_id,current_streak,best_streak,total_wins,updated_at)
      values(new.opponent_id,0,0,0,now())
      on conflict(user_id) do update set current_streak=0, updated_at=now();
      new.opponent_win_streak := 0;
    elsif new.winner_id = new.opponent_id then
      insert into public.live_battle_win_streaks(user_id,current_streak,best_streak,total_wins,updated_at)
      values(new.opponent_id,1,1,1,now())
      on conflict(user_id) do update set
        current_streak = public.live_battle_win_streaks.current_streak + 1,
        best_streak = greatest(public.live_battle_win_streaks.best_streak, public.live_battle_win_streaks.current_streak + 1),
        total_wins = public.live_battle_win_streaks.total_wins + 1,
        updated_at = now()
      returning current_streak into new.opponent_win_streak;

      insert into public.live_battle_win_streaks(user_id,current_streak,best_streak,total_wins,updated_at)
      values(new.challenger_id,0,0,0,now())
      on conflict(user_id) do update set current_streak=0, updated_at=now();
      new.challenger_win_streak := 0;
    else
      insert into public.live_battle_win_streaks(user_id,current_streak,best_streak,total_wins,updated_at)
      values(new.challenger_id,0,0,0,now())
      on conflict(user_id) do update set current_streak=0, updated_at=now();
      insert into public.live_battle_win_streaks(user_id,current_streak,best_streak,total_wins,updated_at)
      values(new.opponent_id,0,0,0,now())
      on conflict(user_id) do update set current_streak=0, updated_at=now();
      new.challenger_win_streak := 0;
      new.opponent_win_streak := 0;
    end if;
  end if;
  return new;
end;
$$;

drop trigger if exists live_battle_win_streak_trigger on public.live_battles;
create trigger live_battle_win_streak_trigger
  before update of status on public.live_battles
  for each row execute function public.apply_live_battle_win_streak();

revoke all on function public.apply_live_battle_win_streak() from public, anon, authenticated;
