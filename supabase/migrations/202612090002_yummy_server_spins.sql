-- Server-authoritative YUMMY spins and persisted free spins. Game points remain isolated from support diamonds.
alter table public.game_points_wallet
  add column if not exists free_spins integer not null default 0 check (free_spins >= 0);

create or replace function public.get_my_game_points()
returns bigint
language sql stable security definer set search_path = ''
as $$
  select coalesce((select w.balance from public.game_points_wallet w where w.user_id = auth.uid()), 0);
$$;

create or replace function public.play_yummy_spin(p_bet integer, p_lines integer)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user uuid := auth.uid();
  v_balance bigint;
  v_free integer;
  v_grid text[][] := array_fill('CHERRY'::text, array[5,3]);
  v_roll integer;
  v_symbol text;
  v_col integer;
  v_row integer;
  v_line integer;
  v_pattern integer[];
  v_target text;
  v_matched integer;
  v_length_pay integer;
  v_symbol_pay integer;
  v_total bigint := 0;
  v_wins integer[] := array[]::integer[];
  v_scatter integer := 0;
  v_bonus_count integer := 0;
  v_bonus_award integer := 0;
  v_jackpot boolean := false;
  v_cost bigint;
begin
  if v_user is null then raise exception 'سجّل الدخول أولاً'; end if;
  if p_bet is null or p_bet < 1 or p_bet > 200 or p_lines is null or p_lines < 1 or p_lines > 10 then
    raise exception 'قيمة اللعب أو عدد الخطوط غير صحيح';
  end if;
  v_cost := p_bet::bigint * p_lines::bigint;
  insert into public.game_points_wallet(user_id,balance) values(v_user,0) on conflict(user_id) do nothing;
  select balance,free_spins into v_balance,v_free from public.game_points_wallet where user_id=v_user for update;
  if v_free>0 then
    update public.game_points_wallet set free_spins=free_spins-1,updated_at=now() where user_id=v_user returning free_spins into v_free;
  else
    if v_balance<v_cost then raise exception 'رصيد ماسات الألعاب غير كافٍ'; end if;
    v_balance:=v_balance-v_cost;
  end if;
  for v_col in 1..5 loop
    for v_row in 1..3 loop
      v_roll:=floor(random()*1000)::integer;
      v_symbol:=case when v_roll<7 then 'JACKPOT' when v_roll<27 then 'BONUS' when v_roll<67 then 'SCATTER'
        when v_roll<117 then 'WILD' when v_roll<245 then 'GRAPES' when v_roll<375 then 'CAKE'
        when v_roll<510 then 'BURGER' when v_roll<645 then 'PIZZA' when v_roll<765 then 'FRIES'
        when v_roll<850 then 'STRAWBERRY' when v_roll<930 then 'BANANA' else 'CHERRY' end;
      v_grid[v_col][v_row]:=v_symbol;
      if v_symbol='SCATTER' then v_scatter:=v_scatter+1; end if;
      if v_symbol='BONUS' then v_bonus_count:=v_bonus_count+1; end if;
    end loop;
  end loop;
  for v_line in 1..p_lines loop
    v_pattern:=case v_line when 1 then array[2,2,2,2,2] when 2 then array[1,1,1,1,1] when 3 then array[3,3,3,3,3]
      when 4 then array[1,2,3,2,1] when 5 then array[3,2,1,2,3] when 6 then array[1,1,2,3,3]
      when 7 then array[3,3,2,1,1] when 8 then array[2,1,1,1,2] when 9 then array[2,3,3,3,2]
      else array[1,2,2,2,3] end;
    v_target:=null;
    for v_col in 1..5 loop if v_grid[v_col][v_pattern[v_col]]<>'WILD' then v_target:=v_grid[v_col][v_pattern[v_col]]; exit; end if; end loop;
    if v_target is null then v_target:='WILD'; end if;
    v_matched:=0;
    for v_col in 1..5 loop
      if v_grid[v_col][v_pattern[v_col]]=v_target or v_grid[v_col][v_pattern[v_col]]='WILD' then v_matched:=v_matched+1; else exit; end if;
    end loop;
    if v_matched>=3 then
      v_length_pay:=case v_matched when 3 then 2 when 4 then 5 else 12 end;
      v_symbol_pay:=case v_target when 'JACKPOT' then 60 when 'BONUS' then 8 when 'SCATTER' then 5 when 'WILD' then 8
        when 'CHERRY' then 2 when 'BANANA' then 2 when 'STRAWBERRY' then 3 when 'FRIES' then 3
        when 'PIZZA' then 4 when 'BURGER' then 4 when 'CAKE' then 5 when 'GRAPES' then 5 else 0 end;
      v_total:=v_total+p_bet::bigint*v_length_pay*v_symbol_pay;
      v_wins:=array_append(v_wins,v_line);
      if v_matched=5 and v_target='JACKPOT' then v_jackpot:=true; end if;
    end if;
  end loop;
  if v_scatter>=3 then v_total:=v_total+p_bet::bigint*case v_scatter when 3 then 4 when 4 then 9 else 20 end; end if;
  v_bonus_award:=case when v_bonus_count>=5 then 12 when v_bonus_count=4 then 8 when v_bonus_count=3 then 5 else 0 end;
  update public.game_points_wallet set balance=balance+v_total,free_spins=free_spins+v_bonus_award,updated_at=now()
    where user_id=v_user returning balance,free_spins into v_balance,v_free;
  return jsonb_build_object('grid',to_jsonb(v_grid),'points',v_total,'winning_lines',to_jsonb(v_wins),
    'bonus_spins',v_bonus_award,'free_spins',v_free,'scatter_count',v_scatter,'jackpot',v_jackpot,'balance',v_balance);
end;
$$;
revoke all on function public.play_yummy_spin(integer,integer) from public,anon;
grant execute on function public.play_yummy_spin(integer,integer) to authenticated;
