-- Expand the live gift ladder up to 10,000 diamonds.
-- Keeps the existing send_live_gift RPC, wallet, ledger and transaction tables.
update public.live_gift_catalog
set coin_cost = case gift_key
  when 'golden_lion' then 3000
  when 'phoenix' then 6500
  when 'galaxy' then 9000
  else coin_cost
end
where gift_key in ('golden_lion', 'phoenix', 'galaxy');

insert into public.live_gift_catalog
  (gift_key, display_name, emoji, enabled, coin_cost)
values
  ('coffee_cup', 'فنجان قهوة', '☕', true, 50),
  ('eagle', 'النسر الذهبي', '🦅', true, 200),
  ('bouquet', 'باقة ورد', '💐', true, 300)
on conflict (gift_key) do update set
  display_name = excluded.display_name,
  emoji = excluded.emoji,
  enabled = true,
  coin_cost = excluded.coin_cost;
