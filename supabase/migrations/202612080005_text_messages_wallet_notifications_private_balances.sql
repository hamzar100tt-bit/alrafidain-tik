-- Text-only direct messages, wallet notifications, and private wallet/profile counters.

-- Direct messages only contain a text body. Prevent blank, oversized, and self-directed messages.
alter table public.messages
  add constraint messages_body_length_check
    check (length(trim(body)) between 1 and 2000),
  add constraint messages_no_self_message_check
    check (sender_id <> receiver_id);

drop policy if exists "Users send messages as themselves" on public.messages;
create policy "Users send messages as themselves"
on public.messages for insert to authenticated
with check (
  auth.uid() = sender_id
  and sender_id <> receiver_id
  and length(trim(body)) between 1 and 2000
);

create index if not exists messages_conversation_created_idx
  on public.messages(sender_id, receiver_id, created_at);

-- In-app notification inbox. No client-side INSERT: rows are produced by trusted DB triggers.
create table if not exists public.notifications (
  id uuid primary key default gen_random_uuid(),
  recipient_id uuid not null references public.profiles(id) on delete cascade,
  actor_id uuid null,
  kind text not null,
  title text not null,
  body text not null,
  coin_amount bigint null,
  amount_iqd bigint null,
  reference_id uuid null,
  video_id uuid null references public.videos(id) on delete set null,
  created_at timestamptz not null default now(),
  read_at timestamptz null,
  constraint notifications_actor_id_fkey
    foreign key (actor_id) references public.profiles(id) on delete set null
);

create index if not exists notifications_recipient_created_idx
  on public.notifications(recipient_id, created_at desc);

alter table public.notifications enable row level security;

drop policy if exists "Users read their own notifications" on public.notifications;
create policy "Users read their own notifications"
on public.notifications for select to authenticated
using (recipient_id = auth.uid());

drop policy if exists "Users mark their own notifications read" on public.notifications;
create policy "Users mark their own notifications read"
on public.notifications for update to authenticated
using (recipient_id = auth.uid())
with check (recipient_id = auth.uid());

revoke all on table public.notifications from anon, authenticated;
grant select on table public.notifications to authenticated;
grant update (read_at) on table public.notifications to authenticated;

-- Generate the in-app wallet alert from the ledger so both manual admin top-ups
-- and approved payment requests produce the same notification exactly once.
create or replace function public.notify_wallet_ledger_change()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_coins bigint := abs(new.amount);
  v_amount_iqd bigint;
  v_title text;
  v_body text;
  v_kind text;
begin
  if new.transaction_type not in ('admin_adjustment', 'topup') or new.amount = 0 then
    return new;
  end if;

  if new.amount > 0 then
    if new.transaction_type = 'topup' and new.reference_id is not null then
      select coalesce(r.amount_iqd, v_coins * 20)
        into v_amount_iqd
      from public.coin_topup_requests r
      where r.id = new.reference_id and r.user_id = new.user_id;
      if v_amount_iqd is null then
        v_amount_iqd := v_coins * 20;
      end if;
    else
      -- Recharge packages in the app use 20 Iraqi dinars per diamond.
      v_amount_iqd := v_coins * 20;
    end if;

    v_kind := 'wallet_topup';
    v_title := 'تم شحن محفظتك';
    v_body := 'تم شحن محفظتك بـ ' ||
      to_char(v_coins, 'FM999,999,999,999') ||
      ' ماسة. قيمة الشحن ' ||
      to_char(v_amount_iqd, 'FM999,999,999,999') ||
      ' دينار عراقي.';
  else
    v_amount_iqd := null;
    v_kind := 'wallet_withdrawal';
    v_title := 'تعديل على رصيد محفظتك';
    v_body := 'تم سحب ' ||
      to_char(v_coins, 'FM999,999,999,999') ||
      ' ماسة من محفظتك بواسطة الإدارة.';
  end if;

  insert into public.notifications (
    recipient_id, actor_id, kind, title, body,
    coin_amount, amount_iqd, reference_id
  ) values (
    new.user_id, auth.uid(), v_kind, v_title, v_body,
    v_coins, v_amount_iqd, new.reference_id
  );

  return new;
end;
$$;

revoke all on function public.notify_wallet_ledger_change() from public, anon, authenticated;

drop trigger if exists coin_ledger_wallet_notification on public.coin_ledger;
create trigger coin_ledger_wallet_notification
after insert on public.coin_ledger
for each row
execute function public.notify_wallet_ledger_change();

-- Give clients access only to public/profile presentation fields, never wallet balances
-- or lifetime money counters. The signed-in owner reads their own private values via RPC.
revoke select on table public.profiles from anon, authenticated;
grant select (
  id, username, display_name, avatar_url, bio, created_at,
  vip_until, account_status, moderation_reason, public_id,
  account_level, creator_level, profile_frame, profile_background
) on table public.profiles to anon, authenticated;

create or replace function public.get_my_private_profile_data()
returns jsonb
language plpgsql
stable
security definer
set search_path = ''
as $$
declare
  v_result jsonb;
begin
  if auth.uid() is null then
    raise exception 'سجّل الدخول أولاً';
  end if;

  select jsonb_build_object(
    'coin_balance', coalesce(p.coin_balance, 0),
    'earned_diamond_balance', coalesce(p.earned_diamond_balance, 0),
    'support_points', coalesce(p.support_points, 0),
    'received_support_points', coalesce(p.received_support_points, 0)
  )
  into v_result
  from public.profiles p
  where p.id = auth.uid();

  if v_result is null then
    raise exception 'الحساب غير موجود';
  end if;

  return v_result;
end;
$$;
revoke all on function public.get_my_private_profile_data() from public, anon;
grant execute on function public.get_my_private_profile_data() to authenticated;
