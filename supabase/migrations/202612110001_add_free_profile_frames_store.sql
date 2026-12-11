-- متجر إطارات الحساب المجاني للرافدين تيك
create table if not exists public.profile_frames (
  id text primary key,
  name text not null,
  description text not null default '',
  frame_style text not null,
  sort_order integer not null default 0,
  is_active boolean not null default true
);
alter table public.profile_frames enable row level security;
drop policy if exists "Anyone can view active profile frames" on public.profile_frames;
create policy "Anyone can view active profile frames"
  on public.profile_frames for select using (is_active = true);
alter table public.profiles
  add column if not exists profile_frame_id text references public.profile_frames(id) on delete set null;
insert into public.profile_frames (id,name,description,frame_style,sort_order,is_active) values
('classic-gold','ذهبي','إطار ذهبي أنيق','gold',1,true),
('royal-purple','ملكي','إطار بنفسجي ملكي','purple',2,true),
('ruby-red','ياقوت','إطار أحمر لامع','ruby',3,true),
('ocean-blue','محيط','إطار أزرق هادئ','ocean',4,true),
('emerald','زمرد','إطار أخضر زمردي','emerald',5,true),
('rose-pink','وردي','إطار وردي ناعم','rose',6,true),
('neon-cyan','نيون','إطار سماوي مضيء','neon',7,true),
('iraq-pride','العراق','إطار بألوان العلم العراقي','iraq',8,true)
on conflict (id) do update set name=excluded.name, description=excluded.description,
 frame_style=excluded.frame_style, sort_order=excluded.sort_order, is_active=true;
