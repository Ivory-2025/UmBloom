-- ==============================================================================
-- Module 2: Campus locations (read-only reference data)
-- File: supabase/migrations/locations.sql
-- Used by: the campus map (markers + destination picker) and checkin_bus
--          (validates bus_stop codes).
-- Safe to run on a project that already has the table: nothing is overwritten.
-- ==============================================================================

-- 1. Table (matches the live definition)
create table if not exists public.locations (
  code text not null,
  name text not null,
  type text not null,
  lat double precision null,
  lng double precision null,
  constraint locations_pkey primary key (code),
  constraint locations_check check (
    (lat is null and lng is null) or (lat is not null and lng is not null)
  ),
  constraint locations_lat_check check (lat is null or (lat >= -90 and lat <= 90)),
  constraint locations_lng_check check (lng is null or (lng >= -180 and lng <= 180))
);

-- 2. Row Level Security: everyone can read, nobody can write from the app
alter table public.locations enable row level security;

drop policy if exists "Allow public read locations" on public.locations;
create policy "Allow public read locations"
  on public.locations for select to anon using (true);

drop policy if exists "Authenticated users can read locations" on public.locations;
create policy "Authenticated users can read locations"
  on public.locations for select to authenticated using (true);

-- 3. Data API access: read-only for the app roles
grant select on public.locations to anon, authenticated;

-- 4. Seed (50 places, same as app/src/main/assets/locations.csv).
--    "do nothing" keeps any value you already corrected in the dashboard.
insert into public.locations (code, name, type, lat, lng) values
  ('UM_CAMPUS', 'Universiti Malaya (campus centre)', 'campus', 3.12083, 101.65639),
  ('KK1', 'Kolej Kediaman Tuanku Abdul Rahman (KK1)', 'residential_college', 3.117238903, 101.6597456),
  ('KK2', 'Kolej Kediaman Ke-2 (KK2)', 'residential_college', 3.118026379, 101.6572328),
  ('KK3', 'Kolej Kediaman Ke-3 (KK3)', 'residential_college', 3.124235403, 101.6499885),
  ('KK4', 'Kolej Kediaman Ke-4 (KK4)', 'residential_college', 3.12508724, 101.6494071),
  ('KK5', 'Kolej Kediaman Ke-5 (KK5)', 'residential_college', 3.127091978, 101.6593143),
  ('KK6', 'Kolej Kediaman Ke-6 (KK6)', 'residential_college', 3.11555558, 101.6552956),
  ('KK7', 'Kolej Kediaman Ke-7 (KK7)', 'residential_college', 3.126383347, 101.6502475),
  ('KK8', 'Kolej Kediaman Ke-8 (KK8)', 'residential_college', 3.130107475, 101.649318),
  ('KK9', 'Kolej Kediaman Tun Syed Zahiruddin (KK9)', 'residential_college', 3.121209205, 101.6457049),
  ('KK10', 'Kolej Kediaman Tun Ahmad Zaidi (KK10)', 'residential_college', 3.130693008, 101.6505696),
  ('KK11', 'Kolej Kediaman Ke-11 (KK11)', 'residential_college', 3.129505587, 101.6605308),
  ('KK12', 'Kolej Kediaman Raja Dr. Nazrin Shah (KK12)', 'residential_college', 3.125911827, 101.6610023),
  ('KK13', 'Kolej Kediaman Ke-13 (KK13)', 'residential_college', 3.119984634, 101.6387473),
  ('IH', 'International House (Rumah Antarabangsa)', 'residential_college', 3.119883106, 101.6371409),
  ('FASS', 'Faculty of Arts and Social Sciences', 'faculty', 3.121190128, 101.6531186),
  ('FAB', 'Faculty of Built Environment', 'faculty', 3.116007425, 101.6553049),
  ('FBEC', 'Faculty of Business and Economics (FBEc)', 'faculty', 3.118833954, 101.6527528),
  ('FSKTM', 'Faculty of Computer Science and Information Technology (FSKTM)', 'faculty', 3.128336598, 101.6508343),
  ('FOD', 'Faculty of Dentistry', 'faculty', 3.111216056, 101.6529469),
  ('FEDU', 'Faculty of Education', 'faculty', 3.120471358, 101.653216),
  ('FOE', 'Faculty of Engineering', 'faculty', 3.118094441, 101.6552372),
  ('FLL', 'Faculty of Languages and Linguistics', 'faculty', 3.122782453, 101.6514227),
  ('FOL', 'Faculty of Law', 'faculty', 3.117953554, 101.6609051),
  ('FOM', 'Faculty of Medicine', 'faculty', 3.116298003, 101.653125),
  ('FOP', 'Faculty of Pharmacy', 'faculty', 3.115742929, 101.6524007),
  ('FOS', 'Faculty of Science', 'faculty', 3.122077963, 101.6539994),
  ('FCA', 'Faculty of Creative Arts', 'faculty', 3.121281602, 101.6570466),
  ('FSES', 'Faculty of Sports and Exercise Science', 'faculty', 3.131146774, 101.6598579),
  ('API', 'Academy of Islamic Studies (API)', 'academy', 3.1330126, 101.6576491),
  ('APM', 'Academy of Malay Studies (APM)', 'academy', 3.125058506, 101.6524265),
  ('PASUM', 'Pusat Asasi Sains (PASUM)', 'academy', 3.12356474, 101.6592576),
  ('LIBRARY', 'Universiti Malaya Central Library', 'landmark', 3.120528028, 101.6545012),
  ('UMCENTRAL', 'UM Central (bus hub)', 'landmark', 3.121335834, 101.6537621),
  ('UMMC', 'University Malaya Medical Centre (UMMC)', 'landmark', 3.114001455, 101.6527521),
  ('DTC', 'Dewan Tunku Canselor (DTC)', 'landmark', 3.121798144, 101.6566121),
  ('SPORTS', 'Pusat Sukan Universiti Malaya', 'landmark', 3.1302804, 101.6599537),
  ('ARENA', 'UM Arena Stadium', 'landmark', 3.1310507, 101.6597802),
  ('BUS_LIBRARY', 'Bus stop - Library / UM Central', 'bus_stop', 3.121221054, 101.6537062),
  ('BUS_KK347', 'Bus stop - KK3/4/7', 'bus_stop', 3.124874384, 101.6518184),
  ('BUS_APM', 'Bus stop - APM', 'bus_stop', 3.126380762, 101.651531),
  ('BUS_KK10', 'Bus stop - KK10', 'bus_stop', 3.129865339, 101.65052),
  ('BUS_KK810', 'Bus stop - KK8/10', 'bus_stop', 3.129768947, 101.6500492),
  ('BUS_API', 'Bus stop - API', 'bus_stop', 3.131799833, 101.6586868),
  ('BUS_PASUM', 'Bus stop - PASUM', 'bus_stop', 3.121747914, 101.658329),
  ('BUS_KK12', 'Bus stop - KK12/IPS', 'bus_stop', 3.124557883, 101.6600895),
  ('BUS_KK5', 'Bus stop - KK5', 'bus_stop', 3.126774499, 101.6597584),
  ('BUS_KK11', 'Bus stop - KK11/PS', 'bus_stop', 3.129453852, 101.6602978),
  ('BUS_KK9', 'Bus stop - KK9', 'bus_stop', 3.121145165, 101.648663),
  ('BUS_FSKTM', 'Bus stop - FSKTM', 'bus_stop', 3.128362846, 101.6501587)
on conflict (code) do nothing;