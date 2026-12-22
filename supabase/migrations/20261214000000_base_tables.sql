-- ==============================================================================
-- Base tables the other migrations depend on: profiles, activities, verification_rules.
-- These already exist in the live project (made in the dashboard). This file records
-- the columns the app and the SQL functions use, so a fresh project can be rebuilt
-- and the security check can review them.
--
-- Safe on the live project: "if not exists" never changes an existing table.
-- Peiyee: compare with the live definitions (Table editor -> Definition) and
-- correct anything that differs before the final hand-in.
-- ==============================================================================

-- 1. profiles: one row per auth user ------------------------------------------
create table if not exists public.profiles (
  id                  uuid primary key references auth.users(id) on delete cascade,
  username            text,
  faculty             text,
  residential_college text,
  xp                  int  not null default 0,
  level               int  not null default 1,
  streak_days         int  not null default 0,
  created_at          timestamptz not null default now(),
  updated_at          timestamptz not null default now()
);
alter table public.profiles add column if not exists residential_college text;
alter table public.profiles add column if not exists streak_days int not null default 0;
alter table public.profiles add column if not exists updated_at timestamptz not null default now();
alter table public.profiles add column if not exists email text;

-- A new account has no username until onboarding, and the app never sends the email,
-- so neither column may be required.
alter table public.profiles alter column username drop not null;
alter table public.profiles alter column email drop not null;

-- Create the profiles row as soon as someone signs up.
create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  insert into public.profiles (id, email) values (new.id, new.email) on conflict (id) do nothing;
  return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
after insert on auth.users
for each row execute function public.handle_new_user();

-- Accounts made before this trigger may have no profiles row yet.
insert into public.profiles (id, email)
select id, email from auth.users
on conflict (id) do nothing;

-- 2. activities: one row per verified (accepted) walk or shuttle ride ----------
create table if not exists public.activities (
  activity_id  uuid primary key default gen_random_uuid(),
  user_id      uuid not null references public.profiles(id) on delete cascade,
  mission_id   uuid null,
  type         text not null,              -- 'walking' or 'shuttle_bus'
  distance_m   numeric not null default 0,
  duration_s   numeric not null default 0,
  speed_kmh    numeric not null default 0,
  steps        int     not null default 0,
  co2_saved_kg numeric not null default 0,
  xp_awarded   int     not null default 0,
  accepted     boolean not null default false,
  created_at   timestamptz not null default now()
);
create index if not exists activities_user_created_idx
  on public.activities (user_id, created_at desc);

-- 3. verification_rules: thresholds submit_activity reads ----------------------
create table if not exists public.verification_rules (
  id             int primary key generated always as identity,
  is_active      boolean not null default true,
  min_steps      int     not null,
  max_speed_kmh  numeric not null,
  min_distance_m numeric not null,
  min_duration_s numeric not null
);

-- Only used when the table is empty. Salwa: put the tuned thresholds here.
insert into public.verification_rules (is_active, min_steps, max_speed_kmh, min_distance_m, min_duration_s)
select true, 50, 8, 100, 60
where not exists (select 1 from public.verification_rules);
