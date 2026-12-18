-- =====================================================================
-- Levels table + award_xp v1
-- Safe to run even if Peiyee's migration already created the levels table.
-- ASSUMPTION: public.profiles has columns  id (uuid),  total_xp (int),  level (int).
-- If Peiyee named them differently, change them in the function below.
-- =====================================================================

-- 1. Levels table ------------------------------------------------------
create table if not exists public.levels (
  level_number int primary key,
  title        text not null,
  min_xp       int  not null unique check (min_xp >= 0),
  unlocks      text
);

alter table public.levels enable row level security;

-- Everyone signed in can read levels; nobody can write from the app.
drop policy if exists "levels readable by signed-in users" on public.levels;
create policy "levels readable by signed-in users"
  on public.levels for select
  to authenticated
  using (true);

-- 2. Seed data ---------------------------------------------------------
insert into public.levels (level_number, title, min_xp, unlocks) values
  (1, 'Seedling',                 0,    'Small plants'),
  (2, 'Sprout',                   100,  'Flowers'),
  (3, 'Green Explorer',           300,  'Small trees'),
  (4, 'Eco Guardian',             600,  'Garden decorations and additional plants'),
  (5, 'Sustainability Champion',  1000, 'Mini forest and special decorations')
on conflict (level_number) do update
  set title   = excluded.title,
      min_xp  = excluded.min_xp,
      unlocks = excluded.unlocks;

-- 3. award_xp v1 -------------------------------------------------------
-- Called ONLY by submit_activity. p_xp is decided by submit_activity.
-- v1 adds XP and recalculates the level. Badges and plant unlocks
-- are added later (arrays stay empty for now).
-- p_activity_id is not used yet; it will be used for badge checks.
create or replace function public.award_xp(
  p_user_id     uuid,
  p_activity_id uuid,
  p_xp          int
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_old_xp    int;
  v_new_xp    int;
  v_old_level int;
  v_new_level int;
begin
  if p_xp is null or p_xp < 0 then
    raise exception 'p_xp must be zero or more';
  end if;

  -- Lock the user's row so two simultaneous activities cannot overwrite each other.
  select coalesce(total_xp, 0)
    into v_old_xp
    from public.profiles
   where id = p_user_id
   for update;

  if not found then
    raise exception 'user % not found', p_user_id;
  end if;

  v_new_xp := v_old_xp + p_xp;

  -- Level = highest level whose min_xp the user has reached.
  select level_number into v_old_level
    from public.levels
   where min_xp <= v_old_xp
   order by min_xp desc
   limit 1;

  select level_number into v_new_level
    from public.levels
   where min_xp <= v_new_xp
   order by min_xp desc
   limit 1;

  update public.profiles
     set total_xp = v_new_xp,
         level    = v_new_level
   where id = p_user_id;

  return jsonb_build_object(
    'total_xp',        v_new_xp,
    'old_level',       v_old_level,
    'new_level',       v_new_level,
    'leveled_up',      v_new_level > v_old_level,
    'badges_unlocked', '[]'::jsonb,
    'plants_unlocked', '[]'::jsonb
  );
end;
$$;

-- 4. Security: the app must never call award_xp directly ---------------
-- Only server-side code (submit_activity) may run it.
revoke execute on function public.award_xp(uuid, uuid, int) from public, anon, authenticated;
grant  execute on function public.award_xp(uuid, uuid, int) to service_role;

-- =====================================================================
-- TEST (run manually in the Supabase SQL editor, replace the uuid with a real test user)
--   update public.profiles set total_xp = 0, level = 1 where id = '<test-user-uuid>';
--   select public.award_xp('<test-user-uuid>', null, 30);   -- total_xp 30,  level 1 -> 1
--   select public.award_xp('<test-user-uuid>', null, 60);   -- total_xp 90,  level 1 -> 1
--   select public.award_xp('<test-user-uuid>', null, 30);   -- total_xp 120, level 1 -> 2, leveled_up true
-- Negative test: select public.award_xp('<test-user-uuid>', null, -5);  -- must raise an error
-- =====================================================================
