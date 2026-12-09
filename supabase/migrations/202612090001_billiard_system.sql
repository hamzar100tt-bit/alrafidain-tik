-- Billiards game: isolated game points, random 1v1 matches, friend invites and double-confirmed result settlement.
-- Game points are separate from the gifts/support coin balance.

create table if not exists public.game_points_wallet (
  user_id uuid primary key references auth.users(id) on delete cascade,
  balance bigint not null default 0 check (balance >= 0),
  updated_at timestamptz not null default now(),
  free_spins integer not null default 0 check (free_spins >= 0)
);
alter table public.game_points_wallet enable row level security;
drop policy if exists "Users can read their own game points" on public.game_points_wallet;
create policy "Users can read their own game points" on public.game_points_wallet
  for select to authenticated using (user_id = (select auth.uid()));
grant select on public.game_points_wallet to authenticated;

create table if not exists public.billiard_matches (
  id uuid primary key default gen_random_uuid(),
  entry_points integer not null check (entry_points between 1 and 50),
  status text not null default 'playing'
    check (status in ('playing','awaiting_confirmation','disputed','completed','cancelled')),
  mode text not null check (mode in ('random','friend')),
  winner_id uuid references auth.users(id),
  created_at timestamptz not null default now(),
  started_at timestamptz not null default now(),
  finished_at timestamptz,
  result_source text,
  result_payload jsonb not null default '{}'::jsonb,
  turn_user_id uuid references auth.users(id),
  turn_number bigint not null default 0,
  last_activity_at timestamptz not null default now()
);

create table if not exists public.billiard_match_players (
  match_id uuid not null references public.billiard_matches(id) on delete cascade,
  user_id uuid not null references auth.users(id),
  seat smallint not null check (seat in (1,2)),
  points_reserved integer not null check (points_reserved between 1 and 50),
  points_returned boolean not null default false,
  primary key (match_id,user_id),
  unique (match_id,seat)
);

create table if not exists public.billiard_queue (
  user_id uuid primary key references auth.users(id) on delete cascade,
  entry_points integer not null check (entry_points between 1 and 50),
  created_at timestamptz not null default now()
);

create table if not exists public.billiard_invites (
  id uuid primary key default gen_random_uuid(),
  inviter_id uuid not null references auth.users(id),
  invitee_id uuid not null references auth.users(id),
  entry_points integer not null check (entry_points between 1 and 50),
  status text not null default 'pending'
    check (status in ('pending','accepted','declined','cancelled','expired')),
  created_at timestamptz not null default now(),
  expires_at timestamptz not null default now() + interval '5 minutes',
  match_id uuid references public.billiard_matches(id),
  check (inviter_id <> invitee_id)
);

create table if not exists public.billiard_points_ledger (
  id bigint generated always as identity primary key,
  match_id uuid references public.billiard_matches(id),
  user_id uuid not null references auth.users(id),
  delta bigint not null,
  reason text not null,
  created_at timestamptz not null default now()
);

create table if not exists public.billiard_match_events (
  id bigint generated always as identity primary key,
  match_id uuid not null references public.billiard_matches(id) on delete cascade,
  turn_number bigint not null,
  actor_id uuid not null references auth.users(id),
  event_type text not null check (event_type in ('shot','resync')),
  payload jsonb not null,
  created_at timestamptz not null default now(),
  unique (match_id,turn_number)
);

create table if not exists public.billiard_result_claims (
  match_id uuid not null references public.billiard_matches(id) on delete cascade,
  user_id uuid not null references auth.users(id),
  winner_id uuid not null references auth.users(id),
  final_state jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now(),
  primary key (match_id,user_id)
);

create index if not exists billiard_matches_status_created_idx
  on public.billiard_matches(status,created_at desc);
create index if not exists billiard_invites_invitee_status_idx
  on public.billiard_invites(invitee_id,status,created_at desc);

alter table public.billiard_matches enable row level security;
alter table public.billiard_match_players enable row level security;
alter table public.billiard_queue enable row level security;
alter table public.billiard_invites enable row level security;
alter table public.billiard_points_ledger enable row level security;
alter table public.billiard_match_events enable row level security;
alter table public.billiard_result_claims enable row level security;

drop policy if exists billiard_match_players_read_participant on public.billiard_match_players;
drop policy if exists billiard_match_players_read_own on public.billiard_match_players;
create policy billiard_match_players_read_own on public.billiard_match_players
  for select to authenticated using (user_id = (select auth.uid()));

