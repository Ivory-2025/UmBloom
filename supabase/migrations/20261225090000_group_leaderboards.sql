-- =====================================================================
-- Faculty and college leaderboards (FR5.6)
-- Total XP per faculty and per residential college, for the app's leaderboard tabs.
-- A total is hidden for groups under 3 students, because it would show one student's XP.
-- Safe to run more than once. Needs the profiles table.
-- =====================================================================
create or replace view public.leaderboard_groups
with (security_invoker = false) as
with finished as (              -- only users who finished onboarding
  select id, xp, faculty, residential_college
    from public.profiles
   where username is not null
), member_rows as (
  select 'faculty'::text as kind, faculty as code, id, xp from finished
  union all
  select 'college'::text, residential_college, id, xp from finished
   where residential_college not in ('OFF CAMPUS', 'UM CAMPUS')   -- not colleges
), totals as (
  select kind, code, count(*)::int as members, sum(xp)::bigint as xp,
         coalesce(bool_or(id = auth.uid()), false) as is_mine
    from member_rows
   where coalesce(btrim(code), '') <> ''
   group by kind, code
)
select kind,
       code,
       rank() over (partition by kind order by xp desc)::int as rank,
       members,
       case when members >= 3 then xp end as total_xp,
       is_mine
  from totals
 order by kind, rank, code;

-- Only signed-in users may read it, and nobody may write through it.
revoke all on public.leaderboard_groups from public, anon, authenticated;
grant select on public.leaderboard_groups to authenticated;
