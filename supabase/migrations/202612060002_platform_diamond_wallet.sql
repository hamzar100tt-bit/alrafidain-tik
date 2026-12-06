create table if not exists public.platform_wallet (
  singleton boolean primary key default true check (singleton),
  diamond_balance bigint not null default 0 check (diamond_balance >= 0),
  updated_at timestamptz not null default now()
);
insert into public.platform_wallet(singleton,diamond_balance)
values(true,0) on conflict(singleton) do nothing;

create table if not exists public.platform_diamond_ledger (
  id uuid primary key default gen_random_uuid(),
  reference_id uuid not null unique references public.live_gift_transactions(id),
  amount bigint not null check (amount > 0),
  description text not null default 'حصة المنصة من الهدايا',
  created_at timestamptz not null default now()
);
alter table public.platform_wallet enable row level security;
alter table public.platform_diamond_ledger enable row level security;
revoke all on public.platform_wallet, public.platform_diamond_ledger from anon, authenticated;

-- send_live_gift atomically updates platform_wallet and platform_diamond_ledger
-- as part of the same 60/40 gift transaction.
