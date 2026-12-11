-- Align the native app compatibility RPCs with the canonical table
-- used by the LiveKit token issuer: live_video_guest_requests.
create or replace function public.request_live_room_guest(p_room_key text)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare v_result jsonb;
begin
  v_result := public.request_live_video_guest(p_room_key);
  return jsonb_build_object(
    'ok', true,
    'status', coalesce(v_result->>'status','pending'),
    'request_id', v_result->>'request_id'
  );
end;
$$;

create or replace function public.decide_live_room_guest(
  p_room_key text, p_guest_user_id uuid, p_approve boolean
)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare
  v_room_id uuid;
  v_request_id uuid;
  v_status text;
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  select id into v_room_id from public.live_rooms
    where room_key=p_room_key and is_live=true and owner_id=auth.uid();
  if v_room_id is null then raise exception 'Only the live host can approve guests'; end if;
  select id into v_request_id from public.live_video_guest_requests
    where room_id=v_room_id and requester_id=p_guest_user_id and status='pending'
    order by created_at desc limit 1 for update;
  if v_request_id is null then raise exception 'Guest request not found or already handled'; end if;
  v_status := public.respond_live_video_guest_request(v_request_id,p_approve);
  return jsonb_build_object(
    'ok', v_status in ('approved','declined'),
    'status', case when v_status='declined' then 'rejected' else v_status end
  );
end;
$$;

create or replace function public.remove_live_room_guest(p_room_key text,p_guest_user_id uuid)
returns jsonb language plpgsql security definer set search_path = ''
as $$
declare v_status text;
begin
  v_status := public.leave_live_video_guest(p_room_key,p_guest_user_id);
  return jsonb_build_object('ok',true,'status',v_status);
end;
$$;

revoke all on function public.request_live_room_guest(text) from public, anon;
revoke all on function public.decide_live_room_guest(text,uuid,boolean) from public, anon;
revoke all on function public.remove_live_room_guest(text,uuid) from public, anon;
grant execute on function public.request_live_room_guest(text) to authenticated;
grant execute on function public.decide_live_room_guest(text,uuid,boolean) to authenticated;
grant execute on function public.remove_live_room_guest(text,uuid) to authenticated;

-- Remove the temporary, incompatible table created during the initial repair.
drop table if exists public.live_room_guest_requests;
notify pgrst, 'reload schema';
