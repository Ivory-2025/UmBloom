# Week 10 review

## Walking mission changes

- Start or resume a walking mission from its details.
- Review the recorded distance, duration and steps after arrival.
- Submit a real walk explicitly and see the server's acceptance or rejection, XP, CO₂ and streak.
- Debug replays remain local and cannot be submitted.
- The proposed walking progress migration adds accepted steps or distance to the ongoing mission and marks it completed at its target.

## Before a live demo

1. Run the debug app and confirm the walking mission can start and resume.
2. Confirm the app has a real signed-in Supabase session. The current simulated login does not establish one.
3. Compare the proposed migration with the deployed schema and existing progress behavior. Test it in a development database before applying it. It has not been deployed or tested against the live database.
4. Test a real walk with location and physical activity permissions, then check the mission, Home, Garden and leaderboard after submission.
5. Test rejection and connection failure. Debug replay only previews the local flow.

## Remaining work

Other mission types still need their own end-to-end flows. The assistant backend, garden save and live dashboard data also need verification against the deployed project. The Android build and unit tests cannot verify these services.
