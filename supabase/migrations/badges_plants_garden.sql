-- ===========-- =====================================================================
              -- Badges, plant unlocks and garden layout
              -- Replaces award_xp (v1 -> v2) and adds save_garden_layout.
              -- Run AFTER 20261216090000_levels_and_award_xp.sql.
              --
              -- ASSUMPTIONS (confirm with Peiyee and Salwa; change below if different):
              --   profiles(id uuid, total_xp int, level int, current_streak int)
              --   activities(user_id uuid, type text, accepted boolean, co2_saved_kg numeric)
              --     with type values 'walking' and 'shuttle_bus'
              --   submit_activity inserts the activity row and updates the streak
              --   BEFORE it calls award_xp.
              -- =====================================================================

              -- 1. Tables ------------------------------------------------------------
              create table if not exists public.plants (
                code           text primary key,
                name           text not null,
                category       text not null,
                required_level int  not null references public.levels(level_number)
              );
              -- Plants with required_steps are step milestones: see 20261228090000_daily_steps.sql,
              -- which must be run after this file and before the first activity.
              alter table public.plants add column if not exists required_steps int;

              create table if not exists public.badges (
                code        text primary key,
                name        text not null,
                description text not null,
                rule_type   text not null,
                rule_value  numeric not null
              );

              -- One row per plant a user owns. grid_x / grid_y are null until placed.
              create table if not exists public.user_plants (
                user_id     uuid not null references public.profiles(id) on delete cascade,
                plant_code  text not null references public.plants(code),
                grid_x      int,
                grid_y      int,
                unlocked_at timestamptz not null default now(),
                primary key (user_id, plant_code)
              );

              create table if not exists public.user_badges (
                user_id    uuid not null references public.profiles(id) on delete cascade,
                badge_code text not null references public.badges(code),
                earned_at  timestamptz not null default now(),
                primary key (user_id, badge_code)
              );

              -- 2. Row Level Security: the app can READ its own rows, never write -----
              alter table public.plants      enable row level security;
              alter table public.badges      enable row level security;
              alter table public.user_plants enable row level security;
              alter table public.user_badges enable row level security;

              drop policy if exists "plants readable" on public.plants;
              create policy "plants readable" on public.plants
                for select to authenticated using (true);

              drop policy if exists "badges readable" on public.badges;
              create policy "badges readable" on public.badges
                for select to authenticated using (true);

              drop policy if exists "own plants readable" on public.user_plants;
              create policy "own plants readable" on public.user_plants
                for select to authenticated using (user_id = auth.uid());

              drop policy if exists "own badges readable" on public.user_badges;
              create policy "own badges readable" on public.user_badges
                for select to authenticated using (user_id = auth.uid());

              -- 3. Seed data ---------------------------------------------------------
              insert into public.plants (code, name, category, required_level) values
                ('fern',       'Fern',                  'plant',      1),
                ('clover',     'Clover Patch',          'plant',      1),
                ('pandan',     'Pandan Sprout',         'plant',      1),
                ('hibiscus',   'Hibiscus (Bunga Raya)', 'flower',     2),
                ('frangipani', 'Frangipani',            'flower',     2),
                ('sunflower',  'Sunflower',             'flower',     2),
                ('raintree',   'Rain Tree Sapling',     'tree',       3),
                ('banana',     'Banana Tree',           'tree',       3),
                ('tembusu',    'Tembusu Sapling',       'tree',       3),
                ('bench',      'Wooden Bench',          'decoration', 4),
                ('bamboo',     'Bamboo Clump',          'plant',      4),
                ('birdbath',   'Bird Bath',             'decoration', 4),
                ('minifor',    'Mini Forest',           'tree',       5),
                ('pond',       'Lily Pond',             'decoration', 5),
                ('lantern',    'Firefly Lantern',       'decoration', 5)
              on conflict (code) do update
                set name = excluded.name,
                    category = excluded.category,
                    required_level = excluded.required_level;

              insert into public.badges (code, name, description, rule_type, rule_value) values
                ('first_walk', 'First Steps',       'Complete your first verified walk',     'verified_walks', 1),
                ('first_bus',  'All Aboard',        'Complete your first shuttle check-in',  'verified_bus',   1),
                ('streak_7',   'Seven-Day Streak',  'Be active 7 days in a row',             'streak_days',    7),
                ('walks_10',   'Walking Warrior',   'Complete 10 verified walks',            'verified_walks', 10),
                ('co2_5',      'Carbon Cutter',     'Avoid 5 kg of CO2 in total',            'total_co2_kg',   5),
                ('level_3',    'Green Explorer',    'Reach Level 3',                         'level',          3)
              on conflict (code) do update
                set name = excluded.name,
                    description = excluded.description,
                    rule_type = excluded.rule_type,
                    rule_value = excluded.rule_value;

              -- 4. award_xp v2: add XP, level, plant unlocks and badges --------------
              -- Called ONLY by submit_activity, after the activity row is inserted.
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
                b           record;
                v_stat      numeric;
                v_rows      int;
                v_badges    jsonb := '[]'::jsonb;
                v_plants    jsonb := '[]'::jsonb;
                v_steps     int   := public.best_day_steps(p_user_id);
              begin
                if p_xp is null or p_xp < 0 then
                  raise exception 'p_xp must be zero or more';
                end if;

                select coalesce(xp, 0)
                  into v_old_xp
                  from public.profiles
                 where id = p_user_id
                 for update;

                if not found then
                  raise exception 'user % not found', p_user_id;
                end if;

                v_new_xp := v_old_xp + p_xp;

                select level_number into v_old_level
                  from public.levels where min_xp <= v_old_xp order by min_xp desc limit 1;
                select level_number into v_new_level
                  from public.levels where min_xp <= v_new_xp order by min_xp desc limit 1;

                update public.profiles
                   set xp = v_new_xp,
                       level    = v_new_level
                 where id = p_user_id;

                -- Plant unlocks: every plant up to the new level the user does not own yet.
                -- (A new user gets the Level 1 plants on their first accepted activity.)
                with ins as (
                  insert into public.user_plants (user_id, plant_code)
                  select p_user_id, p.code
                    from public.plants p
                   where (p.required_steps is null and p.required_level <= v_new_level)
                      or p.required_steps <= v_steps
                  on conflict do nothing
                  returning plant_code
                )
                select coalesce(jsonb_agg(plant_code order by plant_code), '[]'::jsonb)
                  into v_plants
                  from ins;

                -- Badges: check every badge the user does not have yet.
                for b in
                  select bd.code, bd.rule_type, bd.rule_value
                    from public.badges bd
                   where not exists (
                           select 1 from public.user_badges ub
                            where ub.user_id = p_user_id and ub.badge_code = bd.code)
                   order by bd.code
                loop
                  begin
                    v_stat := case b.rule_type
                      when 'verified_walks' then
                        (select count(*) from public.activities a
                          where a.user_id = p_user_id and a.accepted and a.type = 'walking')
                      when 'verified_bus' then
                        (select count(*) from public.activities a
                          where a.user_id = p_user_id and a.accepted and a.type = 'shuttle_bus')
                      when 'total_co2_kg' then
                        (select coalesce(sum(a.co2_saved_kg), 0) from public.activities a
                          where a.user_id = p_user_id and a.accepted)
                      when 'streak_days' then
                        (select coalesce(pr.streak_days, 0) from public.profiles pr
                          where pr.id = p_user_id)
                      when 'level' then v_new_level
                      when 'daily_steps' then v_steps
                      else 0
                    end;
                  exception
                    -- A column or table name differs from the assumptions at the top:
                    -- skip this badge but still award the XP, so the core loop keeps working.
                    when undefined_column or undefined_table then
                      raise warning 'award_xp: cannot check badge % (%)', b.code, sqlerrm;
                      v_stat := 0;
                  end;

                  if v_stat >= b.rule_value then
                    insert into public.user_badges (user_id, badge_code)
                    values (p_user_id, b.code)
                    on conflict do nothing;

                    get diagnostics v_rows = row_count;
                    if v_rows > 0 then
                      v_badges := v_badges || jsonb_build_array(b.code);
                    end if;
                  end if;
                end loop;

                return jsonb_build_object(
                  'total_xp',        v_new_xp,
                  'old_level',       v_old_level,
                  'new_level',       v_new_level,
                  'leveled_up',      v_new_level > v_old_level,
                  'badges_unlocked', v_badges,
                  'plants_unlocked', v_plants
                );
              end;
              $$;

              revoke execute on function public.award_xp(uuid, uuid, int) from public, anon, authenticated;
              grant  execute on function public.award_xp(uuid, uuid, int) to service_role;

              -- 5. save_garden_layout: the app saves where its plants are placed -------
              -- p_layout example: [{"plant_code":"fern","grid_x":0,"grid_y":4}, ...]
              -- Plants not in the list become "not placed". The user can only place plants
              -- they own (rows are only UPDATED, never created), inside the 4 x 5 grid,
              -- one plant per cell.
              create or replace function public.save_garden_layout(p_layout jsonb)
              returns void
              language plpgsql
              security definer
              set search_path = public
              as $$
              declare
                v_user uuid := auth.uid();
              begin
                if v_user is null then
                  raise exception 'not signed in';
                end if;

                if p_layout is null or jsonb_typeof(p_layout) <> 'array' then
                  raise exception 'layout must be a JSON array';
                end if;

                if exists (
                  select 1
                    from jsonb_to_recordset(p_layout) as l(plant_code text, grid_x int, grid_y int)
                   where l.grid_x is null or l.grid_y is null
                      or l.grid_x not between 0 and 3
                      or l.grid_y not between 0 and 4
                ) then
                  raise exception 'plant position is outside the garden (x 0-3, y 0-4)';
                end if;

                if exists (
                  select 1
                    from jsonb_to_recordset(p_layout) as l(plant_code text, grid_x int, grid_y int)
                   group by l.grid_x, l.grid_y
                  having count(*) > 1
                ) then
                  raise exception 'two plants share the same cell';
                end if;

                update public.user_plants
                   set grid_x = null, grid_y = null
                 where user_id = v_user;

                update public.user_plants up
                   set grid_x = l.grid_x,
                       grid_y = l.grid_y
                  from jsonb_to_recordset(p_layout) as l(plant_code text, grid_x int, grid_y int)
                 where up.user_id = v_user
                   and up.plant_code = l.plant_code;
              end;
              $$;

              revoke execute on function public.save_garden_layout(jsonb) from public, anon;
              grant  execute on function public.save_garden_layout(jsonb) to authenticated;

              -- =====================================================================
              -- TESTS (run manually in the Supabase SQL editor with a real test user)
              -- 1. Reset:   update public.profiles set xp = 0, level = 1 where id = '<uid>';
              --             delete from public.user_plants where user_id = '<uid>';
              --             delete from public.user_badges where user_id = '<uid>';
              -- 2. Insert one accepted 'walking' activity for the user (as submit_activity does).
              -- 3. select public.award_xp('<uid>', null, 30);
              --      -> level 1, plants_unlocked = fern, clover, pandan; badges_unlocked = ["first_walk"]
              -- 4. select public.award_xp('<uid>', null, 80);
              --      -> total 110, leveled_up true, plants_unlocked = frangipani, hibiscus, sunflower
              -- 5. Call award_xp again: badges_unlocked and plants_unlocked must be empty (no duplicates).
              -- 6. Garden layout (needs a signed-in session, so test it from the app or with the
              --    user's JWT, because it uses auth.uid()):
              --      select public.save_garden_layout('[{"plant_code":"fern","grid_x":0,"grid_y":4}]');
              --    Same cell twice, x = 9, or a plant the user does not own must not place it.
              -- =====================================================================