-- ============================================================
-- UMbloom M4: checkin_bus.sql
-- Streak: profiles.streak_days, computed from activities.created_at (MYT)
-- ============================================================

create or replace function checkin_bus(
  p_user_id uuid,
  p_stop_code text
) returns json
language plpgsql
security definer
as $$
declare
  v_stop record;
  v_activity_id uuid;
  v_current_streak int;
  v_streak_updated boolean := false;
  v_today_myt date := (now() at time zone 'Asia/Kuala_Lumpur')::date;
  v_xp_result json;
begin
  -- 1. Validate stop code against locations (bus_stop rows)
  select * into v_stop from locations
  where code = p_stop_code and type = 'bus_stop' limit 1;
  if v_stop is null then
    return json_build_object('accepted', false, 'reason', 'unknown_stop');
  end if;

  -- 2. Duplicate: one shuttle_bus check-in per day
  if exists (
    select 1 from activities
    where user_id = p_user_id
      and type = 'shuttle_bus'
      and accepted = true
      and created_at::date = current_date
  ) then
    return json_build_object('accepted', false, 'reason', 'duplicate');
  end if;

  -- 3. Insert shuttle_bus activity
  insert into activities (
    user_id, mission_id, type, distance_m, duration_s,
    speed_kmh, steps, co2_saved_kg, xp_awarded, accepted, created_at
  ) values (
    p_user_id, null, 'shuttle_bus', 0, 0, 0, 0, 0, 25, true, now()
  ) returning activity_id into v_activity_id;

  -- 4. Update streak on profiles BEFORE award_xp
  update profiles
  set streak_days = case
        when exists (
          select 1 from activities
          where user_id = p_user_id
            and accepted = true
            and activity_id <> v_activity_id
            and (created_at at time zone 'Asia/Kuala_Lumpur')::date = v_today_myt
        ) then streak_days
        when exists (
          select 1 from activities
          where user_id = p_user_id
            and accepted = true
            and activity_id <> v_activity_id
            and (created_at at time zone 'Asia/Kuala_Lumpur')::date = v_today_myt - 1
        ) then streak_days + 1
        else 1
      end,
      updated_at = now()
  where id = p_user_id
  returning streak_days into v_current_streak;

  v_streak_updated := true;

  -- 5. Call award_xp (shuttle_bus = 25)
  v_xp_result := award_xp(p_user_id, v_activity_id, 25);

  -- 6. Return merged JSON
  return json_build_object(
    'accepted', true,
    'reason', null,
    'activity_id', v_activity_id,
    'stop_code', p_stop_code,
    'xp_awarded', 25,
    'streak_days', v_current_streak,
    'streak_updated', v_streak_updated
  ) || v_xp_result;
end;
$$;
