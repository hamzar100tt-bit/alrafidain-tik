-- Keep completed live battles visible until either broadcaster explicitly cancels.
-- A participant may cancel an active/completed challenge; only the challenger
-- may cancel a pending invitation.

create or replace function public.cancel_live_battle_invite(p_battle_id uuid)
returns text
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user uuid := auth.uid();
  v_battle public.live_battles%rowtype;
begin
  if v_user is null then raise exception 'Authentication required'; end if;

  select * into v_battle
  from public.live_battles
  where id = p_battle_id
  for update;

  if not found then raise exception 'دعوة التحدي غير موجودة'; end if;

  if v_battle.status = 'pending' then
    if v_battle.challenger_id <> v_user then
      raise exception 'فقط مرسل الدعوة يستطيع إلغاءها';
    end if;
  elsif v_battle.status in ('active', 'completed') then
    if v_user not in (v_battle.challenger_id, v_battle.opponent_id) then
      raise exception 'فقط طرفا التحدي يستطيعان إلغاءه';
    end if;
  else
    raise exception 'التحدي ملغي أو منتهٍ مسبقاً';
  end if;

  update public.live_battles
  set status = 'cancelled', updated_at = now()
  where id = p_battle_id;

  return 'cancelled';
end;
$$;

create or replace function public.get_live_battle_state(p_room_key text)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_battle public.live_battles%rowtype;
  v_challenger_score bigint := 0;
  v_opponent_score bigint := 0;
  v_challenger_name text;
  v_opponent_name text;
  v_challenger_avatar text;
  v_opponent_avatar text;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  if not exists (
    select 1 from public.live_rooms
    where room_key = p_room_key and is_live = true
  ) then
    return null;
  end if;

  update public.live_battles
  set status = 'expired', updated_at = now()
  where status = 'pending'
    and invite_expires_at <= now()
    and (challenger_room_key = p_room_key or opponent_room_key = p_room_key);

  for v_battle in
    select *
    from public.live_battles b
    where b.status = 'active'
      and b.ends_at <= now()
      and (b.challenger_room_key = p_room_key or b.opponent_room_key = p_room_key)
    for update
  loop
    v_challenger_score := public.live_battle_room_score(
      v_battle.challenger_room_key, v_battle.challenger_id,
      v_battle.started_at, v_battle.ends_at
    );
    v_opponent_score := public.live_battle_room_score(
      v_battle.opponent_room_key, v_battle.opponent_id,
      v_battle.started_at, v_battle.ends_at
    );

    update public.live_battles
    set status = 'completed',
        winner_id = case
          when v_challenger_score > v_opponent_score then v_battle.challenger_id
          when v_opponent_score > v_challenger_score then v_battle.opponent_id
          else null
        end,
        updated_at = now()
    where id = v_battle.id;
  end loop;

  -- Do not expire completed challenges after a short display window.
  -- They stay visible and keep both LiveKit views connected until manual cancel.
  select *
  into v_battle
  from public.live_battles b
  where (b.challenger_room_key = p_room_key or b.opponent_room_key = p_room_key)
    and b.status in ('pending', 'active', 'completed')
  order by b.created_at desc
  limit 1;

  if not found then return null; end if;

  select coalesce(nullif(p.display_name, ''), nullif(p.username, ''), 'مستخدم'),
         p.avatar_url
  into v_challenger_name, v_challenger_avatar
  from public.profiles p
  where p.id = v_battle.challenger_id;

  select coalesce(nullif(p.display_name, ''), nullif(p.username, ''), 'مستخدم'),
         p.avatar_url
  into v_opponent_name, v_opponent_avatar
  from public.profiles p
  where p.id = v_battle.opponent_id;

  if v_battle.started_at is not null then
    v_challenger_score := public.live_battle_room_score(
      v_battle.challenger_room_key, v_battle.challenger_id,
      v_battle.started_at, v_battle.ends_at
    );
    v_opponent_score := public.live_battle_room_score(
      v_battle.opponent_room_key, v_battle.opponent_id,
      v_battle.started_at, v_battle.ends_at
    );
  else
    v_challenger_score := 0;
    v_opponent_score := 0;
  end if;

  return jsonb_build_object(
    'id', v_battle.id,
    'status', v_battle.status,
    'challenger_room_key', v_battle.challenger_room_key,
    'opponent_room_key', v_battle.opponent_room_key,
    'challenger_id', v_battle.challenger_id,
    'opponent_id', v_battle.opponent_id,
    'challenger_name', v_challenger_name,
    'challenger_avatar', v_challenger_avatar,
    'opponent_name', v_opponent_name,
    'opponent_avatar', v_opponent_avatar,
    'challenger_score', v_challenger_score,
    'opponent_score', v_opponent_score,
    'started_at', v_battle.started_at,
    'ends_at', v_battle.ends_at,
    'remaining_seconds', case
      when v_battle.ends_at is null then 0
      else greatest(0, ceil(extract(epoch from (v_battle.ends_at - now())))::integer)
    end,
    'invite_remaining_seconds', greatest(
      0, ceil(extract(epoch from (v_battle.invite_expires_at - now())))::integer
    ),
    'winner_id', v_battle.winner_id
  );
end;
$$;

revoke all on function public.cancel_live_battle_invite(uuid) from public, anon;
grant execute on function public.cancel_live_battle_invite(uuid) to authenticated;
revoke all on function public.get_live_battle_state(text) from public, anon;
grant execute on function public.get_live_battle_state(text) to authenticated;

notify pgrst, 'reload schema';
