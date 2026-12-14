-- Preview branch migration: independent Dark Lion gift.
-- Apply this migration to the preview Supabase project before testing.
insert into public.live_gift_catalog (gift_key, display_name, emoji, enabled, coin_cost)
values ('dark_lion', 'أسد الظلام', '🌑', true, 30000)
on conflict (gift_key) do update set
  display_name = excluded.display_name,
  emoji = excluded.emoji,
  enabled = true,
  coin_cost = excluded.coin_cost;
