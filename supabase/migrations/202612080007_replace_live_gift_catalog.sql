-- Replace the old live gift catalog with the user-approved names and diamond prices.
update public.live_gift_catalog
set enabled = false
where gift_key in ('coffee_cup','horse','bouquet','golden_lion','galaxy');

insert into public.live_gift_catalog (gift_key, display_name, emoji, enabled, coin_cost) values
 ('rose','وردة','🌹',true,1),
 ('clap','قفاز','👏',true,5),
 ('heart','قلب','❤️',true,10),
 ('gift_box','صندوق','🎁',true,25),
 ('balloon','بالون','🎈',true,30),
 ('butterfly','فراشة','🦋',true,50),
 ('giraffe','زرافة','🦒',true,500),
 ('eagle','نسر','🦅',true,400),
 ('crown','تاج','👑',true,100),
 ('tiger','نمر','🐅',true,3000),
 ('lion','أسد','🦁',true,10000),
 ('dragon','تنين','🐉',true,10000),
 ('sports_car','سيارة','🏎️',true,5000),
 ('phoenix','تنين طائر','🐉',true,2500),
 ('rocket','صاروخ','🚀',true,5000),
 ('castle','قصر الرافدين','🏰',true,20000)
on conflict (gift_key) do update set
 display_name=excluded.display_name,
 emoji=excluded.emoji,
 enabled=true,
 coin_cost=excluded.coin_cost;
