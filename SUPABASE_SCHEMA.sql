-- RNS Balance Maintainer — Supabase PostgreSQL Schema
-- Uses the same Supabase project & user tables (app_accounts, user_profiles) as CarePulse Health.
-- Run this script in your Supabase Project -> SQL Editor to create/update all tables,
-- indexes, Row-Level Security (RLS) policies, and Data API grants.

-- 0. Masters (top-level containers, e.g. accounts/ledgers)
create table if not exists public.rns_masters (
    id bigserial primary key,
    owner_email text not null,
    name text not null,
    phone text,
    bank_account text,
    bank_name text,
    upi_id text,
    created_at bigint not null
);

alter table public.rns_masters add column if not exists phone text;
alter table public.rns_masters add column if not exists upi_id text;
create index if not exists idx_rns_masters_owner on public.rns_masters (owner_email);

-- 1. Persons (people inside a Master whose money you maintain)
create table if not exists public.rns_source_persons (
    id bigserial primary key,
    owner_email text not null,
    master_id bigint references public.rns_masters(id) on delete cascade,
    name text not null,
    phone text,
    bank_name text,
    account_number text,
    ifsc_or_routing text,
    upi_id text,
    notes text,
    created_at bigint not null
);

alter table public.rns_source_persons add column if not exists master_id bigint references public.rns_masters(id) on delete cascade;
alter table public.rns_source_persons add column if not exists bank_name text;
alter table public.rns_source_persons add column if not exists account_number text;
alter table public.rns_source_persons add column if not exists ifsc_or_routing text;
alter table public.rns_source_persons add column if not exists upi_id text;

create index if not exists idx_rns_source_owner on public.rns_source_persons (owner_email);
create index if not exists idx_rns_source_master on public.rns_source_persons (master_id);

-- 2. Target Persons & Bank Accounts (recipients you send money to)
create table if not exists public.rns_target_persons (
    id bigserial primary key,
    owner_email text not null,
    name text not null,
    bank_name text not null,
    account_number text,
    ifsc_or_routing text,
    created_at bigint not null
);

create index if not exists idx_rns_target_owner on public.rns_target_persons (owner_email);

-- 3. Balance Transactions (ADDED / MINUS or RECEIVED / SENT within a Master)
create table if not exists public.rns_transactions (
    id bigserial primary key,
    owner_email text not null,
    master_id bigint references public.rns_masters(id) on delete cascade,
    source_person_id bigint not null references public.rns_source_persons(id) on delete cascade,
    target_person_id bigint references public.rns_source_persons(id) on delete set null,
    bank_name text,
    type text not null check (type in ('RECEIVED', 'SENT')),
    amount double precision not null,
    note text,
    txn_ref text,
    upi_txn_id text,
    approval_ref text,
    payment_status text not null default 'MANUAL',
    created_at bigint not null
);

alter table public.rns_transactions add column if not exists master_id bigint references public.rns_masters(id) on delete cascade;
alter table public.rns_transactions add column if not exists bank_name text;
alter table public.rns_transactions add column if not exists txn_ref text;
alter table public.rns_transactions add column if not exists upi_txn_id text;
alter table public.rns_transactions add column if not exists approval_ref text;
alter table public.rns_transactions add column if not exists payment_status text not null default 'MANUAL';
create unique index if not exists idx_rns_tx_txn_ref on public.rns_transactions (txn_ref) where txn_ref is not null;
alter table public.rns_transactions drop constraint if exists rns_transactions_target_person_id_fkey;
alter table public.rns_transactions
    add constraint rns_transactions_target_person_id_fkey
    foreign key (target_person_id) references public.rns_source_persons(id) on delete set null;

create index if not exists idx_rns_tx_owner on public.rns_transactions (owner_email);
create index if not exists idx_rns_tx_source on public.rns_transactions (source_person_id);

-- 4. Stock Balances (separate balance maintained with person name, account, bank name, amount)
create table if not exists public.rns_stock_balances (
    id bigserial primary key,
    owner_email text not null,
    person_name text not null,
    account_number text not null,
    bank_name text not null,
    amount double precision not null default 0,
    created_at bigint not null,
    updated_at bigint not null
);

create index if not exists idx_rns_stock_owner on public.rns_stock_balances (owner_email);

-- 5. Stock Invested (in whose name we invest, Self or From Person account, IPO or Stock)
create table if not exists public.rns_stock_investments (
    id bigserial primary key,
    owner_email text not null,
    master_id bigint references public.rns_masters(id) on delete cascade,
    stock_balance_id bigint references public.rns_stock_balances(id) on delete set null,
    invested_for_name text,
    is_self_amount boolean not null default false,
    source_person_id bigint references public.rns_source_persons(id) on delete set null,
    source_bank_name text,
    investment_type text not null default 'Stock',
    investment_title text not null,
    invested_amount double precision not null,
    note text,
    created_at bigint not null
);

alter table public.rns_stock_investments add column if not exists master_id bigint references public.rns_masters(id) on delete cascade;
alter table public.rns_stock_investments alter column stock_balance_id drop not null;
alter table public.rns_stock_investments add column if not exists invested_for_name text;
alter table public.rns_stock_investments add column if not exists is_self_amount boolean not null default false;
alter table public.rns_stock_investments add column if not exists source_person_id bigint references public.rns_source_persons(id) on delete set null;
alter table public.rns_stock_investments add column if not exists source_bank_name text;
alter table public.rns_stock_investments add column if not exists investment_type text not null default 'Stock';

create index if not exists idx_rns_invested_owner on public.rns_stock_investments (owner_email);
create index if not exists idx_rns_invested_stock on public.rns_stock_investments (stock_balance_id);

-- 6. Enable Row-Level Security (RLS) & Policies
alter table public.rns_masters enable row level security;
alter table public.rns_source_persons enable row level security;
alter table public.rns_target_persons enable row level security;
alter table public.rns_transactions enable row level security;
alter table public.rns_stock_balances enable row level security;
alter table public.rns_stock_investments enable row level security;

drop policy if exists "rns_masters_all" on public.rns_masters;
create policy "rns_masters_all" on public.rns_masters
    for all using (true) with check (true);

drop policy if exists "rns_source_persons_all" on public.rns_source_persons;
create policy "rns_source_persons_all" on public.rns_source_persons
    for all using (true) with check (true);

drop policy if exists "rns_target_persons_all" on public.rns_target_persons;
create policy "rns_target_persons_all" on public.rns_target_persons
    for all using (true) with check (true);

drop policy if exists "rns_transactions_all" on public.rns_transactions;
create policy "rns_transactions_all" on public.rns_transactions
    for all using (true) with check (true);

drop policy if exists "rns_stock_balances_all" on public.rns_stock_balances;
create policy "rns_stock_balances_all" on public.rns_stock_balances
    for all using (true) with check (true);

drop policy if exists "rns_stock_investments_all" on public.rns_stock_investments;
create policy "rns_stock_investments_all" on public.rns_stock_investments
    for all using (true) with check (true);

-- 7. Explicit Data API grants for anon / authenticated roles
grant usage on schema public to anon, authenticated;
grant select, insert, update, delete on
    public.rns_masters,
    public.rns_source_persons,
    public.rns_target_persons,
    public.rns_transactions,
    public.rns_stock_balances,
    public.rns_stock_investments
to anon, authenticated;
grant usage, select on all sequences in schema public to anon, authenticated;
