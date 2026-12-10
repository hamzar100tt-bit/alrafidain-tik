-- Neon Duel uses the existing isolated game_points_wallet only.
-- Entry is debited once on the server; winner receives 2x entry (net +entry).
create table if not exists public.neon_duel_matches (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  entry_fee bigint not null check (entry_fee in (100,250,500,1000)),
  status text not null default 'active' check (status in ('active','settled','abandoned')),
  player_score integer not null default 0 check (player_score between 0 and 7),
  ai_score integer not null default 0 check (ai_score between 0 and 7),
  payout bigint not null default 0,
  created_at timestamptz not null default now(),
  settled_at timestamptz
);
create index if not exists neon_duel_matches_user_created_idx
  on public.neon_duel_matches(user_id, created_at desc);
alter table public.neon_duel_matches enable row level security;
drop policy if exists "Users can read own neon duel matches" on public.neon_duel_matches;
create policy "Users can read own neon duel matches"
  on public.neon_duel_matches for select to authenticated
  using (user_id = (select auth.uid()));
revoke all on public.neon_duel_matches from anon, authenticated;
grant select on public.neon_duel_matches to authenticated;

create or replace function public.start_neon_duel(p_entry_fee integer)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare v_user uuid := auth.uid(); v_balance bigint; v_match uuid;
begin
  if v_user is null then raise exception 'سجّل الدخول أولاً'; end if;
  if p_entry_fee not in (100,250,500,1000) then raise exception 'رسوم الدخول غير صحيحة'; end if;
  insert into public.game_points_wallet(user_id,balance) values(v_user,0) on conflict(user_id) do nothing;
  select balance into v_balance from public.game_points_wallet where user_id=v_user for update;
  if v_balance < p_entry_fee then raise exception 'رصيد فيش الألعاب غير كافٍ'; end if;
  update public.game_points_wallet set balance=balance-p_entry_fee,updated_at=now()
    where user_id=v_user returning balance into v_balance;
  insert into public.neon_duel_matches(user_id,entry_fee) values(v_user,p_entry_fee) returning id into v_match;
  return jsonb_build_object('match_id',v_match,'balance',v_balance,'entry_fee',p_entry_fee);
end;
$$;

create or replace function public.finish_neon_duel(p_match_id uuid,p_player_score integer,p_ai_score integer)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare v_user uuid := auth.uid(); v_match public.neon_duel_matches%rowtype;
  v_payout bigint := 0; v_balance bigint;
begin
  if v_user is null then raise exception 'سجّل الدخول أولاً'; end if;
  if p_player_score is null or p_ai_score is null
     or p_player_score not between 0 and 7 or p_ai_score not between 0 and 7
     or greatest(p_player_score,p_ai_score) <> 7
     or p_player_score = p_ai_score then
    raise exception 'نتيجة المباراة غير صالحة';
  end if;
  select * into v_match from public.neon_duel_matches
    where id=p_match_id and user_id=v_user for update;
  if not found then raise exception 'المباراة غير موجودة'; end if;
  if v_match.status <> 'active' then raise exception 'تم إنهاء هذه المباراة مسبقاً'; end if;
  if p_player_score=7 then v_payout:=v_match.entry_fee*2; end if;
  update public.neon_duel_matches set status='settled',player_score=p_player_score,
    ai_score=p_ai_score,payout=v_payout,settled_at=now() where id=p_match_id;
  if v_payout>0 then
    update public.game_points_wallet set balance=balance+v_payout,updated_at=now()
      where user_id=v_user returning balance into v_balance;
  else
    select balance into v_balance from public.game_points_wallet where user_id=v_user;
  end if;
  return jsonb_build_object('payout',v_payout,'balance',coalesce(v_balance,0),
    'won',p_player_score=7,'entry_fee',v_match.entry_fee);
end;
$$;
revoke all on function public.start_neon_duel(integer) from public,anon;
revoke all on function public.finish_neon_duel(uuid,integer,integer) from public,anon;
grant execute on function public.start_neon_duel(integer) to authenticated;
grant execute on function public.finish_neon_duel(uuid,integer,integer) to authenticated;
