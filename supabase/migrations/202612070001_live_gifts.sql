-- Extend the existing wallet-backed live gift catalog and enable Realtime delivery.
-- Gift spending, recipient credit, platform share and ledger entries stay in the existing send_live_gift RPC.

insert into public.live_gift_catalog (gift_key, display_name, emoji, enabled, coin_cost) values
  ('tiger', 'نمر ملكي', '🐅', true, 1500),
  ('golden_lion', 'الأسد الذهبي', '🦁', true, 15000),
  ('phoenix', 'طائر العنقاء', '🦅', true, 25000),
  ('galaxy', 'مجرة الرافدين', '🌌', true, 50000)
on conflict (gift_key) do update set
  display_name = excluded.display_name,
  emoji = excluded.emoji,
  enabled = true,
  coin_cost = excluded.coin_cost;

do $$
begin
  if exists (select 1 from pg_publication where pubname = 'supabase_realtime')
     and not exists (
       select 1
       from pg_publication_tables
       where pubname = 'supabase_realtime'
         and schemaname = 'public'
         and tablename = 'live_gift_transactions'
     ) then
    alter publication supabase_realtime add table public.live_gift_transactions;
  end if;
end;
$$;
