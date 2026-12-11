-- Ranked public video feed: most-viewed videos first, newest first for ties.
-- Private videos are returned only to their owner.
create or replace function public.get_ranked_videos_feed(
  p_limit integer default 2,
  p_offset integer default 0
)
returns jsonb
language sql
stable
security definer
set search_path = ''
as $$
  select coalesce(
    jsonb_agg(to_jsonb(feed_row) order by feed_row.view_count desc, feed_row.created_at desc),
    '[]'::jsonb
  )
  from (
    select
      v.id,
      v.caption,
      v.video_url,
      v.storage_path,
      v.user_id,
      v.media_type,
      v.visibility,
      v.created_at,
      coalesce(p.display_name, '') as display_name,
      coalesce(p.username, '') as username,
      p.avatar_url,
      count(vw.id)::bigint as view_count
    from public.videos v
    left join public.video_views vw on vw.video_id = v.id
    left join public.profiles p on p.id = v.user_id
    where coalesce(v.visibility, 'public') = 'public'
       or v.user_id = auth.uid()
    group by v.id, p.display_name, p.username, p.avatar_url
    order by count(vw.id) desc, v.created_at desc
    limit greatest(1, least(coalesce(p_limit, 2), 20))
    offset greatest(coalesce(p_offset, 0), 0)
  ) as feed_row;
$$;

revoke all on function public.get_ranked_videos_feed(integer, integer) from public, anon;
grant execute on function public.get_ranked_videos_feed(integer, integer) to anon, authenticated;

notify pgrst, 'reload schema';
