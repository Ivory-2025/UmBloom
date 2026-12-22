-- ============================================================
-- UMbloom M4: checkin_bus.sql
-- Shuttle check-in: the app scans the QR code at a stop and sends its code
-- plus the phone's location. The stop must exist and the phone must be near it.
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
  c_max_distance_m constant double precision := 150;   -- how close to the stop
begin
  if v_user_id is null then
    raise exception 'not signed in' using errcode = '42501';
  end if;

  -- 1. The code must be a bus_stop row in locations
  select * into v_stop from locations
  where code = p_stop_code and type = 'bus_stop' limit 1;
  if not found then
    return jsonb_build_object('accepted', false, 'reason', 'unknown_stop');
  end if;

  -- 2. The phone must be near the stop (stops a photo of the QR code being reused)
  if p_lat is null or p_lng is null then
    return jsonb_build_object('accepted', false, 'reason', 'location_required');
  end if;
  if v_stop.lat is not null then
    v_distance_m := 2 * 6371000 * asin(sqrt(
        power(sin(radians(p_lat - v_stop.lat) / 2), 2)
      + cos(radians(v_stop.lat)) * cos(radians(p_lat))
      * power(sin(radians(p_lng - v_stop.lng) / 2), 2)));
    if v_distance_m > c_max_distance_m then
      return jsonb_build_object('accepted', false, 'reason', 'not_near_stop',
                                'distance_m', round(v_distance_m::numeric));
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
    return jsonb_build_object('accepted', false, 'reason', 'duplicate');
  end if;

  -- 4. Same daily cap as walks (max 3 accepted activities per day)
  select count(*) into v_today from activities
  where user_id = v_user_id
    and accepted = true
    and (created_at at time zone 'Asia/Kuala_Lumpur')::date = v_today_myt;
  if v_today >= 3 then
    return jsonb_build_object('accepted', false, 'reason', 'daily_cap');
  end if;

  -- 5. Insert the shuttle_bus activity
  insert into activities (
    user_id, mission_id, type, distance_m, duration_s,
    speed_kmh, steps, co2_saved_kg, xp_awarded, accepted, created_at
  ) values (
    v_user_id, null, 'shuttle_bus', 0, 0, 0, 0, 0, 25, true, now()
  ) returning activity_id into v_activity_id;

  -- 6. Update the streak before award_xp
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

  -- 7. award_xp (shuttle_bus = 25)
  v_xp_result := award_xp(v_user_id, v_activity_id, 25);

  -- 8. One merged JSON object (jsonb, because json has no || operator)
  return jsonb_build_object(
    'accepted', true,
    'reason', null,
    'activity_id', v_activity_id,
    'stop_code', p_stop_code,
    'xp_awarded', 25,
    'streak_days', v_current_streak,
    'streak_updated', true
  ) || v_xp_result;
end;
$$;

revoke execute on function public.checkin_bus(text, double precision, double precision) from public, anon;
grant  execute on function public.checkin_bus(text, double precision, double precision) to authenticated;
