-- ==============================================================================
-- Security rules for the week 10 gate (run AFTER every other migration).
-- 1. Only UM emails can sign up (enforced in the database, not only in the app).
-- 2. The app can never write XP, level, streak, activities or mission progress.
--    Those change only inside submit_activity / checkin_bus / award_xp.
-- 3. Each user reads only their own rows.
-- Safe to run more than once.
-- ==============================================================================

-- 1. UM-email rule --------------------------------------------------------------
create or replace function public.enforce_um_email()
returns trigger
language plpgsql
as $$
begin
  if lower(split_part(coalesce(new.email, ''), '@', 2)) not in ('siswa.um.edu.my', 'um.edu.my') then
    raise exception 'Please use your @siswa.um.edu.my or @um.edu.my email.'
      using errcode = '22023';
  end if;
  return new;
end;
$$;

drop trigger if exists enforce_um_email on auth.users;
create trigger enforce_um_email
before insert or update of email on auth.users
for each row execute function public.enforce_um_email();

-- 2. profiles: users may only change their username, faculty and college ---------
alter table public.profiles enable row level security;

revoke insert, update, delete on public.profiles from anon, authenticated;
grant select on public.profiles to authenticated;
grant insert (id, username, faculty, residential_college) on public.profiles to authenticated;
-- id is listed because the app's upsert writes it back unchanged; the policy below
-- still only allows id = auth.uid().
grant update (id, username, faculty, residential_college) on public.profiles to authenticated;

drop policy if exists "profiles: read own"   on public.profiles;
drop policy if exists "profiles: insert own" on public.profiles;
drop policy if exists "profiles: update own" on public.profiles;
create policy "profiles: read own"   on public.profiles for select to authenticated
  using (id = auth.uid());
create policy "profiles: insert own" on public.profiles for insert to authenticated
  with check (id = auth.uid());
create policy "profiles: update own" on public.profiles for update to authenticated
  using (id = auth.uid()) with check (id = auth.uid());

-- 3. activities: read own, never write from the app -----------------------------
alter table public.activities enable row level security;
revoke insert, update, delete on public.activities from anon, authenticated;
grant select on public.activities to authenticated;
drop policy if exists "activities: read own" on public.activities;
create policy "activities: read own" on public.activities for select to authenticated
  using (user_id = auth.uid());

-- 4. user_missions: rows are created only by start_mission ----------------------
--    (the old insert policy let a user insert a mission already marked completed)
drop policy if exists "Allow authenticated users to insert user_missions" on public.user_missions;
revoke insert, update, delete on public.user_missions from anon, authenticated;

-- 5. Reference tables: readable, never writable from the app --------------------
alter table public.verification_rules enable row level security;
revoke insert, update, delete on public.verification_rules from anon, authenticated;
revoke insert, update, delete on public.missions  from anon, authenticated;
revoke insert, update, delete on public.levels    from anon, authenticated;
revoke insert, update, delete on public.plants    from anon, authenticated;
revoke insert, update, delete on public.badges    from anon, authenticated;
revoke insert, update, delete on public.user_plants from anon, authenticated;
revoke insert, update, delete on public.user_badges from anon, authenticated;
revoke insert, update, delete on public.locations from anon, authenticated;

-- 6. Functions: signed-in users only --------------------------------------------
revoke execute on function public.get_my_dashboard_stats() from public, anon;
grant  execute on function public.get_my_dashboard_stats() to authenticated;
revoke execute on function public.start_mission(uuid) from public, anon;
grant  execute on function public.start_mission(uuid) to authenticated;
revoke execute on function public.handle_new_user() from public, anon, authenticated;

-- ==============================================================================
-- TESTS (SQL editor; or run the app with a test account)
--   Sign up with a gmail.com address           -> must fail with the UM email message
--   From the app: update profiles set xp = 9999 -> permission denied
--   From the app: insert into activities ...     -> permission denied
--   Anonymous call to submit_activity            -> permission denied
-- ==============================================================================
