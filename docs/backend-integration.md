# Backend integration

The Home and Profile statistics use `get_my_dashboard_stats`. Garden reads
`plants`, `user_plants`, `badges` and `user_badges`, and saves through
`save_garden_layout`. The leaderboard reads `leaderboard_individual`.
Mission data uses the existing mission tables and `start_mission`.

## Database preparation

The new migration `20261218090000_dashboard_stats.sql` expects the existing
profiles, activities and garden migrations to have been applied. It adds
`residential_college` to profiles if absent. Confirm the column name with
the database owner before applying it to the team's test project.
Profile editing uses `nickname`, `faculty` and `residential_college`.
The app requires an actual Supabase session for personal data. The existing
demo sign-in state does not create one, so personal data will show an error
until the app's sign-in flow is connected to Supabase.

## Assistant contract

The Android client calls the Supabase Edge Function `ask-assistant` with
`{"question":"..."}` and expects `{"answer":"..."}`. The function and
verified campus context are not included in this repository. The team must
provide and deploy them before AI Help can return answers.

## Verification

Build with `.\gradlew.bat assembleDebug testDebugUnitTest`. Then use a
signed-in test account to check Home totals, profile save and reload, garden
layout save and reload, rankings and an assistant question. Errors are shown
when live data cannot be loaded. No sample data is substituted at runtime.
