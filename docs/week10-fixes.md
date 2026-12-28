# Week 10 fixes: how to apply and test

Branch `fix/week10-core-loop`, based on `integration/final-week10`.

## What changed

| Area | Change |
|---|---|
| `submit_activity.sql` | Fixed the `json \|\| json` error that made every accepted walk fail. User comes from `auth.uid()` (no `p_user_id`), only `'walking'` accepted, speed rechecked from distance and time, daily cap uses Malaysia time, anon cannot call it. |
| `checkin_bus.sql` | Same `jsonb` and `auth.uid()` fixes. Needs the phone's location and checks it is within 150 m of the stop. Counts toward the daily cap. |
| `20261214000000_base_tables.sql` | New. Records `profiles`, `activities`, `verification_rules` (created only if missing) and creates the profile row at sign-up. |
| `20261221090000_security_rules.sql` | New. UM-email rule in the database. The app can only change username, faculty and college; it cannot write XP, activities or mission progress. |
| `20261221100000_ai_assistant.sql` | New. `campus_facts`, `ai_usage`, and `log_ai_question` (daily limit). |
| `functions/ask-assistant` | Replaces PR #16: matches the app (`question` → `answer`), signed-in users only, daily limit, facts from the table. |
| App | QR check-in moved into the real source set (with dependencies and camera permission) and opened from the map. The result screen shows level-up, badges, plants and an eco tip. Replays can be submitted from debug builds. Sign-out button. A failed token refresh no longer signs the user out. |
| Removed | `app/src/m4/` (was never compiled) and the two `.patch` files. |

## Apply to the live Supabase project (Peiyee, in the SQL editor, in this order)

1. `20261214000000_base_tables.sql`
2. `submit_activity.sql`
3. `checkin_bus.sql`
4. `20261221090000_security_rules.sql`
5. `20261221100000_ai_assistant.sql`

All five are safe to run again. Then deploy the function:

```
supabase secrets set GEMINI_API_KEY=...
supabase functions deploy ask-assistant
```

The old `submit_activity(p_user_id, ...)` and `checkin_bus(p_user_id, ...)` are dropped,
so an app built from an older branch will get "function not found" until it is rebuilt.

## Test checklist (real phone, debug build)

1. Sign up with a gmail address → refused. Sign up with a UM address → verify → onboarding → Home.
2. Missions → Walking Warrior → Start → replay "Walk KK8 to UM Central" → Submit → accepted, XP, CO₂, plants.
3. Walk again straight away → accepted. The same trip sent twice → "This trip was already recorded."
4. Replay the car route → rejected.
5. Garden shows the new plants; place one, reopen the app, it stays. Leaderboard shows you.
6. Map → Scan shuttle QR at a stop (QR text = stop code, e.g. `BUS_FSKTM`) → accepted. Far from the stop → refused.
7. AI Help → ask about the shuttle → answer from the facts. Ask something unrelated → "I don't have that verified UM information yet."
8. Profile → Sign out → back to Login.
9. `./gradlew assembleDebug testDebugUnitTest` passes.
