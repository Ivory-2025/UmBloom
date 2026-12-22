-- ==============================================================================
-- Module 3: Eco-Mission Management Schema & RPC Migration
-- File: supabase/migrations/start_mission.sql
-- Description: Creates missions and user_missions tables and the start_mission RPC function
-- ==============================================================================

-- 1. Create Enums if they do not exist
DO $$ BEGIN
    CREATE TYPE mission_category_enum AS ENUM ('walking', 'cycling', 'shuttle_bus', 'streak', 'special');
EXCEPTION
    WHEN duplicate_object THEN
        ALTER TYPE mission_category_enum ADD VALUE IF NOT EXISTS 'streak';
        ALTER TYPE mission_category_enum ADD VALUE IF NOT EXISTS 'special';
END $$;

DO $$ BEGIN
    CREATE TYPE mission_cycle_enum AS ENUM ('daily', 'weekly');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

DO $$ BEGIN
    CREATE TYPE mission_status_enum AS ENUM ('available', 'ongoing', 'completed', 'rejected');
EXCEPTION
    WHEN duplicate_object THEN null;
END $$;

-- 2. Create `missions` Table
CREATE TABLE IF NOT EXISTS public.missions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title TEXT NOT NULL,
    description TEXT NOT NULL,
    category mission_category_enum NOT NULL,
    cycle mission_cycle_enum NOT NULL DEFAULT 'daily',
    xp_reward INT NOT NULL DEFAULT 50,
    target_amount NUMERIC(10,2) NOT NULL DEFAULT 1.0,
    unit TEXT NOT NULL DEFAULT 'times',
    start_date TIMESTAMPTZ NULL,
    end_date TIMESTAMPTZ NULL,
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. Create `user_missions` Table
CREATE TABLE IF NOT EXISTS public.user_missions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    mission_id UUID NOT NULL REFERENCES public.missions(id) ON DELETE CASCADE,
    status mission_status_enum NOT NULL DEFAULT 'ongoing',
    progress NUMERIC(10,2) NOT NULL DEFAULT 0.0,
    rejection_reason TEXT NULL,
    started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Index for fast user mission lookups
CREATE INDEX IF NOT EXISTS idx_user_missions_user_id ON public.user_missions(user_id);
CREATE INDEX IF NOT EXISTS idx_user_missions_mission_id ON public.user_missions(mission_id);

-- Enable Row Level Security (RLS)
ALTER TABLE public.missions ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_missions ENABLE ROW LEVEL SECURITY;

-- RLS Policies
CREATE POLICY "Allow public read access to active missions"
    ON public.missions FOR SELECT
    USING (is_active = true);

CREATE POLICY "Allow users to read their own user_missions"
    ON public.user_missions FOR SELECT
    USING (auth.uid() = user_id);

CREATE POLICY "Allow authenticated users to insert user_missions"
    ON public.user_missions FOR INSERT
    WITH CHECK (auth.uid() = user_id);

-- 4. RPC Function: start_mission(p_mission_id uuid)
CREATE OR REPLACE FUNCTION public.start_mission(p_mission_id UUID)
RETURNS public.user_missions
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
    v_user_id UUID;
    v_mission public.missions%ROWTYPE;
    v_existing_ongoing INT;
    v_new_user_mission public.user_missions%ROWTYPE;
BEGIN
    -- 1. Get authenticated user ID
    v_user_id := auth.uid();
    IF v_user_id IS NULL THEN
        RAISE EXCEPTION 'User not authenticated'
            USING ERRCODE = '42501';
    END IF;

    -- 2. Check if mission exists and is active
    SELECT * INTO v_mission
    FROM public.missions
    WHERE id = p_mission_id;

    IF NOT FOUND OR v_mission.is_active = false THEN
        RAISE EXCEPTION 'Mission is inactive or does not exist'
            USING ERRCODE = 'P0002';
    END IF;

    -- 3. Verify mission date range if specified
    IF v_mission.start_date IS NOT NULL AND NOW() < v_mission.start_date THEN
        RAISE EXCEPTION 'Mission has not started yet'
            USING ERRCODE = '22000';
    END IF;

    IF v_mission.end_date IS NOT NULL AND NOW() > v_mission.end_date THEN
        RAISE EXCEPTION 'Mission has expired'
            USING ERRCODE = '22000';
    END IF;

    -- 4. Prevent duplicate ongoing mission starts on the same day/active cycle
    SELECT COUNT(*) INTO v_existing_ongoing
    FROM public.user_missions
    WHERE user_id = v_user_id
      AND mission_id = p_mission_id
      AND status = 'ongoing';

    IF v_existing_ongoing > 0 THEN
        RAISE EXCEPTION 'User already has an ongoing session for this mission'
            USING ERRCODE = '23505';
    END IF;

    -- 5. Insert new user_mission record
    INSERT INTO public.user_missions (
        user_id,
        mission_id,
        status,
        progress,
        started_at
    ) VALUES (
        v_user_id,
        p_mission_id,
        'ongoing',
        0.0,
        NOW()
    )
    RETURNING * INTO v_new_user_mission;

    RETURN v_new_user_mission;
END;
$$;

-- 5. Seed Initial UM Eco-Missions
INSERT INTO public.missions (id, title, description, category, cycle, xp_reward, target_amount, unit)
VALUES
    ('11111111-1111-1111-1111-111111111111', 'Walking Warrior', 'Walk 3,000 steps around UM campus to promote zero-carbon micro-mobility.', 'walking', 'daily', 50, 3000, 'steps'),
    ('22222222-2222-2222-2222-222222222222', 'Green Commuter', 'Take the UM Shuttle Bus to KK8 or Central library instead of driving a personal car.', 'shuttle_bus', 'daily', 25, 1, 'trip'),
    ('33333333-3333-3333-3333-333333333333', 'Cycle Explorer', 'Ride 5km on designated campus cycle tracks connecting residential colleges.', 'cycling', 'weekly', 150, 5, 'km'),
    ('44444444-4444-4444-4444-444444444444', 'Seven-Day Eco Streak', 'Complete daily eco habits (walking/cycling/bus) for 7 consecutive days.', 'streak', 'weekly', 200, 7, 'days'),
    ('55555555-5555-5555-5555-555555555555', 'Car-Free Champion', 'Avoid personal motorized vehicle usage on campus for 3 full consecutive days.', 'special', 'weekly', 120, 3, 'days')
ON CONFLICT (id) DO UPDATE SET
    title = EXCLUDED.title,
    description = EXCLUDED.description,
    category = EXCLUDED.category,
    xp_reward = EXCLUDED.xp_reward,
    target_amount = EXCLUDED.target_amount,
    unit = EXCLUDED.unit;
