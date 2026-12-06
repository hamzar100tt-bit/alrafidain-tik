create or replace function public.create_coin_topup_request(
  p_coins bigint,
  p_amount_iqd bigint,
  p_payment_method text default 'mastercard',
  p_provider_reference text default null
) returns uuid
language plpgsql security definer set search_path = ''
as $$
declare v_user uuid := auth.uid(); v_id uuid;
begin
  if v_user is null then raise exception 'يجب تسجيل الدخول'; end if;
  if p_coins < 1 or p_coins > 1000000 or p_amount_iqd < 1 then raise exception 'قيمة الشحن غير صحيحة'; end if;
  if p_payment_method not in ('mastercard','zaincash','manual') then raise exception 'طريقة الدفع غير مدعومة'; end if;
  insert into public.coin_topup_requests(user_id,payment_method,coins,amount_iqd,provider_reference)
  values(v_user,p_payment_method,p_coins,p_amount_iqd,nullif(left(coalesce(p_provider_reference,''),120),''))
  returning id into v_id;
  return v_id;
end;
$$;

create or replace function public.review_coin_topup_request(
  p_request_id uuid,
  p_action text,
  p_note text default ''
) returns void
language plpgsql security definer set search_path = ''
as $$
declare v_req public.coin_topup_requests%rowtype;
begin
  if not public.is_admin() then raise exception 'غير مصرح'; end if;
  if p_action not in ('approve','reject') then raise exception 'الإجراء غير صحيح'; end if;
  select * into v_req from public.coin_topup_requests where id=p_request_id for update;
  if not found then raise exception 'طلب الشحن غير موجود'; end if;
  if v_req.status <> 'pending' then raise exception 'تمت مراجعة هذا الطلب مسبقاً'; end if;
  if p_action='approve' then
    update public.profiles set coin_balance=coin_balance+v_req.coins where id=v_req.user_id;
    insert into public.coin_ledger(user_id,amount,transaction_type,reference_id,description)
    values(v_req.user_id,v_req.coins,'topup',v_req.id,'اعتماد طلب شحن يدوي');
    update public.coin_topup_requests set status='approved',reviewed_at=now(),reviewed_by=auth.uid(),verified_at=now()
    where id=p_request_id;
  else
    update public.coin_topup_requests set status='rejected',reviewed_at=now(),reviewed_by=auth.uid()
    where id=p_request_id;
  end if;
end;
$$;

create or replace function public.admin_grant_coins(
  p_user_id uuid,
  p_coins bigint,
  p_note text default 'شحن يدوي من الإدارة'
) returns void
language plpgsql security definer set search_path = ''
as $$
begin
  if not public.is_admin() then raise exception 'غير مصرح'; end if;
  if p_user_id is null or p_coins < 1 or p_coins > 1000000 then raise exception 'الحساب أو الكمية غير صحيحة'; end if;
  update public.profiles set coin_balance=coin_balance+p_coins where id=p_user_id;
  if not found then raise exception 'الحساب غير موجود'; end if;
  insert into public.coin_ledger(user_id,amount,transaction_type,description)
  values(p_user_id,p_coins,'admin_adjustment',left(coalesce(p_note,'شحن يدوي من الإدارة'),200));
end;
$$;

revoke all on function public.create_coin_topup_request(bigint,bigint,text,text) from public, anon;
grant execute on function public.create_coin_topup_request(bigint,bigint,text,text) to authenticated;
revoke all on function public.review_coin_topup_request(uuid,text,text) from public, anon;
grant execute on function public.review_coin_topup_request(uuid,text,text) to authenticated;
revoke all on function public.admin_grant_coins(uuid,bigint,text) from public, anon;
grant execute on function public.admin_grant_coins(uuid,bigint,text) to authenticated;
