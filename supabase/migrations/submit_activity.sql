-- ============================================================
-- UMbloom M4: submit_activity.sql
-- Verifies a walk or a bicycle ride -> same trip sent twice? -> inserts the activity ->
-- updates the streak -> calls award_xp -> returns one merged JSON object.
-- Every walk is recorded, however short. The first 3 walks or rides of a day earn XP; a walk
-- under the minimum distance or time in verification_rules is recorded with 0 XP.
-- Rejected attempts are saved too, with the reason (reject_activity).
--
-- Security: the signed-in user comes from auth.uid(), never from the app,
-- so nobody can submit activities for another user. Only signed-in users
-- can call it. Streak: profiles.streak_days, by Malaysia date (MYT).
-- ============================================================

-- The old version took p_user_id from the app. Remove it so it cannot be called.
drop function if exists public.submit_activity(uuid, uuid, text, numeric, numeric, numeric, int);

create or replace function public.submit_activity(
  p_mission_id uuid,
  p_type text,              -- 'walking' or 'cycling'; shuttle rides use checkin_bus
  p_distance_m numeric,
  p_duration_s numeric,
  p_speed_kmh numeric,
  p_steps int
) returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_user_id uuid := auth.uid();
  v_rule verification_rules;
  v_full boolean;
  v_dup int;
  v_today int;
  v_factor numeric;
  v_co2 numeric;
  v_xp int;
  v_activity_id uuid;
  v_current_streak int;
  v_today_myt date := (now() at time zone 'Asia/Kuala_Lumpur')::date;
  v_xp_result jsonb;
  v_streak jsonb;
  v_totals jsonb;
  v_completed jsonb;
