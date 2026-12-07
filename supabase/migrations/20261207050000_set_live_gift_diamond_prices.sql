-- User-facing prices for the existing wallet-backed live gift catalog.
-- The rose is the entry-level gift; the lion is the signature 1,000-diamond gift.
update public.live_gift_catalog
set coin_cost = case gift_key
  when 'rose' then 1
  when 'clap' then 5
  when 'heart' then 5
  when 'gift_box' then 8
  when 'balloon' then 5
  when 'butterfly' then 9
  when 'giraffe' then 100
  when 'horse' then 100
  when 'lion' then 1000
  when 'crown' then 500
  when 'tiger' then 800
  when 'dragon' then 2000
  when 'sports_car' then 5000
  when 'rocket' then 7500
  when 'castle' then 10000
  when 'golden_lion' then 15000
  when 'phoenix' then 25000
  when 'galaxy' then 50000
  else coin_cost
end
where gift_key in (
  'rose','clap','heart','gift_box','balloon','butterfly','giraffe','horse',
  'lion','crown','tiger','dragon','sports_car','rocket','castle','golden_lion',
  'phoenix','galaxy'
);