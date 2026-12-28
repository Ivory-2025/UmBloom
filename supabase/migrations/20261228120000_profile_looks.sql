-- ==============================================================================
-- The built-in profile picture and header that each user chooses.
-- Only a short code is saved; the pictures are drawn in the app and nothing is uploaded.
-- Safe to run more than once.
-- ==============================================================================
alter table public.profiles add column if not exists avatar text not null default 'letter';
alter table public.profiles add column if not exists header_style text not null default 'forest';

-- A code only, never a link or free text
alter table public.profiles drop constraint if exists profiles_looks_are_codes;
alter table public.profiles add constraint profiles_looks_are_codes
  check (avatar ~ '^[a-z_]{1,20}$' and header_style ~ '^[a-z_]{1,20}$');

-- The policy "profiles: update own" already limits this to the user's own row
grant update (avatar, header_style) on public.profiles to authenticated;
