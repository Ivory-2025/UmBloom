-- ==============================================================================
-- Today's steps for Home and all saved steps for Profile.
-- For each Malaysia day it takes the larger of the phone's total and the recorded walks,
-- because the phone also counts the steps of recorded walks.
-- Run AFTER 20261228100000_phone_steps.sql. Safe to run more than once.
-- ==============================================================================
create or replace function public.get_my_dashboard_stats()
returns jsonb
language sql
stable
set search_path = public
as $$
  with days as (
    select s.day, greatest(sum(s.phone), sum(s.walks)) as steps
    from (
      select p.day, p.steps as phone, 0 as walks
      from phone_steps p where p.user_id = auth.uid()
      union all
      select (a.created_at at time zone 'Asia/Kuala_Lumpur')::date, 0, coalesce(a.steps, 0)
      from activities a
      where a.user_id = auth.uid() and a.accepted and a.type = 'walking'
    ) s
    group by s.day
  )
  select jsonb_build_object(
    'total_xp', coalesce((select p.xp from profiles p where p.id = auth.uid()), 0),
    'co2_avoided_kg', coalesce((
      select sum(a.co2_saved_kg) from activities a
      where a.user_id = auth.uid() and a.accepted is true
    ), 0),
    'verified_activities', (
      select count(*) from activities a
      where a.user_id = auth.uid() and a.accepted is true
    ),
    'steps_today', coalesce((
      select steps from days where day = (now() at time zone 'Asia/Kuala_Lumpur')::date
    ), 0),
    'total_steps', coalesce((select sum(steps) from days), 0),
    'garden', coalesce((
      select jsonb_agg(jsonb_build_object(
        'plant_code', p.plant_code, 'grid_x', p.grid_x, 'grid_y', p.grid_y
      )) from user_plants p
      where p.user_id = auth.uid() and p.grid_x is not null and p.grid_y is not null
    ), '[]'::jsonb)
  );
$$;

revoke execute on function public.get_my_dashboard_stats() from public, anon;
grant  execute on function public.get_my_dashboard_stats() to authenticated;
