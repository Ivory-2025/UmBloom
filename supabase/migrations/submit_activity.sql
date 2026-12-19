-- ============================================================
-- UMbloom M4: submit_activity.sql
-- Streak: profiles.streak_days, computed from activities.created_at (MYT)
-- profiles PK is `id` (not user_id). No last_activity_date column.
-- ============================================================

create or replace function submit_activity(
  p_user_id uuid,
  p_mission_id uuid,
  p_type text,              -- 'walking' or 'shuttle_bus'
  p_distance_m numeric,
  p_duration_s numeric,
  p_speed_kmh numeric,
  p_steps int
) returns json
language plpgsql
security definer
as $$
declare
  v_rule verification_rules;
  v_dup int;
  v_today int;
  v_co2 numeric;
  v_xp int;
  v_activity_id uuid;
  v_current_streak int;
  v_streak_updated boolean := false;
  v_today_myt date := (now() at time zone 'Asia/Kuala_Lumpur')::date;
  v_xp_result json;
begin
  -- 1. Load active verification rule
  select * into v_rule from verification_rules where is_active = true limit 1;

  -- 2. Verification checks
  if p_steps < v_rule.min_steps then
    return json_build_object('accepted', false, 'reason', 'zero_steps');
  end if;
  if p_speed_kmh > v_rule.max_speed_kmh then
    return json_build_object('accepted', false, 'reason', 'car_speed');
  end if;
  if p_distance_m < v_rule.min_distance_m or p_duration_s < v_rule.min_duration_s then
    return json_build_object('accepted', false, 'reason', 'too_short');
  end if;

  -- 3. Duplicate protection (same user + same type within 30 minutes)
  select count(*) into v_dup from activities
  where user_id = p_user_id
    and type = p_type
    and created_at > now() - interval '30 minutes';
  if v_dup > 0 then
    return json_build_object('accepted', false, 'reason', 'duplicate');
  end if;

  -- 4. Daily cap (max 3 accepted activities per day, MYT)
  select count(*) into v_today from activities
  where user_id = p_user_id
    and accepted = true
    and created_at::date = current_date;
  if v_today >= 3 then
    return json_build_object('accepted', false, 'reason', 'daily_cap');
  end if;

  -- 5. Calculate CO2 saved and XP
  v_co2 := (p_distance_m / 1000.0) * 0.17;
  v_xp  := case when p_type = 'walking' then 30 else 25 end;

  -- 6. Insert activity row FIRST (Winny reads distance + CO2 from this row)
  insert into activities (
    user_id, mission_id, type, distance_m, duration_s,
    speed_kmh, steps, co2_saved_kg, xp_awarded, accepted, created_at
  ) values (
    p_user_id, p_mission_id, p_type, p_distance_m, p_duration_s,
    p_speed_kmh, p_steps, v_co2, v_xp, true, now()
  ) returning activity_id into v_activity_id;

  -- 7. Update streak on profiles BEFORE award_xp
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

  -- 8. Call award_xp (only submit_activity calls this)
  v_xp_result := award_xp(p_user_id, v_activity_id, v_xp);

  -- 9. Return merged JSON
  return json_build_object(
    'accepted', true,
    'reason', null,
    'activity_id', v_activity_id,
    'co2_saved_kg', v_co2,
    'xp_awarded', v_xp,
    'streak_days', v_current_streak,
    'streak_updated', v_streak_updated
  ) || v_xp_result;
end;
$$;
