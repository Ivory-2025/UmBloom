-- ============================================================
-- UMbloom M4: checkin_bus.sql
-- Shuttle check-in: the app scans the QR code at a stop and sends its code
-- plus the phone's location. The stop must exist and the phone must be near it.
-- Rejected check-ins are saved too, with the reason (reject_activity).
--
-- Security: the user comes from auth.uid(), never from the app.
-- Streak: profiles.streak_days, by Malaysia date (MYT).
-- ============================================================

-- The old version took p_user_id from the app. Remove it so it cannot be called.
drop function if exists public.checkin_bus(uuid, text);

create or replace function public.checkin_bus(
  p_stop_code text,
  p_lat double precision,
  p_lng double precision
) returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_user_id uuid := auth.uid();
  v_stop locations;
  v_distance_m double precision;
  v_today int;
  v_activity_id uuid;
  v_current_streak int;
  v_today_myt date := (now() at time zone 'Asia/Kuala_Lumpur')::date;
  v_xp_result jsonb;
  v_streak jsonb;
  v_mission record;
  v_user_mission_id uuid;
  v_status text;
  v_cycle_start timestamptz;
  v_missions_completed jsonb := '[]'::jsonb;
  c_max_distance_m constant double precision := 150;   -- how close to the stop
begin
  if v_user_id is null then
    raise exception 'not signed in' using errcode = '42501';
  end if;

  -- 1. The code must be a bus_stop row in locations
  select * into v_stop from locations
  where code = p_stop_code and type = 'bus_stop' limit 1;
  if not found then
    return reject_activity(v_user_id, null, 'shuttle_bus', 0, 0, 0, 0, 'unknown_stop');
  end if;

  -- 2. The phone must be near the stop (stops a photo of the QR code being reused)
  if p_lat is null or p_lng is null then
    return reject_activity(v_user_id, null, 'shuttle_bus', 0, 0, 0, 0, 'location_required');
  end if;
  if v_stop.lat is not null then
    v_distance_m := 2 * 6371000 * asin(sqrt(
        power(sin(radians(p_lat - v_stop.lat) / 2), 2)
      + cos(radians(v_stop.lat)) * cos(radians(p_lat))
      * power(sin(radians(p_lng - v_stop.lng) / 2), 2)));
    if v_distance_m > c_max_distance_m then
      return reject_activity(v_user_id, null, 'shuttle_bus', 0, 0, 0, 0, 'not_near_stop')
        || jsonb_build_object('distance_m', round(v_distance_m::numeric));
    end if;
  end if;

  -- 3. One shuttle check-in per Malaysia day
  if exists (
    select 1 from activities
    where user_id = v_user_id
      and type = 'shuttle_bus'
      and accepted = true
      and (created_at at time zone 'Asia/Kuala_Lumpur')::date = v_today_myt
  ) then
    return reject_activity(v_user_id, null, 'shuttle_bus', 0, 0, 0, 0, 'duplicate');
  end if;

  -- 4. Same daily cap as walks (max 3 accepted activities per day)
  select count(*) into v_today from activities
  where user_id = v_user_id
    and accepted = true
    and (created_at at time zone 'Asia/Kuala_Lumpur')::date = v_today_myt;
  if v_today >= 3 then
    return reject_activity(v_user_id, null, 'shuttle_bus', 0, 0, 0, 0, 'daily_cap');
  end if;

  -- 5. Insert the shuttle_bus activity
  insert into activities (
    user_id, mission_id, type, distance_m, duration_s,
    speed_kmh, steps, co2_saved_kg, xp_awarded, accepted, created_at
  ) values (
    v_user_id, null, 'shuttle_bus', 0, 0, 0, 0, 0, 25, true, now()
  ) returning activity_id into v_activity_id;

  -- 6. Count this ride toward every active shuttle mission. A mission the user has
  --    not started yet is started here, so scanning from the map also counts.
  for v_mission in
    select id, title, target_amount, cycle::text as cycle
    from missions
    where category::text = 'shuttle_bus'
      and is_active
      and (start_date is null or start_date <= now())
      and (end_date is null or end_date >= now())
  loop
    -- Midnight today, or Monday for a weekly mission, in Malaysia time
    v_cycle_start := date_trunc(
        case when v_mission.cycle = 'weekly' then 'week' else 'day' end,
        now() at time zone 'Asia/Kuala_Lumpur') at time zone 'Asia/Kuala_Lumpur';

    select id into v_user_mission_id from user_missions
    where user_id = v_user_id and mission_id = v_mission.id and status = 'ongoing'
    order by started_at desc limit 1
    for update;

    if not found then
      -- Already completed in this cycle: nothing more to count
      continue when exists (
        select 1 from user_missions
        where user_id = v_user_id and mission_id = v_mission.id
          and status = 'completed' and completed_at >= v_cycle_start
      );
      insert into user_missions (user_id, mission_id, status, progress, started_at)
      values (v_user_id, v_mission.id, 'ongoing', 0, now())
      returning id into v_user_mission_id;
    end if;

    update user_missions
    set progress = least(v_mission.target_amount, progress + 1),
        status = case when progress + 1 >= v_mission.target_amount
                      then 'completed'::mission_status_enum else status end,
        completed_at = case when progress + 1 >= v_mission.target_amount
                            then now() else completed_at end
    where id = v_user_mission_id
    returning status::text into v_status;

    if v_status = 'completed' then
      v_missions_completed := v_missions_completed || to_jsonb(v_mission.title);
    end if;
  end loop;

  -- 7. Update the streak before award_xp
  update profiles
  set streak_days = case
        when exists (
          select 1 from activities
          where user_id = v_user_id and accepted = true and activity_id <> v_activity_id
            and (created_at at time zone 'Asia/Kuala_Lumpur')::date = v_today_myt
        ) then streak_days
        when exists (
          select 1 from activities
          where user_id = v_user_id and accepted = true and activity_id <> v_activity_id
            and (created_at at time zone 'Asia/Kuala_Lumpur')::date = v_today_myt - 1
        ) then streak_days + 1
        else 1
      end,
      updated_at = now()
  where id = v_user_id
  returning streak_days into v_current_streak;

  -- 8. award_xp (shuttle_bus = 25)
  --    The streak mission adds its own XP on day 7, 14, 21...
  v_streak := record_streak_mission(v_user_id, v_current_streak);
  v_xp_result := award_xp(v_user_id, v_activity_id, 25 + (v_streak->>'xp')::int);

  -- 9. One merged JSON object (jsonb, because json has no || operator)
  return jsonb_build_object(
    'accepted', true,
    'reason', null,
    'activity_id', v_activity_id,
    'stop_code', p_stop_code,
    'xp_awarded', 25,
    'streak_days', v_current_streak,
    'streak_updated', true,
    'streak_bonus_xp', (v_streak->>'xp')::int,
    'missions_completed', v_missions_completed || (v_streak->'missions')
  ) || v_xp_result;
end;
$$;

revoke execute on function public.checkin_bus(text, double precision, double precision) from public, anon;
grant  execute on function public.checkin_bus(text, double precision, double precision) to authenticated;

-- The mission card must show what a check-in really pays (25 XP in the project plan)
update public.missions set xp_reward = 25
where id = '22222222-2222-2222-2222-222222222222';
