-- Allow the challenger to cancel only their own pending invitation.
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
  if v_battle.challenger_id <> v_user then
    raise exception 'فقط مرسل الدعوة يستطيع إلغاءها';
  end if;
  if v_battle.status <> 'pending' then
    raise exception 'لا يمكن إلغاء التحدي بعد بدءه أو انتهاء الدعوة';
  end if;

  update public.live_battles
  set status = 'cancelled', updated_at = now()
  where id = p_battle_id;

  return 'cancelled';
end;
$$;

revoke all on function public.cancel_live_battle_invite(uuid) from public, anon;
grant execute on function public.cancel_live_battle_invite(uuid) to authenticated;
notify pgrst, 'reload schema';
