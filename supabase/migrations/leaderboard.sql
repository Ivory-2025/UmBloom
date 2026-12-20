-- =====================================================================
-- Individual leaderboard (FR5.5)
-- Shows rank, nickname, faculty and level ONLY. XP and user ids are never exposed.
-- Run AFTER Peiyee's profiles table exists.
--
-- Uses the real profiles columns: id, username, faculty, level, xp. The view exposes username as "nickname".
-- Faculty and college leaderboards are NOT in this file on purpose:
-- they come after the core loop (walk -> XP) works.
-- =====================================================================

-- Makes the ranking fast when many users finish a walk at the same time (NFR1).
create index if not exists profiles_xp_idx on public.profiles (xp desc);

-- The view runs with its owner's rights, so it can rank everyone even though
-- row level security lets each user read only their own profiles row.
-- It returns only the safe columns below.
create or replace view public.leaderboard_individual
with (security_invoker = false) as
select r.rank, r.nickname, r.faculty, r.level, r.is_me
  from (
    select rank() over (order by p.xp desc) as rank,
           p.username as nickname,
           p.faculty,
           p.level,
           coalesce(p.id = auth.uid(), false)     as is_me
      from public.profiles p
     where p.username is not null            -- only users who finished onboarding
  ) r
 where r.rank <= 50 or r.is_me               -- top 50, plus the signed-in user
 order by r.rank, r.nickname;

-- Only signed-in users may read it.
revoke all on public.leaderboard_individual from public, anon;
grant select on public.leaderboard_individual to authenticated;

-- =====================================================================
-- TESTS (SQL editor, with at least 3 test profiles)
--   select * from public.leaderboard_individual;
--   -> ordered by rank, no XP column, no user id column
--   Give one user a lot of XP: they must move to rank 1.
--   Sign in as a user outside the top 50: their own row still appears with is_me = true.
--   Anonymous request (no login) must fail with a permission error.
-- =====================================================================