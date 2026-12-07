create or replace function public.get_live_gift_room_stats(p_room_key text)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user_id uuid := auth.uid();
  v_room_id uuid;
  v_stats jsonb;
begin
  if v_user_id is null then
    raise exception 'Authentication required';
  end if;

  select r.id into v_room_id
  from public.live_rooms r
  where r.room_key = p_room_key and r.is_live = true
  limit 1;

  if v_room_id is null then
    return jsonb_build_object(
      'total_diamonds', 0, 'gift_count', 0, 'gift_units', 0,
      'supporter_count', 0, 'my_sent_diamonds', 0,
      'my_received_diamonds', 0, 'my_sent_gift_count', 0,
      'my_received_gift_count', 0, 'top_supporters', '[]'::jsonb
    );
  end if;

  with gift_rows as (
    select t.sender_id, t.receiver_id, t.quantity,
      coalesce(abs(spend.amount), t.quantity::bigint * coalesce(g.coin_cost, 0)::bigint)::bigint as total_cost
    from public.live_gift_transactions t
    join public.live_gift_catalog g on g.gift_key = t.gift_key
    left join public.coin_ledger spend
      on spend.reference_id = t.id and spend.transaction_type = 'gift_spend'
    where t.room_id = v_room_id
  ),
  room_totals as (
    select coalesce(sum(total_cost), 0)::bigint as total_diamonds,
      count(*)::bigint as gift_count,
      coalesce(sum(quantity), 0)::bigint as gift_units,
      count(distinct sender_id)::bigint as supporter_count
    from gift_rows
  ),
  personal_totals as (
    select
      coalesce(sum(total_cost) filter (where sender_id = v_user_id), 0)::bigint as my_sent_diamonds,
      coalesce(sum(total_cost) filter (where receiver_id = v_user_id), 0)::bigint as my_received_diamonds,
      count(*) filter (where sender_id = v_user_id)::bigint as my_sent_gift_count,
      count(*) filter (where receiver_id = v_user_id)::bigint as my_received_gift_count
    from gift_rows
  ),
  top_supporters as (
    select gr.sender_id,
      coalesce(max(nullif(p.display_name, '')), max(nullif(p.username, '')), 'مستخدم') as display_name,
      max(p.avatar_url) as avatar_url,
      sum(gr.total_cost)::bigint as diamonds,
      count(*)::bigint as gift_count
    from gift_rows gr
    left join public.profiles p on p.id = gr.sender_id
    group by gr.sender_id
    order by diamonds desc, gift_count desc
    limit 3
  )
  select jsonb_build_object(
    'total_diamonds', (select total_diamonds from room_totals),
    'gift_count', (select gift_count from room_totals),
    'gift_units', (select gift_units from room_totals),
    'supporter_count', (select supporter_count from room_totals),
    'my_sent_diamonds', (select my_sent_diamonds from personal_totals),
    'my_received_diamonds', (select my_received_diamonds from personal_totals),
    'my_sent_gift_count', (select my_sent_gift_count from personal_totals),
    'my_received_gift_count', (select my_received_gift_count from personal_totals),
    'top_supporters', coalesce((
      select jsonb_agg(jsonb_build_object(
        'user_id', sender_id, 'display_name', display_name,
        'avatar_url', avatar_url, 'diamonds', diamonds, 'gift_count', gift_count
      ) order by diamonds desc, gift_count desc)
      from top_supporters
    ), '[]'::jsonb)
  ) into v_stats;

  return v_stats;
end;
$$;

revoke all on function public.get_live_gift_room_stats(text) from public, anon;
grant execute on function public.get_live_gift_room_stats(text) to authenticated;
