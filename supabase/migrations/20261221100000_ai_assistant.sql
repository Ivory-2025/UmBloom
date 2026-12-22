-- ==============================================================================
-- Module 6: AI assistant tables
--   campus_facts : the only facts the chatbot may answer from (Szeman fills it)
--   ai_usage     : one row per question, for the per-user daily limit
--   log_ai_question(): counts today's questions and logs the new one in one step
-- ==============================================================================

create table if not exists public.campus_facts (
  id            uuid primary key default gen_random_uuid(),
  category      text not null check (category in
                  ('facility', 'transport', 'sustainability', 'university', 'student_life', 'general')),
  title         text not null,
  content       text not null,
  location_code text,                          -- a code from the locations table, if the fact has a place
  source_name   text,
  source_url    text,
  is_verified   boolean not null default false, -- the chatbot only uses verified facts
  is_active     boolean not null default true,
  created_at    timestamptz not null default now(),
  updated_at    timestamptz not null default now()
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
  for select to authenticated using (is_active and is_verified);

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

-- Sourced facts for a fresh project. Skipped when the table already has rows.
insert into public.campus_facts (category, title, content, location_code, source_name, source_url, is_verified)
select * from (values
  ('sustainability', 'Sustainable Transportation at UM',
   'Sustainable transportation can help reduce the environmental impact of campus travel. UM students can consider walking and using campus shuttle buses instead of private vehicles.',
   null, 'UM Campus Transport Guidelines',
   'https://www.um.edu.my/UMique/Sustainability%40UM/UM-Eco-Campus%20Guidelines/05-um-campus-transport-guideline.pdf', true),
  ('transport', 'UM Shuttle Bus Routes',
   'UM shuttle bus routes connect campus locations, including the Library, residential colleges and faculties. Students should check the latest official route information before travelling.',
   'BUS_LIBRARY', 'Faculty of Built Environment, UM', 'https://fbe.um.edu.my/getting-here', true),
  ('facility', 'UM Library Resources',
   'The Universiti Malaya Library provides academic resources to support teaching, learning and research, including books, journals, electronic databases and e-books.',
   'BUS_LIBRARY', 'Universiti Malaya', 'https://www.um.edu.my/library', true),
  ('facility', 'UM Central Library',
   'The Universiti Malaya Central Library is located at the heart of the UM campus. It provides study areas, reference facilities and academic collections.',
   'BUS_LIBRARY', 'Universiti Malaya Library', 'https://umlib.um.edu.my/centrallibrary', true),
  ('transport', 'UM Campus Shuttle Bus',
   'Universiti Malaya provides campus shuttle bus services for students travelling between campus locations. Students should use designated bus stops and check official announcements for the latest schedules.',
   'BUS_LIBRARY', 'Universiti Malaya', 'https://www.um.edu.my/transportation-amp-travel', true)
) as v(category, title, content, location_code, source_name, source_url, is_verified)
where not exists (select 1 from public.campus_facts);