begin
  if v_user_id is null then
    raise exception 'not signed in' using errcode = '42501';
  end if;

  -- Not saved: the activities table only holds walking, cycling and shuttle_bus
  if p_type is null or p_type not in ('walking', 'cycling') then
    return jsonb_build_object('accepted', false, 'reason', 'unsupported_type');
  end if;

  if p_distance_m is null or p_duration_s is null or p_speed_kmh is null or p_steps is null
     or p_distance_m < 0 or p_duration_s <= 0 or p_speed_kmh < 0 or p_steps < 0 then
    return reject_activity(v_user_id, p_mission_id, p_type, p_distance_m, p_duration_s,
                           p_speed_kmh, p_steps, 'invalid_input');
  end if;

  -- 1. Load the active verification rule for this activity type
  select * into v_rule from verification_rules
  where is_active = true and activity_type = p_type limit 1;
  if not found then
    raise exception 'no active verification rule for %', p_type;
  end if;

  -- 2. Verification checks. The speed is also recomputed from distance and time,
  --    so a wrong p_speed_kmh from the app cannot hide a car trip.
  if p_steps < v_rule.min_steps then
    return reject_activity(v_user_id, p_mission_id, p_type, p_distance_m, p_duration_s,
                           p_speed_kmh, p_steps, 'zero_steps');
  end if;
  -- A person takes at most about 4 steps a second. Some phones report steps in bursts.
  if p_steps > p_duration_s * 5 + 50 then
    return reject_activity(v_user_id, p_mission_id, p_type, p_distance_m, p_duration_s,
                           p_speed_kmh, p_steps, 'invalid_input');
  end if;

  v_full := p_distance_m >= v_rule.min_distance_m and p_duration_s >= v_rule.min_duration_s;

  -- On a walk of a few metres one GPS jump looks like car speed, so it is checked on full trips
  if p_distance_m >= v_rule.min_distance_m and greatest(p_speed_kmh, p_distance_m / p_duration_s * 3.6) > v_rule.max_speed_kmh then
    return reject_activity(v_user_id, p_mission_id, p_type, p_distance_m, p_duration_s,
                           p_speed_kmh, p_steps, 'car_speed');
  end if;
  if p_distance_m / p_duration_s * 3.6 < v_rule.min_speed_kmh then
    return reject_activity(v_user_id, p_mission_id, p_type, p_distance_m, p_duration_s,
                           p_speed_kmh, p_steps, 'too_slow');
  end if;
  if p_type <> 'walking' and not v_full then
    return reject_activity(v_user_id, p_mission_id, p_type, p_distance_m, p_duration_s,
                           p_speed_kmh, p_steps, 'too_short');
  end if;

  -- 3. The same trip sent twice: it would have started before the last trip was saved,
  --    or it has exactly the same numbers as a trip from the last 24 hours. Two short walks
  --    can really be the same, so for them only the last 2 minutes count.
  select count(*) into v_dup from activities
  where user_id = v_user_id
    and type in ('walking', 'cycling')
    and accepted = true
    and (
      created_at > now() - least(p_duration_s, 86400) * interval '1 second'
      or (type = p_type and distance_m = round(p_distance_m, 2)
          and duration_s = round(p_duration_s, 2) and steps = p_steps
          and created_at > now() - case when v_full then interval '24 hours'
                                        else interval '2 minutes' end)
    );
  if v_dup > 0 then
    return reject_activity(v_user_id, p_mission_id, p_type, p_distance_m, p_duration_s,
                           p_speed_kmh, p_steps, 'duplicate');
  end if;

  -- 4. XP limit: walks and rides after the first 3 rewarded ones of a Malaysia day are recorded with 0 XP
  select count(*) into v_today from activities
  where user_id = v_user_id
    and type in ('walking', 'cycling')
    and accepted = true
    and xp_awarded > 0
    and (created_at at time zone 'Asia/Kuala_Lumpur')::date = v_today_myt;

  -- 5. CO2 saved and XP
  select value into v_factor from emission_factors where code = 'average_car';
  if not found then
    raise exception 'no emission factor for average_car';
  end if;
  v_co2 := (p_distance_m / 1000.0) * v_factor;
  v_xp  := case when v_full and v_today < 3 then 30 else 0 end;

  -- 6. Insert the activity row first (award_xp reads distance and CO2 from it)
  insert into activities (
    user_id, mission_id, type, distance_m, duration_s,
    speed_kmh, steps, co2_saved_kg, xp_awarded, accepted, created_at
  ) values (
    v_user_id, p_mission_id, p_type, p_distance_m, p_duration_s,
    p_speed_kmh, p_steps, v_co2, v_xp, true, now()
  ) returning activity_id into v_activity_id;

  -- Short walks can complete Walking Warrior together. The walk that does it earns the 30 XP.
  if v_xp = 0 and v_today < 3 and exists (
    select 1 from user_missions um join missions m on m.id = um.mission_id
    where um.user_id = v_user_id and um.completed_at = now() and m.category::text = p_type
  ) then
    v_xp := 30;
    update activities set xp_awarded = v_xp where activity_id = v_activity_id;
  end if;

  -- 7. Update the streak before award_xp (badges read streak_days)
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

  -- 8. award_xp (only this function and checkin_bus call it)
  --    The streak mission adds its own XP on day 7, 14, 21...
  v_streak := record_streak_mission(v_user_id, v_current_streak);
  --    Daily Steps and the special challenge add theirs on the trip that reaches the target
  v_totals := record_total_missions(v_user_id);
  v_xp_result := award_xp(v_user_id, v_activity_id,
                          v_xp + (v_streak->>'xp')::int + (v_totals->>'xp')::int);

  -- now() is the same during the whole call, so these were completed by this trip
  select coalesce(jsonb_agg(m.title order by m.title), '[]'::jsonb) into v_completed
  from user_missions um join missions m on m.id = um.mission_id
  where um.user_id = v_user_id and um.status = 'completed' and um.completed_at = now();

  -- 9. One merged JSON object (jsonb, because json has no || operator)
  return jsonb_build_object(
    'accepted', true,
    'reason', null,
    'activity_id', v_activity_id,
    'co2_saved_kg', v_co2,
    'xp_awarded', v_xp,
    'streak_days', v_current_streak,
    'streak_updated', true,
    'streak_bonus_xp', (v_streak->>'xp')::int,
    'mission_bonus_xp', (v_totals->>'xp')::int,
    'short_walk', not v_full,
    'missions_completed', v_completed
  ) || v_xp_result;
end;
$$;

revoke execute on function public.submit_activity(uuid, text, numeric, numeric, numeric, int) from public, anon;
grant  execute on function public.submit_activity(uuid, text, numeric, numeric, numeric, int) to authenticated;
