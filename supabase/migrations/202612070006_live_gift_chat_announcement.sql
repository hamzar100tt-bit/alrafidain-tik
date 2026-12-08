-- Write a gift announcement into the live chat when a gift transaction commits.
create or replace function public.post_live_gift_chat_announcement()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_room_key text;
  v_sender_name text;
  v_receiver_name text;
  v_gift_name text;
  v_gift_emoji text;
begin
  select room_key into v_room_key from public.live_rooms where id = new.room_id;
  select coalesce(nullif(display_name, ''), nullif(username, ''), 'مستخدم')
    into v_sender_name from public.profiles where id = new.sender_id;
  select coalesce(nullif(display_name, ''), nullif(username, ''), 'صاحب البث')
    into v_receiver_name from public.profiles where id = new.receiver_id;
  select coalesce(display_name, 'هدية'), coalesce(emoji, '🎁')
    into v_gift_name, v_gift_emoji
    from public.live_gift_catalog where gift_key = new.gift_key;

  if v_room_key is not null then
    insert into public.live_chat_messages(room_key, user_id, body)
    values (
      v_room_key,
      new.sender_id,
      'تم إهداء ' || coalesce(v_gift_name, 'هدية') || ' ' ||
      coalesce(v_gift_emoji, '🎁') || ' إلى ' ||
      coalesce(v_receiver_name, 'صاحب البث')
    );
  end if;
  return new;
end;
$$;

drop trigger if exists live_gift_chat_announcement on public.live_gift_transactions;
create trigger live_gift_chat_announcement
after insert on public.live_gift_transactions
for each row execute function public.post_live_gift_chat_announcement();
