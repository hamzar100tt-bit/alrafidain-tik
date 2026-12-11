create or replace function public.admin_cancel_empty_football_prediction_round()
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_admin uuid := auth.uid();
  v_round_id uuid;
  v_ticket_count integer;
begin
  if v_admin is null or not public.is_super_admin() then
    raise exception 'غير مخوّل لإدارة المسابقة';
  end if;

  select id into v_round_id
  from public.football_prediction_rounds
  where status = 'open'
  order by round_date desc, created_at desc
  limit 1
  for update;

  if v_round_id is null then
    raise exception 'لا توجد جولة مفتوحة لإلغائها';
  end if;

  select count(*) into v_ticket_count
  from public.football_prediction_tickets
  where round_id = v_round_id;

  if v_ticket_count > 0 then
    raise exception 'لا يمكن إلغاء الجولة: توجد وصولات مشاركة بالفعل';
  end if;

  delete from public.football_prediction_rounds where id = v_round_id;

  return jsonb_build_object(
    'cancelled', true,
    'round_id', v_round_id,
    'tickets_cancelled', 0
  );
end;
$$;

revoke all on function public.admin_cancel_empty_football_prediction_round() from public, anon;
grant execute on function public.admin_cancel_empty_football_prediction_round() to authenticated;
