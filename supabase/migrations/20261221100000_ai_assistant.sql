-- ==============================================================================
-- Module 6: AI assistant tables
--   campus_facts : the only facts the chatbot may answer from (Szeman fills it)
--   ai_usage     : one row per question, for the per-user daily limit
--   log_ai_question(): counts today's questions and logs the new one in one step
-- ==============================================================================

create table if not exists public.campus_facts (
  id         int primary key generated always as identity,
  topic      text not null,            -- e.g. 'shuttle', 'recycling', 'walking'
  fact       text not null,
  source     text not null,            -- where the fact comes from (URL or UM office)
  is_active  boolean not null default true,
  created_at timestamptz not null default now()
);

create table if not exists public.ai_usage (
  id         bigint primary key generated always as identity,
  user_id    uuid not null references auth.users(id) on delete cascade,
  question   text not null,
  created_at timestamptz not null default now()
);
create index if not exists ai_usage_user_created_idx on public.ai_usage (user_id, created_at desc);

-- Signed-in users can read facts; nobody writes from the app. Usage is server-only.
alter table public.campus_facts enable row level security;
alter table public.ai_usage     enable row level security;
revoke insert, update, delete on public.campus_facts from anon, authenticated;
revoke all on public.ai_usage from anon, authenticated;
grant select on public.campus_facts to authenticated;

drop policy if exists "campus facts readable" on public.campus_facts;
create policy "campus facts readable" on public.campus_facts
  for select to authenticated using (is_active);

-- Returns true and logs the question if the user is under the daily limit
-- (Malaysia day); returns false otherwise. Called by the ask-assistant function
-- with the user's own token, so auth.uid() is the asking user.
create or replace function public.log_ai_question(p_question text, p_daily_limit int default 20)
returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare
  v_user uuid := auth.uid();
  v_today_myt date := (now() at time zone 'Asia/Kuala_Lumpur')::date;
  v_count int;
begin
  if v_user is null then
    raise exception 'not signed in' using errcode = '42501';
  end if;

  -- Serialise this user's calls so two quick taps cannot both pass the limit.
  perform pg_advisory_xact_lock(hashtext(v_user::text));

  select count(*) into v_count
    from ai_usage
   where user_id = v_user
     and (created_at at time zone 'Asia/Kuala_Lumpur')::date = v_today_myt;

  if v_count >= p_daily_limit then
    return false;
  end if;

  insert into ai_usage (user_id, question) values (v_user, left(p_question, 500));
  return true;
end;
$$;

revoke execute on function public.log_ai_question(text, int) from public, anon;
grant  execute on function public.log_ai_question(text, int) to authenticated;

-- Starter facts so the chatbot works before the full list is loaded.
-- Szeman: replace with the sourced campus facts list.
insert into public.campus_facts (topic, fact, source)
select * from (values
  ('shuttle', 'UM shuttle buses connect residential colleges such as KK8 and KK12 to faculties such as FSKTM and FBEc.', 'PLACEHOLDER - add source'),
  ('shuttle', 'UM shuttle buses are free for UM students and staff.', 'PLACEHOLDER - add source'),
  ('app',     'UMbloom verifies walks with GPS and the step counter, and shuttle rides with a QR check-in at the stop.', 'UMbloom design')
) as v(topic, fact, source)
where not exists (select 1 from public.campus_facts);
