-- RNS Balance Maintainer — Supabase PostgreSQL Schema
-- Uses the same Supabase project & user tables (app_accounts, user_profiles) as CarePulse Health.
-- Run this script in your Supabase Project -> SQL Editor to add RNS Balance Maintainer tables.

-- 1. Source Persons (people whose money you maintain)
create table if not exists public.rns_source_persons (
    id bigserial primary key,
    owner_email text not null,
    name text not null,
    phone text,
    notes text,
    created_at bigint not null
);

create index if not exists idx_rns_source_owner on public.rns_source_persons (owner_email);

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

-- 3. Balance Transactions (RECEIVED from Source Person, SENT to Target Person / Bank)
create table if not exists public.rns_transactions (
    id bigserial primary key,
    owner_email text not null,
    source_person_id bigint not null references public.rns_source_persons(id) on delete cascade,
    target_person_id bigint references public.rns_target_persons(id) on delete set null,
    type text not null check (type in ('RECEIVED', 'SENT')),
    amount double precision not null,
    note text,
    created_at bigint not null
);

create index if not exists idx_rns_tx_owner on public.rns_transactions (owner_email);
create index if not exists idx_rns_tx_source on public.rns_transactions (source_person_id);
