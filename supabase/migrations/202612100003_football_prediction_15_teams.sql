-- Reduce the daily football prediction lineup to exactly 15 teams.
alter table public.football_prediction_teams
  drop constraint if exists football_prediction_teams_sort_order_check;
alter table public.football_prediction_teams
  add constraint football_prediction_teams_sort_order_check check (sort_order between 1 and 15);

create or replace function public.admin_create_football_prediction_round(p_title text,p_teams jsonb)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare
  v_admin uuid := auth.uid();
  v_round uuid;
  v_item jsonb;
  v_index integer := 0;
  v_date date := timezone('Asia/Baghdad', now())::date;
begin
  if v_admin is null or not public.is_super_admin() then raise exception 'غير مخوّل لإدارة المسابقة'; end if;
  if p_title is null or char_length(trim(p_title)) not between 3 and 100 then
    raise exception 'عنوان المسابقة غير صحيح';
  end if;
  if jsonb_typeof(p_teams) is distinct from 'array' then
    raise exception 'يجب إدخال قائمة من 15 فريقاً';
  end if;
  if jsonb_array_length(p_teams) <> 15 then
    raise exception 'يجب إدخال 15 فريقاً بالضبط';
  end if;
  if exists(select 1 from public.football_prediction_rounds where status='open') then
    raise exception 'أكمل نتائج المسابقة المفتوحة قبل إنشاء مسابقة جديدة';
  end if;
  if exists(select 1 from public.football_prediction_rounds where round_date=v_date) then
    raise exception 'تم إنشاء مسابقة لهذا اليوم بالفعل';
  end if;
  if exists (
    select 1 from jsonb_array_elements(p_teams) as x(value)
    where length(trim(coalesce(x.value->>'name',''))) not between 2 and 60
  ) then raise exception 'تأكد من أسماء الفرق (2 إلى 60 حرفاً)'; end if;
  if exists (
    select lower(trim(x.value->>'name')) from jsonb_array_elements(p_teams) as x(value)
    group by 1 having count(*) > 1
  ) then raise exception 'أسماء الفرق يجب أن تكون مختلفة'; end if;
  if exists (
    select 1 from jsonb_array_elements(p_teams) as x(value)
    where nullif(trim(coalesce(x.value->>'logo_url','')),'') is not null
      and trim(x.value->>'logo_url') !~ '^https://'
  ) then raise exception 'رابط صورة الفريق يجب أن يبدأ بـ https://'; end if;

  insert into public.football_prediction_rounds(round_date,title,created_by)
    values(v_date,trim(p_title),v_admin) returning id into v_round;
  for v_item in select value from jsonb_array_elements(p_teams)
  loop
    v_index := v_index + 1;
    insert into public.football_prediction_teams(round_id,name,logo_url,sort_order)
      values(v_round,trim(v_item->>'name'),
        nullif(trim(coalesce(v_item->>'logo_url','')),''),v_index);
  end loop;
  return jsonb_build_object('round_id',v_round,'round_date',v_date,'team_count',v_index,
    'entry_fee',5000,'prize_amount',25000,'required_picks',5);
end;
$$;
