do $migration$
declare
  v_definition text;
  v_old_block text := $old$
  -- Very hard mode: 1% chance to inject an additional ordinary winning line.
  v_is_win := floor(random()*10000)::integer < 100;
  if v_is_win then
    v_forced_wins := case when p_lines>=5 and random()<0.22 then 2 else 1 end;
    for v_row in 1..v_forced_wins loop
      v_win_line := floor(random()*p_lines)::integer+1;
      v_pattern := array[
        v_patterns[v_win_line][1],v_patterns[v_win_line][2],
        v_patterns[v_win_line][3],v_patterns[v_win_line][4],
        v_patterns[v_win_line][5]
      ];
      v_target := v_symbols[floor(random()*array_length(v_symbols,1))::integer+1];
      v_win_length := floor(random()*3)::integer+3;
      for v_col in 1..v_win_length loop
        v_grid[v_col][v_pattern[v_col]]:=v_target;
      end loop;
      if v_win_length<5 then
        v_grid[v_win_length+1][v_pattern[v_win_length+1]] :=
          case when v_target='CHERRY' then 'BANANA' else 'CHERRY' end;
      end if;
    end loop;
  end if;
$old$;
  v_new_block text := $new$
  -- Disclosed odds: each spin has a 35% chance to contain at least one
  -- active winning line. Free spins use the same probability.
  v_is_win := random() < 0.35;
  if v_is_win then
    v_forced_wins := case when p_lines>=5 and random()<0.22 then 2 else 1 end;
    for v_row in 1..v_forced_wins loop
      v_win_line := floor(random()*p_lines)::integer+1;
      v_pattern := array[
        v_patterns[v_win_line][1],v_patterns[v_win_line][2],
        v_patterns[v_win_line][3],v_patterns[v_win_line][4],
        v_patterns[v_win_line][5]
      ];
      v_target := v_symbols[floor(random()*array_length(v_symbols,1))::integer+1];
      v_win_length := floor(random()*3)::integer+3;
      for v_col in 1..v_win_length loop
        v_grid[v_col][v_pattern[v_col]]:=v_target;
      end loop;
      if v_win_length<5 then
        v_grid[v_win_length+1][v_pattern[v_win_length+1]] :=
          case when v_target='CHERRY' then 'BANANA' else 'CHERRY' end;
      end if;
    end loop;
  else
    -- A losing spin uses distinct reel symbols, preventing accidental
    -- paylines, scatter awards, bonus spins, or jackpot wins.
    for v_col in 1..5 loop
      for v_row in 1..3 loop
        v_grid[v_col][v_row] := case v_col
          when 1 then 'CHERRY'
          when 2 then 'BANANA'
          when 3 then 'STRAWBERRY'
          when 4 then 'FRIES'
          else 'PIZZA'
        end;
      end loop;
    end loop;
  end if;
$new$;
begin
  select pg_get_functiondef('public.play_yummy_spin(integer, integer)'::regprocedure)
    into v_definition;

  if position(v_old_block in v_definition) = 0 then
    raise exception 'Expected current Yummy odds block was not found; no function changed.';
  end if;

  v_definition := replace(v_definition, v_old_block, v_new_block);
  execute v_definition;
end
$migration$;
