-- Trigger-only helper: never expose it as a callable Data API RPC.
revoke all on function public.apply_received_gift_level_points() from public, anon, authenticated;
