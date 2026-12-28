-- Update walking and cycling mission progress when an accepted activity is recorded.
-- Every active mission of that type moves, and starts by itself when the user has not started it.
-- Daily steps missions are moved by record_total_missions instead.
create or replace function public.move_distance_missions(
    p_user_id uuid, p_type text, p_steps int, p_distance_m numeric
)
returns void
language plpgsql
set search_path = public
as $$
declare
    v_row record;
    v_increment numeric;
    v_progress numeric;
begin
    insert into public.user_missions (user_id, mission_id, status, progress, started_at)
    select p_user_id, m.id, 'ongoing', 0, now()
      from public.missions m
     where m.category::text = p_type
       and m.is_active
       and m.target_amount > 0
       and not (lower(m.unit) = 'steps' and m.cycle::text = 'daily')
       and (m.start_date is null or m.start_date <= now())
       and (m.end_date is null or m.end_date >= (now() at time zone 'Asia/Kuala_Lumpur')::date)
       and not exists (
             select 1 from public.user_missions um
              where um.user_id = p_user_id and um.mission_id = m.id
                and (um.status = 'ongoing'
                     -- Already completed today, or this week for a weekly mission
                     or (um.status = 'completed' and um.completed_at >= date_trunc(
                           case when m.cycle::text = 'weekly' then 'week' else 'day' end,
                           now() at time zone 'Asia/Kuala_Lumpur') at time zone 'Asia/Kuala_Lumpur')))
    on conflict do nothing;

    for v_row in
        select um.id, lower(m.unit) as unit, m.target_amount as target
          from public.user_missions um
          join public.missions m on m.id = um.mission_id
         where um.user_id = p_user_id
           and um.status = 'ongoing'
           and m.category::text = p_type
           and m.target_amount > 0
           and not (lower(m.unit) = 'steps' and m.cycle::text = 'daily')
         order by um.id
         for update of um
    loop
        v_increment := case v_row.unit
            when 'steps' then coalesce(p_steps, 0)
            when 'km' then coalesce(p_distance_m, 0) / 1000.0
            when 'm' then coalesce(p_distance_m, 0)
            else 0
        end;
        continue when v_increment <= 0;

        update public.user_missions
           set progress = least(v_row.target, coalesce(progress, 0) + v_increment)
         where id = v_row.id
         returning progress into v_progress;

        if v_progress >= v_row.target then
            update public.user_missions
               set status = 'completed', completed_at = now()
             where id = v_row.id;
        end if;
    end loop;
end;
$$;

-- Only the trigger below and record_phone_steps call it, never the app.
revoke execute on function public.move_distance_missions(uuid, text, int, numeric)
    from public, anon, authenticated;

create or replace function public.record_walking_mission_progress()
returns trigger
language plpgsql
as $$
begin
    if new.accepted and new.type::text in ('walking', 'cycling') then
        perform public.move_distance_missions(new.user_id, new.type::text, new.steps, new.distance_m);
    end if;
    return new;
end;
$$;

drop trigger if exists record_walking_mission_progress on public.activities;
create trigger record_walking_mission_progress
after insert on public.activities
for each row execute function public.record_walking_mission_progress();
