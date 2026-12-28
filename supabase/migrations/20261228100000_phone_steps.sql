-- ==============================================================================
-- Steps the phone counts all day, also while the app is closed.
-- The app reads them when it opens and sends one total per Malaysia day. They move Daily
-- Steps, Walking Warrior, the step badges and the step plants. They never count as a trip:
-- no 30 XP for a walk, no streak and no special challenge.
-- Run AFTER 20261228090000_daily_steps.sql. Safe to run more than once.
-- ==============================================================================

-- 1. One row per user and day ------------------------------------------------------
create table if not exists public.phone_steps (
  user_id  uuid not null references public.profiles(id) on delete cascade,
  day      date not null,
  steps    int  not null default 0 check (steps >= 0),
  -- Steps outside recorded walks that Walking Warrior already has
  credited int  not null default 0 check (credited >= 0),
  updated_at timestamptz not null default now(),
  primary key (user_id, day)
);

alter table public.phone_steps enable row level security;
revoke all on public.phone_steps from anon, authenticated;
grant select on public.phone_steps to authenticated;
drop policy if exists "phone_steps: read own" on public.phone_steps;
create policy "phone_steps: read own" on public.phone_steps for select to authenticated
  using (user_id = auth.uid());

-- 2. Steps of one day --------------------------------------------------------------
create or replace function public.walk_steps_on(p_user_id uuid, p_day date)
returns int
language sql
stable
security definer
set search_path = public
as $$
  select coalesce(sum(steps), 0)::int from activities
  where user_id = p_user_id and accepted and type = 'walking'
    and (created_at at time zone 'Asia/Kuala_Lumpur')::date = p_day;
$$;

-- The phone also counts the steps of recorded walks, so take the larger number, not the sum
create or replace function public.steps_today(p_user_id uuid)
returns int
language sql
stable
security definer
set search_path = public
as $$
  select greatest(
    walk_steps_on(p_user_id, (now() at time zone 'Asia/Kuala_Lumpur')::date),
    coalesce((select steps from phone_steps where user_id = p_user_id
              and day = (now() at time zone 'Asia/Kuala_Lumpur')::date), 0));
$$;

-- For badges and plants: a day that is only sent the next morning still counts
create or replace function public.best_day_steps(p_user_id uuid)
returns int
language sql
stable
security definer
set search_path = public
as $$
  select greatest(
    steps_today(p_user_id),
    coalesce((select max(steps) from phone_steps where user_id = p_user_id), 0));
$$;

-- 3. Save the phone's totals and move the missions -----------------------------------
-- p_days example: [{"day":"2026-12-27","steps":5120},{"day":"2026-12-28","steps":2300}]
create or replace function public.record_phone_steps(p_days jsonb)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_user_id uuid := auth.uid();
  v_today date := (now() at time zone 'Asia/Kuala_Lumpur')::date;
  v_joined date;
  v_item record;
  v_saved int;
  v_credited int;
  v_outside int;
  v_new_steps int := 0;
  v_xp int;
  v_totals jsonb;
  v_result jsonb;
  v_completed jsonb;
begin
  if v_user_id is null then
    raise exception 'not signed in' using errcode = '42501';
  end if;
  if p_days is null or jsonb_typeof(p_days) <> 'array' or jsonb_array_length(p_days) > 12 then
    raise exception 'p_days must be a list of at most 12 days' using errcode = '22023';
  end if;

  -- One call at a time for each user
  select (created_at at time zone 'Asia/Kuala_Lumpur')::date into v_joined
  from profiles where id = v_user_id for update;
  if not found then
    raise exception 'user % not found', v_user_id;
  end if;

  for v_item in
    select d.day, max(d.steps) as steps
    from jsonb_to_recordset(p_days) as d(day date, steps int)
    -- The phone keeps 10 days. Days before the account existed and impossible totals are left out.
    where d.day between greatest(v_today - 10, v_joined) and v_today
      and d.steps between 1 and 100000
    group by d.day order by d.day
  loop
    -- The phone's total can start again from zero, so a saved day never goes down
    insert into phone_steps as p (user_id, day, steps)
    values (v_user_id, v_item.day, v_item.steps)
    on conflict (user_id, day) do update
      set steps = greatest(p.steps, excluded.steps), updated_at = now()
    returning steps, credited into v_saved, v_credited;

    -- Recorded walks already moved Walking Warrior by their GPS distance
    v_outside := v_saved - walk_steps_on(v_user_id, v_item.day);
    if v_outside > v_credited then
      v_new_steps := v_new_steps + v_outside - v_credited;
      update phone_steps set credited = v_outside where user_id = v_user_id and day = v_item.day;
    end if;
  end loop;

  -- No GPS here, so the distance is estimated: 0.7 m for one step
  if v_new_steps > 0 then
    perform move_distance_missions(v_user_id, 'walking', v_new_steps, v_new_steps * 0.7);
  end if;

  -- now() is the same during the whole call, so these were completed just now
  select coalesce(sum(m.xp_reward), 0) into v_xp
  from user_missions um join missions m on m.id = um.mission_id
  where um.user_id = v_user_id and um.status = 'completed' and um.completed_at = now();

  v_totals := record_total_missions(v_user_id);
  v_xp := v_xp + (v_totals->>'xp')::int;
  v_result := award_xp(v_user_id, null, v_xp);

  select coalesce(jsonb_agg(m.title order by m.title), '[]'::jsonb) into v_completed
  from user_missions um join missions m on m.id = um.mission_id
  where um.user_id = v_user_id and um.status = 'completed' and um.completed_at = now();

  return jsonb_build_object(
    'steps_today', steps_today(v_user_id),
    'xp_awarded', v_xp,
    'missions_completed', v_completed
  ) || v_result;
end;
$$;

revoke execute on function public.walk_steps_on(uuid, date) from public, anon, authenticated;
revoke execute on function public.steps_today(uuid) from public, anon, authenticated;
revoke execute on function public.best_day_steps(uuid) from public, anon, authenticated;
revoke execute on function public.record_phone_steps(jsonb) from public, anon;
grant  execute on function public.record_phone_steps(jsonb) to authenticated;

-- 4. Mission texts -----------------------------------------------------------------
update public.missions
set description = 'Walk 3,000 steps today. Your phone counts them, also while the app is closed. '
  || 'Reach 3,000, 5,000, 8,000 or 10,000 steps in a day to win a badge and a plant.'
where title = 'Daily Steps';

update public.missions
set description = 'Walk 0.8 km in total. Recorded walks and the steps your phone counts both add to it.'
where title = 'Walking Warrior' and category::text = 'walking' and target_amount = 0.8;
