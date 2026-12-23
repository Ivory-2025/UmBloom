-- ==============================================================================
-- CO2 factor table (FR4.3) and saved rejected attempts (FR4.4).
-- Run BEFORE submit_activity.sql and checkin_bus.sql: both use what is made here.
-- Safe to run more than once.
-- ==============================================================================

-- 1. Emission factors -----------------------------------------------------------
-- CO2 avoided = distance (km) x the 'average_car' factor.
-- To use a newer factor, update that row and its source. Activities that are already
-- saved keep the CO2 they were given.
create table if not exists public.emission_factors (
  id       uuid primary key default gen_random_uuid(),
  code     text    not null unique,
  name     text    not null,
  value    numeric not null check (value >= 0),
  unit     text    not null,
  formula  text,
  source   text,
  notes    text
);

-- Keep all the decimals of the published factor
alter table public.emission_factors alter column value type numeric;

insert into public.emission_factors (code, name, value, unit, formula, source, notes)
values ('average_car', 'Average car, unknown fuel', 0.16591, 'kg CO2e per km',
        'CO2 avoided = distance in km x value',
        'UK Government GHG Conversion Factors for Company Reporting 2026 (DESNZ)',
        'https://www.gov.uk/government/publications/greenhouse-gas-reporting-conversion-factors-2026')
on conflict (code) do nothing;

-- Signed-in users can read the factor and its source; the app can never change it
alter table public.emission_factors enable row level security;
revoke all on public.emission_factors from anon, authenticated;
grant select on public.emission_factors to authenticated;
drop policy if exists "emission factors readable" on public.emission_factors;
create policy "emission factors readable" on public.emission_factors
  for select to authenticated using (true);

-- 2. Rejected attempts ----------------------------------------------------------
-- reason is null for accepted activities
alter table public.activities add column if not exists reason text;

-- Saves one rejected attempt with 0 CO2 and 0 XP, and returns the answer for the app.
-- At most 50 a day are saved per user, so repeated calls cannot fill the table.
create or replace function public.reject_activity(
  p_user_id uuid,
  p_mission_id uuid,
  p_type text,
  p_distance_m numeric,
  p_duration_s numeric,
  p_speed_kmh numeric,
  p_steps int,
  p_reason text
) returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_today_start timestamptz :=
    date_trunc('day', now() at time zone 'Asia/Kuala_Lumpur') at time zone 'Asia/Kuala_Lumpur';
begin
  if (select count(*) from activities
      where user_id = p_user_id and accepted = false and created_at >= v_today_start) < 50 then
    -- Missing, negative or impossible numbers are saved as 0
    insert into activities (
      user_id, mission_id, type, distance_m, duration_s, speed_kmh, steps,
      co2_saved_kg, xp_awarded, accepted, reason, created_at
    ) values (
      p_user_id,
      (select id from missions where id = p_mission_id),
      p_type,
      case when p_distance_m between 0 and 1000000 then p_distance_m else 0 end,
      case when p_duration_s between 0 and 1000000 then p_duration_s else 0 end,
      case when p_speed_kmh  between 0 and 100000  then p_speed_kmh  else 0 end,
      greatest(coalesce(p_steps, 0), 0),
      0, 0, false, p_reason, now()
    );
  end if;

  return jsonb_build_object('accepted', false, 'reason', p_reason);
end;
$$;

-- Only submit_activity and checkin_bus call it, never the app
revoke execute on function public.reject_activity(uuid, uuid, text, numeric, numeric, numeric, int, text)
  from public, anon, authenticated;