drop policy if exists billiard_matches_read_participant on public.billiard_matches;
create policy billiard_matches_read_participant on public.billiard_matches
  for select to authenticated using (
    exists(select 1 from public.billiard_match_players p
      where p.match_id=billiard_matches.id and p.user_id=(select auth.uid()))
  );

drop policy if exists billiard_invites_read_participant on public.billiard_invites;
create policy billiard_invites_read_participant on public.billiard_invites
  for select to authenticated using (
    inviter_id=(select auth.uid()) or invitee_id=(select auth.uid())
  );

drop policy if exists billiard_ledger_read_own on public.billiard_points_ledger;
create policy billiard_ledger_read_own on public.billiard_points_ledger
  for select to authenticated using (user_id=(select auth.uid()));

drop policy if exists billiard_events_read_participant on public.billiard_match_events;
create policy billiard_events_read_participant on public.billiard_match_events
  for select to authenticated using (
    exists(select 1 from public.billiard_match_players p
      where p.match_id=billiard_match_events.match_id and p.user_id=(select auth.uid()))
  );

drop policy if exists billiard_claims_read_participant on public.billiard_result_claims;
create policy billiard_claims_read_participant on public.billiard_result_claims
  for select to authenticated using (
    exists(select 1 from public.billiard_match_players p
      where p.match_id=billiard_result_claims.match_id and p.user_id=(select auth.uid()))
  );

grant select on public.billiard_matches, public.billiard_match_players,
  public.billiard_invites, public.billiard_points_ledger,
  public.billiard_match_events, public.billiard_result_claims to authenticated;

