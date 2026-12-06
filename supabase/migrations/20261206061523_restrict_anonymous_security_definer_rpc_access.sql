-- Prevent anonymous/public callers from invoking privileged SECURITY DEFINER RPCs.
-- Authenticated calls remain available for the app; each function keeps its own
-- authorization checks (super-admin, admin, or signed-in user) in its body.

REVOKE EXECUTE ON FUNCTION public.admin_dashboard_summary() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.admin_dashboard_summary() TO authenticated, service_role;

REVOKE EXECUTE ON FUNCTION public.admin_grant_role(uuid, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.admin_grant_role(uuid, text) TO authenticated, service_role;

REVOKE EXECUTE ON FUNCTION public.admin_revoke_role(uuid) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.admin_revoke_role(uuid) TO authenticated, service_role;

REVOKE EXECUTE ON FUNCTION public.admin_search_users(text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.admin_search_users(text) TO authenticated, service_role;

REVOKE EXECUTE ON FUNCTION public.admin_set_account_status(uuid, text, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.admin_set_account_status(uuid, text, text) TO authenticated, service_role;

REVOKE EXECUTE ON FUNCTION public.admin_set_vip(uuid, timestamptz) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.admin_set_vip(uuid, timestamptz) TO authenticated, service_role;

REVOKE EXECUTE ON FUNCTION public.create_coin_topup_request(text, bigint, bigint, text, text) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.create_coin_topup_request(text, bigint, bigint, text, text) TO authenticated, service_role;

REVOKE EXECUTE ON FUNCTION public.is_admin() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.is_admin() TO authenticated, service_role;

REVOKE EXECUTE ON FUNCTION public.is_super_admin() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.is_super_admin() TO authenticated, service_role;

REVOKE EXECUTE ON FUNCTION public.join_live_room_speaker(text, integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.join_live_room_speaker(text, integer) TO authenticated, service_role;

REVOKE EXECUTE ON FUNCTION public.review_coin_topup(uuid, boolean) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.review_coin_topup(uuid, boolean) TO authenticated, service_role;

REVOKE EXECUTE ON FUNCTION public.send_live_gift(text, uuid, text, integer) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.send_live_gift(text, uuid, text, integer) TO authenticated, service_role;
