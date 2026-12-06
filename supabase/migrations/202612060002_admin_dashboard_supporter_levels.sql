-- Admin-only dashboard and supporter levels for Alrafidain Tik.
insert into public.admin_roles(user_id, role)
values ('b4bc6de4-5df5-4f8c-a22b-d4a03797fddd'::uuid, 'super_admin')
on conflict (user_id) do update set role = excluded.role;

create or replace function public.refresh_account_level(p_user_id uuid)
returns void language plpgsql security definer set search_path = ''
as $$
declare v_is_admin boolean;
begin
  select exists(select 1 from public.admin_roles r where r.user_id=p_user_id) into v_is_admin;
  update public.profiles
  set level_points=coalesce(recharge_points,0)+coalesce(support_points,0),
      account_level=case when v_is_admin then 90
        else least(100,1+((coalesce(recharge_points,0)+coalesce(support_points,0))/1000)::integer) end
  where id=p_user_id;
end;
$$;

select public.refresh_account_level('b4bc6de4-5df5-4f8c-a22b-d4a03797fddd'::uuid);

revoke update on table public.profiles from authenticated;
grant update (username, display_name, bio, avatar_url) on table public.profiles to authenticated;

create or replace function public.admin_dashboard_stats()
returns jsonb language plpgsql stable security definer set search_path = ''
as $$
declare v_result jsonb;
begin
  if not public.is_admin() then raise exception 'غير مصرح'; end if;
  select jsonb_build_object(
    'users',(select count(*) from auth.users),
    'videos',(select count(*) from public.videos),
    'views',(select count(*) from public.video_views),
    'live_rooms',(select count(*) from public.live_rooms where is_live=true),
    'gifts',(select count(*) from public.live_gift_transactions),
    'top_supporters',coalesce((
      select jsonb_agg(jsonb_build_object('id',p.id,'username',p.username,
        'display_name',p.display_name,'support_points',p.support_points,'account_level',p.account_level)
        order by p.support_points desc)
      from (select id,username,display_name,support_points,account_level
        from public.profiles order by support_points desc limit 10) p
    ),'[]'::jsonb)
  ) into v_result;
  return v_result;
end;
$$;
revoke all on function public.admin_dashboard_stats() from public, anon;
grant execute on function public.admin_dashboard_stats() to authenticated;