CREATE OR REPLACE FUNCTION public.billiard_cancel_match(p_match_id uuid, p_reason text DEFAULT 'inactive_or_cancelled'::text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare v_me uuid:=auth.uid(); v_match public.billiard_matches%rowtype; v_count integer;
begin
  if v_me is null then raise exception 'Authentication required'; end if;
  select * into v_match from public.billiard_matches where id=p_match_id for update;
  if not found or v_match.status not in('playing','awaiting_confirmation','disputed') then raise exception 'Match is not active'; end if;
  if not exists(select 1 from public.billiard_match_players where match_id=p_match_id and user_id=v_me) then raise exception 'Not a participant'; end if;
  if v_match.last_activity_at > now()-interval '3 minutes' then raise exception 'لا يمكن إلغاء المباراة قبل مرور 3 دقائق دون نشاط'; end if;
  update public.game_points_wallet w set balance=w.balance+p.points_reserved,updated_at=now()
   from public.billiard_match_players p where p.match_id=p_match_id and p.user_id=w.user_id and not p.points_returned;
  insert into public.billiard_points_ledger(match_id,user_id,delta,reason)
   select p_match_id,p.user_id,p.points_reserved,'billiard_refund' from public.billiard_match_players p where p.match_id=p_match_id and not p.points_returned;
  update public.billiard_match_players set points_returned=true where match_id=p_match_id;
  update public.billiard_matches set status='cancelled',finished_at=now(),result_payload=jsonb_build_object('reason',left(coalesce(p_reason,'inactive_or_cancelled'),200))
   where id=p_match_id;
  return jsonb_build_object('status','cancelled','refunded',true);
end $function$;

CREATE OR REPLACE FUNCTION public.billiard_claim_result(p_match_id uuid, p_winner_id uuid, p_final_state jsonb DEFAULT '{}'::jsonb)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare v_me uuid:=auth.uid(); v_match public.billiard_matches%rowtype; v_first_claim uuid; v_other_claim uuid; v_total bigint; v_count integer;
begin
  if v_me is null then raise exception 'Authentication required'; end if;
  select * into v_match from public.billiard_matches where id=p_match_id for update;
  if not found or v_match.status not in('playing','awaiting_confirmation','disputed') then raise exception 'Match not available for result'; end if;
  if not exists(select 1 from public.billiard_match_players where match_id=p_match_id and user_id=v_me)
   or not exists(select 1 from public.billiard_match_players where match_id=p_match_id and user_id=p_winner_id) then
    raise exception 'Winner must be a match participant';
  end if;
  if pg_catalog.pg_column_size(coalesce(p_final_state,'{}'::jsonb))>8192 then raise exception 'Result too large'; end if;
  insert into public.billiard_result_claims(match_id,user_id,winner_id,final_state)
   values(p_match_id,v_me,p_winner_id,coalesce(p_final_state,'{}'::jsonb))
   on conflict(match_id,user_id) do update set winner_id=excluded.winner_id,final_state=excluded.final_state,created_at=now();
  select count(*) into v_count from public.billiard_result_claims where match_id=p_match_id;
  if v_count<2 then
    update public.billiard_matches set status='awaiting_confirmation',last_activity_at=now() where id=p_match_id;
    return jsonb_build_object('status','awaiting_confirmation');
  end if;
  select winner_id into v_first_claim from public.billiard_result_claims where match_id=p_match_id order by created_at asc,user_id asc limit 1;
  select winner_id into v_other_claim from public.billiard_result_claims where match_id=p_match_id order by created_at desc,user_id desc limit 1;
  if v_first_claim is distinct from v_other_claim then
    update public.billiard_matches set status='disputed',last_activity_at=now() where id=p_match_id;
    return jsonb_build_object('status','disputed');
  end if;
  select sum(points_reserved),count(*) into v_total,v_count from public.billiard_match_players where match_id=p_match_id;
  if v_count<>2 then raise exception 'Invalid player count'; end if;
  update public.game_points_wallet set balance=balance+v_total,updated_at=now() where user_id=p_winner_id;
  insert into public.billiard_points_ledger(match_id,user_id,delta,reason) values(p_match_id,p_winner_id,v_total,'billiard_win');
  update public.billiard_matches set status='completed',winner_id=p_winner_id,finished_at=now(),last_activity_at=now(),result_source='mutual_confirmation'
   where id=p_match_id;
  return jsonb_build_object('status','completed','winner_id',p_winner_id,'prize',v_total);
end $function$;

CREATE OR REPLACE FUNCTION public.billiard_get_my_active_match()
 RETURNS jsonb
 LANGUAGE plpgsql
 STABLE SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare v_me uuid:=auth.uid(); v_match public.billiard_matches%rowtype; v_opponent uuid; v_name text; v_avatar text; v_claims jsonb;
begin
  if v_me is null then raise exception 'Authentication required'; end if;
  select m.* into v_match from public.billiard_matches m
   join public.billiard_match_players p on p.match_id=m.id
   where p.user_id=v_me and m.status in('playing','awaiting_confirmation','disputed')
   order by m.created_at desc limit 1;
  if found then
    select p.user_id into v_opponent from public.billiard_match_players p where p.match_id=v_match.id and p.user_id<>v_me limit 1;
    select coalesce(nullif(display_name,''),nullif(username,''),'لاعب') ,avatar_url
      into v_name,v_avatar from public.profiles where id=v_opponent;
    select coalesce(jsonb_agg(jsonb_build_object('user_id',user_id,'winner_id',winner_id)), '[]'::jsonb)
      into v_claims from public.billiard_result_claims where match_id=v_match.id;
    return jsonb_build_object('status',v_match.status,'match_id',v_match.id,'mode',v_match.mode,
      'entry_points',v_match.entry_points,'winner_id',v_match.winner_id,'turn_user_id',v_match.turn_user_id,
      'turn_number',v_match.turn_number,'last_activity_at',v_match.last_activity_at,
      'opponent_id',v_opponent,'opponent_name',coalesce(v_name,'لاعب'),'opponent_avatar',v_avatar,'claims',v_claims);
  end if;
  if exists(select 1 from public.billiard_queue where user_id=v_me) then
    return jsonb_build_object('status','waiting');
  end if;
  return jsonb_build_object('status','none');
end $function$;

CREATE OR REPLACE FUNCTION public.billiard_join_random(p_entry_points integer)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare
  v_me uuid:=auth.uid(); v_other uuid; v_match uuid; v_me_balance bigint; v_other_balance bigint;
begin
  if v_me is null then raise exception 'Authentication required'; end if;
  if p_entry_points is null or p_entry_points not between 1 and 50 then raise exception 'Entry must be between 1 and 50'; end if;
  perform pg_advisory_xact_lock(pg_catalog.hashtext('billiard_queue_'||p_entry_points::text));
  if exists(select 1 from public.billiard_match_players p join public.billiard_matches m on m.id=p.match_id
    where p.user_id=v_me and m.status in ('playing','awaiting_confirmation','disputed')) then
    raise exception 'You already have an active billiards match';
  end if;
  delete from public.billiard_queue q where q.created_at < now()-interval '10 minutes'
    or exists(select 1 from public.billiard_match_players p join public.billiard_matches m on m.id=p.match_id
      where p.user_id=q.user_id and m.status in('playing','awaiting_confirmation','disputed'));
  delete from public.billiard_queue where user_id=v_me;
  update public.billiard_invites set status='cancelled'
    where inviter_id=v_me and status='pending';
  insert into public.game_points_wallet(user_id,balance) values(v_me,0) on conflict(user_id) do nothing;
  select balance into v_me_balance from public.game_points_wallet where user_id=v_me for update;
  if v_me_balance<p_entry_points then raise exception 'رصيد نقاط الألعاب غير كافٍ'; end if;
  select q.user_id into v_other from public.billiard_queue q
   where q.entry_points=p_entry_points and q.user_id<>v_me
     and not exists(select 1 from public.billiard_match_players p join public.billiard_matches m on m.id=p.match_id
       where p.user_id=q.user_id and m.status in('playing','awaiting_confirmation','disputed'))
   order by q.created_at for update skip locked limit 1;
  if v_other is null then
    insert into public.billiard_queue(user_id,entry_points) values(v_me,p_entry_points);
    return jsonb_build_object('status','waiting','entry_points',p_entry_points);
  end if;
  insert into public.game_points_wallet(user_id,balance) values(v_other,0) on conflict(user_id) do nothing;
  select balance into v_other_balance from public.game_points_wallet where user_id=v_other for update;
  if v_other_balance<p_entry_points then
    delete from public.billiard_queue where user_id=v_other;
    insert into public.billiard_queue(user_id,entry_points) values(v_me,p_entry_points);
    return jsonb_build_object('status','waiting','entry_points',p_entry_points);
  end if;
  delete from public.billiard_queue where user_id in(v_me,v_other);
  update public.billiard_invites set status='cancelled'
    where status='pending' and (inviter_id in(v_me,v_other) or invitee_id in(v_me,v_other));
  update public.game_points_wallet set balance=balance-p_entry_points,updated_at=now() where user_id in(v_me,v_other);
  insert into public.billiard_matches(entry_points,mode,status,turn_user_id)
    values(p_entry_points,'random','playing',v_me) returning id into v_match;
  insert into public.billiard_match_players(match_id,user_id,seat,points_reserved)
    values(v_match,v_me,1,p_entry_points),(v_match,v_other,2,p_entry_points);
  insert into public.billiard_points_ledger(match_id,user_id,delta,reason)
    values(v_match,v_me,-p_entry_points,'billiard_entry'),(v_match,v_other,-p_entry_points,'billiard_entry');
  return jsonb_build_object('status','matched','match_id',v_match,'entry_points',p_entry_points,'opponent_id',v_other);
end $function$;

CREATE OR REPLACE FUNCTION public.billiard_leave_queue()
 RETURNS boolean
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
begin
  if auth.uid() is null then raise exception 'Sign in required'; end if;
  delete from public.billiard_queue where user_id=auth.uid();
  return true;
end;
$function$;

CREATE OR REPLACE FUNCTION public.billiard_respond_invite(p_invite_id uuid, p_accept boolean)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare v_me uuid:=auth.uid(); v_inv public.billiard_invites%rowtype; v_a bigint; v_b bigint; v_match uuid;
begin
  if v_me is null then raise exception 'Authentication required'; end if;
  select * into v_inv from public.billiard_invites where id=p_invite_id for update;
  if not found or v_inv.invitee_id<>v_me then raise exception 'Invitation not found'; end if;
  if v_inv.status<>'pending' or v_inv.expires_at<now() then
    update public.billiard_invites set status='expired' where id=p_invite_id and status='pending';
    raise exception 'Invitation expired or already handled';
  end if;
  if not p_accept then update public.billiard_invites set status='declined' where id=p_invite_id; return jsonb_build_object('status','declined'); end if;
  if exists(select 1 from public.billiard_match_players p join public.billiard_matches m on m.id=p.match_id
    where p.user_id in(v_me,v_inv.inviter_id) and m.status in ('playing','awaiting_confirmation','disputed')) then
    raise exception 'One player already has an active match';
  end if;
  delete from public.billiard_queue where user_id in(v_me,v_inv.inviter_id);
  update public.billiard_invites set status='cancelled'
    where status='pending' and id<>p_invite_id
      and (inviter_id in(v_me,v_inv.inviter_id) or invitee_id in(v_me,v_inv.inviter_id));
  insert into public.game_points_wallet(user_id,balance) values(v_me,0) on conflict(user_id) do nothing;
  insert into public.game_points_wallet(user_id,balance) values(v_inv.inviter_id,0) on conflict(user_id) do nothing;
  perform 1 from public.game_points_wallet where user_id in(v_me,v_inv.inviter_id) order by user_id for update;
  select balance into v_a from public.game_points_wallet where user_id=v_me;
  select balance into v_b from public.game_points_wallet where user_id=v_inv.inviter_id;
  if v_a<v_inv.entry_points or v_b<v_inv.entry_points then raise exception 'One player has insufficient game points'; end if;
  update public.game_points_wallet set balance=balance-v_inv.entry_points,updated_at=now() where user_id in(v_me,v_inv.inviter_id);
  insert into public.billiard_matches(entry_points,mode,status,turn_user_id)
    values(v_inv.entry_points,'friend','playing',v_inv.inviter_id) returning id into v_match;
  insert into public.billiard_match_players(match_id,user_id,seat,points_reserved)
    values(v_match,v_inv.inviter_id,1,v_inv.entry_points),(v_match,v_me,2,v_inv.entry_points);
  insert into public.billiard_points_ledger(match_id,user_id,delta,reason)
    values(v_match,v_inv.inviter_id,-v_inv.entry_points,'billiard_entry'),(v_match,v_me,-v_inv.entry_points,'billiard_entry');
  update public.billiard_invites set status='accepted',match_id=v_match where id=p_invite_id;
  return jsonb_build_object('status','matched','match_id',v_match,'entry_points',v_inv.entry_points,'opponent_id',v_inv.inviter_id);
end $function$;

CREATE OR REPLACE FUNCTION public.billiard_send_invite(p_invitee uuid, p_entry_points integer)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare v_me uuid:=auth.uid(); v_id uuid; v_balance bigint; v_invitee_balance bigint;
begin
  if v_me is null then raise exception 'Authentication required'; end if;
  if p_invitee is null or p_invitee=v_me then raise exception 'Invalid friend'; end if;
  if p_entry_points is null or p_entry_points<1 or p_entry_points>50 then raise exception 'Entry must be between 1 and 50'; end if;
  if not exists(select 1 from public.profiles where id=p_invitee) then raise exception 'Friend not found'; end if;
  if exists(select 1 from public.billiard_match_players p join public.billiard_matches m on m.id=p.match_id
    where p.user_id in(v_me,p_invitee) and m.status in('playing','awaiting_confirmation','disputed')) then
    raise exception 'One player already has an active billiards match';
  end if;
  if exists(select 1 from public.billiard_queue where user_id in(v_me,p_invitee)) then
    raise exception 'Cancel random matchmaking before sending or accepting an invitation';
  end if;
  if exists(select 1 from public.billiard_invites where inviter_id=v_me and invitee_id=p_invitee and status='pending' and expires_at>now()) then
    raise exception 'لديك دعوة معلقة لهذا اللاعب بالفعل';
  end if;
  insert into public.game_points_wallet(user_id,balance) values(v_me,0) on conflict(user_id) do nothing;
  insert into public.game_points_wallet(user_id,balance) values(p_invitee,0) on conflict(user_id) do nothing;
  select balance into v_balance from public.game_points_wallet where user_id=v_me;
  select balance into v_invitee_balance from public.game_points_wallet where user_id=p_invitee;
  if v_balance<p_entry_points then raise exception 'رصيد نقاط الألعاب غير كافٍ'; end if;
  if v_invitee_balance<p_entry_points then raise exception 'رصيد صديقك لا يكفي لقيمة الدخول المختارة'; end if;
  insert into public.billiard_invites(inviter_id,invitee_id,entry_points)
    values(v_me,p_invitee,p_entry_points) returning id into v_id;
  return v_id;
end $function$;

CREATE OR REPLACE FUNCTION public.billiard_settle_match(p_match_id uuid, p_winner_id uuid, p_result jsonb DEFAULT '{}'::jsonb)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare v_match public.billiard_matches%rowtype; v_total bigint; v_players integer;
begin
  if current_setting('request.jwt.claim.role',true) <> 'service_role' then raise exception 'Server authorization required'; end if;
  select * into v_match from public.billiard_matches where id=p_match_id for update;
  if not found or v_match.status<>'playing' then raise exception 'Match not active'; end if;
  if not exists(select 1 from public.billiard_match_players where match_id=p_match_id and user_id=p_winner_id) then raise exception 'Winner is not a participant'; end if;
  select coalesce(sum(points_reserved),0),count(*) into v_total,v_players
    from public.billiard_match_players where match_id=p_match_id;
  if v_players<>2 then raise exception 'Invalid match participants'; end if;
  update public.game_points_wallet set balance=balance+v_total,updated_at=now() where user_id=p_winner_id;
  insert into public.billiard_points_ledger(match_id,user_id,delta,reason)
    values(p_match_id,p_winner_id,v_total,'billiard_win');
  update public.billiard_matches set status='completed',winner_id=p_winner_id,finished_at=now(),
    result_payload=coalesce(p_result,'{}'::jsonb),last_activity_at=now(),result_source='server' where id=p_match_id;
  return jsonb_build_object('status','completed','winner_id',p_winner_id,'prize',v_total);
end $function$;

CREATE OR REPLACE FUNCTION public.billiard_submit_shot(p_match_id uuid, p_angle double precision, p_power double precision, p_ball_state jsonb DEFAULT '{}'::jsonb)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare v_me uuid:=auth.uid(); v_match public.billiard_matches%rowtype; v_next uuid; v_seq bigint;
begin
  if v_me is null then raise exception 'Authentication required'; end if;
  if p_angle is null or p_angle < -6.28319 or p_angle > 6.28319 or p_power is null or p_power < 0.05 or p_power > 1 then raise exception 'Invalid shot';
  end if;
  if pg_catalog.pg_column_size(coalesce(p_ball_state,'{}'::jsonb))>8192 then raise exception 'Invalid game state'; end if;
  select * into v_match from public.billiard_matches where id=p_match_id for update;
  if not found or v_match.status<>'playing' then raise exception 'Match is not active'; end if;
  if v_match.turn_user_id<>v_me then raise exception 'ليس دورك حالياً'; end if;
  select user_id into v_next from public.billiard_match_players where match_id=p_match_id and user_id<>v_me limit 1;
  if v_next is null then raise exception 'Opponent missing'; end if;
  v_seq:=v_match.turn_number+1;
  insert into public.billiard_match_events(match_id,turn_number,actor_id,event_type,payload)
   values(p_match_id,v_seq,v_me,'shot',jsonb_build_object('angle',p_angle,'power',p_power,'ball_state',coalesce(p_ball_state,'{}'::jsonb)));
  update public.billiard_matches set turn_number=v_seq,turn_user_id=v_next,last_activity_at=now() where id=p_match_id;
  return jsonb_build_object('status','shot_saved','turn_number',v_seq,'next_turn_user_id',v_next);
end $function$;

revoke all on function public.billiard_join_random(integer) from public,anon;
revoke all on function public.billiard_leave_queue() from public,anon;
revoke all on function public.billiard_send_invite(uuid,integer) from public,anon;
revoke all on function public.billiard_respond_invite(uuid,boolean) from public,anon;
revoke all on function public.billiard_get_my_active_match() from public,anon;
revoke all on function public.billiard_submit_shot(uuid,double precision,double precision,jsonb) from public,anon;
revoke all on function public.billiard_claim_result(uuid,uuid,jsonb) from public,anon;
revoke all on function public.billiard_cancel_match(uuid,text) from public,anon;
revoke all on function public.billiard_settle_match(uuid,uuid,jsonb) from public,anon,authenticated;

grant execute on function public.billiard_join_random(integer) to authenticated;
grant execute on function public.billiard_leave_queue() to authenticated;
grant execute on function public.billiard_send_invite(uuid,integer) to authenticated;
grant execute on function public.billiard_respond_invite(uuid,boolean) to authenticated;
grant execute on function public.billiard_get_my_active_match() to authenticated;
grant execute on function public.billiard_submit_shot(uuid,double precision,double precision,jsonb) to authenticated;
grant execute on function public.billiard_claim_result(uuid,uuid,jsonb) to authenticated;
grant execute on function public.billiard_cancel_match(uuid,text) to authenticated;
grant execute on function public.billiard_settle_match(uuid,uuid,jsonb) to service_role;

do $$
begin
  if not exists (
    select 1 from pg_publication_tables
    where pubname='supabase_realtime' and schemaname='public'
      and tablename='billiard_match_events'
  ) then
    alter publication supabase_realtime add table public.billiard_match_events;
  end if;
exception when undefined_object then
  null;
end $$;
