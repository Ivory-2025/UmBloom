-- ==============================================================================
-- Seven-Day Eco Streak mission (FR3.4).
-- Run BEFORE submit_activity.sql and checkin_bus.sql: both call record_streak_mission.
-- Safe to run more than once.
-- ==============================================================================

-- 1. Move the streak missions forward and return what was completed --------------
-- Called after profiles.streak_days is updated. Days count in blocks of 7, so the
-- mission completes on day 7, 14, 21... and pays its XP once each time.
create or replace function public.record_streak_mission(p_user_id uuid, p_streak int)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_mission record;
  v_row_id uuid;
  v_target int;
  v_day int;
  v_xp int := 0;
  v_titles jsonb := '[]'::jsonb;
  v_today_start timestamptz :=
    date_trunc('day', now() at time zone 'Asia/Kuala_Lumpur') at time zone 'Asia/Kuala_Lumpur';
begin
  if coalesce(p_streak, 0) < 1 then
    return jsonb_build_object('xp', 0, 'missions', v_titles);
  end if;

  for v_mission in
    select id, title, target_amount, xp_reward from missions
    where category::text = 'streak' and is_active and target_amount >= 1
      and (start_date is null or start_date <= now())
      and (end_date is null or end_date >= now())
  loop
    v_target := v_mission.target_amount::int;
    v_day := (p_streak - 1) % v_target + 1;

    -- Already completed today: a second activity on the same day must not pay again
    continue when exists (
      select 1 from user_missions
      where user_id = p_user_id and mission_id = v_mission.id
        and status = 'completed' and completed_at >= v_today_start
    );

    select id into v_row_id from user_missions
    where user_id = p_user_id and mission_id = v_mission.id and status = 'ongoing'
    order by started_at desc limit 1
    for update;

    if not found then
      insert into user_missions (user_id, mission_id, status, progress, started_at)
      values (p_user_id, v_mission.id, 'ongoing', 0, now())
      returning id into v_row_id;
    end if;

    update user_missions
    set progress = v_day,
        status = case when v_day = v_target then 'completed'::mission_status_enum else status end,
        completed_at = case when v_day = v_target then now() else completed_at end
    where id = v_row_id;

    if v_day = v_target then
      v_xp := v_xp + v_mission.xp_reward;
      v_titles := v_titles || to_jsonb(v_mission.title);
    end if;
  end loop;

  return jsonb_build_object('xp', v_xp, 'missions', v_titles);
end;
$$;

-- The app must never call it directly: it would let a user choose their own streak.
revoke execute on function public.record_streak_mission(uuid, int) from public, anon, authenticated;

-- 2. The streak to show: 0 when the last accepted activity was before yesterday -----
create or replace function public.get_my_streak()
returns int
language sql
stable
security definer
set search_path = public
as $$
  select coalesce((
    select p.streak_days from profiles p
    where p.id = auth.uid()
      and exists (
        select 1 from activities a
        where a.user_id = p.id and a.accepted is true
          and (a.created_at at time zone 'Asia/Kuala_Lumpur')::date
              >= (now() at time zone 'Asia/Kuala_Lumpur')::date - 1
      )
  ), 0);
$$;

revoke execute on function public.get_my_streak() from public, anon;
grant  execute on function public.get_my_streak() to authenticated;

-- 3. 7 days and 100 XP, as in the project plan --------------------------------------
-- Matched by id or title, because a mission added by hand has another id.
update public.missions
set cycle = 'weekly',
    target_amount = 7,
    unit = 'days',
    xp_reward = 100,
    description = 'Do at least one verified walk, ride or shuttle check-in every day for 7 days in a row.'
where id = '44444444-4444-4444-4444-444444444444' or title = 'Seven-Day Eco Streak';
