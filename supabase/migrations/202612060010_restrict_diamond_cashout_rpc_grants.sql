-- Restrict cashout RPCs to authenticated callers; anon has no legitimate use here.
revoke all on function public.request_diamond_cashout(bigint) from public, anon;
grant execute on function public.request_diamond_cashout(bigint) to authenticated, service_role;

-- Cashout review is an authenticated admin operation, never an anonymous RPC.
revoke all on function public.review_diamond_cashout(uuid, text, text) from public, anon;
grant execute on function public.review_diamond_cashout(uuid, text, text) to authenticated, service_role;
