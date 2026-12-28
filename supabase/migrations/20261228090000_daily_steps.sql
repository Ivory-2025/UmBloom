-- ==============================================================================
-- Daily Steps mission, step milestones and the special challenge.
-- The steps of all accepted walks of one Malaysia day are added together. Reaching
-- 3,000, 5,000, 8,000 and 10,000 steps in a day gives a badge and a plant, once each.
-- Run AFTER badges_plants_garden.sql, and BEFORE submit_activity.sql and
-- checkin_bus.sql, which call record_total_missions. Safe to run more than once.
-- ==============================================================================

-- 1. Milestone rewards ----------------------------------------------------------
-- A plant with required_steps is unlocked by steps in one day, not by level.
alter table public.plants add column if not exists required_steps int;

insert into public.plants (code, name, category, required_level, required_steps) values
  ('tulip',         'Tulip',          'flower', 1, 3000),
  ('rose',          'Rose',           'flower', 1, 5000),
  ('cactus',        'Cactus',         'plant',  1, 8000),
  ('cherryblossom', 'Cherry Blossom', 'flower', 1, 10000)
on conflict (code) do update
  set name = excluded.name,
      category = excluded.category,
      required_level = excluded.required_level,
      required_steps = excluded.required_steps;

insert into public.badges (code, name, description, rule_type, rule_value) values
  ('steps_3000',  '3,000 Steps',  'Walk 3,000 steps in one day',  'daily_steps', 3000),
  ('steps_5000',  '5,000 Steps',  'Walk 5,000 steps in one day',  'daily_steps', 5000),
  ('steps_8000',  '8,000 Steps',  'Walk 8,000 steps in one day',  'daily_steps', 8000),
  ('steps_10000', '10,000 Steps', 'Walk 10,000 steps in one day', 'daily_steps', 10000)
on conflict (code) do update
  set name = excluded.name,
      description = excluded.description,
      rule_type = excluded.rule_type,
      rule_value = excluded.rule_value;

-- 2. The mission ----------------------------------------------------------------
insert into public.missions
  (title, description, category, cycle, target_amount, unit, xp_reward, is_active, is_stretch)
select 'Daily Steps',
       'Walk 3,000 steps today. All your recorded walks add up. '
       || 'Reach 3,000, 5,000, 8,000 or 10,000 steps in a day to win a badge and a plant.',
       'walking', 'daily', 3000, 'steps', 20, true, false
where not exists (select 1 from public.missions where title = 'Daily Steps');

-- 3. Steps of today's accepted walks ---------------------------------------------
create or replace function public.steps_today(p_user_id uuid)
returns int
language sql
stable
security definer
set search_path = public
as $$
  select coalesce(sum(steps), 0)::int from activities
  where user_id = p_user_id and accepted and type = 'walking'
    and (created_at at time zone 'Asia/Kuala_Lumpur')::date
      = (now() at time zone 'Asia/Kuala_Lumpur')::date;
$$;

revoke execute on function public.steps_today(uuid) from public, anon, authenticated;

-- 4. Missions that count a total: steps of today, or trips of this week -------------
-- Moves them and returns what was completed. They start by themselves with the first trip.
drop function if exists public.record_steps_mission(uuid);

create or replace function public.record_total_missions(p_user_id uuid)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_mission record;
  v_row_id uuid;
  v_status text;
  v_total int;
  v_cycle_start timestamptz;
  v_xp int := 0;
  v_titles jsonb := '[]'::jsonb;
  v_today date := (now() at time zone 'Asia/Kuala_Lumpur')::date;
begin
  for v_mission in
    select id, title, category::text as category, cycle::text as cycle, target_amount, xp_reward
    from missions
    where is_active and target_amount > 0
      and ((category::text = 'walking' and cycle::text = 'daily' and lower(unit) = 'steps')
           or (category::text = 'special' and lower(unit) = 'trips'))
      and (start_date is null or start_date <= v_today)
      and (end_date is null or end_date >= v_today)
  loop
    -- Midnight today, or Monday for a weekly mission, in Malaysia time
    v_cycle_start := date_trunc(
        case when v_mission.cycle = 'weekly' then 'week' else 'day' end,
        now() at time zone 'Asia/Kuala_Lumpur') at time zone 'Asia/Kuala_Lumpur';

    if v_mission.category = 'special' then
      -- Walks, rides and shuttle check-ins that earned XP, so tiny walks cannot win it
      select count(*) into v_total from activities
      where user_id = p_user_id and accepted and xp_awarded > 0 and created_at >= v_cycle_start;
    else
      v_total := steps_today(p_user_id);
    end if;
    continue when v_total = 0;

    -- The unfinished row (from any day), otherwise the one completed in this cycle
    select id, status::text into v_row_id, v_status from user_missions
    where user_id = p_user_id and mission_id = v_mission.id
      and (status = 'ongoing' or (status = 'completed' and completed_at >= v_cycle_start))
    order by (status = 'ongoing') desc, started_at desc limit 1
    for update;

    if not found then
      insert into user_missions (user_id, mission_id, status, progress, started_at)
      values (p_user_id, v_mission.id, 'ongoing', 0, now())
      returning id, status::text into v_row_id, v_status;
    end if;

    -- Only this cycle counts, so an unfinished mission from an earlier one starts again
    update user_missions
    set progress = v_total,
        started_at = case when started_at < v_cycle_start then now() else started_at end
    where id = v_row_id;

    if v_status = 'ongoing' and v_total >= v_mission.target_amount then
      update user_missions set status = 'completed', completed_at = now() where id = v_row_id;
      v_xp := v_xp + v_mission.xp_reward;
      v_titles := v_titles || to_jsonb(v_mission.title);
    end if;
  end loop;

  return jsonb_build_object('xp', v_xp, 'missions', v_titles);
end;
$$;

-- The app must never call it directly: only submit_activity and checkin_bus do.
revoke execute on function public.record_total_missions(uuid) from public, anon, authenticated;

-- 5. The special challenge can be tracked now, so show it ---------------------------
update public.missions
set is_active = true,
    end_date = null,
    cycle = 'weekly',
    target_amount = 5,
    unit = 'trips',
    xp_reward = 150,
    description = 'Make 5 trips on foot, by bicycle or by shuttle bus in one week. '
      || 'Every trip that earns XP counts.'
where title = 'Car-Free Champion';

update public.missions
set description = 'Walk 0.8 km in total. Every recorded walk adds to it.'
where title = 'Walking Warrior' and category::text = 'walking' and target_amount = 0.8;
