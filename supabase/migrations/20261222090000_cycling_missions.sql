-- ==============================================================================
-- Cycling missions (FR4.1) and mission list changes.
-- Run BEFORE submit_activity.sql: that function reads the columns added here.
-- Safe to run more than once.
-- ==============================================================================

-- 1. One verification rule per activity type. The existing rule becomes the walking rule.
alter table public.verification_rules
  add column if not exists activity_type text not null default 'walking';
alter table public.verification_rules
  add column if not exists min_speed_kmh numeric not null default 0;
-- A name for each rule. Some databases already have this column and require it.
alter table public.verification_rules
  add column if not exists rule_code text;

-- Starting values for cycling: tune them with real rides. Steps are not checked,
-- and an average below 8 km/h is walking pace.
insert into public.verification_rules
  (rule_code, is_active, activity_type, min_steps, min_speed_kmh, max_speed_kmh, min_distance_m, min_duration_s)
select 'CYCLE_DEFAULT', true, 'cycling', 0, 8, 25, 500, 120
where not exists (select 1 from public.verification_rules where activity_type = 'cycling');

-- Missions are matched by id or title, because a mission added by hand has another id.

-- 2. Cycle Explorer: 5 km in a week. The card must show what a ride really pays
--    (30 XP per accepted ride).
update public.missions
set cycle = 'weekly',
    target_amount = 5,
    unit = 'km',
    xp_reward = 30,
    description = 'Ride 5 km in total this week. Every accepted ride earns 30 XP.'
where id = '33333333-3333-3333-3333-333333333333' or title = 'Cycle Explorer';

-- 3. Hide Car-Free Champion until it can be tracked. Set is_active = true to show it again.
update public.missions set is_active = false
where id = '55555555-5555-5555-5555-555555555555' or title = 'Car-Free Champion';

-- 4. A shuttle check-in pays 25 XP. checkin_bus.sql sets this too, but only by id.
update public.missions set xp_reward = 25
where title = 'Green Commuter';
