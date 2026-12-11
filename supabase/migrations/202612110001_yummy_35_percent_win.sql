create or replace function public.play_yummy_spin(p_bet integer, p_lines integer)
returns jsonb
language plpgsql
security definer
set search_path to ''
as $function$
declare
  v_user uuid := auth.uid();
  v_balance bigint;
  v_free integer;
  v_grid text[][] := array_fill('CHERRY'::text, array[5,3]);
  v_roll integer;
  v_symbol text;
  v_col integer;
  v_row integer;
  v_total bigint := 0;
  v_wins integer[] := array[]::integer[];
  v_bonus_award integer := 0;
  v_jackpot boolean := false;
  v_cost bigint;
  v_is_win boolean;
begin
  if v_user is null then raise exception 'سجّل الدخول أولاً'; end if;
  if p_bet is null or p_bet < 1 or p_bet > 200 or p_lines is null or p_lines < 1 or p_lines > 10 then
    raise exception 'قيمة اللعب أو عدد الخطوط غير صحيح';
  end if;

  v_cost := p_bet::bigint * p_lines::bigint;

  insert into public.game_points_wallet(user_id, balance)
  values (v_user, 0)
  on conflict (user_id) do nothing;

  select balance, free_spins
    into v_balance, v_free
    from public.game_points_wallet
   where user_id = v_user
   for update;

  if v_free > 0 then
    update public.game_points_wallet
       set free_spins = free_spins - 1, updated_at = now()
     where user_id = v_user
     returning free_spins into v_free;
  else
    if v_balance < v_cost then raise exception 'رصيد ماسات الألعاب غير كافٍ'; end if;
    update public.game_points_wallet
       set balance = balance - v_cost, updated_at = now()
     where user_id = v_user
     returning balance into v_balance;
  end if;

  -- Each completed spin has a 35% server-generated win chance.
  v_is_win := floor(random() * 10000)::integer < 3500;

  -- Generate the reel symbols; winning spins visibly match the center line.
  for v_col in 1..5 loop
    for v_row in 1..3 loop
      v_roll := floor(random() * 1000)::integer;
      v_symbol := case
        when v_roll < 7 then 'JACKPOT'
        when v_roll < 27 then 'BONUS'
        when v_roll < 67 then 'SCATTER'
        when v_roll < 117 then 'WILD'
        when v_roll < 245 then 'GRAPES'
        when v_roll < 375 then 'CAKE'
        when v_roll < 510 then 'BURGER'
        when v_roll < 645 then 'PIZZA'
        when v_roll < 765 then 'FRIES'
        when v_roll < 850 then 'STRAWBERRY'
        when v_roll < 930 then 'BANANA'
        else 'CHERRY'
      end;
      v_grid[v_col][v_row] := v_symbol;
    end loop;
  end loop;

  if v_is_win then
    for v_col in 1..5 loop
      v_grid[v_col][2] := 'CHERRY';
    end loop;
    v_total := v_cost * 2;
    v_wins := array[1];
  end if;

  update public.game_points_wallet
     set balance = balance + v_total, updated_at = now()
   where user_id = v_user
   returning balance, free_spins into v_balance, v_free;

  return jsonb_build_object(
    'grid', to_jsonb(v_grid),
    'points', v_total,
    'winning_lines', to_jsonb(v_wins),
    'bonus_spins', v_bonus_award,
    'free_spins', v_free,
    'scatter_count', 0,
    'jackpot', v_jackpot,
    'balance', v_balance
  );
end;
$function$;