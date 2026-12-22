-- Update walking and cycling mission progress when an accepted activity is recorded.
-- Review against the deployed schema and existing triggers before applying.
create or replace function public.record_walking_mission_progress()
returns trigger
language plpgsql
as $$
declare
    v_mission_row_id uuid;
    v_unit text;
    v_target numeric;
    v_increment numeric;
    v_progress numeric;
begin
    if new.accepted is not true or new.type::text not in ('walking', 'cycling')
       or new.mission_id is null then
        return new;
    end if;

    select um.id, lower(m.unit), m.target_amount
      into v_mission_row_id, v_unit, v_target
      from public.user_missions um
      join public.missions m on m.id = um.mission_id
     where um.user_id = new.user_id
       and um.mission_id = new.mission_id
       and um.status = 'ongoing'
       and m.category::text = new.type::text
     order by um.started_at desc
     limit 1
     for update of um;

    if not found or v_target is null or v_target <= 0 then
        return new;
    end if;

    v_increment := case v_unit
        when 'steps' then coalesce(new.steps, 0)
        when 'km' then coalesce(new.distance_m, 0) / 1000.0
        when 'm' then coalesce(new.distance_m, 0)
        else 0
    end;

    if v_increment <= 0 then
        return new;
    end if;

    update public.user_missions
       set progress = least(v_target, coalesce(progress, 0) + v_increment)
     where id = v_mission_row_id
     returning progress into v_progress;

    if v_progress >= v_target then
        update public.user_missions
           set status = 'completed', completed_at = now()
         where id = v_mission_row_id;
    end if;

    return new;
end;
$$;

drop trigger if exists record_walking_mission_progress on public.activities;
create trigger record_walking_mission_progress
after insert on public.activities
for each row execute function public.record_walking_mission_progress();
