-- =====================================================================
-- Free plant positions and watering
-- Run AFTER badges_plants_garden.sql. Safe to run more than once.
-- Only adds columns and functions, so older versions of the app keep working.
-- =====================================================================

-- 1. Where a plant stands on the lawn, from 0 to 1, and how often it was watered.
--    pos_x: left to right. pos_y: back to front. Both are null until placed.
do $$
begin
  if not exists (
    select 1 from information_schema.columns
     where table_schema = 'public' and table_name = 'user_plants' and column_name = 'pos_x'
  ) then
    alter table public.user_plants
      add column pos_x real,
      add column pos_y real,
      add column water_count int not null default 0,
      add column last_watered_on date;

    -- keep the gardens people already made on the 4 x 5 grid
    update public.user_plants
       set pos_x = (grid_x + 0.5) / 4,
           pos_y = (grid_y + 0.5) / 5
     where grid_x is not null and grid_y is not null;
  end if;
end
$$;

-- 2. place_plant: puts one of the user's own plants on the lawn, or moves it ------
--    Null for both positions takes it off the lawn.
create or replace function public.place_plant(p_plant_code text, p_x real, p_y real)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
  if auth.uid() is null then
    raise exception 'not signed in';
  end if;

  if (p_x is null) <> (p_y is null)
     or p_x not between 0 and 1
     or p_y not between 0 and 1 then
    raise exception 'plant position is outside the garden';
  end if;

  update public.user_plants
     set pos_x = p_x, pos_y = p_y
   where user_id = auth.uid() and plant_code = p_plant_code;

  if not found then
    raise exception 'you do not own this plant';
  end if;
end;
$$;

-- 3. water_plant: once a day for each plant, until it is fully grown -------------
--    The day changes at midnight in Malaysia. Returns the new water count.
--    5 is also GROWN_AFTER in PlantCare.kt. Watering gives no XP.
create or replace function public.water_plant(p_plant_code text)
returns int
language plpgsql
security definer
set search_path = public
as $$
declare
  v_today date := (now() at time zone 'Asia/Kuala_Lumpur')::date;
  v_count int;
begin
  if auth.uid() is null then
    raise exception 'not signed in';
  end if;

  update public.user_plants up
     set water_count = up.water_count + 1,
         last_watered_on = v_today
    from public.plants p
   where up.user_id = auth.uid()
     and up.plant_code = p_plant_code
     and p.code = up.plant_code
     and p.category <> 'decoration'
     and up.pos_x is not null
     and up.water_count < 5
     and up.last_watered_on is distinct from v_today
  returning up.water_count into v_count;

  if v_count is null then
    raise exception 'this plant does not need water today';
  end if;
  return v_count;
end;
$$;

revoke execute on function public.place_plant(text, real, real) from public, anon;
grant  execute on function public.place_plant(text, real, real) to authenticated;
revoke execute on function public.water_plant(text) from public, anon;
grant  execute on function public.water_plant(text) to authenticated;
