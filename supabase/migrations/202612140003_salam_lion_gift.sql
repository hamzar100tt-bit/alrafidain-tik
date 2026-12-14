-- Add a separate custom live gift using the user's supplied portrait artwork.
insert into public.live_gift_catalog (gift_key, display_name, emoji, enabled, coin_cost)
values ('darkness_lion', 'أسد الظلام', '🦁', true, 30000)
on conflict (gift_key) do update set
  display_name = excluded.display_name,
  emoji = excluded.emoji,
  enabled = true,
  coin_cost = excluded.coin_cost;
