create table if not exists public.account_bans (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.profiles(id) on delete cascade,
  reason text not null,
  duration_key text not null check (duration_key in ('hour','month','year','permanent')),
  starts_at timestamptz not null default now(),
  expires_at timestamptz,
  lifted_at timestamptz,
  lifted_by uuid references auth.users(id),
  created_by uuid not null references auth.users(id),
  created_at timestamptz not null default now()
);
create index if not exists account_bans_user_active_idx on public.account_bans(user_id, expires_at desc) where lifted_at is null;
alter table public.account_bans enable row level security;
drop policy if exists "Users read own account ban" on public.account_bans;
create policy "Users read own account ban" on public.account_bans for select to authenticated
using (user_id = (select auth.uid()) or public.is_admin());
revoke insert, update, delete on public.account_bans from anon, authenticated;
grant select on public.account_bans to authenticated;

create or replace function public.admin_set_account_ban(p_user_id uuid,p_duration text,p_reason text)
returns uuid language plpgsql security definer set search_path = ''
as $$
declare v_id uuid; v_expiry timestamptz;
begin
 if not public.is_admin() then raise exception 'غير مصرح'; end if;
 if p_user_id = auth.uid() then raise exception 'لا يمكنك حظر حسابك'; end if;
 if p_duration not in ('hour','month','year','permanent') then raise exception 'مدة الحظر غير صحيحة'; end if;
 if length(trim(coalesce(p_reason,''))) < 3 then raise exception 'اكتب سبب الحظر'; end if;
 if not exists(select 1 from public.profiles where id=p_user_id) then raise exception 'الحساب غير موجود'; end if;
 update public.account_bans set lifted_at=now(),lifted_by=auth.uid()
 where user_id=p_user_id and lifted_at is null and (expires_at is null or expires_at>now());
 v_expiry := case p_duration when 'hour' then now()+interval '1 hour'
   when 'month' then now()+interval '1 month' when 'year' then now()+interval '1 year' else null end;
 insert into public.account_bans(user_id,reason,duration_key,expires_at,created_by)
 values(p_user_id,trim(p_reason),p_duration,v_expiry,auth.uid()) returning id into v_id;
 return v_id;
end; $$;
create or replace function public.admin_lift_account_ban(p_user_id uuid)
returns void language plpgsql security definer set search_path = ''
as $$
begin
 if not public.is_admin() then raise exception 'غير مصرح'; end if;
 update public.account_bans set lifted_at=now(),lifted_by=auth.uid()
 where user_id=p_user_id and lifted_at is null and (expires_at is null or expires_at>now());
 if not found then raise exception 'لا يوجد حظر فعال لهذا الحساب'; end if;
end; $$;
create or replace function public.admin_get_account_ban(p_user_id uuid)
returns table(id uuid,reason text,duration_key text,expires_at timestamptz,created_at timestamptz)
language plpgsql security definer set search_path = ''
as $$
begin
 if not public.is_admin() then raise exception 'غير مصرح'; end if;
 return query select b.id,b.reason,b.duration_key,b.expires_at,b.created_at
 from public.account_bans b where b.user_id=p_user_id and b.lifted_at is null
 and (b.expires_at is null or b.expires_at>now()) order by b.created_at desc limit 1;
end; $$;
revoke all on function public.admin_set_account_ban(uuid,text,text) from public,anon;
revoke all on function public.admin_lift_account_ban(uuid) from public,anon;
revoke all on function public.admin_get_account_ban(uuid) from public,anon;
grant execute on function public.admin_set_account_ban(uuid,text,text),public.admin_lift_account_ban(uuid),public.admin_get_account_ban(uuid) to authenticated;
