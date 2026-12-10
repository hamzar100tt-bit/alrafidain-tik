-- Return real view totals for a bounded set of profile posts.
-- Public posts are visible to everyone; private posts are visible only to their owner.
create or replace function public.get_video_view_counts(p_video_ids uuid[])
returns table(video_id uuid, view_count bigint)
language sql
stable
security definer
set search_path = ''
as $$
  select
    v.id as video_id,
    count(vw.id)::bigint as view_count
  from public.videos v
  left join public.video_views vw on vw.video_id = v.id
  where v.id = any(coalesce(p_video_ids, '{}'::uuid[]))
    and (
      coalesce(v.visibility, 'public') = 'public'
      or v.user_id = auth.uid()
    )
  group by v.id;
$$;

revoke all on function public.get_video_view_counts(uuid[]) from public;
grant execute on function public.get_video_view_counts(uuid[]) to anon, authenticated;

notify pgrst, 'reload schema';
