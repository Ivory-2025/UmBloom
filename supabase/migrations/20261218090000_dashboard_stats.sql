-- Requires the profiles, activities and garden migrations to be present.
-- Confirm the college column name with the database owner before applying.
alter table public.profiles add column if not exists residential_college text;

create or replace function public.get_my_dashboard_stats()
returns jsonb
language sql
stable
as $$
  select jsonb_build_object(
    'total_xp', coalesce((select p.xp from public.profiles p where p.id = auth.uid()), 0),
    'co2_avoided_kg', coalesce((
      select sum(a.co2_saved_kg) from public.activities a
      where a.user_id = auth.uid() and a.accepted is true
    ), 0),
    'verified_activities', (
      select count(*) from public.activities a
      where a.user_id = auth.uid() and a.accepted is true
    ),
    'garden', coalesce((
      select jsonb_agg(jsonb_build_object(
        'plant_code', p.plant_code, 'grid_x', p.grid_x, 'grid_y', p.grid_y
      )) from public.user_plants p
      where p.user_id = auth.uid() and p.grid_x is not null and p.grid_y is not null
    ), '[]'::jsonb)
  );
$$;
